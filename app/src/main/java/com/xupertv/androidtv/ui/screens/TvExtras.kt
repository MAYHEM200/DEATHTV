package com.xupertv.androidtv.ui.screens

import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.xupertv.androidtv.R
import com.xupertv.androidtv.data.model.MediaItem as CatalogMediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.network.XuperHttpClient
import com.xupertv.androidtv.ui.theme.LocalDeviceUiMode
import com.xupertv.androidtv.ui.theme.XuperColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun LiveColombiaClock(modifier: Modifier = Modifier) {
    var timeText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val tz = TimeZone.getTimeZone("America/Bogota")
        val fmt = SimpleDateFormat("h:mm a", Locale("es", "CO")).apply { timeZone = tz }
        while (true) {
            timeText = fmt.format(Date()).uppercase(Locale.getDefault())
            delay(15_000L)
        }
    }
    Row(
        modifier = modifier
            .background(Color(0xCC0B0B0E), RoundedCornerShape(8.dp))
            .border(1.dp, XuperColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = timeText,
            color = XuperColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "COL",
            color = XuperColors.GoldPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun FloatingPipLivePlayer(
    stream: ResolvedStream,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val pipPlayer = remember(stream.url) {
        val client = XuperHttpClient.buildMediaClient(stream.headers)
        val dsFactory = OkHttpDataSource.Factory(client).setDefaultRequestProperties(stream.headers)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
            .build()
    }

    DisposableEffect(pipPlayer) {
        val builder = MediaItem.Builder().setUri(stream.url)
        if (stream.isHls || stream.url.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        pipPlayer.setMediaItem(builder.build())
        pipPlayer.prepare()
        pipPlayer.playWhenReady = true
        onDispose { pipPlayer.release() }
    }

    DisposableEffect(lifecycleOwner, pipPlayer) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    pipPlayer.playWhenReady = false
                    pipPlayer.pause()
                }
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    pipPlayer.playWhenReady = true
                    pipPlayer.play()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val deviceUi = LocalDeviceUiMode.current
    val pipWidth = when {
        deviceUi.isCompactPhone -> 188.dp
        deviceUi.isPhone -> 216.dp
        else -> 276.dp
    }
    val pipHeight = when {
        deviceUi.isCompactPhone -> 114.dp
        deviceUi.isPhone -> 128.dp
        else -> 166.dp
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Black,
        border = BorderStroke(2.dp, XuperColors.GoldPrimary),
        modifier = modifier
            .width(pipWidth)
            .height(pipHeight)
            .shadow(18.dp, RoundedCornerShape(14.dp))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = pipPlayer
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                }
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "● ${stream.title}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val expandInteraction = remember { MutableInteractionSource() }
                        val expandFocused by expandInteraction.collectIsFocusedAsState()
                        Surface(
                            onClick = onExpand,
                            interactionSource = expandInteraction,
                            shape = RoundedCornerShape(8.dp),
                            color = XuperColors.GoldPrimary,
                            border = if (expandFocused) BorderStroke(2.dp, XuperColors.FocusWhite) else null,
                            modifier = Modifier
                                .size(40.dp)
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown &&
                                        (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                            ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER ||
                                            ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
                                    ) {
                                        onExpand()
                                        true
                                    } else false
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Fullscreen, contentDescription = "Expandir", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        val closeInteraction = remember { MutableInteractionSource() }
                        val closeFocused by closeInteraction.collectIsFocusedAsState()
                        Surface(
                            onClick = onClose,
                            interactionSource = closeInteraction,
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xCC17171D),
                            border = if (closeFocused) BorderStroke(2.dp, XuperColors.FocusWhite) else BorderStroke(1.dp, Color(0x44FFFFFF)),
                            modifier = Modifier
                                .size(40.dp)
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown &&
                                        (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                            ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER ||
                                            ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
                                    ) {
                                        onClose()
                                        true
                                    } else false
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CinemaScreensaverOverlay(
    items: List<CatalogMediaItem>,
    onDismiss: () -> Unit
) {
    val focusReq = remember { FocusRequester() }
    var idx by remember { mutableIntStateOf(0) }
    val validItems = remember(items) { items.filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() } }

    LaunchedEffect(Unit) {
        try { focusReq.requestFocus() } catch (_: Exception) {}
        while (true) {
            delay(6000L)
            if (validItems.isNotEmpty()) idx = (idx + 1) % validItems.size
        }
    }

    val kenBurns = rememberInfiniteTransition(label = "kenBurns")
    val bgScale by kenBurns.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "bgScale"
    )

    val current = validItems.getOrNull(idx)

    val deviceUi = LocalDeviceUiMode.current
    val dismissInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onDismiss() })
            }
            .clickable(interactionSource = dismissInteraction, indication = null) { onDismiss() }
            .focusRequester(focusReq)
            .focusable()
            .onPreviewKeyEvent {
                onDismiss()
                true
            }
    ) {
        Crossfade(targetState = current, animationSpec = tween(900), label = "saverSlide") { item ->
            if (item != null) {
                AsyncImage(
                    model = item.backdropUrl.ifBlank { item.posterUrl },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().scale(bgScale).alpha(0.55f)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0x44000000), Color(0x88000000), Color(0xF0060608))))
        )

        if (deviceUi.isPhone) {
            LiveColombiaClock(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(painter = painterResource(id = R.drawable.death_tv_logo), contentDescription = null, modifier = Modifier.size(30.dp))
                    Text("DEATH TV", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                }
                if (current != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = current.title,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("Toca la pantalla para continuar", color = XuperColors.TextSecondary, fontSize = 13.sp)
            }
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(44.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(painter = painterResource(id = R.drawable.death_tv_logo), contentDescription = null, modifier = Modifier.size(34.dp))
                        Text("DEATH TV", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    }
                    if (current != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = current.title,
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Toca la pantalla o presiona cualquier tecla para continuar", color = XuperColors.TextSecondary, fontSize = 14.sp)
                }
                LiveColombiaClock()
            }
        }
    }
}
