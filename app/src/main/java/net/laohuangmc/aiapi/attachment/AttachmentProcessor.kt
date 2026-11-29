package net.laohuangmc.aiapi.attachment

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * 一个已处理的附件。
 *
 * @param name 文件名
 * @param mimeType MIME 类型
 * @param sizeBytes 原始大小
 * @param textContent 提取出的文本（图片为空）
 * @param imageDataUrl 图片的 base64 data URL（文本为空）
 * @param truncated 文本是否被截断
 * @param error 解析失败原因
 */
data class ProcessedAttachment(
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val textContent: String = "",
    val imageDataUrl: String? = null,
    val truncated: Boolean = false,
    val error: String? = null
) {
    val isImage: Boolean get() = imageDataUrl != null
    val isSuccess: Boolean get() = error == null

    /** 注入模型上下文的文本形式。 */
    fun toContextBlock(): String {
        if (error != null) return "[Attachment: $name] (failed: $error)"
        return if (isImage) {
            "[Image attachment: $name]"
        } else {
            buildString {
                appendLine("[Attachment: $name]")
                if (truncated) appendLine("(content truncated)")
                appendLine("```")
                appendLine(textContent)
                appendLine("```")
            }
        }
    }
}

/**
 * 附件解析器。
 *
 * 分层策略：
 * - 纯文本类：直接读取（UTF-8 → GBK 回退）
 * - .html：Jsoup 提取正文
 * - .db：SQLite 导出表结构 + 样本行
 * - .docx / .pptx：ZIP + XmlPullParser 零依赖提取
 * - .doc / .ppt：Apache POI（失败时提示用户转存）
 * - 图片：base64 data URL
 */
class AttachmentProcessor(private val context: Context) {

    /**
     * 处理一个附件。
     */
    suspend fun process(uri: Uri): ProcessedAttachment = withContext(Dispatchers.IO) {
        val name = queryDisplayName(uri) ?: "attachment"
        val size = querySize(uri)
        val mime = context.contentResolver.getType(uri) ?: guessMime(name)
        val ext = AllowedTypes.extensionOf(name)

        // 大小守卫
        if (size > MAX_BYTES) {
            return@withContext ProcessedAttachment(
                name = name,
                mimeType = mime,
                sizeBytes = size,
                error = "File too large (${size / 1024 / 1024}MB). Limit is ${MAX_BYTES / 1024 / 1024}MB."
            )
        }

        if (!AllowedTypes.isAllowed(name)) {
            return@withContext ProcessedAttachment(
                name = name,
                mimeType = mime,
                sizeBytes = size,
                error = "Unsupported file type: .$ext"
            )
        }

        runCatching {
            when {
                AllowedTypes.isImage(name) -> processImage(uri, name, mime, size)
                ext == "html" || ext == "xhtml" -> processHtml(uri, name, mime, size)
                ext == "db" -> processSqlite(uri, name, mime, size)
                ext == "docx" -> processDocx(uri, name, mime, size)
                ext == "pptx" -> processPptx(uri, name, mime, size)
                ext == "doc" -> processLegacyDoc(uri, name, mime, size)
                ext == "ppt" -> processLegacyPpt(uri, name, mime, size)
                else -> processPlainText(uri, name, mime, size)
            }
        }.getOrElse { e ->
            ProcessedAttachment(
                name = name,
                mimeType = mime,
                sizeBytes = size,
                error = e.message ?: e::class.simpleName ?: "Parse failed"
            )
        }
    }

    // ---------------------------------------------------------------- 纯文本

    private fun processPlainText(
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ProcessedAttachment {
        val bytes = open(uri).use { it.readBytes() }
        if (bytes.take(512).any { it == 0.toByte() }) {
            return ProcessedAttachment(
                name = name,
                mimeType = mime,
                sizeBytes = size,
                error = "Binary file cannot be read as text"
            )
        }
        val decoded = decodeText(bytes)
        val truncated = decoded.length > MAX_CHARS
        return ProcessedAttachment(
            name = name,
            mimeType = mime,
            sizeBytes = size,
            textContent = if (truncated) decoded.take(MAX_CHARS) else decoded,
            truncated = truncated
        )
    }

    // ---------------------------------------------------------------- HTML

    private fun processHtml(
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ProcessedAttachment {
        val html = open(uri).use { it.readBytes() }.toString(Charsets.UTF_8)
        val doc = org.jsoup.Jsoup.parse(html)
        doc.select("script, style, noscript").remove()
        val text = doc.body()?.text().orEmpty()
        val truncated = text.length > MAX_CHARS
        return ProcessedAttachment(
            name = name,
            mimeType = mime,
            sizeBytes = size,
            textContent = if (truncated) text.take(MAX_CHARS) else text,
            truncated = truncated
        )
    }

    // ---------------------------------------------------------------- SQLite

    private fun processSqlite(
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ProcessedAttachment {
        // 需要把 content URI 复制到临时文件，SQLiteDatabase 只能打开文件路径
        val temp = java.io.File(context.cacheDir, "attach_${System.nanoTime()}.db")
        try {
            open(uri).use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            val db = android.database.sqlite.SQLiteDatabase.openDatabase(
                temp.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
            )
            val report = StringBuilder()
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val table = cursor.getString(0)
                    report.appendLine("## Table: $table")
                    // 表结构
                    db.rawQuery("PRAGMA table_info($table)", null).use { cols ->
                        val names = mutableListOf<String>()
                        while (cols.moveToNext()) {
                            val colName = cols.getString(cols.getColumnIndexOrThrow("name"))
                            val colType = cols.getString(cols.getColumnIndexOrThrow("type"))
                            names += "$colName $colType"
                        }
                        report.appendLine("columns: ${names.joinToString(", ")}")
                    }
                    // 样本行
                    db.rawQuery("SELECT * FROM $table LIMIT $SQLITE_SAMPLE_ROWS", null).use { rows ->
                        val colCount = rows.columnCount
                        var count = 0
                        while (rows.moveToNext() && count < SQLITE_SAMPLE_ROWS) {
                            val values = (0 until colCount).map { i ->
                                rows.getString(i) ?: "NULL"
                            }
                            report.appendLine(values.joinToString(" | "))
                            count++
                        }
                    }
                    report.appendLine()
                }
            }
            db.close()

            val text = report.toString()
            val truncated = text.length > MAX_CHARS
            return ProcessedAttachment(
                name = name,
                mimeType = mime,
                sizeBytes = size,
                textContent = if (truncated) text.take(MAX_CHARS) else text,
                truncated = truncated
            )
        } finally {
            temp.delete()
        }
    }

    // ---------------------------------------------------------------- DOCX

    /**
     * DOCX 本质是 ZIP，正文在 word/document.xml，文本在 w:t 节点。
     * 这里用内置 ZIP + XmlPullParser 提取，零额外依赖。
     */
    private fun processDocx(
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ProcessedAttachment {
        val text = extractFromZip(uri, "word/document.xml") { parser ->
            extractWordText(parser)
        }
        val truncated = text.length > MAX_CHARS
        return ProcessedAttachment(
            name = name,
            mimeType = mime,
            sizeBytes = size,
            textContent = if (truncated) text.take(MAX_CHARS) else text,
            truncated = truncated
        )
    }

    private fun extractWordText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "t" -> parser.nextText()?.let { sb.append(it) }
                    "tab" -> sb.append('\t')
                    "br" -> sb.append('\n')
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "p" -> sb.append('\n')
                }
            }
            eventType = parser.next()
        }
        return sb.toString().trim()
    }

    // ---------------------------------------------------------------- PPTX

    /**
     * PPTX 的幻灯片在 ppt/slides/slideN.xml，文本在 a:t 节点。
     * 按幻灯片编号顺序拼装，每页之间加分节。
     */
    private fun processPptx(
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ProcessedAttachment {
        val slides = mutableListOf<Pair<Int, String>>()

        open(uri).use { input ->
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val entryName = entry.name
                    if (entryName.matches(Regex("ppt/slides/slide\\d+\\.xml"))) {
                        val index = Regex("slide(\\d+)\\.xml")
                            .find(entryName)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                        val parser = Xml.newPullParser()
                        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                        parser.setInput(zip, null)
                        slides += index to extractPptText(parser)
                    }
                    zip.closeEntry()
                }
            }
        }

        val text = slides.sortedBy { it.first }
            .joinToString("\n\n") { (index, body) -> "## Slide $index\n$body" }

        val truncated = text.length > MAX_CHARS
        return ProcessedAttachment(
            name = name,
            mimeType = mime,
            sizeBytes = size,
            textContent = if (truncated) text.take(MAX_CHARS) else text,
            truncated = truncated
        )
    }

    private fun extractPptText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> if (parser.name == "t") {
                    parser.nextText()?.let { sb.append(it).append(' ') }
                }
                XmlPullParser.END_TAG -> if (parser.name == "p") {
                    sb.append('\n')
                }
            }
            eventType = parser.next()
        }
        return sb.toString().trim()
    }

    /** 从 ZIP 中提取指定 entry 并交给解析器处理。 */
    private fun extractFromZip(
        uri: Uri,
        targetEntry: String,
        extract: (XmlPullParser) -> String
    ): String {
        open(uri).use { input ->
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == targetEntry) {
                        val parser = Xml.newPullParser()
                        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                        parser.setInput(zip, null)
                        return extract(parser)
                    }
                    zip.closeEntry()
                }
            }
        }
        throw IllegalStateException("Not a valid document: $targetEntry not found")
    }

    // ---------------------------------------------------------------- 旧版 Office

    /**
     * .doc —— 旧版 OLE2 二进制格式。
     *
     * 降级说明：Apache POI 的 HWPF 组件在 Android 变体中被裁剪，
     * 实际不可用（实测 poi-scratchpad 仅剩 5 个文件）。
     * 因此这里直接给出明确的转存建议，而不是引入 4MB+ 的依赖换一个跑不起来的工具。
     */
    private fun processLegacyDoc(
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ProcessedAttachment {
        return ProcessedAttachment(
            name = name,
            mimeType = mime,
            sizeBytes = size,
            error = "Legacy .doc format is not supported. " +
                "Please open it in Word/WPS and save as .docx, then upload again."
        )
    }

    /**
     * .ppt —— 同上，旧版二进制格式不支持，建议转存为 .pptx。
     */
    private fun processLegacyPpt(
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ProcessedAttachment {
        return ProcessedAttachment(
            name = name,
            mimeType = mime,
            sizeBytes = size,
            error = "Legacy .ppt format is not supported. " +
                "Please open it in PowerPoint/WPS and save as .pptx, then upload again."
        )
    }


    // ---------------------------------------------------------------- 图片

    private fun processImage(
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ProcessedAttachment {
        val ext = AllowedTypes.extensionOf(name)
        val bytes = open(uri).use { it.readBytes() }

        // SVG 按文本处理更有用（可直接改代码）
        if (ext == "svg") {
            val text = bytes.toString(Charsets.UTF_8)
            val truncated = text.length > MAX_CHARS
            return ProcessedAttachment(
                name = name,
                mimeType = "image/svg+xml",
                sizeBytes = size,
                textContent = if (truncated) text.take(MAX_CHARS) else text,
                truncated = truncated
            )
        }

        val actualMime = when (ext) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "jpg", "jpeg" -> "image/jpeg"
            else -> mime
        }
        val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        return ProcessedAttachment(
            name = name,
            mimeType = actualMime,
            sizeBytes = size,
            imageDataUrl = "data:$actualMime;base64,$base64"
        )
    }

    // ---------------------------------------------------------------- 辅助

    private fun open(uri: Uri): InputStream =
        context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open file")

    private fun decodeText(bytes: ByteArray): String = runCatching {
        val decoder = Charsets.UTF_8.newDecoder()
        decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    }.getOrElse {
        runCatching { String(bytes, charset("GBK")) }
            .getOrElse { String(bytes, Charsets.ISO_8859_1) }
    }

    private fun queryDisplayName(uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()

    private fun querySize(uri: Uri): Long =
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getLong(idx) else 0L
            } ?: 0L
        }.getOrDefault(0L)

    private fun guessMime(name: String): String = when (AllowedTypes.extensionOf(name)) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "svg" -> "image/svg+xml"
        "html", "xhtml" -> "text/html"
        "json" -> "application/json"
        "xml" -> "text/xml"
        else -> "text/plain"
    }

    companion object {
        const val MAX_BYTES = 10L * 1024 * 1024
        const val MAX_CHARS = 80_000
        const val SQLITE_SAMPLE_ROWS = 10
    }
}
