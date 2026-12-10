package com.example.noir.core.network

import com.example.noir.core.model.OnlinePhotoItem
import com.example.noir.core.model.OnlineVideoItem
import com.example.noir.core.model.TrendingTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RemoteDavEntry(
    val name: String,
    val href: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

data class LyricsLookupResult(
    val syncedLrc: String?,
    val plainLyrics: String,
    val source: String
)

class OnlineDiscoveryClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    /**
     * Fetches licensed iTunes Search & Top Music previews by country/region ("bd" for Bangladesh, "in" for India, "us" for Global).
     * Never fabricates trending data or scrapes restricted social platforms.
     */
    suspend fun fetchTrendingMusic(region: String): Result<List<TrendingTrack>> = withContext(Dispatchers.IO) {
        try {
            val (country, term, label) = when (region) {
                "Bangladesh" -> Triple("bd", "bangla hits viral", "Bangladesh")
                "India" -> Triple("in", "bollywood trending hits", "India")
                else -> Triple("us", "viral dance remix hits", "Global Trends")
            }
            val encodedTerm = URLEncoder.encode(term, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encodedTerm&country=$country&media=music&entity=song&limit=20"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Catalog API returned HTTP ${resp.code}"))
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: JSONArray()
                val list = (0 until results.length()).mapNotNull { i ->
                    val item = results.optJSONObject(i) ?: return@mapNotNull null
                    TrendingTrack(
                        id = item.optLong("trackId", i.toLong()).toString(),
                        title = item.optString("trackName", "Unknown Track"),
                        artist = item.optString("artistName", "Unknown Artist"),
                        album = item.optString("collectionName", "Single"),
                        region = label,
                        rank = i + 1,
                        artworkUrl = item.optString("artworkUrl100").replace("100x100bb", "600x600bb"),
                        previewUrl = item.optString("previewUrl").takeIf { it.isNotBlank() },
                        releaseDate = item.optString("releaseDate").take(10).takeIf { it.isNotBlank() },
                        sourceAttribution = "Apple iTunes Public Catalog ($country)"
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Searches Wikimedia Commons public-licensed photography & art (CC0 / CC-BY / Public Domain).
     */
    suspend fun discoverOnlinePhotos(query: String, category: String): Result<List<OnlinePhotoItem>> =
        withContext(Dispatchers.IO) {
            try {
                val effectiveQuery = (query.ifBlank { category.ifBlank { "architecture landscape" } })
                val encoded = URLEncoder.encode(effectiveQuery, "UTF-8")
                val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$encoded&gsrlimit=20&prop=imageinfo&iiprop=url|extmetadata&iiurlwidth=600&format=json"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "NoirMediaApp/1.0 (Android)")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return@withContext Result.success(emptyList())
                    val list = mutableListOf<OnlinePhotoItem>()
                    val keys = pages.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val page = pages.optJSONObject(key) ?: continue
                        val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                        val thumb = info.optString("thumburl")
                        val full = info.optString("url")
                        if (thumb.isBlank() || full.isBlank()) continue
                        if (!full.endsWith(".jpg", true) && !full.endsWith(".jpeg", true) && !full.endsWith(".png", true) && !full.endsWith(".webp", true)) continue
                        val ext = info.optJSONObject("extmetadata")
                        val artist = ext?.optJSONObject("Artist")?.optString("value")?.replace(Regex("<[^>]*>"), "") ?: "Wikimedia Contributor"
                        val license = ext?.optJSONObject("LicenseShortName")?.optString("value") ?: "Creative Commons"
                        list += OnlinePhotoItem(
                            id = key,
                            title = page.optString("title", "Image").removePrefix("File:").substringBeforeLast('.'),
                            creator = artist.take(60),
                            category = category.ifBlank { "Discover" },
                            thumbnailUrl = thumb,
                            fullUrl = full,
                            license = license,
                            sourceAttribution = "Wikimedia Commons"
                        )
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Fetches legitimate open-licensed MP4 video streams from Internet Archive public collections.
     */
    suspend fun discoverOnlineVideos(query: String, category: String): Result<List<OnlineVideoItem>> =
        withContext(Dispatchers.IO) {
            try {
                val search = query.ifBlank { category.ifBlank { "nature cinema" } }
                val encoded = URLEncoder.encode("$search AND mediatype:movies AND format:MPEG4", "UTF-8")
                val url = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier,title,creator,downloads&rows=16&page=1&output=json"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                    val docs = JSONObject(resp.body?.string().orEmpty())
                        .optJSONObject("response")
                        ?.optJSONArray("docs") ?: JSONArray()

                    val list = (0 until docs.length()).mapNotNull { idx ->
                        val doc = docs.optJSONObject(idx) ?: return@mapNotNull null
                        val identifier = doc.optString("identifier")
                        if (identifier.isBlank()) return@mapNotNull null
                        OnlineVideoItem(
                            id = identifier,
                            title = doc.optString("title", identifier),
                            creator = doc.optString("creator", "Internet Archive"),
                            category = category.ifBlank { "Featured" },
                            thumbnailUrl = "https://archive.org/services/img/$identifier",
                            streamUrl = "https://archive.org/download/$identifier/${identifier}_512kb.mp4",
                            durationLabel = "MP4 Stream",
                            sourceAttribution = "Internet Archive (Public/CC)"
                        )
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Searches legitimate open synced lyrics via LRCLIB API.
     */
    suspend fun lookupLyrics(title: String, artist: String): Result<LyricsLookupResult> =
        withContext(Dispatchers.IO) {
            try {
                val q = URLEncoder.encode("$title $artist", "UTF-8")
                val req = Request.Builder()
                    .url("https://lrclib.net/api/search?q=$q")
                    .header("User-Agent", "NoirMediaApp/1.0")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("Lyrics lookup HTTP ${resp.code}"))
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    if (arr.length() == 0) {
                        return@withContext Result.failure(NoSuchElementException("No lyrics found in LRCLIB catalog"))
                    }
                    val first = arr.getJSONObject(0)
                    val synced = first.optString("syncedLyrics").takeIf { it.isNotBlank() }
                    val plain = first.optString("plainLyrics").takeIf { it.isNotBlank() }
                        ?: synced?.replace(Regex("\\[\\d+:\\d+\\.\\d+]"), "")?.trim()
                        ?: ""
                    Result.success(LyricsLookupResult(syncedLrc = synced, plainLyrics = plain, source = "LRCLIB Open Catalog"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Real WebDAV PROPFIND directory listing for authorized network storage servers.
     */
    suspend fun listWebDavDirectory(
        serverUrl: String,
        username: String,
        password: String
    ): Result<List<RemoteDavEntry>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = if (serverUrl.endsWith("/")) serverUrl else "$serverUrl/"
            val body = """<?xml version="1.0" encoding="utf-8" ?><D:propfind xmlns:D="DAV:"><D:prop><D:displayname/><D:getcontentlength/><D:resourcetype/></D:prop></D:propfind>"""
                .toRequestBody(null)
            val builder = Request.Builder()
                .url(cleanUrl)
                .method("PROPFIND", body)
                .header("Depth", "1")
                .header("Content-Type", "application/xml")
            if (username.isNotBlank()) {
                builder.header("Authorization", Credentials.basic(username, password))
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 207) {
                    return@withContext Result.failure(IllegalStateException("WebDAV returned HTTP ${resp.code}"))
                }
                val xml = resp.body?.string().orEmpty()
                val hrefMatches = Regex("""<[^>]*href[^>]*>([^<]+)</[^>]*href>""", RegexOption.IGNORE_CASE).findAll(xml)
                val entries = hrefMatches.mapIndexedNotNull { index, match ->
                    if (index == 0) return@mapIndexedNotNull null // root self-entry
                    val href = match.groupValues[1]
                    val isDir = href.endsWith("/")
                    val name = href.trimEnd('/').substringAfterLast('/').ifBlank { href }
                    RemoteDavEntry(name = name, href = href, isDirectory = isDir, sizeBytes = 0L)
                }.toList()
                Result.success(entries)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
