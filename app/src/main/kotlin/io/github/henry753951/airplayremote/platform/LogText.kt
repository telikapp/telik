package io.github.henry753951.airplayremote.platform

/** Texts for the log. The log holds names and numbers only: no title, no address of a video (constitution, privacy). */
object LogText {
    fun track(title: String?, artist: String?, durationMs: Long): String =
        "Track: title=${title.orEmpty().length} artist=${artist.orEmpty().length} chars, ${durationMs / 1000} s"

    /** The scheme of an address only. The path and the query can have a token of the user. */
    fun video(url: String, startSeconds: Float): String {
        val scheme = url.substringBefore("://", "").takeIf { s -> s.isNotEmpty() && s.all(Char::isLetterOrDigit) } ?: "unknown"
        return "AirPlay Video play: $scheme @ ${startSeconds}s"
    }
}
