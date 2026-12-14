package com.everest.box.voice

import com.everest.box.core.AppCatalog
import com.everest.box.core.ContactsRepository
import com.everest.box.core.InstalledApp
import com.everest.box.core.PhoneContact
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandParserTest {

    private val sampleInstalled = listOf(
        InstalledApp("com.google.android.youtube", "YouTube", AppCatalog.normalize("YouTube")),
        InstalledApp("com.fptplay.activity", "FPT Play", AppCatalog.normalize("FPT Play")),
        InstalledApp("com.ss.android.ugc.trill", "TikTok", AppCatalog.normalize("TikTok")),
        InstalledApp("com.zing.zalo", "Zalo", AppCatalog.normalize("Zalo")),
        InstalledApp("com.google.android.apps.maps", "Maps", AppCatalog.normalize("Maps")),
        InstalledApp("com.spotify.music", "Spotify", AppCatalog.normalize("Spotify")),
        InstalledApp("com.soundcloud.android", "SoundCloud", AppCatalog.normalize("SoundCloud")),
        InstalledApp("com.custom.camera", "VietMap S2", AppCatalog.normalize("VietMap S2")),
    )

    @Test
    fun parsesConversationalOpenContentOnApp() {
        assertEquals(
            VoiceAction.OpenApp("youtube", "Sơn Tùng", autoPlay = true),
            VoiceCommandParser.parse("Mở bài Sơn Tùng trên YouTube", sampleInstalled),
        )
        assertEquals(
            VoiceAction.OpenApp("youtube", "Lạc Trôi", autoPlay = true),
            VoiceCommandParser.parse("Everest ơi mở giúp tôi bài hát Lạc Trôi trên YouTube nhé", sampleInstalled),
        )
        assertEquals(
            VoiceAction.OpenApp("spotify", "Trịnh Công Sơn", autoPlay = true),
            VoiceCommandParser.parse("Nghe bài Trịnh Công Sơn trên Spotify đi", sampleInstalled),
        )
        assertEquals(
            VoiceAction.OpenApp("fpt play", "phim Mai", autoPlay = true),
            VoiceCommandParser.parse("Cho tôi xem phim Mai trên FPT Play", sampleInstalled),
        )
        assertEquals(
            VoiceAction.OpenApp("tiktok", "review Ford Everest", autoPlay = false),
            VoiceCommandParser.parse("Tìm kiếm review Ford Everest trong TikTok", sampleInstalled),
        )
    }

    @Test
    fun parsesAppFirstAndImplicitMedia() {
        assertEquals(
            VoiceAction.OpenApp("youtube", "nhạc Sơn Tùng MTP", autoPlay = true),
            VoiceCommandParser.parse("Mở YouTube tìm nhạc Sơn Tùng MTP", sampleInstalled),
        )
        assertEquals(
            VoiceAction.OpenApp("fpt play", "Ngoại hạng Anh", autoPlay = true),
            VoiceCommandParser.parse("Mở FPT Play xem Ngoại hạng Anh", sampleInstalled),
        )
        assertEquals(
            VoiceAction.OpenApp("youtube", "nhạc Trịnh Công Sơn", autoPlay = true),
            VoiceCommandParser.parse("YouTube nhạc Trịnh Công Sơn", sampleInstalled),
        )
        assertEquals(
            VoiceAction.NeedAppClarification("Sơn Tùng MTP"),
            VoiceCommandParser.parse("Mở bài Sơn Tùng MTP", sampleInstalled),
        )
        assertEquals(
            VoiceAction.NeedAppClarification("nhạc bolero"),
            VoiceCommandParser.parse("Nghe nhạc bolero đi", sampleInstalled),
        )
    }

    @Test
    fun parsesNavigationAndNearby() {
        assertEquals(
            VoiceAction.Navigate("sân bay Nội Bài"),
            VoiceCommandParser.parse("Chỉ đường cho tôi đến sân bay Nội Bài", sampleInstalled),
        )
        assertEquals(
            VoiceAction.Navigate("Hồ Gươm"),
            VoiceCommandParser.parse("Đưa tôi đi đến Hồ Gươm nhé", sampleInstalled),
        )
        assertEquals(
            VoiceAction.Navigate("nhà"),
            VoiceCommandParser.parse("Đưa tôi về nhà", sampleInstalled),
        )
        assertEquals(
            VoiceAction.FindNearby("cây xăng gần đây"),
            VoiceCommandParser.parse("Tìm cây xăng gần đây", sampleInstalled),
        )
        assertEquals(
            VoiceAction.FindNearby("Quán phở gần nhất"),
            VoiceCommandParser.parse("Quán phở gần nhất", sampleInstalled),
        )
    }

    @Test
    fun parsesDirectCallsAndSms() {
        assertEquals(
            VoiceAction.Call("anh Nam", isPhoneNumber = false),
            VoiceCommandParser.parse("Gọi cho anh Nam", sampleInstalled),
        )
        assertEquals(
            VoiceAction.Call("vợ", isPhoneNumber = false),
            VoiceCommandParser.parse("Gọi điện cho vợ giúp tôi nhé", sampleInstalled),
        )
        assertEquals(
            VoiceAction.Call("0912345678", isPhoneNumber = true),
            VoiceCommandParser.parse("Gọi 0912 345 678", sampleInstalled),
        )
        assertEquals(
            VoiceAction.Call(null, isPhoneNumber = false),
            VoiceCommandParser.parse("Mở gọi điện", sampleInstalled),
        )
        assertEquals(
            VoiceAction.SendMessage("vợ", "anh đang trên đường về"),
            VoiceCommandParser.parse("Nhắn tin cho vợ là anh đang trên đường về", sampleInstalled),
        )
    }

    @Test
    fun parsesMediaVolumeSplitAndSystemControls() {
        assertEquals(VoiceAction.MediaControl(MediaCommand.PAUSE), VoiceCommandParser.parse("Tạm dừng nhạc"))
        assertEquals(VoiceAction.MediaControl(MediaCommand.NEXT), VoiceCommandParser.parse("Bài tiếp theo đi"))
        assertEquals(VoiceAction.MediaControl(MediaCommand.PREVIOUS), VoiceCommandParser.parse("Quay lại bài trước"))
        assertEquals(VoiceAction.VolumeControl(VolumeCommand.Up), VoiceCommandParser.parse("Tăng âm lượng"))
        assertEquals(VoiceAction.VolumeControl(VolumeCommand.Down), VoiceCommandParser.parse("Nhỏ lại nhé"))
        assertEquals(VoiceAction.VolumeControl(VolumeCommand.Mute), VoiceCommandParser.parse("Tắt tiếng"))
        assertEquals(VoiceAction.VolumeControl(VolumeCommand.SetPercent(70)), VoiceCommandParser.parse("Chỉnh âm lượng 70%"))
        assertEquals(
            VoiceAction.SplitScreen("google maps", "youtube"),
            VoiceCommandParser.parse("Chia đôi màn hình Bản đồ và YouTube", sampleInstalled),
        )
        assertEquals(VoiceAction.SplitScreen(), VoiceCommandParser.parse("Bật chia đôi màn hình"))
        assertEquals(VoiceAction.SystemNav(SystemNavCommand.HOME_EVEREST), VoiceCommandParser.parse("Về Everest Box"))
    }

    @Test
    fun fuzzyMatchesVietnameseContacts() {
        val contacts = listOf(
            PhoneContact("1", "Nguyễn Văn Nam", AppCatalog.normalize("Nguyễn Văn Nam"), "0912345678", "0912345678", null),
            PhoneContact("2", "Vợ Yêu", AppCatalog.normalize("Vợ Yêu"), "0988777666", "0988777666", null),
            PhoneContact("3", "Mẹ", AppCatalog.normalize("Mẹ"), "0901112222", "0901112222", null),
        )
        assertEquals("0912345678", ContactsRepository.findBestMatch(contacts, "anh Nam")?.cleanNumber)
        assertEquals("0988777666", ContactsRepository.findBestMatch(contacts, "vợ")?.cleanNumber)
        assertEquals("0901112222", ContactsRepository.findBestMatch(contacts, "mẹ")?.cleanNumber)
    }

    @Test
    fun understandsCasualEverydayVietnameseSpeech() {
        assertEquals(
            VoiceAction.OpenApp("youtube", "độ xe Ford Everest", autoPlay = true),
            VoiceCommandParser.parse("Anh muốn xem mấy cái video độ xe Ford Everest ở trên YouTube giúp anh", sampleInstalled),
        )
        assertEquals(
            VoiceAction.NeedAppClarification("Lạc Trôi của Sơn Tùng"),
            VoiceCommandParser.parse("Cho anh nghe bài Lạc Trôi của Sơn Tùng đi", sampleInstalled),
        )
        // Random phrase with no app mentioned must NEVER launch any external app!
        assertEquals(
            null,
            VoiceCommandParser.parse("Hôm nay trời đẹp quá", sampleInstalled),
        )
        assertEquals(
            VoiceAction.OpenApp("tiktok", null, autoPlay = false),
            VoiceCommandParser.parse("Mở cái TikTok lên xem nào", sampleInstalled),
        )
        assertEquals(
            VoiceAction.VolumeControl(VolumeCommand.Up),
            VoiceCommandParser.parse("Nhạc bé quá cho to lên tý đi"),
        )
        assertEquals(
            VoiceAction.VolumeControl(VolumeCommand.Down),
            VoiceCommandParser.parse("Âm thanh to quá giảm bớt xuống"),
        )
        assertEquals(
            VoiceAction.MediaControl(MediaCommand.NEXT),
            VoiceCommandParser.parse("Bài này chán quá chuyển sang bài khác đi"),
        )
        assertEquals(
            VoiceAction.FindNearby("cây xăng gần đây"),
            VoiceCommandParser.parse("Xe hết xăng rồi tìm chỗ đổ xăng"),
        )
        assertEquals(
            VoiceAction.FindNearby("quán ăn gần đây"),
            VoiceCommandParser.parse("Đói bụng quá"),
        )
        assertEquals(
            VoiceAction.Navigate("sân bay Nội Bài"),
            VoiceCommandParser.parse("Anh muốn đi ra sân bay Nội Bài"),
        )
        assertEquals(
            VoiceAction.Navigate("Hồ Gươm"),
            VoiceCommandParser.parse("Ra Hồ Gươm mất bao lâu"),
        )
        assertEquals(
            VoiceAction.Call("anh Nam", isPhoneNumber = false),
            VoiceCommandParser.parse("Gọi thử cho anh Nam xem sao"),
        )
        // Multi-hypothesis ASR recovery
        val recovered = VoiceCommandParser.parseBest(
            listOf("mở bài sơn tùng trên du tục", "mở bài sơn tùng trên youtube"),
            sampleInstalled,
        )
        assertEquals(
            VoiceAction.OpenApp("youtube", "sơn tùng", autoPlay = true),
            recovered?.second,
        )
    }

    @Test
    fun understandsV4SmartCarAndFuzzyContactCommands() {
        // Active call controls
        assertEquals(
            VoiceAction.CallControl(CallControlCommand.END_CALL),
            VoiceCommandParser.parse("Cúp máy giúp anh đi"),
        )
        assertEquals(
            VoiceAction.CallControl(CallControlCommand.TOGGLE_SPEAKER),
            VoiceCommandParser.parse("Bật loa ngoài lên"),
        )
        // Conversational call trigger + fuzzy phonetic contact matching ("Thế Anh" -> "Thế An")
        assertEquals(
            VoiceAction.Call("Thế An", isPhoneNumber = false),
            VoiceCommandParser.parse("Tôi muốn nói chuyện với Thế An"),
        )
        val contacts = listOf(
            PhoneContact("1", "Thế An", AppCatalog.normalize("Thế An"), "0911223344", "0911223344", null),
            PhoneContact("2", "Bác Yến", AppCatalog.normalize("Bác Yến"), "0943534857", "0943534857", null),
        )
        assertEquals("0911223344", ContactsRepository.findBestMatch(contacts, "Thế Anh")?.cleanNumber)
        assertEquals("0911223344", ContactsRepository.findBestMatch(contacts, "Tế An")?.cleanNumber)

        // Map controls & stop navigation
        assertEquals(
            VoiceAction.MapControl(MapVoiceCommand.StopNavigation),
            VoiceCommandParser.parse("Dừng dẫn đường đi"),
        )
        assertEquals(
            VoiceAction.MapControl(MapVoiceCommand.SetBaseType("satellite", "Vệ tinh")),
            VoiceCommandParser.parse("Chuyển sang bản đồ vệ tinh"),
        )
        assertEquals(
            VoiceAction.MapControl(MapVoiceCommand.SetDetailLayer("traffic", "Giao thông", true)),
            VoiceCommandParser.parse("Bật lớp giao thông xem kẹt xe"),
        )

        // Media seek
        assertEquals(
            VoiceAction.MediaSeek(deltaMs = 30_000L, fromStart = false),
            VoiceCommandParser.parse("Tua lên 30 giây"),
        )
        assertEquals(
            VoiceAction.MediaSeek(deltaMs = -60_000L, fromStart = false),
            VoiceCommandParser.parse("Tua lại 1 phút"),
        )
        assertEquals(
            VoiceAction.MediaSeek(deltaMs = 0L, fromStart = true),
            VoiceCommandParser.parse("Phát lại từ đầu"),
        )

        // Multi-screen 3/4 split & PS4/PS5 live wallpapers
        assertEquals(
            VoiceAction.SplitScreen(count = 3),
            VoiceCommandParser.parse("Chia 3 màn hình"),
        )
        assertEquals(
            VoiceAction.SetTheme("ps5_silk", "PS5"),
            VoiceCommandParser.parse("Đổi hình nền PS5"),
        )
    }

    @Test
    fun understandsUnstructuredNaturalIntentRegardlessOfWordOrder() {
        // Emotional preamble + app at end + trailing filler -> clean topic & autoPlay!
        assertEquals(
            VoiceAction.OpenApp("youtube", "Lạc Trôi của Sơn Tùng", autoPlay = true),
            VoiceCommandParser.parse(
                "Hôm nay buồn quá cho tao nghe bài Lạc Trôi của Sơn Tùng ở trên YouTube cho đỡ chán đi",
                sampleInstalled,
            ),
        )
        // Emotional preamble + NO app mentioned -> asks clarification, NEVER opens external app!
        assertEquals(
            VoiceAction.NeedAppClarification("nhạc Trịnh Công Sơn"),
            VoiceCommandParser.parse(
                "Hôm nay buồn quá muốn nghe nhạc Trịnh Công Sơn",
                sampleInstalled,
            ),
        )
        // Natural call buried mid-sentence with purpose clause -> cleanly calls Thế An!
        assertEquals(
            VoiceAction.Call("Thế An", isPhoneNumber = false),
            VoiceCommandParser.parse(
                "Hôm nay rảnh quá nhấc máy gọi thử cho Thế An hỏi xem đang ở đâu đi",
                sampleInstalled,
            ),
        )
        assertEquals(
            VoiceAction.Call("mẹ", isPhoneNumber = false),
            VoiceCommandParser.parse("Máy ơi gọi hộ anh cho mẹ bảo tối nay về muộn", sampleInstalled),
        )
        // Natural navigation mid-sentence with trailing activity -> clean destination!
        assertEquals(
            VoiceAction.Navigate("Aeon Mall Long Biên"),
            VoiceCommandParser.parse(
                "Tối nay đưa cả nhà qua Aeon Mall Long Biên ăn tối nhé",
                sampleInstalled,
            ),
        )
        assertEquals(
            VoiceAction.Navigate("sân bay Nội Bài"),
            VoiceCommandParser.parse(
                "Chút nữa chạy ra sân bay Nội Bài đường nào nhanh nhất",
                sampleInstalled,
            ),
        )
        assertEquals(
            VoiceAction.Navigate("nhà"),
            VoiceCommandParser.parse("Muộn rồi về nhà thôi", sampleInstalled),
        )
        // Natural split-screen without rigid "chia đôi" prefix!
        assertEquals(
            VoiceAction.SplitScreen("youtube", "google maps", count = 2),
            VoiceCommandParser.parse(
                "Màn hình to quá vừa xem YouTube vừa bật Bản đồ chạy cạnh nhau đi",
                sampleInstalled,
            ),
        )
        // Natural SMS mid-sentence with "bảo"
        assertEquals(
            VoiceAction.SendMessage("vợ", "10 phút nữa anh về"),
            VoiceCommandParser.parse("Nhắn hộ anh cho vợ bảo 10 phút nữa anh về", sampleInstalled),
        )
        // Indirect human volume / media / map / driving-need expressions
        assertEquals(
            VoiceAction.VolumeControl(VolumeCommand.Up),
            VoiceCommandParser.parse("Chẳng nghe thấy gì cả"),
        )
        assertEquals(
            VoiceAction.VolumeControl(VolumeCommand.Down),
            VoiceCommandParser.parse("Ồn ào quá đau đầu ghê"),
        )
        assertEquals(
            VoiceAction.VolumeControl(VolumeCommand.SetPercent(50)),
            VoiceCommandParser.parse("Để loa một nửa thôi"),
        )
        assertEquals(
            VoiceAction.MediaControl(MediaCommand.PREVIOUS),
            VoiceCommandParser.parse("Nghe lại bài lúc nãy đi"),
        )
        assertEquals(
            VoiceAction.MapControl(MapVoiceCommand.SetDetailLayer("traffic", "Giao thông", true)),
            VoiceCommandParser.parse("Xem phía trước có tắc đường không"),
        )
        assertEquals(
            VoiceAction.FindNearby("nhà thuốc gần đây"),
            VoiceCommandParser.parse("Đau đầu quá cần mua thuốc"),
        )
        assertEquals(
            VoiceAction.FindNearby("gara sửa xe gần đây"),
            VoiceCommandParser.parse("Xe bị thủng lốp rồi"),
        )
    }
}
