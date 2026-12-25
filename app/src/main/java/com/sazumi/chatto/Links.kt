package com.sazumi.chatto

import android.text.Html
import android.text.SpannableString
import android.text.style.URLSpan
import android.text.util.Linkify
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

@Serializable
data class Link(
    @SerialName("url") val sazumi_url: String,
    @SerialName("title") val sazumi_title: String,
    @SerialName("text") val sazumi_text: String = "",
) {
    val sazumi_host get() = hostOf(sazumi_url)
}

class LinkCard(val sazumi_link: Link, val sazumi_picture: Picture?)

class LinkPlace(val sazumi_url: String, val sazumi_start: Int, val sazumi_end: Int)

class PageFacts(val sazumi_title: String, val sazumi_text: String, val sazumi_picture: String)

fun hostOf(sazumi_url: String) = runCatching { URL(sazumi_url).host.removePrefix("www.") }.getOrDefault("")

fun encodeLink(sazumi_link: Link?) = if (sazumi_link == null) "" else sazumi_json.encodeToString(Link.serializer(), sazumi_link)

fun decodeLink(sazumi_text: String): Link? =
    if (sazumi_text.isEmpty()) null else runCatching { sazumi_json.decodeFromString(Link.serializer(), sazumi_text) }.getOrNull()

private val sazumi_meta = Regex("<meta\\s(?:[^>\"']++|\"[^\"]*+\"|'[^']*+')*+>", RegexOption.IGNORE_CASE)
private val sazumi_attribute = Regex("([\\w:-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))")
private val sazumi_heading = Regex("<title[^>]*>([^<]*)</title>", RegexOption.IGNORE_CASE)
private val sazumi_charset = Regex("charset=[\"']?([\\w-]+)", RegexOption.IGNORE_CASE)

fun factsOf(sazumi_page: String): PageFacts {
    val sazumi_found = HashMap<String, String>()
    sazumi_meta.findAll(sazumi_page).forEach { sazumi_tag ->
        val sazumi_parts = sazumi_attribute.findAll(sazumi_tag.value).associate { sazumi_part ->
            sazumi_part.groupValues[1].lowercase() to sazumi_part.groupValues.drop(2).firstOrNull { it.isNotEmpty() }.orEmpty()
        }
        val sazumi_name = (sazumi_parts["property"] ?: sazumi_parts["name"])?.lowercase() ?: return@forEach
        val sazumi_value = sazumi_parts["content"].orEmpty()
        if (sazumi_value.isNotBlank() && sazumi_name !in sazumi_found) sazumi_found[sazumi_name] = sazumi_value
    }
    fun pick(vararg sazumi_names: String) = sazumi_names.firstNotNullOfOrNull { sazumi_found[it] }.orEmpty()
    return PageFacts(
        pick("og:title", "twitter:title").ifEmpty { sazumi_heading.find(sazumi_page)?.groupValues?.get(1).orEmpty() },
        pick("og:description", "twitter:description", "description"),
        pick("og:image:secure_url", "og:image", "og:image:url", "twitter:image", "twitter:image:src"),
    )
}

object Links {
    fun find(sazumi_text: String): List<LinkPlace> {
        if ('.' !in sazumi_text) return emptyList()
        val sazumi_marked = SpannableString(sazumi_text)
        if (!Linkify.addLinks(sazumi_marked, Linkify.WEB_URLS)) return emptyList()
        return sazumi_marked.getSpans(0, sazumi_marked.length, URLSpan::class.java).mapNotNull { sazumi_span ->
            val sazumi_start = sazumi_marked.getSpanStart(sazumi_span)
            val sazumi_full = sazumi_text.startsWith("http://", sazumi_start, true) || sazumi_text.startsWith("https://", sazumi_start, true)
            val sazumi_url = if (sazumi_full) sazumi_span.url else "https://" + sazumi_span.url.removePrefix("http://")
            if (hostOf(sazumi_url).isEmpty()) null else LinkPlace(sazumi_url, sazumi_start, sazumi_marked.getSpanEnd(sazumi_span))
        }.sortedBy { it.sazumi_start }
    }

    fun accept(sazumi_link: Link, sazumi_text: String): Link? {
        val sazumi_web = sazumi_link.sazumi_url.startsWith("https://", true) || sazumi_link.sazumi_url.startsWith("http://", true)
        if (!sazumi_web || sazumi_link.sazumi_url.length > 4000) return null
        if (sazumi_link.sazumi_host.isEmpty() || !sazumi_text.contains(sazumi_link.sazumi_host, true)) return null
        return sazumi_link.copy(sazumi_title = sazumi_link.sazumi_title.take(200), sazumi_text = sazumi_link.sazumi_text.take(300))
    }

    fun load(sazumi_url: String): LinkCard? = runCatching {
        var sazumi_base = secure(sazumi_url)
        val sazumi_page = open(sazumi_base) { sazumi_connection ->
            val sazumi_type = sazumi_connection.contentType.orEmpty()
            if (!sazumi_type.contains("html", true)) throw IOException("Not a page")
            val sazumi_bytes = sazumi_connection.inputStream.use { read(it, 1_500_000) }
            sazumi_base = sazumi_connection.url
            val sazumi_name = sazumi_charset.find(sazumi_type) ?: sazumi_charset.find(sazumi_bytes.decodeToString(0, minOf(sazumi_bytes.size, 4096)))
            String(sazumi_bytes, runCatching { Charset.forName(sazumi_name!!.groupValues[1]) }.getOrDefault(Charsets.UTF_8))
        }
        val sazumi_facts = factsOf(sazumi_page)
        val sazumi_title = plain(sazumi_facts.sazumi_title).take(200)
        if (sazumi_title.isEmpty()) return null
        val sazumi_picture = if (sazumi_facts.sazumi_picture.isEmpty()) null else runCatching {
            open(secure(URL(sazumi_base, plain(sazumi_facts.sazumi_picture)).toString())) { sazumi_connection ->
                Media.thumb(sazumi_connection.inputStream.use { read(it, 6_000_000) })
            }
        }.getOrNull()
        LinkCard(Link(sazumi_url, sazumi_title, plain(sazumi_facts.sazumi_text).take(300)), sazumi_picture)
    }.getOrNull()

    private fun plain(sazumi_text: String) =
        Html.fromHtml(sazumi_text, Html.FROM_HTML_MODE_COMPACT).toString().replace(Regex("\\s+"), " ").trim()

    private fun secure(sazumi_url: String) = URL(sazumi_url.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://"))

    private fun <T> open(sazumi_address: URL, sazumi_use: (HttpURLConnection) -> T): T {
        val sazumi_connection = sazumi_address.openConnection() as HttpURLConnection
        try {
            sazumi_connection.connectTimeout = 5000
            sazumi_connection.readTimeout = 6000
            sazumi_connection.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; ChattoBot/1.0; link preview)")
            sazumi_connection.setRequestProperty("Accept-Language", "${java.util.Locale.getDefault().toLanguageTag()},en;q=0.8")
            if (sazumi_connection.responseCode != 200) throw IOException("No page")
            return sazumi_use(sazumi_connection)
        } finally {
            sazumi_connection.disconnect()
        }
    }

    private fun read(sazumi_stream: InputStream, sazumi_limit: Int): ByteArray {
        val sazumi_out = ByteArrayOutputStream()
        val sazumi_part = ByteArray(16_384)
        while (sazumi_out.size() < sazumi_limit) {
            val sazumi_count = sazumi_stream.read(sazumi_part)
            if (sazumi_count < 0) break
            sazumi_out.write(sazumi_part, 0, sazumi_count)
        }
        return sazumi_out.toByteArray()
    }
}
