package io.github.henry753951.airplayremote.launcher.ui

/** Spec 034 US7: the first screen shows one row at the bottom, as the dock of Apple TV. All sizes are in dp. */
internal object DockRules {
    private const val SAFE = 30
    private const val TOP_BAR = 48
    private const val ROW = 128
    /** The part of a row under its tiles. It can go past the lower edge of the screen, because it holds no tile. */
    private const val ROW_END = 26
    private const val TITLE = 32
    private const val MIN = 124

    /** The height of the title area that puts the last of [rows] at the lower safe edge of the screen. */
    fun shelfHeight(screen: Int, rows: Int, titled: Boolean): Int {
        val dock = rows * ROW - ROW_END + if (titled) TITLE else 0
        return (screen - SAFE - TOP_BAR - dock - SAFE).coerceAtLeast(MIN)
    }
}
