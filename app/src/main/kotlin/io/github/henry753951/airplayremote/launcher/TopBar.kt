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

    /** The sizes from the layout callbacks. They come in any order, so the full Telik pill is the widest one seen. */
    class Fit {
        var iconOnly = false
            private set
        private var viewport = 0
        private var content = 0
        private var telikFull = 0
        private var telikNow = 0

        fun viewport(width: Int): Boolean { viewport = width; return update() }

        fun content(width: Int): Boolean { content = width; return update() }

        fun telik(width: Int): Boolean {
            telikFull = maxOf(telikFull, width)
            telikNow = width
            return update()
        }

        private fun update(): Boolean {
            iconOnly = telikIconOnly(viewport, content, iconOnly, telikFull - telikNow)
            return iconOnly
        }
    }
}
