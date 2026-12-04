package com.xupertv.androidtv.ui.screens

import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xupertv.androidtv.R
import com.xupertv.androidtv.data.profile.ProfileStore
import com.xupertv.androidtv.data.profile.UserProfile
import com.xupertv.androidtv.ui.theme.XuperColors

private fun Modifier.onSelectKey(action: () -> Unit): Modifier =
    onPreviewKeyEvent { ev ->
        if (ev.type == KeyEventType.KeyDown) {
            when (ev.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    action()
                    true
                }
                else -> false
            }
        } else {
            false
        }
    }

@Composable
fun ProfilePickerScreen(
    profiles: List<UserProfile>,
    onSelectProfile: (UserProfile) -> Unit,
    onCreateProfile: (name: String, colorHex: Long, isKids: Boolean, pin: String, avatarStyle: String) -> Unit,
    onEditProfile: (profileId: String, name: String, colorHex: Long, isKids: Boolean, pin: String, avatarStyle: String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteProfile: (profileId: String) -> Unit = {}
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var manageMode by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<UserProfile?>(null) }
    var pinChallengeProfile by remember { mutableStateOf<UserProfile?>(null) }
    var focusedAccent by remember(profiles) {
        mutableStateOf(profiles.firstOrNull()?.let { Color(it.colorHex) } ?: XuperColors.GoldPrimary)
    }
    val ambientColor by animateColorAsState(
        targetValue = focusedAccent,
        animationSpec = tween(320),
        label = "profileAmbient"
    )
    val firstProfileFocus = remember { FocusRequester() }
    val isCompact = LocalConfiguration.current.screenWidthDp < 600

    LaunchedEffect(showCreateDialog, pinChallengeProfile, profiles.size) {
        if (!showCreateDialog && pinChallengeProfile == null) {
            try {
                firstProfileFocus.requestFocus()
            } catch (_: Exception) {}
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XuperColors.BgBlack)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ambientColor.copy(alpha = 0.24f),
                        Color(0xFF0E0D12),
                        XuperColors.BgBlack
                    ),
                    radius = 950f
                )
            )
            .then(if (isCompact) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
    ) {
        // Top Cinema Header: Brand + Colombia Clock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = if (isCompact) 18.dp else 42.dp, vertical = if (isCompact) 14.dp else 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.death_tv_logo),
                    contentDescription = "DEATH TV",
                    modifier = Modifier.size(if (isCompact) 30.dp else 38.dp)
                )
                Text("DEATH", color = XuperColors.TextPrimary, fontSize = if (isCompact) 18.sp else 22.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("TV", color = XuperColors.GoldPrimary, fontSize = if (isCompact) 18.sp else 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                if (!isCompact) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(Color(0x22FFFFFF), RoundedCornerShape(6.dp))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("CINEMA TV", color = XuperColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    }
                }
            }
            LiveColombiaClock()
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when {
                pinChallengeProfile != null -> {
                    val target = pinChallengeProfile!!
                    PinEntryPanel(
                        profile = target,
                        onCancel = { pinChallengeProfile = null },
                        onUnlocked = {
                            pinChallengeProfile = null
                            onSelectProfile(target)
                        }
                    )
                }
                showCreateDialog -> {
                    CreateProfilePanel(
                        initial = null,
                        canDelete = false,
                        onCancel = { showCreateDialog = false },
                        onDelete = {},
                        onConfirm = { name, color, isKids, pin, style ->
                            onCreateProfile(name, color, isKids, pin, style)
                            showCreateDialog = false
                        }
                    )
                }
                editingProfile != null -> {
                    val target = editingProfile!!
                    CreateProfilePanel(
                        initial = target,
                        canDelete = profiles.size > 1,
                        onCancel = { editingProfile = null },
                        onDelete = {
                            onDeleteProfile(target.id)
                            editingProfile = null
                            manageMode = false
                        },
                        onConfirm = { name, color, isKids, pin, style ->
                            onEditProfile(target.id, name, color, isKids, pin, style)
                            editingProfile = null
                            manageMode = false
                        }
                    )
                }
                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 36.dp)
                    ) {
                        Text(
                            text = if (manageMode) "Administrar perfiles" else "¿Quién está viendo ahora?",
                            color = XuperColors.TextPrimary,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (manageMode) {
                                "Selecciona un perfil para editar su nombre, avatar, color, PIN o eliminarlo"
                            } else {
                                "Selecciona tu perfil para cargar tu historial, Mi Lista, canales favoritos y tema"
                            },
                            color = XuperColors.TextSecondary,
                            fontSize = 14.sp
                        )

                        Spacer(Modifier.height(26.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            verticalAlignment = Alignment.Top,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            itemsIndexed(profiles, key = { _, p -> p.id }) { idx, profile ->
                                ProfileAvatarTile(
                                    profile = profile,
                                    isPrimary = idx == 0,
                                    manageMode = manageMode,
                                    modifier = if (idx == 0) Modifier.focusRequester(firstProfileFocus) else Modifier,
                                    onFocused = { focusedAccent = Color(profile.colorHex) },
                                    onClick = {
                                        if (manageMode) {
                                            editingProfile = profile
                                        } else if (profile.pin.length == 4) {
                                            pinChallengeProfile = profile
                                        } else {
                                            onSelectProfile(profile)
                                        }
                                    }
                                )
                            }
                            if (!manageMode) {
                                item(key = "add_profile") {
                                    AddProfileTile(
                                        onFocused = { focusedAccent = Color(0xFF475569) },
                                        onClick = { showCreateDialog = true }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        TvFocusButton(
                            onClick = { manageMode = !manageMode },
                            containerColor = if (manageMode) XuperColors.GoldPrimary else Color(0x881A1A22),
                            selected = manageMode
                        ) {
                            Text(
                                text = if (manageMode) "Listo" else "Administrar perfiles",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Bottom TV Remote Navigation Hint
        if (!showCreateDialog && pinChallengeProfile == null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp)
                    .background(Color(0x66121218), RoundedCornerShape(999.dp))
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(999.dp))
                    .padding(horizontal = 20.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("◄ / ►  Elegir perfil", color = XuperColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("•", color = XuperColors.TextMuted, fontSize = 12.sp)
                Text("OK  Entrar", color = XuperColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PinEntryPanel(
    profile: UserProfile,
    onCancel: () -> Unit,
    onUnlocked: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    fun pushDigit(d: String) {
        wrong = false
        val next = (entered + d).take(4)
        entered = next
        if (next.length == 4) {
            if (next == profile.pin) {
                onUnlocked()
            } else {
                wrong = true
                entered = ""
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = XuperColors.SurfaceCard,
        border = BorderStroke(1.5.dp, XuperColors.GoldPrimary),
        modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = XuperColors.GoldPrimary, modifier = Modifier.size(34.dp))
            Text("PIN de ${profile.name}", color = XuperColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(4) { idx ->
                    val filled = idx < entered.length
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (filled) XuperColors.GoldPrimary else XuperColors.SurfaceElevated)
                            .border(1.5.dp, if (wrong) Color(0xFFF87171) else XuperColors.BorderSubtle, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (filled) "●" else "", color = Color.White, fontSize = 20.sp)
                    }
                }
            }
            if (wrong) {
                Text("PIN incorrecto, intenta de nuevo", color = Color(0xFFF87171), fontSize = 13.sp)
            }
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "Salir"))
            rows.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    r.forEach { key ->
                        Button(
                            onClick = {
                                when (key) {
                                    "⌫" -> entered = entered.dropLast(1)
                                    "Salir" -> onCancel()
                                    else -> pushDigit(key)
                                }
                            },
                            modifier = Modifier.width(86.dp).height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = XuperColors.SurfaceElevated)
                        ) {
                            Text(key, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileAvatarTile(
    profile: UserProfile,
    isPrimary: Boolean = false,
    manageMode: Boolean = false,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(focused) {
        if (focused) onFocused()
    }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.09f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "profileScale"
    )
    val avatarColor = Color(profile.colorHex)
    val darkerColor = Color(
        red = (avatarColor.red * 0.45f).coerceIn(0f, 1f),
        green = (avatarColor.green * 0.45f).coerceIn(0f, 1f),
        blue = (avatarColor.blue * 0.45f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val subtitle = when {
        profile.isKids -> "Modo Infantil"
        profile.pin.length == 4 -> "Protegido con PIN"
        isPrimary -> "Perfil principal"
        else -> "Perfil estándar"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .scale(scale)
            .onSelectKey(onClick)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .shadow(
                    elevation = if (focused) 24.dp else 6.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = avatarColor,
                    spotColor = avatarColor
                )
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(avatarColor, darkerColor)))
                .border(
                    width = if (focused) 3.5.dp else 1.5.dp,
                    color = if (focused) Color.White else Color(0x38FFFFFF),
                    shape = RoundedCornerShape(24.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            // Subtle top-left glass reflection sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x36FFFFFF), Color.Transparent, Color(0x44000000))
                        )
                    )
            )

            // Netflix-style expressive minimalist avatar face
            Canvas(modifier = Modifier.size(92.dp)) {
                val w = size.width
                val h = size.height
                val eyeRadius = w * 0.085f
                val eyeY = h * 0.38f
                // Left & right eyes
                drawCircle(color = Color.White, radius = eyeRadius, center = Offset(w * 0.30f, eyeY))
                drawCircle(color = Color.White, radius = eyeRadius, center = Offset(w * 0.70f, eyeY))
                // Playful asymmetrical smile arc
                drawArc(
                    color = Color.White,
                    startAngle = 18f,
                    sweepAngle = 144f,
                    useCenter = false,
                    topLeft = Offset(w * 0.22f, h * 0.34f),
                    size = Size(w * 0.56f, h * 0.42f),
                    style = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
                )
            }

            // Corner monogram or edit badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .background(if (manageMode) XuperColors.GoldPrimary else Color(0x55000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (manageMode) "EDITAR" else when (profile.avatarStyle) {
                        "CROWN" -> "👑"
                        "COOL" -> "🕶"
                        "STAR" -> "★"
                        "ROBOT" -> "🤖"
                        "CAT" -> "🐱"
                        else -> profile.name.take(1).uppercase()
                    },
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black
                )
            }

            if (profile.pin.length == 4) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .background(Color(0xCC000000), CircleShape)
                        .padding(6.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = "Protegido con PIN", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
            if (profile.isKids) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .background(Color(0xDD000000), RoundedCornerShape(999.dp))
                        .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text("KIDS", color = Color(0xFF4ADE80), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = profile.name,
            color = if (focused) Color.White else XuperColors.TextSecondary,
            fontSize = 19.sp,
            fontWeight = if (focused) FontWeight.ExtraBold else FontWeight.SemiBold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = if (focused) avatarColor else Color.Transparent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AddProfileTile(
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(focused) {
        if (focused) onFocused()
    }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "addProfileScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .scale(scale)
            .onSelectKey(onClick)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (focused) Color(0xFF23232D) else Color(0xAA16161D))
                .border(
                    width = if (focused) 3.dp else 1.5.dp,
                    color = if (focused) Color.White else Color(0x33FFFFFF),
                    shape = RoundedCornerShape(24.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(if (focused) XuperColors.GoldPrimary else Color(0x22FFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Nuevo perfil",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Nuevo perfil",
            color = if (focused) Color.White else XuperColors.TextSecondary,
            fontSize = 18.sp,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Crear cuenta",
            color = if (focused) XuperColors.GoldHighlight else Color.Transparent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CreateProfilePanel(
    initial: UserProfile?,
    canDelete: Boolean,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onConfirm: (name: String, colorHex: Long, isKids: Boolean, pin: String, avatarStyle: String) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var pin by remember(initial?.id) { mutableStateOf(initial?.pin.orEmpty()) }
    var colorIndex by remember(initial?.id) {
        mutableIntStateOf(
            ProfileStore.AVATAR_COLORS.indexOf(initial?.colorHex).takeIf { it >= 0 } ?: 0
        )
    }
    var styleIndex by remember(initial?.id) {
        mutableIntStateOf(
            ProfileStore.AVATAR_STYLES.indexOfFirst { it.first == initial?.avatarStyle }.takeIf { it >= 0 } ?: 0
        )
    }
    var isKids by remember(initial?.id) { mutableStateOf(initial?.isKids ?: false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = XuperColors.SurfaceCard,
        border = BorderStroke(1.5.dp, XuperColors.GoldDeep),
        modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 540.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (initial != null) "Editar perfil" else "Crear nuevo perfil",
                color = XuperColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Nombre del perfil", color = XuperColors.TextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = XuperColors.TextPrimary,
                    unfocusedTextColor = XuperColors.TextPrimary,
                    focusedBorderColor = XuperColors.GoldPrimary,
                    unfocusedBorderColor = XuperColors.BorderSubtle
                )
            )

            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter { c -> c.isDigit() }.take(4) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("PIN parental opcional (4 dígitos)", color = XuperColors.TextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = XuperColors.TextPrimary,
                    unfocusedTextColor = XuperColors.TextPrimary,
                    focusedBorderColor = XuperColors.GoldPrimary,
                    unfocusedBorderColor = XuperColors.BorderSubtle
                )
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileStore.AVATAR_COLORS.forEachIndexed { idx, hex ->
                    val selected = idx == colorIndex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) Color.White else Color.Transparent,
                                shape = CircleShape
                            )
                            .onSelectKey { colorIndex = idx }
                            .clickable { colorIndex = idx }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(ProfileStore.AVATAR_STYLES) { idx, (_, label) ->
                    val sel = idx == styleIndex
                    Button(
                        onClick = { styleIndex = idx },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sel) XuperColors.GoldPrimary else XuperColors.SurfaceElevated
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Surface(
                onClick = { isKids = !isKids },
                modifier = Modifier.onSelectKey { isKids = !isKids },
                shape = RoundedCornerShape(10.dp),
                color = if (isKids) XuperColors.GoldBadgeBg else XuperColors.SurfaceElevated,
                border = BorderStroke(1.dp, if (isKids) XuperColors.GoldPrimary else XuperColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.ChildCare, contentDescription = null, tint = Color.White)
                    Text(
                        text = if (isKids) "Modo Infantil: ACTIVADO" else "Modo Infantil: Desactivado",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                if (canDelete) {
                    Button(
                        onClick = onDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D))
                    ) { Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold) }
                }
                Button(
                    onClick = onCancel,
                    colors = ButtonDefaults.buttonColors(containerColor = XuperColors.SurfaceElevated)
                ) { Text("Cancelar", color = Color.White) }

                Button(
                    onClick = {
                        onConfirm(
                            name,
                            ProfileStore.AVATAR_COLORS[colorIndex],
                            isKids,
                            pin,
                            ProfileStore.AVATAR_STYLES[styleIndex].first
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = XuperColors.GoldPrimary)
                ) { Text(if (initial != null) "Guardar" else "Crear perfil", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
