package net.laohuangmc.aiapi.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.laohuangmc.aiapi.data.db.SearchConfigEntity
import net.laohuangmc.aiapi.network.arr
import net.laohuangmc.aiapi.network.obj
import net.laohuangmc.aiapi.network.str
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit

/**
 * 搜索结果条目。
 */
data class SearchResult(
    val title: String,
    val url: String,
    val snippet: String
) {
    fun toModelLine(index: Int): String = buildString {
        appendLine("[$index] $title")
        appendLine("    $url")
        if (snippet.isNotBlank()) appendLine("    $snippet")
    }
}

/**
 * 搜索异常。
 */
class SearchException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * 联网搜索服务。
 *
 * 支持 Brave Search API 与自建 SearXNG 实例。
 * 搜索与网页抓取共用同一个 OkHttp 客户端。
 */
class SearchService(
    private val client: OkHttpClient = defaultClient()
) {

    /**
     * 执行搜索。
     */
    suspend fun search(
        config: SearchConfigEntity,
        query: String,
        count: Int = 5
    ): List<SearchResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) throw SearchException("Empty query")
        when (config.provider.uppercase()) {
            "BRAVE" -> braveSearch(config, query, count)
            "SEARXNG" -> searxngSearch(config, query, count)
            else -> throw SearchException("Unsupported search provider: ${config.provider}")
        }
    }

    /**
     * Brave Search API。
     * 文档：https://api.search.brave.com/app/documentation/web-search
     */
    private fun braveSearch(
        config: SearchConfigEntity,
        query: String,
        count: Int
    ): List<SearchResult> {
        val endpoint = config.endpoint.ifBlank { "https://api.search.brave.com" }
        val url = "${endpoint.trimEnd('/')}/res/v1/web/search"
            .toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("q", query)
            ?.addQueryParameter("count", count.toString())
            ?.build()
            ?: throw SearchException("Invalid Brave endpoint: $endpoint")

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Subscription-Token", config.apiKey)
            .get()
            .build()

        return executeJson(request) { json ->
            val results = mutableListOf<SearchResult>()
            val webResults = json.obj("web")?.arr("results")
            webResults?.forEach { item ->
                results += SearchResult(
                    title = item.str("title").orEmpty(),
                    url = item.str("url").orEmpty(),
                    snippet = item.str("description").orEmpty()
                )
            }
            results
        }
    }

    /**
     * SearXNG 实例的 JSON 搜索接口。
     * 需要在实例的 settings.yml 中启用 `formats: [json]`。
     */
    private fun searxngSearch(
        config: SearchConfigEntity,
        query: String,
        count: Int
    ): List<SearchResult> {
        val endpoint = config.endpoint.ifBlank { throw SearchException("SearXNG endpoint is empty") }
        val url = "${endpoint.trimEnd('/')}/search"
            .toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("q", query)
            ?.addQueryParameter("format", "json")
            ?.build()
            ?: throw SearchException("Invalid SearXNG endpoint: $endpoint")

        val builder = Request.Builder().url(url).get()
        if (config.apiKey.isNotBlank()) {
            builder.header("Authorization", "Bearer ${config.apiKey}")
        }

        return executeJson(builder.build()) { json ->
            val results = mutableListOf<SearchResult>()
            json.arr("results")?.take(count)?.forEach { item ->
                results += SearchResult(
                    title = item.str("title").orEmpty(),
                    url = item.str("url").orEmpty(),
                    snippet = item.str("content").orEmpty()
                )
            }
            results
        }
    }

    /**
     * 抓取网页并提取正文。
     *
     * @param maxChars 返回正文的最大字符数
     */
    suspend fun fetchUrl(url: String, maxChars: Int = 8000): String =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
                )
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw SearchException("HTTP ${response.code} while fetching $url")
                }
                val contentType = response.header("Content-Type").orEmpty()
                val body = response.body?.string().orEmpty()

                if (contentType.contains("html", ignoreCase = true)) {
                    extractReadableText(body, maxChars)
                } else {
                    body.take(maxChars)
                }
            }
        }

    /**
     * 从 HTML 提取可读正文：去脚本、去样式、保留段落结构。
     */
    private fun extractReadableText(html: String, maxChars: Int): String {
        val doc = Jsoup.parse(html)
        doc.select(
            "script, style, noscript, nav, header, footer, aside, " +
                "form, iframe, svg, img, .advertisement, .ads"
        ).remove()

        val container = doc.selectFirst("article")
            ?: doc.selectFirst("main")
            ?: doc.body()

        val text = container?.text().orEmpty()
        return if (text.length > maxChars) text.take(maxChars) + "\n(content truncated)" else text
    }

    private fun <T> executeJson(request: Request, parse: (kotlinx.serialization.json.JsonElement) -> T): T {
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw SearchException(
                    "Search request failed: HTTP ${response.code} ${body.take(200)}"
                )
            }
            val element = runCatching {
                net.laohuangmc.aiapi.network.json.parseToJsonElement(body)
            }.getOrElse {
                throw SearchException("Invalid JSON response from search provider")
            }
            return parse(element)
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
