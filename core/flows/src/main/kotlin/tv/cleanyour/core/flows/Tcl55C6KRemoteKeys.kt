package tv.cleanyour.core.flows

import tv.cleanyour.core.model.DeviceFacts
import tv.cleanyour.core.model.PackageName
import tv.cleanyour.core.model.Snapshot
import tv.cleanyour.core.planner.TclGoogleTv
import tv.cleanyour.core.spec.LauncherConfigDoc
import tv.cleanyour.core.spec.HomeHelperKeys
import kotlinx.serialization.json.JsonPrimitive

/**
 * Remote key profiles for the two TCL Android 14 families in this fix.
 *
 * Android does not report the retail model in ro.product.model on these sets:
 * the 55C6K reports "Smart TV Pro" (G08), and the 32S4K reports "Smart TV" (G13).
 * Match the board/product fingerprint and the installed Live TV package instead
 * of looking for "55C6K" in DeviceFacts.model.
 *
 * Both remotes use keycode 83 for Settings and the TV/guide keycode 4001.
 * Their Live TV applications differ: com.tcl.tv on G08 and MediaTek's
 * com.mediatek.wwtv.tvcenter on G13.
 */
internal object Tcl55C6KRemoteKeys {
    private const val SETTINGS_KEYCODE = 83
    private const val TV_KEYCODE = 4001
    private const val G08_FINGERPRINT = "TCL/G08_4K_GB/G08:14/UTT2.250416.001"
    private const val G13_FINGERPRINT = "TCL/G13_2K_GB/G13:14/"
    private const val TCL_LIVE_TV = "com.tcl.tv"
    private const val MEDIATEK_LIVE_TV = "com.mediatek.wwtv.tvcenter"

    private enum class RemoteProfile(val liveTv: String) {
        G08(TCL_LIVE_TV),
        G13(MEDIATEK_LIVE_TV),
    }

    fun apply(
        doc: LauncherConfigDoc,
        facts: DeviceFacts,
        snapshot: Snapshot,
        liveTv: PackageName?,
    ): LauncherConfigDoc {
        val profile = profileOf(facts) ?: return doc
        if (!facts.hasGms ||
            facts.sdk != 34 ||
            !TclGoogleTv.applies(facts, snapshot) ||
            liveTv?.value != profile.liveTv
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
        if (existingTap != null && existingTap != profile.liveTv) return doc

        val settings = (doc.settingsKeyKeycodes.orEmpty() + SETTINGS_KEYCODE).distinct()
        val appKeys = if (existingTap == null) entries + "$TV_KEYCODE:${profile.liveTv}" else entries
        val unknown = LinkedHashMap(doc.unknown).apply { put(HomeHelperKeys.KEY_FILTER, JsonPrimitive(true)) }
        return doc.copy(settingsKeyKeycodes = settings, appKeys = appKeys, unknown = unknown)
    }

    private fun profileOf(facts: DeviceFacts): RemoteProfile? {
        if (!facts.brand.equals("TCL", ignoreCase = true) &&
            !facts.manufacturer.equals("TCL", ignoreCase = true)
        ) return null

        return when {
            facts.device.equals("G08", ignoreCase = true) &&
                facts.fingerprint.startsWith(G08_FINGERPRINT, ignoreCase = true) -> RemoteProfile.G08
            facts.device.equals("G13", ignoreCase = true) &&
                facts.fingerprint.startsWith(G13_FINGERPRINT, ignoreCase = true) -> RemoteProfile.G13
            else -> null
        }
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
