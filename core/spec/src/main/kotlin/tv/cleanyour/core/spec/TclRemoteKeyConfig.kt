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
    // HomeKeyService always treats Android KEYCODE_SETTINGS (176) as Settings,
    // even when it is not listed in settings_key_keycodes.
    private const val KEYCODE_SETTINGS = 176
    private val NUMERIC_KEY = Pattern.compile("[0-9]{1,6}")
    // Android KeyEvent names and numeric values from AOSP; unknown/newer names fail closed.
    private val KEYCODE_NAMES = mapOf(
        "KEYCODE_SOFT_LEFT" to 1, "KEYCODE_SOFT_RIGHT" to 2, "KEYCODE_HOME" to 3, "KEYCODE_BACK" to 4,
        "KEYCODE_CALL" to 5, "KEYCODE_ENDCALL" to 6, "KEYCODE_0" to 7, "KEYCODE_1" to 8,
        "KEYCODE_2" to 9, "KEYCODE_3" to 10, "KEYCODE_4" to 11, "KEYCODE_5" to 12,
        "KEYCODE_6" to 13, "KEYCODE_7" to 14, "KEYCODE_8" to 15, "KEYCODE_9" to 16,
        "KEYCODE_STAR" to 17, "KEYCODE_POUND" to 18, "KEYCODE_DPAD_UP" to 19, "KEYCODE_DPAD_DOWN" to 20,
        "KEYCODE_DPAD_LEFT" to 21, "KEYCODE_DPAD_RIGHT" to 22, "KEYCODE_DPAD_CENTER" to 23, "KEYCODE_VOLUME_UP" to 24,
        "KEYCODE_VOLUME_DOWN" to 25, "KEYCODE_POWER" to 26, "KEYCODE_CAMERA" to 27, "KEYCODE_CLEAR" to 28,
        "KEYCODE_A" to 29, "KEYCODE_B" to 30, "KEYCODE_C" to 31, "KEYCODE_D" to 32,
        "KEYCODE_E" to 33, "KEYCODE_F" to 34, "KEYCODE_G" to 35, "KEYCODE_H" to 36,
        "KEYCODE_I" to 37, "KEYCODE_J" to 38, "KEYCODE_K" to 39, "KEYCODE_L" to 40,
        "KEYCODE_M" to 41, "KEYCODE_N" to 42, "KEYCODE_O" to 43, "KEYCODE_P" to 44,
        "KEYCODE_Q" to 45, "KEYCODE_R" to 46, "KEYCODE_S" to 47, "KEYCODE_T" to 48,
        "KEYCODE_U" to 49, "KEYCODE_V" to 50, "KEYCODE_W" to 51, "KEYCODE_X" to 52,
        "KEYCODE_Y" to 53, "KEYCODE_Z" to 54, "KEYCODE_COMMA" to 55, "KEYCODE_PERIOD" to 56,
        "KEYCODE_ALT_LEFT" to 57, "KEYCODE_ALT_RIGHT" to 58, "KEYCODE_SHIFT_LEFT" to 59, "KEYCODE_SHIFT_RIGHT" to 60,
        "KEYCODE_TAB" to 61, "KEYCODE_SPACE" to 62, "KEYCODE_SYM" to 63, "KEYCODE_EXPLORER" to 64,
        "KEYCODE_ENVELOPE" to 65, "KEYCODE_ENTER" to 66, "KEYCODE_DEL" to 67, "KEYCODE_GRAVE" to 68,
        "KEYCODE_MINUS" to 69, "KEYCODE_EQUALS" to 70, "KEYCODE_LEFT_BRACKET" to 71, "KEYCODE_RIGHT_BRACKET" to 72,
        "KEYCODE_BACKSLASH" to 73, "KEYCODE_SEMICOLON" to 74, "KEYCODE_APOSTROPHE" to 75, "KEYCODE_SLASH" to 76,
        "KEYCODE_AT" to 77, "KEYCODE_NUM" to 78, "KEYCODE_HEADSETHOOK" to 79, "KEYCODE_FOCUS" to 80,
        "KEYCODE_PLUS" to 81, "KEYCODE_MENU" to 82, "KEYCODE_NOTIFICATION" to 83, "KEYCODE_SEARCH" to 84,
        "KEYCODE_MEDIA_PLAY_PAUSE" to 85, "KEYCODE_MEDIA_STOP" to 86, "KEYCODE_MEDIA_NEXT" to 87, "KEYCODE_MEDIA_PREVIOUS" to 88,
        "KEYCODE_MEDIA_REWIND" to 89, "KEYCODE_MEDIA_FAST_FORWARD" to 90, "KEYCODE_MUTE" to 91, "KEYCODE_PAGE_UP" to 92,
        "KEYCODE_PAGE_DOWN" to 93, "KEYCODE_PICTSYMBOLS" to 94, "KEYCODE_SWITCH_CHARSET" to 95, "KEYCODE_BUTTON_A" to 96,
        "KEYCODE_BUTTON_B" to 97, "KEYCODE_BUTTON_C" to 98, "KEYCODE_BUTTON_X" to 99, "KEYCODE_BUTTON_Y" to 100,
        "KEYCODE_BUTTON_Z" to 101, "KEYCODE_BUTTON_L1" to 102, "KEYCODE_BUTTON_R1" to 103, "KEYCODE_BUTTON_L2" to 104,
        "KEYCODE_BUTTON_R2" to 105, "KEYCODE_BUTTON_THUMBL" to 106, "KEYCODE_BUTTON_THUMBR" to 107, "KEYCODE_BUTTON_START" to 108,
        "KEYCODE_BUTTON_SELECT" to 109, "KEYCODE_BUTTON_MODE" to 110, "KEYCODE_ESCAPE" to 111, "KEYCODE_FORWARD_DEL" to 112,
        "KEYCODE_CTRL_LEFT" to 113, "KEYCODE_CTRL_RIGHT" to 114, "KEYCODE_CAPS_LOCK" to 115, "KEYCODE_SCROLL_LOCK" to 116,
        "KEYCODE_META_LEFT" to 117, "KEYCODE_META_RIGHT" to 118, "KEYCODE_FUNCTION" to 119, "KEYCODE_SYSRQ" to 120,
        "KEYCODE_BREAK" to 121, "KEYCODE_MOVE_HOME" to 122, "KEYCODE_MOVE_END" to 123, "KEYCODE_INSERT" to 124,
        "KEYCODE_FORWARD" to 125, "KEYCODE_MEDIA_PLAY" to 126, "KEYCODE_MEDIA_PAUSE" to 127, "KEYCODE_MEDIA_CLOSE" to 128,
        "KEYCODE_MEDIA_EJECT" to 129, "KEYCODE_MEDIA_RECORD" to 130, "KEYCODE_F1" to 131, "KEYCODE_F2" to 132,
        "KEYCODE_F3" to 133, "KEYCODE_F4" to 134, "KEYCODE_F5" to 135, "KEYCODE_F6" to 136,
        "KEYCODE_F7" to 137, "KEYCODE_F8" to 138, "KEYCODE_F9" to 139, "KEYCODE_F10" to 140,
        "KEYCODE_F11" to 141, "KEYCODE_F12" to 142, "KEYCODE_NUM_LOCK" to 143, "KEYCODE_NUMPAD_0" to 144,
        "KEYCODE_NUMPAD_1" to 145, "KEYCODE_NUMPAD_2" to 146, "KEYCODE_NUMPAD_3" to 147, "KEYCODE_NUMPAD_4" to 148,
        "KEYCODE_NUMPAD_5" to 149, "KEYCODE_NUMPAD_6" to 150, "KEYCODE_NUMPAD_7" to 151, "KEYCODE_NUMPAD_8" to 152,
        "KEYCODE_NUMPAD_9" to 153, "KEYCODE_NUMPAD_DIVIDE" to 154, "KEYCODE_NUMPAD_MULTIPLY" to 155, "KEYCODE_NUMPAD_SUBTRACT" to 156,
        "KEYCODE_NUMPAD_ADD" to 157, "KEYCODE_NUMPAD_DOT" to 158, "KEYCODE_NUMPAD_COMMA" to 159, "KEYCODE_NUMPAD_ENTER" to 160,
        "KEYCODE_NUMPAD_EQUALS" to 161, "KEYCODE_NUMPAD_LEFT_PAREN" to 162, "KEYCODE_NUMPAD_RIGHT_PAREN" to 163, "KEYCODE_VOLUME_MUTE" to 164,
        "KEYCODE_INFO" to 165, "KEYCODE_CHANNEL_UP" to 166, "KEYCODE_CHANNEL_DOWN" to 167, "KEYCODE_ZOOM_IN" to 168,
        "KEYCODE_ZOOM_OUT" to 169, "KEYCODE_TV" to 170, "KEYCODE_WINDOW" to 171, "KEYCODE_GUIDE" to 172,
        "KEYCODE_DVR" to 173, "KEYCODE_BOOKMARK" to 174, "KEYCODE_CAPTIONS" to 175, "KEYCODE_SETTINGS" to 176,
        "KEYCODE_TV_POWER" to 177, "KEYCODE_TV_INPUT" to 178, "KEYCODE_STB_POWER" to 179, "KEYCODE_STB_INPUT" to 180,
        "KEYCODE_AVR_POWER" to 181, "KEYCODE_AVR_INPUT" to 182, "KEYCODE_PROG_RED" to 183, "KEYCODE_PROG_GREEN" to 184,
        "KEYCODE_PROG_YELLOW" to 185, "KEYCODE_PROG_BLUE" to 186, "KEYCODE_APP_SWITCH" to 187, "KEYCODE_BUTTON_1" to 188,
        "KEYCODE_BUTTON_2" to 189, "KEYCODE_BUTTON_3" to 190, "KEYCODE_BUTTON_4" to 191, "KEYCODE_BUTTON_5" to 192,
        "KEYCODE_BUTTON_6" to 193, "KEYCODE_BUTTON_7" to 194, "KEYCODE_BUTTON_8" to 195, "KEYCODE_BUTTON_9" to 196,
        "KEYCODE_BUTTON_10" to 197, "KEYCODE_BUTTON_11" to 198, "KEYCODE_BUTTON_12" to 199, "KEYCODE_BUTTON_13" to 200,
        "KEYCODE_BUTTON_14" to 201, "KEYCODE_BUTTON_15" to 202, "KEYCODE_BUTTON_16" to 203, "KEYCODE_LANGUAGE_SWITCH" to 204,
        "KEYCODE_MANNER_MODE" to 205, "KEYCODE_3D_MODE" to 206, "KEYCODE_CONTACTS" to 207, "KEYCODE_CALENDAR" to 208,
        "KEYCODE_MUSIC" to 209, "KEYCODE_CALCULATOR" to 210, "KEYCODE_ZENKAKU_HANKAKU" to 211, "KEYCODE_EISU" to 212,
        "KEYCODE_MUHENKAN" to 213, "KEYCODE_HENKAN" to 214, "KEYCODE_KATAKANA_HIRAGANA" to 215, "KEYCODE_YEN" to 216,
        "KEYCODE_RO" to 217, "KEYCODE_KANA" to 218, "KEYCODE_ASSIST" to 219, "KEYCODE_BRIGHTNESS_DOWN" to 220,
        "KEYCODE_BRIGHTNESS_UP" to 221, "KEYCODE_MEDIA_AUDIO_TRACK" to 222, "KEYCODE_SLEEP" to 223, "KEYCODE_WAKEUP" to 224,
        "KEYCODE_PAIRING" to 225, "KEYCODE_MEDIA_TOP_MENU" to 226, "KEYCODE_11" to 227, "KEYCODE_12" to 228,
        "KEYCODE_LAST_CHANNEL" to 229, "KEYCODE_TV_DATA_SERVICE" to 230, "KEYCODE_VOICE_ASSIST" to 231, "KEYCODE_TV_RADIO_SERVICE" to 232,
        "KEYCODE_TV_TELETEXT" to 233, "KEYCODE_TV_NUMBER_ENTRY" to 234, "KEYCODE_TV_TERRESTRIAL_ANALOG" to 235, "KEYCODE_TV_TERRESTRIAL_DIGITAL" to 236,
        "KEYCODE_TV_SATELLITE" to 237, "KEYCODE_TV_SATELLITE_BS" to 238, "KEYCODE_TV_SATELLITE_CS" to 239, "KEYCODE_TV_SATELLITE_SERVICE" to 240,
        "KEYCODE_TV_NETWORK" to 241, "KEYCODE_TV_ANTENNA_CABLE" to 242, "KEYCODE_TV_INPUT_HDMI_1" to 243, "KEYCODE_TV_INPUT_HDMI_2" to 244,
        "KEYCODE_TV_INPUT_HDMI_3" to 245, "KEYCODE_TV_INPUT_HDMI_4" to 246, "KEYCODE_TV_INPUT_COMPOSITE_1" to 247, "KEYCODE_TV_INPUT_COMPOSITE_2" to 248,
        "KEYCODE_TV_INPUT_COMPONENT_1" to 249, "KEYCODE_TV_INPUT_COMPONENT_2" to 250, "KEYCODE_TV_INPUT_VGA_1" to 251, "KEYCODE_TV_AUDIO_DESCRIPTION" to 252,
        "KEYCODE_TV_AUDIO_DESCRIPTION_MIX_UP" to 253, "KEYCODE_TV_AUDIO_DESCRIPTION_MIX_DOWN" to 254, "KEYCODE_TV_ZOOM_MODE" to 255, "KEYCODE_TV_CONTENTS_MENU" to 256,
        "KEYCODE_TV_MEDIA_CONTEXT_MENU" to 257, "KEYCODE_TV_TIMER_PROGRAMMING" to 258, "KEYCODE_HELP" to 259, "KEYCODE_NAVIGATE_PREVIOUS" to 260,
        "KEYCODE_NAVIGATE_NEXT" to 261, "KEYCODE_NAVIGATE_IN" to 262, "KEYCODE_NAVIGATE_OUT" to 263, "KEYCODE_STEM_PRIMARY" to 264,
        "KEYCODE_STEM_1" to 265, "KEYCODE_STEM_2" to 266, "KEYCODE_STEM_3" to 267, "KEYCODE_DPAD_UP_LEFT" to 268,
        "KEYCODE_DPAD_DOWN_LEFT" to 269, "KEYCODE_DPAD_UP_RIGHT" to 270, "KEYCODE_DPAD_DOWN_RIGHT" to 271, "KEYCODE_MEDIA_SKIP_FORWARD" to 272,
        "KEYCODE_MEDIA_SKIP_BACKWARD" to 273, "KEYCODE_MEDIA_STEP_FORWARD" to 274, "KEYCODE_MEDIA_STEP_BACKWARD" to 275, "KEYCODE_SOFT_SLEEP" to 276,
        "KEYCODE_CUT" to 277, "KEYCODE_COPY" to 278, "KEYCODE_PASTE" to 279, "KEYCODE_SYSTEM_NAVIGATION_UP" to 280,
        "KEYCODE_SYSTEM_NAVIGATION_DOWN" to 281, "KEYCODE_SYSTEM_NAVIGATION_LEFT" to 282, "KEYCODE_SYSTEM_NAVIGATION_RIGHT" to 283, "KEYCODE_ALL_APPS" to 284,
        "KEYCODE_REFRESH" to 285, "KEYCODE_THUMBS_UP" to 286, "KEYCODE_THUMBS_DOWN" to 287, "KEYCODE_PROFILE_SWITCH" to 288,
        "KEYCODE_VIDEO_APP_1" to 289, "KEYCODE_VIDEO_APP_2" to 290, "KEYCODE_VIDEO_APP_3" to 291, "KEYCODE_VIDEO_APP_4" to 292,
        "KEYCODE_VIDEO_APP_5" to 293, "KEYCODE_VIDEO_APP_6" to 294, "KEYCODE_VIDEO_APP_7" to 295, "KEYCODE_VIDEO_APP_8" to 296,
        "KEYCODE_FEATURED_APP_1" to 297, "KEYCODE_FEATURED_APP_2" to 298, "KEYCODE_FEATURED_APP_3" to 299, "KEYCODE_FEATURED_APP_4" to 300,
        "KEYCODE_DEMO_APP_1" to 301, "KEYCODE_DEMO_APP_2" to 302, "KEYCODE_DEMO_APP_3" to 303, "KEYCODE_DEMO_APP_4" to 304,
        "KEYCODE_KEYBOARD_BACKLIGHT_DOWN" to 305, "KEYCODE_KEYBOARD_BACKLIGHT_UP" to 306, "KEYCODE_KEYBOARD_BACKLIGHT_TOGGLE" to 307, "KEYCODE_STYLUS_BUTTON_PRIMARY" to 308,
        "KEYCODE_STYLUS_BUTTON_SECONDARY" to 309, "KEYCODE_STYLUS_BUTTON_TERTIARY" to 310, "KEYCODE_STYLUS_BUTTON_TAIL" to 311, "KEYCODE_RECENT_APPS" to 312,
        "KEYCODE_MACRO_1" to 313, "KEYCODE_MACRO_2" to 314, "KEYCODE_MACRO_3" to 315, "KEYCODE_MACRO_4" to 316,
        "KEYCODE_EMOJI_PICKER" to 317, "KEYCODE_SCREENSHOT" to 318, "KEYCODE_DICTATE" to 319, "KEYCODE_NEW" to 320,
        "KEYCODE_CLOSE" to 321, "KEYCODE_DO_NOT_DISTURB" to 322, "KEYCODE_PRINT" to 323, "KEYCODE_LOCK" to 324,
        "KEYCODE_FULLSCREEN" to 325, "KEYCODE_F13" to 326, "KEYCODE_F14" to 327, "KEYCODE_F15" to 328,
        "KEYCODE_F16" to 329, "KEYCODE_F17" to 330, "KEYCODE_F18" to 331, "KEYCODE_F19" to 332,
        "KEYCODE_F20" to 333, "KEYCODE_F21" to 334, "KEYCODE_F22" to 335, "KEYCODE_F23" to 336,
        "KEYCODE_F24" to 337
    )
    sealed interface Result {
        data class Ready(val doc: LauncherConfigDoc) : Result
        data class Rejected(val reason: String) : Result
    }

    /**
     * Adds the Settings key and TV -> Live TV app mappings without replacing existing entries.
     * settingsScancodes must be the exact Settings scancodes compiled into this launcher build;
     * themes cannot change that resource. Any app_keys scancode mapping in direct/hold/front
     * namespaces that overlaps one is rejected because HomeKeyService dispatches scancodes first.
     * Existing identical mappings are idempotent. Conflicting or unparseable entries reject the
     * whole merge and leave the input document untouched.
     */
    fun merge(
        doc: LauncherConfigDoc,
        settingsKeycodes: Set<Int>,
        settingsScancodes: Set<Int>,
        tvKeycode: Int,
        liveTvPackage: PackageName,
    ): Result {
        if (settingsKeycodes.isEmpty() || settingsKeycodes.any { it <= 0 } ||
            settingsScancodes.any { it !in 1..999999 } || tvKeycode <= 0) {
            return Result.Rejected("Invalid remote keycode")
        }
        if ((settingsKeycodes + tvKeycode).any { it in ConfigCodecImpl.NAVIGATION_KEYCODES }) {
            return Result.Rejected("A remote navigation key cannot be reassigned")
        }
        if (tvKeycode in settingsKeycodes || tvKeycode == KEYCODE_SETTINGS) {
            return Result.Rejected("The TV keycode conflicts with the Settings key")
        }

        val existingSettings = doc.settingsKeyKeycodes.orEmpty()
        val appEntries = doc.appKeys.orEmpty()
        val parsed = parseKeycodeEntries(appEntries)
            ?: return Result.Rejected("An existing app_keys entry has an unknown format")

        val settingsScanConflict = settingsScancodes.firstOrNull { it in parsed.scancodeCodes }
        if (settingsScanConflict != null) {
            return Result.Rejected("Settings scancode $settingsScanConflict is already mapped in app_keys")
        }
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
        val scancodeCodes: Set<Int>,
    ) {
        fun anyTarget(code: Int): String? =
            directTargets[code] ?: holdTargets[code] ?: frontTargets[code]
    }

    private fun parseKeycodeEntries(entries: List<String>): ParsedAppKeys? {
        val direct = linkedMapOf<Int, String>()
        val hold = linkedMapOf<Int, String>()
        val front = linkedMapOf<Int, String>()
        val scancodeCodes = linkedSetOf<Int>()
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
                val scan = parts.getOrNull(1)?.trim()?.takeIf { NUMERIC_KEY.matcher(it).matches() }?.toIntOrNull()
                if (parts.size != 3 || scan == null || scan !in 1..999999 || parts[2].isBlank()) return null
                scancodeCodes += scan
                continue
            }
            val separator = entry.indexOf(':')
            if (separator <= 0 || separator == entry.lastIndex) return null
            val codeText = entry.substring(0, separator).trim()
            val code = when {
                NUMERIC_KEY.matcher(codeText).matches() -> codeText.toIntOrNull() ?: return null
                codeText.startsWith("KEYCODE_") && codeText.matches(Regex("KEYCODE_[A-Z0-9_]+")) ->
                    KEYCODE_NAMES[codeText] ?: return null
                else -> return null
            }
            val target = entry.substring(separator + 1).trim()
            if (code !in 1..999999 || target.isEmpty()) return null
            val previous = namespace[code]
            if (previous != null && previous != target) return null
            namespace[code] = target
        }
        return ParsedAppKeys(direct, hold, front, scancodeCodes)
    }
}
