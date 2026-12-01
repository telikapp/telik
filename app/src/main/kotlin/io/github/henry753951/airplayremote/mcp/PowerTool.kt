package io.github.henry753951.airplayremote.mcp

import io.github.henry753951.airplayremote.sleep.SleepTimer

/**
 * The `power` tool: the power state (spec 012) and the sleep timer of the Home screen (spec 015). It has no Android
 * code, so it has unit tests. [power] does status, on and off, and gives the text of the answer.
 */
internal fun powerTool(timer: SleepTimer, power: (String) -> String) = McpTool(
    "power",
    "TV power: status (with the sleep timer), off (standby now, network stays on if the TV allows it), on, " +
        "timer (standby after minutes, replaces the sleep timer) or cancel_timer.",
    listOf(
        "action?" to "enum(status|on|off|timer|cancel_timer):default status",
        "minutes?" to "integer:for timer, 1-$MAX_TIMER_MINUTES",
    ),
    action = true,
) { a ->
    val action = a.strOrNull("action") ?: "status"
    val minutes = a.intOrNull("minutes")
    // "off" with minutes means a delay. Without this check the TV would turn off at once.
    if (minutes != null && action != "timer") throw ToolError("minutes is only for action timer")
    when (action) {
        "status" -> ToolResult("${power(action)}; ${timerText(timer)}")
        "timer" -> {
            if (minutes == null || minutes !in 1..MAX_TIMER_MINUTES) throw ToolError("timer needs minutes from 1 to $MAX_TIMER_MINUTES")
            when (timer.start(minutes)) {
                SleepTimer.Start.STARTED -> ToolResult(timerText(timer))
                SleepTimer.Start.NO_ACCESS -> throw ToolError(NO_ACCESSIBILITY)
                SleepTimer.Start.STANDBY -> throw ToolError("the TV is in standby: the sleep timer needs a TV that is on")
            }
        }
        "cancel_timer" -> {
            timer.cancel()
            ToolResult(timerText(timer))
        }
        else -> ToolResult(power(action))
    }
}

private fun timerText(timer: SleepTimer) = "sleep timer: " + (timer.minutesLeft()?.let { "$it min left" } ?: "off")

private const val MAX_TIMER_MINUTES = 480

internal const val NO_ACCESSIBILITY =
    "Telik accessibility access is off. Turn it on in the TV settings: Accessibility > Telik."
