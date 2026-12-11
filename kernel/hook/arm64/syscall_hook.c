#ifdef __aarch64__

#include "../syscall_hook.h"

#include <linux/kallsyms.h>
#include <linux/mutex.h>
#include <asm/cacheflush.h>
#include "infra/symbol_resolver.h"
#include "../patch_memory.h"
#include "arch.h"
#include "klog.h" // IWYU pragma: keep

syscall_fn_t *ksu_syscall_table = NULL;
int ksu_dispatcher_nr = -1;

#ifdef KSU_COMPAT_SYSCALL_HOOK
syscall_fn_t *ksu_compat_syscall_table = NULL;
int ksu_compat_dispatcher_nr = -1;
static ksu_syscall_hook_fn compat_syscall_hooks[__NR_compat_syscalls];
#endif

// Hook registration table — read with READ_ONCE from tracepoint/dispatcher
// context, written with WRITE_ONCE from init/exit context.
static ksu_syscall_hook_fn syscall_hooks[__NR_syscalls];

// Track all hooked syscall entries for restoration.
// Protected by hooked_entries_lock.
struct syscall_hook_entry {
    syscall_fn_t *table; // the syscall table (native or compat) that was patched
    int nr;
    syscall_fn_t orig;
};

static DEFINE_MUTEX(hooked_entries_lock);
// native: dispatcher + read + fstat, compat: dispatcher + read
static struct syscall_hook_entry hooked_entries[16];
static int hooked_count = 0;

static int patch_syscall_table(syscall_fn_t *table, int nr_max, int nr, syscall_fn_t fn)
{
    if (table == NULL)
        return -ENOENT;
    if (nr < 0 || nr >= nr_max)
        return -EINVAL;

    pr_info("patch syscall %d, 0x%lx -> 0x%lx\n", nr, (unsigned long)READ_ONCE(table[nr]), (unsigned long)fn);

    if (ksu_patch_text(&table[nr], &fn, sizeof(fn), KSU_PATCH_TEXT_FLUSH_DCACHE)) {
        pr_err("patch syscall %d failed\n", nr);
        return -EIO;
    }

    return 0;
}

// Direct syscall table patching: overwrite table[nr] with fn,
// save original to *old, and record for restoration at module exit.
static void syscall_table_hook(syscall_fn_t *table, int nr_max, int nr, syscall_fn_t fn, syscall_fn_t *old)
{
    if (table == NULL)
        return;
    if (nr < 0 || nr >= nr_max) {
        pr_info("invalid nr: %d\n", nr);
        return;
    }

    mutex_lock(&hooked_entries_lock);

    syscall_fn_t orig = READ_ONCE(table[nr]);
    if (old)
        *old = orig;

    // Record for later restoration
    int i;
    bool found = false;
    for (i = 0; i < hooked_count; i++) {
        if (hooked_entries[i].table == table && hooked_entries[i].nr == nr) {
            found = true;
            break;
        }
    }
    if (!found) {
        if (hooked_count < ARRAY_SIZE(hooked_entries)) {
            hooked_entries[hooked_count].table = table;
            hooked_entries[hooked_count].nr = nr;
            hooked_entries[hooked_count].orig = orig;
            hooked_count++;
        } else {
            pr_warn("hooked_entries full, cannot track syscall %d for restoration\n", nr);
        }
    }

    patch_syscall_table(table, nr_max, nr, fn);

    mutex_unlock(&hooked_entries_lock);
}

// Restore table[nr] to its original value and remove from tracking list.
static void syscall_table_unhook(syscall_fn_t *table, int nr_max, int nr)
{
    int i;

    if (table == NULL)
        return;
    if (nr < 0 || nr >= nr_max)
        return;

    mutex_lock(&hooked_entries_lock);

    for (i = 0; i < hooked_count; i++) {
        if (hooked_entries[i].table == table && hooked_entries[i].nr == nr) {
            patch_syscall_table(table, nr_max, nr, hooked_entries[i].orig);
            // Remove entry by swapping with last
            hooked_entries[i] = hooked_entries[--hooked_count];
            mutex_unlock(&hooked_entries_lock);
            pr_info("unhooked syscall %d\n", nr);
            return;
        }
    }

    mutex_unlock(&hooked_entries_lock);
    pr_warn("syscall %d not found in hooked entries\n", nr);
}

void ksu_syscall_table_hook(int nr, syscall_fn_t fn, syscall_fn_t *old)
{
    syscall_table_hook(ksu_syscall_table, __NR_syscalls, nr, fn, old);
}

void ksu_syscall_table_unhook(int nr)
{
    syscall_table_unhook(ksu_syscall_table, __NR_syscalls, nr);
}

static int __init find_ni_syscall_slots(syscall_fn_t *table, int nr_max, int *out_slots, int max_slots)
{
    unsigned long ni_syscall;
    int i, count = 0;

    if (!table || max_slots <= 0)
        return 0;

    ni_syscall = (unsigned long)ksu_resolve_symbol_for_functable_hook("__arm64_sys_ni_syscall");

    pr_info("sys_ni_syscall: 0x%lx\n", ni_syscall);

    if (!ni_syscall)
        return 0;

    for (i = 0; i < nr_max && count < max_slots; i++) {
        if ((unsigned long)table[i] == ni_syscall) {
            out_slots[count++] = i;
            pr_info("ni_syscall %d: %d\n", count, i);
        }
    }

    return count;
}

static int __init ksu_find_ni_syscall_slots(int *out_slots, int max_slots)
{
    return find_ni_syscall_slots(ksu_syscall_table, __NR_syscalls, out_slots, max_slots);
}

// Unified dispatcher: reads original NR from x8, dispatches to handler.
// Validates that syscallno matches our dispatcher slot (i.e. we redirected it),
// otherwise it's a spurious call — return -ENOSYS.
static long __nocfi ksu_syscall_dispatcher(const struct pt_regs *regs)
{
    if (regs->syscallno != ksu_dispatcher_nr)
        return -ENOSYS;

    int orig_nr = (int)PT_REGS_ORIG_SYSCALL(regs);

    if (regs->syscallno == orig_nr)
        return -ENOSYS;

    // Restore registers to original state before dispatching
    ((struct pt_regs *)regs)->syscallno = orig_nr;
    PT_REGS_ORIG_SYSCALL((struct pt_regs *)regs) = orig_nr;

    if (likely(orig_nr >= 0 && orig_nr < __NR_syscalls)) {
        ksu_syscall_hook_fn fn = READ_ONCE(syscall_hooks[orig_nr]);
        if (likely(fn))
            return fn(orig_nr, regs);
    }

    return -ENOSYS;
}

// Register a handler into the dispatcher's routing table.
// Does not modify the syscall table — the dispatcher slot is shared by all hooks.
int ksu_register_syscall_hook(int nr, ksu_syscall_hook_fn fn)
{
    if (nr < 0 || nr >= __NR_syscalls)
        return -EINVAL;
    if (READ_ONCE(syscall_hooks[nr])) {
        pr_warn("syscall hook for nr=%d already registered, skip\n", nr);
        return -EEXIST;
    }
    WRITE_ONCE(syscall_hooks[nr], fn);
    pr_info("registered syscall hook for nr=%d\n", nr);
    return 0;
}

// Remove a handler from the dispatcher's routing table.
// The syscall table is not touched — only the dispatcher stops routing this nr.
void ksu_unregister_syscall_hook(int nr)
{
    if (nr < 0 || nr >= __NR_syscalls)
        return;
    WRITE_ONCE(syscall_hooks[nr], NULL);
    pr_info("unregistered syscall hook for nr=%d\n", nr);
}

bool ksu_has_syscall_hook(int nr)
{
    if (nr < 0 || nr >= __NR_syscalls)
        return false;
    return READ_ONCE(syscall_hooks[nr]) != NULL;
}

#ifdef KSU_COMPAT_SYSCALL_HOOK
// Dispatcher for AArch32 tasks. The original syscall number is stashed in r7
// (the register that carries the syscall number in the AArch32 ABI).
static long __nocfi ksu_compat_syscall_dispatcher(const struct pt_regs *regs)
{
    if (regs->syscallno != ksu_compat_dispatcher_nr)
        return -ENOSYS;

    int orig_nr = (int)regs->__PT_COMPAT_ORIG_SYSCALL_REG;

    if (regs->syscallno == orig_nr)
        return -ENOSYS;

    // Restore registers to original state before dispatching
    ((struct pt_regs *)regs)->syscallno = orig_nr;
    ((struct pt_regs *)regs)->__PT_COMPAT_ORIG_SYSCALL_REG = orig_nr;

    if (likely(orig_nr >= 0 && orig_nr < __NR_compat_syscalls)) {
        ksu_syscall_hook_fn fn = READ_ONCE(compat_syscall_hooks[orig_nr]);
        if (likely(fn))
            return fn(orig_nr, regs);
    }

    return -ENOSYS;
}

// Unimplemented entries of both syscall tables point at the same __arm64_sys_ni_syscall.
// With Samsung RKP, ksu_patch_text() patches that function body instead of the table
// slot, so both ABIs end up in one handler: installing a separate compat dispatcher
// would replace the native one and every hooked 64-bit syscall would get -ENOSYS.
// Install this single handler in both tables and pick the dispatcher by task ABI.
static long __nocfi ksu_shared_syscall_dispatcher(const struct pt_regs *regs)
{
    if (is_compat_task())
        return ksu_compat_syscall_dispatcher(regs);

    return ksu_syscall_dispatcher(regs);
}

int ksu_register_compat_syscall_hook(int nr, ksu_syscall_hook_fn fn)
{
    if (nr < 0 || nr >= __NR_compat_syscalls)
        return -EINVAL;
    if (READ_ONCE(compat_syscall_hooks[nr])) {
        pr_warn("compat syscall hook for nr=%d already registered, skip\n", nr);
        return -EEXIST;
    }
    WRITE_ONCE(compat_syscall_hooks[nr], fn);
    pr_info("registered compat syscall hook for nr=%d\n", nr);
    return 0;
}

void ksu_unregister_compat_syscall_hook(int nr)
{
    if (nr < 0 || nr >= __NR_compat_syscalls)
        return;
    WRITE_ONCE(compat_syscall_hooks[nr], NULL);
    pr_info("unregistered compat syscall hook for nr=%d\n", nr);
}

bool ksu_has_compat_syscall_hook(int nr)
{
    if (nr < 0 || nr >= __NR_compat_syscalls)
        return false;
    return READ_ONCE(compat_syscall_hooks[nr]) != NULL;
}

void ksu_compat_syscall_table_hook(int nr, syscall_fn_t fn, syscall_fn_t *old)
{
    syscall_table_hook(ksu_compat_syscall_table, __NR_compat_syscalls, nr, fn, old);
}

void ksu_compat_syscall_table_unhook(int nr)
{
    syscall_table_unhook(ksu_compat_syscall_table, __NR_compat_syscalls, nr);
}

static void __init ksu_compat_syscall_hook_init(void)
{
    int ni_slot;

    memset(compat_syscall_hooks, 0, sizeof(compat_syscall_hooks));

    ksu_compat_syscall_table = (syscall_fn_t *)ksu_resolve_symbol_for_functable_hook("compat_sys_call_table");
    pr_info("compat_sys_call_table=0x%lx", (unsigned long)ksu_compat_syscall_table);

    if (!ksu_compat_syscall_table)
        return;

    if (find_ni_syscall_slots(ksu_compat_syscall_table, __NR_compat_syscalls, &ni_slot, 1) < 1) {
        pr_err("failed to find ni_syscall slot for compat dispatcher\n");
        return;
    }

    ksu_compat_dispatcher_nr = ni_slot;
    ksu_compat_syscall_table_hook(ksu_compat_dispatcher_nr, (syscall_fn_t)ksu_shared_syscall_dispatcher, NULL);
    pr_info("compat dispatcher installed at slot %d\n", ksu_compat_dispatcher_nr);
}
#endif /* KSU_COMPAT_SYSCALL_HOOK */

void __init ksu_syscall_hook_init(void)
{
    int ni_slot;

    memset(syscall_hooks, 0, sizeof(syscall_hooks));

    ksu_syscall_table = (syscall_fn_t *)ksu_resolve_symbol_for_functable_hook("sys_call_table");
    pr_info("sys_call_table=0x%lx", (unsigned long)ksu_syscall_table);

    if (!ksu_syscall_table)
        return;

    // Find one ni_syscall slot for the dispatcher
    if (ksu_find_ni_syscall_slots(&ni_slot, 1) < 1) {
        pr_err("failed to find ni_syscall slot for dispatcher\n");
        return;
    }

    ksu_dispatcher_nr = ni_slot;
#ifdef KSU_COMPAT_SYSCALL_HOOK
    ksu_syscall_table_hook(ksu_dispatcher_nr, (syscall_fn_t)ksu_shared_syscall_dispatcher, NULL);
    pr_info("dispatcher installed at slot %d\n", ksu_dispatcher_nr);
    ksu_compat_syscall_hook_init();
#else
    ksu_syscall_table_hook(ksu_dispatcher_nr, (syscall_fn_t)ksu_syscall_dispatcher, NULL);
    pr_info("dispatcher installed at slot %d\n", ksu_dispatcher_nr);
#endif
}

void __exit ksu_syscall_hook_exit(void)
{
    int i;

    if (!ksu_syscall_table)
        goto clear_state;

    // First, restore all patched syscall table entries while the dispatcher
    // and hook table are still intact, so in-flight syscalls see valid state.
    mutex_lock(&hooked_entries_lock);
    for (i = 0; i < hooked_count; i++) {
        int nr = hooked_entries[i].nr;
        syscall_fn_t orig = hooked_entries[i].orig;

        pr_info("restore syscall %d to 0x%lx\n", nr, (unsigned long)orig);
        if (ksu_patch_text(&hooked_entries[i].table[nr], &orig, sizeof(orig), KSU_PATCH_TEXT_FLUSH_DCACHE)) {
            pr_err("restore syscall %d failed\n", nr);
        }
    }
    hooked_count = 0;
    mutex_unlock(&hooked_entries_lock);

clear_state:
    // Now that the syscall table is restored, clear internal state.
    // At this point the tracepoint is already unregistered and synchronized
    // (done by ksu_syscall_hook_manager_exit before calling us), so no new
    // dispatches will occur.
    memset(syscall_hooks, 0, sizeof(syscall_hooks));
    ksu_dispatcher_nr = -1;
#ifdef KSU_COMPAT_SYSCALL_HOOK
    memset(compat_syscall_hooks, 0, sizeof(compat_syscall_hooks));
    ksu_compat_dispatcher_nr = -1;
#endif

    pr_info("all syscall hooks restored\n");
}

#endif /* __aarch64__ */
