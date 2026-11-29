package net.laohuangmc.aiapi.attachment

/**
 * 允许上传的文件类型。
 *
 * 严格按需求清单定义：
 * - 文本类：md/txt/doc/docx/db/bat/sh/cmd/html/c/cpp/css/js/xml/xhtml/java/xsl/xsxl/ppt/pptx/py
 * - 图片类：png/jpg/jpeg/webp/svg
 *
 * 注：需求中的 "jpge" 按笔误处理为 jpeg。
 */
object AllowedTypes {

    /** 纯文本类扩展名（可直接按文本读取）。 */
    val TEXT_EXTENSIONS: Set<String> = setOf(
        "md", "txt", "bat", "sh", "cmd",
        "c", "cpp", "css", "js", "xml", "xhtml",
        "java", "xsl", "xsxl", "py",
        "db", "doc", "docx", "html", "ppt", "pptx" // 这些虽非纯文本，但属于允许上传的文档类
    )

    /** 图片类扩展名。 */
    val IMAGE_EXTENSIONS: Set<String> = setOf("png", "jpg", "jpeg", "webp", "svg")

    /** 需要特殊解析的文档类扩展名。 */
    val DOCUMENT_EXTENSIONS: Set<String> = setOf("doc", "docx", "ppt", "pptx", "db")

    /** 全部允许的扩展名。 */
    val ALL: Set<String> = TEXT_EXTENSIONS + IMAGE_EXTENSIONS

    /** MIME 过滤器，用于系统文件选择器。 */
    val MIME_FILTERS: Array<String> = arrayOf(
        "text/*",
        "application/json",
        "application/xml",
        "application/javascript",
        "application/octet-stream",
        "image/*",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    )

    fun isAllowed(fileName: String): Boolean {
        val ext = extensionOf(fileName)
        return ext.isNotEmpty() && ext in ALL
    }

    fun isImage(fileName: String): Boolean = extensionOf(fileName) in IMAGE_EXTENSIONS

    fun isDocument(fileName: String): Boolean = extensionOf(fileName) in DOCUMENT_EXTENSIONS

    fun extensionOf(fileName: String): String =
        fileName.substringAfterLast('.', "").lowercase()

    /** 供 UI 提示的可读列表。 */
    fun humanReadableList(): String =
        ALL.sorted().joinToString(", ") { ".$it" }
}
