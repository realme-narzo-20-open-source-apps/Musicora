package app.harmonia.ytmusic.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.harmonia.ytmusic.data.model.CollectionBrowseItem
import app.harmonia.ytmusic.data.model.CollectionType
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.PlaybackUiState
import app.harmonia.ytmusic.data.model.SearchFilter
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.ui.SearchUiState
import app.harmonia.ytmusic.ui.components.ArtworkImage
import app.harmonia.ytmusic.ui.components.TrackRow
import app.harmonia.ytmusic.ui.theme.HarmoniaAccent
import app.harmonia.ytmusic.ui.theme.HarmoniaTextSecondary

@Composable
fun SearchScreen(
    searchState: SearchUiState,
    searchHistory: List<String>,
    downloadMap: Map<String, DownloadedTrack>,
    likedIds: Set<String>,
    playbackState: PlaybackUiState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onSelectFilter: (SearchFilter) -> Unit,
    onLoadMore: () -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onOpenBrowse: (CollectionBrowseItem) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String, Boolean) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    // The field owns its TextFieldValue so that text set from here (suggestion fill, history tap,
    // clear) can put the cursor at the end, and typing never waits on the ViewModel round-trip.
    var fieldValue by remember {
        mutableStateOf(TextFieldValue(searchState.query, TextRange(searchState.query.length)))
    }
    fun setField(text: String) {
        fieldValue = TextFieldValue(text, TextRange(text.length))
    }
    /**
     * [fromTouch]: drop focus as well, so the field stops showing its focused border and caret
     * over the results. Not done for the keyboard's search action: a hardware Enter's key-up
     * would arrive with nothing focused and Compose would hand focus (and the IME) straight back
     * to the field. In that case focus is dropped when the user scrolls the results instead.
     */
    fun submit(query: String?, fromTouch: Boolean) {
        if (query != null) setField(query)
        keyboard?.hide()
        if (fromTouch) focusManager.clearFocus()
        onSubmitSearch(query)
    }
    val clearFocusOnScroll = remember(focusManager) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    focusManager.clearFocus()
                }
                return Offset.Zero
            }
        }
    }

    // While the user is editing a new query, old results/errors for the previous query are hidden.
    val editing = searchState.isEditingQuery

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_screen")
    ) {
        OutlinedTextField(
            value = fieldValue,
            onValueChange = { newValue ->
                val textChanged = newValue.text != fieldValue.text
                fieldValue = newValue
                if (textChanged) onQueryChange(newValue.text)
            },
            placeholder = { Text("Search YouTube Music…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (fieldValue.text.isNotEmpty()) {
                    IconButton(onClick = {
                        setField("")
                        onQueryChange("")
                        focusRequester.requestFocus()
                        keyboard?.show()
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit(null, fromTouch = false) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .focusRequester(focusRequester)
                .testTag("search_input")
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchFilter.entries) { filter ->
                val selected = searchState.filter == filter
                FilterChip(
                    selected = selected,
                    onClick = {
                        // Picking a filter runs the search, so get the keyboard out of the results.
                        if (fieldValue.text.isNotBlank()) {
                            keyboard?.hide()
                            focusManager.clearFocus()
                        }
                        onSelectFilter(filter)
                    },
                    label = { Text(filter.label) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(clearFocusOnScroll),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            if (searchState.offlineHits.isNotEmpty()) {
                item {
                    SectionHeader(title = "In Your Downloads")
                }
                items(searchState.offlineHits, key = { "offline_hit_${it.videoId}" }) { track ->
                    TrackRow(
                        track = track,
                        downloadInfo = downloadMap[track.videoId],
                        isCurrentTrack = playbackState.currentTrack?.videoId == track.videoId,
                        isPlaying = playbackState.isPlaying,
                        isLiked = track.videoId in likedIds,
                        onClick = { onPlayTrack(track) },
                        onDownloadClick = { onDownloadTrack(track) },
                        onDeleteDownload = { onDeleteDownload(track.videoId, true) },
                        onToggleLike = { onToggleLike(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onOpenArtist = onOpenArtist
                    )
                }
            }

            if (editing && searchState.suggestions.isNotEmpty()) {
                items(searchState.suggestions.distinct(), key = { "sug_$it" }) { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { submit(suggestion, fromTouch = true) }
                            .padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = HarmoniaTextSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            suggestion,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        // The ↖ arrow conventionally copies the suggestion into the search box
                        // for further editing; it used to be decorative and searched instead.
                        IconButton(onClick = {
                            setField(suggestion)
                            onQueryChange(suggestion)
                        }) {
                            Icon(
                                Icons.Rounded.NorthWest,
                                contentDescription = "Edit \"$suggestion\"",
                                tint = HarmoniaTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (!searchState.hasSearched && searchState.query.isBlank() && searchHistory.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Recent Searches",
                        actionLabel = "Clear",
                        onAction = onClearHistory
                    )
                }
                items(searchHistory.distinct(), key = { "hist_$it" }) { hist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { submit(hist, fromTouch = true) }
                            .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.History, null, tint = HarmoniaTextSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            hist,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteHistory(hist) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove \"$hist\" from history",
                                tint = HarmoniaTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (!searchState.hasSearched && searchState.query.isBlank() && searchHistory.isEmpty() &&
                searchState.offlineHits.isEmpty()
            ) {
                item {
                    Text(
                        text = "Search songs, albums, artists, or playlists.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HarmoniaTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                    )
                }
            }

            // Loading/error/results below belong to the submitted query; while the user is
            // editing a different query they are hidden rather than shown under the wrong text.
            if (!editing && searchState.isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = HarmoniaAccent)
                    }
                }
            } else if (!editing && searchState.error != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            searchState.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HarmoniaTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { submit(null, fromTouch = true) }) { Text("Retry Search") }
                    }
                }
            } else if (!editing && searchState.hasSearched && searchState.submittedQuery != null &&
                searchState.response.tracks.isEmpty() && searchState.response.collections.isEmpty() &&
                searchState.offlineHits.isEmpty()
            ) {
                item {
                    Text(
                        text = "No results found for \"${searchState.submittedQuery}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HarmoniaTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    )
                }
            }

            if (!editing && searchState.response.collections.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = when (searchState.filter) {
                            SearchFilter.ALBUMS -> "Albums"
                            SearchFilter.ARTISTS -> "Artists"
                            SearchFilter.PLAYLISTS -> "Playlists"
                            else -> "Albums, Artists & Playlists"
                        }
                    )
                }
                items(searchState.response.collections, key = { "col_${it.id}" }) { col ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenBrowse(col) }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(
                            url = col.thumbnailUrl,
                            localArtPath = null,
                            contentDescription = col.title,
                            sizePx = 200,
                            isCircle = col.type == CollectionType.ARTIST,
                            modifier = Modifier.padding(end = 12.dp).height(50.dp).width(50.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                col.title,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                col.subtitle.ifBlank { col.type.name.lowercase().replaceFirstChar { it.uppercase() } },
                                style = MaterialTheme.typography.bodySmall,
                                color = HarmoniaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (!editing && searchState.response.tracks.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = when (searchState.filter) {
                            SearchFilter.SONGS -> "Songs"
                            SearchFilter.VIDEOS -> "Videos"
                            else -> "Tracks"
                        }
                    )
                }
                items(searchState.response.tracks, key = { "sr_tr_${it.videoId}" }) { track ->
                    val dl = downloadMap[track.videoId]
                    TrackRow(
                        track = track,
                        downloadInfo = dl,
                        isCurrentTrack = playbackState.currentTrack?.videoId == track.videoId,
                        isPlaying = playbackState.isPlaying,
                        isLiked = track.videoId in likedIds,
                        onClick = { onPlayTrack(track) },
                        onDownloadClick = { onDownloadTrack(track) },
                        onDeleteDownload = { onDeleteDownload(track.videoId, dl?.status == DownloadStatus.COMPLETED) },
                        onToggleLike = { onToggleLike(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onOpenArtist = onOpenArtist
                    )
                }
            }

            if (!editing && searchState.response.continuationToken != null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (searchState.isLoadingMore) {
                            CircularProgressIndicator(color = HarmoniaAccent)
                        } else {
                            OutlinedButton(onClick = onLoadMore) {
                                Text("Load More Results")
                            }
                        }
                    }
                }
            }
        }
    }
}
