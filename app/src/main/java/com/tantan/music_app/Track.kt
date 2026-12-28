package com.tantan.music_app

import java.text.Normalizer
import kotlin.math.ceil

const val MIN_DURATION_MS = 30_000L

enum class HideReason(val label: String) {
    SHORT("Dưới 30 giây"),
    RECORDING("File ghi âm"),
    SYSTEM("Chuông / thông báo"),
}

data class Track(
    val path: String,
    val uri: String,
    val title: String,
    val artist: String?,
    val durationMs: Long,
    val addedAt: Long,
    val hide: HideReason?,
) {
    val folder: String = path.substringBeforeLast('/').substringAfterLast('/')
    val sortKey: String = fold(title).dropWhile { !it.isLetterOrDigit() }
    val searchKey: String = fold("$title ${artist.orEmpty()} ${path.substringAfterLast('/')}")

    /** '#': số hoặc toàn ký hiệu, 'A'..'Z', '•': chữ khác (Nhật, Hoa...). */
    val section: Char = when (val c = sortKey.firstOrNull()) {
        null, in '0'..'9' -> '#'
        in 'a'..'z' -> c.uppercaseChar()
        else -> '•'
    }
}

/** Thời lượng 0 / trống nghĩa là chưa quét xong, không đủ căn cứ để ẩn. */
fun hideReason(durationMs: Long, relativePath: String, isRecording: Boolean, isSystemSound: Boolean, recordingFolders: List<String>): HideReason? = when {
    isRecording || recordingFolders.any { relativePath.startsWith(it, ignoreCase = true) } -> HideReason.RECORDING
    isSystemSound -> HideReason.SYSTEM
    durationMs in 1 until MIN_DURATION_MS -> HideReason.SHORT
    else -> null
}

const val TRASH_MS = 30_000L

/** [addedAt] để nhận ra tệp khác nằm trùng đường dẫn, tránh xoá nhầm. */
data class TrashEntry(val addedAt: Long, val deleteAt: Long) {
    fun expired(now: Long) = now >= deleteAt

    /** Tệp đang nằm ở đường dẫn này có đúng là tệp đã bỏ vào thùng rác và đã hết giờ không. */
    fun mayDelete(addedAtNow: Long, now: Long) = expired(now) && addedAtNow == addedAt

    fun secondsLeft(now: Long) = ((deleteAt - now + 999) / 1000).coerceAtLeast(0)
}

fun encodeTrash(trash: Map<String, TrashEntry>): Set<String> = trash.map { (path, e) -> "${e.addedAt}|${e.deleteAt}|$path" }.toSet()

fun decodeTrash(saved: Set<String>): Map<String, TrashEntry> = saved.mapNotNull { line ->
    val (added, delete, path) = line.split('|', limit = 3).takeIf { it.size == 3 } ?: return@mapNotNull null
    path to TrashEntry(added.toLongOrNull() ?: return@mapNotNull null, delete.toLongOrNull() ?: return@mapNotNull null)
}.toMap()

private val BITRATE = Regex("_\\d{2,3}kbps$", RegexOption.IGNORE_CASE)
private val VIDEO_ID = Regex("[_-]([A-Za-z0-9_-]{11})$")
private val MIXED = Regex("\\d|[a-z][A-Z]")

/** `Thunder1990`: chữ rồi tới số là tên thật, không phải mã video. */
private val WORD_NUMBER = Regex("[A-Za-z]+\\d+")

/** Bỏ đuôi do trang tải nhạc gắn vào: `Tên bài_5pOKYkAN_3k_320kbps` -> `Tên bài`. Chỉ để hiển thị. */
fun displayTitle(raw: String): String {
    val noRate = raw.trim().replace(BITRATE, "")
    val id = VIDEO_ID.find(noRate) ?: return noRate
    val code = id.groupValues[1]
    return if (MIXED.containsMatchIn(code) && !WORD_NUMBER.matches(code)) noRate.removeRange(id.range).trim().ifEmpty { noRate } else noRate
}

private val MARKS = Regex("\\p{Mn}+")

/** Chữ thường, bỏ dấu tiếng Việt; NFKD gộp cả chữ rộng kiểu Nhật (Ａ -> a). */
fun fold(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFKD).replace(MARKS, "").lowercase().replace('đ', 'd')

fun formatTime(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

const val MIN_DIM = 20
const val MAX_DIM = 80
const val DEFAULT_DIM = 40

/** Độ tối (%) để cả chữ phụ (màu nhạt) đạt tương phản 4,5:1 trên 90% điểm ảnh. [lumas] là độ sáng 0..255. */
fun autoDim(lumas: List<Int>): Int {
    val bright = lumas.sorted().getOrElse(lumas.size * 9 / 10) { 0 } / 255.0
    if (bright <= 0.37) return DEFAULT_DIM
    return ceil((1 - 0.37 / bright) * 100).toInt().coerceIn(DEFAULT_DIM, MAX_DIM)
}

const val DEFAULT_APP_NAME = "Music"
const val MAX_APP_NAME = 30

/** Tên do người dùng gõ: bỏ xuống dòng, ký tự điều khiển, ký tự đảo chiều chữ; cắt còn [MAX_APP_NAME] ký tự. */
fun cleanAppName(raw: String): String {
    val safe = raw.replace(Regex("[\\p{Cc}\\u2028\\u2029\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]+"), " ").trim()
    // Đếm theo ký tự thật để không cắt đôi emoji.
    return if (safe.codePointCount(0, safe.length) <= MAX_APP_NAME) safe else safe.substring(0, safe.offsetByCodePoints(0, MAX_APP_NAME)).trim()
}

enum class SortBy(val label: String) { TITLE("Tên A-Z"), ARTIST("Ca sĩ"), NEWEST("Mới thêm"), DURATION("Thời lượng") }

fun List<Track>.sortedByMode(mode: SortBy): List<Track> {
    val byTitle = compareBy<Track>({ "#ABCDEFGHIJKLMNOPQRSTUVWXYZ•".indexOf(it.section) }, { it.sortKey }, { it.path })
    return sortedWith(
        when (mode) {
            SortBy.TITLE -> byTitle
            SortBy.ARTIST -> compareBy<Track>({ it.artist == null }, { fold(it.artist.orEmpty()) }).then(byTitle)
            SortBy.NEWEST -> compareByDescending<Track> { it.addedAt }.then(byTitle)
            SortBy.DURATION -> compareByDescending<Track> { it.durationMs }.then(byTitle)
        },
    )
}
