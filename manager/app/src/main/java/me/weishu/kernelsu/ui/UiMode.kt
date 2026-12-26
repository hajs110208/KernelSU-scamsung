package me.weishu.kernelsu.ui

import androidx.compose.runtime.staticCompositionLocalOf

enum class UiMode(val value: String, val displayName: String) {
    Miuix("miuix", "Miuix"),
    Material("material", "Material"),

    /** Shares the Miuix screens; colors and key components are restyled in `ui/component/oneui`. */
    OneUi("oneui", "One UI");

    /** Whether this mode is rendered by the `*Miuix` screens and themed through `MiuixTheme`. */
    val usesMiuixScreens: Boolean get() = this != Material

    companion object {
        fun fromValue(value: String): UiMode = entries.find { it.value == value } ?: Miuix

        val DEFAULT_VALUE = Miuix.value
    }
}

val LocalUiMode = staticCompositionLocalOf { UiMode.Miuix }
