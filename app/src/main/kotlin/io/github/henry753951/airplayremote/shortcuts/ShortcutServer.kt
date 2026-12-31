package io.github.henry753951.airplayremote.shortcuts

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import dev.tvhomekit.MessageBanner
import io.github.henry753951.airplayremote.mcp.McpHttp
import io.github.henry753951.airplayremote.platform.DeadlineInput
import io.github.henry753951.airplayremote.platform.SocketServer
import java.net.Socket

/**
 * Local HTTP endpoint for Siri Shortcuts (spec 006 US7). Off by default (FR-010). One thread takes
 * the requests in order. The log has the path and the status only, never the token or a message.
 */
class ShortcutServer(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val server = SocketServer(TAG, workers = 2) { client ->
        serve(client, { ShortcutToken.get(context) }) { action -> main.post { run(action) } }
    }

    fun start() {
        if (server.start(ShortcutApi.PORT)) Log.i(TAG, "listening on ${ShortcutApi.PORT}")
    }

    fun stop() = server.stop()

    private fun run(action: ShortcutAction) {
        when (action) {
            is ShortcutAction.Open -> {
                val pm = context.packageManager
                val intent = pm.getLeanbackLaunchIntentForPackage(action.packageName) ?: pm.getLaunchIntentForPackage(action.packageName)
                intent?.let { start(it.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)) }
            }
            is ShortcutAction.Input -> {
                val tv = context.getSystemService(TvInputManager::class.java)
                val hdmi = runCatching { tv.tvInputList }.getOrDefault(emptyList())
                    .filter { it.isPassthroughInput && it.type == TvInputInfo.TYPE_HDMI }
                    .sortedBy { it.loadLabel(context).toString() }
                hdmi.getOrNull(action.number - 1)?.let {
                    start(Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(it.id)))
                }
            }
            is ShortcutAction.Message -> MessageBanner.show(context, action.text, 8_000)
            is ShortcutAction.Key -> when (action.name) {
                "home" -> start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
                "back" -> key(KeyEvent.KEYCODE_BACK, media = false)
                "play" -> key(KeyEvent.KEYCODE_MEDIA_PLAY)
                "pause" -> key(KeyEvent.KEYCODE_MEDIA_PAUSE)
                "next" -> key(KeyEvent.KEYCODE_MEDIA_NEXT)
                "previous" -> key(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
        }
    }

    private fun start(intent: Intent) {
        io.github.henry753951.airplayremote.remote.TvLaunch.start(context, intent)
    }

    private fun key(code: Int, media: Boolean = true) {
        if (!media) {
            io.github.henry753951.airplayremote.remote.input.RemoteAccessibilityService.instance
                ?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            return
        }
        val audio = context.getSystemService(AudioManager::class.java)
        val now = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    internal companion object {
        private const val TAG = "ShortcutServer"
        private const val READ_MS = 5_000L

        /** Answers one client and gives the action of a correct request to [run]. */
        fun serve(client: Socket, token: () -> String, run: (ShortcutAction) -> Unit) {
            if (!McpHttp.isLocal(client.inetAddress)) return
            val request = try {
                McpHttp.read(DeadlineInput.buffered(client, READ_MS))
            } catch (e: McpHttp.BadRequest) {
                return reply(client, e.status, "bad request")
            }
            val target = if (request.query.isEmpty()) request.path else "${request.path}?${request.query}"
            when (val result = ShortcutApi.parse(request.method, target, request.header("authorization"), token())) {
                is ShortcutApi.Result.Error -> {
                    Log.i(TAG, "${request.path} -> ${result.status}")
                    reply(client, result.status, result.reason)
                }
                is ShortcutApi.Result.Ok -> {
                    Log.i(TAG, "${request.path} -> 200")
                    run(result.action)
                    reply(client, 200, "ok")
                }
            }
        }

        private fun reply(client: Socket, status: Int, text: String) {
            client.getOutputStream().apply {
                write(McpHttp.response(status, "{\"status\":$status,\"result\":\"$text\"}"))
                flush()
            }
        }
    }
}

/** The token lives outside the main settings, so the settings list of adb does not show it. */
object ShortcutToken {
    private const val FILE = "shortcuts"
    private const val KEY = "token"

    fun get(context: Context): String {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs.getString(KEY, null)?.let { return it }
        return renew(context)
    }

    fun renew(context: Context): String {
        val token = ShortcutApi.newToken()
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, token).apply()
        return token
    }
}
