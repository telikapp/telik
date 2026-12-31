package io.github.henry753951.airplayremote.launcher.ui

/**
 * The OK key on one tile. A press starts with a key down on this tile, because after a long OK opens a menu the
 * key up goes to the first menu item. That key up must not press the item, and the next OK on the tile must work.
 */
class OkPress {
    private var down = false
    private var long = false

    /** Gives true when this event is the start of a long press. */
    fun down(repeat: Int, isLong: Boolean, hasLong: Boolean): Boolean {
        if (repeat == 0) { down = true; long = false }
        if (!down || !isLong || !hasLong || long) return false
        long = true
        return true
    }

    /** Gives true when the key up ends a short press. */
    fun up(): Boolean = (down && !long).also { down = false; long = false }
}
