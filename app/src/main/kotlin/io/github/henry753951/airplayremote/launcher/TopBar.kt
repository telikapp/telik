package io.github.henry753951.airplayremote.launcher

/** 016: the top bar of the Home screen. */
object TopBar {
    /** The Telik pill drops its label first when the pills do not fit. [label] is 0 when not known yet. */
    fun telikIconOnly(viewport: Int, content: Int, iconOnly: Boolean, label: Int): Boolean = when {
        viewport <= 0 || content <= 0 -> iconOnly
        !iconOnly -> content > viewport
        label <= 0 -> true
        else -> content + label > viewport
    }
}
