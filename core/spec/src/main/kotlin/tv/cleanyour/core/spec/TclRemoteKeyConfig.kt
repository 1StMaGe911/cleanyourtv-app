package tv.cleanyour.core.spec

import tv.cleanyour.core.model.PackageName

/**
 * Pure phase-one merge for a future, explicitly verified TCL remote profile.
 *
 * This does not enable an accessibility service, choose key codes, or authorize a device.
 * Callers must supply codes verified for the exact remote/profile. Unknown app-key syntax
 * fails closed because it cannot be proven not to collide with one of those codes.
 */
object TclRemoteKeyConfig {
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
            val target = parsed.allTargets[code]
            if (target != null) return Result.Rejected("Settings keycode $code is already mapped to app/action $target")
        }
        if (tvKeycode in existingSettings) {
            return Result.Rejected("TV keycode $tvKeycode is already assigned to Settings")
        }

        val tvTarget = liveTvPackage.value
        val existingTvTarget = parsed.allTargets[tvKeycode]
        if (existingTvTarget != null && existingTvTarget != tvTarget) {
            return Result.Rejected("TV keycode $tvKeycode is already mapped to $existingTvTarget")
        }

        val settings = (existingSettings + settingsKeycodes).distinct()
        val keys = if (parsed.directTargets[tvKeycode] == null) appEntries + "$tvKeycode:$tvTarget" else appEntries
        return Result.Ready(doc.copy(settingsKeyKeycodes = settings, appKeys = keys))
    }

    /**
     * Returns numeric keycode -> target mappings. Scancode entries do not share the keycode
     * namespace. hold:/front: variants do share it and therefore participate in conflict checks.
     * Symbolic names and malformed entries are rejected: without Android KeyEvent resolution here,
     * silently assuming they are unrelated could overwrite a physical button mapping.
     */
    private data class ParsedAppKeys(
        val allTargets: Map<Int, String>,
        val directTargets: Map<Int, String>,
    )

    private fun parseKeycodeEntries(entries: List<String>): ParsedAppKeys? {
        val all = linkedMapOf<Int, String>()
        val direct = linkedMapOf<Int, String>()
        for (raw in entries) {
            var entry = raw.trim()
            if (entry.isEmpty()) return null
            var prefixed = false
            while (entry.startsWith("hold:") || entry.startsWith("front:")) {
                prefixed = true
                entry = entry.substringAfter(':').trim()
            }
            if (entry.startsWith("scan:")) {
                val parts = entry.split(':', limit = 3)
                if (parts.size != 3 || parts[1].toIntOrNull()?.let { it in 1..999999 } != true || parts[2].isBlank()) return null
                continue
            }
            val separator = entry.indexOf(':')
            if (separator <= 0 || separator == entry.lastIndex) return null
            val code = entry.substring(0, separator).trim().toIntOrNull() ?: return null
            val target = entry.substring(separator + 1).trim()
            if (code !in 1..999999 || target.isEmpty()) return null
            val previous = all[code]
            if (previous != null && previous != target) return null
            all[code] = target
            if (!prefixed) {
                val directPrevious = direct[code]
                if (directPrevious != null && directPrevious != target) return null
                direct[code] = target
            }
        }
        return ParsedAppKeys(all, direct)
    }
}
