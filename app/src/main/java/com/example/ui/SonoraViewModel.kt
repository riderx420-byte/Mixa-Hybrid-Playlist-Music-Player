package com.example.ui

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserAudioSettings
import com.example.data.lyrics.LrcDocument
import com.example.data.repository.MusicRepository
import com.example.data.streams.HiResStreamCatalog
import com.example.domain.model.EqPreset
import com.example.domain.model.EqualizerState
import com.example.domain.model.ExploreSource
import com.example.domain.model.ExtensionRegistryInfo
import com.example.domain.model.InstalledExtension
import com.example.domain.model.PlaybackProgress
import com.example.domain.model.PlaybackState
import com.example.domain.model.PlayerBackdropStyle
import com.example.domain.model.Playlist
import com.example.domain.model.PreferredStreamQuality
import com.example.domain.model.RegistryExtensionEntry
import com.example.domain.model.SearchFilter
import com.example.domain.model.ThemeAccent
import com.example.domain.model.ThemeCornerStyle
import com.example.domain.model.ThemeMode
import com.example.domain.model.Track
import com.example.player.AudioEffectsManager
import com.example.player.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull

enum class LibraryTab(val label: String) {
    ALL_LOCAL("Local Audio"),
    DIRECT_STREAMS("Hi-Res Streams"),
    FAVORITES("Favorites"),
    FOLDERS("Folders"),
    CACHED_YT("YT History")
}

@Immutable
data class StreamProbeUiState(
    val isProbing: Boolean = false,
    val probedTrack: Track? = null,
    val errorMessage: String? = null
)

@Immutable
data class ExtensionManagerUiState(
    val isSyncing: Boolean = false,
    val installingId: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@Immutable
data class LyricsUiState(
    val trackId: String? = null,
    val isLoading: Boolean = false,
    val document: LrcDocument? = null,
    val syncOffsetMs: Long = 0L,
    val errorMessage: String? = null
)

@Immutable
data class ExploreUiState(
    val query: String = "",
    val selectedFilter: SearchFilter = SearchFilter.SONGS,
    val availableSources: List<ExploreSource> = listOf(ExploreSource.YouTubeMusic),
    val selectedSource: ExploreSource = ExploreSource.YouTubeMusic,
    val suggestions: List<String> = emptyList(),
    val searchResults: List<Track> = emptyList(),
    val accountTracks: List<Track> = emptyList(),
    val featuredTracks: List<Track> = emptyList(),
    val isSearching: Boolean = false,
    val isLoadingAccountTracks: Boolean = false,
    val isLoadingFeatured: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null
)

@Immutable
data class LibraryUiState(
    val isInitialLibraryReady: Boolean = false,
    val selectedTab: LibraryTab = LibraryTab.ALL_LOCAL,
    val selectedFolder: String? = null,
    val isScanning: Boolean = false,
    val localTracks: List<Track> = emptyList(),
    val directStreamTracks: List<Track> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val cachedYoutubeTracks: List<Track> = emptyList(),
    val cachedExtensionTracks: List<Track> = emptyList(),
    val folders: Map<String, List<Track>> = emptyMap(),
    val statusBanner: String? = null
)

@Immutable
sealed class PlaylistPickerPlatform(
    val id: String,
    val displayName: String,
    val badgeLabel: String
) {
    data object AllLibrary : PlaylistPickerPlatform("all_library", "All Indexed Library", "Hybrid")
    data object LocalFiles : PlaylistPickerPlatform("local", "Local Device Audio", "Offline")
    data object LiveRadio : PlaylistPickerPlatform("radio", "Lossless Live Radio", "Radio")
    data object YouTubeMusic : PlaylistPickerPlatform("youtube_music", "YouTube Music", "Native")
    data class Extension(
        val extensionId: String,
        val name: String,
        val isMetadataOnly: Boolean
    ) : PlaylistPickerPlatform(
        id = extensionId,
        displayName = name,
        badgeLabel = if (isMetadataOnly) "ISRC" else "Direct"
    )
}

@Immutable
data class PlaylistPickerUiState(
    val availablePlatforms: List<PlaylistPickerPlatform> = listOf(
        PlaylistPickerPlatform.AllLibrary,
        PlaylistPickerPlatform.LocalFiles,
        PlaylistPickerPlatform.LiveRadio,
        PlaylistPickerPlatform.YouTubeMusic
    ),
    val selectedPlatform: PlaylistPickerPlatform = PlaylistPickerPlatform.AllLibrary,
    val query: String = "",
    val isLoading: Boolean = false,
    val remoteTracks: List<Track> = emptyList(),
    val errorMessage: String? = null
)

@Immutable
data class PlatformShowcaseShelf(
    val platformId: String,
    val platformName: String,
    val badgeLabel: String,
    val subtitle: String,
    val tracks: List<Track>,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@Immutable
data class MainHubUiState(
    val shelves: List<PlatformShowcaseShelf> = emptyList(),
    val isRefreshing: Boolean = false,
    val hasLoadedOnce: Boolean = false
)

class SonoraViewModel(
    private val repository: MusicRepository,
    val playbackController: PlaybackController,
    private val audioEffectsManager: AudioEffectsManager
) : ViewModel() {

    private var suggestionJob: Job? = null
    private var exploreSearchJob: Job? = null
    private var exploreFeaturedJob: Job? = null
    private var mainHubJob: Job? = null
    private var pickerSearchJob: Job? = null
    private var libraryBannerJob: Job? = null
    private var lyricsFetchJob: Job? = null
    private var hasLoadedExploreOnce: Boolean = false
    private var hasLoadedMainOnce: Boolean = false
    private var lastEnabledExtensionIds: List<String>? = null

    val playbackState: StateFlow<PlaybackState> = playbackController.playbackState
    val playbackProgress: StateFlow<PlaybackProgress> = playbackController.playbackProgress
    val equalizerState: StateFlow<EqualizerState> = audioEffectsManager.state

    private val _lyricsUiState = MutableStateFlow(LyricsUiState())
    val lyricsUiState: StateFlow<LyricsUiState> = _lyricsUiState.asStateFlow()

    val userSettings: StateFlow<UserAudioSettings> = repository.userSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserAudioSettings())

    val extensionRegistries: StateFlow<List<ExtensionRegistryInfo>> = repository.extensionRegistries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val installedExtensions: StateFlow<List<InstalledExtension>> = repository.installedExtensions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _extensionUiState = MutableStateFlow(ExtensionManagerUiState())
    val extensionUiState: StateFlow<ExtensionManagerUiState> = _extensionUiState.asStateFlow()

    val playlists: StateFlow<List<Playlist>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<String>> = repository.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedLibraryTab = MutableStateFlow(LibraryTab.ALL_LOCAL)
    private val _selectedFolder = MutableStateFlow<String?>(null)
    private val _isScanning = MutableStateFlow(false)
    private val _libraryBanner = MutableStateFlow<String?>(null)

    private val _streamProbeUiState = MutableStateFlow(StreamProbeUiState())
    val streamProbeUiState: StateFlow<StreamProbeUiState> = _streamProbeUiState.asStateFlow()

    val libraryUiState: StateFlow<LibraryUiState> = combine(
        _selectedLibraryTab,
        _selectedFolder,
        _isScanning,
        repository.localTracks,
        repository.directStreamTracks,
        repository.favoriteTracks,
        repository.cachedYoutubeTracks,
        repository.cachedExtensionTracks,
        _libraryBanner
    ) { values ->
        val tab = values[0] as LibraryTab
        val folder = values[1] as String?
        val scanning = values[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val local = values[3] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val directStreams = values[4] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val favs = values[5] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val cachedYt = values[6] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val cachedExt = values[7] as List<Track>
        val banner = values[8] as String?

        val groupedFolders = local
            .groupBy { it.folderName?.takeIf { f -> f.isNotBlank() } ?: "Device Audio" }
            .toSortedMap()

        // Include curated Hi-Res stations cleanly with user-saved direct streams
        val mergedDirect = (directStreams + HiResStreamCatalog.curatedHiResStations)
            .distinctBy { it.id }

        LibraryUiState(
            isInitialLibraryReady = true,
            selectedTab = tab,
            selectedFolder = folder,
            isScanning = scanning,
            localTracks = local,
            directStreamTracks = mergedDirect,
            favoriteTracks = favs,
            cachedYoutubeTracks = cachedYt,
            cachedExtensionTracks = cachedExt,
            folders = groupedFolders,
            statusBanner = banner
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    private val _exploreUiState = MutableStateFlow(ExploreUiState())
    val exploreUiState: StateFlow<ExploreUiState> = _exploreUiState.asStateFlow()

    private val _mainHubUiState = MutableStateFlow(MainHubUiState())
    val mainHubUiState: StateFlow<MainHubUiState> = _mainHubUiState.asStateFlow()

    private val _playlistPickerUiState = MutableStateFlow(PlaylistPickerUiState())
    val playlistPickerUiState: StateFlow<PlaylistPickerUiState> = _playlistPickerUiState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = repository.favoriteTracks
        .map { list -> list.mapTo(HashSet(list.size)) { it.id } as Set<String> }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    init {
        viewModelScope.launch {
            repository.installedExtensions.collect { extensions ->
                val enabledExts = extensions.filter { it.isEnabled }
                val enabledSources = listOf(ExploreSource.YouTubeMusic) + enabledExts.map { ext ->
                    ExploreSource.ExtensionProvider(
                        extensionId = ext.id,
                        name = ext.name,
                        isMetadataOnly = ext.manifest.isMetadataOnly
                    )
                }
                val currentSelected = _exploreUiState.value.selectedSource
                val stillValid = enabledSources.any { it.id == currentSelected.id }
                val nextSelected = if (stillValid) currentSelected else ExploreSource.YouTubeMusic
                _exploreUiState.update {
                    it.copy(
                        availableSources = enabledSources,
                        selectedSource = nextSelected
                    )
                }
                if (!stillValid && hasLoadedExploreOnce) {
                    loadExploreFeatured()
                }

                val pickerPlatforms = listOf(
                    PlaylistPickerPlatform.AllLibrary,
                    PlaylistPickerPlatform.LocalFiles,
                    PlaylistPickerPlatform.LiveRadio,
                    PlaylistPickerPlatform.YouTubeMusic
                ) + enabledExts.map { ext ->
                    PlaylistPickerPlatform.Extension(
                        extensionId = ext.id,
                        name = ext.name,
                        isMetadataOnly = ext.manifest.isMetadataOnly
                    )
                }
                val currentPicker = _playlistPickerUiState.value.selectedPlatform
                val pickerStillValid = pickerPlatforms.any { it.id == currentPicker.id }
                _playlistPickerUiState.update {
                    it.copy(
                        availablePlatforms = pickerPlatforms,
                        selectedPlatform = if (pickerStillValid) currentPicker else PlaylistPickerPlatform.AllLibrary,
                        remoteTracks = if (pickerStillValid) it.remoteTracks else emptyList(),
                        errorMessage = if (pickerStillValid) it.errorMessage else null
                    )
                }
                val enabledIds = enabledExts.map { it.id }
                val previousEnabledIds = lastEnabledExtensionIds
                lastEnabledExtensionIds = enabledIds
                if (hasLoadedMainOnce && enabledIds != previousEnabledIds && (previousEnabledIds != null || enabledIds.isNotEmpty())) {
                    loadMainPlatformShelves(forceRefresh = false)
                }
            }
        }
        viewModelScope.launch {
            libraryUiState
                .map { it.directStreamTracks to it.localTracks }
                .distinctUntilChanged()
                .collect { (directTracks, localTracks) ->
                    if (!hasLoadedMainOnce) return@collect
                    val latestRadio = directTracks.ifEmpty { HiResStreamCatalog.curatedHiResStations }.take(10)
                    val latestLocal = localTracks.take(10)
                    _mainHubUiState.update { state ->
                        val remoteShelves = state.shelves.filterNot {
                            it.platformId == "live_radio" || it.platformId == "local_device"
                        }
                        val updated = buildList {
                            addAll(remoteShelves)
                            if (latestRadio.isNotEmpty()) {
                                add(
                                    PlatformShowcaseShelf(
                                        platformId = "live_radio",
                                        platformName = "Live Hi-Res Radio",
                                        badgeLabel = "Radio",
                                        subtitle = "Lossless live broadcasts",
                                        tracks = latestRadio,
                                        isLoading = false
                                    )
                                )
                            }
                            if (latestLocal.isNotEmpty()) {
                                add(
                                    PlatformShowcaseShelf(
                                        platformId = "local_device",
                                        platformName = "Local Device Library",
                                        badgeLabel = "Offline",
                                        subtitle = "On-device FLAC, MP3 & lossless audio",
                                        tracks = latestLocal,
                                        isLoading = false
                                    )
                                )
                            }
                        }
                        state.copy(shelves = updated)
                    }
                }
        }
        viewModelScope.launch {
            repository.userSettings
                .map { it.ytMusicCookie }
                .distinctUntilChanged()
                .collect { cookie ->
                    if (!cookie.isNullOrBlank()) {
                        loadAccountTracks(cookie)
                    } else {
                        _exploreUiState.update {
                            it.copy(accountTracks = emptyList(), isLoadingAccountTracks = false)
                        }
                    }
                }
        }
        viewModelScope.launch {
            playbackController.playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { track ->
                    if (track == null) {
                        lyricsFetchJob?.cancel()
                        _lyricsUiState.value = LyricsUiState()
                    } else {
                        fetchLyricsForTrack(track, forceRefresh = false)
                    }
                }
        }
    }

    fun observePlaylist(playlistId: Long): Flow<Playlist?> = repository.observePlaylist(playlistId)

    fun selectLibraryTab(tab: LibraryTab) {
        _selectedLibraryTab.value = tab
        if (tab != LibraryTab.FOLDERS) {
            _selectedFolder.value = null
        }
    }

    fun selectFolder(folderName: String?) {
        _selectedFolder.value = folderName
    }

    private fun showLibraryBanner(message: String) {
        libraryBannerJob?.cancel()
        _libraryBanner.value = message
        libraryBannerJob = viewModelScope.launch {
            delay(20_000L)
            _libraryBanner.value = null
        }
    }

    fun clearLibraryBanner() {
        libraryBannerJob?.cancel()
        libraryBannerJob = null
        _libraryBanner.value = null
    }

    fun scanLocalMedia() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val scanned = repository.scanAndSyncLocalLibrary()
            _isScanning.value = false
            showLibraryBanner(
                if (scanned.isEmpty()) {
                    "No local audio files found in MediaStore. Use Import File to pick tracks manually."
                } else {
                    "Indexed ${scanned.size} local tracks"
                }
            )
        }
    }

    fun importLocalAudioUri(uri: Uri) {
        viewModelScope.launch {
            val imported = repository.importLocalAudioDocument(uri)
            showLibraryBanner(
                if (imported != null) {
                    "Imported \"${imported.title}\""
                } else {
                    "Could not read selected audio file"
                }
            )
        }
    }

    fun probeDirectStreamUrl(primaryUrl: String, customTitle: String?, fallbackUrl: String?) {
        viewModelScope.launch {
            _streamProbeUiState.value = StreamProbeUiState(isProbing = true)
            repository.probeDirectStream(primaryUrl, customTitle, fallbackUrl)
                .onSuccess { track ->
                    _streamProbeUiState.value = StreamProbeUiState(probedTrack = track)
                }
                .onFailure { err ->
                    _streamProbeUiState.value = StreamProbeUiState(
                        errorMessage = err.localizedMessage ?: "Failed to inspect stream URL"
                    )
                }
        }
    }

    fun saveAndPlayProbedStream(track: Track, playImmediately: Boolean = true) {
        viewModelScope.launch {
            repository.saveDirectStreamTrack(track)
            _streamProbeUiState.value = StreamProbeUiState()
            _selectedLibraryTab.value = LibraryTab.DIRECT_STREAMS
            showLibraryBanner("Added \"${track.title}\" (${track.qualityBadgeLabel})")
            if (playImmediately) {
                playTrackList(listOf(track), 0)
            }
        }
    }

    fun resetStreamProbe() {
        _streamProbeUiState.value = StreamProbeUiState()
    }

    fun deleteDirectStream(trackId: String) {
        viewModelScope.launch {
            repository.deleteDirectStreamTrack(trackId)
            showLibraryBanner("Removed stream from library")
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            repository.toggleFavorite(track)
        }
    }

    // Explore / Multi-Source Search (YouTube Music + Enabled .sflx Providers)
    fun selectExploreSource(source: ExploreSource) {
        if (_exploreUiState.value.selectedSource.id == source.id) return
        suggestionJob?.cancel()
        exploreSearchJob?.cancel()
        exploreFeaturedJob?.cancel()
        _exploreUiState.update {
            it.copy(
                selectedSource = source,
                suggestions = emptyList(),
                errorMessage = null
            )
        }
        val activeQuery = _exploreUiState.value.query.trim()
        if (activeQuery.isNotBlank() && _exploreUiState.value.hasSearched) {
            submitSearch(activeQuery)
        } else {
            loadExploreFeatured()
        }
    }

    fun onSearchQueryChanged(newQuery: String) {
        _exploreUiState.update { it.copy(query = newQuery, errorMessage = null) }
        suggestionJob?.cancel()
        if (newQuery.isBlank()) {
            _exploreUiState.update { it.copy(suggestions = emptyList(), hasSearched = false, searchResults = emptyList()) }
            return
        }
        if (_exploreUiState.value.selectedSource is ExploreSource.YouTubeMusic) {
            suggestionJob = viewModelScope.launch {
                delay(250L)
                val result = runCatching {
                    withTimeoutOrNull(6_000L) {
                        repository.getSearchSuggestions(newQuery)
                    }
                }.getOrNull()
                result?.onSuccess { suggestions ->
                    if (_exploreUiState.value.query == newQuery) {
                        _exploreUiState.update { it.copy(suggestions = suggestions) }
                    }
                }
            }
        }
    }

    fun selectSearchFilter(filter: SearchFilter) {
        _exploreUiState.update { it.copy(selectedFilter = filter) }
        val q = _exploreUiState.value.query
        if (q.isNotBlank() && _exploreUiState.value.hasSearched) {
            submitSearch(q)
        }
    }

    fun submitSearch(queryOverride: String? = null) {
        val query = (queryOverride ?: _exploreUiState.value.query).trim()
        if (query.isBlank()) return
        suggestionJob?.cancel()
        exploreSearchJob?.cancel()
        val activeSource = _exploreUiState.value.selectedSource
        _exploreUiState.update {
            it.copy(
                query = query,
                suggestions = emptyList(),
                isSearching = true,
                hasSearched = true,
                errorMessage = null
            )
        }
        exploreSearchJob = viewModelScope.launch {
            val filter = _exploreUiState.value.selectedFilter
            val timedResult = runCatching {
                withTimeoutOrNull(14_000L) {
                    when (activeSource) {
                        ExploreSource.YouTubeMusic -> repository.searchYouTubeMusic(query, filter)
                        is ExploreSource.ExtensionProvider ->
                            repository.searchExtensionCatalog(activeSource.extensionId, query, filter)
                    }
                }
            }.getOrElse { Result.failure(it) }

            if (timedResult == null) {
                _exploreUiState.update {
                    it.copy(
                        isSearching = false,
                        errorMessage = "${activeSource.displayName} timed out. Please try again."
                    )
                }
                return@launch
            }

            timedResult
                .onSuccess { tracks ->
                    _exploreUiState.update {
                        it.copy(
                            searchResults = tracks,
                            isSearching = false,
                            errorMessage = if (tracks.isEmpty()) {
                                "No matching results on ${activeSource.displayName}"
                            } else {
                                null
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _exploreUiState.update {
                        it.copy(
                            isSearching = false,
                            errorMessage = err.localizedMessage ?: "${activeSource.displayName} search failed"
                        )
                    }
                }
        }
    }

    fun ensureMainShelvesLoaded() {
        val current = _mainHubUiState.value
        val hasAnyRemoteTracks = current.shelves.any {
            (it.platformId == "youtube_music" || (it.platformId != "live_radio" && it.platformId != "local_device")) &&
                it.tracks.isNotEmpty()
        }
        if (!hasLoadedMainOnce || (!hasAnyRemoteTracks && !current.isRefreshing)) {
            hasLoadedMainOnce = true
            loadMainPlatformShelves(forceRefresh = false)
        }
    }

    fun loadMainPlatformShelves(forceRefresh: Boolean = false) {
        hasLoadedMainOnce = true
        mainHubJob?.cancel()
        mainHubJob = viewModelScope.launch {
            val enabledExtensions = installedExtensions.value.filter { it.isEnabled }
            val radioStations = libraryUiState.value.directStreamTracks
                .ifEmpty { HiResStreamCatalog.curatedHiResStations }
                .take(10)
            val localSongs = libraryUiState.value.localTracks.take(10)
            val previousShelves = _mainHubUiState.value.shelves.associateBy { it.platformId }

            // Instant warm hydration from Room cache so Main never sits empty on startup
            val cachedYtTracks = previousShelves["youtube_music"]?.tracks
                ?.takeIf { it.isNotEmpty() }
                ?: libraryUiState.value.cachedYoutubeTracks.take(12).takeIf { it.isNotEmpty() }
                ?: repository.getCachedYoutubeTracksSnapshot(limit = 12)

            val cachedExtById = enabledExtensions.associate { ext ->
                val warm = previousShelves[ext.id]?.tracks
                    ?.takeIf { it.isNotEmpty() }
                    ?: libraryUiState.value.cachedExtensionTracks
                        .filter { it.extensionId == ext.id }
                        .take(12)
                        .takeIf { it.isNotEmpty() }
                    ?: repository.getCachedExtensionTracksSnapshot(ext.id, limit = 12)
                ext.id to warm
            }

            // Seed immediate shelves with cached tracks + instant local/radio shelves
            val initialShelves = buildList {
                add(
                    PlatformShowcaseShelf(
                        platformId = "youtube_music",
                        platformName = "YouTube Music",
                        badgeLabel = "Native",
                        subtitle = "Trending & curated picks",
                        tracks = cachedYtTracks,
                        isLoading = cachedYtTracks.isEmpty() || forceRefresh
                    )
                )
                enabledExtensions.forEach { ext ->
                    val warmExt = cachedExtById[ext.id].orEmpty()
                    add(
                        PlatformShowcaseShelf(
                            platformId = ext.id,
                            platformName = ext.name,
                            badgeLabel = if (ext.manifest.isMetadataOnly) "ISRC" else "Direct",
                            subtitle = "Highlights from ${ext.name}",
                            tracks = warmExt,
                            isLoading = warmExt.isEmpty() || forceRefresh
                        )
                    )
                }
                if (radioStations.isNotEmpty()) {
                    add(
                        PlatformShowcaseShelf(
                            platformId = "live_radio",
                            platformName = "Live Hi-Res Radio",
                            badgeLabel = "Radio",
                            subtitle = "Lossless live broadcasts",
                            tracks = radioStations,
                            isLoading = false
                        )
                    )
                }
                if (localSongs.isNotEmpty()) {
                    add(
                        PlatformShowcaseShelf(
                            platformId = "local_device",
                            platformName = "Local Device Library",
                            badgeLabel = "Offline",
                            subtitle = "On-device FLAC, MP3 & lossless audio",
                            tracks = localSongs,
                            isLoading = false
                        )
                    )
                }
            }
            _mainHubUiState.value = MainHubUiState(
                shelves = initialShelves,
                isRefreshing = true,
                hasLoadedOnce = true
            )

            val distinctDiscoveryQueries = listOf(
                "top hits",
                "indie pop",
                "electronic chill",
                "acoustic session",
                "modern jazz",
                "synthwave"
            )

            fun updateShelfProgressively(updatedShelf: PlatformShowcaseShelf) {
                _mainHubUiState.update { current ->
                    val otherSignatures = current.shelves
                        .filter { it.platformId != updatedShelf.platformId }
                        .flatMap { it.tracks }
                        .map { "${it.title.lowercase().trim()}|${it.artist.lowercase().trim()}" }
                        .toHashSet()
                    val distinctTracks = updatedShelf.tracks.filter { track ->
                        val sig = "${track.title.lowercase().trim()}|${track.artist.lowercase().trim()}"
                        sig !in otherSignatures
                    }
                    val finalTracks = if (distinctTracks.size >= 2) distinctTracks else updatedShelf.tracks
                    val finalShelf = updatedShelf.copy(tracks = finalTracks)
                    val exists = current.shelves.any { it.platformId == finalShelf.platformId }
                    val replaced = if (exists) {
                        current.shelves.map { existing ->
                            if (existing.platformId == finalShelf.platformId) finalShelf else existing
                        }
                    } else {
                        listOf(finalShelf) + current.shelves
                    }
                    current.copy(shelves = replaced)
                }
            }

            try {
                supervisorScope {
                    // 1. YouTube Music shelf — multi-fallback fetch + Room caching
                    launch(Dispatchers.IO) {
                        var errorMsg: String? = null
                        val fetched = runCatching {
                            withTimeoutOrNull(16_000L) {
                                val featured = repository.getExploreFeatured(forceRefresh = forceRefresh)
                                val primary = featured.getOrNull().orEmpty()
                                if (primary.isNotEmpty()) {
                                    primary
                                } else {
                                    errorMsg = featured.exceptionOrNull()?.localizedMessage
                                    val firstFallback = repository.searchYouTubeMusic(
                                        query = "trending hits",
                                        filter = SearchFilter.SONGS,
                                        saveHistory = false
                                    ).onFailure { errorMsg = it.localizedMessage }.getOrNull().orEmpty()
                                    if (firstFallback.isNotEmpty()) {
                                        firstFallback
                                    } else {
                                        repository.searchYouTubeMusic(
                                            query = "popular music",
                                            filter = SearchFilter.SONGS,
                                            saveHistory = false
                                        ).onFailure { errorMsg = it.localizedMessage }.getOrNull().orEmpty()
                                    }
                                }
                            }
                        }.onFailure { err ->
                            errorMsg = err.localizedMessage
                        }.getOrNull()

                        val freshTracks = fetched.orEmpty().take(12)
                        if (freshTracks.isNotEmpty()) {
                            runCatching { repository.cacheTracksMetadata(freshTracks) }
                        }
                        val resolvedTracks = if (freshTracks.isNotEmpty()) freshTracks else cachedYtTracks
                        val finalError = when {
                            resolvedTracks.isNotEmpty() -> null
                            fetched == null && errorMsg == null -> "YouTube Music took too long to respond. Tap Retry."
                            else -> errorMsg ?: "Could not load YouTube Music picks right now."
                        }
                        updateShelfProgressively(
                            PlatformShowcaseShelf(
                                platformId = "youtube_music",
                                platformName = "YouTube Music",
                                badgeLabel = "Native",
                                subtitle = if (freshTracks.isNotEmpty()) "Trending & curated picks" else "Saved YouTube highlights",
                                tracks = resolvedTracks,
                                isLoading = false,
                                errorMessage = finalError
                            )
                        )
                    }

                    // 2. Enabled .sflx extension shelves — isolated per-provider fetch + Room caching
                    enabledExtensions.forEachIndexed { idx, ext ->
                        launch(Dispatchers.IO) {
                            val seedQuery = distinctDiscoveryQueries[idx % distinctDiscoveryQueries.size]
                            val fallbackQuery = distinctDiscoveryQueries[(idx + 2) % distinctDiscoveryQueries.size]
                            val warmExt = cachedExtById[ext.id].orEmpty()
                            var errorMsg: String? = null
                            val fetched = runCatching {
                                withTimeoutOrNull(15_000L) {
                                    val featuredRes = repository.getExtensionFeatured(ext.id, forceRefresh = forceRefresh)
                                    val featuredTracks = featuredRes.getOrNull().orEmpty()
                                    if (featuredTracks.size >= 4) {
                                        featuredTracks
                                    } else {
                                        errorMsg = featuredRes.exceptionOrNull()?.localizedMessage
                                        val searchTracks = repository.searchExtensionCatalog(
                                            extensionId = ext.id,
                                            query = seedQuery,
                                            filter = SearchFilter.SONGS,
                                            saveHistory = false
                                        ).onFailure { errorMsg = it.localizedMessage }.getOrNull().orEmpty()
                                        val combined = (featuredTracks + searchTracks).distinctBy { it.id }
                                        if (combined.isNotEmpty()) {
                                            combined
                                        } else {
                                            repository.searchExtensionCatalog(
                                                extensionId = ext.id,
                                                query = fallbackQuery,
                                                filter = SearchFilter.SONGS,
                                                saveHistory = false
                                            ).onFailure { errorMsg = it.localizedMessage }.getOrNull().orEmpty()
                                        }
                                    }
                                }
                            }.onFailure { err ->
                                errorMsg = err.localizedMessage
                            }.getOrNull()

                            val freshTracks = fetched.orEmpty().take(12)
                            if (freshTracks.isNotEmpty()) {
                                runCatching { repository.cacheTracksMetadata(freshTracks) }
                            }
                            val resolvedTracks = if (freshTracks.isNotEmpty()) freshTracks else warmExt
                            val finalError = when {
                                resolvedTracks.isNotEmpty() -> null
                                fetched == null && errorMsg == null -> "${ext.name} timed out. Tap Retry."
                                else -> errorMsg ?: "No tracks returned from ${ext.name}."
                            }
                            updateShelfProgressively(
                                PlatformShowcaseShelf(
                                    platformId = ext.id,
                                    platformName = ext.name,
                                    badgeLabel = if (ext.manifest.isMetadataOnly) "ISRC" else "Direct",
                                    subtitle = if (freshTracks.isNotEmpty()) "Fresh picks from ${ext.name}" else "Saved highlights from ${ext.name}",
                                    tracks = resolvedTracks,
                                    isLoading = false,
                                    errorMessage = finalError
                                )
                            )
                        }
                    }
                }
            } finally {
                _mainHubUiState.update { state ->
                    state.copy(
                        shelves = state.shelves.map { if (it.isLoading) it.copy(isLoading = false) else it },
                        isRefreshing = false,
                        hasLoadedOnce = true
                    )
                }
            }
        }
    }

    fun ensureExploreFeaturedLoaded() {
        if (!hasLoadedExploreOnce) {
            hasLoadedExploreOnce = true
            loadExploreFeatured()
        }
    }

    fun loadExploreFeatured() {
        hasLoadedExploreOnce = true
        exploreFeaturedJob?.cancel()
        val activeSource = _exploreUiState.value.selectedSource
        exploreFeaturedJob = viewModelScope.launch {
            _exploreUiState.update { it.copy(isLoadingFeatured = true, errorMessage = null) }
            val result = when (activeSource) {
                ExploreSource.YouTubeMusic -> repository.getExploreFeatured()
                is ExploreSource.ExtensionProvider -> repository.getExtensionFeatured(activeSource.extensionId)
            }
            result
                .onSuccess { tracks ->
                    _exploreUiState.update {
                        it.copy(featuredTracks = tracks, isLoadingFeatured = false)
                    }
                }
                .onFailure { err ->
                    _exploreUiState.update {
                        it.copy(
                            featuredTracks = if (activeSource is ExploreSource.ExtensionProvider) emptyList() else it.featuredTracks,
                            isLoadingFeatured = false,
                            errorMessage = if (activeSource is ExploreSource.ExtensionProvider) err.localizedMessage else it.errorMessage
                        )
                    }
                }
        }
        if (activeSource is ExploreSource.YouTubeMusic) {
            val activeCookie = userSettings.value.ytMusicCookie
            if (!activeCookie.isNullOrBlank()) {
                loadAccountTracks(activeCookie)
            }
        }
    }

    private fun loadAccountTracks(cookieOverride: String? = userSettings.value.ytMusicCookie) {
        viewModelScope.launch {
            _exploreUiState.update { it.copy(isLoadingAccountTracks = true) }
            repository.getAccountPersonalizedTracks(cookieOverride)
                .onSuccess { tracks ->
                    _exploreUiState.update {
                        it.copy(accountTracks = tracks, isLoadingAccountTracks = false)
                    }
                }
                .onFailure {
                    _exploreUiState.update { it.copy(isLoadingAccountTracks = false) }
                }
        }
    }

    fun deleteSearchHistoryItem(query: String) {
        viewModelScope.launch { repository.deleteSearchHistoryItem(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }

    // Playback actions
    fun playTrackList(tracks: List<Track>, index: Int, allowAutoRadio: Boolean = true) {
        val autoRadio = allowAutoRadio && userSettings.value.autoRadioEnabled
        playbackController.playTracks(tracks, index, enableAutoRadio = autoRadio)
    }

    fun switchActiveStreamVariant(variantId: String) {
        playbackController.switchStreamVariant(variantId)
    }

    fun startRadioFromTrack(track: Track) {
        playbackController.startRadio(track)
    }

    fun playNext(track: Track) = playbackController.playNext(track)
    fun addToQueue(track: Track) = playbackController.addToQueue(track)
    fun addTracksToQueue(tracks: List<Track>) {
        tracks.forEach { playbackController.addToQueue(it) }
    }

    // Playlist CRUD
    fun createPlaylist(name: String, description: String = "", initialTracks: List<Track> = emptyList()) {
        viewModelScope.launch {
            repository.createPlaylist(name, description, initialTracks)
        }
    }

    fun renamePlaylist(playlistId: Long, name: String, description: String = "") {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, name, description)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, track)
        }
    }

    fun selectPlaylistPickerPlatform(platform: PlaylistPickerPlatform) {
        if (_playlistPickerUiState.value.selectedPlatform.id == platform.id &&
            _playlistPickerUiState.value.errorMessage == null &&
            (platform !is PlaylistPickerPlatform.YouTubeMusic && platform !is PlaylistPickerPlatform.Extension ||
                _playlistPickerUiState.value.remoteTracks.isNotEmpty() ||
                _playlistPickerUiState.value.isLoading)
        ) {
            return
        }
        pickerSearchJob?.cancel()
        _playlistPickerUiState.update {
            it.copy(
                selectedPlatform = platform,
                isLoading = false,
                remoteTracks = emptyList(),
                errorMessage = null
            )
        }
        when (platform) {
            PlaylistPickerPlatform.YouTubeMusic,
            is PlaylistPickerPlatform.Extension -> {
                val q = _playlistPickerUiState.value.query.trim()
                if (q.isNotBlank()) {
                    submitPlaylistPickerSearch(q)
                } else {
                    loadPlaylistPickerFeatured(platform)
                }
            }
            else -> Unit
        }
    }

    fun onPlaylistPickerQueryChanged(newQuery: String) {
        _playlistPickerUiState.update { it.copy(query = newQuery, errorMessage = null) }
        val platform = _playlistPickerUiState.value.selectedPlatform
        if (platform != PlaylistPickerPlatform.YouTubeMusic && platform !is PlaylistPickerPlatform.Extension) {
            return
        }
        pickerSearchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            loadPlaylistPickerFeatured(platform)
        } else if (trimmed.length >= 2) {
            pickerSearchJob = viewModelScope.launch {
                delay(380L)
                executePlaylistPickerRemoteSearch(platform, trimmed)
            }
        }
    }

    fun submitPlaylistPickerSearch(queryOverride: String? = null) {
        val query = (queryOverride ?: _playlistPickerUiState.value.query).trim()
        val platform = _playlistPickerUiState.value.selectedPlatform
        if (platform != PlaylistPickerPlatform.YouTubeMusic && platform !is PlaylistPickerPlatform.Extension) {
            return
        }
        pickerSearchJob?.cancel()
        if (query.isBlank()) {
            loadPlaylistPickerFeatured(platform)
            return
        }
        _playlistPickerUiState.update { it.copy(query = query, errorMessage = null) }
        pickerSearchJob = viewModelScope.launch {
            executePlaylistPickerRemoteSearch(platform, query)
        }
    }

    private fun loadPlaylistPickerFeatured(platform: PlaylistPickerPlatform) {
        pickerSearchJob?.cancel()
        pickerSearchJob = viewModelScope.launch {
            _playlistPickerUiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = when (platform) {
                PlaylistPickerPlatform.YouTubeMusic -> repository.getExploreFeatured()
                is PlaylistPickerPlatform.Extension -> repository.getExtensionFeatured(platform.extensionId)
                else -> Result.success(emptyList())
            }
            result.onSuccess { tracks ->
                _playlistPickerUiState.update {
                    if (it.selectedPlatform.id == platform.id) {
                        it.copy(remoteTracks = tracks, isLoading = false, errorMessage = null)
                    } else it
                }
            }.onFailure { err ->
                _playlistPickerUiState.update {
                    if (it.selectedPlatform.id == platform.id) {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Failed to load ${platform.displayName}"
                        )
                    } else it
                }
            }
        }
    }

    private suspend fun executePlaylistPickerRemoteSearch(
        platform: PlaylistPickerPlatform,
        query: String
    ) {
        _playlistPickerUiState.update { it.copy(isLoading = true, errorMessage = null) }
        val result = when (platform) {
            PlaylistPickerPlatform.YouTubeMusic -> repository.searchYouTubeMusic(query, SearchFilter.SONGS)
            is PlaylistPickerPlatform.Extension ->
                repository.searchExtensionCatalog(platform.extensionId, query, SearchFilter.SONGS)
            else -> Result.success(emptyList())
        }
        result.onSuccess { tracks ->
            _playlistPickerUiState.update {
                if (it.selectedPlatform.id == platform.id) {
                    it.copy(
                        remoteTracks = tracks,
                        isLoading = false,
                        errorMessage = null
                    )
                } else it
            }
        }.onFailure { err ->
            _playlistPickerUiState.update {
                if (it.selectedPlatform.id == platform.id) {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "${platform.displayName} search failed"
                    )
                } else it
            }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun moveTrackInPlaylist(playlistId: Long, tracks: List<Track>, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            repository.moveTrackInPlaylist(playlistId, tracks, fromIndex, toIndex)
        }
    }

    fun reorderPlaylistTrackIds(playlistId: Long, orderedTrackIds: List<String>) {
        viewModelScope.launch {
            repository.reorderPlaylistTrackIds(playlistId, orderedTrackIds)
        }
    }

    fun saveCurrentQueueAsPlaylist(name: String) {
        val queueTracks = playbackState.value.queue
        if (queueTracks.isEmpty()) return
        viewModelScope.launch {
            repository.createPlaylist(
                name = name,
                description = "Saved hybrid queue (${queueTracks.size} tracks)",
                initialTracks = queueTracks
            )
        }
    }

    fun retryStream(forceAlternateFormat: Boolean = false) {
        playbackController.retryCurrentTrack(forceAlternateFormat)
    }

    fun retryStreamWithHls() {
        playbackController.retryCurrentWithHls()
    }

    // Equalizer & Audio Settings
    fun setEqEnabled(enabled: Boolean) = audioEffectsManager.setEnabled(enabled)
    fun applyEqPreset(preset: EqPreset) = audioEffectsManager.applyPreset(preset)
    fun setEqBandLevel(index: Int, level: Float) = audioEffectsManager.setBandLevel(index, level)
    fun setBassBoost(strength: Int) = audioEffectsManager.setBassBoost(strength)
    fun setAutoRadioSetting(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoRadioEnabled(enabled) }
        playbackController.setAutoRadioEnabled(enabled)
    }
    fun setPreferOpusSetting(preferOpus: Boolean) {
        viewModelScope.launch { repository.setPreferOpus(preferOpus) }
    }
    fun setAutoSkipBrokenTracks(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSkipBrokenTracks(enabled) }
    }
    fun setPreferredStreamQuality(quality: PreferredStreamQuality) {
        viewModelScope.launch { repository.setPreferredStreamQuality(quality) }
    }
    fun setDirectFloatPcmBypassEq(enabled: Boolean) {
        viewModelScope.launch { repository.setDirectFloatPcmBypassEq(enabled) }
    }
    fun setCrossfadeDurationSeconds(seconds: Int) {
        viewModelScope.launch { repository.setCrossfadeDurationSeconds(seconds) }
    }
    fun clearStreamCache() {
        playbackController.clearStreamCache()
    }

    // Synchronized LRC Lyrics
    private fun fetchLyricsForTrack(track: Track, forceRefresh: Boolean) {
        lyricsFetchJob?.cancel()
        _lyricsUiState.value = LyricsUiState(
            trackId = track.id,
            isLoading = true,
            document = null,
            syncOffsetMs = 0L,
            errorMessage = null
        )
        lyricsFetchJob = viewModelScope.launch {
            repository.loadLyricsForTrack(track, forceRefresh = forceRefresh)
                .onSuccess { doc ->
                    if (_lyricsUiState.value.trackId == track.id) {
                        _lyricsUiState.value = LyricsUiState(
                            trackId = track.id,
                            isLoading = false,
                            document = doc,
                            syncOffsetMs = 0L,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    if (_lyricsUiState.value.trackId == track.id) {
                        _lyricsUiState.value = LyricsUiState(
                            trackId = track.id,
                            isLoading = false,
                            document = null,
                            syncOffsetMs = 0L,
                            errorMessage = err.localizedMessage ?: "No synced lyrics found"
                        )
                    }
                }
        }
    }

    fun refreshCurrentTrackLyrics() {
        val current = playbackState.value.currentTrack ?: return
        fetchLyricsForTrack(current, forceRefresh = true)
    }

    fun importLrcForCurrentTrack(uri: Uri) {
        val current = playbackState.value.currentTrack ?: return
        lyricsFetchJob?.cancel()
        _lyricsUiState.update { it.copy(trackId = current.id, isLoading = true, errorMessage = null) }
        lyricsFetchJob = viewModelScope.launch {
            repository.importLrcForTrack(current, uri)
                .onSuccess { doc ->
                    _lyricsUiState.value = LyricsUiState(
                        trackId = current.id,
                        isLoading = false,
                        document = doc,
                        syncOffsetMs = 0L,
                        errorMessage = null
                    )
                }
                .onFailure { err ->
                    _lyricsUiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Failed to import .lrc file"
                        )
                    }
                }
        }
    }

    fun nudgeLyricsSyncOffset(deltaMs: Long) {
        _lyricsUiState.update { state ->
            state.copy(syncOffsetMs = (state.syncOffsetMs + deltaMs).coerceIn(-15_000L, 15_000L))
        }
    }

    // Theme & Appearance Customization
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setThemeAccent(accent: ThemeAccent) {
        viewModelScope.launch { repository.setThemeAccent(accent) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setUseDynamicColor(enabled) }
    }

    fun setCornerStyle(style: ThemeCornerStyle) {
        viewModelScope.launch { repository.setCornerStyle(style) }
    }

    fun setPlayerBackdropStyle(style: PlayerBackdropStyle) {
        viewModelScope.launch { repository.setPlayerBackdropStyle(style) }
    }

    fun setGlassmorphismEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setGlassmorphismEnabled(enabled) }
    }

    private val _accountStatusMessage = MutableStateFlow<String?>(null)
    val accountStatusMessage: StateFlow<String?> = _accountStatusMessage.asStateFlow()

    fun clearAccountStatus() {
        _accountStatusMessage.value = null
    }

    fun selectDeviceGoogleAccount(email: String) {
        viewModelScope.launch {
            repository.setSelectedGoogleEmail(email)
            _accountStatusMessage.value = "Selected phone account: $email"
        }
    }

    fun saveYouTubeAccountCookie(
        cookie: String,
        preferredEmail: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _accountStatusMessage.value = "Verifying YouTube Music session…"
            val effectiveEmail = preferredEmail ?: userSettings.value.ytSelectedEmail
            repository.saveYouTubeAccount(cookie, effectiveEmail)
                .onSuccess { label ->
                    _accountStatusMessage.value = "Signed in as $label"
                    loadExploreFeatured()
                    onSuccess()
                }
                .onFailure { err ->
                    _accountStatusMessage.value = err.localizedMessage ?: "Invalid session cookie"
                }
        }
    }

    fun signOutYouTubeAccount() {
        viewModelScope.launch {
            repository.clearYouTubeAccount()
            _accountStatusMessage.value = "Signed out of YouTube Music"
            loadExploreFeatured()
        }
    }

    // Extension Hub Management
    fun addAndSyncRegistry(url: String) {
        viewModelScope.launch {
            _extensionUiState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = null) }
            repository.addAndSyncRegistry(url)
                .onSuccess { info ->
                    _extensionUiState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = "Synced ${info.entries.size} extensions from ${info.name}"
                        )
                    }
                }
                .onFailure { err ->
                    _extensionUiState.update {
                        it.copy(isSyncing = false, errorMessage = err.localizedMessage ?: "Failed to sync registry")
                    }
                }
        }
    }

    fun syncAllRegistries() {
        viewModelScope.launch {
            _extensionUiState.update { it.copy(isSyncing = true, errorMessage = null) }
            repository.syncAllRegistries()
                .onSuccess { count ->
                    _extensionUiState.update {
                        it.copy(isSyncing = false, statusMessage = "Refreshed $count registry feed(s)")
                    }
                }
                .onFailure { err ->
                    _extensionUiState.update {
                        it.copy(isSyncing = false, errorMessage = err.localizedMessage ?: "Refresh failed")
                    }
                }
        }
    }

    fun removeRegistry(url: String) {
        viewModelScope.launch { repository.removeRegistry(url) }
    }

    fun installRegistryExtension(entry: RegistryExtensionEntry, registryUrl: String) {
        viewModelScope.launch {
            _extensionUiState.update { it.copy(installingId = entry.id, errorMessage = null, statusMessage = null) }
            repository.installExtensionFromRegistry(entry, registryUrl)
                .onSuccess { installed ->
                    _extensionUiState.update {
                        it.copy(
                            installingId = null,
                            statusMessage = "Installed ${installed.name} v${installed.version}"
                        )
                    }
                }
                .onFailure { err ->
                    _extensionUiState.update {
                        it.copy(
                            installingId = null,
                            errorMessage = err.localizedMessage ?: "Failed to install ${entry.name}"
                        )
                    }
                }
        }
    }

    fun installLocalExtensionUri(uri: Uri) {
        viewModelScope.launch {
            _extensionUiState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = null) }
            repository.installExtensionFromLocalUri(uri)
                .onSuccess { installed ->
                    _extensionUiState.update {
                        it.copy(isSyncing = false, statusMessage = "Imported ${installed.name} v${installed.version}")
                    }
                }
                .onFailure { err ->
                    _extensionUiState.update {
                        it.copy(isSyncing = false, errorMessage = err.localizedMessage ?: "Invalid .sflx archive")
                    }
                }
        }
    }

    fun setExtensionEnabled(extensionId: String, enabled: Boolean) {
        viewModelScope.launch { repository.setExtensionEnabled(extensionId, enabled) }
    }

    fun uninstallExtension(extensionId: String) {
        viewModelScope.launch {
            repository.uninstallExtension(extensionId)
            _extensionUiState.update { it.copy(statusMessage = "Removed extension") }
        }
    }

    fun getExtensionSettings(extensionId: String): Map<String, String> =
        repository.getExtensionSettings(extensionId)

    fun saveExtensionSetting(extensionId: String, key: String, value: String, isSecret: Boolean) {
        repository.saveExtensionSetting(extensionId, key, value, isSecret)
        _extensionUiState.update { it.copy(statusMessage = "Saved extension settings") }
    }

    fun clearExtensionUiMessages() {
        _extensionUiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    class Factory(
        private val repository: MusicRepository,
        private val playbackController: PlaybackController,
        private val audioEffectsManager: AudioEffectsManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SonoraViewModel(repository, playbackController, audioEffectsManager) as T
        }
    }
}
