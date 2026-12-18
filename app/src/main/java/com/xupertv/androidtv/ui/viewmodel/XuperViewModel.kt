package com.xupertv.androidtv.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xupertv.androidtv.data.ai.SmartCuratorEngine
import com.xupertv.androidtv.data.ai.SmartGenreChip
import com.xupertv.androidtv.data.ai.SmartMood
import com.xupertv.androidtv.data.download.DownloadStatus
import com.xupertv.androidtv.data.download.OfflineDownloadEntry
import com.xupertv.androidtv.data.download.OfflineDownloadManager
import com.xupertv.androidtv.data.jam.JamRoomState
import com.xupertv.androidtv.data.jam.JamSessionManager
import com.xupertv.androidtv.data.live.ChannelReminder
import com.xupertv.androidtv.data.live.EpgAndLiveHelper
import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.EpisodeItem
import com.xupertv.androidtv.data.model.LiveCategory
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.model.SeasonItem
import com.xupertv.androidtv.data.profile.CloudSyncConfig
import com.xupertv.androidtv.data.profile.ProfileData
import com.xupertv.androidtv.data.profile.ProfileStore
import com.xupertv.androidtv.data.profile.UserProfile
import com.xupertv.androidtv.data.profile.WatchHistoryEntry
import com.xupertv.androidtv.data.provider.InstalledAddon
import com.xupertv.androidtv.data.repository.ServiceCheckResult
import com.xupertv.androidtv.data.repository.XuperRepository
import com.xupertv.androidtv.data.sync.CloudSyncManager
import com.xupertv.androidtv.data.sync.CommunityPulseManager
import com.xupertv.androidtv.data.sync.CommunityTrendingItem
import java.io.File
import com.xupertv.androidtv.tv.AndroidTvIntegration
import com.xupertv.androidtv.ui.sound.TvSoundFx
import com.xupertv.androidtv.ui.theme.AppThemePreset
import com.xupertv.androidtv.ui.theme.XuperColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

enum class NavTab(val label: String, val rootKey: String) {
    MOVIES("Películas", "movies"),
    SERIES("Series", "series"),
    ANIME("Anime", "anime"),
    KIDS("Infantil", "kids"),
    LIVE("TV en Vivo", "live"),
    JAM("Jam", "jam"),
    MY_LIST("Mi Lista", "mylist"),
    SEARCH("Buscar", "search"),
    SETTINGS("Ajustes", "settings")
}

enum class CatalogSort(val label: String) {
    FEATURED("Destacados"),
    TOP_RATED("Mejor ★"),
    NEWEST("Más recientes"),
    ALPHA("A–Z")
}

enum class YearFilter(val label: String) {
    ALL("Todos"),
    Y2026("2026"),
    Y2025("2025"),
    Y2024("2024"),
    CLASSIC("Clásicos")
}

enum class SearchFilter(val label: String) {
    ALL("Todo"),
    MOVIES("Películas"),
    SERIES("Series / Anime"),
    LIVE("TV en Vivo")
}

data class ActivePlayback(
    val stream: ResolvedStream,
    val sourceItem: MediaItem? = null,
    val startPositionMs: Long = 0L,
    val episodeLabel: String = "",
    val episodeContentId: String = "",
    val seasonNumber: Int = 1,
    val episodeNumber: Int = 0,
    val episodeTitle: String = "",
    val currentChannelCode: String = "",
    val currentLiveChannel: LiveChannel? = null,
    val nextEpisode: EpisodeItem? = null,
    val sourceDetail: MediaDetail? = null
)

data class XuperUiState(
    val profiles: List<UserProfile> = emptyList(),
    val activeProfile: UserProfile? = null,
    val profileData: ProfileData = ProfileData(),
    val selectedTab: NavTab = NavTab.MOVIES,
    val isLoading: Boolean = false,
    val error: String? = null,
    val rawSections: List<CatalogSection> = emptyList(),
    val sections: List<CatalogSection> = emptyList(),
    val catalogSort: CatalogSort = CatalogSort.FEATURED,
    val yearFilter: YearFilter = YearFilter.ALL,
    val availableGenres: List<SmartGenreChip> = SmartCuratorEngine.genresForTab("movies"),
    val selectedGenreId: String = "all",
    val genreCounts: Map<String, Int> = emptyMap(),
    val selectedMood: SmartMood = SmartMood.NONE,
    val focusedMediaItem: MediaItem? = null,
    val liveCategories: List<LiveCategory> = emptyList(),
    val selectedLiveCategoryId: String = "",
    val rawLiveChannels: List<LiveChannel> = emptyList(),
    val liveChannels: List<LiveChannel> = emptyList(),
    val liveFilterQuery: String = "",
    val deadChannelCodes: Set<String> = emptySet(),
    val hideDeadChannels: Boolean = false,
    val isCheckingSignals: Boolean = false,
    val lastLiveChannel: LiveChannel? = null,
    val reminders: List<ChannelReminder> = emptyList(),
    val triggeredReminder: ChannelReminder? = null,
    val searchQuery: String = "",
    val searchResults: List<MediaItem> = emptyList(),
    val searchLiveResults: List<LiveChannel> = emptyList(),
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val activeDetail: MediaDetail? = null,
    val selectedSeasonNumber: Int = 1,
    val isDetailLoading: Boolean = false,
    val activePlayback: ActivePlayback? = null,
    val pipPlayback: ActivePlayback? = null,
    val resolvingStream: Boolean = false,
    val diagnostics: List<ServiceCheckResult> = emptyList(),
    val isRunningDiagnostics: Boolean = false,
    val settingsStatus: String? = null,
    val otaDownloadUrl: String? = null,
    val otaLatestVersion: String? = null,
    val otaReleaseNotes: String = "",
    val otaBannerDismissed: Boolean = false,
    val otaDownloadProgress: Int? = null,
    val isCheckingOta: Boolean = false,
    val downloads: List<OfflineDownloadEntry> = emptyList(),
    val cloudSyncConfig: CloudSyncConfig = CloudSyncConfig(),
    val isSyncingCloud: Boolean = false,
    val lanSyncAddress: String? = null,
    val installedAddons: List<InstalledAddon> = emptyList(),
    val heroPreviewStream: ResolvedStream? = null,
    val heroPreviewContentId: String? = null,
    val jamRoom: JamRoomState? = null,
    val isJoiningJam: Boolean = false,
    val jamError: String? = null,
    val onlineUsersCount: Int = 0,
    val communityTrending: List<CommunityTrendingItem> = emptyList(),
    val publicJamRooms: List<JamRoomState> = emptyList(),
    val isLoadingPublicJams: Boolean = false
)

class XuperViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = XuperRepository(application)
    private val profileStore = ProfileStore(application)
    private val cloudSyncManager = CloudSyncManager(profileStore)
    private val downloadManager = OfflineDownloadManager(application)
    private val jamManager = JamSessionManager()
    private val communityPulse = CommunityPulseManager()
    private val _uiState = MutableStateFlow(
        XuperUiState(
            profiles = profileStore.getProfiles(),
            cloudSyncConfig = profileStore.getCloudSyncConfig(),
            downloads = downloadManager.downloads.value,
            installedAddons = repo.addonManager.getAddons()
        )
    )
    val uiState: StateFlow<XuperUiState> = _uiState.asStateFlow()

    private val catalogCache = ConcurrentHashMap<String, List<CatalogSection>>()
    private val detailCache = ConcurrentHashMap<String, MediaDetail>()
    private val streamPrefetchCache = ConcurrentHashMap<String, Pair<Long, ResolvedStream>>()
    private val liveChannelsCache = ConcurrentHashMap<String, List<LiveChannel>>()
    @Volatile
    private var liveCategoriesCache: List<LiveCategory> = emptyList()

    private var catalogJob: Job? = null
    private var detailJob: Job? = null
    private var prefetchJob: Job? = null
    private var previewJob: Job? = null
    private var liveJob: Job? = null
    private var liveCategoriesJob: Job? = null
    private var searchJob: Job? = null
    private var playbackResolveJob: Job? = null

    private companion object {
        const val STREAM_PREFETCH_TTL_MS = 180_000L
    }

    private fun streamCacheKey(source: String, id: String): String =
        "${source.ifBlank { "magis" }.lowercase()}:$id"

    init {
        loadCatalog(NavTab.MOVIES.rootKey)
        startReminderWatcher()
        checkForUpdates(silent = true)
        viewModelScope.launch { repo.warmUp() }
        viewModelScope.launch {
            downloadManager.downloads.collect { list ->
                _uiState.update { it.copy(downloads = list) }
            }
        }
        viewModelScope.launch {
            jamManager.roomState.collect { room ->
                val prev = _uiState.value.jamRoom
                _uiState.update { it.copy(jamRoom = room) }
                // If guest and host switched episode, automatically switch guest to new episode
                if (room != null && !room.isHost && prev != null &&
                    room.episodeContentId.isNotBlank() &&
                    room.episodeContentId != prev.episodeContentId &&
                    _uiState.value.activePlayback != null
                ) {
                    syncGuestToHostEpisode(room)
                }
            }
        }
        if (profileStore.getCloudSyncConfig().githubToken.isNotBlank()) {
            syncCloudNow(silent = true)
        }
        val isTv = application.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        communityPulse.start(if (isTv) "tv" else "mobile")
        viewModelScope.launch {
            communityPulse.onlineCount.collect { count ->
                _uiState.update { it.copy(onlineUsersCount = count) }
            }
        }
        viewModelScope.launch {
            communityPulse.trendingToday.collect { list ->
                _uiState.update { it.copy(communityTrending = list) }
            }
        }
    }

    override fun onCleared() {
        cloudSyncManager.stopLanSyncServer()
        jamManager.leaveRoom()
        communityPulse.stop()
        super.onCleared()
    }

    private fun startReminderWatcher() {
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(5_000L)
                val now = System.currentTimeMillis()
                val due = _uiState.value.reminders.firstOrNull { it.triggerAtMs <= now }
                if (due != null) {
                    _uiState.update { s ->
                        s.copy(
                            reminders = s.reminders.filterNot { it.id == due.id },
                            triggeredReminder = due
                        )
                    }
                }
            }
        }
    }

    fun handleExternalSearchQuery(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isBlank()) return
        if (_uiState.value.activeProfile == null) {
            val first = _uiState.value.profiles.firstOrNull() ?: return
            selectProfile(first)
        }
        _uiState.update { it.copy(selectedTab = NavTab.SEARCH, activeDetail = null) }
        performSearch(q)
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    // --- Profile Management ---

    fun selectProfile(profile: UserProfile) {
        playbackResolveJob?.cancel()
        detailJob?.cancel()
        prefetchJob?.cancel()
        previewJob?.cancel()
        liveJob?.cancel()
        liveCategoriesJob?.cancel()
        searchJob?.cancel()
        val data = profileStore.getProfileData(profile.id)
        TvSoundFx.enabled = data.uiSoundsEnabled
        XuperColors.applyPreset(AppThemePreset.fromId(data.themePresetId))
        val initialTab = if (profile.isKids) NavTab.KIDS else NavTab.MOVIES
        _uiState.update {
            it.copy(
                activeProfile = profile,
                profileData = data,
                activeDetail = null,
                activePlayback = null,
                pipPlayback = null,
                resolvingStream = false,
                isDetailLoading = false,
                isJoiningJam = false,
                heroPreviewStream = null,
                heroPreviewContentId = null,
                error = null,
                jamError = null,
                settingsStatus = null
            )
        }
        selectTab(initialTab)
    }

    fun switchProfile() {
        playbackResolveJob?.cancel()
        detailJob?.cancel()
        prefetchJob?.cancel()
        previewJob?.cancel()
        liveJob?.cancel()
        liveCategoriesJob?.cancel()
        searchJob?.cancel()
        jamManager.leaveRoom()
        _uiState.update {
            it.copy(
                activeProfile = null,
                profileData = ProfileData(),
                activeDetail = null,
                activePlayback = null,
                pipPlayback = null,
                resolvingStream = false,
                isDetailLoading = false,
                isJoiningJam = false,
                heroPreviewStream = null,
                heroPreviewContentId = null,
                error = null,
                jamError = null,
                profiles = profileStore.getProfiles()
            )
        }
    }

    fun createProfile(name: String, colorHex: Long, isKids: Boolean, pin: String = "", avatarStyle: String = "CLASSIC") {
        try {
            val created = profileStore.createProfile(name, colorHex, isKids, pin, avatarStyle)
            _uiState.update { it.copy(profiles = profileStore.getProfiles(), error = null, settingsStatus = null) }
            selectProfile(created)
        } catch (e: IllegalArgumentException) {
            _uiState.update { it.copy(error = e.message, settingsStatus = e.message) }
        }
    }

    fun editProfile(profileId: String, name: String, colorHex: Long, isKids: Boolean, pin: String, avatarStyle: String) {
        try {
            val prevActive = _uiState.value.activeProfile
            val updated = profileStore.updateProfile(profileId, name, colorHex, isKids, pin, avatarStyle)
            val refreshedActive = prevActive?.let { cur -> updated.firstOrNull { it.id == cur.id } }
            _uiState.update { state ->
                val nextState = state.copy(
                    profiles = updated,
                    activeProfile = refreshedActive,
                    error = null,
                    settingsStatus = "Perfil actualizado"
                )
                if (prevActive != null && refreshedActive != null &&
                    prevActive.id == profileId && prevActive.name != refreshedActive.name &&
                    state.rawSections.isNotEmpty()
                ) {
                    nextState.copy(sections = applyCatalogFilters(nextState))
                } else {
                    nextState
                }
            }
            if (refreshedActive != null && refreshedActive.id == profileId &&
                refreshedActive.isKids && _uiState.value.selectedTab != NavTab.KIDS
            ) {
                selectTab(NavTab.KIDS)
            }
        } catch (e: IllegalArgumentException) {
            _uiState.update { it.copy(error = e.message, settingsStatus = e.message) }
        }
    }

    fun deleteProfile(profileId: String) {
        val deleted = profileStore.deleteProfile(profileId)
        if (!deleted) {
            _uiState.update {
                it.copy(
                    profiles = profileStore.getProfiles(),
                    settingsStatus = "Debe existir al menos un perfil"
                )
            }
            return
        }
        val updated = profileStore.getProfiles()
        val curActive = _uiState.value.activeProfile
        if (curActive?.id == profileId) {
            playbackResolveJob?.cancel()
            detailJob?.cancel()
            prefetchJob?.cancel()
            previewJob?.cancel()
            liveJob?.cancel()
            liveCategoriesJob?.cancel()
            searchJob?.cancel()
            jamManager.leaveRoom()
            _uiState.update {
                it.copy(
                    profiles = updated,
                    activeProfile = null,
                    profileData = ProfileData(),
                    activeDetail = null,
                    activePlayback = null,
                    pipPlayback = null,
                    resolvingStream = false,
                    isDetailLoading = false,
                    isJoiningJam = false,
                    heroPreviewStream = null,
                    heroPreviewContentId = null,
                    error = null,
                    jamError = null
                )
            }
        } else {
            _uiState.update { it.copy(profiles = updated, settingsStatus = "Perfil eliminado") }
        }
    }

    fun updateSubtitlePrefs(size: String? = null, color: String? = null, audioLang: String? = null) {
        val p = _uiState.value.activeProfile ?: return
        val updated = profileStore.setSubtitlePrefs(p.id, size, color, audioLang)
        _uiState.update {
            it.copy(
                profileData = updated,
                settingsStatus = "Preferencias de subtítulos/audio guardadas"
            )
        }
    }

    fun exportProfilesBackup() {
        viewModelScope.launch {
            try {
                val path = withContext(Dispatchers.IO) { profileStore.exportBackup() }
                _uiState.update { it.copy(settingsStatus = "Respaldo guardado en: $path") }
            } catch (e: Exception) {
                _uiState.update { it.copy(settingsStatus = e.message ?: "Error al exportar respaldo") }
            }
        }
    }

    fun importProfilesBackup() {
        viewModelScope.launch {
            try {
                val activeId = _uiState.value.activeProfile?.id
                val (msg, refreshedProfiles, active, data) = withContext(Dispatchers.IO) {
                    val m = profileStore.importBackup()
                    val profiles = profileStore.getProfiles()
                    val act = profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()
                    val d = act?.let { profileStore.getProfileData(it.id) } ?: ProfileData()
                    ImportResult(m, profiles, act, d)
                }
                TvSoundFx.enabled = data.uiSoundsEnabled
                XuperColors.applyPreset(AppThemePreset.fromId(data.themePresetId))
                _uiState.update {
                    it.copy(
                        profiles = refreshedProfiles,
                        activeProfile = active,
                        profileData = data,
                        settingsStatus = msg
                    )
                }
                if (active?.isKids == true && _uiState.value.selectedTab != NavTab.KIDS) {
                    selectTab(NavTab.KIDS)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(settingsStatus = e.message ?: "Error al importar respaldo") }
            }
        }
    }

    private data class ImportResult(
        val msg: String,
        val profiles: List<UserProfile>,
        val active: UserProfile?,
        val data: ProfileData
    )

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isCheckingOta = true, settingsStatus = "Buscando actualizaciones en MAYHEM200/DEATHTV...") }
            }
            val result = AndroidTvIntegration.checkOtaUpdate(getApplication())
            _uiState.update { s ->
                s.copy(
                    isCheckingOta = false,
                    otaDownloadUrl = if (result.hasUpdate) result.downloadUrl else null,
                    otaLatestVersion = if (result.hasUpdate) result.latestVersion else null,
                    otaReleaseNotes = if (result.hasUpdate) result.releaseNotes else "",
                    otaBannerDismissed = if (result.hasUpdate && !silent) false else s.otaBannerDismissed,
                    settingsStatus = if (!silent) result.message else s.settingsStatus
                )
            }
        }
    }

    fun dismissOtaBanner() {
        _uiState.update { it.copy(otaBannerDismissed = true) }
    }

    fun installOtaUpdate() {
        val url = _uiState.value.otaDownloadUrl ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingOta = true, otaDownloadProgress = 0, settingsStatus = "Descargando actualización...") }
            try {
                val msg = AndroidTvIntegration.downloadAndInstallApk(getApplication(), url) { pct ->
                    _uiState.update { it.copy(otaDownloadProgress = pct, settingsStatus = "Descargando actualización ($pct%)...") }
                }
                _uiState.update { it.copy(isCheckingOta = false, otaDownloadProgress = null, otaBannerDismissed = true, settingsStatus = msg) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isCheckingOta = false, otaDownloadProgress = null, settingsStatus = e.message ?: "Error al descargar APK") }
            }
        }
    }

    fun loadSeason(detail: MediaDetail, season: SeasonItem) {
        detailJob?.cancel()
        _uiState.update { it.copy(isDetailLoading = true, selectedSeasonNumber = season.seasonNumber, error = null) }
        detailJob = viewModelScope.launch {
            try {
                val loaded = repo.getSeasonDetail(detail, season)
                coroutineContext.ensureActive()
                val merged = loaded.copy(
                    seasons = if (loaded.seasons.isNotEmpty()) loaded.seasons else detail.seasons,
                    posterUrl = loaded.posterUrl.ifBlank { detail.posterUrl },
                    backdropUrl = loaded.backdropUrl.ifBlank { detail.backdropUrl }
                )
                _uiState.update { state ->
                    state.copy(activeDetail = merged, isDetailLoading = false, selectedSeasonNumber = season.seasonNumber)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isDetailLoading = false, error = "No se pudo cargar Temporada ${season.seasonNumber}") }
            }
        }
    }

    fun checkLiveSignals() {
        val channels = _uiState.value.rawLiveChannels
        if (channels.isEmpty() || _uiState.value.isCheckingSignals) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingSignals = true) }
            val dead = EpgAndLiveHelper.findDeadChannels(channels)
            _uiState.update { s ->
                val combinedDead = s.deadChannelCodes + dead
                val filtered = if (s.hideDeadChannels) {
                    s.rawLiveChannels.filterNot { combinedDead.contains(it.channelCode) }
                } else s.rawLiveChannels
                val byQuery = if (s.liveFilterQuery.isBlank()) filtered else {
                    filtered.filter { it.name.contains(s.liveFilterQuery, ignoreCase = true) }
                }
                s.copy(
                    isCheckingSignals = false,
                    deadChannelCodes = combinedDead,
                    liveChannels = byQuery
                )
            }
        }
    }

    fun toggleHideDeadChannels() {
        _uiState.update { s ->
            val nextHide = !s.hideDeadChannels
            val base = if (nextHide) s.rawLiveChannels.filterNot { s.deadChannelCodes.contains(it.channelCode) } else s.rawLiveChannels
            val filtered = if (s.liveFilterQuery.isBlank()) base else {
                base.filter { it.name.contains(s.liveFilterQuery, ignoreCase = true) }
            }
            s.copy(hideDeadChannels = nextHide, liveChannels = filtered)
        }
    }

    fun addChannelReminder(channel: LiveChannel, minutesFromNow: Int = 5) {
        val reminder = ChannelReminder(
            id = "rem_${channel.channelCode}_${System.currentTimeMillis()}",
            channel = channel,
            triggerAtMs = System.currentTimeMillis() + minutesFromNow * 60_000L,
            label = "Recordatorio en ${minutesFromNow}m: ${channel.name}"
        )
        _uiState.update { s ->
            s.copy(reminders = s.reminders.filterNot { it.channel.channelCode == channel.channelCode } + reminder)
        }
    }

    fun dismissReminderBanner() {
        _uiState.update { it.copy(triggeredReminder = null) }
    }

    fun swapToLastLiveChannel() {
        val prev = _uiState.value.lastLiveChannel ?: return
        playLiveChannel(prev)
    }

    fun updateCurrentProfilePin(pin: String) {
        val p = _uiState.value.activeProfile ?: return
        val updatedProfiles = profileStore.updateProfilePin(p.id, pin)
        val refreshed = updatedProfiles.firstOrNull { it.id == p.id } ?: p
        _uiState.update {
            it.copy(
                profiles = updatedProfiles,
                activeProfile = refreshed,
                settingsStatus = if (refreshed.pin.length == 4) "PIN parental guardado" else "PIN parental eliminado"
            )
        }
    }

    fun toggleUiSounds() {
        val p = _uiState.value.activeProfile ?: return
        val nextEnabled = !_uiState.value.profileData.uiSoundsEnabled
        val updated = profileStore.setUiSoundsEnabled(p.id, nextEnabled)
        TvSoundFx.enabled = nextEnabled
        _uiState.update {
            it.copy(
                profileData = updated,
                settingsStatus = if (nextEnabled) "Sonidos de interfaz activados" else "Sonidos de interfaz desactivados"
            )
        }
    }

    fun setThemePreset(preset: AppThemePreset) {
        val p = _uiState.value.activeProfile ?: return
        val updated = profileStore.setThemePreset(p.id, preset.id)
        XuperColors.applyPreset(preset)
        _uiState.update {
            it.copy(
                profileData = updated,
                settingsStatus = "Tema aplicado: ${preset.label}"
            )
        }
    }

    fun minimizeLiveToPip() {
        val current = _uiState.value.activePlayback ?: return
        if (!current.stream.isLive) return
        _uiState.update { it.copy(activePlayback = null, pipPlayback = current) }
    }

    fun expandPipToFullScreen() {
        val pip = _uiState.value.pipPlayback ?: return
        _uiState.update { it.copy(activePlayback = pip, pipPlayback = null) }
    }

    fun closePip() {
        _uiState.update { it.copy(pipPlayback = null) }
    }

    fun surpriseMe() {
        val pool = _uiState.value.sections.flatMap { it.items }.distinctBy { it.contentId }
        if (pool.isNotEmpty()) {
            val pick = pool.random()
            openDetail(pick)
        }
    }

    fun addCustomM3u(name: String, url: String) {
        val p = _uiState.value.activeProfile ?: return
        val updated = profileStore.addCustomM3u(p.id, name, url)
        _uiState.update {
            it.copy(
                profileData = updated,
                settingsStatus = "Lista IPTV agregada (disponible en TV en Vivo)"
            )
        }
    }

    fun removeCustomM3u(m3uId: String) {
        val p = _uiState.value.activeProfile ?: return
        val updated = profileStore.removeCustomM3u(p.id, m3uId)
        liveChannelsCache.remove(m3uId)
        _uiState.update { it.copy(profileData = updated, settingsStatus = "Lista IPTV eliminada") }
    }

    fun clearCurrentHistory() {
        val p = _uiState.value.activeProfile ?: return
        val updated = profileStore.clearHistory(p.id, clearEpisodeProgress = true)
        _uiState.update { it.copy(profileData = updated, settingsStatus = "Historial del perfil limpiado") }
    }

    fun clearCatalogCache() {
        catalogCache.clear()
        detailCache.clear()
        streamPrefetchCache.clear()
        liveChannelsCache.clear()
        liveCategoriesCache = emptyList()
        _uiState.update { it.copy(settingsStatus = "Caché de catálogo y canales limpiada") }
    }

    fun runDiagnostics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningDiagnostics = true, settingsStatus = null) }
            val results = repo.runNetworkDiagnostics()
            _uiState.update { it.copy(isRunningDiagnostics = false, diagnostics = results) }
        }
    }

    fun toggleFavorite(detail: MediaDetail) {
        val profile = _uiState.value.activeProfile ?: return
        val item = MediaItem(
            contentId = detail.contentId,
            title = detail.title,
            posterUrl = detail.posterUrl,
            backdropUrl = detail.backdropUrl,
            isSeries = detail.isSeries,
            score = detail.score,
            year = detail.year,
            source = detail.source
        )
        val updated = profileStore.toggleFavorite(profile.id, item)
        _uiState.update { it.copy(profileData = updated) }
    }

    fun isFavorite(contentId: String): Boolean =
        _uiState.value.profileData.favorites.any { it.contentId == contentId }

    fun getResumePositionMs(contentId: String): Long =
        _uiState.value.profileData.history.firstOrNull { it.item.contentId == contentId }?.positionMs ?: 0L

    fun toggleFavoriteChannel(channel: LiveChannel) {
        val profile = _uiState.value.activeProfile ?: return
        val updated = profileStore.toggleFavoriteChannel(profile.id, channel)
        _uiState.update { state ->
            val refreshedChannels = if (state.selectedLiveCategoryId == "fav_channels") {
                applyLiveFilter(updated.favoriteChannels, state.liveFilterQuery)
            } else {
                state.liveChannels
            }
            state.copy(profileData = updated, liveChannels = refreshedChannels)
        }
    }

    // --- Catalog & Filters ---

    fun onItemFocused(item: MediaItem) {
        if (_uiState.value.focusedMediaItem?.contentId != item.contentId) {
            _uiState.update { it.copy(focusedMediaItem = item) }
        }
    }

    fun selectTab(tab: NavTab) {
        clearHeroPreview()
        val genres = SmartCuratorEngine.genresForTab(tab.rootKey)
        _uiState.update {
            it.copy(
                selectedTab = tab,
                error = null,
                activeDetail = null,
                isDetailLoading = false,
                catalogSort = CatalogSort.FEATURED,
                yearFilter = YearFilter.ALL,
                availableGenres = genres,
                selectedGenreId = "all",
                selectedMood = SmartMood.NONE,
                settingsStatus = null
            )
        }
        when (tab) {
            NavTab.LIVE -> loadLiveCategories()
            NavTab.MY_LIST, NavTab.SEARCH, NavTab.SETTINGS -> Unit
            else -> loadCatalog(tab.rootKey)
        }
    }

    fun setCatalogSort(sort: CatalogSort) {
        _uiState.update { state ->
            val filtered = applyCatalogFilters(state, sort = sort)
            state.copy(
                catalogSort = sort,
                sections = filtered,
                focusedMediaItem = filtered.firstOrNull()?.items?.firstOrNull() ?: state.focusedMediaItem
            )
        }
    }

    fun setYearFilter(filter: YearFilter) {
        _uiState.update { state ->
            val filtered = applyCatalogFilters(state, yearFilter = filter)
            state.copy(
                yearFilter = filter,
                sections = filtered,
                focusedMediaItem = filtered.firstOrNull()?.items?.firstOrNull() ?: state.focusedMediaItem
            )
        }
    }

    fun setGenreFilter(genreId: String) {
        _uiState.update { state ->
            val filtered = applyCatalogFilters(state, genreId = genreId)
            state.copy(
                selectedGenreId = genreId,
                sections = filtered,
                focusedMediaItem = filtered.firstOrNull()?.items?.firstOrNull() ?: state.focusedMediaItem
            )
        }
    }

    fun setMoodFilter(mood: SmartMood) {
        _uiState.update { state ->
            val nextMood = if (state.selectedMood == mood) SmartMood.NONE else mood
            val filtered = applyCatalogFilters(state, mood = nextMood)
            state.copy(
                selectedMood = nextMood,
                sections = filtered,
                focusedMediaItem = filtered.firstOrNull()?.items?.firstOrNull() ?: state.focusedMediaItem
            )
        }
    }

    fun resetCatalogFilters() {
        _uiState.update { state ->
            val filtered = applyCatalogFilters(
                state,
                sort = CatalogSort.FEATURED,
                yearFilter = YearFilter.ALL,
                genreId = "all",
                mood = SmartMood.NONE
            )
            state.copy(
                catalogSort = CatalogSort.FEATURED,
                yearFilter = YearFilter.ALL,
                selectedGenreId = "all",
                selectedMood = SmartMood.NONE,
                sections = filtered,
                focusedMediaItem = filtered.firstOrNull()?.items?.firstOrNull() ?: state.focusedMediaItem
            )
        }
    }

    private fun computeGenreCounts(raw: List<CatalogSection>, genres: List<SmartGenreChip>): Map<String, Int> {
        val uniqueItems = raw.flatMap { sec -> sec.items.map { it to sec.title } }.distinctBy { it.first.contentId }
        return genres.associate { chip ->
            val count = if (chip.id == "all") {
                uniqueItems.size
            } else {
                uniqueItems.count { (item, secTitle) -> SmartCuratorEngine.matchesGenre(item, secTitle, chip) }
            }
            chip.id to count
        }
    }

    private fun applyCatalogFilters(
        state: XuperUiState,
        raw: List<CatalogSection> = state.rawSections,
        sort: CatalogSort = state.catalogSort,
        yearFilter: YearFilter = state.yearFilter,
        genreId: String = state.selectedGenreId,
        mood: SmartMood = state.selectedMood
    ): List<CatalogSection> {
        val activeGenre = state.availableGenres.firstOrNull { it.id == genreId } ?: SmartGenreChip("all", "Todo")
        val isUnfiltered = genreId == "all" && mood == SmartMood.NONE && yearFilter == YearFilter.ALL && sort == CatalogSort.FEATURED

        val baseSections = raw.mapNotNull { sec ->
            val filteredItems = sec.items.filter { item ->
                val y = item.year.toIntOrNull()
                val okYear = when (yearFilter) {
                    YearFilter.ALL -> true
                    YearFilter.Y2026 -> y == 2026
                    YearFilter.Y2025 -> y == 2025
                    YearFilter.Y2024 -> y == 2024
                    YearFilter.CLASSIC -> y != null && y < 2024
                }
                okYear &&
                    SmartCuratorEngine.matchesGenre(item, sec.title, activeGenre) &&
                    SmartCuratorEngine.matchesMood(item, sec.title, mood)
            }
            val sorted = when (sort) {
                CatalogSort.FEATURED -> filteredItems
                CatalogSort.TOP_RATED -> filteredItems.sortedByDescending { it.score.toDoubleOrNull() ?: 0.0 }
                CatalogSort.NEWEST -> filteredItems.sortedByDescending { it.year.toIntOrNull() ?: 0 }
                CatalogSort.ALPHA -> filteredItems.sortedBy { it.title.lowercase() }
            }
            if (sorted.isEmpty()) null else CatalogSection(sec.title, sorted)
        }

        if (isUnfiltered) {
            val forYou = SmartCuratorEngine.buildPersonalizedSection(
                profileName = state.activeProfile?.name ?: "ti",
                profileData = state.profileData,
                rawSections = raw
            )
            if (forYou != null) return listOf(forYou) + baseSections
        }
        return baseSections
    }

    fun loadCatalog(rootKey: String, forceRefresh: Boolean = false) {
        catalogJob?.cancel()
        val cached = catalogCache[rootKey]
        if (!forceRefresh && !cached.isNullOrEmpty()) {
            _uiState.update { state ->
                val genres = SmartCuratorEngine.genresForTab(rootKey)
                val nextState = state.copy(availableGenres = genres, rawSections = cached)
                val filtered = applyCatalogFilters(nextState, raw = cached)
                nextState.copy(
                    isLoading = false,
                    sections = filtered,
                    genreCounts = computeGenreCounts(cached, genres),
                    focusedMediaItem = filtered.firstOrNull()?.items?.firstOrNull(),
                    error = null
                )
            }
            return
        }
        catalogJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, rawSections = emptyList(), sections = emptyList()) }
            try {
                val sections = repo.getHome(rootKey)
                coroutineContext.ensureActive()
                if (sections.isNotEmpty()) {
                    catalogCache[rootKey] = sections
                    if (rootKey == "movies") {
                        AndroidTvIntegration.syncHomeChannel(
                            getApplication(),
                            sections.flatMap { it.items }.take(12)
                        )
                    }
                }
                _uiState.update { state ->
                    val genres = SmartCuratorEngine.genresForTab(rootKey)
                    val nextState = state.copy(availableGenres = genres, rawSections = sections)
                    val filtered = applyCatalogFilters(nextState, raw = sections)
                    nextState.copy(
                        isLoading = false,
                        sections = filtered,
                        genreCounts = computeGenreCounts(sections, genres),
                        focusedMediaItem = filtered.firstOrNull()?.items?.firstOrNull(),
                        error = if (sections.isEmpty()) "No se encontró contenido disponible" else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Error cargando catálogo") }
            }
        }
    }

    // --- Live TV + Custom M3U ---

    private fun buildLiveCategoryList(remote: List<LiveCategory>): List<LiveCategory> {
        val favCat = LiveCategory("fav_channels", "★ Favoritos")
        val customCats = _uiState.value.profileData.customM3uSources.map { LiveCategory(it.id, "IPTV: ${it.name}") }
        return listOf(favCat) + customCats + remote
    }

    private fun loadLiveCategories() {
        liveCategoriesJob?.cancel()
        liveJob?.cancel()
        if (liveCategoriesCache.isNotEmpty()) {
            val allCats = buildLiveCategoryList(liveCategoriesCache)
            val currentId = _uiState.value.selectedLiveCategoryId.takeIf { id -> allCats.any { it.id == id } }
                ?: liveCategoriesCache.first().id
            _uiState.update { it.copy(liveCategories = allCats, selectedLiveCategoryId = currentId) }
            loadLiveChannels(currentId)
            return
        }
        liveCategoriesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val cats = repo.getLiveCategories()
                coroutineContext.ensureActive()
                liveCategoriesCache = cats
                val allCats = buildLiveCategoryList(cats)
                val firstId = cats.firstOrNull()?.id ?: allCats.first().id
                _uiState.update { it.copy(liveCategories = allCats, selectedLiveCategoryId = firstId) }
                loadLiveChannels(firstId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallbackCats = buildLiveCategoryList(emptyList())
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        liveCategories = fallbackCats,
                        error = e.message ?: "Error cargando categorías"
                    )
                }
            }
        }
    }

    fun selectLiveCategory(categoryId: String) {
        _uiState.update { it.copy(selectedLiveCategoryId = categoryId, liveFilterQuery = "") }
        loadLiveChannels(categoryId)
    }

    fun updateLiveFilterQuery(q: String) {
        _uiState.update { state ->
            state.copy(
                liveFilterQuery = q,
                liveChannels = applyLiveFilter(state.rawLiveChannels, q)
            )
        }
    }

    private fun applyLiveFilter(channels: List<LiveChannel>, query: String): List<LiveChannel> {
        val clean = query.trim()
        if (clean.isBlank()) return channels
        return channels.filter {
            it.name.contains(clean, ignoreCase = true) ||
                it.categoryName.contains(clean, ignoreCase = true)
        }
    }

    private fun loadLiveChannels(categoryId: String) {
        liveJob?.cancel()
        if (categoryId == "fav_channels") {
            val favs = _uiState.value.profileData.favoriteChannels
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    rawLiveChannels = favs,
                    liveChannels = applyLiveFilter(favs, state.liveFilterQuery),
                    error = if (favs.isEmpty()) "Aún no tienes canales favoritos en este perfil" else null
                )
            }
            return
        }

        val customM3u = _uiState.value.profileData.customM3uSources.firstOrNull { it.id == categoryId }
        val cached = liveChannelsCache[categoryId]
        if (!cached.isNullOrEmpty()) {
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    rawLiveChannels = cached,
                    liveChannels = applyLiveFilter(cached, state.liveFilterQuery),
                    error = null
                )
            }
            return
        }

        liveJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val channels = if (customM3u != null) {
                    repo.getCustomM3uChannels(customM3u.url)
                } else {
                    repo.getLiveChannels(categoryId)
                }
                coroutineContext.ensureActive()
                if (channels.isNotEmpty()) {
                    liveChannelsCache[categoryId] = channels
                }
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        rawLiveChannels = channels,
                        liveChannels = applyLiveFilter(channels, state.liveFilterQuery),
                        error = if (channels.isEmpty()) "Sin canales en esta categoría" else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Error cargando canales") }
            }
        }
    }

    // --- Search ---

    fun updateSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q, error = null) }
        searchJob?.cancel()
        val trimmed = q.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(isLoading = false, searchResults = emptyList(), searchLiveResults = emptyList(), error = null) }
            return
        }
        if (trimmed.length >= 2) {
            searchJob = viewModelScope.launch {
                kotlinx.coroutines.delay(450L)
                executeSearch(trimmed, saveToHistory = false)
            }
        }
    }

    fun setSearchFilter(filter: SearchFilter) {
        _uiState.update { it.copy(searchFilter = filter) }
    }

    fun performSearch(overrideQuery: String? = null) {
        val q = (overrideQuery ?: _uiState.value.searchQuery).trim()
        if (q.isBlank()) return
        searchJob?.cancel()
        if (overrideQuery != null) {
            _uiState.update { it.copy(searchQuery = q) }
        }
        searchJob = viewModelScope.launch {
            executeSearch(q, saveToHistory = true)
        }
    }

    private suspend fun executeSearch(q: String, saveToHistory: Boolean) {
        if (saveToHistory) {
            _uiState.value.activeProfile?.let { p ->
                val updated = profileStore.addRecentSearch(p.id, q)
                _uiState.update { it.copy(profileData = updated) }
            }
        }
        _uiState.update { it.copy(isLoading = true, error = null) }
        try {
            val vodResults = SmartCuratorEngine.rankSearchResults(q, repo.search(q))
            val liveResults = repo.searchLiveChannels(q)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    searchResults = vodResults,
                    searchLiveResults = liveResults,
                    error = if (vodResults.isEmpty() && liveResults.isEmpty()) "Sin resultados para \"$q\"" else null
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update { it.copy(isLoading = false, error = "No se pudo completar la búsqueda. Verifica tu conexión.") }
        }
    }

    // --- Optimistic Detail & Playback ---

    fun openDetail(item: MediaItem) {
        detailJob?.cancel()
        val cached = detailCache[item.contentId]
        if (cached != null) {
            val defaultSeason = cached.seasons.firstOrNull()?.seasonNumber ?: 1
            _uiState.update {
                it.copy(
                    activeDetail = cached,
                    selectedSeasonNumber = defaultSeason,
                    isDetailLoading = false,
                    error = null
                )
            }
            prefetchPrimaryStream(cached)
            return
        }

        val optimisticDetail = MediaDetail(
            contentId = item.contentId,
            title = item.title,
            posterUrl = item.posterUrl,
            backdropUrl = item.backdropUrl.ifBlank { item.posterUrl },
            description = "",
            score = item.score,
            year = item.year,
            duration = "",
            genres = "",
            cast = "",
            isSeries = item.isSeries,
            episodes = emptyList(),
            seasons = emptyList(),
            source = item.source
        )
        _uiState.update {
            it.copy(
                activeDetail = optimisticDetail,
                selectedSeasonNumber = 1,
                isDetailLoading = true,
                error = null
            )
        }

        detailJob = viewModelScope.launch {
            try {
                val fullDetail = repo.getDetail(item)
                coroutineContext.ensureActive()
                detailCache[item.contentId] = fullDetail
                val defaultSeason = fullDetail.seasons.firstOrNull()?.seasonNumber ?: 1
                _uiState.update { state ->
                    if (state.activeDetail?.contentId == item.contentId) {
                        state.copy(
                            activeDetail = fullDetail,
                            selectedSeasonNumber = defaultSeason,
                            isDetailLoading = false
                        )
                    } else {
                        state
                    }
                }
                prefetchPrimaryStream(fullDetail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    if (state.activeDetail?.contentId == item.contentId) {
                        state.copy(isDetailLoading = false, error = e.message)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        playbackResolveJob?.cancel()
        prefetchJob?.cancel()
        _uiState.update {
            it.copy(
                activeDetail = null,
                isDetailLoading = false,
                resolvingStream = false,
                error = null
            )
        }
    }

    private fun prefetchPrimaryStream(detail: MediaDetail) {
        prefetchJob?.cancel()
        val firstEp = detail.episodes.firstOrNull()
        val epId = firstEp?.contentId ?: detail.contentId
        val cacheKey = streamCacheKey(detail.source, epId)
        val existing = streamPrefetchCache[cacheKey]
        if (existing != null && (System.currentTimeMillis() - existing.first) < STREAM_PREFETCH_TTL_MS) return

        prefetchJob = viewModelScope.launch {
            try {
                val resolved = repo.resolveVod(
                    contentId = epId,
                    seriesContentId = if (detail.episodes.isNotEmpty()) detail.contentId else "",
                    title = detail.title,
                    source = detail.source,
                    episodeNumber = firstEp?.number ?: 1
                )
                coroutineContext.ensureActive()
                streamPrefetchCache[cacheKey] = System.currentTimeMillis() to resolved
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {}
        }
    }

    fun getHistoryEntry(contentId: String, title: String = ""): WatchHistoryEntry? {
        val list = _uiState.value.profileData.history
        list.firstOrNull { it.item.contentId == contentId }?.let { return it }
        if (title.isNotBlank()) {
            val norm = title.trim().lowercase().replace(Regex("\\s+t\\d+$"), "")
            return list.firstOrNull {
                it.item.title.trim().lowercase().replace(Regex("\\s+t\\d+$"), "") == norm
            }
        }
        return null
    }

    fun removeFromHistory(contentId: String) {
        val p = _uiState.value.activeProfile ?: return
        val updated = profileStore.removeFromHistory(p.id, contentId)
        _uiState.update { it.copy(profileData = updated) }
    }

    fun playMovie(detail: MediaDetail, resumeFromHistory: Boolean = true) {
        playbackResolveJob?.cancel()
        previewJob?.cancel()
        playbackResolveJob = viewModelScope.launch {
            val hist = if (resumeFromHistory) getHistoryEntry(detail.contentId, detail.title) else null
            var effectiveDetail = detail
            var seasonNum = _uiState.value.selectedSeasonNumber.coerceAtLeast(1)

            if (resumeFromHistory && detail.isSeries && hist != null && hist.seasonNumber > 0 && hist.seasonNumber != seasonNum) {
                val targetSeason = detail.seasons.firstOrNull { it.seasonNumber == hist.seasonNumber }
                if (targetSeason != null) {
                    _uiState.update { it.copy(resolvingStream = true, error = null) }
                    try {
                        val loaded = repo.getSeasonDetail(detail, targetSeason)
                        coroutineContext.ensureActive()
                        effectiveDetail = loaded.copy(
                            seasons = if (loaded.seasons.isNotEmpty()) loaded.seasons else detail.seasons,
                            posterUrl = loaded.posterUrl.ifBlank { detail.posterUrl },
                            backdropUrl = loaded.backdropUrl.ifBlank { detail.backdropUrl }
                        )
                        seasonNum = targetSeason.seasonNumber
                        _uiState.update { state ->
                            if (state.activeDetail?.contentId == effectiveDetail.contentId) {
                                state.copy(activeDetail = effectiveDetail, selectedSeasonNumber = seasonNum)
                            } else state
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Fall back to already loaded season episodes if season lookup fails
                    }
                }
            }

            // Resolve the EXACT episode to resume (if series has saved progress)
            var targetEp = effectiveDetail.episodes.firstOrNull()
            var resumeMs = 0L
            if (effectiveDetail.episodes.isNotEmpty() && hist != null) {
                val matchedIdx = effectiveDetail.episodes.indexOfFirst {
                    hist.episodeContentId.isNotBlank() && it.contentId == hist.episodeContentId
                }.takeIf { it >= 0 } ?: effectiveDetail.episodes.indexOfFirst {
                    hist.episodeNumber > 0 && it.number == hist.episodeNumber
                }
                if (matchedIdx >= 0) {
                    val matchedEp = effectiveDetail.episodes[matchedIdx]
                    val epProg = _uiState.value.profileData.episodeProgress[matchedEp.contentId]
                    val effPos = epProg?.positionMs ?: hist.positionMs
                    val effDur = (epProg?.durationMs ?: 0L).takeIf { it > 0L } ?: hist.durationMs
                    val isWatched = _uiState.value.profileData.watchedEpisodes.contains(matchedEp.contentId) ||
                        (effDur > 0L && effPos.toFloat() / effDur >= 0.85f)
                    if (isWatched && matchedIdx + 1 < effectiveDetail.episodes.size) {
                        // Netflix behavior: auto-advance to next episode if previous is watched (>=85%)
                        targetEp = effectiveDetail.episodes[matchedIdx + 1]
                        val nextProg = _uiState.value.profileData.episodeProgress[targetEp.contentId]
                        resumeMs = if (nextProg != null && nextProg.progressFraction < 0.85f) nextProg.positionMs else 0L
                    } else {
                        targetEp = matchedEp
                        resumeMs = if (isWatched) 0L else effPos
                    }
                }
            } else if (!effectiveDetail.isSeries && hist != null) {
                val finished = hist.durationMs > 0L && hist.progressFraction >= 0.85f
                resumeMs = if (finished) 0L else hist.positionMs
            }

            val epIdx = if (targetEp != null) effectiveDetail.episodes.indexOfFirst { it.contentId == targetEp.contentId } else -1
            val nextEp = if (epIdx >= 0) effectiveDetail.episodes.getOrNull(epIdx + 1) else null
            val epId = targetEp?.contentId ?: effectiveDetail.contentId
            val cacheKey = streamCacheKey(effectiveDetail.source, epId)
            val prefetched = streamPrefetchCache[cacheKey]
                ?.takeIf { (System.currentTimeMillis() - it.first) < STREAM_PREFETCH_TTL_MS }
                ?.second

            if (prefetched == null) {
                _uiState.update { it.copy(resolvingStream = true, error = null) }
            } else {
                _uiState.update { it.copy(resolvingStream = false, error = null) }
            }
            try {
                val displayTitle = if (targetEp != null) "${effectiveDetail.title} • T${seasonNum}:E${targetEp.number}" else effectiveDetail.title
                val stream = prefetched ?: repo.resolveVod(
                    contentId = epId,
                    seriesContentId = if (effectiveDetail.episodes.isNotEmpty()) effectiveDetail.contentId else "",
                    title = displayTitle,
                    source = effectiveDetail.source,
                    episodeNumber = targetEp?.number ?: 1
                ).also {
                    streamPrefetchCache[cacheKey] = System.currentTimeMillis() to it
                }
                coroutineContext.ensureActive()
                val sourceItem = MediaItem(
                    contentId = effectiveDetail.contentId,
                    title = effectiveDetail.title,
                    posterUrl = effectiveDetail.posterUrl,
                    backdropUrl = effectiveDetail.backdropUrl,
                    isSeries = effectiveDetail.isSeries,
                    score = effectiveDetail.score,
                    year = effectiveDetail.year,
                    source = effectiveDetail.source
                )
                val activeProfileId = _uiState.value.activeProfile?.id
                val initialUpdatedData = if (activeProfileId != null) {
                    profileStore.recordWatchProgress(
                        profileId = activeProfileId,
                        item = sourceItem,
                        positionMs = resumeMs,
                        durationMs = hist?.durationMs ?: 0L,
                        episodeLabel = targetEp?.let { e -> "T${seasonNum}:E${e.number}" }.orEmpty(),
                        episodeContentId = targetEp?.contentId.orEmpty(),
                        seasonNumber = seasonNum,
                        episodeNumber = targetEp?.number ?: 0,
                        episodeTitle = targetEp?.title.orEmpty()
                    )
                } else _uiState.value.profileData
                coroutineContext.ensureActive()
                communityPulse.recordPlay(
                    id = effectiveDetail.contentId,
                    title = effectiveDetail.title,
                    posterUrl = effectiveDetail.posterUrl,
                    isSeries = effectiveDetail.isSeries,
                    source = effectiveDetail.source
                )
                _uiState.update {
                    it.copy(
                        resolvingStream = false,
                        profileData = initialUpdatedData,
                        activePlayback = ActivePlayback(
                            stream = stream,
                            sourceItem = sourceItem,
                            startPositionMs = resumeMs,
                            episodeLabel = targetEp?.let { e -> "T${seasonNum}:E${e.number}" }.orEmpty(),
                            episodeContentId = targetEp?.contentId.orEmpty(),
                            seasonNumber = seasonNum,
                            episodeNumber = targetEp?.number ?: 0,
                            episodeTitle = targetEp?.title.orEmpty(),
                            nextEpisode = nextEp,
                            sourceDetail = effectiveDetail
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(resolvingStream = false, error = e.message ?: "No se pudo reproducir") }
            }
        }
    }

    fun playEpisode(detail: MediaDetail, episode: EpisodeItem, resumeFromHistory: Boolean = true) {
        playbackResolveJob?.cancel()
        previewJob?.cancel()
        playbackResolveJob = viewModelScope.launch {
            val cacheKey = streamCacheKey(detail.source, episode.contentId)
            val cachedStream = streamPrefetchCache[cacheKey]
                ?.takeIf { System.currentTimeMillis() - it.first < STREAM_PREFETCH_TTL_MS }
                ?.second
            if (cachedStream == null) {
                _uiState.update { it.copy(resolvingStream = true, error = null) }
            } else {
                _uiState.update { it.copy(resolvingStream = false, error = null) }
            }
            try {
                val seasonNum = _uiState.value.selectedSeasonNumber.coerceAtLeast(1)
                val epIdx = detail.episodes.indexOfFirst { it.contentId == episode.contentId }
                val nextEp = if (epIdx >= 0) detail.episodes.getOrNull(epIdx + 1) else null
                val savedEp = if (resumeFromHistory) _uiState.value.profileData.episodeProgress[episode.contentId] else null
                val alreadyWatched = _uiState.value.profileData.watchedEpisodes.contains(episode.contentId)
                val startPos = if (savedEp != null && !alreadyWatched && savedEp.progressFraction < 0.85f) savedEp.positionMs else 0L
                val stream = cachedStream ?: repo.resolveVod(
                    contentId = episode.contentId,
                    seriesContentId = detail.contentId,
                    title = "${detail.title} • T${seasonNum}:E${episode.number}",
                    source = detail.source,
                    episodeNumber = episode.number
                ).also {
                    streamPrefetchCache[cacheKey] = System.currentTimeMillis() to it
                }
                coroutineContext.ensureActive()
                val sourceItem = MediaItem(
                    contentId = detail.contentId,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    backdropUrl = detail.backdropUrl,
                    isSeries = true,
                    score = detail.score,
                    year = detail.year,
                    source = detail.source
                )
                val activeProfileId = _uiState.value.activeProfile?.id
                val initialUpdatedData = if (activeProfileId != null) {
                    profileStore.recordWatchProgress(
                        profileId = activeProfileId,
                        item = sourceItem,
                        positionMs = startPos,
                        durationMs = savedEp?.durationMs ?: 0L,
                        episodeLabel = "T${seasonNum}:E${episode.number}",
                        episodeContentId = episode.contentId,
                        seasonNumber = seasonNum,
                        episodeNumber = episode.number,
                        episodeTitle = episode.title
                    )
                } else _uiState.value.profileData
                coroutineContext.ensureActive()
                communityPulse.recordPlay(
                    id = detail.contentId,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    isSeries = true,
                    source = detail.source
                )
                _uiState.update {
                    it.copy(
                        resolvingStream = false,
                        profileData = initialUpdatedData,
                        activePlayback = ActivePlayback(
                            stream = stream,
                            sourceItem = sourceItem,
                            startPositionMs = startPos,
                            episodeLabel = "T${seasonNum}:E${episode.number}",
                            episodeContentId = episode.contentId,
                            seasonNumber = seasonNum,
                            episodeNumber = episode.number,
                            episodeTitle = episode.title,
                            nextEpisode = nextEp,
                            sourceDetail = detail
                        )
                    )
                }
                if (_uiState.value.jamRoom?.isHost == true) {
                    jamManager.pushHostEpisodeChange(
                        episodeContentId = episode.contentId,
                        seasonNumber = seasonNum,
                        episodeNumber = episode.number,
                        episodeTitle = episode.title
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(resolvingStream = false, error = e.message ?: "No se pudo reproducir episodio") }
            }
        }
    }

    fun playLiveChannel(channel: LiveChannel) {
        playbackResolveJob?.cancel()
        previewJob?.cancel()
        playbackResolveJob = viewModelScope.launch {
            val previousChannel = _uiState.value.activePlayback?.currentLiveChannel
            _uiState.update { it.copy(resolvingStream = true, error = null, triggeredReminder = null) }
            try {
                val stream = repo.resolveLive(channel)
                coroutineContext.ensureActive()
                _uiState.update {
                    it.copy(
                        resolvingStream = false,
                        lastLiveChannel = if (previousChannel != null && previousChannel.channelCode != channel.channelCode) {
                            previousChannel
                        } else it.lastLiveChannel,
                        activePlayback = ActivePlayback(
                            stream = stream,
                            currentChannelCode = channel.channelCode,
                            currentLiveChannel = channel
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(resolvingStream = false, error = e.message ?: "Canal no disponible") }
            }
        }
    }

    fun savePlaybackCheckpoint(positionMs: Long, durationMs: Long) {
        val current = _uiState.value.activePlayback ?: return
        val profile = _uiState.value.activeProfile ?: return
        val sourceItem = current.sourceItem ?: return
        if (current.stream.isLive || positionMs <= 2_000L) return

        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                var nextData = profileStore.recordWatchProgress(
                    profileId = profile.id,
                    item = sourceItem,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    episodeLabel = current.episodeLabel,
                    episodeContentId = current.episodeContentId,
                    seasonNumber = current.seasonNumber,
                    episodeNumber = current.episodeNumber,
                    episodeTitle = current.episodeTitle
                )
                val epId = current.episodeContentId
                if (epId.isNotBlank() && durationMs > 0L && positionMs.toFloat() / durationMs > 0.85f) {
                    nextData = profileStore.markEpisodeWatched(profile.id, epId)
                }
                nextData
            }
            if (_uiState.value.activeProfile?.id == profile.id) {
                _uiState.update { it.copy(profileData = updated) }
            }
        }
    }

    fun closePlayer(positionMs: Long = 0L, durationMs: Long = 0L) {
        playbackResolveJob?.cancel()
        val current = _uiState.value.activePlayback
        val profile = _uiState.value.activeProfile
        if (current?.sourceItem != null && profile != null && !current.stream.isLive) {
            var updated = profileStore.recordWatchProgress(
                profileId = profile.id,
                item = current.sourceItem,
                positionMs = positionMs,
                durationMs = durationMs,
                episodeLabel = current.episodeLabel,
                episodeContentId = current.episodeContentId,
                seasonNumber = current.seasonNumber,
                episodeNumber = current.episodeNumber,
                episodeTitle = current.episodeTitle
            )
            val epId = current.episodeContentId
            if (epId.isNotBlank() && durationMs > 0L && positionMs.toFloat() / durationMs > 0.85f) {
                updated = profileStore.markEpisodeWatched(profile.id, epId)
            }
            _uiState.update { it.copy(profileData = updated, activePlayback = null, resolvingStream = false, error = null) }
            if (_uiState.value.cloudSyncConfig.githubToken.isNotBlank()) {
                syncCloudNow(silent = true)
            }
        } else {
            _uiState.update { it.copy(activePlayback = null, resolvingStream = false, error = null) }
        }
        jamManager.leaveRoom()
    }

    // --- v4.2 Feature 1: Cloud Sync (GitHub Gist) & Wi-Fi LAN Sync ---

    fun saveCloudSyncConfig(token: String, gistId: String) {
        val current = profileStore.getCloudSyncConfig()
        val updated = current.copy(githubToken = token.trim(), gistId = gistId.trim())
        profileStore.saveCloudSyncConfig(updated)
        _uiState.update {
            it.copy(
                cloudSyncConfig = updated,
                settingsStatus = "Configuración de Nube guardada"
            )
        }
        if (updated.githubToken.isNotBlank()) {
            syncCloudNow(silent = false)
        }
    }

    private data class SyncReadResult(
        val profiles: List<UserProfile>,
        val data: ProfileData,
        val config: CloudSyncConfig
    )

    fun syncCloudNow(silent: Boolean = false) {
        val cfg = profileStore.getCloudSyncConfig()
        if (cfg.githubToken.isBlank()) {
            if (!silent) _uiState.update { it.copy(settingsStatus = "Ingresa tu Token de GitHub primero") }
            return
        }
        if (_uiState.value.isSyncingCloud) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingCloud = true) }
            val result = cloudSyncManager.syncWithCloud(cfg)
            val activePid = _uiState.value.activeProfile?.id
            val syncRead = withContext(Dispatchers.IO) {
                SyncReadResult(
                    profiles = profileStore.getProfiles(),
                    data = if (activePid != null) profileStore.getProfileData(activePid) else _uiState.value.profileData,
                    config = profileStore.getCloudSyncConfig()
                )
            }
            val refreshedActive = activePid?.let { id -> syncRead.profiles.firstOrNull { it.id == id } }
            if (activePid != null) {
                TvSoundFx.enabled = syncRead.data.uiSoundsEnabled
                XuperColors.applyPreset(AppThemePreset.fromId(syncRead.data.themePresetId))
            }
            _uiState.update {
                it.copy(
                    isSyncingCloud = false,
                    profiles = syncRead.profiles,
                    activeProfile = refreshedActive ?: it.activeProfile,
                    profileData = syncRead.data,
                    cloudSyncConfig = syncRead.config,
                    settingsStatus = if (!silent) result.message else it.settingsStatus
                )
            }
            if (refreshedActive?.isKids == true && _uiState.value.selectedTab != NavTab.KIDS) {
                selectTab(NavTab.KIDS)
            }
        }
    }

    fun toggleLanSyncServer() {
        val currentAddr = _uiState.value.lanSyncAddress
        if (currentAddr != null) {
            cloudSyncManager.stopLanSyncServer()
            _uiState.update { it.copy(lanSyncAddress = null, settingsStatus = "Servidor Wi-Fi LAN detenido") }
        } else {
            val addr = cloudSyncManager.startLanSyncServer(8765)
            _uiState.update {
                it.copy(
                    lanSyncAddress = addr,
                    settingsStatus = if (addr != null) "Wi-Fi Sync activo en $addr" else "No se detectó red Wi-Fi activa"
                )
            }
        }
    }

    fun syncWithLanPeer(peerAddress: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingCloud = true, settingsStatus = "Conectando por Wi-Fi a $peerAddress...") }
            val res = cloudSyncManager.syncWithLanPeer(peerAddress)
            val activePid = _uiState.value.activeProfile?.id
            val syncRead = withContext(Dispatchers.IO) {
                SyncReadResult(
                    profiles = profileStore.getProfiles(),
                    data = if (activePid != null) profileStore.getProfileData(activePid) else _uiState.value.profileData,
                    config = profileStore.getCloudSyncConfig()
                )
            }
            val refreshedActive = activePid?.let { id -> syncRead.profiles.firstOrNull { it.id == id } }
            if (activePid != null) {
                TvSoundFx.enabled = syncRead.data.uiSoundsEnabled
                XuperColors.applyPreset(AppThemePreset.fromId(syncRead.data.themePresetId))
            }
            _uiState.update {
                it.copy(
                    isSyncingCloud = false,
                    profiles = syncRead.profiles,
                    activeProfile = refreshedActive ?: it.activeProfile,
                    profileData = syncRead.data,
                    settingsStatus = res.message
                )
            }
            if (refreshedActive?.isKids == true && _uiState.value.selectedTab != NavTab.KIDS) {
                selectTab(NavTab.KIDS)
            }
        }
    }

    fun syncWithFirebaseCode(code: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingCloud = true, settingsStatus = "Sincronizando con Firebase Nube...") }
            val res = cloudSyncManager.syncWithFirebaseCode(code, pin)
            val activePid = _uiState.value.activeProfile?.id
            val syncRead = withContext(Dispatchers.IO) {
                SyncReadResult(
                    profiles = profileStore.getProfiles(),
                    data = if (activePid != null) profileStore.getProfileData(activePid) else _uiState.value.profileData,
                    config = profileStore.getCloudSyncConfig()
                )
            }
            val refreshedActive = activePid?.let { id -> syncRead.profiles.firstOrNull { it.id == id } }
            if (activePid != null) {
                TvSoundFx.enabled = syncRead.data.uiSoundsEnabled
                XuperColors.applyPreset(AppThemePreset.fromId(syncRead.data.themePresetId))
            }
            _uiState.update {
                it.copy(
                    isSyncingCloud = false,
                    profiles = syncRead.profiles,
                    activeProfile = refreshedActive ?: it.activeProfile,
                    profileData = syncRead.data,
                    cloudSyncConfig = syncRead.config,
                    settingsStatus = res.message
                )
            }
            if (refreshedActive?.isKids == true && _uiState.value.selectedTab != NavTab.KIDS) {
                selectTab(NavTab.KIDS)
            }
        }
    }

    fun installAddon(manifestUrl: String) {
        if (manifestUrl.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(settingsStatus = "Instalando Addon...") }
            val res = repo.addonManager.installAddon(manifestUrl)
            res.onSuccess { addon ->
                catalogCache.clear()
                _uiState.update {
                    it.copy(
                        installedAddons = repo.addonManager.getAddons(),
                        settingsStatus = "✓ Addon instalado: ${addon.name}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(settingsStatus = "Error al instalar Addon: ${err.message ?: "URL inválida"}")
                }
            }
        }
    }

    fun removeAddon(id: String) {
        repo.addonManager.removeAddon(id)
        catalogCache.clear()
        _uiState.update {
            it.copy(
                installedAddons = repo.addonManager.getAddons(),
                settingsStatus = "Addon eliminado."
            )
        }
    }

    // --- v4.2 Feature 2: Hero Auto-Preview ---

    fun toggleHeroAutoPreview() {
        val profile = _uiState.value.activeProfile ?: return
        val next = !_uiState.value.profileData.heroAutoPreview
        val updated = profileStore.setHeroAutoPreview(profile.id, next)
        _uiState.update {
            it.copy(
                profileData = updated,
                heroPreviewStream = if (!next) null else it.heroPreviewStream,
                heroPreviewContentId = if (!next) null else it.heroPreviewContentId,
                settingsStatus = if (next) "Vista previa automática en Hero activada" else "Vista previa automática desactivada"
            )
        }
    }

    fun requestHeroPreview(item: MediaItem) {
        val snap0 = _uiState.value
        val originTab = snap0.selectedTab
        val catalogTabs = setOf(NavTab.MOVIES, NavTab.SERIES, NavTab.ANIME, NavTab.KIDS)
        if (snap0.activeProfile == null || !snap0.profileData.heroAutoPreview || originTab !in catalogTabs) return
        if (snap0.heroPreviewContentId == item.contentId && snap0.heroPreviewStream != null) return
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            _uiState.update { it.copy(heroPreviewStream = null, heroPreviewContentId = null) }
            kotlinx.coroutines.delay(2_200L)
            val snapAfterDelay = _uiState.value
            if (snapAfterDelay.activeProfile == null ||
                !snapAfterDelay.profileData.heroAutoPreview ||
                snapAfterDelay.selectedTab != originTab ||
                snapAfterDelay.activePlayback != null ||
                snapAfterDelay.activeDetail != null ||
                snapAfterDelay.focusedMediaItem?.contentId != item.contentId
            ) {
                return@launch
            }
            try {
                val now = System.currentTimeMillis()
                val fastKey = if (!item.isSeries) streamCacheKey(item.source, item.contentId) else null
                val cachedFast = fastKey?.let { key ->
                    streamPrefetchCache[key]?.takeIf { now - it.first < STREAM_PREFETCH_TTL_MS }?.second
                }
                val stream = cachedFast ?: run {
                    val detail = detailCache[item.contentId]
                        ?: repo.getDetail(item).also { detailCache[item.contentId] = it }
                    coroutineContext.ensureActive()
                    val targetEp = detail.episodes.firstOrNull()
                    val epId = targetEp?.contentId ?: detail.contentId
                    val cacheKey = streamCacheKey(detail.source, epId)
                    val cachedDetailStream = streamPrefetchCache[cacheKey]
                        ?.takeIf { System.currentTimeMillis() - it.first < STREAM_PREFETCH_TTL_MS }
                        ?.second
                    cachedDetailStream ?: repo.resolveVod(
                        contentId = epId,
                        seriesContentId = if (detail.episodes.isNotEmpty()) detail.contentId else "",
                        title = detail.title,
                        source = detail.source,
                        episodeNumber = targetEp?.number ?: 1
                    ).also { resolved ->
                        streamPrefetchCache[cacheKey] = System.currentTimeMillis() to resolved
                    }
                }
                coroutineContext.ensureActive()
                val snapBeforeUpdate = _uiState.value
                if (snapBeforeUpdate.activeProfile != null &&
                    snapBeforeUpdate.profileData.heroAutoPreview &&
                    snapBeforeUpdate.selectedTab == originTab &&
                    snapBeforeUpdate.activePlayback == null &&
                    snapBeforeUpdate.activeDetail == null &&
                    snapBeforeUpdate.focusedMediaItem?.contentId == item.contentId
                ) {
                    _uiState.update { it.copy(heroPreviewStream = stream, heroPreviewContentId = item.contentId) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Silent fallback to static backdrop
            }
        }
    }

    fun clearHeroPreview() {
        previewJob?.cancel()
        if (_uiState.value.heroPreviewStream != null || _uiState.value.heroPreviewContentId != null) {
            _uiState.update { it.copy(heroPreviewStream = null, heroPreviewContentId = null) }
        }
    }

    // --- v4.2 Feature 3: Offline Downloads ---

    fun downloadMovieOrEpisode(detail: MediaDetail, episode: EpisodeItem? = null) {
        val downloadId = episode?.contentId ?: detail.contentId
        val existing = downloadManager.getEntry(downloadId)
        if (existing != null && existing.status == DownloadStatus.DOWNLOADING) return
        if (existing != null && existing.status == DownloadStatus.COMPLETED && File(existing.localPath).exists()) {
            _uiState.update { it.copy(error = null) }
            return
        }
        viewModelScope.launch {
            try {
                val stream = repo.resolveVod(
                    contentId = episode?.contentId ?: detail.contentId,
                    seriesContentId = detail.contentId,
                    title = if (episode != null) "${detail.title} • E${episode.number}" else detail.title,
                    source = detail.source,
                    episodeNumber = episode?.number ?: 1
                )
                val item = MediaItem(
                    contentId = detail.contentId,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    backdropUrl = detail.backdropUrl,
                    isSeries = detail.isSeries,
                    score = detail.score,
                    year = detail.year,
                    source = detail.source
                )
                val title = if (episode != null) "${detail.title} • E${episode.number}" else detail.title
                val subtitle = if (episode != null) "T${_uiState.value.selectedSeasonNumber}:E${episode.number} • ${episode.title}" else detail.year.ifBlank { "Película Offline" }
                downloadManager.startDownload(downloadId, item, title, subtitle, stream)
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "No se pudo iniciar descarga: ${e.message ?: "stream no disponible"}") }
            }
        }
    }

    fun cancelOrDeleteDownload(downloadId: String) {
        downloadManager.cancelOrDelete(downloadId)
    }

    fun playOfflineDownload(entry: OfflineDownloadEntry) {
        val file = File(entry.localPath)
        if (!file.exists()) {
            downloadManager.cancelOrDelete(entry.downloadId)
            _uiState.update { it.copy(error = "El archivo descargado ya no existe") }
            return
        }
        val resumeMs = getResumePositionMs(entry.item.contentId)
        _uiState.update {
            it.copy(
                activePlayback = ActivePlayback(
                    stream = ResolvedStream(
                        title = "${entry.title} (Offline)",
                        url = android.net.Uri.fromFile(file).toString(),
                        isLive = false,
                        isHls = false
                    ),
                    sourceItem = entry.item,
                    startPositionMs = resumeMs,
                    episodeLabel = entry.subtitle,
                    episodeContentId = if (entry.item.isSeries) entry.downloadId else ""
                )
            )
        }
    }

    // --- v4.2 Feature 4: Next Episode Silent Pre-Buffering ---

    fun prefetchNextEpisode() {
        val current = _uiState.value.activePlayback ?: return
        val nextEp = current.nextEpisode ?: return
        val detail = current.sourceDetail ?: return
        val cacheKey = streamCacheKey(detail.source, nextEp.contentId)
        val now = System.currentTimeMillis()
        if (streamPrefetchCache[cacheKey]?.let { now - it.first < STREAM_PREFETCH_TTL_MS } == true) return
        viewModelScope.launch {
            try {
                val seasonNum = _uiState.value.selectedSeasonNumber.coerceAtLeast(1)
                val stream = repo.resolveVod(
                    contentId = nextEp.contentId,
                    seriesContentId = detail.contentId,
                    title = "${detail.title} • T${seasonNum}:E${nextEp.number}",
                    source = detail.source,
                    episodeNumber = nextEp.number
                )
                coroutineContext.ensureActive()
                streamPrefetchCache[cacheKey] = System.currentTimeMillis() to stream
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {}
        }
    }

    // --- v4.2 Feature 5: User Reactions ("Me gustó / No es para mí") ---

    fun setRating(contentId: String, rating: Int) {
        val profile = _uiState.value.activeProfile ?: return
        val updated = profileStore.setRating(profile.id, contentId, rating)
        _uiState.update { it.copy(profileData = updated) }
    }

    fun getRating(contentId: String): Int =
        _uiState.value.profileData.ratings[contentId] ?: 0

    // --- v4.2 Feature 6: X-Ray Actor Filmography Search ---

    fun searchByActor(actorName: String) {
        val clean = actorName.trim()
        if (clean.isBlank()) return
        _uiState.update {
            it.copy(
                activeDetail = null,
                activePlayback = null,
                selectedTab = NavTab.SEARCH,
                searchQuery = clean,
                searchFilter = SearchFilter.ALL
            )
        }
        performSearch(clean)
    }

    // --- v4.3: Modo Jam (Watch Party tipo Rave con Firebase Realtime DB) ---

    fun createJamFromDetail(detail: MediaDetail, episode: EpisodeItem? = null, isPublic: Boolean = false) {
        playbackResolveJob?.cancel()
        previewJob?.cancel()
        playbackResolveJob = viewModelScope.launch {
            _uiState.update { it.copy(resolvingStream = true, error = null, jamError = null) }
            try {
                val seasonNum = _uiState.value.selectedSeasonNumber.coerceAtLeast(1)
                val targetEp = episode ?: if (detail.isSeries) detail.episodes.firstOrNull() else null
                val epIdx = if (targetEp != null) detail.episodes.indexOfFirst { it.contentId == targetEp.contentId } else -1
                val nextEp = if (epIdx >= 0) detail.episodes.getOrNull(epIdx + 1) else null

                val stream = repo.resolveVod(
                    contentId = targetEp?.contentId ?: detail.contentId,
                    seriesContentId = detail.contentId,
                    title = if (targetEp != null) "${detail.title} • T${seasonNum}:E${targetEp.number}" else detail.title,
                    source = detail.source,
                    episodeNumber = targetEp?.number ?: 1
                )
                coroutineContext.ensureActive()

                val hostName = _uiState.value.activeProfile?.name ?: "Anfitrión"
                val roomRes = jamManager.createRoom(
                    hostName = hostName,
                    contentId = detail.contentId,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    backdropUrl = detail.backdropUrl,
                    isSeries = detail.isSeries,
                    source = detail.source,
                    episodeContentId = targetEp?.contentId.orEmpty(),
                    seasonNumber = seasonNum,
                    episodeNumber = targetEp?.number ?: 0,
                    episodeTitle = targetEp?.title.orEmpty(),
                    streamUrl = stream.url,
                    isHls = stream.isHls,
                    startPositionMs = 0L,
                    isPublic = isPublic
                )

                roomRes.onFailure { err ->
                    coroutineContext.ensureActive()
                    _uiState.update { it.copy(resolvingStream = false, error = "No se pudo crear sala Jam: ${err.message}") }
                    return@launch
                }
                coroutineContext.ensureActive()

                val sourceItem = MediaItem(
                    contentId = detail.contentId,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    backdropUrl = detail.backdropUrl,
                    isSeries = detail.isSeries,
                    score = detail.score,
                    year = detail.year,
                    source = detail.source
                )
                val activeProfileId = _uiState.value.activeProfile?.id
                val initialUpdatedData = if (activeProfileId != null) {
                    profileStore.recordWatchProgress(
                        profileId = activeProfileId,
                        item = sourceItem,
                        positionMs = 0L,
                        durationMs = 0L,
                        episodeLabel = targetEp?.let { e -> "T${seasonNum}:E${e.number}" }.orEmpty(),
                        episodeContentId = targetEp?.contentId.orEmpty(),
                        seasonNumber = seasonNum,
                        episodeNumber = targetEp?.number ?: 0,
                        episodeTitle = targetEp?.title.orEmpty()
                    )
                } else _uiState.value.profileData
                coroutineContext.ensureActive()
                communityPulse.recordPlay(
                    id = detail.contentId,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    isSeries = detail.isSeries,
                    source = detail.source
                )
                _uiState.update {
                    it.copy(
                        resolvingStream = false,
                        profileData = initialUpdatedData,
                        activePlayback = ActivePlayback(
                            stream = stream,
                            sourceItem = sourceItem,
                            startPositionMs = 0L,
                            episodeLabel = targetEp?.let { e -> "T${seasonNum}:E${e.number}" }.orEmpty(),
                            episodeContentId = targetEp?.contentId.orEmpty(),
                            seasonNumber = seasonNum,
                            episodeNumber = targetEp?.number ?: 0,
                            episodeTitle = targetEp?.title.orEmpty(),
                            nextEpisode = nextEp,
                            sourceDetail = detail
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(resolvingStream = false, error = "Error creando Jam: ${e.message}") }
            }
        }
    }

    fun joinJamRoom(rawCode: String) {
        playbackResolveJob?.cancel()
        previewJob?.cancel()
        playbackResolveJob = viewModelScope.launch {
            _uiState.update { it.copy(isJoiningJam = true, jamError = null) }
            val userName = _uiState.value.activeProfile?.name ?: "Amigo"
            val res = jamManager.joinRoom(rawCode, userName)
            val room = res.getOrElse { err ->
                coroutineContext.ensureActive()
                _uiState.update { it.copy(isJoiningJam = false, jamError = err.message ?: "No se pudo unir a la sala") }
                return@launch
            }

            try {
                coroutineContext.ensureActive()
                val resolvedTitle = if (room.episodeNumber > 0) "${room.title} • T${room.seasonNumber}:E${room.episodeNumber}" else room.title
                val resolved = runCatching {
                    repo.resolveVod(
                        contentId = room.episodeContentId.ifBlank { room.contentId },
                        seriesContentId = room.contentId,
                        title = resolvedTitle,
                        source = room.source,
                        episodeNumber = room.episodeNumber.coerceAtLeast(1)
                    )
                }.getOrNull()
                coroutineContext.ensureActive()

                val stream = when {
                    room.streamUrl.isNotBlank() && resolved != null -> resolved.copy(
                        url = room.streamUrl,
                        backupUrls = (listOf(resolved.url) + resolved.backupUrls).distinct().filter { it != room.streamUrl }
                    )
                    room.streamUrl.isNotBlank() -> ResolvedStream(
                        title = resolvedTitle,
                        url = room.streamUrl,
                        isLive = false,
                        isHls = room.isHls
                    )
                    resolved != null -> resolved
                    else -> throw Exception("Stream no disponible")
                }
                val elapsed = if (room.isPlaying) (System.currentTimeMillis() - room.updatedAt).coerceIn(0L, 15_000L) else 0L
                val startPos = (room.positionMs + elapsed).coerceAtLeast(0L)
                val sourceItem = MediaItem(
                    contentId = room.contentId,
                    title = room.title,
                    posterUrl = room.posterUrl,
                    backdropUrl = room.backdropUrl,
                    isSeries = room.isSeries,
                    source = room.source
                )
                coroutineContext.ensureActive()
                _uiState.update {
                    it.copy(
                        isJoiningJam = false,
                        jamError = null,
                        activePlayback = ActivePlayback(
                            stream = stream,
                            sourceItem = sourceItem,
                            startPositionMs = startPos,
                            episodeLabel = if (room.episodeNumber > 0) "T${room.seasonNumber}:E${room.episodeNumber}" else "",
                            episodeContentId = room.episodeContentId,
                            seasonNumber = room.seasonNumber,
                            episodeNumber = room.episodeNumber,
                            episodeTitle = room.episodeTitle
                        )
                    )
                }
            } catch (e: CancellationException) {
                jamManager.leaveRoom()
                throw e
            } catch (e: Exception) {
                jamManager.leaveRoom()
                _uiState.update { it.copy(isJoiningJam = false, jamError = "No se pudo cargar el video de la sala: ${e.message}") }
            }
        }
    }

    private fun syncGuestToHostEpisode(room: JamRoomState) {
        viewModelScope.launch {
            try {
                val resolvedTitle = if (room.episodeNumber > 0) "${room.title} • T${room.seasonNumber}:E${room.episodeNumber}" else room.title
                val resolved = runCatching {
                    repo.resolveVod(
                        contentId = room.episodeContentId.ifBlank { room.contentId },
                        seriesContentId = room.contentId,
                        title = resolvedTitle,
                        source = room.source,
                        episodeNumber = room.episodeNumber.coerceAtLeast(1)
                    )
                }.getOrNull()

                val stream = when {
                    room.streamUrl.isNotBlank() && resolved != null -> resolved.copy(
                        url = room.streamUrl,
                        backupUrls = (listOf(resolved.url) + resolved.backupUrls).distinct().filter { it != room.streamUrl }
                    )
                    room.streamUrl.isNotBlank() -> ResolvedStream(
                        title = resolvedTitle,
                        url = room.streamUrl,
                        isLive = false,
                        isHls = room.isHls
                    )
                    resolved != null -> resolved
                    else -> throw Exception("Stream no disponible")
                }
                _uiState.update { s ->
                    val prevPb = s.activePlayback ?: return@update s
                    s.copy(
                        activePlayback = prevPb.copy(
                            stream = stream,
                            startPositionMs = room.positionMs,
                            episodeLabel = if (room.episodeNumber > 0) "T${room.seasonNumber}:E${room.episodeNumber}" else "",
                            episodeContentId = room.episodeContentId,
                            seasonNumber = room.seasonNumber,
                            episodeNumber = room.episodeNumber,
                            episodeTitle = room.episodeTitle
                        )
                    )
                }
            } catch (_: Exception) {}
        }
    }

    fun pushJamHostState(isPlaying: Boolean, positionMs: Long, speed: Float, force: Boolean = false) {
        jamManager.pushHostPlaybackState(isPlaying, positionMs, speed, force)
    }

    fun sendJamChat(text: String, isReaction: Boolean = false) {
        val sender = _uiState.value.activeProfile?.name ?: "Usuario"
        jamManager.sendChatMessage(sender, text, isReaction)
    }

    fun leaveJamRoom() {
        jamManager.leaveRoom()
    }

    fun refreshPublicJamRooms() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPublicJams = true) }
            val rooms = jamManager.fetchPublicRooms()
            _uiState.update { it.copy(publicJamRooms = rooms, isLoadingPublicJams = false) }
        }
    }

    fun submitCommunityRequest(
        type: String,
        title: String,
        note: String = "",
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val isTv = getApplication<Application>().packageManager
            .hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        viewModelScope.launch {
            val res = communityPulse.submitRequest(
                type = type,
                title = title,
                note = note,
                platform = if (isTv) "tv" else "mobile"
            )
            res.onSuccess {
                onDone(true, if (type == "report") "¡Reporte enviado! Gracias por ayudar." else "¡Pedido enviado a la comunidad!")
            }.onFailure { err ->
                onDone(false, "No se pudo enviar: ${err.message}")
            }
        }
    }
}
