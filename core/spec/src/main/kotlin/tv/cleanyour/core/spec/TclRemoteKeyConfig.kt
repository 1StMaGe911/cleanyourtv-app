package tv.cleanyour.core.spec

import tv.cleanyour.core.model.PackageName
import java.util.regex.Pattern

/**
 * Pure phase-one merge for a future, explicitly verified TCL remote profile.
 *
 * This does not enable an accessibility service, choose key codes, or authorize a device.
 * Callers must supply codes verified for the exact remote/profile. Unknown app-key syntax
 * fails closed because it cannot be proven not to collide with one of those codes.
 */
object TclRemoteKeyConfig {
    private val NUMERIC_KEY = Pattern.compile("[0-9]{1,6}")
    sealed interface Result {
        data class Ready(val doc: LauncherConfigDoc) : Result
        data class Rejected(val reason: String) : Result
    }

    /**
     * Adds the Settings key and TV -> Live TV app mappings without replacing existing entries.
     * Existing identical mappings are idempotent. Conflicting or unparseable keycode entries
     * reject the whole merge and leave the input document untouched.
     */
    fun merge(
        doc: LauncherConfigDoc,
        settingsKeycodes: Set<Int>,
        tvKeycode: Int,
        liveTvPackage: PackageName,
    ): Result {
        if (settingsKeycodes.isEmpty() || settingsKeycodes.any { it <= 0 } || tvKeycode <= 0) {
            return Result.Rejected("Invalid remote keycode")
        }
        if ((settingsKeycodes + tvKeycode).any { it in ConfigCodecImpl.NAVIGATION_KEYCODES }) {
            return Result.Rejected("A remote navigation key cannot be reassigned")
        }
        if (tvKeycode in settingsKeycodes) {
            return Result.Rejected("The TV keycode conflicts with the Settings key")
        }

        val existingSettings = doc.settingsKeyKeycodes.orEmpty()
        val appEntries = doc.appKeys.orEmpty()
        val parsed = parseKeycodeEntries(appEntries)
            ?: return Result.Rejected("An existing app_keys entry has an unknown format")

        for (code in settingsKeycodes) {
            val target = parsed.anyTarget(code)
            if (target != null) return Result.Rejected("Settings keycode $code is already mapped to app/action $target")
        }
        if (tvKeycode in existingSettings) {
            return Result.Rejected("TV keycode $tvKeycode is already assigned to Settings")
        }

        val tvTarget = liveTvPackage.value
        val existingTvTarget = parsed.directTargets[tvKeycode]
        if (existingTvTarget != null && existingTvTarget != tvTarget) {
            return Result.Rejected("TV keycode $tvKeycode is already mapped to $existingTvTarget")
        }

        val settings = (existingSettings + settingsKeycodes).distinct()
        val keys = if (existingTvTarget == null) appEntries + "$tvKeycode:$tvTarget" else appEntries
        return Result.Ready(doc.copy(settingsKeyKeycodes = settings, appKeys = keys))
    }

    /**
     * The launcher has independent maps for tap, hold and front-of-app actions. A hold/front
     * target may intentionally differ from the tap target for the same keycode.
     */
    private data class ParsedAppKeys(
        val directTargets: Map<Int, String>,
        val holdTargets: Map<Int, String>,
        val frontTargets: Map<Int, String>,
    ) {
        fun anyTarget(code: Int): String? =
            directTargets[code] ?: holdTargets[code] ?: frontTargets[code]
    }

    private fun parseKeycodeEntries(entries: List<String>): ParsedAppKeys? {
        val direct = linkedMapOf<Int, String>()
        val hold = linkedMapOf<Int, String>()
        val front = linkedMapOf<Int, String>()
        for (raw in entries) {
            var entry = raw.trim()
            if (entry.isEmpty()) return null
            val namespace = when {
                entry.startsWith("hold:") -> {
                    entry = entry.removePrefix("hold:").trim()
                    hold
                }
                entry.startsWith("front:") -> {
                    entry = entry.removePrefix("front:").trim()
                    front
                }
                else -> direct
            }
            // RemoteKeys strips at most one prefix; nested prefixes are ignored by that parser.
            if (entry.startsWith("hold:") || entry.startsWith("front:")) return null
            if (entry.startsWith("scan:")) {
                val parts = entry.split(':', limit = 3)
                if (parts.size != 3 || !NUMERIC_KEY.matcher(parts[1].trim()).matches() || parts[1].trim().toIntOrNull()?.let { it > 0 } != true || parts[2].isBlank()) return null
                continue
            }
            val separator = entry.indexOf(':')
            if (separator <= 0 || separator == entry.lastIndex) return null
            val codeText = entry.substring(0, separator).trim()
            if (!NUMERIC_KEY.matcher(codeText).matches()) return null
            val code = codeText.toIntOrNull() ?: return null
            val target = entry.substring(separator + 1).trim()
            if (code !in 1..999999 || target.isEmpty()) return null
            val previous = namespace[code]
            if (previous != null && previous != target) return null
            namespace[code] = target
        }
        return ParsedAppKeys(direct, hold, front)
    }
}
