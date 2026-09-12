package cn.prologuez.simpleaccounting.data.export

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.prologuez.simpleaccounting.domain.EntryCsv
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CsvExporterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val exporter = CsvExporter(context)

    @Test
    fun `写出的文件带BOM且文件名可区分`() {
        val file = exporter.writeToCache(
            content = EntryCsv.HEADER,
            now = LocalDateTime.of(2026, 9, 12, 10, 30, 0, 123_000_000),
        )

        assertTrue(file.exists())
        assertEquals("simple-accounting-20260912-103000-123.csv", file.name)
        assertEquals("\uFEFF${EntryCsv.HEADER}", file.readText())
    }

    @Test
    fun `分享Intent通过FileProvider暴露文件`() {
        val file = exporter.writeToCache(EntryCsv.HEADER)
        val intent = exporter.shareIntent(file)
        val sharedUri = intent.clipData?.getItemAt(0)?.uri

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("text/csv", intent.type)
        assertEquals("${context.packageName}.fileprovider", sharedUri?.authority)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }
}
