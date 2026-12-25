package com.example.planarm.ui.main

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.SubscribedArtistEntity
import com.example.planarm.data.auth.GoogleAuthManager
import com.example.planarm.data.cloud.CloudSyncManager
import com.example.planarm.data.download.DownloadManager
import com.example.planarm.data.preferences.AppPreferences
import com.example.planarm.data.model.ArtistDetail
import com.example.planarm.data.model.PlaylistDetail
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.data.model.isAlbumPlaylistUrl
import com.example.planarm.data.lyrics.LyricsRepository
import com.example.planarm.data.repository.LibraryRepository
import com.example.planarm.data.repository.MusicRepository
import com.example.planarm.data.repository.RelatedSongsRepository
import com.example.planarm.data.spotify.SpotifyImporter
import com.example.planarm.data.spotify.SpotifyPlaylistSource
import com.example.planarm.recommendation.RecommendationEngine
import com.example.planarm.recommendation.TasteProfile
import com.example.planarm.player.MusicPlayerManager
import com.example.planarm.player.QueueAddResult
import com.example.planarm.player.PlaybackState
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.theme.CoverAmber
import com.example.planarm.ui.theme.CoverBlue
import com.example.planarm.ui.theme.CoverBrown
import com.example.planarm.ui.theme.CoverGreen
import com.example.planarm.ui.theme.CoverPurple
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.Calendar
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val playerManager: MusicPlayerManager,
    libraryRepository: LibraryRepository,
    downloadManager: DownloadManager,
    relatedSongsRepository: RelatedSongsRepository,
    appPreferences: AppPreferences,
    googleAuthManager: GoogleAuthManager,
    cloudSyncManager: CloudSyncManager,
    spotifySource: SpotifyPlaylistSource,
    lyricsRepository: LyricsRepository
) : ViewModel() {

    /** Status sinkronisasi ke Firestore (aktif / pesan kesalahan). */
    val syncStatus: StateFlow<CloudSyncManager.Status> = cloudSyncManager.status

    /** Akun Google, profil, dan pengaturan aplikasi. */
    val account = AccountController(appPreferences, googleAuthManager, viewModelScope)

    /** Daftar putar buatan pengguna, album tersimpan, unduhan, dan lagu yang baru ditambahkan. */
    val library = LibraryController(
        repository = libraryRepository,
        likedSongEntities = repository.getLikedSongs(),
        downloadManager = downloadManager,
        scope = viewModelScope
    )

    /**
     * Impor playlist Spotify. Pencarian memakai [repository] (searchMusic) dan penyimpanan memakai
     * [libraryRepository], yaitu fungsi yang sama dengan yang dipakai layar Cari dan Koleksi.
     */
    val spotifyImport = SpotifyImportController(
        importer = SpotifyImporter(
            source = spotifySource,
            searchSongs = { query -> repository.searchMusic(query) },
            createPlaylist = { name -> libraryRepository.createPlaylist(name) },
            addSong = { playlistId, song -> libraryRepository.addSongToPlaylist(playlistId, song) }
        ),
        scope = viewModelScope
    )

    /** Lirik dari subtitle YouTube untuk lagu yang sedang diputar. */
    val lyrics = LyricsController(lyricsRepository, viewModelScope)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var artistLoadJob: Job? = null
    private var playlistLoadJob: Job? = null
    private var localPlaylistJob: Job? = null
    private var recommendationJob: Job? = null
    private var tasteProfile: TasteProfile? = null
    private val recommendationEngine = RecommendationEngine(relatedSongsRepository, repository)
    private val playlistPageMutex = Mutex()
    private val likedSongFlows = mutableMapOf<String, StateFlow<Boolean>>()
    private val subscribedArtistFlows = mutableMapOf<String, StateFlow<Boolean>>()

    val playbackState: StateFlow<PlaybackState> = playerManager.playbackState

    val subscribedArtists: StateFlow<List<SubscribedArtistEntity>> =
        repository.getSubscribedArtists()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playHistory: StateFlow<List<DummySong>> = repository.getPlayHistory().map { entities ->
        if (entities.isEmpty()) {
            DummyData.recentlyPlayed
        } else {
            entities.map { entity ->
                DummySong(
                    id = entity.id,
                    title = entity.title,
                    artist = entity.artist,
                    duration = entity.duration,
                    coverColor = CoverBlue,
                    thumbUrl = entity.thumbUrl.ifBlank { null },
                    uploaderUrl = entity.uploaderUrl,
                    serviceId = entity.serviceId
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DummyData.recentlyPlayed)

    val likedSongs: StateFlow<List<DummySong>> = repository.getLikedSongs().map { entities ->
        entities.map { entity ->
            DummySong(
                id = entity.id,
                title = entity.title,
                artist = entity.artist,
                duration = entity.duration,
                coverColor = CoverGreen,
                thumbUrl = entity.thumbUrl.ifBlank { null },
                uploaderUrl = entity.uploaderUrl,
                serviceId = entity.serviceId
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSearches: StateFlow<List<String>> = repository.getRecentSearches().map { entities ->
        if (entities.isEmpty()) {
            DummyData.recentSearches
        } else {
            entities.map { it.query }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DummyData.recentSearches)

    init {
        loadCategoryRecommendations("Semua")

        // Rekomendasi mengikuti selera: dihitung ulang setiap lagu disukai / artis dilanggan berubah.
        viewModelScope.launch {
            combine(
                repository.getLikedSongs().map { list -> list.map { it.id } },
                repository.getSubscribedArtists().map { list -> list.map { it.name } }
            ) { likedIds, artistNames -> likedIds to artistNames }
                .distinctUntilChanged()
                .debounce(1500)
                .collect { refreshRecommendations() }
        }
        viewModelScope.launch {
            _uiState
                .map { it.searchQuery.trim() }
                .distinctUntilChanged()
                .debounce(400)
                .collect { query ->
                    if (query.isNotEmpty()) {
                        performSearch(query)
                    } else {
                        searchJob?.cancel()
                        _uiState.update {
                            it.copy(
                                searchResults = emptyList(),
                                isSearching = false,
                                searchError = null
                            )
                        }
                    }
                }
        }
    }

    fun getGreeting(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..18 -> "Selamat sore"
            else -> "Selamat malam"
        }
    }

    fun getFilteredRecommendations(category: String): List<DummySong> {
        val state = _uiState.value
        if (category == "Semua" && state.personalizedRecommendations.isNotEmpty()) {
            return state.personalizedRecommendations
        }
        val fetched = state.categoryRecommendations[category]
        if (!fetched.isNullOrEmpty()) {
            // Urutkan sesuai selera (stabil: yang cocok bahasanya naik ke atas)
            val profile = tasteProfile
            return if (profile != null) fetched.sortedByDescending { profile.score(it) } else fetched
        }
        val allRecommendations = listOf(
            DummySong("4", "Judul Lagu 1", "Nama Artis", "3:42", CoverPurple),
            DummySong("5", "Chill Beats", "Lo-Fi Lounge", "3:15", CoverGreen),
            DummySong("6", "Focus Deep", "BrainWave", "4:10", CoverAmber),
            DummySong("7", "Run Workout", "Energy Beats", "2:50", CoverBrown)
        )
        return when (category) {
            "Santai" -> allRecommendations.filter { it.title.contains("Chill") || it.artist.contains("Lo-Fi") }
            "Fokus" -> allRecommendations.filter { it.title.contains("Focus") || it.artist.contains("BrainWave") }
            "Olahraga" -> allRecommendations.filter { it.title.contains("Run") || it.artist.contains("Energy") }
            else -> allRecommendations
        }
    }

    fun onCategorySelected(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
        loadCategoryRecommendations(category)
    }

    fun loadCategoryRecommendations(category: String) {
        if (_uiState.value.categoryRecommendations.containsKey(category)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCategory = true) }
            repository.getCategoryRecommendations(category, tasteProfile?.languageHint)
                .onSuccess { songs ->
                    _uiState.update { state ->
                        val updated = state.categoryRecommendations.toMutableMap()
                        updated[category] = songs
                        state.copy(
                            categoryRecommendations = updated,
                            isLoadingCategory = false
                        )
                    }
                }
                .onFailure {
                    _uiState.update { state -> state.copy(isLoadingCategory = false) }
                }
        }
    }

    /**
     * Menghitung ulang rekomendasi dari lagu yang disukai, riwayat putar, dan artis yang
     * dilanggan. Dipanggil otomatis saat selera berubah, dan manual lewat tombol "Segarkan".
     */
    fun refreshRecommendations() {
        recommendationJob?.cancel()
        recommendationJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPersonalized = true) }

            val liked = repository.getLikedSongs().first().map { it.toDummySong(CoverGreen) }
            val history = repository.getPlayHistory().first().map { it.toDummySong(CoverBlue) }
            val subscribed = repository.getSubscribedArtists().first().map { it.name }

            val result = try {
                recommendationEngine.recommend(liked, history, subscribed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }

            val previousHint = tasteProfile?.languageHint
            tasteProfile = result?.profile
            val hintChanged = previousHint != result?.profile?.languageHint

            _uiState.update { state ->
                state.copy(
                    personalizedRecommendations = result?.songs.orEmpty(),
                    personalizedLabel = result?.let { recommendationLabel(it.profile, liked.isNotEmpty()) },
                    isLoadingPersonalized = false,
                    // Bahasa selera berubah -> kategori lain harus dicari ulang dengan bahasa baru
                    categoryRecommendations = if (hintChanged) {
                        state.categoryRecommendations.filterKeys { it == "Semua" }
                    } else {
                        state.categoryRecommendations
                    }
                )
            }
            val selected = _uiState.value.selectedCategory
            if (hintChanged && selected != "Semua") loadCategoryRecommendations(selected)
        }
    }

    private fun recommendationLabel(profile: TasteProfile, fromLikes: Boolean): String {
        val base = if (fromLikes) {
            "Disesuaikan dengan lagu yang kamu sukai"
        } else {
            "Berdasarkan lagu yang sering kamu putar"
        }
        val language = profile.dominantScript?.label
        return if (language != null) "$base · lagu $language" else base
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update {
            if (query.isBlank()) {
                searchJob?.cancel()
                it.copy(
                    searchQuery = query,
                    searchResults = emptyList(),
                    isSearching = false,
                    searchError = null
                )
            } else {
                it.copy(searchQuery = query)
            }
        }
    }

    fun performSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, searchError = null) }
            repository.addRecentSearch(trimmed)
            repository.searchContent(trimmed)
                .onSuccess { items ->
                    _uiState.update {
                        it.copy(
                            searchResults = items,
                            isSearching = false
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchError = error.localizedMessage ?: "Terjadi kesalahan"
                        )
                    }
                }
        }
    }

    fun onArtistClick(artistName: String) {
        openArtistChannel(artistName)
    }

    fun openArtistChannel(artistName: String, avatarUrl: String? = null, subscriberText: String? = null) {
        val initialDetail = ArtistDetail(
            name = artistName,
            avatarUrl = avatarUrl,
            subscriberCountText = subscriberText ?: "Artis Official Channel",
            isLoading = true
        )
        _uiState.update {
            it.copy(
                selectedArtistDetail = initialDetail,
                isArtistScreenOpen = true
            )
        }
        viewModelScope.launch {
            repository.getArtistChannelData(artistName)
                .onSuccess { data ->
                    _uiState.update { state ->
                        val current = state.selectedArtistDetail
                        state.copy(
                            selectedArtistDetail = current?.copy(
                                avatarUrl = current.avatarUrl ?: data.avatarUrl,
                                subscriberCountText = if (current.subscriberCountText.isNullOrBlank() || current.subscriberCountText == "Artis Official Channel") {
                                    data.subscriberCountText ?: current.subscriberCountText
                                } else {
                                    current.subscriberCountText
                                },
                                songs = data.songs,
                                isLoading = false
                            )
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            selectedArtistDetail = state.selectedArtistDetail?.copy(
                                isLoading = false,
                                error = error.localizedMessage ?: "Gagal memuat profil artis"
                            )
                        )
                    }
                }
        }
    }

    fun openArtistProfile(
        serviceId: Int,
        channelUrl: String,
        artistName: String = "",
        avatarUrl: String? = null,
        subscriberText: String? = null
    ) {
        if (channelUrl.isBlank() && artistName.isBlank()) return
        if (channelUrl.isBlank()) {
            openArtistChannel(artistName, avatarUrl, subscriberText)
            return
        }

        val initialDetail = ArtistDetail(
            id = channelUrl,
            serviceId = serviceId,
            channelUrl = channelUrl,
            name = artistName.ifBlank { "Memuat artis..." },
            avatarUrl = avatarUrl,
            subscriberCountText = subscriberText,
            isLoading = true,
            error = null
        )
        _uiState.update {
            it.copy(
                selectedArtistDetail = initialDetail,
                isArtistScreenOpen = true
            )
        }

        artistLoadJob?.cancel()
        artistLoadJob = viewModelScope.launch {
            repository.getArtistChannelByUrl(serviceId, channelUrl)
                .onSuccess { data ->
                    _uiState.update { state ->
                        val current = state.selectedArtistDetail
                        state.copy(
                            selectedArtistDetail = current?.copy(
                                id = data.channelUrl ?: channelUrl,
                                channelUrl = data.channelUrl ?: channelUrl,
                                name = data.name?.takeIf { it.isNotBlank() } ?: current.name,
                                avatarUrl = data.avatarUrl ?: current.avatarUrl,
                                bannerUrl = data.bannerUrl ?: data.avatarUrl ?: current.avatarUrl,
                                subscriberCountText = data.subscriberCountText ?: current.subscriberCountText,
                                description = data.description,
                                songs = data.songs,
                                albums = data.albums,
                                isLoading = false,
                                error = null
                            )
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            selectedArtistDetail = state.selectedArtistDetail?.copy(
                                isLoading = false,
                                error = error.localizedMessage ?: "Gagal memuat profil artis"
                            )
                        )
                    }
                }
        }
    }

    fun retryArtistProfile() {
        val current = _uiState.value.selectedArtistDetail ?: return
        openArtistProfile(
            serviceId = current.serviceId,
            channelUrl = current.channelUrl,
            artistName = current.name,
            avatarUrl = current.avatarUrl,
            subscriberText = current.subscriberCountText
        )
    }

    fun isArtistSubscribed(channelUrl: String): StateFlow<Boolean> {
        return subscribedArtistFlows.getOrPut(channelUrl) {
            repository.isArtistSubscribed(channelUrl)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
        }
    }

    fun toggleSubscribeArtist(artist: ArtistDetail) {
        val key = artist.channelUrl.ifBlank { artist.id }
        if (key.isBlank()) return
        viewModelScope.launch {
            repository.toggleSubscribeArtist(
                channelUrl = key,
                serviceId = artist.serviceId,
                name = artist.name,
                avatarUrl = artist.avatarUrl,
                subscriberCountText = artist.subscriberCountText
            )
        }
    }

    fun closeArtistChannel() {
        _uiState.update { it.copy(isArtistScreenOpen = false) }
    }

    // ---------------------------------------------------------------------------------
    // Album / Daftar putar (meniru cara kerja playlist YouTube lewat NewPipeExtractor)
    // ---------------------------------------------------------------------------------

    /**
     * Membuka halaman album/daftar putar. Header langsung tampil dari data hasil pencarian
     * atau tab album artis, lalu daftar lagunya dimuat dari YouTube.
     */
    fun openPlaylist(playlist: SearchResultItem.Playlist, serviceId: Int = 0) {
        val initial = PlaylistDetail(
            url = playlist.playlistUrl,
            serviceId = serviceId,
            title = playlist.title,
            uploaderName = playlist.uploaderName,
            thumbnailUrl = playlist.thumbnailUrl,
            isAlbum = isAlbumPlaylistUrl(playlist.playlistUrl),
            isLoading = true
        )
        localPlaylistJob?.cancel()
        _uiState.update { it.copy(selectedPlaylistDetail = initial) }
        loadPlaylist(initial.url, initial.serviceId)
    }

    /** Membuka daftar putar buatan pengguna; isinya otomatis ikut berubah saat diedit. */
    fun openLocalPlaylist(id: Long) {
        playlistLoadJob?.cancel()
        localPlaylistJob?.cancel()
        _uiState.update {
            it.copy(
                selectedPlaylistDetail = PlaylistDetail(
                    url = LibraryController.localPlaylistUrl(id),
                    localPlaylistId = id,
                    isLoading = true
                )
            )
        }
        localPlaylistJob = viewModelScope.launch {
            library.localPlaylistDetail(id).collect { detail ->
                if (detail == null) return@collect
                _uiState.update { state ->
                    val current = state.selectedPlaylistDetail
                    if (current?.localPlaylistId == id) {
                        state.copy(
                            selectedPlaylistDetail = detail.copy(
                                isPreparingPlayback = current.isPreparingPlayback
                            )
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun loadPlaylist(url: String, serviceId: Int) {
        playlistLoadJob?.cancel()
        playlistLoadJob = viewModelScope.launch {
            repository.getPlaylistDetail(serviceId, url)
                .onSuccess { data ->
                    _uiState.update { state ->
                        val current = state.selectedPlaylistDetail
                        if (current == null || current.url != url) {
                            state
                        } else {
                            state.copy(
                                selectedPlaylistDetail = current.copy(
                                    title = data.title.ifBlank { current.title },
                                    uploaderName = data.uploaderName ?: current.uploaderName,
                                    uploaderUrl = data.uploaderUrl,
                                    thumbnailUrl = data.thumbnailUrl ?: current.thumbnailUrl,
                                    description = data.description,
                                    totalSongs = data.totalSongs,
                                    isAlbum = current.isAlbum || data.isAlbum,
                                    songs = data.songs,
                                    nextPage = data.nextPage,
                                    isLoading = false,
                                    error = null
                                )
                            )
                        }
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        val current = state.selectedPlaylistDetail
                        if (current == null || current.url != url) {
                            state
                        } else {
                            state.copy(
                                selectedPlaylistDetail = current.copy(
                                    isLoading = false,
                                    error = playlistErrorMessage(error)
                                )
                            )
                        }
                    }
                }
        }
    }

    fun retryPlaylist() {
        val current = _uiState.value.selectedPlaylistDetail ?: return
        _uiState.update {
            it.copy(selectedPlaylistDetail = current.copy(isLoading = true, error = null))
        }
        loadPlaylist(current.url, current.serviceId)
    }

    fun closePlaylist() {
        playlistLoadJob?.cancel()
        localPlaylistJob?.cancel()
        _uiState.update { it.copy(selectedPlaylistDetail = null) }
    }

    /** Memuat halaman lagu berikutnya (infinite scroll seperti di YouTube). */
    fun loadMorePlaylistSongs() {
        viewModelScope.launch { fetchNextPlaylistPage() }
    }

    /**
     * Mengambil satu halaman lanjutan dan menempelkannya ke daftar. Diserialkan dengan mutex
     * supaya scroll dan tombol Putar/Acak tidak mengambil halaman yang sama dua kali.
     * Mengembalikan true kalau sebuah halaman berhasil ditambahkan.
     */
    private suspend fun fetchNextPlaylistPage(): Boolean = playlistPageMutex.withLock {
        val current = _uiState.value.selectedPlaylistDetail ?: return@withLock false
        val page = current.nextPage ?: return@withLock false
        val url = current.url

        _uiState.update { state ->
            val d = state.selectedPlaylistDetail
            if (d == null || d.url != url) {
                state
            } else {
                state.copy(selectedPlaylistDetail = d.copy(isLoadingMore = true, loadMoreError = null))
            }
        }

        var appended = false
        repository.getMorePlaylistSongs(
            serviceId = current.serviceId,
            playlistUrl = url,
            page = page,
            fallbackArtist = current.uploaderName
        )
            .onSuccess { more ->
                appended = true
                _uiState.update { state ->
                    val d = state.selectedPlaylistDetail
                    if (d == null || d.url != url) {
                        state
                    } else {
                        state.copy(
                            selectedPlaylistDetail = d.copy(
                                songs = d.songs + more.songs,
                                nextPage = more.nextPage,
                                isLoadingMore = false
                            )
                        )
                    }
                }
            }
            .onFailure { error ->
                _uiState.update { state ->
                    val d = state.selectedPlaylistDetail
                    if (d == null || d.url != url) {
                        state
                    } else {
                        state.copy(
                            selectedPlaylistDetail = d.copy(
                                isLoadingMore = false,
                                loadMoreError = playlistErrorMessage(error)
                            )
                        )
                    }
                }
            }
        appended
    }

    /**
     * Tombol Putar / Acak. Seperti di YouTube, yang diputar atau diacak adalah seluruh daftar,
     * jadi sisa halaman dimuat dulu (dibatasi [MAX_PLAYLIST_QUEUE] lagu).
     */
    fun playPlaylist(shuffle: Boolean) {
        val start = _uiState.value.selectedPlaylistDetail ?: return
        if (start.songs.isEmpty() || start.isPreparingPlayback) return

        viewModelScope.launch {
            setPlaylistPreparing(start.url, true)
            try {
                loadAllPlaylistSongs(start.url)
                val latest = _uiState.value.selectedPlaylistDetail
                    ?.takeIf { it.url == start.url }
                    ?: return@launch
                val unique = latest.songs.distinctBy { it.id }
                val queue = if (shuffle) unique.shuffled() else unique
                if (queue.isNotEmpty()) {
                    playSong(queue.first(), queue)
                }
            } finally {
                setPlaylistPreparing(start.url, false)
            }
        }
    }

    /** Memuat sisa halaman daftar putar (dibatasi [MAX_PLAYLIST_QUEUE] lagu). */
    private suspend fun loadAllPlaylistSongs(url: String) {
        while (true) {
            val d = _uiState.value.selectedPlaylistDetail
            if (d == null || d.url != url || !d.hasMore || d.songs.size >= MAX_PLAYLIST_QUEUE) break
            if (!fetchNextPlaylistPage()) break
        }
    }

    /** Simpan / hapus album atau daftar putar yang sedang dibuka dari koleksi. */
    fun toggleSaveCurrentPlaylist() {
        _uiState.value.selectedPlaylistDetail?.let { library.toggleSavePlaylist(it) }
    }

    /** Unduh semua lagu di album/daftar putar yang sedang dibuka. */
    fun downloadCurrentPlaylist() {
        val start = _uiState.value.selectedPlaylistDetail ?: return
        viewModelScope.launch {
            setPlaylistPreparing(start.url, true)
            try {
                loadAllPlaylistSongs(start.url)
                val latest = _uiState.value.selectedPlaylistDetail
                    ?.takeIf { it.url == start.url }
                    ?: return@launch
                library.downloadAll(latest.songs.distinctBy { it.id })
            } finally {
                setPlaylistPreparing(start.url, false)
            }
        }
    }

    /** Berhenti berlangganan artis dari tab Koleksi. */
    fun unsubscribeArtist(artist: SubscribedArtistEntity) {
        viewModelScope.launch {
            repository.toggleSubscribeArtist(
                channelUrl = artist.channelUrl,
                serviceId = artist.serviceId,
                name = artist.name,
                avatarUrl = artist.avatarUrl,
                subscriberCountText = artist.subscriberCountText
            )
        }
    }

    /** Ketuk satu lagu: putar dari lagu itu dengan antrean berisi seluruh lagu yang termuat. */
    fun playPlaylistSong(song: DummySong) {
        val detail = _uiState.value.selectedPlaylistDetail ?: return
        playSong(song, detail.songs.distinctBy { it.id })
    }

    private fun setPlaylistPreparing(url: String, preparing: Boolean) {
        _uiState.update { state ->
            val d = state.selectedPlaylistDetail
            if (d == null || d.url != url) {
                state
            } else {
                state.copy(selectedPlaylistDetail = d.copy(isPreparingPlayback = preparing))
            }
        }
    }

    private fun playlistErrorMessage(error: Throwable): String = when (error) {
        is IOException -> "Tidak bisa terhubung. Periksa koneksi internet Anda."
        else -> "Gagal memuat daftar putar. Coba lagi nanti."
    }

    fun onPlaylistClick(playlistTitle: String) {
        onSearchQueryChange(playlistTitle)
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            repository.removeRecentSearch(query)
        }
    }

    fun playSong(song: DummySong, queue: List<DummySong> = emptyList()) {
        // Riwayat putar dicatat oleh pemutar sendiri (juga saat lagu berganti otomatis di latar).
        playerManager.playSong(song, queue)
    }

    fun addToQueue(song: DummySong): QueueAddResult = playerManager.addToQueue(song)

    // "Buka Antrean" dari menu lagu di layar mana pun: layar pemutar dibuka lalu lembar antreannya.
    private val _queueOpenRequest = MutableStateFlow(false)
    val queueOpenRequest: StateFlow<Boolean> = _queueOpenRequest.asStateFlow()

    fun requestOpenQueue() {
        _queueOpenRequest.value = true
    }

    fun consumeQueueOpenRequest() {
        _queueOpenRequest.value = false
    }

    fun togglePlayPause() = playerManager.togglePlayPause()

    fun seekTo(positionMs: Long) = playerManager.seekTo(positionMs)

    fun skipNext() = playerManager.skipNext()

    fun skipPrevious() = playerManager.skipPrevious()

    fun toggleLikeSong(song: DummySong) {
        viewModelScope.launch {
            repository.toggleLike(song)
        }
    }

    fun isSongLiked(songId: String): StateFlow<Boolean> {
        return likedSongFlows.getOrPut(songId) {
            repository.isSongLiked(songId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
        }
    }

    companion object {
        private const val MAX_PLAYLIST_QUEUE = 300

        fun provideFactory(
            repository: MusicRepository,
            playerManager: MusicPlayerManager,
            libraryRepository: LibraryRepository,
            downloadManager: DownloadManager,
            relatedSongsRepository: RelatedSongsRepository,
            appPreferences: AppPreferences,
            googleAuthManager: GoogleAuthManager,
            cloudSyncManager: CloudSyncManager,
            spotifySource: SpotifyPlaylistSource,
            lyricsRepository: LyricsRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(
                    repository,
                    playerManager,
                    libraryRepository,
                    downloadManager,
                    relatedSongsRepository,
                    appPreferences,
                    googleAuthManager,
                    cloudSyncManager,
                    spotifySource,
                    lyricsRepository
                ) as T
            }
        }
    }
}

private fun LikedSongEntity.toDummySong(color: Color) = DummySong(
    id = id,
    title = title,
    artist = artist,
    duration = duration,
    coverColor = color,
    thumbUrl = thumbUrl.ifBlank { null },
    uploaderUrl = uploaderUrl,
    serviceId = serviceId
)

private fun PlayHistoryEntity.toDummySong(color: Color) = DummySong(
    id = id,
    title = title,
    artist = artist,
    duration = duration,
    coverColor = color,
    thumbUrl = thumbUrl.ifBlank { null },
    uploaderUrl = uploaderUrl,
    serviceId = serviceId
)
