package io.github.henry753951.airplayremote.ancs

import java.util.UUID

/**
 * Apple Media Service (AMS): the byte formats only, with no Android code (spec 019).
 * Reference: Apple, "Apple Media Service Reference", the Remote Command, Entity Update and Entity Attribute
 * characteristics.
 */
object Ams {
    val SERVICE: UUID = UUID.fromString("89D3502B-0F36-433A-8EF4-C502AD55F8DC")
    val REMOTE_COMMAND: UUID = UUID.fromString("9B3C81D8-57B1-4A8A-B8DF-0E56F7CA51C2")
    val ENTITY_UPDATE: UUID = UUID.fromString("2F7CABCE-808D-411F-9A0C-BB92BA96C102")
    val ENTITY_ATTRIBUTE: UUID = UUID.fromString("C6B2F38C-23AB-46D8-A6AB-A3A870BBD5D7")

    const val CMD_PLAY = 0
    const val CMD_PAUSE = 1
    const val CMD_TOGGLE = 2
    const val CMD_NEXT = 3
    const val CMD_PREVIOUS = 4
    const val CMD_VOLUME_UP = 5
    const val CMD_VOLUME_DOWN = 6
    const val CMD_REPEAT = 7
    const val CMD_SHUFFLE = 8
    const val CMD_SKIP_FORWARD = 9
    const val CMD_SKIP_BACKWARD = 10
    const val CMD_LIKE = 11
    const val CMD_DISLIKE = 12
    const val CMD_BOOKMARK = 13

    const val ENTITY_PLAYER = 0
    const val ENTITY_QUEUE = 1
    const val ENTITY_TRACK = 2

    const val PLAYER_NAME = 0
    const val PLAYER_PLAYBACK = 1
    const val PLAYER_VOLUME = 2

    const val TRACK_ARTIST = 0
    const val TRACK_ALBUM = 1
    const val TRACK_TITLE = 2
    const val TRACK_DURATION = 3

    const val STATE_PAUSED = 0
    const val STATE_PLAYING = 1
    const val STATE_REWINDING = 2
    const val STATE_FAST_FORWARDING = 3

    private const val FLAG_TRUNCATED = 1

    /** The volume steps of the iPhone. Find iPhone sends this number of Volume Up commands (plan D5). */
    const val VOLUME_STEPS = 16

    /** One Entity Update packet. [truncated]: the full value is longer, read it from Entity Attribute (plan D2). */
    data class Update(val entity: Int, val attribute: Int, val truncated: Boolean, val value: String)

    /** The playback information of the player: "state,rate,elapsed". */
    data class Playback(val state: Int, val rate: Float, val elapsed: Double)

    /** What plays on the iPhone. An empty [player] means that no media app is active. */
    data class Media(
        val player: String = "",
        val state: Int = STATE_PAUSED,
        val rate: Float = 0f,
        val elapsed: Double = 0.0,
        /** 0 to 1, or -1 before the first update. */
        val volume: Float = -1f,
        val artist: String = "",
        val album: String = "",
        val title: String = "",
        val durationS: Double = 0.0,
        /** The commands that the player supports now. */
        val commands: Set<Int> = emptySet(),
    ) {
        val playing get() = state != STATE_PAUSED

        /** The Home card shows the iPhone only with an active player and a title (spec FR-002). */
        val showsOnHome get() = player.isNotBlank() && title.isNotBlank()

        fun can(command: Int) = command in commands

        /** The command for Play or Pause: Toggle when the player has it, else the command for the current state. */
        fun playPauseCommand() = when {
            commands.isEmpty() || can(CMD_TOGGLE) -> CMD_TOGGLE
            playing -> CMD_PAUSE
            else -> CMD_PLAY
        }

        fun with(u: Update): Media = when (u.entity) {
            ENTITY_PLAYER -> when (u.attribute) {
                // No active player: the old track goes away with it.
                PLAYER_NAME -> if (u.value.isBlank()) Media(volume = volume, commands = commands) else copy(player = u.value)
                PLAYER_PLAYBACK -> parsePlayback(u.value)?.let { copy(state = it.state, rate = it.rate, elapsed = it.elapsed) } ?: this
                PLAYER_VOLUME -> u.value.toFloatOrNull()?.let { copy(volume = it) } ?: this
                else -> this
            }
            ENTITY_TRACK -> when (u.attribute) {
                TRACK_ARTIST -> copy(artist = u.value)
                TRACK_ALBUM -> copy(album = u.value)
                TRACK_TITLE -> copy(title = u.value)
                TRACK_DURATION -> copy(durationS = u.value.toDoubleOrNull() ?: 0.0)
                else -> this
            }
            else -> this
        }
    }

    /** The Entity Update command that subscribes to the [attributes] of [entity]. */
    fun subscribe(entity: Int, vararg attributes: Int): ByteArray =
        ByteArray(1 + attributes.size) { if (it == 0) entity.toByte() else attributes[it - 1].toByte() }

    /** The Entity Attribute command that selects the attribute to read next. */
    fun select(entity: Int, attribute: Int): ByteArray = byteArrayOf(entity.toByte(), attribute.toByte())

    /** The Remote Command value of [command]. */
    fun command(command: Int): ByteArray = byteArrayOf(command.toByte())

    fun parseUpdate(b: ByteArray): Update? {
        if (b.size < 3) return null
        return Update(b.u8(0), b.u8(1), b.u8(2) and FLAG_TRUNCATED != 0, String(b, 3, b.size - 3, Charsets.UTF_8))
    }

    /** A Remote Command notification: the ids of the commands that the player supports now. */
    fun parseCommands(b: ByteArray): Set<Int> = b.map { it.toInt() and 0xFF }.toSet()

    /** "1,1.0,12.345" to a [Playback]. An empty value or a bad value gives null. */
    fun parsePlayback(s: String): Playback? {
        val p = s.split(',')
        if (p.size < 3) return null
        val state = p[0].trim().toIntOrNull() ?: return null
        return Playback(state, p[1].trim().toFloatOrNull() ?: 0f, p[2].trim().toDoubleOrNull() ?: 0.0)
    }

    /** The commands of Find iPhone (plan D5): volume up to the top, then play. */
    fun findCommands(): List<Int> = List(VOLUME_STEPS) { CMD_VOLUME_UP } + CMD_PLAY

    private fun ByteArray.u8(i: Int) = this[i].toInt() and 0xFF
}
