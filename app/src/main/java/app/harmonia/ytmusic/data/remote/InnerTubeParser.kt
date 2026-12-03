package app.harmonia.ytmusic.data.remote

import app.harmonia.ytmusic.data.model.BrowseItem
import app.harmonia.ytmusic.data.model.BrowsePage
import app.harmonia.ytmusic.data.model.CollectionBrowseItem
import app.harmonia.ytmusic.data.model.CollectionType
import app.harmonia.ytmusic.data.model.HomeSection
import app.harmonia.ytmusic.data.model.SearchResponse
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.model.TrackBrowseItem
import app.harmonia.ytmusic.data.model.normalizeThumbnailUrl
import app.harmonia.ytmusic.data.model.parseDurationTextToMs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object InnerTubeParser {

    private val promoOrAdKeys = setOf(
        "musicTastebuilderShelfRenderer",
        "mealbarPromoRenderer",
        "statementBannerRenderer",
        "musicBannerPromoRenderer",
        "adSlotRenderer",
        "promoRenderer"
    )

    fun parseHomeSections(root: JsonObject): List<HomeSection> {
        val sectionContents = root.obj("contents")
            ?.obj("singleColumnBrowseResultsRenderer")
            ?.arr("tabs")
            ?.firstOrNull()?.asObj()
            ?.obj("tabRenderer")
            ?.obj("content")
            ?.obj("sectionListRenderer")
            ?.arr("contents")
            ?: return emptyList()

        return parseSectionList(sectionContents)
    }

    private fun parseSectionList(sectionContents: JsonArray): List<HomeSection> {
        val sections = mutableListOf<HomeSection>()
        for (element in sectionContents) {
            val obj = element.asObj() ?: continue
            if (obj.keys.any { it in promoOrAdKeys }) continue

            obj.obj("musicCarouselShelfRenderer")?.let { carousel ->
                val title = carousel.obj("header")
                    ?.obj("musicCarouselShelfBasicHeaderRenderer")
                    ?.obj("title")
                    ?.runsText()
                    ?.ifBlank { null }
                    ?: "Recommended"
                val items = carousel.arr("contents")
                    ?.mapNotNull { parseBrowseEntry(it.asObj()) }
                    .orEmpty()
                if (items.isNotEmpty()) {
                    val isTrackRows = items.count { it is TrackBrowseItem } > items.size / 2
                    sections += HomeSection(
                        title = title,
                        items = items,
                        isTrackRowLayout = isTrackRows
                    )
                }
            }

            obj.obj("musicShelfRenderer")?.let { shelf ->
                val title = shelf.obj("title")?.runsText().orEmpty().ifBlank { "Tracks" }
                val items = shelf.arr("contents")
                    ?.mapNotNull { parseBrowseEntry(it.asObj()) }
                    .orEmpty()
                if (items.isNotEmpty()) {
                    sections += HomeSection(
                        title = title,
                        items = items,
                        isTrackRowLayout = true
                    )
                }
            }

            obj.obj("gridRenderer")?.let { grid ->
                val title = grid.obj("header")
                    ?.obj("gridHeaderRenderer")
                    ?.obj("title")
                    ?.runsText()
                    ?.ifBlank { null }
                    ?: "Moods & Genres"
                val items = grid.arr("items")
                    ?.mapNotNull { itemEl ->
                        val itemObj = itemEl.asObj() ?: return@mapNotNull null
                        parseBrowseEntry(itemObj) ?: parseNavigationButton(itemObj)
                    }
                    .orEmpty()
                if (items.isNotEmpty()) {
                    sections += HomeSection(title = title, items = items, isTrackRowLayout = false)
                }
            }
        }
        return sections
    }

    fun parseSearchSuggestions(root: JsonObject): List<String> {
        val result = mutableListOf<String>()
        val contents = root.arr("contents") ?: return emptyList()
        for (section in contents) {
            val items = section.asObj()
                ?.obj("searchSuggestionsSectionRenderer")
                ?.arr("contents")
                ?: continue
            for (item in items) {
                val sugObj = item.asObj()?.obj("searchSuggestionRenderer") ?: continue
                val text = sugObj.obj("suggestion")?.runsText()
                    ?: sugObj.obj("navigationEndpoint")?.obj("searchEndpoint")?.str("query")
                if (!text.isNullOrBlank() && text !in result) {
                    result += text
                }
            }
        }
        return result
    }

    fun parseSearch(root: JsonObject): SearchResponse {
        val tracks = mutableListOf<Track>()
        val collections = mutableListOf<CollectionBrowseItem>()
        var continuation: String? = null

        val sectionContents = root.obj("contents")
            ?.obj("tabbedSearchResultsRenderer")
            ?.arr("tabs")
            ?.firstOrNull()?.asObj()
            ?.obj("tabRenderer")
            ?.obj("content")
            ?.obj("sectionListRenderer")
            ?.arr("contents")
            ?: root.obj("continuationContents")
                ?.obj("musicShelfContinuation")
                ?.let { cont ->
                    parseShelfContents(cont.arr("contents"), tracks, collections)
                    continuation = cont.extractContinuation()
                    return SearchResponse(tracks, collections, continuation)
                }
            ?: return SearchResponse()

        for (sec in sectionContents) {
            val secObj = sec.asObj() ?: continue
            if (secObj.keys.any { it in promoOrAdKeys }) continue

            secObj.obj("musicCardShelfRenderer")?.let { card ->
                val title = card.obj("title")?.runsText().orEmpty()
                val subtitle = card.obj("subtitle")?.runsText().orEmpty()
                val thumb = card.obj("thumbnail")?.obj("musicThumbnailRenderer")?.extractThumbnailUrl(320).orEmpty()
                val onTap = card.obj("title")?.arr("runs")?.firstOrNull()?.asObj()?.obj("navigationEndpoint")
                    ?: card.obj("onTap")
                val watchVideoId = onTap?.obj("watchEndpoint")?.str("videoId")
                if (!watchVideoId.isNullOrBlank()) {
                    tracks += Track(
                        videoId = watchVideoId,
                        title = title,
                        artist = subtitle.substringAfter("•").trim().ifBlank { subtitle },
                        thumbnailUrl = thumb
                    )
                } else {
                    onTap?.toCollectionItem(title, subtitle, thumb)?.let { collections += it }
                }
                parseShelfContents(card.arr("contents"), tracks, collections)
            }

            secObj.obj("musicShelfRenderer")?.let { shelf ->
                parseShelfContents(shelf.arr("contents"), tracks, collections)
                if (continuation == null) {
                    continuation = shelf.extractContinuation()
                }
            }

            secObj.obj("itemSectionRenderer")?.let { itemSec ->
                itemSec.arr("contents")?.forEach { innerEl ->
                    val innerObj = innerEl.asObj() ?: return@forEach
                    if (innerObj.keys.any { it in promoOrAdKeys }) return@forEach
                    innerObj.obj("musicShelfRenderer")?.let { nestedShelf ->
                        parseShelfContents(nestedShelf.arr("contents"), tracks, collections)
                        if (continuation == null) {
                            continuation = nestedShelf.extractContinuation()
                        }
                    } ?: when (val parsed = parseBrowseEntry(innerObj)) {
                        is TrackBrowseItem -> tracks += parsed.track
                        is CollectionBrowseItem -> collections += parsed
                        null -> Unit
                    }
                }
            }
        }

        return SearchResponse(
            tracks = tracks.distinctBy { it.videoId },
            collections = collections.distinctBy { it.id },
            continuationToken = continuation
        )
    }

    private fun parseShelfContents(
        contents: JsonArray?,
        tracks: MutableList<Track>,
        collections: MutableList<CollectionBrowseItem>
    ) {
        if (contents == null) return
        for (el in contents) {
            when (val parsed = parseBrowseEntry(el.asObj())) {
                is TrackBrowseItem -> tracks += parsed.track
                is CollectionBrowseItem -> collections += parsed
                null -> Unit
            }
        }
    }

    fun parseBrowsePage(browseId: String, root: JsonObject): BrowsePage {
        val twoCol = root.obj("contents")?.obj("twoColumnBrowseResultsRenderer")
        if (twoCol != null) {
            val headerObj = twoCol.arr("tabs")
                ?.firstOrNull()?.asObj()
                ?.obj("tabRenderer")
                ?.obj("content")
                ?.obj("sectionListRenderer")
                ?.arr("contents")
                ?.firstOrNull()?.asObj()
                ?.let {
                    it.obj("musicResponsiveHeaderRenderer")
                        ?: it.obj("musicEditablePlaylistDetailHeaderRenderer")
                            ?.obj("header")
                            ?.obj("musicResponsiveHeaderRenderer")
                }

            val title = headerObj?.obj("title")?.runsText().orEmpty().ifBlank { "Playlist" }
            val subtitle = buildList {
                headerObj?.obj("subtitle")?.runsText()?.takeIf { it.isNotBlank() }?.let(::add)
                headerObj?.obj("secondSubtitle")?.runsText()?.takeIf { it.isNotBlank() }?.let(::add)
            }.joinToString(" • ")
            val description = headerObj?.obj("description")
                ?.obj("musicDescriptionShelfRenderer")
                ?.obj("description")
                ?.runsText()
            val thumb = headerObj?.obj("thumbnail")?.obj("musicThumbnailRenderer")?.extractThumbnailUrl(544).orEmpty()

            val secondaryContents = twoCol.obj("secondaryContents")
                ?.obj("sectionListRenderer")
                ?.arr("contents")

            val tracks = mutableListOf<Track>()
            val albumArtist = headerObj?.obj("straplineTextOne")?.runsText()?.ifBlank { null }
            secondaryContents?.forEach { secEl ->
                val secObj = secEl.asObj() ?: return@forEach
                val shelfItems = secObj.obj("musicPlaylistShelfRenderer")?.arr("contents")
                    ?: secObj.obj("musicShelfRenderer")?.arr("contents")
                shelfItems?.forEach { itemEl ->
                    val entry = parseBrowseEntry(itemEl.asObj(), fallbackArtist = albumArtist, fallbackThumb = thumb, fallbackAlbum = title)
                    if (entry is TrackBrowseItem) {
                        tracks += entry.track
                    }
                }
            }

            val pageType = if (browseId.startsWith("MPREb") || browseId.startsWith("OLAK5uy")) {
                CollectionType.ALBUM
            } else {
                CollectionType.PLAYLIST
            }

            return BrowsePage(
                browseId = browseId,
                title = title,
                subtitle = subtitle,
                description = description,
                thumbnailUrl = thumb,
                type = pageType,
                tracks = tracks.distinctBy { it.videoId }
            )
        }

        // Single-column (Artist, Mood/Genre, or Legacy Album/Playlist)
        val headerRoot = root.obj("header")
        val immersive = headerRoot?.obj("musicImmersiveHeaderRenderer")
        val detailHeader = headerRoot?.obj("musicDetailHeaderRenderer")
        val visualHeader = headerRoot?.obj("musicVisualHeaderRenderer")
        val miscHeader = headerRoot?.obj("musicHeaderRenderer")

        val title = immersive?.obj("title")?.runsText()
            ?: detailHeader?.obj("title")?.runsText()
            ?: visualHeader?.obj("title")?.runsText()
            ?: miscHeader?.obj("title")?.runsText()
            ?: "Collection"

        val subtitle = immersive?.obj("description")?.runsText()?.lineSequence()?.firstOrNull().orEmpty()
            .ifBlank { detailHeader?.obj("subtitle")?.runsText().orEmpty() }

        val thumb = immersive?.obj("thumbnail")?.obj("musicThumbnailRenderer")?.extractThumbnailUrl(544)
            ?: detailHeader?.obj("thumbnail")?.obj("croppedSquareThumbnailRenderer")?.extractThumbnailUrl(544)
            ?: visualHeader?.obj("thumbnail")?.obj("musicThumbnailRenderer")?.extractThumbnailUrl(544)
            ?: ""

        val sectionContents = root.obj("contents")
            ?.obj("singleColumnBrowseResultsRenderer")
            ?.arr("tabs")
            ?.firstOrNull()?.asObj()
            ?.obj("tabRenderer")
            ?.obj("content")
            ?.obj("sectionListRenderer")
            ?.arr("contents")
            ?: JsonArray(emptyList())

        val sections = parseSectionList(sectionContents)
        val topTracks = sections.flatMap { sec ->
            sec.items.filterIsInstance<TrackBrowseItem>().map { it.track }
        }.distinctBy { it.videoId }

        val type = when {
            browseId.startsWith("UC") -> CollectionType.ARTIST
            browseId.startsWith("FEmusic_moods") || browseId.startsWith("FEmusic_genre") -> CollectionType.MOOD_CATEGORY
            browseId.startsWith("MPREb") -> CollectionType.ALBUM
            else -> CollectionType.PLAYLIST
        }

        return BrowsePage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            description = immersive?.obj("description")?.runsText(),
            thumbnailUrl = thumb,
            type = type,
            tracks = topTracks,
            sections = sections
        )
    }

    data class NextResult(
        val radioTracks: List<Track>,
        val lyricsBrowseId: String?
    )

    fun parseNext(root: JsonObject): NextResult {
        val tabs = root.obj("contents")
            ?.obj("singleColumnMusicWatchNextResultsRenderer")
            ?.obj("tabbedRenderer")
            ?.obj("watchNextTabbedResultsRenderer")
            ?.arr("tabs")
            ?: return NextResult(emptyList(), null)

        val tracks = mutableListOf<Track>()
        var lyricsBrowseId: String? = null

        for (tabEl in tabs) {
            val tabRenderer = tabEl.asObj()?.obj("tabRenderer") ?: continue
            val tabTitle = tabRenderer.str("title").orEmpty()
            if (tabTitle.equals("Lyrics", ignoreCase = true)) {
                lyricsBrowseId = tabRenderer.obj("endpoint")
                    ?.obj("browseEndpoint")
                    ?.str("browseId")
            }

            val queueContents = tabRenderer.obj("content")
                ?.obj("musicQueueRenderer")
                ?.obj("content")
                ?.obj("playlistPanelRenderer")
                ?.arr("contents")
            if (queueContents != null) {
                for (qEl in queueContents) {
                    val item = qEl.asObj()?.obj("playlistPanelVideoRenderer") ?: continue
                    val videoId = item.str("videoId") ?: continue
                    val title = item.obj("title")?.runsText().orEmpty()
                    if (title.isBlank()) continue
                    val runs = item.obj("longBylineText")?.arr("runs")
                        ?: item.obj("shortBylineText")?.arr("runs")
                    val artistInfo = extractArtistAndAlbumFromRuns(runs)
                    val durationText = item.obj("lengthText")?.runsText()
                    val thumb = item.obj("thumbnail")?.extractLastThumbnailUrl(544).orEmpty()
                    tracks += Track(
                        videoId = videoId,
                        title = title,
                        artist = artistInfo.first.ifBlank { "Unknown Artist" },
                        artistId = artistInfo.second,
                        album = artistInfo.third,
                        albumId = artistInfo.fourth,
                        durationText = durationText,
                        durationMs = parseDurationTextToMs(durationText),
                        thumbnailUrl = thumb
                    )
                }
            }
        }

        return NextResult(
            radioTracks = tracks.distinctBy { it.videoId },
            lyricsBrowseId = lyricsBrowseId
        )
    }

    fun parseLyrics(root: JsonObject): Pair<String, String?>? {
        val contents = root.obj("contents")
            ?.obj("sectionListRenderer")
            ?.arr("contents")
            ?: return null

        for (el in contents) {
            val desc = el.asObj()?.obj("musicDescriptionShelfRenderer") ?: continue
            val text = desc.obj("description")?.runsText()
            if (!text.isNullOrBlank()) {
                val footer = desc.obj("footer")?.runsText()?.ifBlank { null }
                return text to footer
            }
        }
        return null
    }

    private fun parseBrowseEntry(
        obj: JsonObject?,
        fallbackArtist: String? = null,
        fallbackThumb: String? = null,
        fallbackAlbum: String? = null
    ): BrowseItem? {
        if (obj == null) return null
        obj.obj("musicResponsiveListItemRenderer")?.let { mr ->
            return parseResponsiveListItem(mr, fallbackArtist, fallbackThumb, fallbackAlbum)
        }
        obj.obj("musicTwoRowItemRenderer")?.let { tr ->
            return parseTwoRowItem(tr)
        }
        return null
    }

    private fun parseNavigationButton(obj: JsonObject): CollectionBrowseItem? {
        val btn = obj.obj("musicNavigationButtonRenderer") ?: return null
        val title = btn.obj("buttonText")?.runsText().orEmpty()
        val browse = btn.obj("clickCommand")?.obj("browseEndpoint") ?: return null
        val browseId = browse.str("browseId") ?: return null
        val params = browse.str("params")
        if (title.isBlank()) return null
        return CollectionBrowseItem(
            id = browseId,
            title = title,
            subtitle = "Mood & Genre",
            thumbnailUrl = "",
            type = CollectionType.MOOD_CATEGORY,
            params = params
        )
    }

    private fun parseResponsiveListItem(
        mr: JsonObject,
        fallbackArtist: String?,
        fallbackThumb: String?,
        fallbackAlbum: String?
    ): BrowseItem? {
        val flexCols = mr.arr("flexColumns") ?: return null
        val titleCol = flexCols.getOrNull(0)?.asObj()?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text")
        val subCol = flexCols.getOrNull(1)?.asObj()?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text")
        val thirdCol = flexCols.getOrNull(2)?.asObj()?.obj("musicResponsiveListItemFlexColumnRenderer")?.obj("text")

        val title = titleCol?.runsText().orEmpty()
        if (title.isBlank()) return null

        val thumb = mr.obj("thumbnail")?.obj("musicThumbnailRenderer")?.extractThumbnailUrl(256)
            ?.ifBlank { null }
            ?: fallbackThumb.orEmpty()

        val videoId = mr.obj("playlistItemData")?.str("videoId")
            ?: mr.obj("overlay")
                ?.obj("musicItemThumbnailOverlayRenderer")
                ?.obj("content")
                ?.obj("musicPlayButtonRenderer")
                ?.obj("playNavigationEndpoint")
                ?.obj("watchEndpoint")
                ?.str("videoId")
            ?: titleCol?.arr("runs")?.firstOrNull()?.asObj()?.obj("navigationEndpoint")?.obj("watchEndpoint")?.str("videoId")

        if (!videoId.isNullOrBlank()) {
            val subRuns = subCol?.arr("runs")
            val (parsedArtist, artistId, parsedAlbum, albumId) = extractArtistAndAlbumFromRuns(subRuns)
            val fixedDuration = mr.arr("fixedColumns")
                ?.firstOrNull()?.asObj()
                ?.obj("musicResponsiveListItemFixedColumnRenderer")
                ?.obj("text")
                ?.runsText()
                ?.takeIf { it.contains(":") }
            val runDuration = subRuns
                ?.mapNotNull { it.asObj()?.str("text")?.trim() }
                ?.lastOrNull { it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) }
                ?: thirdCol?.runsText()?.takeIf { it.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) }

            val durationText = fixedDuration ?: runDuration
            val artist = parsedArtist.ifBlank {
                subCol?.runsText()
                    ?.split("•")
                    ?.firstOrNull { seg ->
                        val s = seg.trim()
                        s.isNotBlank() && !s.equals("Song", true) && !s.equals("Video", true) && !s.contains("plays", true)
                    }?.trim()
                    ?: fallbackArtist
                    ?: "Unknown Artist"
            }

            return TrackBrowseItem(
                Track(
                    videoId = videoId,
                    title = title,
                    artist = artist,
                    artistId = artistId,
                    album = parsedAlbum ?: fallbackAlbum,
                    albumId = albumId,
                    durationText = durationText,
                    durationMs = parseDurationTextToMs(durationText),
                    thumbnailUrl = thumb
                )
            )
        }

        val navEndpoint = mr.obj("navigationEndpoint")
            ?: titleCol?.arr("runs")?.firstOrNull()?.asObj()?.obj("navigationEndpoint")
        return navEndpoint?.toCollectionItem(
            title = title,
            subtitle = subCol?.runsText().orEmpty(),
            thumb = thumb
        )
    }

    private fun parseTwoRowItem(tr: JsonObject): BrowseItem? {
        val title = tr.obj("title")?.runsText().orEmpty()
        if (title.isBlank()) return null
        val subtitle = tr.obj("subtitle")?.runsText().orEmpty()
        val thumb = tr.obj("thumbnailRenderer")?.obj("musicThumbnailRenderer")?.extractThumbnailUrl(400).orEmpty()
        val nav = tr.obj("navigationEndpoint")

        val videoId = nav?.obj("watchEndpoint")?.str("videoId")
        if (!videoId.isNullOrBlank()) {
            val (artist, artistId, album, albumId) = extractArtistAndAlbumFromRuns(tr.obj("subtitle")?.arr("runs"))
            return TrackBrowseItem(
                Track(
                    videoId = videoId,
                    title = title,
                    artist = artist.ifBlank { subtitle.substringBefore("•").trim().ifBlank { "Unknown Artist" } },
                    artistId = artistId,
                    album = album,
                    albumId = albumId,
                    thumbnailUrl = thumb
                )
            )
        }
        return nav?.toCollectionItem(title, subtitle, thumb)
    }

    private fun JsonObject.toCollectionItem(title: String, subtitle: String, thumb: String): CollectionBrowseItem? {
        val browseEndpoint = obj("browseEndpoint") ?: return null
        val browseId = browseEndpoint.str("browseId") ?: return null
        val params = browseEndpoint.str("params")
        val pageType = browseEndpoint
            .obj("browseEndpointContextSupportedConfigs")
            ?.obj("browseEndpointContextMusicConfig")
            ?.str("pageType")

        val type = when {
            pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPREb") -> CollectionType.ALBUM
            pageType == "MUSIC_PAGE_TYPE_ARTIST" || browseId.startsWith("UC") -> CollectionType.ARTIST
            pageType == "MUSIC_PAGE_TYPE_PLAYLIST" || browseId.startsWith("VL") -> CollectionType.PLAYLIST
            else -> CollectionType.PLAYLIST
        }

        return CollectionBrowseItem(
            id = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumb,
            type = type,
            params = params
        )
    }

    private data class Quad(
        val first: String,
        val second: String?,
        val third: String?,
        val fourth: String?
    )

    private fun extractArtistAndAlbumFromRuns(runs: JsonArray?): Quad {
        if (runs == null) return Quad("", null, null, null)
        val artists = mutableListOf<String>()
        var artistId: String? = null
        var album: String? = null
        var albumId: String? = null

        for (runEl in runs) {
            val run = runEl.asObj() ?: continue
            val text = run.str("text")?.trim().orEmpty()
            if (text.isBlank() || text == "•" || text == "," || text == "&") continue
            val browse = run.obj("navigationEndpoint")?.obj("browseEndpoint")
            val bId = browse?.str("browseId")
            val pageType = browse?.obj("browseEndpointContextSupportedConfigs")
                ?.obj("browseEndpointContextMusicConfig")
                ?.str("pageType")

            when {
                pageType == "MUSIC_PAGE_TYPE_ARTIST" || (bId?.startsWith("UC") == true) -> {
                    artists += text
                    if (artistId == null) artistId = bId
                }
                pageType == "MUSIC_PAGE_TYPE_ALBUM" || (bId?.startsWith("MPREb") == true) -> {
                    if (album == null) {
                        album = text
                        albumId = bId
                    }
                }
            }
        }

        if (artists.isEmpty()) {
            val fallback = runs.mapNotNull { it.asObj()?.str("text")?.trim() }
                .firstOrNull { seg ->
                    seg.isNotBlank() &&
                        seg != "•" &&
                        !seg.equals("Song", true) &&
                        !seg.equals("Video", true) &&
                        !seg.matches(Regex("\\d+:\\d{2}(:\\d{2})?")) &&
                        !seg.contains("views", true) &&
                        !seg.contains("plays", true)
                }.orEmpty()
            if (fallback.isNotBlank()) artists += fallback
        }

        return Quad(artists.joinToString(", "), artistId, album, albumId)
    }

    private fun JsonObject.extractContinuation(): String? =
        arr("continuations")
            ?.firstOrNull()?.asObj()
            ?.obj("nextContinuationData")
            ?.str("continuation")

    private fun JsonObject.extractThumbnailUrl(maxSizePx: Int): String =
        obj("thumbnail")?.extractLastThumbnailUrl(maxSizePx).orEmpty()

    private fun JsonObject.extractLastThumbnailUrl(maxSizePx: Int): String {
        val raw = arr("thumbnails")
            ?.lastOrNull()?.asObj()
            ?.str("url")
            .orEmpty()
        return normalizeThumbnailUrl(raw, maxSizePx)
    }

    private fun JsonObject.runsText(): String =
        arr("runs")
            ?.joinToString("") { it.asObj()?.str("text").orEmpty() }
            ?.trim()
            .orEmpty()

    private fun JsonElement.asObj(): JsonObject? = this as? JsonObject
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
