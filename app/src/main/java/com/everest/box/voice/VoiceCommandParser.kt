package com.everest.box.voice

import com.everest.box.core.AppCatalog
import com.everest.box.core.InstalledApp

enum class MediaCommand { PLAY, PAUSE, NEXT, PREVIOUS }
enum class SystemNavCommand { HOME_EVEREST, BACK, LANDSCAPE_ON, LANDSCAPE_OFF }
enum class CallControlCommand { END_CALL, ANSWER_CALL, TOGGLE_SPEAKER, TOGGLE_MUTE }

sealed interface MapVoiceCommand {
    data object StopNavigation : MapVoiceCommand
    data class SetBaseType(val baseId: String, val label: String) : MapVoiceCommand
    data class SetDetailLayer(val detailId: String, val label: String, val enable: Boolean) : MapVoiceCommand
}

sealed interface VolumeCommand {
    data object Up : VolumeCommand
    data object Down : VolumeCommand
    data object Mute : VolumeCommand
    data object Max : VolumeCommand
    data class SetPercent(val percent: Int) : VolumeCommand
}

sealed interface VoiceAction {
    data class OpenApp(
        val appHint: String,
        val searchQuery: String? = null,
        val navigate: Boolean = false,
        val autoPlay: Boolean = false,
    ) : VoiceAction

    data class PlayMediaDefault(val query: String, val preferVideo: Boolean = true) : VoiceAction
    data class NeedAppClarification(val query: String) : VoiceAction
    data class Navigate(val destination: String) : VoiceAction
    data class FindNearby(val placeQuery: String) : VoiceAction
    data class Call(val target: String?, val isPhoneNumber: Boolean = false) : VoiceAction
    data class CallControl(val command: CallControlCommand) : VoiceAction
    data class SendMessage(val recipient: String, val body: String?) : VoiceAction
    data class MediaControl(val command: MediaCommand) : VoiceAction
    data class MediaSeek(val deltaMs: Long, val fromStart: Boolean = false) : VoiceAction
    data class VolumeControl(val command: VolumeCommand) : VoiceAction
    data class MapControl(val command: MapVoiceCommand) : VoiceAction
    data class SetTheme(val themeId: String, val label: String) : VoiceAction
    data class SplitScreen(
        val leftAppHint: String? = null,
        val rightAppHint: String? = null,
        val count: Int = 2,
    ) : VoiceAction
    data class SystemNav(val command: SystemNavCommand) : VoiceAction
}

/**
 * Semantic Conversational Vietnamese + English NLU Engine (v4).
 *
 * Understands natural human intent regardless of sentence structure, word order, emotional preambles,
 * pronouns, or indirect everyday phrasing:
 *  - Evaluates multiple ASR hypotheses with semantic confidence scoring
 *  - Detects intents ANYWHERE in the utterance (calls, SMS, navigation, split-screen, volume, media, map layers, driving needs)
 *  - Strips conversational preambles ("hôm nay buồn quá...", "máy ơi...") and purpose clauses ("hỏi ăn cơm chưa", "ăn tối nhé")
 *  - Auto-plays requested content when an app IS named; NEVER launches an external app if no app was mentioned
 */
object VoiceCommandParser {

    /** Known app aliases ordered longest-first, including Vietnamese ASR phonetic spellings. */
    private val KNOWN_APP_ALIASES: List<Pair<String, String>> = listOf(
        "youtube music" to "youtube music",
        "yt music" to "youtube music",
        "google maps" to "google maps",
        "google map" to "google maps",
        "guc go map" to "google maps",
        "gu go map" to "google maps",
        "gu go mep" to "google maps",
        "fpt play" to "fpt play",
        "ep pi ti play" to "fpt play",
        "fbt play" to "fpt play",
        "zing mp3" to "zing mp3",
        "nhac cua tui" to "nhaccuatui",
        "vietmap live" to "vietmap live",
        "viet map" to "vietmap",
        "vietmap" to "vietmap",
        "you tube" to "youtube",
        "youtube" to "youtube",
        "du tup" to "youtube",
        "du tuc" to "youtube",
        "yu tup" to "youtube",
        "iu tup" to "youtube",
        "yeu tup" to "youtube",
        "fptplay" to "fpt play",
        "fpt" to "fpt play",
        "tik tok" to "tiktok",
        "tiktok" to "tiktok",
        "tich toc" to "tiktok",
        "tic toc" to "tiktok",
        "ban do" to "google maps",
        "maps" to "google maps",
        "map" to "google maps",
        "zalo" to "zalo",
        "za lo" to "zalo",
        "da lo" to "zalo",
        "gia lo" to "zalo",
        "soundcloud" to "soundcloud",
        "sound cloud" to "soundcloud",
        "sao clao" to "soundcloud",
        "sao co lao" to "soundcloud",
        "sau clao" to "soundcloud",
        "spotify" to "spotify",
        "spo ti fai" to "spotify",
        "so po ti phai" to "spotify",
        "netflix" to "netflix",
        "vieon" to "vieon",
        "tv360" to "tv360",
        "vtvgo" to "vtvgo",
        "vtv go" to "vtvgo",
        "facebook" to "facebook",
        "phay buc" to "facebook",
        "messenger" to "messenger",
        "telegram" to "telegram",
        "shopee" to "shopee",
        "grab" to "grab",
        "chrome" to "chrome",
    )

    private val PRONOUNS = setOf("toi", "minh", "anh", "em", "ban", "tao", "to", "chu", "bac", "ca", "nha")

    private val TRAILING_FILLERS = listOf(
        listOf("cho", "do", "buon", "ngu"),
        listOf("cho", "do", "chan"),
        listOf("do", "buon", "ngu"),
        listOf("do", "chan"),
        listOf("nghe", "cho", "vui"),
        listOf("nghe", "choi"),
        listOf("xem", "choi"),
        listOf("xem", "sao"),
        listOf("xem", "nao"),
        listOf("duong", "nao", "nhanh", "nhat"),
        listOf("bang", "duong", "ngan", "nhat"),
        listOf("bang", "duong", "nhanh", "nhat"),
        listOf("mat", "bao", "lau"),
        listOf("bao", "xa"),
        listOf("nghe", "thu"),
        listOf("xem", "thu"),
        listOf("cho", "tien"),
        listOf("cho", "de", "nhin"),
        listOf("cho", "ro"),
        listOf("giup", "toi"),
        listOf("giup", "minh"),
        listOf("giup", "anh"),
        listOf("giup", "em"),
        listOf("giup", "tao"),
        listOf("ho", "toi"),
        listOf("ho", "minh"),
        listOf("ho", "anh"),
        listOf("ho", "em"),
        listOf("ho", "tao"),
        listOf("ho", "cai"),
        listOf("cho", "toi"),
        listOf("cho", "minh"),
        listOf("cho", "anh"),
        listOf("cho", "em"),
        listOf("cho", "tao"),
        listOf("di", "nhe"),
        listOf("di", "nao"),
        listOf("luon", "di"),
        listOf("luon", "nhe"),
        listOf("cai", "di"),
        listOf("nhe"),
        listOf("di"),
        listOf("voi"),
        listOf("nao"),
        listOf("luon"),
        listOf("ngay"),
        listOf("thoi"),
        listOf("ty"),
        listOf("ti"),
        listOf("chut"),
        listOf("xiu"),
    )

    private val LEADING_FILLERS = listOf(
        listOf("everest", "box", "oi"),
        listOf("everest", "oi"),
        listOf("tro", "ly", "oi"),
        listOf("may", "oi"),
        listOf("xe", "oi"),
        listOf("em", "oi"),
        listOf("ban", "oi"),
        listOf("e", "nay"),
        listOf("hey", "everest"),
        listOf("lam", "on"),
        listOf("vui", "long"),
        listOf("co", "the"),
        listOf("thoi"),
        listOf("hay"),
        listOf("cho", "toi"),
        listOf("cho", "minh"),
        listOf("cho", "anh"),
        listOf("cho", "em"),
        listOf("cho", "tao"),
        listOf("giup", "toi"),
        listOf("giup", "minh"),
        listOf("giup", "anh"),
        listOf("giup", "em"),
        listOf("ho", "toi"),
        listOf("ho", "minh"),
        listOf("toi", "muon"),
        listOf("minh", "muon"),
        listOf("anh", "muon"),
        listOf("em", "muon"),
        listOf("tao", "muon"),
        listOf("toi", "can"),
        listOf("minh", "can"),
        listOf("anh", "can"),
        listOf("em", "can"),
        listOf("muon"),
        listOf("can"),
    )

    private val CALL_TRIGGERS = listOf(
        listOf("nhac", "may", "goi", "thu", "cho"),
        listOf("nhac", "may", "goi", "cho"),
        listOf("nhac", "may", "goi"),
        listOf("bam", "may", "goi", "cho"),
        listOf("bam", "may", "goi"),
        listOf("ket", "noi", "dien", "thoai", "cho"),
        listOf("ket", "noi", "dien", "thoai", "voi"),
        listOf("ket", "noi", "cuoc", "goi", "cho"),
        listOf("noi", "chuyen", "voi"),
        listOf("goi", "dien", "thoai", "cho"),
        listOf("goi", "dien", "thoai", "den"),
        listOf("goi", "dien", "gap", "cho"),
        listOf("goi", "dien", "thu", "cho"),
        listOf("goi", "dien", "lai", "cho"),
        listOf("goi", "dien", "ho", "cho"),
        listOf("goi", "dien", "cho"),
        listOf("goi", "dien", "den"),
        listOf("goi", "dien", "so"),
        listOf("goi", "dien"),
        listOf("goi", "thu", "cho"),
        listOf("goi", "gap", "cho"),
        listOf("goi", "lai", "cho"),
        listOf("goi", "nhanh", "cho"),
        listOf("goi", "ho", "cho"),
        listOf("goi", "giup", "cho"),
        listOf("goi", "cho", "so"),
        listOf("goi", "cho"),
        listOf("goi", "den"),
        listOf("goi", "so"),
        listOf("bam", "ho", "cai", "so"),
        listOf("bam", "ho", "so"),
        listOf("bam", "cai", "so"),
        listOf("bam", "so"),
        listOf("lien", "he", "voi"),
        listOf("lien", "he", "cho"),
        listOf("alo", "cho"),
        listOf("alo"),
        listOf("goi"),
        listOf("call"),
        listOf("dial"),
    )

    /** Words that begin a trailing purpose clause after a contact name ("gọi cho Thế An hỏi xem đến chưa"). */
    private val CALL_PURPOSE_CUTS = setOf("hoi", "bao", "noi", "xem", "de", "nhac", "keu", "ru")

    /** Words immediately after "gọi" that do NOT mean placing a phone call. */
    private val NON_CALL_OBJECTS = setOf("mon", "do", "an", "xe", "grab", "taxi", "ten", "la", "duoc")

    private val SMS_TRIGGERS = listOf(
        listOf("gui", "tin", "nhan", "cho"),
        listOf("gui", "tin", "nhan", "den"),
        listOf("nhan", "tin", "ho", "cho"),
        listOf("nhan", "tin", "cho"),
        listOf("nhan", "tin", "den"),
        listOf("gui", "sms", "cho"),
        listOf("nhan", "ho", "cho"),
        listOf("nhan", "cho"),
    )

    private val SMS_BODY_SEPARATORS = listOf(
        listOf("voi", "noi", "dung", "la"),
        listOf("voi", "noi", "dung"),
        listOf("noi", "dung", "la"),
        listOf("noi", "dung"),
        listOf("bao", "rang"),
        listOf("bao", "la"),
        listOf("noi", "la"),
        listOf("rang"),
        listOf("bao"),
        listOf("hoi"),
        listOf("la"),
    )

    private val NAV_TRIGGERS = listOf(
        listOf("chi", "duong", "di", "den"),
        listOf("chi", "duong", "di", "toi"),
        listOf("chi", "duong", "di", "ra"),
        listOf("chi", "duong", "di", "qua"),
        listOf("chi", "duong", "den"),
        listOf("chi", "duong", "toi"),
        listOf("chi", "duong", "ra"),
        listOf("chi", "duong", "vao"),
        listOf("chi", "duong", "ve"),
        listOf("chi", "duong", "qua"),
        listOf("dan", "duong", "di", "den"),
        listOf("dan", "duong", "den"),
        listOf("dan", "duong", "toi"),
        listOf("dan", "duong", "ra"),
        listOf("dan", "duong", "ve"),
        listOf("dan", "duong", "qua"),
        listOf("tim", "duong", "di", "den"),
        listOf("tim", "duong", "vong", "ve"),
        listOf("tim", "duong", "den"),
        listOf("tim", "duong", "toi"),
        listOf("tim", "duong", "ra"),
        listOf("tim", "duong", "ve"),
        listOf("tim", "duong", "qua"),
        listOf("duong", "di", "den"),
        listOf("duong", "di", "toi"),
        listOf("duong", "ra"),
        listOf("duong", "ve"),
        listOf("dua", "di", "den"),
        listOf("dua", "den"),
        listOf("dua", "toi"),
        listOf("dua", "ra"),
        listOf("dua", "qua"),
        listOf("dua", "len"),
        listOf("dua", "ve"),
        listOf("dan", "den"),
        listOf("dan", "toi"),
        listOf("dan", "ra"),
        listOf("dan", "qua"),
        listOf("lai", "xe", "den"),
        listOf("lai", "xe", "toi"),
        listOf("lai", "xe", "ra"),
        listOf("chay", "xe", "den"),
        listOf("chay", "den"),
        listOf("chay", "ra"),
        listOf("chay", "toi"),
        listOf("chay", "qua"),
        listOf("chay", "ve"),
        listOf("lo", "trinh", "di"),
        listOf("lo", "trinh", "den"),
        listOf("tu", "day", "den"),
        listOf("tu", "day", "ra"),
        listOf("tu", "day", "toi"),
        listOf("di", "den"),
        listOf("di", "toi"),
        listOf("di", "ra"),
        listOf("di", "vao"),
        listOf("di", "len"),
        listOf("di", "qua"),
        listOf("di", "sang"),
        listOf("di", "ve"),
        listOf("ghe", "qua"),
        listOf("qua"),
        listOf("len"),
        listOf("sang"),
        listOf("navigate", "to"),
        listOf("directions", "to"),
    )

    /** Trailing activity/commentary phrases that are NOT part of a place name ("qua Aeon Mall ăn tối nhé"). */
    private val NAV_TRAILING_ACTIVITIES = listOf(
        listOf("an", "toi"),
        listOf("an", "trua"),
        listOf("an", "sang"),
        listOf("uong", "ca", "phe"),
        listOf("uong", "nuoc"),
        listOf("di", "choi"),
        listOf("choi"),
        listOf("mua", "do"),
        listOf("lam", "viec"),
        listOf("don", "nguoi"),
        listOf("don", "con"),
    )

    private val NEARBY_SUFFIXES = listOf(
        listOf("o", "gan", "day"),
        listOf("gan", "day", "nhat"),
        listOf("gan", "day"),
        listOf("gan", "nhat"),
        listOf("quanh", "day"),
        listOf("nao", "gan", "day"),
        listOf("nao", "khong"),
        listOf("nearby"),
    )

    private val APP_PREPOSITIONS = listOf(
        listOf("o", "tren", "ung", "dung"),
        listOf("o", "tren", "app"),
        listOf("tren", "ung", "dung"),
        listOf("tren", "app"),
        listOf("trong", "ung", "dung"),
        listOf("trong", "app"),
        listOf("bang", "ung", "dung"),
        listOf("bang", "app"),
        listOf("o", "tren"),
        listOf("o", "trong"),
        listOf("tren"),
        listOf("trong"),
        listOf("bang"),
        listOf("on"),
        listOf("in"),
    )

    private data class Token(val raw: String, val norm: String)

    /** Evaluates multiple SpeechRecognizer hypotheses and returns the highest-confidence semantic match. */
    fun parseBest(
        hypotheses: List<String>,
        installedApps: List<InstalledApp> = emptyList(),
    ): Pair<String, VoiceAction>? {
        var best: Pair<String, VoiceAction>? = null
        var bestScore = Int.MIN_VALUE
        for (raw in hypotheses) {
            val action = parse(raw, installedApps) ?: continue
            val score = confidenceScore(action)
            if (score > bestScore) {
                bestScore = score
                best = raw to action
            }
        }
        return best
    }

    private fun confidenceScore(action: VoiceAction): Int = when (action) {
        is VoiceAction.OpenApp -> if (action.searchQuery != null) 100 else 85
        is VoiceAction.Call -> if (action.target != null) 98 else 80
        is VoiceAction.SendMessage -> 96
        is VoiceAction.Navigate -> 95
        is VoiceAction.SplitScreen -> 92
        is VoiceAction.CallControl,
        is VoiceAction.MapControl,
        is VoiceAction.VolumeControl,
        is VoiceAction.MediaControl,
        is VoiceAction.MediaSeek,
        is VoiceAction.SetTheme,
        is VoiceAction.SystemNav -> 90
        is VoiceAction.FindNearby -> 82
        is VoiceAction.NeedAppClarification -> 40
        is VoiceAction.PlayMediaDefault -> 30
    }

    fun parse(rawInput: String, installedApps: List<InstalledApp> = emptyList()): VoiceAction? {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return null

        val rawTokens = cleaned.split(Regex("\\s+")).mapNotNull { raw ->
            val trimmed = raw.trim(',', '.', '?', '!', ';', ':')
            val norm = AppCatalog.normalize(trimmed)
            if (norm.isEmpty()) null else Token(trimmed, norm)
        }
        if (rawTokens.isEmpty()) return null

        val tokens = trimPoliteFillers(rawTokens)
        if (tokens.isEmpty()) return null
        val fullNorm = tokens.joinToString(" ") { it.norm }

        // 1. System / Everest Box navigation & PS4/PS5 live theme switching
        parseSystemNav(fullNorm)?.let { return it }
        parseThemeSwitch(fullNorm)?.let { return it }

        // 1b. Active call controls ("Thôi cúp máy đi", "Nghe máy", "Bật loa ngoài cho cả xe nghe", "Tắt mic")
        parseCallControl(fullNorm)?.let { return it }

        // 1c. In-app map controls ("Tới nơi rồi tắt dẫn đường", "Phía trước có tắc đường không", "Đổi sang vệ tinh")
        parseMapControl(fullNorm)?.let { return it }

        // 2. Semantic Volume control ("Ồn quá hạ bớt xuống", "Chẳng nghe thấy gì cả", "Để loa tầm 60%")
        parseSmartVolume(fullNorm)?.let { return it }

        // 3. Semantic Media playback & seek control ("Bài này dở quá đổi bài đi", "Lùi lại 15 giây", "Nghe lại bài lúc nãy")
        parseMediaSeek(fullNorm)?.let { return it }
        parseSmartMediaControl(fullNorm)?.let { return it }

        val allAppNames = buildAppCandidateList(installedApps)

        // 4. Semantic Split-screen anywhere ("Màn hình to quá cho YouTube với Bản đồ chạy cạnh nhau đi", "Chia 3 màn")
        parseSemanticSplitScreen(tokens, fullNorm, allAppNames)?.let { return it }

        // 5. Semantic SMS anywhere ("Nhắn hộ anh cho vợ bảo 10 phút nữa về")
        parseSemanticSms(tokens)?.let { return it }

        // 6. Semantic Direct Call anywhere ("Rảnh quá gọi thử cho Thế An hỏi xem đang ở đâu")
        parseSemanticCall(tokens, fullNorm)?.let { return it }

        // 7. Semantic App + Content Extraction anywhere ("Hôm nay buồn quá cho tao nghe bài Lạc Trôi trên YouTube")
        //    Check BEFORE generic navigation/driving-need if user explicitly named a media/social app!
        val explicitApp = parseAnywhereAppCommand(tokens, allAppNames)
        if (explicitApp != null && explicitApp.appHint != "google maps") {
            return explicitApp
        }

        // 8. Semantic Navigation ("Tối nay đưa cả nhà qua Aeon Mall Long Biên ăn tối nhé", "Chút nữa chạy ra Nội Bài")
        //    Checked before generic driving needs so "đi ăn tối ở Aeon Mall" navigates to Aeon Mall, not generic nearby!
        parseSemanticNavigation(tokens, fullNorm)?.let { return it }

        // 9. Implicit Real-World Driving Needs ("Xe sắp hết xăng", "Đói bụng quá", "Buồn ngủ cần cà phê", "Thủng lốp rồi")
        parseDrivingNeed(fullNorm)?.let { return it }

        // 10. Nearby POI search ("Ở quanh đây có quán phở nào ngon không", "Tìm cây xăng gần đây")
        parseNearby(tokens, fullNorm)?.let { return it }

        // 11. Explicit Google Maps app command ("Mở bản đồ", "Tìm Hồ Gươm trên Google Maps")
        if (explicitApp != null) return explicitApp

        // 12. User did NOT mention any app:
        //     - Exact installed app name -> open it.
        //     - Implicit media desire ("Hôm nay buồn quá muốn nghe nhạc Trịnh Công Sơn") -> ask which app (NEVER open a random app!).
        //     - Unrelated chat ("Hôm nay trời đẹp quá") -> return null.
        val fallbackQuery = stripLeadingActionNoise(tokens)
        if (fallbackQuery.isNotEmpty()) {
            val normQ = AppCatalog.normalize(fallbackQuery)
            val installedExact = installedApps.firstOrNull {
                it.normalizedLabel == normQ || it.normalizedLabel.replace(" ", "") == normQ.replace(" ", "")
            }
            if (installedExact != null) {
                return VoiceAction.OpenApp(appHint = installedExact.label)
            }
        }
        parseSemanticImplicitMedia(tokens)?.let { query ->
            return VoiceAction.NeedAppClarification(query = query)
        }
        return null
    }

    private fun trimPoliteFillers(input: List<Token>): List<Token> {
        var start = 0
        var end = input.size
        repeat(4) {
            var changed = false
            for (prefix in LEADING_FILLERS) {
                if (end - start > prefix.size && startsWith(input, start, prefix)) {
                    start += prefix.size
                    changed = true
                    break
                }
            }
            if (!changed) return@repeat
        }
        repeat(4) {
            var changed = false
            // Never strip "nhà" (home) — only strip unaccented particle "nha"!
            if (end - start > 1 && input[end - 1].raw.lowercase() == "nha") {
                end--
                changed = true
            }
            for (suffix in TRAILING_FILLERS) {
                if (end - start > suffix.size && endsWith(input, start, end, suffix)) {
                    end -= suffix.size
                    changed = true
                    break
                }
            }
            if (!changed) return@repeat
        }
        return input.subList(start, end)
    }

    private fun parseSystemNav(norm: String): VoiceAction.SystemNav? = when {
        norm.contains("ve man hinh chinh") || norm.contains("ve trang chu") ||
            norm.contains("ve everest") || norm.contains("quay ve everest") || norm == "trang chu" ->
            VoiceAction.SystemNav(SystemNavCommand.HOME_EVEREST)

        norm in setOf("quay lai", "tro lai", "back") ->
            VoiceAction.SystemNav(SystemNavCommand.BACK)

        norm.contains("xoay ngang") ->
            VoiceAction.SystemNav(SystemNavCommand.LANDSCAPE_ON)

        norm.contains("xoay doc") || norm.contains("xoay tu dong") || norm.contains("tat xoay ngang") ->
            VoiceAction.SystemNav(SystemNavCommand.LANDSCAPE_OFF)

        else -> null
    }

    private fun parseThemeSwitch(norm: String): VoiceAction.SetTheme? = when {
        norm.contains("ps4") || norm.contains("ps 4") || norm.contains("playstation 4") ->
            VoiceAction.SetTheme("ps4_wave", "PS4")
        norm.contains("ps5") || norm.contains("ps 5") || norm.contains("playstation 5") ->
            VoiceAction.SetTheme("ps5_silk", "PS5")
        else -> null
    }

    private fun parseCallControl(norm: String): VoiceAction.CallControl? = when {
        norm.contains("cup may") || norm.contains("tat cuoc goi") || norm.contains("ngat cuoc goi") ||
            norm.contains("ngat may") || norm.contains("ket thuc cuoc goi") || norm.contains("tat dien thoai") ||
            norm.contains("tat may di") || norm == "tat may" ->
            VoiceAction.CallControl(CallControlCommand.END_CALL)

        norm.contains("nghe may") || norm.contains("nhan cuoc goi") || norm.contains("bat may") ->
            VoiceAction.CallControl(CallControlCommand.ANSWER_CALL)

        norm.contains("loa ngoai") || norm.contains("loa cho ca xe") ->
            VoiceAction.CallControl(CallControlCommand.TOGGLE_SPEAKER)

        norm.contains("tat mic") || norm.contains("bat mic") || norm.contains("tat micro") ->
            VoiceAction.CallControl(CallControlCommand.TOGGLE_MUTE)

        else -> null
    }

    private fun parseMapControl(norm: String): VoiceAction.MapControl? = when {
        norm.contains("dung dan duong") || norm.contains("tat dan duong") ||
            norm.contains("thoat dan duong") || norm.contains("huy lo trinh") ||
            norm.contains("ket thuc hanh trinh") || norm.contains("huy dan duong") ||
            norm.contains("khong can dan duong") ->
            VoiceAction.MapControl(MapVoiceCommand.StopNavigation)

        norm.contains("ve tinh") ->
            VoiceAction.MapControl(MapVoiceCommand.SetBaseType("satellite", "Vệ tinh"))

        norm.contains("dia hinh") ->
            VoiceAction.MapControl(MapVoiceCommand.SetBaseType("terrain", "Địa hình"))

        norm.contains("ban do dem") || norm.contains("che do dem") || norm.contains("che do ban dem") ->
            VoiceAction.MapControl(MapVoiceCommand.SetBaseType("night", "Đêm"))

        norm.contains("ban do mac dinh") || norm.contains("ban do sang") || norm.contains("che do sang") ->
            VoiceAction.MapControl(MapVoiceCommand.SetBaseType("default", "Mặc định"))

        norm.contains("giao thong") || norm.contains("ket xe") || norm.contains("tac duong") -> {
            val enable = !(norm.contains("tat") || norm.contains("an"))
            VoiceAction.MapControl(MapVoiceCommand.SetDetailLayer("traffic", "Giao thông", enable))
        }

        norm.contains("xem pho") || norm.contains("street view") -> {
            val enable = !(norm.contains("tat") || norm.contains("an"))
            VoiceAction.MapControl(MapVoiceCommand.SetDetailLayer("streetview", "Chế độ xem Phố", enable))
        }

        norm.contains("phuong tien cong cong") || norm.contains("xe buyt") -> {
            val enable = !(norm.contains("tat") || norm.contains("an"))
            VoiceAction.MapControl(MapVoiceCommand.SetDetailLayer("transit", "Phương tiện công cộng", enable))
        }

        else -> null
    }

    private fun parseMediaSeek(norm: String): VoiceAction.MediaSeek? {
        if (norm.contains("tu dau") || norm.contains("nghe lai bai nay") || norm.contains("phat lai tu dau")) {
            return VoiceAction.MediaSeek(deltaMs = 0L, fromStart = true)
        }
        val hasSeekWord = norm.contains("tua") ||
            ((norm.contains("lui lai") || norm.contains("nhay len")) && (norm.contains("giay") || norm.contains("phut")))
        if (!hasSeekWord) return null
        val isBack = norm.contains("lai") || norm.contains("lui") || norm.contains("ve")
        val num = Regex("(\\d+)").find(norm)?.groupValues?.get(1)?.toLongOrNull() ?: 15L
        val unitMs = if (norm.contains("phut")) 60_000L else 1_000L
        val delta = num * unitMs * if (isBack) -1L else 1L
        return VoiceAction.MediaSeek(deltaMs = delta, fromStart = false)
    }

    /** Word-boundary phrase match so "buon qua" never falsely matches "on qua" and "tim nhac" never matches "im nhac". */
    private fun hasPhrase(norm: String, phrase: String): Boolean = " $norm ".contains(" $phrase ")

    private fun parseSmartVolume(norm: String): VoiceAction.VolumeControl? {
        val mentionsAudio = hasPhrase(norm, "am luong") || hasPhrase(norm, "am thanh") ||
            hasPhrase(norm, "volume") || hasPhrase(norm, "loa") || hasPhrase(norm, "tieng") ||
            hasPhrase(norm, "nhac") || hasPhrase(norm, "on qua") || hasPhrase(norm, "on ao") ||
            hasPhrase(norm, "choi tai") || hasPhrase(norm, "khong nghe") || hasPhrase(norm, "chang nghe")

        // Exact percentage or "nửa âm lượng"
        if (hasPhrase(norm, "am luong") || hasPhrase(norm, "volume") || hasPhrase(norm, "loa")) {
            if (hasPhrase(norm, "mot nua") || hasPhrase(norm, "nua")) {
                return VoiceAction.VolumeControl(VolumeCommand.SetPercent(50))
            }
            val pct = Regex("\\b(\\d{1,3})\\b").find(norm)?.groupValues?.get(1)?.toIntOrNull()
            if (pct != null && pct <= 100) {
                return VoiceAction.VolumeControl(VolumeCommand.SetPercent(pct))
            }
        }
        if (hasPhrase(norm, "tat tieng") || hasPhrase(norm, "tat am") || hasPhrase(norm, "tat loa") ||
            hasPhrase(norm, "tat bot tieng") || norm == "im lang" || norm == "mute" ||
            ((hasPhrase(norm, "on qua") || hasPhrase(norm, "on ao")) && hasPhrase(norm, "tat"))
        ) {
            return VoiceAction.VolumeControl(VolumeCommand.Mute)
        }
        if (hasPhrase(norm, "toi da") || hasPhrase(norm, "het co") || hasPhrase(norm, "het muc") ||
            hasPhrase(norm, "max am") || hasPhrase(norm, "max loa")
        ) {
            if (mentionsAudio || hasPhrase(norm, "het co") || hasPhrase(norm, "max loa")) {
                return VoiceAction.VolumeControl(VolumeCommand.Max)
            }
        }
        if (norm in setOf("to len", "mo to len", "van to len", "tang am", "tang am luong", "volume up") ||
            hasPhrase(norm, "chang nghe thay gi") || hasPhrase(norm, "khong nghe ro") ||
            (mentionsAudio && (
                hasPhrase(norm, "to len") || hasPhrase(norm, "tang") || hasPhrase(norm, "to hon") ||
                    hasPhrase(norm, "be qua") || hasPhrase(norm, "nho qua") || hasPhrase(norm, "van to")
                ))
        ) {
            return VoiceAction.VolumeControl(VolumeCommand.Up)
        }
        if (norm in setOf("nho lai", "nho xuong", "van nho", "giam am", "giam am luong", "ha am luong", "be lai", "volume down") ||
            hasPhrase(norm, "on qua") || hasPhrase(norm, "on ao qua") || hasPhrase(norm, "choi tai") ||
            (mentionsAudio && (
                hasPhrase(norm, "nho lai") || hasPhrase(norm, "nho xuong") || hasPhrase(norm, "nho bot") ||
                    hasPhrase(norm, "giam") || hasPhrase(norm, "ha") || hasPhrase(norm, "ha bot") ||
                    hasPhrase(norm, "to qua") || hasPhrase(norm, "van nho")
                ))
        ) {
            return VoiceAction.VolumeControl(VolumeCommand.Down)
        }
        return null
    }

    private fun parseSmartMediaControl(norm: String): VoiceAction.MediaControl? = when {
        hasPhrase(norm, "qua bai") || hasPhrase(norm, "chuyen bai") || hasPhrase(norm, "chuyen sang bai") ||
            hasPhrase(norm, "bai tiep") || hasPhrase(norm, "bai khac") || hasPhrase(norm, "doi bai") ||
            hasPhrase(norm, "nhay bai") || hasPhrase(norm, "bai sau") || hasPhrase(norm, "bo qua bai") ||
            hasPhrase(norm, "sang bai moi") || hasPhrase(norm, "bai nay do") || hasPhrase(norm, "bai nay chan") ||
            norm == "next" ->
            VoiceAction.MediaControl(MediaCommand.NEXT)

        hasPhrase(norm, "bai truoc") || hasPhrase(norm, "lui bai") || hasPhrase(norm, "bai cu") ||
            hasPhrase(norm, "bai luc nay") || hasPhrase(norm, "bai vua roi") ||
            norm == "previous" || norm == "prev" ->
            VoiceAction.MediaControl(MediaCommand.PREVIOUS)

        hasPhrase(norm, "tam dung") || hasPhrase(norm, "dung nhac") || hasPhrase(norm, "tat nhac") ||
            hasPhrase(norm, "dung phat") || hasPhrase(norm, "ngung nhac") || hasPhrase(norm, "dung bai") ||
            hasPhrase(norm, "tam nghi nhac") || hasPhrase(norm, "im nhac") ||
            norm == "pause" ->
            VoiceAction.MediaControl(MediaCommand.PAUSE)

        hasPhrase(norm, "tiep tuc phat") || hasPhrase(norm, "phat tiep") || hasPhrase(norm, "mo lai nhac") ||
            hasPhrase(norm, "bat lai nhac") || hasPhrase(norm, "nghe tiep") || hasPhrase(norm, "chay tiep") ||
            norm == "tiep tuc" || norm == "resume" ->
            VoiceAction.MediaControl(MediaCommand.PLAY)

        else -> null
    }

    /** Understands split-screen intent ANYWHERE in the sentence, including "vừa mở A vừa xem B" / "A với B chạy cạnh nhau". */
    private fun parseSemanticSplitScreen(
        tokens: List<Token>,
        fullNorm: String,
        appCandidates: List<Pair<List<String>, String>>,
    ): VoiceAction.SplitScreen? {
        val mentionsSplit = fullNorm.contains("chia doi") || fullNorm.contains("chia man") ||
            fullNorm.contains("chia da man") || fullNorm.contains("chia 2") || fullNorm.contains("chia hai") ||
            fullNorm.contains("chia 3") || fullNorm.contains("chia ba") ||
            fullNorm.contains("chia 4") || fullNorm.contains("chia bon") ||
            fullNorm.contains("song song") || fullNorm.contains("cung luc") ||
            fullNorm.contains("canh nhau") || fullNorm.contains("split screen")

        val mentionedApps = findAllMentionedApps(tokens, appCandidates)
        val hasVuaVuaTwoApps = Regex("\\bvua\\b.*\\bvua\\b").containsMatchIn(fullNorm) && mentionedApps.size >= 2

        if (!mentionsSplit && !hasVuaVuaTwoApps) return null

        val count = when {
            fullNorm.contains("chia 4") || fullNorm.contains("chia bon") || fullNorm.contains("4 man") -> 4
            fullNorm.contains("chia 3") || fullNorm.contains("chia ba") || fullNorm.contains("3 man") ||
                fullNorm.contains("chia da man") -> 3
            else -> 2
        }

        if (mentionedApps.size >= 2) {
            return VoiceAction.SplitScreen(
                leftAppHint = mentionedApps[0],
                rightAppHint = mentionedApps[1],
                count = count,
            )
        }
        return VoiceAction.SplitScreen(count = count)
    }

    /** Finds SMS intent ANYWHERE in the sentence ("nhắn hộ anh cho vợ bảo 10 phút nữa về"). */
    private fun parseSemanticSms(tokens: List<Token>): VoiceAction.SendMessage? {
        val smsHeads = listOf(
            listOf("gui", "tin", "nhan"),
            listOf("nhan", "tin"),
            listOf("gui", "sms"),
            listOf("nhan"),
        )
        for (pos in tokens.indices) {
            for (head in smsHeads) {
                if (!startsWith(tokens, pos, head)) continue
                var rest = tokens.subList(pos + head.size, tokens.size)
                // Consume helper words ("hộ anh", "giúp tôi") + preposition ("cho" / "đến")
                var hadPrep = false
                repeat(3) {
                    when {
                        rest.size >= 2 && rest[0].norm in setOf("ho", "giup") && rest[1].norm in PRONOUNS ->
                            rest = rest.subList(2, rest.size)
                        rest.isNotEmpty() && rest[0].norm in setOf("ho", "giup") ->
                            rest = rest.subList(1, rest.size)
                        rest.isNotEmpty() && rest[0].norm in setOf("cho", "den") -> {
                            hadPrep = true
                            rest = rest.subList(1, rest.size)
                        }
                    }
                }
                // Bare "nhắn" requires "cho"/"đến" to avoid false positives; "nhắn tin"/"gửi tin nhắn" can match directly
                if (head.size == 1 && !hadPrep) continue
                if (rest.isEmpty()) continue
                for (i in 1 until rest.size) {
                    for (sep in SMS_BODY_SEPARATORS) {
                        if (startsWith(rest, i, sep) && i + sep.size < rest.size) {
                            val recipient = joinRaw(rest, 0, i)
                            val body = joinRaw(rest, i + sep.size, rest.size)
                            if (recipient.isNotEmpty()) {
                                return VoiceAction.SendMessage(recipient = recipient, body = body.ifEmpty { null })
                            }
                        }
                    }
                }
                return VoiceAction.SendMessage(recipient = joinRaw(rest, 0, rest.size), body = null)
            }
        }
        return null
    }

    /**
     * Finds Call intent ANYWHERE in the sentence ("hôm nay rảnh gọi thử cho Thế An hỏi xem đến chưa").
     * Automatically strips trailing purpose clauses so only the clean contact name or phone number remains!
     */
    private fun parseSemanticCall(tokens: List<Token>, fullNorm: String): VoiceAction.Call? {
        if (fullNorm in setOf("mo goi dien", "mo dien thoai", "goi dien", "dien thoai")) {
            return VoiceAction.Call(target = null, isPhoneNumber = false)
        }
        // Scan anywhere in sentence for longest matching call trigger
        var bestPos = -1
        var bestLen = 0
        for (pos in tokens.indices) {
            for (trigger in CALL_TRIGGERS) {
                if (trigger.size > bestLen && startsWith(tokens, pos, trigger)) {
                    // Guard against non-phone usages of single word "gọi" ("gọi món", "gọi xe", "gọi là")
                    if (trigger.size == 1 && trigger[0] == "goi") {
                        val nextNorm = tokens.getOrNull(pos + 1)?.norm
                        if (nextNorm == null || nextNorm in NON_CALL_OBJECTS) continue
                    }
                    bestPos = pos
                    bestLen = trigger.size
                }
            }
        }
        if (bestPos < 0) return null

        var rest = tokens.subList(bestPos + bestLen, tokens.size)
        // Strip leading helper words ("hộ anh cho", "giúp tôi", "cho tôi", "số")
        repeat(3) {
            when {
                rest.size >= 3 && rest[0].norm in setOf("ho", "giup") && rest[1].norm in PRONOUNS && rest[2].norm == "cho" ->
                    rest = rest.subList(3, rest.size)
                rest.size >= 2 && rest[0].norm in setOf("cho", "ho", "giup") && rest[1].norm in PRONOUNS ->
                    rest = rest.subList(2, rest.size)
                rest.isNotEmpty() && rest[0].norm in setOf("so", "cho", "thu", "ngay", "nhanh") ->
                    rest = rest.subList(1, rest.size)
            }
        }
        if (rest.isEmpty()) return VoiceAction.Call(target = null, isPhoneNumber = false)

        val restNorm = rest.joinToString(" ") { it.norm }
        if (restNorm in setOf("dien thoai", "thoai", "dien")) {
            return VoiceAction.Call(target = null, isPhoneNumber = false)
        }

        // Trim trailing purpose clause ("hỏi xem đến chưa", "bảo tối về muộn", "xem sao")
        val cutIdx = rest.indexOfFirst { it.norm in CALL_PURPOSE_CUTS }
        if (cutIdx > 0) {
            rest = rest.subList(0, cutIdx)
        }
        rest = trimPoliteFillers(rest)
        if (rest.isEmpty()) return VoiceAction.Call(target = null, isPhoneNumber = false)

        val digits = rest.joinToString("") { it.raw }.filter { it.isDigit() || it == '+' }
        val hasLetters = rest.any { tok -> tok.norm.any { it.isLetter() } }
        if (digits.length >= 3 && !hasLetters) {
            return VoiceAction.Call(target = digits, isPhoneNumber = true)
        }
        return VoiceAction.Call(target = joinRaw(rest, 0, rest.size), isPhoneNumber = false)
    }

    /**
     * Understands natural navigation intent ANYWHERE in the sentence:
     *  - "Muộn rồi về nhà thôi" -> Navigate("nhà")
     *  - "Tối nay đưa cả nhà qua Aeon Mall Long Biên ăn tối nhé" -> Navigate("Aeon Mall Long Biên")
     *  - "Chút nữa chạy ra sân bay Nội Bài đường nào nhanh nhất" -> Navigate("sân bay Nội Bài")
     */
    private fun parseSemanticNavigation(tokens: List<Token>, fullNorm: String): VoiceAction.Navigate? {
        if (fullNorm == "ve nha" || Regex("\\bve nha\\b").containsMatchIn(fullNorm) &&
            !fullNorm.contains("gan day") && !fullNorm.contains("quanh day") && !fullNorm.contains("nhac")
        ) {
            return VoiceAction.Navigate(destination = "nhà")
        }

        // Don't hijack explicit nearby searches ("tìm quán phở gần đây", "ra cây xăng gần nhất")
        if (fullNorm.contains("gan day") || fullNorm.contains("quanh day") || fullNorm.contains("gan nhat")) {
            return null
        }

        // Build pronoun-cleaned view while scanning anywhere for navigation triggers
        val filtered = ArrayList<Token>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            // Skip mid-phrase "cho tôi / giúp anh / cả nhà" immediately after route/motion verbs
            val prevNorm = filtered.lastOrNull()?.norm
            if (prevNorm in setOf("duong", "dua", "dan", "chi", "tim")) {
                if (i + 1 < tokens.size && tokens[i].norm in setOf("cho", "giup", "ho", "ca") && tokens[i + 1].norm in PRONOUNS) {
                    i += 2
                    continue
                }
                if (tokens[i].norm in PRONOUNS && prevNorm in setOf("dua", "dan")) {
                    i++
                    continue
                }
            }
            filtered += tokens[i]
            i++
        }

        // Find the best (longest, preferring explicit route triggers over single prepositions) trigger anywhere
        var bestPos = -1
        var bestLen = 0
        var bestPriority = -1
        for (pos in filtered.indices) {
            for (trigger in NAV_TRIGGERS) {
                if (startsWith(filtered, pos, trigger) && pos + trigger.size < filtered.size) {
                    val isWeakSingle = trigger.size == 1 && trigger[0] in setOf("qua", "len", "sang")
                    // Weak single words ("qua", "lên", "sang") require a motion/desire cue earlier or proper destination
                    if (isWeakSingle) {
                        val beforeNorm = filtered.subList(0, pos).joinToString(" ") { it.norm }
                        val hasMotionCue = pos == 0 ||
                            beforeNorm.contains("muon") || beforeNorm.contains("dua") ||
                            beforeNorm.contains("chay") || beforeNorm.contains("lai") ||
                            beforeNorm.contains("di") || beforeNorm.contains("ranh")
                        if (!hasMotionCue) continue
                        // Avoid "qua bài", "lên nhạc", "lên tiếng"
                        val nextNorm = filtered[pos + 1].norm
                        if (nextNorm in setOf("bai", "nhac", "tieng", "loa", "video", "phim", "man")) continue
                    }
                    val priority = if (isWeakSingle) 1 else (10 + trigger.size)
                    if (priority > bestPriority || (priority == bestPriority && trigger.size > bestLen)) {
                        bestPriority = priority
                        bestPos = pos
                        bestLen = trigger.size
                    }
                }
            }
        }

        if (bestPos >= 0) {
            var destTokens: List<Token> = filtered.subList(bestPos + bestLen, filtered.size)
            destTokens = stripNavTrailingActivities(trimPoliteFillers(destTokens))
            // Ignore generic non-place nouns ("tìm đường đi đâu đó" / "đi ăn")
            val destNorm = destTokens.joinToString(" ") { it.norm }
            if (destTokens.isNotEmpty() && destNorm !in setOf("an", "choi", "ngu", "dau", "xem", "ve sinh")) {
                return VoiceAction.Navigate(destination = joinRaw(destTokens, 0, destTokens.size))
            }
        }

        // "Ra Hồ Gươm" (e.g. "Ra Hồ Gươm mất bao lâu")
        if (tokens.size >= 2 && tokens[0].norm == "ra") {
            val destTokens = stripNavTrailingActivities(tokens.subList(1, tokens.size))
            if (destTokens.isNotEmpty()) {
                return VoiceAction.Navigate(destination = joinRaw(destTokens, 0, destTokens.size))
            }
        }
        return null
    }

    private fun stripNavTrailingActivities(tokens: List<Token>): List<Token> {
        var end = tokens.size
        repeat(2) {
            var changed = false
            for (act in NAV_TRAILING_ACTIVITIES) {
                if (end > act.size && endsWith(tokens, 0, end, act)) {
                    end -= act.size
                    changed = true
                    break
                }
            }
            if (!changed) return@repeat
        }
        return tokens.subList(0, end)
    }

    /** Understands implicit everyday driving needs without requiring rigid commands. */
    private fun parseDrivingNeed(norm: String): VoiceAction.FindNearby? {
        if (norm.contains("youtube") || norm.contains("tiktok") || norm.contains("fpt")) return null
        return when {
            norm.contains("het xang") || norm.contains("do xang") || norm.contains("can binh") ->
                VoiceAction.FindNearby("cây xăng gần đây")
            norm.contains("tram sac") || norm.contains("sac dien") || norm.contains("sac pin xe") ->
                VoiceAction.FindNearby("trạm sạc gần đây")
            norm.contains("doi qua") || norm.contains("doi bung") || norm.contains("kiem gi an") ||
                norm.contains("them pho") || norm.contains("them com") ->
                VoiceAction.FindNearby("quán ăn gần đây")
            norm.contains("khat nuoc") || norm.contains("tra sua") ||
                ((norm.contains("buon ngu") || norm.contains("mat dip") || norm.contains("uong ca phe")) && !norm.contains("nhac")) ->
                VoiceAction.FindNearby("quán cà phê gần đây")
            norm.contains("ve sinh") || norm.contains("nha ve sinh") || norm.contains("tram dung nghi") || norm.contains("mac tieu") ->
                VoiceAction.FindNearby("trạm dừng nghỉ gần đây")
            norm.contains("gui xe") || norm.contains("bai do xe") || norm.contains("cho dau xe") || norm.contains("do xe") ->
                VoiceAction.FindNearby("bãi đỗ xe gần đây")
            norm.contains("rut tien") || norm.contains("cay atm") || norm.contains("ngan hang") ->
                VoiceAction.FindNearby("ATM gần đây")
            norm.contains("va lop") || norm.contains("thung lop") || norm.contains("xi lop") ||
                norm.contains("sua xe") || norm.contains("hong xe") || norm.contains("gara") ->
                VoiceAction.FindNearby("gara sửa xe gần đây")
            norm.contains("rua xe") ->
                VoiceAction.FindNearby("rửa xe gần đây")
            norm.contains("hieu thuoc") || norm.contains("mua thuoc") || norm.contains("nha thuoc") ||
                norm.contains("dau dau qua") || norm.contains("dau bung qua") ->
                VoiceAction.FindNearby("nhà thuốc gần đây")
            norm.contains("benh vien") || norm.contains("phong kham") ->
                VoiceAction.FindNearby("bệnh viện gần đây")
            else -> null
        }
    }

    private fun parseNearby(tokens: List<Token>, fullNorm: String): VoiceAction.FindNearby? {
        val hasNearby = NEARBY_SUFFIXES.any { s -> tokens.size > s.size && endsWith(tokens, 0, tokens.size, s) } ||
            fullNorm.contains("quanh day") || fullNorm.contains("gan day") || fullNorm.contains("gan nhat")
        if (!hasNearby) return null
        val cleaned = tokens.filterNot {
            it.norm in setOf("o", "co", "nao", "khong", "tim", "kiem", "cho", "xem", "ngon", "tot") || it.norm in PRONOUNS
        }
        val place = cleaned.joinToString(" ") { it.raw }.trim()
        return if (place.isNotEmpty()) VoiceAction.FindNearby(placeQuery = place) else null
    }

    /**
     * Finds ANY known or installed app ANYWHERE in the sentence (start, middle, or end),
     * slices past conversational/emotional preambles ("hôm nay buồn quá cho tao nghe bài..."),
     * and cleanly extracts the exact search/auto-play query!
     */
    private fun parseAnywhereAppCommand(
        tokens: List<Token>,
        appCandidates: List<Pair<List<String>, String>>,
    ): VoiceAction.OpenApp? {
        var matchStart = -1
        var matchLen = 0
        var matchedCanonical = ""

        for (pos in tokens.indices) {
            for ((pattern, canonical) in appCandidates) {
                if (pattern.size > matchLen && startsWith(tokens, pos, pattern)) {
                    matchStart = pos
                    matchLen = pattern.size
                    matchedCanonical = canonical
                }
            }
            if (matchLen == 0) {
                val compact = tokens[pos].norm
                for ((pattern, canonical) in appCandidates) {
                    if (pattern.joinToString("") == compact) {
                        matchStart = pos
                        matchLen = 1
                        matchedCanonical = canonical
                        break
                    }
                }
            }
        }
        if (matchStart < 0) return null

        // Remove the app span + any preposition immediately before it ("ở trên YouTube", "trong app TikTok")
        var removeFrom = matchStart
        val removeTo = matchStart + matchLen
        for (prep in APP_PREPOSITIONS) {
            if (removeFrom >= prep.size && endsWith(tokens, 0, removeFrom, prep)) {
                removeFrom -= prep.size
                break
            }
        }

        val before = trimConversationalPreamble(tokens.subList(0, removeFrom))
        val after = tokens.subList(removeTo, tokens.size)
        val combined = ArrayList<Token>(before.size + after.size).apply {
            addAll(before)
            addAll(after)
        }

        val combinedNorm = combined.joinToString(" ") { it.norm }
        val isNav = matchedCanonical == "google maps" && (
            combinedNorm.contains("chi duong") || combinedNorm.contains("dan duong") || combinedNorm.contains("di den")
            )
        val isExplicitSearchOnly = combinedNorm.contains("chi tim") || combinedNorm.contains("tim kiem") ||
            (combined.firstOrNull()?.norm in setOf("tim", "search") &&
                !combinedNorm.contains("bai") && !combinedNorm.contains("nhac") &&
                !combinedNorm.contains("nghe") && !combinedNorm.contains("phat") && !combinedNorm.contains("xem"))
        val isMediaApp = matchedCanonical in setOf(
            "youtube", "youtube music", "spotify", "soundcloud", "zing mp3", "nhaccuatui", "fpt play", "tiktok",
        )
        val wantsPlay = !isExplicitSearchOnly && (
            isMediaApp ||
                combinedNorm.contains("nghe") || combinedNorm.contains("phat") || combinedNorm.contains("xem") ||
                combinedNorm.contains("bai") || combinedNorm.contains("video") || combinedNorm.contains("phim") ||
                combinedNorm.contains("nhac") || combinedNorm.contains("play") || combinedNorm.contains("bat") ||
                combinedNorm.contains("mo")
            )

        val query = stripLeadingActionNoise(trimPoliteFillers(combined))
        return VoiceAction.OpenApp(
            appHint = matchedCanonical,
            searchQuery = query.ifEmpty { null },
            navigate = isNav,
            autoPlay = wantsPlay && query.isNotEmpty(),
        )
    }

    /**
     * Slices past emotional/conversational preambles before an action verb:
     * e.g. "hôm nay buồn quá cho tao nghe bài Lạc Trôi" -> "nghe bài Lạc Trôi".
     */
    private fun trimConversationalPreamble(tokens: List<Token>): List<Token> {
        if (tokens.size < 3) return tokens
        val firstNorm = tokens[0].norm
        val actionVerbs = setOf("mo", "bat", "nghe", "xem", "phat", "tim", "kiem", "coi", "play", "search")
        if (firstNorm in actionVerbs) return tokens
        val verbIdx = tokens.indexOfFirst { it.norm in actionVerbs }
        if (verbIdx in 1 until tokens.size - 1) {
            return tokens.subList(verbIdx, tokens.size)
        }
        return tokens
    }

    /**
     * Detects implicit media intent ANYWHERE in the sentence when NO app was named
     * ("hôm nay buồn quá muốn nghe nhạc Trịnh Công Sơn" -> "nhạc Trịnh Công Sơn")
     * so Everest Box asks which app instead of opening a random app!
     */
    private fun parseSemanticImplicitMedia(tokens: List<Token>): String? {
        val prefixes = listOf(
            listOf("mo", "bai", "hat"),
            listOf("mo", "bai"),
            listOf("mo", "nhac"),
            listOf("bat", "bai", "hat"),
            listOf("bat", "bai"),
            listOf("bat", "nhac"),
            listOf("phat", "bai", "hat"),
            listOf("phat", "bai"),
            listOf("phat", "nhac"),
            listOf("nghe", "bai", "hat"),
            listOf("nghe", "bai"),
            listOf("nghe", "nhac"),
            listOf("nghe"),
            listOf("kiem", "bai", "hat"),
            listOf("kiem", "bai"),
            listOf("kiem", "nhac"),
            listOf("tim", "bai", "hat"),
            listOf("tim", "bai"),
            listOf("tim", "nhac"),
            listOf("xem", "video"),
            listOf("xem", "clip"),
            listOf("xem", "phim"),
            listOf("xem"),
            listOf("play"),
        )
        for (pos in tokens.indices) {
            for (prefix in prefixes) {
                if (startsWith(tokens, pos, prefix) && pos + prefix.size < tokens.size) {
                    val keepLast = prefix.last() in setOf("nhac", "phim")
                    val sliceStart = if (keepLast) pos + prefix.size - 1 else pos + prefix.size
                    val tail = trimPoliteFillers(tokens.subList(sliceStart, tokens.size))
                    val query = stripLeadingActionNoise(tail, preserveMediaNouns = true)
                    if (query.isNotEmpty()) return query
                }
            }
        }
        return null
    }

    /** Finds all distinct mentioned app names in order of appearance (used for natural split-screen commands). */
    private fun findAllMentionedApps(
        tokens: List<Token>,
        appCandidates: List<Pair<List<String>, String>>,
    ): List<String> {
        val found = ArrayList<String>(3)
        var pos = 0
        while (pos < tokens.size) {
            var matchedLen = 0
            var matchedCanon: String? = null
            for ((pattern, canonical) in appCandidates) {
                if (pattern.size > matchedLen && startsWith(tokens, pos, pattern)) {
                    matchedLen = pattern.size
                    matchedCanon = canonical
                }
            }
            if (matchedLen == 0) {
                val compact = tokens[pos].norm
                for ((pattern, canonical) in appCandidates) {
                    if (pattern.joinToString("") == compact) {
                        matchedLen = 1
                        matchedCanon = canonical
                        break
                    }
                }
            }
            if (matchedCanon != null && matchedLen > 0) {
                if (matchedCanon !in found) found += matchedCanon
                pos += matchedLen
            } else {
                pos++
            }
        }
        return found
    }

    /** Strips leading command verbs, conjunctions & casual fillers while keeping the clean search topic. */
    private fun stripLeadingActionNoise(tokens: List<Token>, preserveMediaNouns: Boolean = false): String {
        if (tokens.isEmpty()) return ""
        val noiseMulti = listOf(
            listOf("tim", "kiem", "tu", "khoa"),
            listOf("tim", "tu", "khoa"),
            listOf("tim", "kiem"),
            listOf("search", "for"),
            listOf("chi", "duong", "den"),
            listOf("chi", "duong", "toi"),
            listOf("dan", "duong", "den"),
            listOf("di", "den"),
            listOf("ung", "dung"),
            listOf("cho", "toi"),
            listOf("cho", "minh"),
            listOf("cho", "anh"),
            listOf("cho", "em"),
            listOf("cho", "tao"),
            listOf("giup", "toi"),
            listOf("giup", "minh"),
            listOf("giup", "anh"),
            listOf("giup", "em"),
            listOf("may", "cai"),
            listOf("mot", "bai"),
            listOf("bai", "hat"),
        )
        val noiseSingle = mutableSetOf(
            "mo", "bat", "chay", "vao", "open", "launch", "len", "tim", "kiem", "search",
            "xem", "coi", "nghe", "phat", "play", "va", "roi", "de", "cai", "app", "video", "clip",
            "bai", "thu",
        )
        if (preserveMediaNouns) {
            noiseSingle.remove("bai")
        }

        var start = 0
        var end = tokens.size
        while (start < end) {
            var matched = false
            for (m in noiseMulti) {
                if (!preserveMediaNouns || m != listOf("bai", "hat")) {
                    if (end - start >= m.size && startsWith(tokens, start, m)) {
                        start += m.size
                        matched = true
                        break
                    }
                }
            }
            if (matched) continue
            if (tokens[start].norm in noiseSingle) {
                start++
                continue
            }
            break
        }
        while (end > start && tokens[end - 1].norm in setOf("len", "thu")) {
            end--
        }
        return joinRaw(tokens, start, end)
    }

    private fun buildAppCandidateList(installedApps: List<InstalledApp>): List<Pair<List<String>, String>> {
        val list = ArrayList<Pair<List<String>, String>>()
        for ((alias, canonical) in KNOWN_APP_ALIASES) {
            list += alias.split(" ") to canonical
        }
        for (app in installedApps) {
            if (app.normalizedLabel.isNotEmpty()) {
                list += app.normalizedLabel.split(" ") to app.label
            }
        }
        return list.sortedByDescending { it.first.size }
    }

    private fun startsWith(tokens: List<Token>, offset: Int, pattern: List<String>): Boolean {
        if (offset + pattern.size > tokens.size) return false
        for (k in pattern.indices) {
            if (tokens[offset + k].norm != pattern[k]) return false
        }
        return true
    }

    private fun endsWith(tokens: List<Token>, start: Int, end: Int, pattern: List<String>): Boolean {
        if (end - start < pattern.size) return false
        val offset = end - pattern.size
        for (k in pattern.indices) {
            if (tokens[offset + k].norm != pattern[k]) return false
        }
        return true
    }

    private fun joinRaw(tokens: List<Token>, from: Int, to: Int): String =
        if (from >= to) "" else tokens.subList(from, to).joinToString(" ") { it.raw }.trim()
}
