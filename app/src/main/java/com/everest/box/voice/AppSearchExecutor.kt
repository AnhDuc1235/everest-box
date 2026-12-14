package com.everest.box.voice

import android.accessibilityservice.AccessibilityService
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.everest.box.core.AppCatalog
import com.everest.box.core.CallManager
import com.everest.box.core.CarAudioRouter
import com.everest.box.core.ContactsRepository
import com.everest.box.core.InstalledApp
import com.everest.box.core.MapNavHub
import com.everest.box.core.Permissions
import com.everest.box.core.Prefs
import com.everest.box.core.QuickApps
import com.everest.box.input.TouchInjectorService
import com.everest.box.media.MediaHub
import com.everest.box.overlay.SplitBubbleService
import com.everest.box.ui.MainActivity
import kotlin.math.roundToInt

sealed interface VoiceExecutionResult {
    data class Success(val message: String) : VoiceExecutionResult
    data class Partial(val message: String) : VoiceExecutionResult
    data class Error(val message: String) : VoiceExecutionResult
}

/**
 * End-to-end executor for conversational Vietnamese voice commands.
 * Completes the entire user intent immediately (direct call by name/number, instant Maps
 * navigation, auto-playing music/videos, volume/media control, split-screen, SMS).
 */
object AppSearchExecutor {

    private val main = Handler(Looper.getMainLooper())

    private data class KnownAppSpec(
        val aliases: List<String>,
        val packages: List<String>,
        val excluded: List<String> = emptyList(),
    )

    private val EXTRA_APPS = listOf(
        KnownAppSpec(
            aliases = listOf("youtube music", "yt music"),
            packages = listOf("com.google.android.apps.youtube.music"),
        ),
        KnownAppSpec(
            aliases = listOf("spotify"),
            packages = listOf("com.spotify.music"),
        ),
        KnownAppSpec(
            aliases = listOf("soundcloud", "sound cloud"),
            packages = listOf("com.soundcloud.android"),
        ),
        KnownAppSpec(
            aliases = listOf("zing mp3", "zingmp3"),
            packages = listOf("com.zing.mp3"),
        ),
        KnownAppSpec(
            aliases = listOf("nhaccuatui", "nhac cua tui"),
            packages = listOf("ht.nct"),
        ),
        KnownAppSpec(
            aliases = listOf("netflix"),
            packages = listOf("com.netflix.mediaclient"),
        ),
        KnownAppSpec(
            aliases = listOf("vieon"),
            packages = listOf("com.vieon.android"),
        ),
        KnownAppSpec(
            aliases = listOf("tv360"),
            packages = listOf("com.viettel.tv360"),
        ),
        KnownAppSpec(
            aliases = listOf("vtvgo", "vtv go"),
            packages = listOf("com.vtv.vtvgo"),
        ),
        KnownAppSpec(
            aliases = listOf("vietmap live", "vietmap", "viet map"),
            packages = listOf("vn.vietmap.live", "vn.vietmap.s2"),
        ),
        KnownAppSpec(
            aliases = listOf("facebook"),
            packages = listOf("com.facebook.katana"),
        ),
        KnownAppSpec(
            aliases = listOf("messenger"),
            packages = listOf("com.facebook.orca"),
        ),
        KnownAppSpec(
            aliases = listOf("telegram"),
            packages = listOf("org.telegram.messenger"),
        ),
        KnownAppSpec(
            aliases = listOf("shopee"),
            packages = listOf("com.shopee.vn"),
        ),
        KnownAppSpec(
            aliases = listOf("grab"),
            packages = listOf("com.grabtaxi.passenger"),
        ),
    )

    fun execute(context: Context, action: VoiceAction): VoiceExecutionResult = when (action) {
        is VoiceAction.Call -> executeCall(context, action)
        is VoiceAction.CallControl -> executeCallControl(context, action.command)
        is VoiceAction.SendMessage -> executeSendMessage(context, action)
        is VoiceAction.Navigate -> executeMaps(context, action.destination, navigate = true)
        is VoiceAction.FindNearby -> executeMaps(context, action.placeQuery, navigate = false)
        is VoiceAction.MapControl -> executeMapControl(context, action.command)
        is VoiceAction.OpenApp -> executeOpenApp(context, action)
        is VoiceAction.PlayMediaDefault -> VoiceExecutionResult.Partial(
            "Bạn muốn mở \"${action.query}\" trên ứng dụng nào? Hãy nói kèm tên app (VD: trên YouTube, Spotify…)",
        )
        is VoiceAction.NeedAppClarification -> VoiceExecutionResult.Partial(
            "Bạn muốn mở \"${action.query}\" trên ứng dụng nào? Hãy nói kèm tên app (VD: \"Mở ${action.query} trên YouTube\")",
        )
        is VoiceAction.MediaControl -> executeMediaControl(context, action.command)
        is VoiceAction.MediaSeek -> executeMediaSeek(action)
        is VoiceAction.VolumeControl -> executeVolumeControl(context, action.command)
        is VoiceAction.SetTheme -> executeSetTheme(action)
        is VoiceAction.SplitScreen -> executeSplitScreen(context, action)
        is VoiceAction.SystemNav -> executeSystemNav(context, action.command)
    }

    private fun executeCallControl(context: Context, cmd: CallControlCommand): VoiceExecutionResult = when (cmd) {
        CallControlCommand.END_CALL -> {
            CallManager.endCall(context)
            VoiceExecutionResult.Success("Đã kết thúc cuộc gọi")
        }
        CallControlCommand.ANSWER_CALL -> {
            CallManager.answerCall(context)
            VoiceExecutionResult.Success("Đã nghe máy")
        }
        CallControlCommand.TOGGLE_SPEAKER -> {
            CallManager.toggleSpeaker(context)
            VoiceExecutionResult.Success("Đã chuyển chế độ loa ngoài")
        }
        CallControlCommand.TOGGLE_MUTE -> {
            CallManager.toggleMute(context)
            VoiceExecutionResult.Success("Đã chuyển trạng thái micro")
        }
    }

    private fun executeMapControl(context: Context, cmd: MapVoiceCommand): VoiceExecutionResult = when (cmd) {
        MapVoiceCommand.StopNavigation -> {
            MapNavHub.stopNavigation()
            VoiceExecutionResult.Success("Đã dừng dẫn đường")
        }
        is MapVoiceCommand.SetBaseType -> {
            Prefs.mapBaseType.set(cmd.baseId)
            CallManager.bringEverestToFront(context)
            VoiceExecutionResult.Success("Đã chuyển bản đồ sang chế độ ${cmd.label}")
        }
        is MapVoiceCommand.SetDetailLayer -> {
            val cur = Prefs.mapDetails.value
            val next = if (cmd.enable) cur + cmd.detailId else cur - cmd.detailId
            Prefs.mapDetails.set(next)
            CallManager.bringEverestToFront(context)
            val verb = if (cmd.enable) "Đã bật lớp" else "Đã tắt lớp"
            VoiceExecutionResult.Success("$verb ${cmd.label}")
        }
    }

    private fun executeMediaSeek(action: VoiceAction.MediaSeek): VoiceExecutionResult {
        val cur = MediaHub.state.value
        val target = if (action.fromStart) 0L else (cur.currentPositionMs() + action.deltaMs).coerceAtLeast(0L)
        MediaHub.seekTo(target)
        return if (action.fromStart) {
            VoiceExecutionResult.Success("Đã phát lại bài hát từ đầu")
        } else {
            val sec = kotlin.math.abs(action.deltaMs / 1000L)
            val dir = if (action.deltaMs >= 0) "lên" else "lùi"
            VoiceExecutionResult.Success("Đã tua $dir $sec giây")
        }
    }

    private fun executeSetTheme(action: VoiceAction.SetTheme): VoiceExecutionResult {
        Prefs.bgWallpaperPath.set("")
        Prefs.bgThemeId.set(action.themeId)
        return VoiceExecutionResult.Success("Đã đổi sang hình nền động ${action.label}")
    }

    // ---------------------------------------------------------------- Call (Direct by Name or Number)

    private fun executeCall(context: Context, action: VoiceAction.Call): VoiceExecutionResult {
        val target = action.target?.trim().orEmpty()
        if (target.isEmpty()) {
            return if (ContactsRepository.openInDialer(context, null)) {
                VoiceExecutionResult.Success("Đang mở ứng dụng Gọi điện")
            } else {
                VoiceExecutionResult.Error("Không mở được ứng dụng Gọi điện")
            }
        }

        if (action.isPhoneNumber) {
            val ok = CallManager.startCall(context, target, displayName = target)
            return if (ok) {
                val hint = if (Permissions.hasCallPhonePermission(context)) "Đang gọi ngay số $target"
                else "Đã điền số $target (cấp quyền Gọi điện trong ⚙ để gọi luôn)"
                VoiceExecutionResult.Success(hint)
            } else {
                VoiceExecutionResult.Error("Không thể gọi số $target")
            }
        }

        // Look up contact name in phonebook and call IMMEDIATELY right inside Everest Box!
        if (!Permissions.hasContactsPermission(context)) {
            return VoiceExecutionResult.Error("Hãy cấp quyền Danh bạ trong ⚙ để gọi theo tên \"$target\"")
        }
        val contacts = ContactsRepository.loadAllSync(context)
        val matched = ContactsRepository.findBestMatch(contacts, target)
            ?: return VoiceExecutionResult.Error("Không tìm thấy \"$target\" trong danh bạ")

        val ok = CallManager.startCall(context, matched.cleanNumber, displayName = matched.name)
        return if (ok) {
            if (Permissions.hasCallPhonePermission(context)) {
                VoiceExecutionResult.Success("Đang gọi ngay cho ${matched.name} (${matched.phoneNumber})")
            } else {
                VoiceExecutionResult.Partial(
                    "Đã chọn ${matched.name}. Bật quyền \"Gọi trực tiếp\" trong ⚙ để gọi luôn không cần bấm thêm",
                )
            }
        } else {
            VoiceExecutionResult.Error("Không thể gọi cho ${matched.name}")
        }
    }

    // ---------------------------------------------------------------- SMS / Message

    private fun executeSendMessage(context: Context, action: VoiceAction.SendMessage): VoiceExecutionResult {
        val rawRecipient = action.recipient.trim()
        val digits = rawRecipient.filter { it.isDigit() || it == '+' }
        var targetNumber = if (digits.length >= 3 && rawRecipient.none { it.isLetter() }) digits else null
        var displayName = rawRecipient

        if (targetNumber == null) {
            if (!Permissions.hasContactsPermission(context)) {
                return VoiceExecutionResult.Error("Cấp quyền Danh bạ để nhắn tin cho \"$rawRecipient\"")
            }
            val matched = ContactsRepository.findBestMatch(ContactsRepository.loadAllSync(context), rawRecipient)
                ?: return VoiceExecutionResult.Error("Không tìm thấy \"$rawRecipient\" trong danh bạ")
            targetNumber = matched.cleanNumber
            displayName = matched.name
        }

        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$targetNumber")).apply {
            if (!action.body.isNullOrBlank()) putExtra("sms_body", action.body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent) }.isSuccess) {
            SplitBubbleService.show(context)
            val bodyNote = if (!action.body.isNullOrBlank()) ": \"${action.body}\"" else ""
            VoiceExecutionResult.Success("Đang soạn tin nhắn cho $displayName$bodyNote")
        } else {
            VoiceExecutionResult.Error("Không mở được ứng dụng Tin nhắn")
        }
    }

    // ---------------------------------------------------------------- In-App Map Navigation / Nearby

    private fun executeMaps(context: Context, place: String, navigate: Boolean): VoiceExecutionResult {
        // Stay 100% inside Everest Box's own map widget (never jump out to external Google Maps!)
        MapNavHub.request(place, startImmediately = navigate)
        CallManager.bringEverestToFront(context)
        val verb = if (navigate) "Đang dẫn đường trực tiếp trên bản đồ tới" else "Đang tìm trên bản đồ"
        return VoiceExecutionResult.Success("$verb \"$place\"")
    }

    // ---------------------------------------------------------------- Open / Search / Auto-Play Native Apps

    private fun executePlayMediaDefault(
        context: Context,
        action: VoiceAction.PlayMediaDefault,
    ): VoiceExecutionResult {
        val preferredOrder = if (action.preferVideo) {
            listOf("youtube", "fpt play", "tiktok")
        } else {
            listOf("youtube", "youtube music", "spotify", "zing mp3", "soundcloud")
        }
        val targetHint = preferredOrder.firstOrNull { resolveNativeApp(context, it) != null }
            ?: return VoiceExecutionResult.Error("Chưa cài YouTube hoặc ứng dụng nghe nhạc trên máy")
        return executeOpenApp(
            context,
            VoiceAction.OpenApp(appHint = targetHint, searchQuery = action.query, autoPlay = true),
        )
    }

    private fun executeOpenApp(context: Context, action: VoiceAction.OpenApp): VoiceExecutionResult {
        val app = resolveNativeApp(context, action.appHint)
            ?: return VoiceExecutionResult.Error("Chưa cài ứng dụng \"${action.appHint}\" trên điện thoại")

        val query = action.searchQuery?.trim().orEmpty()
        if (query.isEmpty()) {
            return if (AppCatalog.launchPackage(context, app.packageName)) {
                SplitBubbleService.show(context)
                VoiceExecutionResult.Success("Đang mở ${app.label}")
            } else {
                VoiceExecutionResult.Error("Không thể mở ${app.label}")
            }
        }

        // 1. Try native app-specific search / play / navigation intents (pinned to app.packageName).
        val intentUsed = tryNativeSearchIntent(context, app.packageName, query, action.navigate, action.autoPlay)
        if (intentUsed != NativeIntentResult.NONE) {
            SplitBubbleService.show(context)
            // Always schedule auto-play of the first track/video if the app lands on a search list!
            if (action.autoPlay) {
                TouchInjectorService.get()?.scheduleAutoPlayFirstResult(
                    app.packageName,
                    delayMs = if (intentUsed == NativeIntentResult.PLAYED_DIRECTLY) 2300L else 1700L,
                )
            }
            val verb = if (action.autoPlay) "Đang mở và phát" else "Đang tìm"
            return VoiceExecutionResult.Success("$verb \"$query\" trên ${app.label}")
        }

        // 2. Launch the native app and use TouchInjectorService to type, submit (and auto-play) in-app.
        if (!AppCatalog.launchPackage(context, app.packageName)) {
            return VoiceExecutionResult.Error("Không thể mở ${app.label}")
        }
        SplitBubbleService.show(context)

        val injector = TouchInjectorService.get()
        return if (injector != null) {
            injector.scheduleInAppSearch(app.packageName, query, autoPlayFirst = action.autoPlay)
            val verb = if (action.autoPlay) "Đang mở ${app.label} và phát" else "Đang mở ${app.label} và tìm"
            VoiceExecutionResult.Success("$verb \"$query\"")
        } else {
            VoiceExecutionResult.Partial(
                "Đã mở ${app.label}. Bật quyền Trợ năng để tự động điền tìm kiếm \"$query\"",
            )
        }
    }

    // ---------------------------------------------------------------- Media & Volume Controls

    private fun executeMediaControl(context: Context, command: MediaCommand): VoiceExecutionResult {
        return when (command) {
            MediaCommand.PLAY -> {
                MediaHub.play(context)
                VoiceExecutionResult.Success("Đã tiếp tục phát nhạc")
            }
            MediaCommand.PAUSE -> {
                MediaHub.pause(context)
                VoiceExecutionResult.Success("Đã tạm dừng nhạc")
            }
            MediaCommand.NEXT -> {
                MediaHub.skipNext(context)
                VoiceExecutionResult.Success("Đã chuyển sang bài tiếp theo")
            }
            MediaCommand.PREVIOUS -> {
                MediaHub.skipPrevious(context)
                VoiceExecutionResult.Success("Đã quay lại bài trước")
            }
        }
    }

    private fun executeVolumeControl(context: Context, command: VolumeCommand): VoiceExecutionResult {
        val am = context.getSystemService(AudioManager::class.java)
            ?: return VoiceExecutionResult.Error("Không chỉnh được âm lượng")
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val step = (max * 0.2f).roundToInt().coerceAtLeast(1)

        val target = when (command) {
            VolumeCommand.Up -> (cur + step).coerceAtMost(max)
            VolumeCommand.Down -> (cur - step).coerceAtLeast(0)
            VolumeCommand.Mute -> 0
            VolumeCommand.Max -> max
            is VolumeCommand.SetPercent -> (command.percent / 100f * max).roundToInt().coerceIn(0, max)
        }
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        CarAudioRouter.syncVolumes(context)
        val pct = (target * 100f / max).roundToInt()
        val msg = when (command) {
            VolumeCommand.Mute -> "Đã tắt tiếng (0%)"
            VolumeCommand.Max -> "Đã mở âm lượng tối đa (100%)"
            else -> "Đã chỉnh âm lượng thành $pct%"
        }
        return VoiceExecutionResult.Success(msg)
    }

    // ---------------------------------------------------------------- Split-Screen & System Navigation

    private fun executeSplitScreen(context: Context, action: VoiceAction.SplitScreen): VoiceExecutionResult {
        if (action.count >= 3) {
            Prefs.splitModeCount.set(action.count.coerceIn(2, 4))
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(SplitBubbleService.EXTRA_OPEN_MULTI_SPLIT, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { context.startActivity(intent) }
            return VoiceExecutionResult.Success("Đang mở bố cục chia ${action.count} màn hình")
        }
        val injector = TouchInjectorService.get()
            ?: return VoiceExecutionResult.Error("Bật quyền Trợ năng trong ⚙ để chia đôi màn hình bằng giọng nói")

        if (action.leftAppHint == null || action.rightAppHint == null) {
            injector.toggleSplitScreen()
            return VoiceExecutionResult.Success("Đã bật chế độ chia đôi màn hình")
        }

        val left = resolveNativeApp(context, action.leftAppHint)
            ?: return VoiceExecutionResult.Error("Chưa cài \"${action.leftAppHint}\" trên điện thoại")
        val right = resolveNativeApp(context, action.rightAppHint)
            ?: return VoiceExecutionResult.Error("Chưa cài \"${action.rightAppHint}\" trên điện thoại")

        val leftIntent = context.packageManager.getLaunchIntentForPackage(left.packageName)
        val rightIntent = context.packageManager.getLaunchIntentForPackage(right.packageName)
        if (leftIntent == null || rightIntent == null) {
            return VoiceExecutionResult.Error("Không thể mở chia đôi ${left.label} và ${right.label}")
        }

        val appCtx = context.applicationContext
        runCatching {
            appCtx.startActivity(leftIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        main.postDelayed({ injector.toggleSplitScreen() }, 650L)
        main.postDelayed({
            runCatching {
                appCtx.startActivity(
                    rightIntent.addFlags(
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
                    ),
                )
            }
            SplitBubbleService.show(appCtx)
        }, 1400L)
        return VoiceExecutionResult.Success("Đang chia đôi màn hình: ${left.label} + ${right.label}")
    }

    private fun executeSystemNav(context: Context, command: SystemNavCommand): VoiceExecutionResult = when (command) {
        SystemNavCommand.HOME_EVEREST -> {
            runCatching {
                context.startActivity(
                    Intent(context, MainActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
                    ),
                )
            }
            VoiceExecutionResult.Success("Đã quay về Everest Box")
        }
        SystemNavCommand.BACK -> {
            val ok = TouchInjectorService.get()?.global(AccessibilityService.GLOBAL_ACTION_BACK) == true
            if (ok) VoiceExecutionResult.Success("Đã quay lại")
            else VoiceExecutionResult.Error("Bật quyền Trợ năng để dùng lệnh Quay lại")
        }
        SystemNavCommand.LANDSCAPE_ON -> {
            Prefs.forceLandscape.set(true)
            VoiceExecutionResult.Success("Đã bật xoay ngang màn hình")
        }
        SystemNavCommand.LANDSCAPE_OFF -> {
            Prefs.forceLandscape.set(false)
            VoiceExecutionResult.Success("Đã trả về xoay tự động")
        }
    }

    // ---------------------------------------------------------------- Helpers

    private fun resolveNativeApp(context: Context, hint: String): InstalledApp? {
        val norm = AppCatalog.normalize(hint)
        if (norm.isEmpty()) return null

        QuickApps.all.firstOrNull { qa ->
            !qa.isDialer && (
                AppCatalog.normalize(qa.label) == norm ||
                    qa.aliases.any { AppCatalog.normalize(it) == norm }
                )
        }?.let { qa ->
            QuickApps.resolve(context, qa)?.let { return it }
        }

        EXTRA_APPS.firstOrNull { spec ->
            spec.aliases.any { AppCatalog.normalize(it) == norm }
        }?.let { spec ->
            AppCatalog.resolveInstalledPackage(context, spec.packages, spec.aliases, spec.excluded)
                ?.let { return it }
        }

        return AppCatalog.findBySpokenName(context, hint)
    }

    private enum class NativeIntentResult { NONE, PLAYED_DIRECTLY, SEARCH_LIST }

    private fun tryNativeSearchIntent(
        context: Context,
        pkg: String,
        query: String,
        navigate: Boolean,
        autoPlay: Boolean,
    ): NativeIntentResult {
        val candidates = ArrayList<Pair<Intent, NativeIntentResult>>()

        // Google Maps native search / turn-by-turn navigation
        if (pkg == "com.google.android.apps.maps") {
            val uri = if (navigate) {
                Uri.parse("google.navigation:q=${Uri.encode(query)}")
            } else {
                Uri.parse("geo:0,0?q=${Uri.encode(query)}")
            }
            candidates += Intent(Intent.ACTION_VIEW, uri).setPackage(pkg) to NativeIntentResult.PLAYED_DIRECTLY
        }

        // Music apps (Spotify, YouTube Music, Zing MP3, SoundCloud, NhacCuaTui): auto-play directly!
        if (pkg in setOf(
                "com.spotify.music",
                "com.google.android.apps.youtube.music",
                "com.zing.mp3",
                "com.soundcloud.android",
                "ht.nct",
            )
        ) {
            candidates += Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                .setPackage(pkg)
                .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Media.ENTRY_CONTENT_TYPE)
                .putExtra(MediaStore.EXTRA_MEDIA_TITLE, query)
                .putExtra(SearchManager.QUERY, query) to NativeIntentResult.PLAYED_DIRECTLY
            candidates += Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                .setPackage(pkg)
                .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                .putExtra(SearchManager.QUERY, query) to NativeIntentResult.PLAYED_DIRECTLY
        }

        // YouTube: prioritize MEDIA_PLAY_FROM_SEARCH so YouTube auto-plays the song directly!
        if (pkg.contains("youtube", ignoreCase = true) && !pkg.contains("music", ignoreCase = true)) {
            if (autoPlay) {
                candidates += Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                    .setPackage(pkg)
                    .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                    .putExtra(MediaStore.EXTRA_MEDIA_TITLE, query)
                    .putExtra(SearchManager.QUERY, query) to NativeIntentResult.PLAYED_DIRECTLY
                candidates += Intent(Intent.ACTION_SEARCH)
                    .setPackage(pkg)
                    .putExtra(SearchManager.QUERY, query) to NativeIntentResult.SEARCH_LIST
            } else {
                candidates += Intent(Intent.ACTION_SEARCH)
                    .setPackage(pkg)
                    .putExtra(SearchManager.QUERY, query) to NativeIntentResult.SEARCH_LIST
            }
        }

        // Generic native ACTION_SEARCH for any app that explicitly supports it
        candidates += Intent(Intent.ACTION_SEARCH)
            .setPackage(pkg)
            .putExtra(SearchManager.QUERY, query) to NativeIntentResult.SEARCH_LIST

        val pm = context.packageManager
        for ((intent, kind) in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (pm.resolveActivity(intent, 0) != null) {
                if (runCatching { context.startActivity(intent) }.isSuccess) {
                    return kind
                }
            }
        }
        return NativeIntentResult.NONE
    }
}
