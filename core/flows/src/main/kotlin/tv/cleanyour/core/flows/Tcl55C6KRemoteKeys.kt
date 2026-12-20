package tv.cleanyour.core.flows

import tv.cleanyour.core.model.DeviceFacts
import tv.cleanyour.core.model.PackageName
import tv.cleanyour.core.model.Snapshot
import tv.cleanyour.core.planner.TclGoogleTv
import tv.cleanyour.core.spec.LauncherConfigDoc

/**
 * Remote profile for the TCL 55C6K G08 Google TV.
 *
 * The G08 TCL examples use KEYCODE_NOTIFICATION (83) for the gear button, while the
 * 55C6K G08 field report identifies the TV/CH key as vendor keycode 4001. The launcher
 * already handles KEYCODE_SETTINGS (176) without configuration; this adds the G08
 * notification-key variant and maps the TV key to the installed TCL Live TV app.
 *
 * Deliberately model-scoped: these vendor codes are not assumed for every TCL remote.
 */
internal object Tcl55C6KRemoteKeys {
    private const val MODEL = "55C6K"
    private const val DEVICE = "G08"
    private const val SETTINGS_KEYCODE = 83
    private const val TV_KEYCODE = 4001
    private const val TCL_LIVE_TV = "com.tcl.tv"

    fun apply(
        doc: LauncherConfigDoc,
        facts: DeviceFacts,
        snapshot: Snapshot,
        liveTv: PackageName?,
    ): LauncherConfigDoc {
        if (!facts.hasGms ||
            !facts.model.contains(MODEL, ignoreCase = true) ||
            !facts.device.equals(DEVICE, ignoreCase = true) ||
            !TclGoogleTv.applies(facts, snapshot) ||
            liveTv?.value != TCL_LIVE_TV
        ) return doc

        val entries = doc.appKeys.orEmpty()
        // Settings is checked before app_keys by HomeKeyService, so any existing keycode
        // mapping in any namespace would be shadowed by this Settings mapping.
        if (entries.any { appKeyCode(it) == SETTINGS_KEYCODE }) return doc
        if (TV_KEYCODE in doc.settingsKeyKeycodes.orEmpty()) return doc

        // A tap mapping is separate from hold:/front:. Preserve those intentional actions.
        val existingTap = entries.firstNotNullOfOrNull { entry ->
            val text = entry.trim()
            if (text.startsWith("hold:") || text.startsWith("front:") || text.startsWith("scan:")) null
            else appKeyCode(text)?.let { code -> if (code == TV_KEYCODE) text.substringAfter(':', "") else null }
        }
        if (existingTap != null && existingTap != TCL_LIVE_TV) return doc

        val settings = (doc.settingsKeyKeycodes.orEmpty() + SETTINGS_KEYCODE).distinct()
        val appKeys = if (existingTap == null) entries + "$TV_KEYCODE:$TCL_LIVE_TV" else entries
        return doc.copy(settingsKeyKeycodes = settings, appKeys = appKeys)
    }

    private fun appKeyCode(raw: String): Int? {
        var entry = raw.trim()
        if (entry.startsWith("hold:")) entry = entry.removePrefix("hold:").trim()
        else if (entry.startsWith("front:")) entry = entry.removePrefix("front:").trim()
        if (entry.startsWith("scan:")) return null
        val key = entry.substringBefore(':', "")
        return key.toIntOrNull() ?: when (key) {
            "KEYCODE_NOTIFICATION" -> SETTINGS_KEYCODE
            else -> null
        }
    }
}
