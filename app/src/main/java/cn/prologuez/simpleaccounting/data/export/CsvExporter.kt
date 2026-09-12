package cn.prologuez.simpleaccounting.data.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 把 CSV 写到应用缓存目录，再通过分享面板交给其它应用打开/保存（T8）。
 *
 * 用 FileProvider 暴露文件，不申请存储权限；分享面板里的文件管理器、
 * 网盘或邮件应用都可以直接读取这份导出文件。
 */
class CsvExporter(private val context: Context) {

    fun writeToCache(
        content: String,
        now: LocalDateTime = LocalDateTime.now(),
    ): File {
        val directory = File(context.cacheDir, EXPORT_DIRECTORY).apply { mkdirs() }
        val file = File(directory, "simple-accounting-${now.format(FILE_NAME_FORMAT)}.csv")
        // 带 UTF-8 BOM，Windows Excel 打开中文不会乱码
        file.writeText("\uFEFF$content", Charsets.UTF_8)
        return file
    }

    fun shareChooser(file: File): Intent =
        Intent.createChooser(shareIntent(file), "打开或分享 CSV")

    fun shareIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = CSV_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "节流记账 CSV 导出")
            clipData = ClipData.newUri(context.contentResolver, "CSV", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private companion object {
        const val EXPORT_DIRECTORY = "exports"
        const val CSV_MIME_TYPE = "text/csv"
        val FILE_NAME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
    }
}
