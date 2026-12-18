package com.xupertv.androidtv.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xupertv.androidtv.LocalSystemPipState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.xupertv.androidtv.data.jam.JamRoomState
import com.xupertv.androidtv.data.live.EpgAndLiveHelper
import com.xupertv.androidtv.data.model.EpisodeItem
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.network.XuperHttpClient
import com.xupertv.androidtv.data.profile.EpisodeProgress
import com.xupertv.androidtv.ui.theme.XuperColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class SelectableTrack(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val isSelected: Boolean
)

@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(
    stream: ResolvedStream,
    startPositionMs: Long = 0L,
    liveChannels: List<LiveChannel> = emptyList(),
    currentChannelCode: String = "",
    lastLiveChannel: LiveChannel? = null,
    nextEpisodeTitle: String? = null,
    episodes: List<EpisodeItem> = emptyList(),
    currentEpisodeId: String = "",
    watchedEpisodes: Set<String> = emptySet(),
    episodeProgress: Map<String, EpisodeProgress> = emptyMap(),
    castInfo: String = "",
    synopsisInfo: String = "",
    subtitleSize: String = "MEDIUM",
    subtitleColor: String = "WHITE",
    preferredAudioLang: String = "es",
    onUpdateSubtitlePrefs: ((size: String?, color: String?, audioLang: String?) -> Unit)? = null,
    onPlayNextEpisode: (() -> Unit)? = null,
    onSelectEpisode: ((EpisodeItem) -> Unit)? = null,
    onPrefetchNextEpisode: (() -> Unit)? = null,
    onZapChannel: ((LiveChannel) -> Unit)? = null,
    onSwapLastChannel: (() -> Unit)? = null,
    onMinimizePip: (() -> Unit)? = null,
    onSaveProgress: ((positionMs: Long, durationMs: Long) -> Unit)? = null,
    jamRoom: JamRoomState? = null,
    onJamHostSync: ((isPlaying: Boolean, positionMs: Long, speed: Float, force: Boolean) -> Unit)? = null,
    onJamSendChat: ((text: String, isReaction: Boolean) -> Unit)? = null,
    screensaverItems: List<com.xupertv.androidtv.data.model.MediaItem> = emptyList(),
    onBack: (positionMs: Long, durationMs: Long) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val systemPip = LocalSystemPipState.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val activity = remember(context) { context as? Activity }
    val isTvDevice = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }
    var forcePortrait by remember { mutableStateOf(false) }

    // Register player as active for automatic Android Picture-in-Picture on Home/app switch
    DisposableEffect(systemPip) {
        systemPip.setPlayerActive(true)
        onDispose { systemPip.setPlayerActive(false) }
    }

    // Hide status bar & 3-button navigation bar in fullscreen player (Immersive Sticky) and restore on exit
    DisposableEffect(activity, isTvDevice) {
        if (!isTvDevice && activity != null) {
            val ctrl = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            if (!isTvDevice && activity != null) {
                val ctrl = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // On phones: enter fullscreen landscape during video playback and restore auto-orientation on exit
    DisposableEffect(activity, isTvDevice, forcePortrait) {
        if (!isTvDevice && activity != null) {
            activity.requestedOrientation = if (forcePortrait) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
        onDispose {
            if (!isTvDevice && activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val currentLiveChannel = remember(liveChannels, currentChannelCode) {
        liveChannels.firstOrNull { it.channelCode == currentChannelCode }
    }
    val currentEpg = remember(currentLiveChannel) {
        currentLiveChannel?.let { EpgAndLiveHelper.getCurrentEpg(it) }
    }

    val candidateUrls = remember(stream) {
        val list = mutableListOf<String>()
        list.add(stream.url)
        val flipped = if (stream.url.startsWith("https://")) {
            stream.url.replaceFirst("https://", "http://")
        } else if (stream.url.startsWith("http://")) {
            stream.url.replaceFirst("http://", "https://")
        } else {
            ""
        }
        if (flipped.isNotBlank()) list.add(flipped)
        list.addAll(stream.backupUrls)
        list.distinct()
    }

    var urlIndex by remember(stream) { mutableIntStateOf(0) }
    var isPlaying by remember(stream) { mutableStateOf(true) }
    var isBuffering by remember(stream) { mutableStateOf(true) }
    var errorMessage by remember(stream) { mutableStateOf<String?>(null) }
    var showOverlay by remember { mutableStateOf(true) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var showTracksPanel by remember { mutableStateOf(false) }
    var positionMs by remember(stream) { mutableLongStateOf(0L) }
    var durationMs by remember(stream) { mutableLongStateOf(0L) }
    var speedIndex by remember { mutableIntStateOf(1) }
    var resizeModeIndex by remember { mutableIntStateOf(0) }
    var qualityBadge by remember(stream) { mutableStateOf(if (stream.isHls) "HLS" else "HD") }
    var audioTracks by remember(stream) { mutableStateOf<List<SelectableTrack>>(emptyList()) }
    var textTracks by remember(stream) { mutableStateOf<List<SelectableTrack>>(emptyList()) }
    var showNextEpPrompt by remember(stream) { mutableStateOf(false) }
    var nextEpCountdown by remember(stream) { mutableIntStateOf(10) }
    var nextEpDismissed by remember(stream) { mutableStateOf(false) }
    var overlayInteractionTick by remember { mutableIntStateOf(0) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var seekFeedbackAtMs by remember { mutableLongStateOf(0L) }
    val showSeekBadge: (String) -> Unit = { label ->
        seekFeedbackText = label
        seekFeedbackAtMs = System.currentTimeMillis()
    }
    var controlsLocked by remember { mutableStateOf(false) }
    val sleepOptions = remember { listOf(0, 15, 30, 60, 90) }
    var sleepOptionIndex by remember { mutableIntStateOf(0) }
    var sleepRemainingSec by remember { mutableIntStateOf(0) }
    var numericBuffer by remember { mutableStateOf("") }
    var localSubSize by remember(subtitleSize) { mutableStateOf(subtitleSize) }
    var localSubColor by remember(subtitleColor) { mutableStateOf(subtitleColor) }

    val speeds = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    val resizeModes = remember {
        listOf(
            "Ajustar" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
            "Zoom" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            "Estirar" to AspectRatioFrameLayout.RESIZE_MODE_FILL
        )
    }

    val focusRequester = remember { FocusRequester() }
    val playButtonFocus = remember { FocusRequester() }
    val retryButtonFocus = remember { FocusRequester() }
    val channelDrawerFocus = remember { FocusRequester() }
    val tracksPanelFocus = remember { FocusRequester() }

    val exoPlayer = remember(stream) {
        val effectiveHeaders = buildMap {
            putAll(stream.headers)
            if (keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
            }
        }
        val mediaClient = XuperHttpClient.buildMediaClient(effectiveHeaders)
        val dataSourceFactory = OkHttpDataSource.Factory(mediaClient)
            .setUserAgent(effectiveHeaders["User-Agent"] ?: effectiveHeaders["user-agent"] ?: "Mozilla/5.0")
            .setDefaultRequestProperties(effectiveHeaders)
        // Fast-Start Cinema LoadControl: starts playback in ~700ms instead of default 2500ms
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // minBufferMs
                45_000, // maxBufferMs
                700,    // bufferForPlaybackMs (3.5x faster start!)
                1_500   // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
    }

    var lastKnownDurationMs by remember(stream.url) { mutableLongStateOf(0L) }
    var appliedInitialSeek by remember(stream.url) { mutableStateOf(false) }

    val exitPlayer = {
        val curPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val curDur = exoPlayer.duration.takeIf { it > 0L } ?: lastKnownDurationMs
        onBack(curPos, curDur)
    }

    var showEpisodesDrawer by remember { mutableStateOf(false) }
    var showXRayPanel by remember { mutableStateOf(false) }
    var showJamChat by remember { mutableStateOf(false) }
    var showMoreSettings by remember { mutableStateOf(false) }
    var floatingJamBanner by remember { mutableStateOf<String?>(null) }
    var lastSeenJamMsgId by remember { mutableStateOf("") }
    var nextEpPrefetched by remember(stream.url) { mutableStateOf(false) }

    val closeAllDrawers: () -> Unit = {
        showEpisodesDrawer = false
        showXRayPanel = false
        showJamChat = false
        showChannelDrawer = false
        showTracksPanel = false
        showMoreSettings = false
    }

    BackHandler {
        when {
            showMoreSettings -> showMoreSettings = false
            showJamChat -> showJamChat = false
            showEpisodesDrawer -> showEpisodesDrawer = false
            showXRayPanel -> showXRayPanel = false
            showChannelDrawer -> showChannelDrawer = false
            showTracksPanel -> showTracksPanel = false
            else -> exitPlayer()
        }
    }

    fun zapRelative(delta: Int) {
        if (!stream.isLive || liveChannels.size < 2 || onZapChannel == null) return
        val curIdx = liveChannels.indexOfFirst { it.channelCode == currentChannelCode }.takeIf { it >= 0 } ?: 0
        val nextIdx = (curIdx + delta + liveChannels.size) % liveChannels.size
        onZapChannel(liveChannels[nextIdx])
    }

    fun refreshTracksAndQuality(tracks: Tracks) {
        val aList = mutableListOf<SelectableTrack>()
        val tList = mutableListOf<SelectableTrack>()
        for (group in tracks.groups) {
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lbl = listOfNotNull(
                            fmt.label,
                            fmt.language?.uppercase()
                        ).firstOrNull { it.isNotBlank() } ?: "Audio ${aList.size + 1}"
                        aList.add(SelectableTrack(lbl, group, i, group.isTrackSelected(i)))
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lbl = listOfNotNull(
                            fmt.label,
                            fmt.language?.uppercase()
                        ).firstOrNull { it.isNotBlank() } ?: "Subtítulo ${tList.size + 1}"
                        tList.add(SelectableTrack(lbl, group, i, group.isTrackSelected(i)))
                    }
                }
            }
        }
        audioTracks = aList
        textTracks = tList

        val vf = exoPlayer.videoFormat
        if (vf != null && vf.height > 0) {
            val res = when {
                vf.height >= 2000 -> "4K UHD"
                vf.height >= 1000 -> "1080p"
                vf.height >= 700 -> "720p"
                else -> "${vf.height}p"
            }
            val codec = if ((vf.codecs ?: "").contains("hev", true) || (vf.codecs ?: "").contains("hvc", true)) " HEVC" else ""
            qualityBadge = "$res$codec"
        }
    }

    fun loadCandidate(index: Int) {
        val targetUrl = candidateUrls.getOrNull(index) ?: return
        val subConfigs = stream.subtitles.map { sub ->
            val mime = if (sub.format.equals("vtt", true) || sub.url.contains(".vtt", true)) {
                MimeTypes.TEXT_VTT
            } else {
                MimeTypes.APPLICATION_SUBRIP
            }
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(mime)
                .setLanguage(sub.language)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }
        val builder = MediaItem.Builder()
            .setUri(targetUrl)
            .setSubtitleConfigurations(subConfigs)
        if (stream.isHls || targetUrl.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        } else if (!stream.mimeType.isNullOrBlank()) {
            builder.setMimeType(stream.mimeType)
        }
        errorMessage = null
        isBuffering = true
        exoPlayer.setMediaItem(builder.build())
        exoPlayer.prepare()
        if (!stream.isLive && startPositionMs > 3000L) {
            exoPlayer.seekTo(startPositionMs)
        }
        exoPlayer.playWhenReady = true
        if (preferredAudioLang.isNotBlank() && preferredAudioLang != "orig") {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setPreferredAudioLanguage(preferredAudioLang)
                .build()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    val dur = exoPlayer.duration.takeIf { it > 0L } ?: lastKnownDurationMs
                    if (dur > 0L) {
                        lastKnownDurationMs = dur
                        durationMs = dur
                    }
                    if (!appliedInitialSeek && !stream.isLive && startPositionMs > 3_000L) {
                        appliedInitialSeek = true
                        val safeTarget = if (dur > 0L) startPositionMs.coerceAtMost((dur - 3_000L).coerceAtLeast(0L)) else startPositionMs
                        if (kotlin.math.abs(exoPlayer.currentPosition - safeTarget) > 2_000L) {
                            exoPlayer.seekTo(safeTarget)
                        }
                    }
                    errorMessage = null
                    refreshTracksAndQuality(exoPlayer.currentTracks)
                    candidateUrls.getOrNull(urlIndex)?.let {
                        com.xupertv.androidtv.data.provider.MagisClient.markFastVodHost(it)
                    }
                }
                if (playbackState == Player.STATE_ENDED) {
                    if (!stream.isLive) {
                        val finalDur = exoPlayer.duration.takeIf { it > 0L } ?: lastKnownDurationMs
                        if (finalDur > 0L) {
                            onSaveProgress?.invoke(finalDur, finalDur)
                        }
                    }
                    if (!nextEpisodeTitle.isNullOrBlank() && onPlayNextEpisode != null && !nextEpDismissed) {
                        showNextEpPrompt = true
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracksAndQuality(tracks)
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing && !stream.isLive) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = exoPlayer.duration.takeIf { it > 0L } ?: lastKnownDurationMs
                    if (pos > 3_000L) {
                        onSaveProgress?.invoke(pos, dur)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (urlIndex + 1 < candidateUrls.size) {
                    urlIndex += 1
                    loadCandidate(urlIndex)
                } else {
                    isBuffering = false
                    val cause = error.cause
                    errorMessage = if (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                        cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
                    ) {
                        "Señal caída o bloqueada (HTTP ${cause.responseCode}). Prueba otro canal o usa 'Comprobar señales'."
                    } else {
                        "Error de reproducción: ${error.errorCodeName}"
                    }
                    showOverlay = true
                }
            }
        }
        exoPlayer.addListener(listener)
        loadCandidate(0)

        onDispose {
            if (!stream.isLive) {
                val finalPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val finalDur = exoPlayer.duration.takeIf { it > 0L } ?: lastKnownDurationMs
                if (finalPos > 2_000L) {
                    onSaveProgress?.invoke(finalPos, finalDur)
                }
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Pause when leaving the app, EXCEPT when entering Android Picture-in-Picture mode
    val lifecycleOwner = LocalLifecycleOwner.current
    var wasPlayingBeforeBackground by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (!stream.isLive) {
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val dur = exoPlayer.duration.takeIf { it > 0L } ?: lastKnownDurationMs
                        if (pos > 2_000L) {
                            onSaveProgress?.invoke(pos, dur)
                        }
                    }
                    val inPip = (activity?.isInPictureInPictureMode == true) || systemPip.isInPipMode
                    if (!inPip && (exoPlayer.isPlaying || exoPlayer.playWhenReady)) {
                        wasPlayingBeforeBackground = true
                        exoPlayer.playWhenReady = false
                        exoPlayer.pause()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    val inPip = (activity?.isInPictureInPictureMode == true) || systemPip.isInPipMode
                    if (!inPip && (exoPlayer.isPlaying || exoPlayer.playWhenReady)) {
                        wasPlayingBeforeBackground = true
                        exoPlayer.playWhenReady = false
                        exoPlayer.pause()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (wasPlayingBeforeBackground) {
                        wasPlayingBeforeBackground = false
                        exoPlayer.playWhenReady = true
                        exoPlayer.play()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        var checkpointTicks = 0
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val liveDur = exoPlayer.duration.takeIf { it > 0L } ?: lastKnownDurationMs
            if (liveDur > 0L) lastKnownDurationMs = liveDur
            durationMs = liveDur
            if (!stream.isLive && isPlaying && positionMs > 3_000L) {
                checkpointTicks++
                if (checkpointTicks >= 10) { // Every ~5s auto-save checkpoint
                    checkpointTicks = 0
                    onSaveProgress?.invoke(positionMs, lastKnownDurationMs)
                }
            }
            if (!stream.isLive && durationMs > 30_000L && !nextEpisodeTitle.isNullOrBlank()) {
                val remaining = durationMs - positionMs
                if (remaining in 1..35_000L && !nextEpPrefetched) {
                    nextEpPrefetched = true
                    onPrefetchNextEpisode?.invoke()
                }
                if (remaining in 1..15_000L && !nextEpDismissed) {
                    showNextEpPrompt = true
                }
            }
            if (seekFeedbackText != null && System.currentTimeMillis() - seekFeedbackAtMs >= 1_000L) {
                seekFeedbackText = null
            }
            delay(500L)
        }
    }

    LaunchedEffect(showNextEpPrompt) {
        if (showNextEpPrompt && onPlayNextEpisode != null) {
            nextEpCountdown = 10
            while (nextEpCountdown > 0 && showNextEpPrompt) {
                delay(1000L)
                nextEpCountdown -= 1
            }
            if (showNextEpPrompt && nextEpCountdown == 0) {
                if (!stream.isLive && lastKnownDurationMs > 0L) {
                    onSaveProgress?.invoke(lastKnownDurationMs, lastKnownDurationMs)
                }
                onPlayNextEpisode()
            }
        }
    }

    LaunchedEffect(systemPip.isInPipMode) {
        if (systemPip.isInPipMode) {
            showOverlay = false
            closeAllDrawers()
        }
    }

    LaunchedEffect(showOverlay, isPlaying, showChannelDrawer, showTracksPanel, showEpisodesDrawer, showXRayPanel, showJamChat, showMoreSettings, overlayInteractionTick) {
        if (showOverlay && isPlaying && errorMessage == null && !showChannelDrawer && !showTracksPanel && !showEpisodesDrawer && !showXRayPanel && !showJamChat && !showMoreSettings) {
            delay(5500L)
            showOverlay = false
        }
    }

    // Jam Host periodic & immediate sync heartbeat (only when playback is READY so we don't spam 0ms while loading)
    LaunchedEffect(jamRoom?.code, jamRoom?.isHost, isPlaying, speedIndex) {
        if (jamRoom != null && jamRoom.isHost) {
            if (exoPlayer.playbackState == Player.STATE_READY) {
                onJamHostSync?.invoke(isPlaying, exoPlayer.currentPosition.coerceAtLeast(0L), speeds[speedIndex], true)
            }
            while (true) {
                delay(2_500L)
                if (exoPlayer.playbackState == Player.STATE_READY) {
                    onJamHostSync?.invoke(exoPlayer.isPlaying, exoPlayer.currentPosition.coerceAtLeast(0L), speeds[speedIndex], false)
                }
            }
        }
    }

    // Jam Guest automatic sync to Host (NEVER seek while buffering/connecting, plus 5s cooldown!)
    var lastGuestSeekMs by remember(stream.url) { mutableLongStateOf(0L) }
    LaunchedEffect(jamRoom?.updatedAt, jamRoom?.isPlaying, jamRoom?.positionMs, jamRoom?.playbackSpeed, isBuffering) {
        if (jamRoom != null && !jamRoom.isHost) {
            // Only sync once ExoPlayer has finished connecting and is actually READY
            if (exoPlayer.playbackState != Player.STATE_READY) return@LaunchedEffect

            if (exoPlayer.playWhenReady != jamRoom.isPlaying) {
                exoPlayer.playWhenReady = jamRoom.isPlaying
                floatingJamBanner = "🎉 ${jamRoom.hostName} ${if (jamRoom.isPlaying) "reanudó ▶" else "pausó ⏸"}"
            }
            val now = System.currentTimeMillis()
            if (now - lastGuestSeekMs >= 5_000L) {
                val elapsed = if (jamRoom.isPlaying) (now - jamRoom.updatedAt).coerceIn(0L, 12_000L) else 0L
                val targetPos = (jamRoom.positionMs + elapsed).coerceAtLeast(0L)
                if (kotlin.math.abs(exoPlayer.currentPosition - targetPos) > 3_200L) {
                    lastGuestSeekMs = now
                    exoPlayer.seekTo(targetPos)
                    floatingJamBanner = "🔄 Sincronizado con ${jamRoom.hostName}"
                }
            }
        }
    }

    // Jam Live floating chat/reaction toast
    LaunchedEffect(jamRoom?.messages?.lastOrNull()?.id) {
        val last = jamRoom?.messages?.lastOrNull() ?: return@LaunchedEffect
        if (last.id != lastSeenJamMsgId && last.timestamp > System.currentTimeMillis() - 15_000L) {
            lastSeenJamMsgId = last.id
            floatingJamBanner = if (last.isReaction) {
                "${last.text}  ${last.sender}"
            } else {
                "💬 ${last.sender}: ${last.text}"
            }
        }
    }

    LaunchedEffect(floatingJamBanner) {
        if (floatingJamBanner != null) {
            delay(3_500L)
            floatingJamBanner = null
        }
    }

    LaunchedEffect(seekFeedbackAtMs) {
        if (seekFeedbackText != null) {
            delay(950L)
            if (System.currentTimeMillis() - seekFeedbackAtMs >= 900L) {
                seekFeedbackText = null
            }
        }
    }

    // Sleep Timer countdown -> auto pause & exit
    LaunchedEffect(sleepRemainingSec) {
        if (sleepRemainingSec > 0) {
            delay(1000L)
            val next = sleepRemainingSec - 1
            sleepRemainingSec = next
            if (next == 0) {
                exoPlayer.pause()
                exitPlayer()
            }
        }
    }

    // Numeric zapping buffer (press 0-9 on TV remote to jump directly to channel number)
    LaunchedEffect(numericBuffer) {
        if (numericBuffer.isNotBlank() && stream.isLive && liveChannels.isNotEmpty()) {
            delay(1400L)
            val num = numericBuffer.toIntOrNull()
            numericBuffer = ""
            if (num != null) {
                val match = liveChannels.firstOrNull { it.channelNumber == num }
                if (match != null) {
                    onZapChannel?.invoke(match)
                }
            }
        }
    }

    LaunchedEffect(showOverlay, showChannelDrawer, showTracksPanel, errorMessage) {
        delay(60L)
        try {
            when {
                errorMessage != null -> retryButtonFocus.requestFocus()
                showChannelDrawer -> channelDrawerFocus.requestFocus()
                showTracksPanel -> tracksPanelFocus.requestFocus()
                showOverlay -> playButtonFocus.requestFocus()
                else -> focusRequester.requestFocus()
            }
        } catch (_: Exception) {}
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (errorMessage != null || showChannelDrawer || showTracksPanel || showNextEpPrompt) {
                    return@onPreviewKeyEvent false
                }
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                if (controlsLocked) {
                    return@onPreviewKeyEvent code != KeyEvent.KEYCODE_DPAD_CENTER && code != KeyEvent.KEYCODE_ENTER
                }

                // Direct numeric zapping on Live TV (keys 0..9)
                if (stream.isLive && code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) {
                    val digit = (code - KeyEvent.KEYCODE_0).toString()
                    numericBuffer = (numericBuffer + digit).take(4)
                    return@onPreviewKeyEvent true
                }

                // When controls HUD is open: let D-pad Left/Right/Center navigate & click all controls!
                if (showOverlay) {
                    overlayInteractionTick++
                    return@onPreviewKeyEvent when (code) {
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            if (!stream.isLive) {
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L)))
                                showSeekBadge("+10s")
                            }
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            if (!stream.isLive) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                showSeekBadge("-10s")
                            }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            showOverlay = false
                            true
                        }
                        KeyEvent.KEYCODE_CHANNEL_UP -> {
                            if (stream.isLive && liveChannels.size > 1) zapRelative(-1)
                            true
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            if (stream.isLive && liveChannels.size > 1) zapRelative(1)
                            true
                        }
                        else -> false
                    }
                }

                // When fullscreen (HUD hidden): quick shortcuts + open HUD with Center/Up/Down
                when (code) {
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showOverlay = true
                        overlayInteractionTick++
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        if (!stream.isLive) {
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L)))
                            showSeekBadge("+10s")
                        } else if (liveChannels.isNotEmpty()) {
                            showChannelDrawer = true
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        if (!stream.isLive) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            showSeekBadge("-10s")
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_CHANNEL_UP -> {
                        if (stream.isLive && liveChannels.size > 1) {
                            zapRelative(-1)
                        } else {
                            showOverlay = true
                            overlayInteractionTick++
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        if (stream.isLive && liveChannels.size > 1) {
                            zapRelative(1)
                        } else {
                            showOverlay = true
                            overlayInteractionTick++
                        }
                        true
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(stream.isLive, controlsLocked) {
                    detectTapGestures(
                        onTap = {
                            if (!controlsLocked) {
                                showOverlay = !showOverlay
                                overlayInteractionTick++
                            }
                        },
                        onDoubleTap = { offset ->
                            if (!controlsLocked && !stream.isLive) {
                                val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                                val target = (exoPlayer.currentPosition + delta)
                                    .coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
                                exoPlayer.seekTo(target)
                                showSeekBadge(if (delta < 0) "-10s" else "+10s")
                                overlayInteractionTick++
                            }
                        }
                    )
                },
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    resizeMode = resizeModes[resizeModeIndex].second
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
                view.resizeMode = resizeModes[resizeModeIndex].second
                view.subtitleView?.let { sv ->
                    val fg = if (localSubColor == "YELLOW") android.graphics.Color.parseColor("#FFE047") else android.graphics.Color.WHITE
                    sv.setStyle(
                        CaptionStyleCompat(
                            fg,
                            android.graphics.Color.parseColor("#88000000"),
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            android.graphics.Color.BLACK,
                            null
                        )
                    )
                    val fraction = when (localSubSize) {
                        "SMALL" -> 0.042f
                        "LARGE" -> 0.078f
                        else -> 0.056f
                    }
                    sv.setFractionalTextSize(fraction)
                }
            }
        )

        if (isBuffering) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xAA0A0A0E), RoundedCornerShape(14.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(color = XuperColors.GoldPrimary)
                Text(
                    text = if (candidateUrls.size > 1 && urlIndex > 0) "Conectando servidor ${urlIndex + 1}/${candidateUrls.size}..." else "Cargando señal HD...",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (seekFeedbackText != null && !showOverlay) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xCC0D0D12), RoundedCornerShape(14.dp))
                    .border(1.5.dp, XuperColors.GoldPrimary, RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        if (errorMessage != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(XuperColors.SurfaceCard, RoundedCornerShape(16.dp))
                    .border(1.dp, XuperColors.GoldPrimary, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(errorMessage.orEmpty(), color = XuperColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PlayerHudChip(
                        label = "Reintentar",
                        modifier = Modifier.focusRequester(retryButtonFocus),
                        primary = true
                    ) {
                        urlIndex = 0
                        loadCandidate(0)
                    }
                    PlayerHudChip(label = "Volver") {
                        exitPlayer()
                    }
                }
            }
        }

        // Numeric Channel Zapping OSD (e.g. CH 105)
        if (numericBuffer.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 74.dp, end = 36.dp)
                    .background(Color(0xEE0D0D14), RoundedCornerShape(14.dp))
                    .border(2.dp, XuperColors.GoldPrimary, RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text("CH $numericBuffer", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }
        }

        // Control Lock Floating Unlock Button
        if (controlsLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(28.dp)
            ) {
                PlayerHudChip("Desbloquear", Icons.Default.LockOpen, primary = true) {
                    controlsLocked = false
                    showOverlay = true
                    overlayInteractionTick++
                }
            }
        }

        // Top HUD with back button, title, quality, sleep timer & server badges
        AnimatedVisibility(
            visible = showOverlay && !controlsLocked && errorMessage == null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { -it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 2 }),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xE6000000), Color.Transparent)))
                    .padding(horizontal = 28.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerHudChip("Salir", Icons.AutoMirrored.Filled.ArrowBack) {
                    exitPlayer()
                }
                Spacer(Modifier.width(12.dp))
                if (stream.isLive) {
                    Box(
                        modifier = Modifier
                            .background(XuperColors.LiveRed, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("EN VIVO", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = stream.title,
                    color = XuperColors.TextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .background(XuperColors.GoldBadgeBg, RoundedCornerShape(6.dp))
                        .border(1.dp, XuperColors.GoldPrimary, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(qualityBadge, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (sleepRemainingSec > 0) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(Color(0xAA1E1B4B), RoundedCornerShape(6.dp))
                            .border(1.dp, Color(0xFF818CF8), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        val mins = (sleepRemainingSec + 59) / 60
                        Text("⏱ ${mins}m", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (candidateUrls.size > 1) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(Color(0x8817171D), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("SRV ${urlIndex + 1}/${candidateUrls.size}", color = XuperColors.TextWarm, fontSize = 11.sp)
                    }
                }
            }
        }

        // Bottom HUD with pro controls
        AnimatedVisibility(
            visible = showOverlay && !controlsLocked && errorMessage == null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000))))
                    .padding(horizontal = 36.dp, vertical = 20.dp)
            ) {
                if (stream.isLive && currentEpg != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AHORA: ${currentEpg.nowTitle} (${currentEpg.timeRange})",
                            color = XuperColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "SIGUIENTE: ${currentEpg.nextTitle}",
                            color = XuperColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { currentEpg.progress },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = XuperColors.LiveRed,
                        trackColor = Color(0x33FFFFFF)
                    )
                    Spacer(Modifier.height(10.dp))
                } else if (!stream.isLive && durationMs > 0L) {
                    val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
                    Slider(
                        value = progress,
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toLong().coerceIn(0L, durationMs)
                            positionMs = target
                            exoPlayer.seekTo(target)
                            overlayInteractionTick++
                        },
                        modifier = Modifier.fillMaxWidth().height(26.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = XuperColors.GoldPrimary,
                            inactiveTrackColor = Color(0x44FFFFFF)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatTime(positionMs), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("-${formatTime(remainingMs)}  •  ${formatTime(durationMs)}", color = XuperColors.TextWarm, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                LazyRow(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    item(key = "ctrl_play") {
                        PlayerHudChip(
                            label = if (isPlaying) "Pausa" else "Play",
                            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            modifier = Modifier.focusRequester(playButtonFocus),
                            primary = true
                        ) {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            overlayInteractionTick++
                        }
                    }
                    if (!stream.isLive) {
                        item(key = "ctrl_rew") {
                            PlayerHudChip("-10s", Icons.Default.Replay10) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                overlayInteractionTick++
                            }
                        }
                        item(key = "ctrl_ff") {
                            PlayerHudChip("+10s", Icons.Default.Forward10) {
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L)))
                                overlayInteractionTick++
                            }
                        }
                        if (episodes.size > 1 && onSelectEpisode != null) {
                            item(key = "ctrl_episodes") {
                                PlayerHudChip("Episodios (${episodes.size})", Icons.Default.List) {
                                    val next = !showEpisodesDrawer
                                    closeAllDrawers()
                                    showEpisodesDrawer = next
                                    overlayInteractionTick++
                                }
                            }
                        }
                        if (onPlayNextEpisode != null) {
                            item(key = "ctrl_next") {
                                PlayerHudChip("Siguiente", Icons.Default.SkipNext) {
                                    onPlayNextEpisode()
                                }
                            }
                        }
                        if (jamRoom != null && onJamSendChat != null) {
                            item(key = "ctrl_jam_chat") {
                                PlayerHudChip("💬 Chat (${jamRoom.memberCount})") {
                                    val next = !showJamChat
                                    closeAllDrawers()
                                    showJamChat = next
                                    overlayInteractionTick++
                                }
                            }
                            item(key = "ctrl_jam_fire") {
                                PlayerHudChip("🔥") {
                                    onJamSendChat("🔥", true)
                                    overlayInteractionTick++
                                }
                            }
                            item(key = "ctrl_jam_laugh") {
                                PlayerHudChip("😂") {
                                    onJamSendChat("😂", true)
                                    overlayInteractionTick++
                                }
                            }
                        }
                    } else if (liveChannels.isNotEmpty()) {
                        item(key = "ctrl_channels") {
                            PlayerHudChip("Canales", Icons.Default.List) {
                                val next = !showChannelDrawer
                                closeAllDrawers()
                                showChannelDrawer = next
                                overlayInteractionTick++
                            }
                        }
                        if (lastLiveChannel != null && onSwapLastChannel != null) {
                            item(key = "ctrl_last") {
                                PlayerHudChip("Último: ${lastLiveChannel.name.take(10)}", Icons.Default.SwapHoriz) {
                                    onSwapLastChannel()
                                }
                            }
                        }
                        if (onMinimizePip != null) {
                            item(key = "ctrl_pip") {
                                PlayerHudChip("PiP", Icons.Default.AspectRatio) {
                                    onMinimizePip()
                                }
                            }
                        }
                    }

                    if (audioTracks.isNotEmpty() || textTracks.isNotEmpty()) {
                        item(key = "ctrl_tracks") {
                            PlayerHudChip("Audio / CC", Icons.Default.ClosedCaption) {
                                val next = !showTracksPanel
                                closeAllDrawers()
                                showTracksPanel = next
                                overlayInteractionTick++
                            }
                        }
                    }

                    item(key = "ctrl_more_settings") {
                        PlayerHudChip("⚙ Ajustes") {
                            val next = !showMoreSettings
                            closeAllDrawers()
                            showMoreSettings = next
                            overlayInteractionTick++
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (stream.isLive) "◄/►: Controles • 0-9: Ir a canal • ▲/▼: Zapping • Atrás: Salir" else "◄/►: Controles • OK: Elegir • ▲: Ocultar barra • Atrás: Salir",
                    color = XuperColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        // Auto-Next Episode Countdown Card
        AnimatedVisibility(
            visible = showNextEpPrompt && !nextEpisodeTitle.isNullOrBlank() && onPlayNextEpisode != null,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 36.dp, bottom = 104.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = XuperColors.SurfaceCard,
                border = BorderStroke(1.5.dp, XuperColors.GoldPrimary)
            ) {
                Column(modifier = Modifier.padding(18.dp).width(300.dp)) {
                    Text(
                        text = "SIGUIENTE EPISODIO EN ${nextEpCountdown}s",
                        color = XuperColors.GoldHighlight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = nextEpisodeTitle.orEmpty(),
                        color = XuperColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onPlayNextEpisode?.invoke() },
                            colors = ButtonDefaults.buttonColors(containerColor = XuperColors.GoldPrimary)
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("Ver ahora", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                showNextEpPrompt = false
                                nextEpDismissed = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = XuperColors.SurfaceElevated)
                        ) {
                            Text("Cancelar", color = XuperColors.TextPrimary)
                        }
                    }
                }
            }
        }

        // Slide-in Mini Channel Guide Drawer for Live TV
        AnimatedVisibility(
            visible = showChannelDrawer && liveChannels.isNotEmpty(),
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .width(if (isTvDevice) 340.dp else 264.dp)
                    .fillMaxHeight()
                    .background(Color(0xEE0B0B0E))
                    .border(1.dp, XuperColors.BorderSubtle)
                    .padding(20.dp)
            ) {
                Text("Guía rápida de canales", color = XuperColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(liveChannels, key = { "${it.channelCode}_${it.channelNumber}" }) { ch ->
                        val isCurrent = ch.channelCode == currentChannelCode
                        val isFirst = liveChannels.firstOrNull()?.channelCode == ch.channelCode
                        val chInteraction = remember { MutableInteractionSource() }
                        val chFocused by chInteraction.collectIsFocusedAsState()
                        Surface(
                            onClick = {
                                showChannelDrawer = false
                                onZapChannel?.invoke(ch)
                            },
                            interactionSource = chInteraction,
                            modifier = if (isFirst) Modifier.focusRequester(channelDrawerFocus) else Modifier,
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                chFocused -> XuperColors.GoldPrimary
                                isCurrent -> XuperColors.GoldBadgeBg
                                else -> XuperColors.SurfaceCard
                            },
                            border = BorderStroke(
                                width = if (chFocused) 2.dp else 1.dp,
                                color = if (chFocused) Color.White else if (isCurrent) XuperColors.GoldPrimary else XuperColors.BorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${ch.channelNumber}. ${ch.name}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Netflix/Max-style In-Player Episodes Drawer
        AnimatedVisibility(
            visible = showEpisodesDrawer && episodes.isNotEmpty() && onSelectEpisode != null,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .width(if (isTvDevice) 340.dp else 264.dp)
                    .fillMaxHeight()
                    .background(Color(0xF20A0A0F))
                    .border(1.dp, XuperColors.BorderSubtle)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Episodios (${episodes.size})",
                        color = XuperColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    PlayerHudChip("Cerrar") { showEpisodesDrawer = false }
                }
                val epListState = androidx.compose.foundation.lazy.rememberLazyListState()
                var epJumpInput by remember { mutableStateOf("") }
                val currentEpIndex = remember(episodes, currentEpisodeId) {
                    episodes.indexOfFirst { it.contentId == currentEpisodeId }.coerceAtLeast(0)
                }
                LaunchedEffect(showEpisodesDrawer, currentEpIndex) {
                    if (showEpisodesDrawer) epListState.scrollToItem((currentEpIndex - 1).coerceAtLeast(0))
                }
                if (episodes.size > 12) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = epJumpInput,
                            onValueChange = { epJumpInput = it.filter { c -> c.isDigit() }.take(4) },
                            singleLine = true,
                            placeholder = { Text("Ir a ep #", color = XuperColors.TextMuted, fontSize = 11.sp) },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Go
                            ),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = {
                                val n = epJumpInput.toIntOrNull()
                                val idx = if (n != null) episodes.indexOfFirst { it.number == n } else -1
                                if (idx >= 0) scope.launch { epListState.animateScrollToItem(idx) }
                            }),
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = XuperColors.GoldPrimary,
                                unfocusedBorderColor = XuperColors.BorderSubtle
                            )
                        )
                        PlayerHudChip("Ir") {
                            val n = epJumpInput.toIntOrNull()
                            val idx = if (n != null) episodes.indexOfFirst { it.number == n } else -1
                            if (idx >= 0) scope.launch { epListState.animateScrollToItem(idx) }
                        }
                        PlayerHudChip("Actual") {
                            scope.launch { epListState.animateScrollToItem(currentEpIndex) }
                        }
                    }
                }
                LazyColumn(
                    state = epListState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(episodes, key = { it.contentId }) { ep ->
                        val isCurrent = ep.contentId == currentEpisodeId
                        val epProg = episodeProgress[ep.contentId]
                        val isWatched = watchedEpisodes.contains(ep.contentId) || (epProg != null && epProg.progressFraction >= 0.92f)
                        val isInProgress = !isWatched && epProg != null && epProg.positionMs > 5_000L
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isCurrent) XuperColors.GoldPrimary.copy(alpha = 0.22f) else Color(0xFF15151E),
                                    RoundedCornerShape(10.dp)
                                )
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) XuperColors.GoldPrimary else XuperColors.BorderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    showEpisodesDrawer = false
                                    if (!isCurrent) {
                                        onSaveProgress?.invoke(exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                                        onSelectEpisode?.invoke(ep)
                                    }
                                }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isCurrent) "▶ EP ${ep.number} (ACTUAL)" else "EP ${ep.number}",
                                    color = if (isCurrent) XuperColors.GoldHighlight else XuperColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )
                                if (isWatched) {
                                    Text("✓ VISTO", color = Color(0xFF10B981), fontSize = 10.sp, fontWeight = FontWeight.Black)
                                } else if (isInProgress && epProg != null) {
                                    Text(formatTime(epProg.positionMs), color = XuperColors.GoldHighlight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = ep.title,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isInProgress || isWatched) {
                                LinearProgressIndicator(
                                    progress = { if (isWatched) 1f else (epProg?.progressFraction ?: 0f).coerceIn(0.05f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(3.dp),
                                    color = if (isWatched) Color(0xFF10B981) else XuperColors.GoldPrimary,
                                    trackColor = Color(0x33FFFFFF)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Prime Video-style X-Ray Cast & Synopsis Overlay
        AnimatedVisibility(
            visible = showXRayPanel,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { -it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { -it }),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Column(
                modifier = Modifier
                    .width(if (isTvDevice) 340.dp else 264.dp)
                    .fillMaxHeight()
                    .background(Color(0xEE0A0A0F))
                    .border(1.dp, XuperColors.BorderSubtle)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("X-RAY • REPARTO", color = XuperColors.GoldPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                    PlayerHudChip("Cerrar") { showXRayPanel = false }
                }
                Text(stream.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                if (castInfo.isNotBlank()) {
                    Text("En escena / Elenco", color = XuperColors.GoldHighlight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    val actors = remember(castInfo) { castInfo.split(",", ";").map { it.trim() }.filter { it.isNotBlank() }.take(8) }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(actors) { actor ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF161620), RoundedCornerShape(8.dp))
                                    .border(1.dp, XuperColors.BorderSubtle, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🎭 $actor", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                if (synopsisInfo.isNotBlank()) {
                    Text("Sinopsis", color = XuperColors.GoldHighlight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(synopsisInfo, color = XuperColors.TextWarm, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Jam Room Live Badge (only shown when controls overlay is visible; tap to copy code!)
        AnimatedVisibility(
            visible = jamRoom != null && showOverlay && !systemPip.isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 18.dp, end = 22.dp)
        ) {
            if (jamRoom != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xCC0A0A0F),
                    border = BorderStroke(1.dp, XuperColors.GoldPrimary.copy(alpha = 0.7f)),
                    modifier = Modifier.clickable {
                        clipboardManager.setText(AnnotatedString(jamRoom.code))
                        floatingJamBanner = "✓ Código ${jamRoom.code} copiado"
                        overlayInteractionTick++
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🎉 JAM: ${jamRoom.code} 📋",
                            color = XuperColors.GoldHighlight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "👥 ${jamRoom.memberCount} • ${if (jamRoom.isHost) "HOST" else "SYNC"}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Floating Jam Reaction / Chat Toast
        AnimatedVisibility(
            visible = floatingJamBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xDD111118),
                border = BorderStroke(1.dp, XuperColors.GoldPrimary)
            ) {
                Text(
                    text = floatingJamBanner.orEmpty(),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // Jam Live Chat Drawer (TV quick replies + Phone keyboard)
        AnimatedVisibility(
            visible = showJamChat && jamRoom != null && onJamSendChat != null,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            var chatInput by remember { mutableStateOf("") }
            Column(
                modifier = Modifier
                    .width(if (isTvDevice) 340.dp else 264.dp)
                    .fillMaxHeight()
                    .background(Color(0xF20A0A0F))
                    .border(1.dp, XuperColors.BorderSubtle)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🎉 Chat Jam • ${jamRoom?.code.orEmpty()}", color = XuperColors.GoldHighlight, fontSize = 15.sp, fontWeight = FontWeight.Black)
                        Text("👥 ${jamRoom?.memberCount ?: 1} viendo juntos", color = XuperColors.TextSecondary, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlayerHudChip("📋") {
                            val code = jamRoom?.code.orEmpty()
                            if (code.isNotBlank()) {
                                clipboardManager.setText(AnnotatedString(code))
                                floatingJamBanner = "✓ Código $code copiado"
                            }
                        }
                        PlayerHudChip("Cerrar") { showJamChat = false }
                    }
                }

                // Messages list
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    val msgs = jamRoom?.messages.orEmpty()
                    items(msgs, key = { it.id }) { m ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF161620), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(m.sender, color = XuperColors.GoldHighlight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(m.text, color = Color.White, fontSize = if (m.isReaction) 20.sp else 13.sp)
                        }
                    }
                }

                // Quick TV D-Pad Replies & Reactions
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val quicks = listOf("🔥", "😂", "😱", "❤️", "¡Brutal!", "Espera, pausa", "Listo ▶")
                    items(quicks) { q ->
                        PlayerHudChip(q) {
                            onJamSendChat?.invoke(q, q.length <= 2)
                        }
                    }
                }

                // Text input (ideal for Phone & TV keyboard)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = chatInput,
                        onValueChange = { chatInput = it },
                        singleLine = true,
                        placeholder = { Text("Escribe al chat...", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = XuperColors.GoldPrimary,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    PlayerHudChip("Enviar") {
                        if (chatInput.isNotBlank()) {
                            onJamSendChat?.invoke(chatInput, false)
                            chatInput = ""
                        }
                    }
                }
            }
        }

        // Audio / Subtitles Track Selector Panel (scrollable & opaque so nothing cuts off or bleeds through)
        AnimatedVisibility(
            visible = showTracksPanel,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .width(if (isTvDevice) 340.dp else 284.dp)
                    .fillMaxHeight()
                    .background(Color(0xF50B0B10))
                    .border(1.dp, XuperColors.BorderSubtle)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Audio y Subtítulos", color = XuperColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    PlayerHudChip("Cerrar") { showTracksPanel = false }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (audioTracks.isNotEmpty()) {
                        item {
                            Text("Pistas de Audio", color = XuperColors.GoldHighlight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        items(audioTracks.size) { idx ->
                            val t = audioTracks[idx]
                            PlayerHudChip(
                                label = if (t.isSelected) "✓ ${t.label}" else t.label,
                                modifier = if (idx == 0) Modifier.fillMaxWidth().focusRequester(tracksPanelFocus) else Modifier.fillMaxWidth()
                            ) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setOverrideForType(TrackSelectionOverride(t.group.mediaTrackGroup, t.trackIndex))
                                    .build()
                                showTracksPanel = false
                            }
                        }
                    }
                    if (textTracks.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text("Subtítulos (CC)", color = XuperColors.GoldHighlight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        item {
                            PlayerHudChip(
                                label = "Desactivar subtítulos",
                                modifier = if (audioTracks.isEmpty()) Modifier.fillMaxWidth().focusRequester(tracksPanelFocus) else Modifier.fillMaxWidth()
                            ) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                    .build()
                                showTracksPanel = false
                            }
                        }
                        items(textTracks.size) { idx ->
                            val t = textTracks[idx]
                            PlayerHudChip(
                                label = if (t.isSelected) "✓ ${t.label}" else t.label,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(t.group.mediaTrackGroup, t.trackIndex))
                                    .build()
                                showTracksPanel = false
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("Estilo de Subtítulos", color = XuperColors.GoldHighlight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val sizes = listOf("SMALL" to "Pequeño", "MEDIUM" to "Medio", "LARGE" to "Grande")
                            items(sizes) { (id, lbl) ->
                                PlayerHudChip(if (localSubSize == id) "✓ $lbl" else lbl) {
                                    localSubSize = id
                                    onUpdateSubtitlePrefs?.invoke(id, null, null)
                                }
                            }
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                PlayerHudChip(if (localSubColor == "WHITE") "✓ Blanco" else "Blanco") {
                                    localSubColor = "WHITE"
                                    onUpdateSubtitlePrefs?.invoke(null, "WHITE", null)
                                }
                            }
                            item {
                                PlayerHudChip(if (localSubColor == "YELLOW") "✓ Amarillo Cine" else "Amarillo Cine") {
                                    localSubColor = "YELLOW"
                                    onUpdateSubtitlePrefs?.invoke(null, "YELLOW", null)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scrollable Player Settings Drawer (keeps bottom bar clean on Phone & TV)
        AnimatedVisibility(
            visible = showMoreSettings,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .width(if (isTvDevice) 340.dp else 284.dp)
                    .fillMaxHeight()
                    .background(Color(0xF50B0B10))
                    .border(1.dp, XuperColors.BorderSubtle)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⚙ Ajustes de Video", color = XuperColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    PlayerHudChip("Cerrar") { showMoreSettings = false }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (!stream.isLive) {
                        item {
                            PlayerHudChip("Velocidad: ${speeds[speedIndex]}x", modifier = Modifier.fillMaxWidth()) {
                                speedIndex = (speedIndex + 1) % speeds.size
                                exoPlayer.setPlaybackSpeed(speeds[speedIndex])
                                overlayInteractionTick++
                            }
                        }
                    }
                    item {
                        PlayerHudChip("Pantalla: ${resizeModes[resizeModeIndex].first}", Icons.Default.AspectRatio, modifier = Modifier.fillMaxWidth()) {
                            resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size
                            overlayInteractionTick++
                        }
                    }
                    if (candidateUrls.size > 1) {
                        item {
                            PlayerHudChip("Servidor: ${urlIndex + 1}/${candidateUrls.size}", Icons.Default.SwapHoriz, modifier = Modifier.fillMaxWidth()) {
                                urlIndex = (urlIndex + 1) % candidateUrls.size
                                loadCandidate(urlIndex)
                                showMoreSettings = false
                            }
                        }
                    }
                    if (castInfo.isNotBlank() || synopsisInfo.isNotBlank()) {
                        item {
                            PlayerHudChip("X-Ray (Reparto y Sinopsis)", modifier = Modifier.fillMaxWidth()) {
                                closeAllDrawers()
                                showXRayPanel = true
                            }
                        }
                    }
                    item {
                        val minsLabel = if (sleepRemainingSec > 0) "${(sleepRemainingSec + 59) / 60}m" else "Apagado"
                        PlayerHudChip("Temporizador: $minsLabel", Icons.Default.Timer, modifier = Modifier.fillMaxWidth()) {
                            sleepOptionIndex = (sleepOptionIndex + 1) % sleepOptions.size
                            sleepRemainingSec = sleepOptions[sleepOptionIndex] * 60
                            overlayInteractionTick++
                        }
                    }
                    if (!isTvDevice) {
                        item {
                            PlayerHudChip("🪟 Ventana flotante (PiP)", modifier = Modifier.fillMaxWidth()) {
                                showMoreSettings = false
                                showOverlay = false
                                systemPip.enterPip()
                            }
                        }
                        item {
                            PlayerHudChip("📡 Transmitir pantalla (Cast)", modifier = Modifier.fillMaxWidth()) {
                            val opened = runCatching {
                                context.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_CAST_SETTINGS)
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.isSuccess
                            if (!opened) floatingJamBanner = "Tu equipo no permite transmitir pantalla desde aquí"
                            showMoreSettings = false
                        }
                        }
                    }
                    if (!stream.isLive) {
                        item {
                            PlayerHudChip("Abrir en otro reproductor (VLC / MX)", modifier = Modifier.fillMaxWidth()) {
                                exoPlayer.pause()
                                val opened = runCatching {
                                    val view = android.content.Intent(android.content.Intent.ACTION_VIEW)
                                        .setDataAndType(
                                            Uri.parse(stream.url),
                                            if (stream.isHls || stream.url.contains(".m3u8", ignoreCase = true)) "application/x-mpegURL" else "video/*"
                                        )
                                        .putExtra("title", stream.title)
                                    context.startActivity(
                                        android.content.Intent.createChooser(view, "Abrir con...")
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.isSuccess
                                if (!opened) floatingJamBanner = "No hay otro reproductor instalado"
                                showMoreSettings = false
                            }
                        }
                    }
                    item {
                        PlayerHudChip("Bloquear controles", Icons.Default.Lock, modifier = Modifier.fillMaxWidth()) {
                            showMoreSettings = false
                            controlsLocked = true
                            showOverlay = false
                        }
                    }
                    if (!isTvDevice) {
                        item {
                            PlayerHudChip(
                                label = if (forcePortrait) "Cambiar a Horizontal" else "Cambiar a Vertical",
                                icon = Icons.Default.AspectRatio,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                forcePortrait = !forcePortrait
                                showMoreSettings = false
                            }
                        }
                    } else {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                PlayerHudChip("Vol -", Icons.Default.VolumeDown, modifier = Modifier.weight(1f)) {
                                    audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                                }
                                PlayerHudChip("Vol +", Icons.Default.VolumeUp, modifier = Modifier.weight(1f)) {
                                    audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Protector de Pantalla "Modo Cine" al pausar > 3 minutos
        var showPauseScreensaver by remember { mutableStateOf(false) }
        LaunchedEffect(isPlaying, stream.url) {
            if (isPlaying) {
                showPauseScreensaver = false
            } else {
                delay(180_000L)
                if (!isPlaying) {
                    showPauseScreensaver = true
                }
            }
        }
        AnimatedVisibility(
            visible = showPauseScreensaver,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val pool = remember(screensaverItems, stream.title) {
                screensaverItems.filter { it.backdropUrl.isNotBlank() || it.posterUrl.isNotBlank() }
            }
            var idx by remember { mutableIntStateOf(0) }
            var clockStr by remember { mutableStateOf("") }
            LaunchedEffect(Unit) {
                val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                while (true) {
                    clockStr = fmt.format(java.util.Date())
                    delay(10_000L)
                    if (pool.isNotEmpty()) idx = (idx + 1) % pool.size
                }
            }
            val currentItem = pool.getOrNull(idx)
            val imgUrl = currentItem?.backdropUrl?.ifBlank { currentItem.posterUrl }.orEmpty()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF050508))
                    .focusable()
                    .clickable {
                        showPauseScreensaver = false
                        showOverlay = true
                    }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown) {
                            showPauseScreensaver = false
                            showOverlay = true
                            true
                        } else false
                    }
            ) {
                if (imgUrl.isNotBlank()) {
                    coil.compose.AsyncImage(
                        model = imgUrl,
                        contentDescription = currentItem?.title,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        alpha = 0.65f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(Color(0x55000000), Color(0xCC050508))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 36.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = currentItem?.title ?: stream.title,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black
                    )
                    if (currentItem != null) {
                        Text(
                            text = listOfNotNull(
                                currentItem.year.takeIf { it.isNotBlank() },
                                currentItem.score.takeIf { it.isNotBlank() }?.let { "★ $it" }
                            ).joinToString("  •  "),
                            color = XuperColors.GoldHighlight,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Modo Cine • Presiona cualquier tecla o toca la pantalla para volver",
                        color = XuperColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                if (clockStr.isNotBlank()) {
                    Text(
                        text = clockStr,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(horizontal = 32.dp, vertical = 24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerHudChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier.scale(if (focused) 1.07f else 1f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) Color.White else if (primary) XuperColors.GoldPrimary else XuperColors.BorderSubtle
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                focused -> XuperColors.GoldPrimary
                primary -> XuperColors.GoldBadgeBg
                else -> XuperColors.SurfaceCard
            }
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (focused) Color.White else XuperColors.GoldHighlight
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = if (focused || primary) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
