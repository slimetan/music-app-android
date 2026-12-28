package com.tantan.music_app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackTest {
    private val folders = listOf("Recordings/", "Call/")
    private fun hide(ms: Long, dir: String = "Music/", recording: Boolean = false, system: Boolean = false) = hideReason(ms, dir, recording, system, folders)
    private fun track(title: String, artist: String? = null, path: String = "/m/$title.mp3", hide: HideReason? = null) = Track(path, "", title, artist, 60_000, 0, hide)

    @Test fun `loc theo thoi luong`() {
        assertEquals(HideReason.SHORT, hide(29_999))
        assertNull(hide(30_000))
        assertNull(hide(0))
    }

    @Test fun `loc ghi am va am he thong`() {
        assertEquals(HideReason.RECORDING, hide(600_000, recording = true))
        assertEquals(HideReason.RECORDING, hide(5_000, "recordings/Voice Recorder/"))
        assertNull(hide(600_000, "Music/Recordings/"))
        assertEquals(HideReason.SYSTEM, hide(600_000, "Notifications/", system = true))
    }

    @Test fun `cat ma thua cuoi ten`() {
        assertEquals("[Cooking With Valkyries] OP- Taste of home 🍕 - Honkai Impact 3rd", displayTitle("[Cooking With Valkyries] OP- Taste of home 🍕 - Honkai Impact 3rd_5pOKYkAN_3k_320kbps"))
        assertEquals("Bai", displayTitle("Bai_jiZOPmAbCdE"))
    }

    @Test fun `ten that giu nguyen`() {
        listOf("2NE1 - LONELY M_V", "Song_Performance", "Song_English_Ver", "959294950809785", "[4K] 3D () -Burenai ai de - Hatsune Miku-", "--AS - Nightcore- Hanasanaide Yo -", "_5pOKYkAN_3k", "AC_DC-Thunder1990", "Hoa-RemixDJ2024")
            .forEach { assertEquals(it, displayTitle(it)) }
    }

    @Test fun `tim khong dau va chu rong`() {
        assertEquals("dem dong", fold("Đêm Đông"))
        assertEquals("abc", fold("ＡＢＣ"))
        assertTrue(fold("hanasa") in track("--AS - Nightcore- Hanasanaide Yo -").searchKey)
    }

    @Test fun `nhom chu cai va thu tu`() {
        val names = listOf("花澤香菜", "Đêm", "(Not) A Devil", "[4K] 3D", "2R", "---")
        assertEquals("•DN###", names.map { track(it).section }.joinToString(""))
        assertEquals(listOf("---", "2R", "[4K] 3D", "Đêm", "(Not) A Devil", "花澤香菜"), names.map { track(it) }.sortedByMode(SortBy.TITLE).map { it.title })
    }

    @Test fun `do toi theo anh`() {
        assertEquals(DEFAULT_DIM, autoDim(List(100) { 0 }))
        assertEquals(63, autoDim(List(100) { 255 }))
        assertEquals(63, autoDim(List(80) { 0 } + List(20) { 255 }))
        assertEquals(DEFAULT_DIM, autoDim(emptyList()))
    }

    @Test fun `bat tat loc va cho hien lai`() {
        val rec = track("a", hide = HideReason.RECORDING)
        assertEquals(HideReason.RECORDING, Settings().hiddenBy(rec))
        assertNull(Settings(hideRecordings = false).hiddenBy(rec))
        assertNull(Settings(alwaysShow = setOf(rec.path)).hiddenBy(rec))
        assertEquals(HideReason.RECORDING, Settings(hideShort = false).hiddenBy(rec))
    }

    @Test fun `thung rac dem nguoc va het han`() {
        val e = TrashEntry(addedAt = 5, deleteAt = 100_000)
        assertEquals(30L, e.secondsLeft(70_000))
        assertEquals(1L, e.secondsLeft(99_999))
        assertEquals(false, e.expired(99_999))
        assertEquals(true, e.expired(100_000))
        assertEquals(0L, e.secondsLeft(200_000))
    }

    @Test fun `chi xoa dung tep da het gio`() {
        val e = TrashEntry(addedAt = 5, deleteAt = 100)
        assertEquals(false, e.mayDelete(addedAtNow = 5, now = 99))
        assertEquals(true, e.mayDelete(addedAtNow = 5, now = 100))
        assertEquals(false, e.mayDelete(addedAtNow = 6, now = 100))
    }

    @Test fun `luu va doc lai thung rac`() {
        val trash = mapOf("/m/a | b.mp3" to TrashEntry(1, 2), "/m/花.mp3" to TrashEntry(3, 4))
        assertEquals(trash, decodeTrash(encodeTrash(trash)))
        assertEquals(emptyMap<String, TrashEntry>(), decodeTrash(setOf("hỏng", "a|b|/m/x.mp3")))
    }

    @Test fun `lam sach ten app`() {
        assertEquals("Nhạc của tôi 🎵", cleanAppName("  Nhạc của tôi 🎵 "))
        assertEquals("a b", cleanAppName("a\n\u202E\u0000b"))
        assertEquals("🎵".repeat(MAX_APP_NAME), cleanAppName("🎵".repeat(MAX_APP_NAME + 5)))
        assertEquals(DEFAULT_APP_NAME, Settings(appName = cleanAppName(" \n ")).title)
        assertEquals("<b>x</b>", cleanAppName("<b>x</b>"))
    }

    @Test fun `hien thoi gian`() {
        assertEquals("3:05", formatTime(185_999))
        assertEquals("1:00:01", formatTime(3_601_000))
    }
}
