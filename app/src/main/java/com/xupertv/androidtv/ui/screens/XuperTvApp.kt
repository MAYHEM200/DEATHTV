package com.xupertv.androidtv.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.xupertv.androidtv.R
import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.EpisodeItem
import com.xupertv.androidtv.data.model.LiveCategory
import com.xupertv.androidtv.data.download.DownloadStatus
import com.xupertv.androidtv.data.download.OfflineDownloadEntry
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.profile.EpisodeProgress
import com.xupertv.androidtv.data.profile.ProfileData
import com.xupertv.androidtv.data.profile.UserProfile
import com.xupertv.androidtv.data.profile.WatchHistoryEntry
import com.xupertv.androidtv.player.HeroAutoPreviewBox
import com.xupertv.androidtv.player.TvPlayerScreen
import com.xupertv.androidtv.ui.sound.TvSoundFx
import com.xupertv.androidtv.data.ai.SmartGenreChip
import com.xupertv.androidtv.data.ai.SmartMood
import com.xupertv.androidtv.data.live.EpgAndLiveHelper
import com.xupertv.androidtv.data.model.SeasonItem
import com.xupertv.androidtv.tv.AndroidTvIntegration
import com.xupertv.androidtv.ui.theme.AppThemePreset
import com.xupertv.androidtv.ui.theme.LocalDeviceUiMode
import com.xupertv.androidtv.ui.theme.XuperColors
import com.xupertv.androidtv.ui.viewmodel.CatalogSort
import com.xupertv.androidtv.ui.viewmodel.NavTab
import com.xupertv.androidtv.ui.viewmodel.SearchFilter
import com.xupertv.androidtv.ui.viewmodel.XuperUiState
import com.xupertv.androidtv.ui.viewmodel.XuperViewModel
import com.xupertv.androidtv.ui.viewmodel.YearFilter
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private fun Modifier.onTvSelectKey(onSelect: () -> Unit): Modifier =
    onPreviewKeyEvent { ev ->
        if (ev.type == KeyEventType.KeyDown) {
            when (ev.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    onSelect()
                    true
                }
                else -> false
            }
        } else {
            false
        }
    }

@Composable
fun XuperTvApp(
    initialSearchQuery: String? = null,
    vm: XuperViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showSplash by remember { mutableStateOf(initialSearchQuery.isNullOrBlank()) }

    LaunchedEffect(initialSearchQuery) {
        if (!initialSearchQuery.isNullOrBlank()) {
            showSplash = false
            vm.handleExternalSearchQuery(initialSearchQuery)
        }
    }

    Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 360),
        label = "splashToApp"
    ) { splashVisible ->
        if (splashVisible) {
            XuperSplashScreen(onFinished = { showSplash = false })
        } else if (state.activeProfile == null) {
            ProfilePickerScreen(
                profiles = state.profiles,
                errorMessage = state.error,
                onClearError = { vm.clearError() },
                onSelectProfile = { vm.selectProfile(it) },
                onCreateProfile = { name, color, isKids, pin, style -> vm.createProfile(name, color, isKids, pin, style) },
                onEditProfile = { id, name, color, isKids, pin, style -> vm.editProfile(id, name, color, isKids, pin, style) },
                onDeleteProfile = { id -> vm.deleteProfile(id) }
            )
        } else {
            val screenKey = when {
                state.activePlayback != null -> "player"
                state.activeDetail != null -> "detail_${state.activeDetail?.contentId}"
                else -> "main_${state.activeProfile?.id}"
            }

            AnimatedContent(
                targetState = screenKey,
                transitionSpec = {
                    fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                },
                label = "screenTransition"
            ) { target ->
                when {
                    target == "player" && state.activePlayback != null -> {
                        val playback = state.activePlayback!!
                        TvPlayerScreen(
                            stream = playback.stream,
                            startPositionMs = playback.startPositionMs,
                            liveChannels = state.liveChannels,
                            currentChannelCode = playback.currentChannelCode,
                            lastLiveChannel = state.lastLiveChannel,
                            nextEpisodeTitle = playback.nextEpisode?.let { "E${it.number}: ${it.title}" },
                            episodes = playback.sourceDetail?.episodes.orEmpty(),
                            currentEpisodeId = playback.episodeContentId,
                            watchedEpisodes = state.profileData.watchedEpisodes,
                            episodeProgress = state.profileData.episodeProgress,
                            castInfo = playback.sourceDetail?.cast.orEmpty(),
                            synopsisInfo = playback.sourceDetail?.description.orEmpty(),
                            subtitleSize = state.profileData.subtitleSize,
                            subtitleColor = state.profileData.subtitleColor,
                            preferredAudioLang = state.profileData.preferredAudioLang,
                            onUpdateSubtitlePrefs = { sz, col, lang -> vm.updateSubtitlePrefs(sz, col, lang) },
                            onPlayNextEpisode = if (playback.nextEpisode != null && playback.sourceDetail != null) {
                                { vm.playEpisode(playback.sourceDetail, playback.nextEpisode) }
                            } else null,
                            onSelectEpisode = if (playback.sourceDetail != null) {
                                { ep -> vm.playEpisode(playback.sourceDetail, ep) }
                            } else null,
                            onPrefetchNextEpisode = if (playback.nextEpisode != null) {
                                { vm.prefetchNextEpisode() }
                            } else null,
                            onZapChannel = { ch -> vm.playLiveChannel(ch) },
                            onSwapLastChannel = if (state.lastLiveChannel != null) { { vm.swapToLastLiveChannel() } } else null,
                            onMinimizePip = if (playback.stream.isLive) { { vm.minimizeLiveToPip() } } else null,
                            onSaveProgress = { pos, dur -> vm.savePlaybackCheckpoint(pos, dur) },
                            jamRoom = state.jamRoom,
                            onJamHostSync = { playing, pos, spd, force -> vm.pushJamHostState(playing, pos, spd, force) },
                            onJamSendChat = { txt, isReact -> vm.sendJamChat(txt, isReact) },
                            screensaverItems = (state.profileData.favorites + state.sections.flatMap { it.items }).distinctBy { it.contentId }.take(15),
                            onBack = { pos, dur -> vm.closePlayer(pos, dur) }
                        )
                    }
                    target.startsWith("detail_") && state.activeDetail != null -> {
                        val detail = state.activeDetail!!
                        val resumeMs = vm.getResumePositionMs(detail.contentId)
                        val historyEntry = vm.getHistoryEntry(detail.contentId, detail.title)
                        val relatedItems = remember(state.rawSections, state.sections, detail.contentId, state.profileData.ratings) {
                            com.xupertv.androidtv.data.ai.SmartCuratorEngine.recommendRelated(
                                detail = detail,
                                rawSections = state.rawSections.ifEmpty { state.sections },
                                ratings = state.profileData.ratings,
                                limit = 12
                            )
                        }
                        DetailScreen(
                            detail = detail,
                            relatedItems = relatedItems,
                            isFavorite = vm.isFavorite(detail.contentId),
                            userRating = vm.getRating(detail.contentId),
                            downloads = state.downloads,
                            resumePositionMs = resumeMs,
                            historyEntry = historyEntry,
                            episodeProgress = state.profileData.episodeProgress,
                            selectedSeasonNumber = state.selectedSeasonNumber,
                            watchedEpisodes = state.profileData.watchedEpisodes,
                            isDetailLoading = state.isDetailLoading,
                            resolving = state.resolvingStream,
                            error = state.error,
                            onBack = { vm.closeDetail() },
                            onToggleFavorite = { vm.toggleFavorite(detail) },
                            onSetRating = { r -> vm.setRating(detail.contentId, r) },
                            onDownloadMovie = { vm.downloadMovieOrEpisode(detail, null) },
                            onDownloadEpisode = { ep -> vm.downloadMovieOrEpisode(detail, ep) },
                            onPlayOfflineDownload = { entry -> vm.playOfflineDownload(entry) },
                            onSearchActor = { actor -> vm.searchByActor(actor) },
                            onCreateJam = { isPublic -> vm.createJamFromDetail(detail, null, isPublic) },
                            onReportBroken = { note, onDone -> vm.submitCommunityRequest("report", detail.title, note, onDone) },
                            onPlayMovie = { vm.playMovie(detail, resumeFromHistory = true) },
                            onPlayFromStart = { vm.playMovie(detail, resumeFromHistory = false) },
                            onPlayEpisode = { ep -> vm.playEpisode(detail, ep) },
                            onSelectSeason = { season -> vm.loadSeason(detail, season) },
                            onWatchTrailer = { AndroidTvIntegration.openTrailer(context, detail.title, detail.year) },
                            onSelectRelated = { item -> vm.openDetail(item) }
                        )
                    }
                    else -> {
                        MainShell(
                            state = state,
                            onSwitchProfile = { vm.switchProfile() },
                            onSelectTab = { vm.selectTab(it) },
                            onSetSort = { vm.setCatalogSort(it) },
                            onSetYearFilter = { vm.setYearFilter(it) },
                            onSetGenreFilter = { vm.setGenreFilter(it) },
                            onSetMoodFilter = { vm.setMoodFilter(it) },
                            onResetCatalogFilters = { vm.resetCatalogFilters() },
                            onRetryCatalog = { vm.loadCatalog(state.selectedTab.rootKey, forceRefresh = true) },
                            onItemFocused = { vm.onItemFocused(it) },
                            onOpenDetail = { vm.openDetail(it) },
                            onSelectLiveCategory = { vm.selectLiveCategory(it) },
                            onLiveFilterChange = { vm.updateLiveFilterQuery(it) },
                            onPlayLiveChannel = { vm.playLiveChannel(it) },
                            onToggleFavoriteChannel = { vm.toggleFavoriteChannel(it) },
                            onCheckLiveSignals = { vm.checkLiveSignals() },
                            onToggleHideDeadChannels = { vm.toggleHideDeadChannels() },
                            onAddChannelReminder = { ch -> vm.addChannelReminder(ch, 5) },
                            onDismissReminder = { vm.dismissReminderBanner() },
                            onQueryChange = { vm.updateSearchQuery(it) },
                            onSetSearchFilter = { vm.setSearchFilter(it) },
                            onSearch = { q -> vm.performSearch(q) },
                            onSelectTheme = { vm.setThemePreset(it) },
                            onSurpriseMe = { vm.surpriseMe() },
                            onExpandPip = { vm.expandPipToFullScreen() },
                            onClosePip = { vm.closePip() },
                            onToggleUiSounds = { vm.toggleUiSounds() },
                            onUpdateSubtitlePrefs = { sz, col, lang -> vm.updateSubtitlePrefs(sz, col, lang) },
                            onExportBackup = { vm.exportProfilesBackup() },
                            onImportBackup = { vm.importProfilesBackup() },
                            onCheckUpdates = { vm.checkForUpdates(silent = false) },
                            onInstallUpdate = { vm.installOtaUpdate() },
                            onDismissOtaBanner = { vm.dismissOtaBanner() },
                            onSavePin = { vm.updateCurrentProfilePin(it) },
                            onAddM3u = { name, url -> vm.addCustomM3u(name, url) },
                            onRemoveM3u = { vm.removeCustomM3u(it) },
                            onRunDiagnostics = { vm.runDiagnostics() },
                            onRemoveHistory = { vm.removeFromHistory(it) },
                            onClearHistory = { vm.clearCurrentHistory() },
                            onClearCache = { vm.clearCatalogCache() },
                            onRequestHeroPreview = { vm.requestHeroPreview(it) },
                            onToggleHeroAutoPreview = { vm.toggleHeroAutoPreview() },
                            onPlayOfflineDownload = { vm.playOfflineDownload(it) },
                            onDeleteOfflineDownload = { vm.cancelOrDeleteDownload(it) },
                            onSaveCloudSync = { token, gist -> vm.saveCloudSyncConfig(token, gist) },
                            onSyncCloudNow = { vm.syncCloudNow(silent = false) },
                            onToggleLanSync = { vm.toggleLanSyncServer() },
                            onSyncLanPeer = { vm.syncWithLanPeer(it) },
                            onSyncFirebaseCode = { code, pin -> vm.syncWithFirebaseCode(code, pin) },
                            onInstallAddon = { vm.installAddon(it) },
                            onRemoveAddon = { vm.removeAddon(it) },
                            onJoinJam = { vm.joinJamRoom(it) },
                            onRefreshPublicJams = { vm.refreshPublicJamRooms() },
                            onSubmitCommunityRequest = { t, title, note, cb -> vm.submitCommunityRequest(t, title, note, cb) },
                            onSelectProfile = { vm.selectProfile(it) },
                            onCreateProfile = { name, color, isKids, pin, style -> vm.createProfile(name, color, isKids, pin, style) },
                            onEditProfile = { id, name, color, isKids, pin, style -> vm.editProfile(id, name, color, isKids, pin, style) },
                            onDeleteProfile = { id -> vm.deleteProfile(id) },
                            onClearError = { vm.clearError() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    state: XuperUiState,
    onSwitchProfile: () -> Unit,
    onSelectTab: (NavTab) -> Unit,
    onSetSort: (CatalogSort) -> Unit,
    onSetYearFilter: (YearFilter) -> Unit,
    onSetGenreFilter: (String) -> Unit,
    onSetMoodFilter: (SmartMood) -> Unit,
    onResetCatalogFilters: () -> Unit,
    onRetryCatalog: () -> Unit,
    onItemFocused: (MediaItem) -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    onSelectLiveCategory: (String) -> Unit,
    onLiveFilterChange: (String) -> Unit,
    onPlayLiveChannel: (LiveChannel) -> Unit,
    onToggleFavoriteChannel: (LiveChannel) -> Unit,
    onCheckLiveSignals: () -> Unit,
    onToggleHideDeadChannels: () -> Unit,
    onAddChannelReminder: (LiveChannel) -> Unit,
    onDismissReminder: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSetSearchFilter: (SearchFilter) -> Unit,
    onSearch: (String?) -> Unit,
    onSelectTheme: (AppThemePreset) -> Unit,
    onSurpriseMe: () -> Unit,
    onExpandPip: () -> Unit,
    onClosePip: () -> Unit,
    onToggleUiSounds: () -> Unit,
    onUpdateSubtitlePrefs: (String?, String?, String?) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissOtaBanner: () -> Unit,
    onSavePin: (String) -> Unit,
    onAddM3u: (String, String) -> Unit,
    onRemoveM3u: (String) -> Unit,
    onRunDiagnostics: () -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit,
    onRequestHeroPreview: (MediaItem) -> Unit,
    onToggleHeroAutoPreview: () -> Unit,
    onPlayOfflineDownload: (OfflineDownloadEntry) -> Unit,
    onDeleteOfflineDownload: (String) -> Unit,
    onSaveCloudSync: (String, String) -> Unit,
    onSyncCloudNow: () -> Unit,
    onToggleLanSync: () -> Unit,
    onSyncLanPeer: (String) -> Unit,
    onSyncFirebaseCode: (String, String) -> Unit,
    onInstallAddon: (String) -> Unit,
    onRemoveAddon: (String) -> Unit,
    onJoinJam: (String) -> Unit,
    onRefreshPublicJams: () -> Unit,
    onSubmitCommunityRequest: (String, String, String, (Boolean, String) -> Unit) -> Unit,
    onSelectProfile: (UserProfile) -> Unit,
    onCreateProfile: (name: String, colorHex: Long, isKids: Boolean, pin: String, avatarStyle: String) -> Unit,
    onEditProfile: (profileId: String, name: String, colorHex: Long, isKids: Boolean, pin: String, avatarStyle: String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onClearError: () -> Unit
) {
    val deviceUi = LocalDeviceUiMode.current
    val contentFocusRequester = remember { FocusRequester() }
    var railExpanded by remember { mutableStateOf(false) }
    var lastActivityMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var showScreensaver by remember { mutableStateOf(false) }
    val homeTab = if (state.activeProfile?.isKids == true) NavTab.KIDS else NavTab.MOVIES

    BackHandler(enabled = railExpanded || state.selectedTab != homeTab) {
        if (railExpanded) {
            railExpanded = false
        } else {
            onSelectTab(homeTab)
        }
    }

    LaunchedEffect(deviceUi.isTv, state.activeProfile?.id) {
        if (deviceUi.isTv) {
            try {
                contentFocusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(lastActivityMs, state.activePlayback) {
        if (state.activePlayback == null) {
            delay(90_000L)
            if (System.currentTimeMillis() - lastActivityMs >= 89_000L) {
                showScreensaver = true
            }
        }
    }

    val focusManager = LocalFocusManager.current
    val moveFocusToContent: () -> Unit = {
        val moved = try {
            contentFocusRequester.requestFocus()
            true
        } catch (_: Exception) {
            false
        }
        // Fallback: if the target poster isn't composed yet, use native D-pad traversal to the right
        if (!moved) {
            focusManager.moveFocus(FocusDirection.Right)
        }
    }

    // Dynamic Ambient Glow tint derived smoothly from focused media title
    val ambientPalette = remember {
        listOf(
            Color(0xFF22070B), // Crimson cinema
            Color(0xFF1A0B24), // Deep violet
            Color(0xFF0A1926), // Midnight blue
            Color(0xFF211207), // Warm amber dark
            Color(0xFF091E19)  // Deep emerald
        )
    }
    val targetGlow = remember(state.focusedMediaItem?.contentId) {
        val hash = abs((state.focusedMediaItem?.contentId ?: "xuper_default").hashCode())
        ambientPalette[hash % ambientPalette.size]
    }
    val animatedGlow by animateColorAsState(
        targetValue = targetGlow,
        animationSpec = tween(650),
        label = "ambientGlow"
    )

    val isPhone = deviceUi.isPhone
    val topBarHeight = if (deviceUi.isLandscape) 48.dp else 58.dp
    val bottomBarHeight = if (deviceUi.isLandscape) 54.dp else 62.dp

    val shellContent: @Composable BoxScope.() -> Unit = {
        when (state.selectedTab) {
            NavTab.LIVE -> LiveTvContent(
                categories = state.liveCategories,
                selectedCategoryId = state.selectedLiveCategoryId,
                channels = state.liveChannels,
                favoriteChannelCodes = state.profileData.favoriteChannels.map { it.channelCode }.toSet(),
                deadChannelCodes = state.deadChannelCodes,
                hideDeadChannels = state.hideDeadChannels,
                isCheckingSignals = state.isCheckingSignals,
                filterQuery = state.liveFilterQuery,
                isLoading = state.isLoading,
                error = state.error,
                firstFocusRequester = contentFocusRequester,
                onSelectCategory = onSelectLiveCategory,
                onFilterChange = onLiveFilterChange,
                onSelectChannel = onPlayLiveChannel,
                onToggleFavoriteChannel = onToggleFavoriteChannel,
                onCheckSignals = onCheckLiveSignals,
                onToggleHideDead = onToggleHideDeadChannels,
                onAddReminder = onAddChannelReminder
            )

            NavTab.JAM -> JamLobbyContent(
                profileName = state.activeProfile?.name ?: "Perfil",
                isJoining = state.isJoiningJam,
                error = state.jamError,
                publicRooms = state.publicJamRooms,
                isLoadingPublicRooms = state.isLoadingPublicJams,
                firstFocusRequester = contentFocusRequester,
                onRefreshPublicRooms = onRefreshPublicJams,
                onJoinJam = onJoinJam
            )

            NavTab.MY_LIST -> MyListContent(
                profileName = state.activeProfile?.name ?: "Perfil",
                profileData = state.profileData,
                downloads = state.downloads,
                firstFocusRequester = contentFocusRequester,
                onOpenItem = onOpenDetail,
                onPlayChannel = onPlayLiveChannel,
                onToggleFavoriteChannel = onToggleFavoriteChannel,
                onPlayOfflineDownload = onPlayOfflineDownload,
                onDeleteOfflineDownload = onDeleteOfflineDownload,
                onRemoveHistory = onRemoveHistory
            )

            NavTab.SEARCH -> SearchContent(
                query = state.searchQuery,
                recentSearches = state.profileData.recentSearches,
                results = state.searchResults,
                liveResults = state.searchLiveResults,
                searchFilter = state.searchFilter,
                favoriteChannelCodes = state.profileData.favoriteChannels.map { it.channelCode }.toSet(),
                isLoading = state.isLoading,
                error = state.error,
                firstFocusRequester = contentFocusRequester,
                onQueryChange = onQueryChange,
                onSetFilter = onSetSearchFilter,
                onSearch = { onSearch(null) },
                onPickRecent = { onSearch(it) },
                onSelectItem = onOpenDetail,
                onSelectLiveChannel = onPlayLiveChannel,
                onToggleFavoriteChannel = onToggleFavoriteChannel
            )

            NavTab.SETTINGS -> SettingsScreen(
                activeProfile = state.activeProfile,
                profileData = state.profileData,
                diagnostics = state.diagnostics,
                isRunningDiagnostics = state.isRunningDiagnostics,
                statusMessage = state.settingsStatus,
                otaDownloadUrl = state.otaDownloadUrl,
                isCheckingOta = state.isCheckingOta,
                cloudSyncConfig = state.cloudSyncConfig,
                isSyncingCloud = state.isSyncingCloud,
                lanSyncAddress = state.lanSyncAddress,
                firstFocusRequester = contentFocusRequester,
                onSelectTheme = onSelectTheme,
                onToggleUiSounds = onToggleUiSounds,
                onToggleHeroAutoPreview = onToggleHeroAutoPreview,
                onUpdateSubtitlePrefs = onUpdateSubtitlePrefs,
                onSaveCloudSync = onSaveCloudSync,
                onSyncCloudNow = onSyncCloudNow,
                onToggleLanSync = onToggleLanSync,
                onSyncLanPeer = onSyncLanPeer,
                onSyncFirebaseCode = onSyncFirebaseCode,
                installedAddons = state.installedAddons,
                onInstallAddon = onInstallAddon,
                onRemoveAddon = onRemoveAddon,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onCheckUpdates = onCheckUpdates,
                onInstallUpdate = onInstallUpdate,
                onSavePin = onSavePin,
                onAddM3u = onAddM3u,
                onRemoveM3u = onRemoveM3u,
                onRunDiagnostics = onRunDiagnostics,
                onClearHistory = onClearHistory,
                onClearCache = onClearCache,
                profiles = state.profiles,
                profileError = state.error,
                onClearProfileError = onClearError,
                onSelectProfile = onSelectProfile,
                onCreateProfile = onCreateProfile,
                onEditProfile = onEditProfile,
                onDeleteProfile = onDeleteProfile,
                onOpenProfilePicker = onSwitchProfile,
                onlineUsersCount = state.onlineUsersCount,
                onSubmitCommunityRequest = onSubmitCommunityRequest
            )

            else -> CatalogContent(
                title = state.selectedTab.label,
                sections = state.sections,
                history = state.profileData.history,
                ratings = state.profileData.ratings,
                communityTrending = state.communityTrending,
                heroPreviewStream = state.heroPreviewStream,
                heroPreviewContentId = state.heroPreviewContentId,
                focusedItem = state.focusedMediaItem,
                catalogSort = state.catalogSort,
                yearFilter = state.yearFilter,
                availableGenres = state.availableGenres,
                selectedGenreId = state.selectedGenreId,
                genreCounts = state.genreCounts,
                selectedMood = state.selectedMood,
                isLoading = state.isLoading,
                error = state.error,
                firstFocusRequester = contentFocusRequester,
                onSetSort = onSetSort,
                onSetYearFilter = onSetYearFilter,
                onSetGenreFilter = onSetGenreFilter,
                onSetMoodFilter = onSetMoodFilter,
                onResetFilters = onResetCatalogFilters,
                onSurpriseMe = onSurpriseMe,
                onRetry = onRetryCatalog,
                onItemFocused = onItemFocused,
                onRequestHeroPreview = onRequestHeroPreview,
                onSelectItem = onOpenDetail,
                onRemoveHistory = onRemoveHistory
            )
        }

        // Sleek floating OTA Update Toast (never blocks full screen; auto-hides after 18s if idle)
        if (!state.otaDownloadUrl.isNullOrBlank() && !state.otaBannerDismissed && state.triggeredReminder == null) {
            LaunchedEffect(state.otaLatestVersion, state.otaDownloadProgress) {
                if (state.otaDownloadProgress == null) {
                    delay(18_000L)
                    onDismissOtaBanner()
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xF512121A),
                border = BorderStroke(1.5.dp, XuperColors.GoldPrimary),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .align(if (deviceUi.isCompactPhone) Alignment.BottomCenter else Alignment.BottomEnd)
                    .padding(
                        start = if (deviceUi.isCompactPhone) 14.dp else 0.dp,
                        end = if (deviceUi.isCompactPhone) 14.dp else 24.dp,
                        bottom = if (deviceUi.isCompactPhone) 74.dp else 24.dp
                    )
                    .then(if (deviceUi.isCompactPhone) Modifier.fillMaxWidth() else Modifier.width(420.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "🚀 Actualización DEATH TV v${state.otaLatestVersion.orEmpty()}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val pct = state.otaDownloadProgress
                            if (pct != null) {
                                Text("Descargando paquete APK: $pct%", color = XuperColors.GoldHighlight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            } else if (state.otaReleaseNotes.isNotBlank()) {
                                Text(state.otaReleaseNotes, color = XuperColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF232330))
                                .clickable { onDismissOtaBanner() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                    val pct = state.otaDownloadProgress
                    if (pct != null) {
                        LinearProgressIndicator(
                            progress = { (pct / 100f).coerceIn(0.02f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFF10B981),
                            trackColor = Color(0x33FFFFFF)
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvFocusButton(
                                onClick = { if (!state.isCheckingOta) onInstallUpdate() },
                                containerColor = Color(0xFF059669),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Actualizar ahora", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            TvFocusButton(
                                onClick = onDismissOtaBanner,
                                containerColor = XuperColors.SurfaceElevated,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Más tarde", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Triggered Live Channel Reminder Banner
        val rem = state.triggeredReminder
        if (rem != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xEE14141C),
                border = BorderStroke(1.5.dp, XuperColors.GoldPrimary),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            ) {
                val remActions: @Composable () -> Unit = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvFocusButton(
                            onClick = { onPlayLiveChannel(rem.channel) },
                            containerColor = XuperColors.GoldPrimary,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("Ir al canal", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        TvFocusButton(
                            onClick = onDismissReminder,
                            containerColor = XuperColors.SurfaceElevated,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("Cerrar", color = Color.White, fontSize = 12.sp) }
                    }
                }
                if (deviceUi.isCompactPhone) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🔔 ¡Empieza en ${rem.channel.name}!", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        remActions()
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "🔔 ¡Empieza en ${rem.channel.name}!",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        remActions()
                    }
                }
            }
        }

        // Floating Live TV PiP Player at Bottom-Right
        val pip = state.pipPlayback
        if (pip != null) {
            FloatingPipLivePlayer(
                stream = pip.stream,
                onExpand = onExpandPip,
                onClose = onClosePip,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 12.dp, end = 8.dp)
            )
        }

        if (state.resolvingStream) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(XuperColors.SurfaceCard, RoundedCornerShape(16.dp))
                        .border(1.dp, XuperColors.GoldPrimary, RoundedCornerShape(16.dp))
                        .padding(horizontal = 32.dp, vertical = 24.dp)
                ) {
                    CircularProgressIndicator(color = XuperColors.GoldPrimary)
                    Spacer(Modifier.height(14.dp))
                    Text("Preparando señal HD...", color = XuperColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XuperColors.BgCanvas)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastActivityMs = System.currentTimeMillis()
                    }
                }
            }
            .onPreviewKeyEvent {
                lastActivityMs = System.currentTimeMillis()
                if (showScreensaver) {
                    showScreensaver = false
                    true
                } else {
                    false
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(animatedGlow, XuperColors.BgCanvas, XuperColors.BgBlack)
                    )
                )
        ) {
            if (isPhone) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = topBarHeight, bottom = bottomBarHeight)
                        .focusGroup()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    content = shellContent
                )

                // Phone Top Bar (DEATH TV brand + Anime/Kids quick pills + Settings + Profile)
                MobileTopBar(
                    activeProfile = state.activeProfile,
                    selectedTab = state.selectedTab,
                    onlineUsersCount = state.onlineUsersCount,
                    barHeight = topBarHeight,
                    onSelectTab = onSelectTab,
                    onSwitchProfile = onSwitchProfile,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
                // Phone Bottom Navigation Bar
                MobileBottomNavBar(
                    isKids = state.activeProfile?.isKids == true,
                    selectedTab = state.selectedTab,
                    barHeight = bottomBarHeight,
                    onSelectTab = onSelectTab,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 88.dp)
                ) {
                    TvTopUtilityBar(
                        activeThemeLabel = AppThemePreset.fromId(state.profileData.themePresetId).label,
                        selectedTab = state.selectedTab,
                        onlineUsersCount = state.onlineUsersCount,
                        onOpenLive = { onSelectTab(if (state.selectedTab == NavTab.LIVE) NavTab.MOVIES else NavTab.LIVE) },
                        onOpenSearch = { onSelectTab(NavTab.SEARCH) },
                        onOpenSettings = { onSelectTab(NavTab.SETTINGS) },
                        onSwitchProfile = onSwitchProfile,
                        modifier = Modifier.padding(top = 12.dp, start = 18.dp, end = 24.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .focusGroup()
                            .onFocusChanged { if (it.hasFocus) railExpanded = false }
                            .padding(top = 10.dp, start = 18.dp, end = 24.dp, bottom = 12.dp),
                        content = shellContent
                    )
                }

                // Lightweight overlay scrim when rail is expanded (zero content relayout)
                if (railExpanded) {
                    val scrimInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 206.dp)
                            .background(Color(0x66000000))
                            .clickable(interactionSource = scrimInteraction, indication = null) {
                                railExpanded = false
                            }
                    )
                }

                // Floating overlay NavRail: never resizes or re-measures catalog content
                TvNavRail(
                    activeProfile = state.activeProfile,
                    selectedTab = state.selectedTab,
                    expanded = railExpanded,
                    onRailFocusChanged = { hasFocus -> if (hasFocus) railExpanded = true },
                    onSelectTab = onSelectTab,
                    onEnterContent = moveFocusToContent,
                    onSwitchProfile = onSwitchProfile
                )
            }
        }

        if (showScreensaver) {
            CinemaScreensaverOverlay(
                items = state.sections.flatMap { it.items }.take(15),
                onDismiss = {
                    showScreensaver = false
                    lastActivityMs = System.currentTimeMillis()
                }
            )
        }
    }
}

@Composable
private fun MobileTopBar(
    activeProfile: UserProfile?,
    selectedTab: NavTab,
    onlineUsersCount: Int = 0,
    barHeight: androidx.compose.ui.unit.Dp = 58.dp,
    onSelectTab: (NavTab) -> Unit,
    onSwitchProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deviceUi = LocalDeviceUiMode.current
    val compactBrand = deviceUi.isCompactPhone
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(barHeight)
            .background(Color(0xF00B0B10))
            .border(width = 1.dp, color = Color(0xFF1F1F28))
            .padding(horizontal = if (compactBrand) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compactBrand) 2.dp else 4.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.death_tv_logo),
            contentDescription = "DEATH TV",
            modifier = Modifier.size(if (compactBrand) 22.dp else 26.dp)
        )
        Text(
            "DEATH",
            color = Color.White,
            fontSize = if (compactBrand) 12.sp else 15.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = if (compactBrand) 0.5.sp else 1.2.sp,
            maxLines = 1,
            softWrap = false
        )
        Text(
            "TV",
            color = XuperColors.GoldPrimary,
            fontSize = if (compactBrand) 12.sp else 15.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false
        )
        if (onlineUsersCount > 0) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0x2210B981),
                border = BorderStroke(1.dp, Color(0x5510B981)),
                modifier = Modifier.padding(start = 4.dp)
            ) {
                Text(
                    text = "● $onlineUsersCount",
                    color = Color(0xFF34D399),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (activeProfile?.isKids != true) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectTab(NavTab.ANIME) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selectedTab == NavTab.ANIME) XuperColors.GoldPrimary else Color(0xFF1B1B24))
                        .padding(horizontal = if (compactBrand) 8.dp else 10.dp, vertical = 7.dp)
                ) {
                    Text("Anime", color = Color.White, fontSize = if (compactBrand) 10.sp else 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectTab(NavTab.KIDS) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selectedTab == NavTab.KIDS) XuperColors.GoldPrimary else Color(0xFF1B1B24))
                        .padding(horizontal = if (compactBrand) 8.dp else 10.dp, vertical = 7.dp)
                ) {
                    Text("Kids", color = Color.White, fontSize = if (compactBrand) 10.sp else 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable { onSelectTab(NavTab.SETTINGS) },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (compactBrand) 32.dp else 34.dp)
                    .clip(CircleShape)
                    .background(if (selectedTab == NavTab.SETTINGS) XuperColors.GoldPrimary else Color(0xFF1B1B24)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = Color.White, modifier = Modifier.size(if (compactBrand) 17.dp else 18.dp))
            }
        }
        if (activeProfile != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onSwitchProfile),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compactBrand) 32.dp else 34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(activeProfile.colorHex)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(activeProfile.name.take(1).uppercase(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun MobileBottomNavBar(
    isKids: Boolean,
    selectedTab: NavTab,
    barHeight: androidx.compose.ui.unit.Dp = 62.dp,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = remember(isKids) {
        if (isKids) {
            listOf(NavTab.KIDS, NavTab.MY_LIST, NavTab.SEARCH, NavTab.SETTINGS)
        } else {
            listOf(NavTab.MOVIES, NavTab.SERIES, NavTab.LIVE, NavTab.JAM, NavTab.MY_LIST, NavTab.SEARCH)
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(barHeight)
            .background(Color(0xF50B0B10))
            .border(width = 1.dp, color = Color(0xFF1F1F28))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        tabs.forEach { tab ->
            val selected = tab == selectedTab
            val icon = when (tab) {
                NavTab.MOVIES -> Icons.Default.Movie
                NavTab.SERIES -> Icons.Default.Tv
                NavTab.ANIME -> Icons.Default.Animation
                NavTab.KIDS -> Icons.Default.ChildCare
                NavTab.LIVE -> Icons.Default.LiveTv
                NavTab.JAM -> Icons.Default.Person
                NavTab.MY_LIST -> Icons.Default.Bookmark
                NavTab.SEARCH -> Icons.Default.Search
                NavTab.SETTINGS -> Icons.Default.Settings
            }
            val shortLabel = when (tab) {
                NavTab.MOVIES -> "Cine"
                NavTab.LIVE -> "TV"
                NavTab.MY_LIST -> "Lista"
                else -> tab.label
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = shortLabel,
                    tint = if (selected) XuperColors.GoldPrimary else XuperColors.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = shortLabel,
                    color = if (selected) Color.White else XuperColors.TextSecondary,
                    fontSize = 9.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TvTopUtilityBar(
    activeThemeLabel: String,
    selectedTab: NavTab,
    onlineUsersCount: Int = 0,
    onOpenLive: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left: Brand + Active Theme Pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xCC121218))
                .border(1.dp, XuperColors.GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.death_tv_logo),
                contentDescription = "DEATH TV",
                modifier = Modifier.size(18.dp)
            )
            Text("DEATH TV", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("•", color = XuperColors.GoldPrimary, fontSize = 12.sp)
            Text(activeThemeLabel, color = XuperColors.GoldHighlight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (onlineUsersCount > 0) {
                Text("•", color = Color(0xFF34D399), fontSize = 12.sp)
                Text("● $onlineUsersCount en línea", color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Mode Switcher Pill (Videoteca & TV)
        val modeInteraction = remember { MutableInteractionSource() }
        val modeFocused by modeInteraction.collectIsFocusedAsState()
        Surface(
            onClick = onOpenLive,
            interactionSource = modeInteraction,
            modifier = Modifier.onTvSelectKey(onOpenLive),
            shape = RoundedCornerShape(999.dp),
            color = Color.Transparent,
            border = BorderStroke(if (modeFocused) 2.dp else 1.dp, if (modeFocused) Color.White else XuperColors.GoldHighlight.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .background(Brush.horizontalGradient(listOf(XuperColors.GoldPrimary, XuperColors.GoldWarm)))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (selectedTab == NavTab.LIVE) Icons.Default.Movie else Icons.Default.LiveTv,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (selectedTab == NavTab.LIVE) "Volver a Videoteca" else "Videoteca & TV",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(Modifier.weight(1f))

        // Right: Minimalist Icon Utility Actions + Wi-Fi + Colombia Clock
        TopIconPill(icon = Icons.Default.Search, contentDesc = "Buscar", active = selectedTab == NavTab.SEARCH, onClick = onOpenSearch)
        TopIconPill(icon = Icons.Default.Settings, contentDesc = "Ajustes", active = selectedTab == NavTab.SETTINGS, onClick = onOpenSettings)
        TopIconPill(icon = Icons.Default.Person, contentDesc = "Perfiles", active = false, onClick = onSwitchProfile)

        Box(modifier = Modifier.width(1.dp).height(18.dp).background(Color(0x33FFFFFF)))
        Icon(Icons.Default.Wifi, contentDescription = "Conectado", tint = XuperColors.TextSecondary, modifier = Modifier.size(18.dp))
        LiveColombiaClock()
    }
}

@Composable
private fun TopIconPill(
    icon: ImageVector,
    contentDesc: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier.size(36.dp).onTvSelectKey(onClick),
        shape = CircleShape,
        color = when {
            focused -> XuperColors.GoldPrimary
            active -> XuperColors.GoldBadgeBg
            else -> Color(0x6616161E)
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) Color.White else if (active) XuperColors.GoldPrimary else Color(0x28FFFFFF)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDesc, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun TvNavRail(
    activeProfile: UserProfile?,
    selectedTab: NavTab,
    expanded: Boolean,
    onRailFocusChanged: (Boolean) -> Unit,
    onSelectTab: (NavTab) -> Unit,
    onEnterContent: () -> Unit,
    onSwitchProfile: () -> Unit
) {
    val isKidsProfile = activeProfile?.isKids == true
    val tabRequesters = remember { NavTab.entries.associateWith { FocusRequester() } }
    var wasRailFocused by remember { mutableStateOf(false) }

    val railWidth = if (expanded) 204.dp else 72.dp
    val showLabels = expanded

    Column(
        modifier = Modifier
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp)
            .width(railWidth)
            .fillMaxHeight()
            .shadow(if (expanded) 24.dp else 6.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .focusProperties {
                onEnter = {
                    if (!wasRailFocused) {
                        tabRequesters[selectedTab]?.requestFocus()
                    }
                }
            }
            .onFocusChanged {
                wasRailFocused = it.hasFocus
                onRailFocusChanged(it.hasFocus)
            }
            .focusGroup()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF5151314), Color(0xF50E0D10), Color(0xF509080A))
                )
            )
            .border(width = 1.dp, color = XuperColors.GoldPrimary.copy(alpha = 0.28f), shape = RoundedCornerShape(20.dp))
            .padding(vertical = 14.dp, horizontal = if (showLabels) 12.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = if (showLabels) Alignment.Start else Alignment.CenterHorizontally
    ) {
        @Composable
        fun RailGroupLabel(text: String) {
            if (showLabels) {
                Text(
                    text = text,
                    color = XuperColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 2.dp)
                )
            }
        }

        @Composable
        fun RailTabRow(tab: NavTab, customLabel: String, icon: ImageVector) {
            TvNavItem(
                label = customLabel,
                icon = icon,
                selected = tab == selectedTab,
                expanded = showLabels,
                modifier = Modifier.focusRequester(tabRequesters.getValue(tab)),
                onFocused = {
                    if (wasRailFocused && tab != selectedTab) onSelectTab(tab)
                },
                onActivate = {
                    if (tab != selectedTab) onSelectTab(tab)
                    onEnterContent()
                }
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = if (showLabels) Alignment.Start else Alignment.CenterHorizontally
        ) {
            if (!isKidsProfile) {
                RailGroupLabel("En vivo")
                RailTabRow(NavTab.LIVE, "TV", Icons.Default.LiveTv)
                RailTabRow(NavTab.JAM, "JAM", Icons.Default.Person)

                RailGroupLabel("Explorar")
                RailTabRow(NavTab.MOVIES, "PELÍCULAS", Icons.Default.Movie)
                RailTabRow(NavTab.SERIES, "SERIES", Icons.Default.Tv)
                RailTabRow(NavTab.KIDS, "KIDS", Icons.Default.ChildCare)
                RailTabRow(NavTab.ANIME, "ANIME", Icons.Default.Animation)
            } else {
                RailGroupLabel("Kids")
                RailTabRow(NavTab.KIDS, "INFANTIL", Icons.Default.ChildCare)
            }

            RailGroupLabel("Tu biblioteca")
            RailTabRow(NavTab.MY_LIST, "HISTORIAL", Icons.Default.Bookmark)
            RailTabRow(NavTab.SEARCH, "BUSCAR", Icons.Default.Search)
            RailTabRow(NavTab.SETTINGS, "AJUSTES", Icons.Default.Settings)
        }

        if (activeProfile != null) {
            val interactionSource = remember { MutableInteractionSource() }
            val focused by interactionSource.collectIsFocusedAsState()
            Surface(
                onClick = onSwitchProfile,
                interactionSource = interactionSource,
                modifier = Modifier
                    .fillMaxWidth()
                    .onTvSelectKey(onSwitchProfile),
                shape = RoundedCornerShape(12.dp),
                color = if (focused) XuperColors.SurfaceElevated else Color(0x8816161C),
                border = BorderStroke(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) XuperColors.FocusWhite else XuperColors.BorderSubtle
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (showLabels) 10.dp else 6.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (showLabels) Arrangement.spacedBy(10.dp) else Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(activeProfile.colorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(activeProfile.name.take(1).uppercase(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                    if (showLabels) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeProfile.name, color = XuperColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            Text("Cambiar perfil", color = XuperColors.TextMuted, fontSize = 10.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit,
    onActivate: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(focused) {
        if (focused) {
            TvSoundFx.playFocus(view)
            onFocused()
        }
    }

    // Synchronous focus visuals so border, fill, text and scale always move together on the exact same frame
    val scale = if (focused) 1.02f else 1f
    val bgColor = when {
        focused -> XuperColors.GoldPrimary
        selected -> XuperColors.GoldBadgeBg
        else -> Color.Transparent
    }
    val contentColor = when {
        focused -> Color.White
        selected -> XuperColors.GoldHighlight
        else -> XuperColors.TextSecondary
    }
    val border = when {
        focused -> BorderStroke(2.dp, XuperColors.FocusWhite)
        selected -> BorderStroke(1.dp, XuperColors.GoldDeep.copy(alpha = 0.65f))
        else -> null
    }

    Surface(
        onClick = {
            TvSoundFx.playClick(view)
            onActivate()
        },
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .scale(scale)
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    when (ev.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_NUMPAD_ENTER,
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            TvSoundFx.playClick(view)
                            onActivate()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (expanded) 12.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(19.dp))
            if (expanded) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = label,
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = if (focused || selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ShimmerCatalogPlaceholder() {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
        label = "shimmerAlpha"
    )
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 148.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        items(12) {
            Box(
                modifier = Modifier
                    .width(146.dp)
                    .height(206.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(XuperColors.SurfaceElevated.copy(alpha = alpha))
            )
        }
    }
}

@Composable
private fun Top10Row(
    items: List<MediaItem>,
    firstItemModifier: Modifier = Modifier,
    onFocused: (MediaItem) -> Unit,
    onClick: (MediaItem) -> Unit
) {
    val deviceUi = LocalDeviceUiMode.current
    val isCompactPhone = deviceUi.isCompactPhone
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .background(XuperColors.GoldPrimary, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text("TOP 10", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            Text("Tendencias mejor valoradas", color = XuperColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 14.dp else 20.dp),
            contentPadding = PaddingValues(start = if (isCompactPhone) 12.dp else 10.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
        ) {
            itemsIndexed(items.take(10), key = { _, it -> "top10_${it.contentId}" }) { idx, item ->
                Box(modifier = Modifier.width(if (isCompactPhone) 138.dp else 178.dp)) {
                    Text(
                        text = "${idx + 1}",
                        color = XuperColors.GoldPrimary.copy(alpha = 0.34f),
                        fontSize = if (isCompactPhone) 72.sp else 96.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = if (isCompactPhone) 2.dp else 0.dp)
                            .then(if (isCompactPhone) Modifier.padding(bottom = 8.dp) else Modifier)
                    )
                    Box(modifier = Modifier.padding(start = if (isCompactPhone) 24.dp else 32.dp)) {
                        MediaPosterCard(
                            item = item,
                            modifier = if (idx == 0) firstItemModifier else Modifier,
                            onFocused = { onFocused(item) },
                            onClick = { onClick(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroPreviewStrip(
    tabTitle: String,
    featuredItems: List<MediaItem>,
    focusedItem: MediaItem?,
    onOpenHero: (MediaItem) -> Unit
) {
    val slides = remember(featuredItems) { featuredItems.take(5) }
    var slideIndex by remember(slides) { mutableStateOf(0) }

    LaunchedEffect(slides, focusedItem?.contentId) {
        if (slides.size > 1) {
            while (true) {
                delay(6000L)
                slideIndex = (slideIndex + 1) % slides.size
            }
        }
    }

    val activeItem = focusedItem ?: slides.getOrNull(slideIndex)
    val deviceUi = LocalDeviceUiMode.current
    val isCompact = deviceUi.isCompactPhone

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isCompact) 114.dp else 124.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(XuperColors.SurfaceCard)
            .border(1.dp, XuperColors.BorderSubtle, RoundedCornerShape(16.dp))
    ) {
        Crossfade(
            targetState = activeItem,
            animationSpec = tween(320),
            label = "heroPreview"
        ) { current ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (current != null && (current.backdropUrl.isNotBlank() || current.posterUrl.isNotBlank())) {
                    AsyncImage(
                        model = current.backdropUrl.ifBlank { current.posterUrl },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.48f)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xF50B0B0E), Color(0xCC0B0B0E), Color(0x440B0B0E))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isCompact) 14.dp else 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        Text(
                            text = "${tabTitle.uppercase()} • DESTACADO",
                            color = XuperColors.GoldPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = current?.title ?: tabTitle,
                            color = XuperColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (current != null) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (current.score.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .background(XuperColors.GoldBadgeBg, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("★ ${current.score}", color = XuperColors.StarGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (current.year.isNotBlank()) {
                                    Text(current.year, color = XuperColors.TextWarm, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text(
                                    text = if (current.isSeries) "Serie • HD" else "Película • HD",
                                    color = XuperColors.TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    if (current != null) {
                        Spacer(Modifier.width(12.dp))
                        TvActionButton(
                            label = "Ver ahora",
                            primary = true,
                            icon = Icons.Default.PlayArrow,
                            onClick = { onOpenHero(current) }
                        )
                    }
                }
            }
        }

        // Carousel dot indicators
        if (slides.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slides.indices.forEach { i ->
                    Box(
                        modifier = Modifier
                            .width(if (i == slideIndex) 18.dp else 6.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (i == slideIndex) XuperColors.GoldPrimary else Color(0x55FFFFFF))
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipTv(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(focused) {
        if (focused) TvSoundFx.playFocus(view)
    }

    Surface(
        onClick = {
            TvSoundFx.playClick(view)
            onClick()
        },
        interactionSource = interactionSource,
        modifier = modifier.onTvSelectKey {
            TvSoundFx.playClick(view)
            onClick()
        },
        shape = RoundedCornerShape(18.dp),
        color = when {
            focused -> XuperColors.GoldPrimary
            selected -> XuperColors.GoldBadgeBg
            else -> XuperColors.SurfaceCard
        },
        border = when {
            focused -> BorderStroke(2.dp, XuperColors.FocusWhite)
            selected -> BorderStroke(1.dp, XuperColors.GoldPrimary)
            else -> BorderStroke(1.dp, XuperColors.BorderSubtle)
        }
    ) {
        Text(
            text = label,
            color = when {
                focused -> Color.White
                selected -> XuperColors.GoldHighlight
                else -> XuperColors.TextSecondary
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SectionAccentHeader(title: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(XuperColors.GoldPrimary)
        )
        Text(
            text = title,
            color = XuperColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BentoCinemaShowcase(
    items: List<MediaItem>,
    heroPreviewStream: ResolvedStream? = null,
    heroPreviewContentId: String? = null,
    firstFocusRequester: FocusRequester,
    onItemFocused: (MediaItem) -> Unit,
    onRequestHeroPreview: (MediaItem) -> Unit = {},
    onSelectItem: (MediaItem) -> Unit
) {
    val deviceUi = LocalDeviceUiMode.current
    val isCompactHero = deviceUi.isCompactPhone
    val useRowSpotlight = deviceUi.isPhone
    val heroPool = remember(items) { items.take(8) }
    val pairCount = (heroPool.size / 2).coerceAtLeast(1)
    var pairIdx by remember(heroPool) { mutableIntStateOf(0) }

    LaunchedEffect(heroPool, heroPreviewStream) {
        if (pairCount > 1 && heroPreviewStream == null) {
            while (true) {
                delay(7000L)
                pairIdx = (pairIdx + 1) % pairCount
            }
        }
    }

    val leftHero = heroPool.getOrNull(pairIdx * 2) ?: items.firstOrNull()
    val rightHero = heroPool.getOrNull(pairIdx * 2 + 1) ?: items.getOrNull(1)
    val spotlightFour = remember(items) { items.drop(2).take(4).ifEmpty { items.take(4) } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Top Row: Dual Wide 16:9 Cinema Hero Cards (1 wide card on portrait phones)
        if (isCompactHero) {
            leftHero?.let { item ->
                BentoWideCard(
                    item = item,
                    height = 176.dp,
                    titleSize = 18.sp,
                    previewStream = if (heroPreviewContentId == item.contentId) heroPreviewStream else null,
                    modifier = Modifier.fillMaxWidth().focusRequester(firstFocusRequester),
                    onFocused = {
                        onItemFocused(item)
                        onRequestHeroPreview(item)
                    },
                    onClick = { onSelectItem(item) }
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                leftHero?.let { item ->
                    BentoWideCard(
                        item = item,
                        height = 194.dp,
                        titleSize = 19.sp,
                        previewStream = if (heroPreviewContentId == item.contentId) heroPreviewStream else null,
                        modifier = Modifier.weight(1f).focusRequester(firstFocusRequester),
                        onFocused = {
                            onItemFocused(item)
                            onRequestHeroPreview(item)
                        },
                        onClick = { onSelectItem(item) }
                    )
                }
                rightHero?.let { item ->
                    BentoWideCard(
                        item = item,
                        height = 194.dp,
                        titleSize = 19.sp,
                        previewStream = if (heroPreviewContentId == item.contentId) heroPreviewStream else null,
                        modifier = Modifier.weight(1f),
                        onFocused = {
                            onItemFocused(item)
                            onRequestHeroPreview(item)
                        },
                        onClick = { onSelectItem(item) }
                    )
                }
            }
        }

        // Minimalist carousel indicator dots
        if (pairCount > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pairCount) { idx ->
                    val active = idx == pairIdx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) XuperColors.GoldPrimary else Color(0x44FFFFFF))
                    )
                }
            }
        }

        // Middle Row: 4 Horizontal 16:9 Spotlight Cards
        if (spotlightFour.isNotEmpty()) {
            if (useRowSpotlight) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(spotlightFour, key = { "bento_s_${it.contentId}" }) { item ->
                        BentoWideCard(
                            item = item,
                            height = 96.dp,
                            titleSize = 13.sp,
                            modifier = Modifier.width(172.dp),
                            onFocused = { onItemFocused(item) },
                            onClick = { onSelectItem(item) }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    spotlightFour.forEach { item ->
                        BentoWideCard(
                            item = item,
                            height = 102.dp,
                            titleSize = 13.sp,
                            modifier = Modifier.weight(1f),
                            onFocused = { onItemFocused(item) },
                            onClick = { onSelectItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoWideCard(
    item: MediaItem,
    height: androidx.compose.ui.unit.Dp,
    titleSize: androidx.compose.ui.unit.TextUnit,
    previewStream: ResolvedStream? = null,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(focused) {
        if (focused) {
            TvSoundFx.playFocus(view)
            onFocused()
        }
    }

    Surface(
        onClick = {
            TvSoundFx.playClick(view)
            onClick()
        },
        interactionSource = interactionSource,
        modifier = modifier
            .height(height)
            .scale(if (focused) 1.03f else 1f)
            .shadow(if (focused) 18.dp else 6.dp, RoundedCornerShape(14.dp))
            .onTvSelectKey {
                TvSoundFx.playClick(view)
                onClick()
            },
        shape = RoundedCornerShape(14.dp),
        color = XuperColors.SurfaceCard,
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) Color.White else Color(0x2EFFFFFF)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = item.backdropUrl.ifBlank { item.posterUrl },
                placeholder = painterResource(id = R.drawable.bg_placeholder_vertical),
                error = painterResource(id = R.drawable.bg_placeholder_vertical),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (focused && previewStream != null) {
                HeroAutoPreviewBox(
                    stream = previewStream,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x11000000), Color(0x33000000), Color(0xEE08080B))
                        )
                    )
            )
            if (item.score.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color(0xBB0B0B10), RoundedCornerShape(6.dp))
                        .border(1.dp, XuperColors.GoldPrimary.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text("★ ${item.score}", color = XuperColors.StarGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = titleSize,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CatalogContent(
    title: String,
    sections: List<CatalogSection>,
    history: List<WatchHistoryEntry>,
    ratings: Map<String, Int> = emptyMap(),
    communityTrending: List<com.xupertv.androidtv.data.sync.CommunityTrendingItem> = emptyList(),
    heroPreviewStream: ResolvedStream? = null,
    heroPreviewContentId: String? = null,
    focusedItem: MediaItem?,
    catalogSort: CatalogSort,
    yearFilter: YearFilter,
    availableGenres: List<SmartGenreChip>,
    selectedGenreId: String,
    genreCounts: Map<String, Int>,
    selectedMood: SmartMood,
    isLoading: Boolean,
    error: String?,
    firstFocusRequester: FocusRequester,
    onSetSort: (CatalogSort) -> Unit,
    onSetYearFilter: (YearFilter) -> Unit,
    onSetGenreFilter: (String) -> Unit,
    onSetMoodFilter: (SmartMood) -> Unit,
    onResetFilters: () -> Unit,
    onSurpriseMe: () -> Unit,
    onRetry: () -> Unit,
    onItemFocused: (MediaItem) -> Unit,
    onRequestHeroPreview: (MediaItem) -> Unit = {},
    onSelectItem: (MediaItem) -> Unit,
    onRemoveHistory: (String) -> Unit = {}
) {
    val allItems = remember(sections, ratings) {
        sections.flatMap { it.items }
            .distinctBy { it.contentId }
            .filter { (ratings[it.contentId] ?: 0) >= 0 } // Hide "No es para mí" (-1)
    }
    val top10 = remember(allItems, ratings) {
        allItems
            .filter { it.source != "archive" && it.source != "piped" }
            .sortedByDescending {
                (it.score.toDoubleOrNull() ?: 0.0) + (if (ratings[it.contentId] == 1) 1.5 else 0.0)
            }.take(10)
    }
    val hasActiveFilters = selectedGenreId != "all" || selectedMood != SmartMood.NONE || catalogSort != CatalogSort.FEATURED || yearFilter != YearFilter.ALL
    val showBento = !hasActiveFilters && allItems.size >= 4
    val showTop10 = top10.size >= 5 && !hasActiveFilters
    val tabIsAnime = title.contains("Anime", ignoreCase = true)
    val tabIsSeries = title.contains("Series", ignoreCase = true)
    val tabIsKids = title.contains("Kids", ignoreCase = true) || title.contains("Infantil", ignoreCase = true)
    val lastWatched = history.firstOrNull { entry ->
        if ((ratings[entry.item.contentId] ?: 0) < 0) return@firstOrNull false
        val itemIsAnime = com.xupertv.androidtv.data.ai.SmartCuratorEngine.isLikelyAnime(entry.item)
        when {
            tabIsAnime -> itemIsAnime
            tabIsSeries -> entry.item.isSeries && !itemIsAnime
            tabIsKids -> com.xupertv.androidtv.data.ai.SmartCuratorEngine.isSafeForKids(entry.item)
            else -> !entry.item.isSeries && !itemIsAnime
        }
    }?.item
    val becauseYouWatched = remember(sections, lastWatched, ratings) {
        if (lastWatched == null) emptyList()
        else {
            val topIds = sections.firstOrNull()?.items?.take(6)?.map { it.contentId }?.toSet().orEmpty()
            val detailStub = MediaDetail(
                contentId = lastWatched.contentId,
                title = lastWatched.title,
                posterUrl = lastWatched.posterUrl,
                backdropUrl = lastWatched.backdropUrl,
                description = "",
                score = lastWatched.score,
                year = lastWatched.year,
                duration = "",
                genres = "",
                cast = "",
                isSeries = lastWatched.isSeries,
                source = lastWatched.source
            )
            com.xupertv.androidtv.data.ai.SmartCuratorEngine.recommendRelated(
                detail = detailStub,
                rawSections = sections,
                ratings = ratings,
                limit = 16
            ).filterNot { it.contentId in topIds || it.source == "archive" || it.source == "piped" }.take(12)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Row 1: AI Smart Genres adapted to current tab (Movies / Series / Anime / Kids)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(start = 2.dp, end = 40.dp, top = 2.dp, bottom = 2.dp)
        ) {
            items(availableGenres, key = { "ai_genre_${it.id}" }) { genre ->
                val count = genreCounts[genre.id]
                val label = if (count != null && count > 0) "${genre.label} ($count)" else genre.label
                FilterChipTv(
                    label = label,
                    selected = genre.id == selectedGenreId,
                    onClick = { onSetGenreFilter(genre.id) }
                )
            }
            if (hasActiveFilters) {
                item(key = "reset_filters") {
                    FilterChipTv(label = "✕ Limpiar", selected = false, onClick = onResetFilters)
                }
            }
            item(key = "sep_mood") {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .width(1.dp)
                        .height(18.dp)
                        .background(XuperColors.BorderSubtle)
                )
            }
            item(key = "surprise_me") {
                FilterChipTv(label = "🎲 Sorpréndeme", selected = false, onClick = onSurpriseMe)
            }
            items(SmartMood.entries.filter { it != SmartMood.NONE }, key = { "mood_${it.id}" }) { mood ->
                FilterChipTv(
                    label = mood.label,
                    selected = mood == selectedMood,
                    onClick = { onSetMoodFilter(mood) }
                )
            }
            items(CatalogSort.entries.filter { it != CatalogSort.FEATURED }, key = { "sort_${it.name}" }) { sort ->
                FilterChipTv(label = sort.label, selected = sort == catalogSort, onClick = { onSetSort(sort) })
            }
            items(YearFilter.entries.filter { it != YearFilter.ALL }, key = { "year_${it.name}" }) { yf ->
                FilterChipTv(label = yf.label, selected = yf == yearFilter, onClick = { onSetYearFilter(yf) })
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            isLoading && sections.isEmpty() -> ShimmerCatalogPlaceholder()
            error != null && sections.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error, color = XuperColors.TextSecondary, fontSize = 16.sp)
                        Spacer(Modifier.height(12.dp))
                        TvActionButton(
                            label = "Reintentar",
                            primary = true,
                            modifier = Modifier.focusRequester(firstFocusRequester),
                            onClick = onRetry
                        )
                    }
                }
            }
            sections.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Sin títulos para esta combinación de filtros IA", color = XuperColors.TextSecondary, fontSize = 16.sp)
                        Spacer(Modifier.height(10.dp))
                        TvActionButton(
                            label = "Limpiar filtros",
                            primary = true,
                            modifier = Modifier.focusRequester(firstFocusRequester),
                            onClick = onResetFilters
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(bottom = 36.dp)
                ) {
                    // 0. Cinematic Bento Showcase (2 Dual Wide Hero + 4 Horizontal Spotlight Cards + Auto-Preview)
                    if (showBento) {
                        item(key = "bento_cinema_showcase") {
                            BentoCinemaShowcase(
                                items = top10.ifEmpty { allItems },
                                heroPreviewStream = heroPreviewStream,
                                heroPreviewContentId = heroPreviewContentId,
                                firstFocusRequester = firstFocusRequester,
                                onItemFocused = onItemFocused,
                                onRequestHeroPreview = onRequestHeroPreview,
                                onSelectItem = onSelectItem
                            )
                        }
                    }

                    // 1. Netflix/Max-style Wide 16:9 Continue Watching row (shows T1:E4, Min 18:40, remaining time & remove X)
                    if (history.isNotEmpty()) {
                        item(key = "continue_watching") {
                            Column {
                                SectionAccentHeader("Seguir viendo")
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                                ) {
                                    itemsIndexed(history.take(12), key = { _, h -> "hist_${h.item.contentId}" }) { idx, entry ->
                                        ContinueWatchingCard(
                                            entry = entry,
                                            modifier = if (!showBento && idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier,
                                            onFocused = { onItemFocused(entry.item) },
                                            onClick = { onSelectItem(entry.item) },
                                            onRemove = { onRemoveHistory(entry.item.contentId) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 1.5 Lo más visto hoy en la comunidad (pulso en tiempo real)
                    if (communityTrending.isNotEmpty() && !hasActiveFilters) {
                        item(key = "community_trending_today") {
                            Column {
                                SectionAccentHeader("🔥 Lo más visto hoy en la comunidad")
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                                ) {
                                    itemsIndexed(communityTrending, key = { _, ct -> "ct_${ct.id}" }) { _, ct ->
                                        val media = MediaItem(
                                            contentId = ct.id,
                                            title = ct.title,
                                            posterUrl = ct.posterUrl,
                                            isSeries = ct.isSeries,
                                            score = "${ct.count}▶",
                                            source = ct.source
                                        )
                                        MediaPosterCard(
                                            item = media,
                                            onFocused = { onItemFocused(media) },
                                            onClick = { onSelectItem(media) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Netflix-style Top 10 row
                    if (showTop10) {
                        item(key = "top_10_row") {
                            Top10Row(
                                items = top10,
                                firstItemModifier = if (!showBento && history.isEmpty()) Modifier.focusRequester(firstFocusRequester) else Modifier,
                                onFocused = onItemFocused,
                                onClick = onSelectItem
                            )
                        }
                    }

                    // 3. "Because you watched..." recommendations
                    if (lastWatched != null && becauseYouWatched.isNotEmpty()) {
                        item(key = "because_you_watched") {
                            Column {
                                SectionAccentHeader("Porque viste ${lastWatched.title}")
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                                ) {
                                    items(becauseYouWatched, key = { "rec_${it.contentId}" }) { item ->
                                        MediaPosterCard(
                                            item = item,
                                            onFocused = { onItemFocused(item) },
                                            onClick = { onSelectItem(item) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Main catalog sections with vertical accent bar `|`
                    itemsIndexed(sections, key = { _, it -> it.title }) { secIdx, section ->
                        Column {
                            SectionAccentHeader(section.title)
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                itemsIndexed(section.items, key = { _, it -> "${section.title}_${it.contentId}" }) { itemIdx, item ->
                                    val assignFirst = !showBento && history.isEmpty() && !showTop10 && secIdx == 0 && itemIdx == 0
                                    MediaPosterCard(
                                        item = item,
                                        modifier = if (assignFirst) Modifier.focusRequester(firstFocusRequester) else Modifier,
                                        onFocused = { onItemFocused(item) },
                                        onClick = { onSelectItem(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JamLobbyContent(
    profileName: String,
    isJoining: Boolean,
    error: String?,
    publicRooms: List<com.xupertv.androidtv.data.jam.JamRoomState> = emptyList(),
    isLoadingPublicRooms: Boolean = false,
    firstFocusRequester: FocusRequester,
    onRefreshPublicRooms: () -> Unit = {},
    onJoinJam: (String) -> Unit
) {
    LaunchedEffect(Unit) { onRefreshPublicRooms() }
    val deviceUi = LocalDeviceUiMode.current
    val isCompact = deviceUi.isCompactPhone
    var codeInput by remember { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isCompact) 4.dp else 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 14.dp else 18.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "🎉 DEATH TV Jam",
                    color = XuperColors.TextPrimary,
                    fontSize = if (isCompact) 22.sp else 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Mira películas y series sincronizado en tiempo real con amigos en TV o celular (estilo Rave), con chat y reacciones en vivo.",
                    color = XuperColors.TextSecondary,
                    fontSize = if (isCompact) 12.sp else 14.sp,
                    lineHeight = if (isCompact) 17.sp else 20.sp
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = XuperColors.SurfaceCard,
                border = BorderStroke(1.5.dp, XuperColors.GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(if (isCompact) 14.dp else 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Unirse a una Sala Jam",
                        color = XuperColors.GoldHighlight,
                        fontSize = if (isCompact) 16.sp else 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (isCompact) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                            singleLine = true,
                            placeholder = { Text("Código de 6 letras (ej. DTH7K2)", color = XuperColors.TextMuted, fontSize = 13.sp) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { if (!isJoining) onJoinJam(codeInput) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(firstFocusRequester),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = XuperColors.GoldPrimary,
                                unfocusedBorderColor = XuperColors.BorderSubtle
                            )
                        )
                        TvActionButton(
                            label = if (isJoining) "Conectando..." else "Unirse ahora",
                            primary = true,
                            icon = Icons.Default.PlayArrow,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { if (!isJoining) onJoinJam(codeInput) }
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { codeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                                singleLine = true,
                                placeholder = { Text("Código de 6 letras (ej. DTH7K2)", color = XuperColors.TextMuted) },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = { if (!isJoining) onJoinJam(codeInput) }),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(firstFocusRequester),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = XuperColors.GoldPrimary,
                                    unfocusedBorderColor = XuperColors.BorderSubtle
                                )
                            )
                            TvActionButton(
                                label = if (isJoining) "Conectando..." else "Unirse ahora",
                                primary = true,
                                icon = Icons.Default.PlayArrow,
                                onClick = { if (!isJoining) onJoinJam(codeInput) }
                            )
                        }
                    }
                    if (!error.isNullOrBlank()) {
                        Text(error, color = Color(0xFFF87171), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "Perfil: $profileName • Servidor: jam-death-tv",
                        color = XuperColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = XuperColors.SurfaceCard,
                border = BorderStroke(1.dp, XuperColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(if (isCompact) 14.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "🌐 Salas Públicas Abiertas",
                            color = XuperColors.GoldHighlight,
                            fontSize = if (isCompact) 15.sp else 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TvActionButton(
                            label = if (isLoadingPublicRooms) "Buscando..." else "Actualizar",
                            primary = false,
                            onClick = { if (!isLoadingPublicRooms) onRefreshPublicRooms() }
                        )
                    }
                    if (publicRooms.isEmpty()) {
                        Text(
                            text = if (isLoadingPublicRooms) "Buscando salas activas..." else "No hay salas públicas abiertas ahora mismo. ¡Crea una desde cualquier película!",
                            color = XuperColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        publicRooms.forEach { room ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = XuperColors.SurfaceElevated,
                                border = BorderStroke(1.dp, XuperColors.BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = room.title,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Anfitrión: ${room.hostName} • 👥 ${room.memberCount} viendo • Código: ${room.code}",
                                            color = XuperColors.TextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TvActionButton(
                                        label = "Entrar",
                                        primary = true,
                                        onClick = { if (!isJoining) onJoinJam(room.code) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0x8814141D),
                border = BorderStroke(1.dp, XuperColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(if (isCompact) 14.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "¿Cómo crear tu propia Sala Jam?",
                        color = XuperColors.TextPrimary,
                        fontSize = if (isCompact) 14.sp else 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "1. Abre cualquier película o serie y pulsa \"🎉 Crear Jam\".\n" +
                            "2. Verás el código de 6 letras arriba a la derecha del reproductor.\n" +
                            "3. Comparte el código con tus amigos para ver sincronizados con chat y reacciones.",
                        color = XuperColors.TextWarm,
                        fontSize = if (isCompact) 12.sp else 13.sp,
                        lineHeight = if (isCompact) 18.sp else 20.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MyListContent(
    profileName: String,
    profileData: ProfileData,
    downloads: List<OfflineDownloadEntry> = emptyList(),
    firstFocusRequester: FocusRequester,
    onOpenItem: (MediaItem) -> Unit,
    onPlayChannel: (LiveChannel) -> Unit,
    onToggleFavoriteChannel: (LiveChannel) -> Unit = {},
    onPlayOfflineDownload: (OfflineDownloadEntry) -> Unit = {},
    onDeleteOfflineDownload: (String) -> Unit = {},
    onRemoveHistory: (String) -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text("Mi Lista • $profileName", color = XuperColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))

        if (downloads.isEmpty() && profileData.history.isEmpty() && profileData.favorites.isEmpty() && profileData.favoriteChannels.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Tus descargas offline, historial, películas guardadas y canales favoritos aparecerán aquí.",
                    color = XuperColors.TextSecondary,
                    fontSize = 16.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(22.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                if (downloads.isNotEmpty()) {
                    item(key = "ml_downloads") {
                        Column {
                            Text("Descargas Offline (${downloads.size})", color = XuperColors.GoldHighlight, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                itemsIndexed(downloads, key = { _, d -> "dl_${d.downloadId}" }) { idx, dl ->
                                    val sizeMb = if (dl.totalBytes > 0L) "${dl.totalBytes / (1024 * 1024)} MB" else ""
                                    val statusLabel = when (dl.status) {
                                        DownloadStatus.COMPLETED -> "✓ OFFLINE ${if (sizeMb.isNotBlank()) "• $sizeMb" else ""}"
                                        DownloadStatus.DOWNLOADING -> "⬇ ${dl.progressPercent}%"
                                        DownloadStatus.FAILED -> "⚠ Error"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(268.dp)
                                            .height(140.dp)
                                            .then(if (idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(XuperColors.SurfaceCard)
                                            .border(1.5.dp, if (dl.status == DownloadStatus.COMPLETED) Color(0xFF10B981) else XuperColors.BorderSubtle, RoundedCornerShape(14.dp))
                                            .clickable {
                                                if (dl.status == DownloadStatus.COMPLETED) onPlayOfflineDownload(dl)
                                            }
                                    ) {
                                        AsyncImage(
                                            model = dl.item.backdropUrl.ifBlank { dl.item.posterUrl },
                                            contentDescription = dl.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().alpha(0.55f)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Brush.verticalGradient(listOf(Color(0x33000000), Color(0xEE08080C))))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(10.dp)
                                                .background(
                                                    when (dl.status) {
                                                        DownloadStatus.COMPLETED -> Color(0xDD059669)
                                                        DownloadStatus.DOWNLOADING -> XuperColors.GoldPrimary
                                                        DownloadStatus.FAILED -> Color(0xDDDC2626)
                                                    },
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(statusLabel, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                        }
                                        val deleteInteraction = remember { MutableInteractionSource() }
                                        val deleteFocused by deleteInteraction.collectIsFocusedAsState()
                                        Surface(
                                            onClick = { onDeleteOfflineDownload(dl.downloadId) },
                                            interactionSource = deleteInteraction,
                                            shape = CircleShape,
                                            color = if (deleteFocused) Color(0xFFDC2626) else Color(0xBB0A0A0F),
                                            border = BorderStroke(
                                                width = if (deleteFocused) 2.dp else 1.dp,
                                                color = if (deleteFocused) Color.White else Color(0x44FFFFFF)
                                            ),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(40.dp)
                                                .onTvSelectKey { onDeleteOfflineDownload(dl.downloadId) }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Close, contentDescription = "Eliminar descarga", tint = Color.White, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                                Text(dl.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                if (dl.subtitle.isNotBlank()) {
                                                    Text(dl.subtitle, color = XuperColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            if (dl.status == DownloadStatus.DOWNLOADING) {
                                                LinearProgressIndicator(
                                                    progress = { (dl.progressPercent / 100f).coerceIn(0.05f, 1f) },
                                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                                    color = XuperColors.GoldPrimary,
                                                    trackColor = Color(0x44FFFFFF)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (profileData.history.isNotEmpty()) {
                    item(key = "ml_history") {
                        Column {
                            Text("Historial y Seguir viendo", color = XuperColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                itemsIndexed(profileData.history, key = { _, h -> "h_${h.item.contentId}" }) { idx, h ->
                                    ContinueWatchingCard(
                                        entry = h,
                                        modifier = if (downloads.isEmpty() && idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier,
                                        onClick = { onOpenItem(h.item) },
                                        onRemove = { onRemoveHistory(h.item.contentId) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (profileData.favorites.isNotEmpty()) {
                    item(key = "ml_favs") {
                        Column {
                            Text("Guardados en Mi Lista (${profileData.favorites.size})", color = XuperColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                itemsIndexed(profileData.favorites, key = { _, f -> "f_${f.contentId}" }) { idx, item ->
                                    val assign = downloads.isEmpty() && profileData.history.isEmpty() && idx == 0
                                    MediaPosterCard(
                                        item = item,
                                        modifier = if (assign) Modifier.focusRequester(firstFocusRequester) else Modifier,
                                        onClick = { onOpenItem(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (profileData.favoriteChannels.isNotEmpty()) {
                    item(key = "ml_channels") {
                        Column {
                            Text("Canales Favoritos (${profileData.favoriteChannels.size})", color = XuperColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                itemsIndexed(profileData.favoriteChannels, key = { _, it -> "fc_${it.channelCode}" }) { idx, ch ->
                                    val assignChannel = downloads.isEmpty() && profileData.history.isEmpty() && profileData.favorites.isEmpty() && idx == 0
                                    LiveChannelCard(
                                        channel = ch,
                                        isFavorite = true,
                                        modifier = Modifier
                                            .width(230.dp)
                                            .then(if (assignChannel) Modifier.focusRequester(firstFocusRequester) else Modifier),
                                        onClick = { onPlayChannel(ch) },
                                        onToggleFavorite = { onToggleFavoriteChannel(ch) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaPosterCard(
    item: MediaItem,
    modifier: Modifier = Modifier,
    progress: Float = 0f,
    badgeText: String? = null,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(focused) {
        if (focused) {
            TvSoundFx.playFocus(view)
            onFocused()
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "posterScale"
    )

    val deviceUi = LocalDeviceUiMode.current
    val isCompact = deviceUi.isCompactPhone
    val cardWidth = if (isCompact) 110.dp else 146.dp
    val cardHeight = if (isCompact) 158.dp else 206.dp

    Column(
        modifier = modifier
            .width(cardWidth)
            .scale(scale)
            .onTvSelectKey {
                TvSoundFx.playClick(view)
                onClick()
            }
            .clickable(interactionSource = interactionSource, indication = null) {
                TvSoundFx.playClick(view)
                onClick()
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .shadow(if (focused) 14.dp else 2.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(XuperColors.SurfaceCard)
                .border(
                    width = if (focused) 2.5.dp else 1.dp,
                    color = if (focused) XuperColors.FocusWhite else XuperColors.BorderSubtle,
                    shape = RoundedCornerShape(10.dp)
                )
        ) {
            AsyncImage(
                model = item.posterUrl,
                placeholder = painterResource(id = R.drawable.bg_placeholder_vertical),
                error = painterResource(id = R.drawable.bg_placeholder_vertical),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (focused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.5.dp, XuperColors.GoldPrimary.copy(alpha = 0.9f), RoundedCornerShape(10.dp))
                )
            }
            if (item.score.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color(0xD80B0B0E), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("★ ${item.score}", color = XuperColors.StarGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (!badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .background(XuperColors.GoldPrimary, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(badgeText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (progress > 0.02f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp),
                    color = XuperColors.GoldPrimary,
                    trackColor = Color(0x66000000)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            color = if (focused) XuperColors.FocusWhite else XuperColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun channelBrandStyle(name: String): Pair<String, List<Color>> {
    val u = name.uppercase()
    return when {
        u.contains("ESPN") -> "ESPN" to listOf(Color(0xFFD90429), Color(0xFF7A0416))
        u.contains("TNT") -> "TNT" to listOf(Color(0xFF0284C7), Color(0xFF0C4A6E))
        u.contains("TYC") -> "TYC" to listOf(Color(0xFF2563EB), Color(0xFF1E3A8A))
        u.contains("FOX") -> "FOX" to listOf(Color(0xFFEA580C), Color(0xFF7C2D12))
        u.contains("DSPORTS") || u.contains("DIRECTV") -> "DSP" to listOf(Color(0xFF0EA5E9), Color(0xFF0369A1))
        u.contains("TUDN") -> "TUDN" to listOf(Color(0xFF16A34A), Color(0xFF14532D))
        u.contains("WIN") -> "WIN" to listOf(Color(0xFFF97316), Color(0xFF9A3412))
        u.contains("DAZN") -> "DAZN" to listOf(Color(0xFF3F3F46), Color(0xFF18181B))
        u.contains("MOVISTAR") -> "MOV" to listOf(Color(0xFF0284C7), Color(0xFF172554))
        u.contains("GOL") -> "GOL" to listOf(Color(0xFFEAB308), Color(0xFF713F12))
        u.contains("CARACOL") -> "CAR" to listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A))
        u.contains("RCN") -> "RCN" to listOf(Color(0xFF16A34A), Color(0xFF14532D))
        u.contains("CNN") -> "CNN" to listOf(Color(0xFFDC2626), Color(0xFF7F1D1D))
        u.contains("HBO") -> "HBO" to listOf(Color(0xFF7C3AED), Color(0xFF3B0764))
        u.contains("DISNEY") -> "DIS" to listOf(Color(0xFF2563EB), Color(0xFF1E1B4B))
        u.contains("MTV") -> "MTV" to listOf(Color(0xFFEC4899), Color(0xFF831843))
        u.contains("TELEFE") -> "TLF" to listOf(Color(0xFF2563EB), Color(0xFF1E3A8A))
        u.contains("TN") || u.contains("C5N") -> "NEWS" to listOf(Color(0xFFDC2626), Color(0xFF450A0A))
        u.contains("AZTECA") || u.contains("TELEVISA") -> "MX" to listOf(Color(0xFF15803D), Color(0xFF14532D))
        u.contains("RTVE") || u.contains("ANTENA") -> "ES" to listOf(Color(0xFFD97706), Color(0xFF78350F))
        else -> {
            val abbr = u.replace(Regex("[^A-Z0-9]"), "").take(3).ifBlank { "TV" }
            abbr to listOf(Color(0xFFB20710), Color(0xFF450A0A))
        }
    }
}

@Composable
private fun LiveTvContent(
    categories: List<LiveCategory>,
    selectedCategoryId: String,
    channels: List<LiveChannel>,
    favoriteChannelCodes: Set<String>,
    deadChannelCodes: Set<String> = emptySet(),
    hideDeadChannels: Boolean = false,
    isCheckingSignals: Boolean = false,
    filterQuery: String,
    isLoading: Boolean,
    error: String?,
    firstFocusRequester: FocusRequester,
    onSelectCategory: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onSelectChannel: (LiveChannel) -> Unit,
    onToggleFavoriteChannel: (LiveChannel) -> Unit,
    onCheckSignals: () -> Unit = {},
    onToggleHideDead: () -> Unit = {},
    onAddReminder: (LiveChannel) -> Unit = {}
) {
    var focusedChannel by remember(channels) { mutableStateOf(channels.firstOrNull()) }
    var reminderToast by remember { mutableStateOf<String?>(null) }
    val deviceUi = LocalDeviceUiMode.current
    val isCompact = deviceUi.isCompactPhone

    Column(modifier = Modifier.fillMaxSize()) {
        // Live TV Spotlight Preview Banner with Live EPG
        val spotlight = focusedChannel ?: channels.firstOrNull()
        val spotlightEpg = remember(spotlight?.channelCode) {
            spotlight?.let { EpgAndLiveHelper.getCurrentEpg(it) }
        }
        val (spotAbbr, spotGrad) = channelBrandStyle(spotlight?.name.orEmpty())
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 92.dp else 106.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(spotGrad.first().copy(alpha = 0.28f), XuperColors.SurfaceCard, Color(0xFF0E0E12))
                    )
                )
                .border(1.dp, spotGrad.first().copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(horizontal = if (isCompact) 12.dp else 18.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 44.dp else 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(spotGrad))
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(spotAbbr, color = Color.White, fontSize = if (isCompact) 12.sp else 15.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .background(XuperColors.LiveRed, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("● EN VIVO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        Text(
                            text = spotlight?.name ?: "TV en Vivo • DEATH TV",
                            color = XuperColors.TextPrimary,
                            fontSize = if (isCompact) 15.sp else 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (spotlightEpg != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Ahora: ${spotlightEpg.nowTitle} (${spotlightEpg.timeRange})  •  Sig: ${spotlightEpg.nextTitle}",
                            color = XuperColors.TextWarm,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { spotlightEpg.progress },
                            modifier = Modifier.fillMaxWidth(if (isCompact) 1f else 0.75f).height(3.dp),
                            color = XuperColors.GoldPrimary,
                            trackColor = Color(0x33FFFFFF)
                        )
                    }
                }

                if (!isCompact) {
                    OutlinedTextField(
                        value = filterQuery,
                        onValueChange = onFilterChange,
                        singleLine = true,
                        placeholder = { Text("Filtrar canal...", color = XuperColors.TextMuted, fontSize = 13.sp) },
                        modifier = Modifier.width(196.dp).height(48.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = XuperColors.GoldPrimary,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                }
            }
        }

        if (isCompact) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = filterQuery,
                onValueChange = onFilterChange,
                singleLine = true,
                placeholder = { Text("Filtrar canal...", color = XuperColors.TextMuted, fontSize = 13.sp) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = XuperColors.TextPrimary,
                    unfocusedTextColor = XuperColors.TextPrimary,
                    focusedBorderColor = XuperColors.GoldPrimary,
                    unfocusedBorderColor = XuperColors.BorderSubtle
                )
            )
        }

        Spacer(Modifier.height(8.dp))

        // Live TV Smart Tools Row (scrollable for both phone & TV)
        LazyRow(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "tool_check") {
                FilterChipTv(
                    label = if (isCheckingSignals) "Verificando señales..." else "Verificar señales",
                    selected = isCheckingSignals,
                    onClick = onCheckSignals
                )
            }
            if (deadChannelCodes.isNotEmpty()) {
                item(key = "tool_hide") {
                    FilterChipTv(
                        label = if (hideDeadChannels) "Mostrar todos (${deadChannelCodes.size} caídos)" else "Ocultar caídos (${deadChannelCodes.size})",
                        selected = hideDeadChannels,
                        onClick = onToggleHideDead
                    )
                }
            }
            if (spotlight != null) {
                item(key = "tool_rem") {
                    FilterChipTv(
                        label = "🔔 Recordar ${spotlight.name.take(12)} (+5m)",
                        selected = false,
                        onClick = {
                            onAddReminder(spotlight)
                            reminderToast = "Recordatorio programado para ${spotlight.name} en 5 min"
                        }
                    )
                }
            }
            if (!reminderToast.isNullOrBlank()) {
                item(key = "tool_toast") {
                    Text(reminderToast.orEmpty(), color = XuperColors.GoldHighlight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)
        ) {
            itemsIndexed(categories, key = { _, it -> it.id }) { idx, cat ->
                FilterChipTv(
                    label = cat.name,
                    selected = cat.id == selectedCategoryId,
                    modifier = if (idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier,
                    onClick = { onSelectCategory(cat.id) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            isLoading && channels.isEmpty() -> ShimmerCatalogPlaceholder()
            error != null && channels.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(error, color = XuperColors.TextSecondary, fontSize = 16.sp)
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isCompact) 168.dp else 225.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp, start = 4.dp, end = 4.dp)
                ) {
                    itemsIndexed(channels, key = { _, it -> "${it.channelCode}_${it.channelNumber}" }) { _, ch ->
                        LiveChannelCard(
                            channel = ch,
                            isFavorite = favoriteChannelCodes.contains(ch.channelCode),
                            isDead = deadChannelCodes.contains(ch.channelCode),
                            onFocused = { focusedChannel = ch },
                            onClick = { onSelectChannel(ch) },
                            onToggleFavorite = { onToggleFavoriteChannel(ch) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveChannelCard(
    channel: LiveChannel,
    isFavorite: Boolean,
    isDead: Boolean = false,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "liveCardScale"
    )
    val (abbr, gradColors) = remember(channel.name) { channelBrandStyle(channel.name) }

    LaunchedEffect(focused) {
        if (focused) {
            TvSoundFx.playFocus(view)
            onFocused()
        }
    }

    Surface(
        onClick = {
            TvSoundFx.playClick(view)
            onClick()
        },
        interactionSource = interactionSource,
        modifier = modifier
            .height(94.dp)
            .scale(scale)
            .shadow(if (focused) 12.dp else 2.dp, RoundedCornerShape(14.dp))
            .onTvSelectKey {
                TvSoundFx.playClick(view)
                onClick()
            },
        shape = RoundedCornerShape(14.dp),
        color = if (focused) Color(0xFF22222B) else XuperColors.SurfaceCard,
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) XuperColors.FocusWhite else XuperColors.BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (focused) {
                        Brush.horizontalGradient(listOf(gradColors.first().copy(alpha = 0.25f), Color.Transparent))
                    } else {
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
        ) {
            // Left network color accent strip
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(Brush.verticalGradient(gradColors))
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (channel.logoUrl.isNotBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0E0E12))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(gradColors))
                            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = abbr,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "#%02d".format(channel.channelNumber),
                            color = XuperColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .background(if (isDead) Color(0xFF4B5563) else XuperColors.LiveRed.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(if (isDead) "CAÍDO" else "LIVE", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = channel.name,
                        color = XuperColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (channel.categoryName.isNotBlank()) {
                        Text(
                            text = channel.categoryName,
                            color = if (focused) XuperColors.GoldHighlight else XuperColors.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val favInteraction = remember { MutableInteractionSource() }
                val favFocused by favInteraction.collectIsFocusedAsState()
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (favFocused) Color(0xFF2E2E3A) else Color.Transparent)
                        .border(
                            width = if (favFocused) 2.dp else 0.dp,
                            color = if (favFocused) XuperColors.FocusWhite else Color.Transparent,
                            shape = CircleShape
                        )
                        .onTvSelectKey(onToggleFavorite)
                        .clickable(interactionSource = favInteraction, indication = null, onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorito",
                        tint = if (isFavorite) XuperColors.StarGold else XuperColors.TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchContent(
    query: String,
    recentSearches: List<String>,
    results: List<MediaItem>,
    liveResults: List<LiveChannel>,
    searchFilter: SearchFilter,
    favoriteChannelCodes: Set<String>,
    isLoading: Boolean,
    error: String?,
    firstFocusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onSetFilter: (SearchFilter) -> Unit,
    onSearch: () -> Unit,
    onPickRecent: (String) -> Unit,
    onSelectItem: (MediaItem) -> Unit,
    onSelectLiveChannel: (LiveChannel) -> Unit,
    onToggleFavoriteChannel: (LiveChannel) -> Unit
) {
    var voiceNote by remember { mutableStateOf<String?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchBtnFocus = remember { FocusRequester() }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                voiceNote = null
                keyboardController?.hide()
                onPickRecent(spoken)
            }
        }
    }

    val triggerChipSearch: (String) -> Unit = { term ->
        keyboardController?.hide()
        try { searchBtnFocus.requestFocus() } catch (_: Exception) {}
        onPickRecent(term)
    }

    val triggerButtonSearch: () -> Unit = {
        keyboardController?.hide()
        try { searchBtnFocus.requestFocus() } catch (_: Exception) {}
        onSearch()
    }

    val trendingQueries = remember {
        listOf("Betty", "Dragon Ball", "Spider-Man", "Avengers", "One Piece", "Batman", "Harry Potter", "Naruto")
    }

    val movieResults = remember(results) { results.filter { !it.isSeries } }
    val seriesResults = remember(results) { results.filter { it.isSeries } }
    val visibleVod = remember(results, searchFilter) {
        when (searchFilter) {
            SearchFilter.ALL -> results
            SearchFilter.MOVIES -> movieResults
            SearchFilter.SERIES -> seriesResults
            SearchFilter.LIVE -> emptyList()
        }
    }
    val visibleLive = remember(liveResults, searchFilter) {
        when (searchFilter) {
            SearchFilter.ALL, SearchFilter.LIVE -> liveResults
            else -> emptyList()
        }
    }

    val deviceUi = LocalDeviceUiMode.current
    val isCompact = deviceUi.isCompactPhone
    val launchVoiceSearch: () -> Unit = {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Di el nombre de la película, serie o canal...")
            }
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            voiceNote = "Búsqueda por voz no disponible en este dispositivo"
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Buscador DEATH TV", color = XuperColors.TextPrimary, fontSize = if (isCompact) 20.sp else 24.sp, fontWeight = FontWeight.Bold)
            if (results.isNotEmpty() || liveResults.isNotEmpty()) {
                Text(
                    text = "${results.size} títulos • ${liveResults.size} canales",
                    color = XuperColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (isCompact) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Película, serie, anime o canal...", color = XuperColors.TextMuted) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { triggerButtonSearch() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = XuperColors.TextPrimary,
                        unfocusedTextColor = XuperColors.TextPrimary,
                        focusedBorderColor = XuperColors.GoldPrimary,
                        unfocusedBorderColor = XuperColors.BorderSubtle
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (query.isNotBlank()) {
                        TvActionButton(label = "Limpiar", primary = false, onClick = { onQueryChange("") })
                    }
                    TvActionButton(
                        label = "Voz",
                        primary = false,
                        icon = Icons.Default.Mic,
                        onClick = launchVoiceSearch
                    )
                    TvActionButton(
                        label = "Buscar",
                        primary = true,
                        icon = Icons.Default.Search,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(searchBtnFocus)
                            .focusRequester(firstFocusRequester),
                        onClick = triggerButtonSearch
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Escribe película, serie, anime o canal (ej. ESPN, Betty)...", color = XuperColors.TextMuted) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { triggerButtonSearch() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = XuperColors.TextPrimary,
                        unfocusedTextColor = XuperColors.TextPrimary,
                        focusedBorderColor = XuperColors.GoldPrimary,
                        unfocusedBorderColor = XuperColors.BorderSubtle
                    )
                )
                if (query.isNotBlank()) {
                    TvActionButton(label = "Limpiar", primary = false, onClick = { onQueryChange("") })
                }
                TvActionButton(
                    label = "Voz",
                    primary = false,
                    icon = Icons.Default.Mic,
                    onClick = launchVoiceSearch
                )
                TvActionButton(
                    label = "Buscar",
                    primary = true,
                    icon = Icons.Default.Search,
                    modifier = Modifier
                        .focusRequester(searchBtnFocus)
                        .focusRequester(firstFocusRequester),
                    onClick = triggerButtonSearch
                )
            }
        }

        if (!voiceNote.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(voiceNote.orEmpty(), color = XuperColors.GoldHighlight, fontSize = 13.sp)
        }

        // Result type filter tabs when results exist
        if (results.isNotEmpty() || liveResults.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 36.dp)
            ) {
                items(SearchFilter.entries, key = { "sf_${it.name}" }) { f ->
                    val count = when (f) {
                        SearchFilter.ALL -> results.size + liveResults.size
                        SearchFilter.MOVIES -> movieResults.size
                        SearchFilter.SERIES -> seriesResults.size
                        SearchFilter.LIVE -> liveResults.size
                    }
                    FilterChipTv(
                        label = "${f.label} ($count)",
                        selected = f == searchFilter,
                        onClick = { onSetFilter(f) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            isLoading -> ShimmerCatalogPlaceholder()
            query.isBlank() && results.isEmpty() && liveResults.isEmpty() -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (recentSearches.isNotEmpty()) {
                        item(key = "sec_recent") {
                            Column {
                                Text("Búsquedas recientes", color = XuperColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(recentSearches, key = { "rec_$it" }) { term ->
                                        FilterChipTv(label = term, selected = false, onClick = { triggerChipSearch(term) })
                                    }
                                }
                            }
                        }
                    }
                    item(key = "sec_trending") {
                        Column {
                            Text("Tendencias para buscar", color = XuperColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(trendingQueries, key = { "tr_$it" }) { term ->
                                    FilterChipTv(label = "🔥 $term", selected = false, onClick = { triggerChipSearch(term) })
                                }
                            }
                        }
                    }
                }
            }
            error != null && visibleVod.isEmpty() && visibleLive.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(error, color = XuperColors.TextSecondary, fontSize = 16.sp)
            }
            else -> BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val cardWidthDp = if (isCompact) 110 else 146
                val spacingDp = 14
                val vodCols = ((maxWidth.value.toInt() + spacingDp) / (cardWidthDp + spacingDp)).coerceIn(2, 6)
                val chunked = visibleVod.chunked(vodCols)

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
                ) {
                    if (visibleLive.isNotEmpty()) {
                        item(key = "search_live_row") {
                            Column {
                                Text("Canales en Vivo (${visibleLive.size})", color = XuperColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(visibleLive, key = { "sl_${it.channelCode}" }) { ch ->
                                        LiveChannelCard(
                                            channel = ch,
                                            isFavorite = favoriteChannelCodes.contains(ch.channelCode),
                                            modifier = Modifier.width(240.dp),
                                            onClick = { onSelectLiveChannel(ch) },
                                            onToggleFavorite = { onToggleFavoriteChannel(ch) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (visibleVod.isNotEmpty()) {
                        item(key = "search_vod_header") {
                            Text("Películas y Series (${visibleVod.size})", color = XuperColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                        itemsIndexed(chunked, key = { idx, _ -> "vod_row_$idx" }) { _, rowItems ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowItems.forEach { item ->
                                    MediaPosterCard(item = item, onClick = { onSelectItem(item) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvActionButton(
    label: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "btnScale"
    )

    val containerColor = when {
        focused && primary -> XuperColors.GoldWarm
        focused -> XuperColors.SurfaceElevated
        primary -> XuperColors.GoldPrimary
        else -> XuperColors.SurfaceCard
    }

    val deviceUi = LocalDeviceUiMode.current
    val isCompact = deviceUi.isCompactPhone
    Button(
        onClick = {
            TvSoundFx.playClick(view)
            onClick()
        },
        interactionSource = interactionSource,
        modifier = modifier
            .height(if (isCompact) 44.dp else 48.dp)
            .scale(scale)
            .onTvSelectKey {
                TvSoundFx.playClick(view)
                onClick()
            },
        shape = RoundedCornerShape(10.dp),
        contentPadding = if (isCompact) PaddingValues(horizontal = 12.dp, vertical = 6.dp) else ButtonDefaults.ContentPadding,
        border = if (focused) BorderStroke(2.dp, XuperColors.FocusWhite) else BorderStroke(1.dp, XuperColors.BorderSubtle),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (isCompact) 17.dp else 20.dp))
            Spacer(Modifier.width(if (isCompact) 4.dp else 6.dp))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = if (isCompact) 12.sp else 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetaBadge(text: String, accent: Boolean = false, star: Boolean = false) {
    Box(
        modifier = Modifier
            .background(
                when {
                    accent -> XuperColors.GoldPrimary
                    star -> Color(0x33FACC15)
                    else -> Color(0xCC1E1E26)
                },
                RoundedCornerShape(6.dp)
            )
            .border(
                width = 1.dp,
                color = when {
                    accent -> XuperColors.GoldWarm
                    star -> Color(0x88FACC15)
                    else -> XuperColors.BorderSubtle
                },
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = if (star) XuperColors.StarGold else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ContinueWatchingCard(
    entry: WatchHistoryEntry,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "cwScale"
    )
    LaunchedEffect(focused) { if (focused) onFocused() }

    val epBadge = when {
        entry.episodeNumber > 0 -> "T${entry.seasonNumber}:E${entry.episodeNumber}"
        entry.episodeLabel.isNotBlank() -> entry.episodeLabel
        else -> "EN CURSO"
    }
    val timeSubtitle = buildString {
        if (entry.positionMs > 5_000L) {
            append("Min ${formatShortMs(entry.positionMs)}")
            if (entry.remainingMinutes > 0) append(" • Quedan ${entry.remainingMinutes}m")
        } else if (entry.episodeNumber > 0) {
            append("Episodio ${entry.episodeNumber}")
        } else {
            append("Continuar viendo")
        }
    }

    val deviceUi = LocalDeviceUiMode.current
    val isCompact = deviceUi.isCompactPhone
    Column(modifier = modifier.width(if (isCompact) 210.dp else 268.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 118.dp else 148.dp)
                .scale(scale)
                .shadow(if (focused) 18.dp else 6.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(XuperColors.SurfaceCard)
                .border(
                    width = if (focused) 2.5.dp else 1.dp,
                    color = if (focused) XuperColors.FocusWhite else XuperColors.BorderSubtle,
                    shape = RoundedCornerShape(14.dp)
                )
                .onTvSelectKey(onClick)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
        ) {
            AsyncImage(
                model = entry.item.backdropUrl.ifBlank { entry.item.posterUrl },
                contentDescription = entry.item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (focused) 0.92f else 0.72f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x33000000), Color(0x55000000), Color(0xF008080C))
                        )
                    )
            )
            // Top-left Episode / Status Pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .background(XuperColors.GoldPrimary, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(epBadge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            // Top-right quick remove button (Netflix/Max style)
            val removeInteraction = remember { MutableInteractionSource() }
            val removeFocused by removeInteraction.collectIsFocusedAsState()
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .onTvSelectKey(onRemove)
                    .clickable(interactionSource = removeInteraction, indication = null, onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (removeFocused) Color(0xFFDC2626) else Color(0xCC0A0A0F))
                        .border(
                            width = if (removeFocused) 2.dp else 1.dp,
                            color = if (removeFocused) Color.White else Color(0x44FFFFFF),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Quitar de Seguir viendo", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            // Center Play Icon when focused
            if (focused) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(XuperColors.GoldPrimary.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
            // Bottom info + thick progress bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = entry.item.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = timeSubtitle,
                        color = XuperColors.GoldHighlight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(Color(0x55FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(entry.progressFraction.coerceIn(0.04f, 1f))
                            .fillMaxHeight()
                            .background(XuperColors.GoldPrimary)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(
    detail: MediaDetail,
    relatedItems: List<MediaItem>,
    isFavorite: Boolean,
    userRating: Int = 0,
    downloads: List<OfflineDownloadEntry> = emptyList(),
    resumePositionMs: Long,
    historyEntry: WatchHistoryEntry? = null,
    episodeProgress: Map<String, EpisodeProgress> = emptyMap(),
    selectedSeasonNumber: Int = 1,
    watchedEpisodes: Set<String> = emptySet(),
    isDetailLoading: Boolean,
    resolving: Boolean,
    error: String?,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSetRating: (Int) -> Unit = {},
    onDownloadMovie: () -> Unit = {},
    onDownloadEpisode: (EpisodeItem) -> Unit = {},
    onPlayOfflineDownload: (OfflineDownloadEntry) -> Unit = {},
    onSearchActor: (String) -> Unit = {},
    onCreateJam: (Boolean) -> Unit = {},
    onReportBroken: (note: String, onDone: (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onPlayMovie: () -> Unit,
    onPlayFromStart: () -> Unit = onPlayMovie,
    onPlayEpisode: (EpisodeItem) -> Unit,
    onSelectSeason: (SeasonItem) -> Unit = {},
    onWatchTrailer: () -> Unit = {},
    onSelectRelated: (MediaItem) -> Unit
) {
    BackHandler(onBack = onBack)
    val playFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var heroButtonFocused by remember { mutableStateOf(true) }
    var heroFocusTick by remember { mutableIntStateOf(0) }
    var jamPublicMode by remember { mutableStateOf(false) }
    var reportStatus by remember(detail.contentId) { mutableStateOf<String?>(null) }
    val heroKeepTopModifier = Modifier.onFocusChanged {
        heroButtonFocused = it.hasFocus
        if (it.isFocused) heroFocusTick++
    }

    LaunchedEffect(detail.contentId) {
        try {
            playFocus.requestFocus()
        } catch (_: Exception) {}
        listState.scrollToItem(0)
    }

    LaunchedEffect(heroFocusTick, detail.episodes.size, isDetailLoading) {
        if (heroButtonFocused) {
            kotlinx.coroutines.delay(50)
            listState.scrollToItem(0)
        }
    }

    val hasResume = resumePositionMs > 5_000L || (detail.isSeries && historyEntry != null && historyEntry.episodeNumber > 0)
    val playLabel = when {
        detail.isSeries && historyEntry != null && historyEntry.episodeNumber > 0 -> {
            val epProg = episodeProgress[historyEntry.episodeContentId]
            val effPos = epProg?.positionMs ?: historyEntry.positionMs
            val isFinished = watchedEpisodes.contains(historyEntry.episodeContentId) ||
                historyEntry.progressFraction >= 0.85f ||
                (epProg != null && epProg.progressFraction >= 0.85f)
            if (isFinished) {
                "Siguiente: T${historyEntry.seasonNumber}:E${historyEntry.episodeNumber + 1}"
            } else if (effPos > 5_000L) {
                "Continuar T${historyEntry.seasonNumber}:E${historyEntry.episodeNumber} (${formatShortMs(effPos)})"
            } else {
                "Continuar T${historyEntry.seasonNumber}:E${historyEntry.episodeNumber}"
            }
        }
        resumePositionMs > 5_000L -> "Continuar (${formatShortMs(resumePositionMs)})"
        detail.isSeries -> "Reproducir T${selectedSeasonNumber}:E1"
        else -> "Reproducir ahora"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XuperColors.BgBlack)
    ) {
        // Vivid full-bleed cinematic backdrop
        if (detail.backdropUrl.isNotBlank() || detail.posterUrl.isNotBlank()) {
            AsyncImage(
                model = detail.backdropUrl.ifBlank { detail.posterUrl },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.52f)
            )
        }
        // Horizontal + vertical cinema scrim so artwork shines on the right while left stays crisp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xF508080B), Color(0xCC0B0B0E), Color(0x440B0B0E))
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x4408080B), Color(0x8808080B), XuperColors.BgBlack)
                    )
                )
        )

        val deviceUi = LocalDeviceUiMode.current
        val isPhone = deviceUi.isPhone
        val isCompact = deviceUi.isCompactPhone
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(if (isPhone) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                .padding(horizontal = if (isCompact) 16.dp else 34.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "hero_detail") {
                val posterContent: @Composable () -> Unit = {
                    AsyncImage(
                        model = detail.posterUrl,
                        placeholder = painterResource(id = R.drawable.bg_placeholder_vertical),
                        error = painterResource(id = R.drawable.bg_placeholder_vertical),
                        contentDescription = detail.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(if (isCompact) 142.dp else 156.dp)
                            .height(if (isCompact) 206.dp else 224.dp)
                            .shadow(20.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, Color(0x55FFFFFF), RoundedCornerShape(16.dp))
                            .background(XuperColors.SurfaceCard)
                    )
                }
                val infoContent: @Composable (Modifier) -> Unit = { mod ->
                    Column(modifier = mod) {
                        Text(
                            text = if (detail.isSeries) "DEATH TV • SERIE" else "DEATH TV • PELÍCULA",
                            color = XuperColors.GoldPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.5.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = detail.title,
                            color = XuperColors.TextPrimary,
                            fontSize = if (isCompact) 24.sp else 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = if (isCompact) 28.sp else 34.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))

                        // Rich Metadata Pills (Prime/Max style)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (detail.score.isNotBlank()) item { MetaBadge("★ ${detail.score}", star = true) }
                            if (detail.year.isNotBlank()) item { MetaBadge(detail.year) }
                            if (detail.duration.isNotBlank()) item { MetaBadge(detail.duration) }
                            item { MetaBadge("HD 1080p", accent = true) }
                            item { MetaBadge("LAT / SUB") }
                        }

                        if (detail.genres.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = detail.genres,
                                color = XuperColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // In-progress Continuity Status Banner (Netflix / Max style)
                        if (hasResume && historyEntry != null) {
                            Spacer(Modifier.height(10.dp))
                            val statusText = buildString {
                                append("▶ Dejaste esto en ")
                                if (detail.isSeries && historyEntry.episodeNumber > 0) {
                                    append("T${historyEntry.seasonNumber}:E${historyEntry.episodeNumber}")
                                    if (historyEntry.positionMs > 5_000L) {
                                        append(" • Min ${formatShortMs(historyEntry.positionMs)}")
                                    }
                                } else {
                                    append("Min ${formatShortMs(historyEntry.positionMs)}")
                                }
                                if (historyEntry.remainingMinutes > 0) {
                                    append(" • Quedan ${historyEntry.remainingMinutes}m")
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .background(Color(0x33F59E0B), RoundedCornerShape(8.dp))
                                    .border(1.dp, XuperColors.GoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = statusText,
                                    color = XuperColors.GoldHighlight,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (isDetailLoading && detail.description.isBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = XuperColors.GoldPrimary
                                )
                                Text("Cargando sinopsis y episodios...", color = XuperColors.TextWarm, fontSize = 14.sp)
                            }
                        } else {
                            Text(
                                text = detail.description.ifBlank { "Disponible en alta definición para reproducción inmediata en DEATH TV." },
                                color = XuperColors.TextWarm,
                                fontSize = if (isCompact) 14.sp else 15.sp,
                                lineHeight = 21.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (detail.cast.isNotBlank()) {
                                val actors = remember(detail.cast) {
                                    detail.cast.split(",", ";").map { it.trim() }.filter { it.isNotBlank() }.take(8)
                                }
                                if (actors.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "X-RAY • REPARTO (toca para ver filmografía)",
                                        color = XuperColors.GoldHighlight,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(actors, key = { "actor_$it" }) { actor ->
                                            FilterChipTv(
                                                label = "🎭 $actor",
                                                selected = false,
                                                onClick = { onSearchActor(actor) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        val movieDownload = remember(downloads, detail.contentId) {
                            downloads.firstOrNull { it.downloadId == detail.contentId }
                        }

                        if (isCompact) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TvActionButton(
                                    label = playLabel,
                                    primary = true,
                                    icon = Icons.Default.PlayArrow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(playFocus)
                                        .then(heroKeepTopModifier),
                                    onClick = onPlayMovie
                                )
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (hasResume) {
                                        TvActionButton(
                                            label = "Desde el inicio",
                                            primary = false,
                                            modifier = heroKeepTopModifier,
                                            onClick = onPlayFromStart
                                        )
                                    }
                                    TvActionButton(
                                        label = if (jamPublicMode) "🌐 Crear Jam Pública" else "🎉 Crear Jam",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = { onCreateJam(jamPublicMode) }
                                    )
                                    TvActionButton(
                                        label = if (jamPublicMode) "🌐 Pública" else "🔒 Privada",
                                        primary = jamPublicMode,
                                        modifier = heroKeepTopModifier,
                                        onClick = { jamPublicMode = !jamPublicMode }
                                    )
                                    if (!detail.isSeries) {
                                        val dlLabel = when (movieDownload?.status) {
                                            DownloadStatus.COMPLETED -> "✓ Ver Offline"
                                            DownloadStatus.DOWNLOADING -> "⬇ ${movieDownload.progressPercent}%"
                                            else -> "⬇ Descargar"
                                        }
                                        TvActionButton(
                                            label = dlLabel,
                                            primary = false,
                                            modifier = heroKeepTopModifier,
                                            onClick = {
                                                if (movieDownload?.status == DownloadStatus.COMPLETED) {
                                                    onPlayOfflineDownload(movieDownload)
                                                } else {
                                                    onDownloadMovie()
                                                }
                                            }
                                        )
                                    }
                                    TvActionButton(
                                        label = if (isFavorite) "En Mi Lista" else "Mi Lista",
                                        primary = false,
                                        icon = if (isFavorite) Icons.Default.Check else Icons.Default.Add,
                                        modifier = heroKeepTopModifier,
                                        onClick = onToggleFavorite
                                    )
                                    TvActionButton(
                                        label = if (userRating == 1) "👍 Te gustó" else "👍 Me gustó",
                                        primary = userRating == 1,
                                        modifier = heroKeepTopModifier,
                                        onClick = { onSetRating(1) }
                                    )
                                    TvActionButton(
                                        label = if (userRating == -1) "👎 Oculto" else "👎 No es para mí",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = { onSetRating(-1) }
                                    )
                                    TvActionButton(
                                        label = "Tráiler",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = onWatchTrailer
                                    )
                                    TvActionButton(
                                        label = if (reportStatus != null) "✓ Reportado" else "⚠ Reportar",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = {
                                            if (reportStatus == null) {
                                                onReportBroken("source=${detail.source} id=${detail.contentId}") { _, msg ->
                                                    reportStatus = msg
                                                }
                                            }
                                        }
                                    )
                                    TvActionButton(
                                        label = "Volver",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = onBack
                                    )
                                }
                                if (!reportStatus.isNullOrBlank()) {
                                    Text(reportStatus!!, color = Color(0xFF34D399), fontSize = 12.sp)
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                item {
                                    TvActionButton(
                                        label = playLabel,
                                        primary = true,
                                        icon = Icons.Default.PlayArrow,
                                        modifier = Modifier
                                            .focusRequester(playFocus)
                                            .then(heroKeepTopModifier),
                                        onClick = onPlayMovie
                                    )
                                }
                                if (hasResume) {
                                    item {
                                        TvActionButton(
                                            label = "Desde el inicio",
                                            primary = false,
                                            modifier = heroKeepTopModifier,
                                            onClick = onPlayFromStart
                                        )
                                    }
                                }
                                item {
                                    TvActionButton(
                                        label = if (jamPublicMode) "🌐 Crear Jam Pública" else "🎉 Crear Jam",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = { onCreateJam(jamPublicMode) }
                                    )
                                }
                                item {
                                    TvActionButton(
                                        label = if (jamPublicMode) "🌐 Pública" else "🔒 Privada",
                                        primary = jamPublicMode,
                                        modifier = heroKeepTopModifier,
                                        onClick = { jamPublicMode = !jamPublicMode }
                                    )
                                }
                                if (!detail.isSeries) {
                                    item {
                                        val dlLabel = when (movieDownload?.status) {
                                            DownloadStatus.COMPLETED -> "✓ Ver Offline"
                                            DownloadStatus.DOWNLOADING -> "⬇ ${movieDownload.progressPercent}%"
                                            else -> "⬇ Descargar"
                                        }
                                        TvActionButton(
                                            label = dlLabel,
                                            primary = false,
                                            modifier = heroKeepTopModifier,
                                            onClick = {
                                                if (movieDownload?.status == DownloadStatus.COMPLETED) {
                                                    onPlayOfflineDownload(movieDownload)
                                                } else {
                                                    onDownloadMovie()
                                                }
                                            }
                                        )
                                    }
                                }
                                item {
                                    TvActionButton(
                                        label = if (isFavorite) "En Mi Lista" else "Mi Lista",
                                        primary = false,
                                        icon = if (isFavorite) Icons.Default.Check else Icons.Default.Add,
                                        modifier = heroKeepTopModifier,
                                        onClick = onToggleFavorite
                                    )
                                }
                                item {
                                    TvActionButton(
                                        label = if (userRating == 1) "👍 Te gustó" else "👍 Me gustó",
                                        primary = userRating == 1,
                                        modifier = heroKeepTopModifier,
                                        onClick = { onSetRating(1) }
                                    )
                                }
                                item {
                                    TvActionButton(
                                        label = if (userRating == -1) "👎 Oculto" else "👎 No es para mí",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = { onSetRating(-1) }
                                    )
                                }
                                item {
                                    TvActionButton(
                                        label = "Tráiler",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = onWatchTrailer
                                    )
                                }
                                item {
                                    TvActionButton(
                                        label = if (reportStatus != null) "✓ Reportado" else "⚠ Reportar",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = {
                                            if (reportStatus == null) {
                                                onReportBroken("source=${detail.source} id=${detail.contentId}") { _, msg ->
                                                    reportStatus = msg
                                                }
                                            }
                                        }
                                    )
                                }
                                item {
                                    TvActionButton(
                                        label = "Volver",
                                        primary = false,
                                        modifier = heroKeepTopModifier,
                                        onClick = onBack
                                    )
                                }
                            }
                        }

                        if (!error.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(error, color = Color(0xFFF87171), fontSize = 14.sp)
                        }
                    }
                }
                if (isCompact) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        posterContent()
                        infoContent(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        posterContent()
                        infoContent(Modifier.weight(1f))
                    }
                }
            }

            // Season Selector Tabs (T1, T2, T3...) when series has multiple seasons
            if (detail.seasons.size > 1) {
                item(key = "seasons_tabs") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(detail.seasons, key = { "${it.seasonNumber}_${it.contentId}" }) { season ->
                            FilterChipTv(
                                label = "Temporada ${season.seasonNumber}",
                                selected = season.seasonNumber == selectedSeasonNumber,
                                onClick = { onSelectSeason(season) }
                            )
                        }
                    }
                }
            }

            // Netflix-style 16:9 Episode Thumbnail Cards with Watched Badge
            if (detail.episodes.isNotEmpty()) {
                item(key = "episodes_section") {
                    Column {
                        Text(
                            text = "Episodios (${detail.episodes.size})",
                            color = XuperColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(12.dp))

                        // Fast episode navigation for long series: block chips (1-20, 21-40...) + "Ir al episodio #"
                        val epBlockSize = 20
                        val hasManyEps = detail.episodes.size > 24
                        val epBlocks = remember(detail.episodes) { detail.episodes.chunked(epBlockSize) }
                        val resumeEpNumber = historyEntry?.episodeNumber ?: 0
                        val resumeBlock = remember(detail.contentId, detail.episodes.size, resumeEpNumber) {
                            val idx = detail.episodes.indexOfFirst { it.number == resumeEpNumber }
                            if (idx >= 0) idx / epBlockSize else 0
                        }
                        var selectedEpBlock by remember(detail.contentId, detail.episodes.size) { mutableIntStateOf(resumeBlock) }
                        var jumpInput by remember(detail.contentId) { mutableStateOf("") }
                        var jumpTarget by remember(detail.contentId) { mutableIntStateOf(-1) }
                        var jumpError by remember(detail.contentId) { mutableStateOf<String?>(null) }
                        val epRowState = rememberLazyListState()
                        val visibleEpisodes = if (hasManyEps) {
                            epBlocks.getOrElse(selectedEpBlock) { epBlocks.first() }
                        } else detail.episodes

                        val doJump: () -> Unit = {
                            val n = jumpInput.trim().toIntOrNull()
                            val idx = if (n != null) detail.episodes.indexOfFirst { it.number == n } else -1
                            if (idx >= 0) {
                                jumpError = null
                                selectedEpBlock = idx / epBlockSize
                                jumpTarget = n ?: -1
                            } else {
                                jumpError = "No existe el episodio ${jumpInput.trim()} (1-${detail.episodes.lastOrNull()?.number ?: detail.episodes.size})"
                            }
                        }

                        LaunchedEffect(jumpTarget, selectedEpBlock) {
                            if (jumpTarget >= 0) {
                                val idx = visibleEpisodes.indexOfFirst { it.number == jumpTarget }
                                if (idx >= 0) epRowState.animateScrollToItem(idx)
                                jumpTarget = -1
                            }
                        }
                        LaunchedEffect(detail.contentId, detail.episodes.size) {
                            if (resumeEpNumber > 0) {
                                val idx = visibleEpisodes.indexOfFirst { it.number == resumeEpNumber }
                                if (idx > 0) epRowState.scrollToItem(idx)
                            }
                        }

                        if (hasManyEps) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                itemsIndexed(epBlocks) { bIdx, block ->
                                    val first = block.first().number
                                    val last = block.last().number
                                    FilterChipTv(
                                        label = if (resumeBlock == bIdx && resumeEpNumber > 0) "▶ $first-$last" else "$first-$last",
                                        selected = bIdx == selectedEpBlock,
                                        onClick = {
                                            selectedEpBlock = bIdx
                                            jumpTarget = first
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = jumpInput,
                                    onValueChange = { jumpInput = it.filter { c -> c.isDigit() }.take(4); jumpError = null },
                                    singleLine = true,
                                    placeholder = { Text("Ir al episodio #", color = XuperColors.TextMuted, fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                                        imeAction = ImeAction.Go
                                    ),
                                    keyboardActions = KeyboardActions(onGo = { doJump() }),
                                    modifier = Modifier.width(if (isCompact) 150.dp else 190.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = XuperColors.TextPrimary,
                                        unfocusedTextColor = XuperColors.TextPrimary,
                                        focusedBorderColor = XuperColors.GoldPrimary,
                                        unfocusedBorderColor = XuperColors.BorderSubtle
                                    )
                                )
                                TvActionButton(label = "Ir", primary = true, onClick = doJump)
                                if (resumeEpNumber > 0) {
                                    TvActionButton(
                                        label = "Mi episodio (E$resumeEpNumber)",
                                        primary = false,
                                        onClick = {
                                            selectedEpBlock = resumeBlock
                                            jumpTarget = resumeEpNumber
                                        }
                                    )
                                }
                            }
                            if (!jumpError.isNullOrBlank()) {
                                Text(jumpError!!, color = Color(0xFFF87171), fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        LazyRow(
                            state = epRowState,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            items(visibleEpisodes, key = { it.contentId }) { ep ->
                                val epProg = episodeProgress[ep.contentId]
                                val isWatched = watchedEpisodes.contains(ep.contentId) || (epProg != null && epProg.progressFraction >= 0.92f)
                                val isInProgress = !isWatched && epProg != null && epProg.positionMs > 5_000L
                                val interactionSource = remember { MutableInteractionSource() }
                                val focused by interactionSource.collectIsFocusedAsState()
                                val scale by animateFloatAsState(
                                    targetValue = if (focused) 1.05f else 1f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
                                    label = "epScale"
                                )
                                Box(
                                    modifier = Modifier
                                        .width(if (isCompact) 216.dp else 280.dp)
                                        .height(if (isCompact) 124.dp else 160.dp)
                                        .scale(scale)
                                        .shadow(if (focused) 16.dp else 4.dp, RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(XuperColors.SurfaceCard)
                                        .border(
                                            width = if (focused) 2.5.dp else if (isInProgress) 1.5.dp else 1.dp,
                                            color = if (focused) XuperColors.FocusWhite else if (isInProgress) XuperColors.GoldPrimary else XuperColors.BorderSubtle,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .onTvSelectKey { onPlayEpisode(ep) }
                                        .clickable(interactionSource = interactionSource, indication = null) { onPlayEpisode(ep) }
                                ) {
                                    AsyncImage(
                                        model = ep.posterUrl.ifBlank { detail.backdropUrl.ifBlank { detail.posterUrl } },
                                        contentDescription = ep.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().alpha(if (focused) 0.85f else 0.6f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color(0x22000000), Color(0x66000000), Color(0xF208080B))
                                                )
                                            )
                                    )
                                    // Top badges: episode number + optional duration on left, watched/progress on right
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .padding(if (isCompact) 8.dp else 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f, fill = false),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .background(XuperColors.GoldPrimary, RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text("EP ${ep.number}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
                                            }
                                            if (ep.duration.isNotBlank()) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(Color(0xBB0A0A0F), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                                ) {
                                                    Text(
                                                        text = ep.duration,
                                                        color = XuperColors.TextWarm,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        if (isWatched) {
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(Color(0xDD059669), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text("✓ VISTO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
                                            }
                                        } else if (isInProgress && epProg != null) {
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(Color(0xE6D97706), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = "▶ ${formatShortMs(epProg.positionMs)}",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Black,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                    // Center Play Icon on focus
                                    if (focused) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(XuperColors.GoldPrimary.copy(alpha = 0.92f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                        }
                                    }
                                    val epDl = downloads.firstOrNull { it.downloadId == ep.contentId }
                                    val epDlLabel = when (epDl?.status) {
                                        DownloadStatus.COMPLETED -> if (isCompact) "✓ OFF" else "✓ OFFLINE"
                                        DownloadStatus.DOWNLOADING -> "⬇ ${epDl.progressPercent}%"
                                        else -> "⬇"
                                    }
                                    val dlInteraction = remember { MutableInteractionSource() }
                                    val dlFocused by dlInteraction.collectIsFocusedAsState()
                                    val onEpDownloadClick: () -> Unit = {
                                        if (epDl?.status == DownloadStatus.COMPLETED) {
                                            onPlayOfflineDownload(epDl)
                                        } else {
                                            onDownloadEpisode(ep)
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = if (isCompact) 10.dp else 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = ep.title,
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (ep.description.isNotBlank()) {
                                                    Text(
                                                        text = ep.description,
                                                        color = XuperColors.TextSecondary,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                } else if (isInProgress && epProg != null && epProg.remainingMinutes > 0) {
                                                    Text(
                                                        text = "Quedan ${epProg.remainingMinutes} min",
                                                        color = XuperColors.GoldHighlight,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Surface(
                                                onClick = onEpDownloadClick,
                                                interactionSource = dlInteraction,
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (epDl?.status == DownloadStatus.COMPLETED) Color(0xDD059669) else Color(0xCC0A0A0F),
                                                border = BorderStroke(
                                                    width = if (dlFocused) 2.dp else 1.dp,
                                                    color = if (dlFocused) XuperColors.FocusWhite else Color(0x44FFFFFF)
                                                ),
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
                                                    .onTvSelectKey(onEpDownloadClick)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                                ) {
                                                    Text(epDlLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
                                                }
                                            }
                                        }
                                        // Per-episode progress bar (Netflix/Max style)
                                        if (isInProgress || isWatched) {
                                            val frac = if (isWatched) 1f else (epProg?.progressFraction ?: 0f).coerceIn(0.05f, 1f)
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .background(Color(0x44FFFFFF))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(frac)
                                                        .fillMaxHeight()
                                                        .background(if (isWatched) Color(0xFF10B981) else XuperColors.GoldPrimary)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // "More Like This" row so Movies & Series screens feel rich and interactive
            if (relatedItems.isNotEmpty()) {
                item(key = "related_section") {
                    Column {
                        Text(
                            text = "También te puede gustar",
                            color = XuperColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)
                        ) {
                            items(relatedItems, key = { "rel_${it.contentId}" }) { item ->
                                MediaPosterCard(
                                    item = item,
                                    onClick = { onSelectRelated(item) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (resolving) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = XuperColors.GoldPrimary)
                    Spacer(Modifier.height(12.dp))
                    Text("Cargando video...", color = XuperColors.TextPrimary, fontSize = 16.sp)
                }
            }
        }
    }
}

private fun formatShortMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
