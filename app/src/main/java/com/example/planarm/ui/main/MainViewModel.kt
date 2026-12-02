package com.example.planarm.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.planarm.data.local.entity.SubscribedArtistEntity
import com.example.planarm.data.model.ArtistDetail
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.data.repository.MusicRepository
import com.example.planarm.player.MusicPlayerManager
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val playerManager: MusicPlayerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var artistLoadJob: Job? = null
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
        val fetched = _uiState.value.categoryRecommendations[category]
        if (!fetched.isNullOrEmpty()) {
            return fetched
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
            repository.getCategoryRecommendations(category)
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

    fun onPlaylistClick(playlistTitle: String) {
        onSearchQueryChange(playlistTitle)
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            repository.removeRecentSearch(query)
        }
    }

    fun playSong(song: DummySong, queue: List<DummySong> = emptyList()) {
        viewModelScope.launch {
            repository.addPlayHistory(song)
            playerManager.playSong(song, queue)
        }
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
        fun provideFactory(
            repository: MusicRepository,
            playerManager: MusicPlayerManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(repository, playerManager) as T
            }
        }
    }
}
