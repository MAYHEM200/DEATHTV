package com.xupertv.androidtv.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import com.xupertv.androidtv.R
import com.xupertv.androidtv.data.sync.CommunityPulseManager
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xupertv.androidtv.data.profile.CloudSyncConfig
import com.xupertv.androidtv.data.profile.ProfileData
import com.xupertv.androidtv.data.profile.UserProfile
import com.xupertv.androidtv.data.provider.InstalledAddon
import com.xupertv.androidtv.data.repository.ServiceCheckResult
import com.xupertv.androidtv.ui.theme.AppThemePreset
import com.xupertv.androidtv.ui.theme.LocalDeviceUiMode
import com.xupertv.androidtv.ui.theme.XuperColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    activeProfile: UserProfile?,
    profileData: ProfileData,
    diagnostics: List<ServiceCheckResult>,
    isRunningDiagnostics: Boolean,
    statusMessage: String?,
    otaDownloadUrl: String? = null,
    isCheckingOta: Boolean = false,
    cloudSyncConfig: CloudSyncConfig = CloudSyncConfig(),
    isSyncingCloud: Boolean = false,
    lanSyncAddress: String? = null,
    firstFocusRequester: FocusRequester,
    onSelectTheme: (AppThemePreset) -> Unit,
    onToggleUiSounds: () -> Unit,
    onToggleHeroAutoPreview: () -> Unit = {},
    onUpdateSubtitlePrefs: (size: String?, color: String?, audioLang: String?) -> Unit = { _, _, _ -> },
    onSaveCloudSync: (token: String, gistId: String) -> Unit = { _, _ -> },
    onSyncCloudNow: () -> Unit = {},
    onToggleLanSync: () -> Unit = {},
    onSyncLanPeer: (String) -> Unit = {},
    onSyncFirebaseCode: (code: String, pin: String) -> Unit = { _, _ -> },
    installedAddons: List<InstalledAddon> = emptyList(),
    onInstallAddon: (String) -> Unit = {},
    onRemoveAddon: (String) -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onSavePin: (String) -> Unit,
    onAddM3u: (name: String, url: String) -> Unit,
    onRemoveM3u: (String) -> Unit,
    onRunDiagnostics: () -> Unit,
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit,
    profiles: List<UserProfile> = emptyList(),
    profileError: String? = null,
    onClearProfileError: () -> Unit = {},
    onSelectProfile: (UserProfile) -> Unit = {},
    onCreateProfile: (name: String, colorHex: Long, isKids: Boolean, pin: String, avatarStyle: String) -> Unit = { _, _, _, _, _ -> },
    onEditProfile: (profileId: String, name: String, colorHex: Long, isKids: Boolean, pin: String, avatarStyle: String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteProfile: (String) -> Unit = {},
    onOpenProfilePicker: () -> Unit = {},
    onlineUsersCount: Int = 0,
    onSubmitCommunityRequest: (type: String, title: String, note: String, onDone: (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> }
) {
    val uiMode = LocalDeviceUiMode.current
    val isCompact = uiMode.isPhone || uiMode.isCompactWidth
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showDonationQr by remember { mutableStateOf(false) }
    var showRequestModal by remember { mutableStateOf(false) }
    var showWhatsappInfo by remember { mutableStateOf(false) }
    var copiedNuKey by remember { mutableStateOf(false) }
    var m3uName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var pinInput by remember(activeProfile?.id, activeProfile?.pin) { mutableStateOf(activeProfile?.pin.orEmpty()) }
    var pinError by remember(activeProfile?.id, activeProfile?.pin) { mutableStateOf<String?>(null) }
    var showCreateProfile by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<UserProfile?>(null) }
    var pendingPinProfile by remember { mutableStateOf<UserProfile?>(null) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmDeleteProfile by remember { mutableStateOf<UserProfile?>(null) }
    val listState = rememberLazyListState()

    val hasProfileModal = pendingPinProfile != null || showCreateProfile || editingProfile != null || confirmDeleteProfile != null || showDonationQr || showRequestModal || showWhatsappInfo
    var wasModalOpen by remember { mutableStateOf(false) }
    LaunchedEffect(hasProfileModal) {
        if (hasProfileModal) {
            wasModalOpen = true
        } else if (wasModalOpen) {
            wasModalOpen = false
            if (uiMode.isTv) {
                runCatching { firstFocusRequester.requestFocus() }
            }
        }
    }
    BackHandler(enabled = hasProfileModal) {
        when {
            pendingPinProfile != null -> {
                pendingPinProfile = null
                pendingPinAction = null
            }
            confirmDeleteProfile != null -> confirmDeleteProfile = null
            showCreateProfile -> {
                showCreateProfile = false
                onClearProfileError()
            }
            editingProfile != null -> {
                editingProfile = null
                onClearProfileError()
            }
            showDonationQr -> showDonationQr = false
            showRequestModal -> showRequestModal = false
            showWhatsappInfo -> showWhatsappInfo = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!hasProfileModal) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 14.dp else 18.dp),
                contentPadding = PaddingValues(bottom = 36.dp)
            ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Ajustes y Diagnóstico",
                        color = XuperColors.TextPrimary,
                        fontSize = if (isCompact) 22.sp else 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Personaliza tu tema, perfiles, sincronización y reproducción",
                        color = XuperColors.TextSecondary,
                        fontSize = if (isCompact) 12.sp else 13.sp
                    )
                }
                if (!statusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = XuperColors.GoldPrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, XuperColors.GoldPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            color = XuperColors.GoldHighlight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // 1. Theme Selector per Profile (2-column sleek grid on phone, row on TV)
            item {
                SettingsCard("Tema visual del perfil") {
                    val presets = AppThemePreset.entries
                    if (isCompact) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            presets.chunked(2).forEachIndexed { rowIdx, pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEachIndexed { colIdx, preset ->
                                        val selected = preset.id.equals(profileData.themePresetId, ignoreCase = true)
                                        val globalIdx = rowIdx * 2 + colIdx
                                        TvFocusButton(
                                            onClick = { onSelectTheme(preset) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .then(if (globalIdx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier),
                                            containerColor = if (selected) preset.primary else Color(0xFF1A1A24),
                                            selected = selected,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(if (selected) Color.White else preset.primary)
                                            )
                                            Spacer(Modifier.width(7.dp))
                                            Text(
                                                text = preset.label,
                                                color = Color.White,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEachIndexed { idx, preset ->
                                val selected = preset.id.equals(profileData.themePresetId, ignoreCase = true)
                                TvFocusButton(
                                    onClick = { onSelectTheme(preset) },
                                    modifier = if (idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier,
                                    containerColor = if (selected) preset.primary else Color(0xFF1A1A24),
                                    selected = selected
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) Color.White else preset.primary)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (selected) "✓ ${preset.label}" else preset.label,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1b. Profiles CRUD & Switching
            item {
                SettingsCard("Perfiles") {
                    Text(
                        text = "Perfil activo: ${activeProfile?.name ?: "Invitado"}",
                        color = XuperColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    if (!profileError.isNullOrBlank()) {
                        Text(
                            text = profileError,
                            color = Color(0xFFF87171),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TvFocusButton(
                            onClick = {
                                onClearProfileError()
                                showCreateProfile = true
                            },
                            containerColor = XuperColors.GoldPrimary
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nuevo perfil", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        TvFocusButton(
                            onClick = onOpenProfilePicker,
                            containerColor = XuperColors.SurfaceElevated
                        ) {
                            Text("Cambiar perfil", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (profiles.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        profiles.forEach { profile ->
                            val isActive = profile.id == activeProfile?.id
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(XuperColors.SurfaceElevated, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(profile.colorHex))
                                    )
                                    Text(
                                        text = profile.name,
                                        color = XuperColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isActive) {
                                        Text("Activo", color = XuperColors.GoldHighlight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    if (profile.isKids) {
                                        Text("Kids", color = Color(0xFF4ADE80), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    if (profile.pin.length == 4) {
                                        Text("PIN", color = XuperColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!isActive) {
                                        TvFocusButton(
                                            onClick = {
                                                if (profile.pin.length == 4) {
                                                    pendingPinProfile = profile
                                                    pendingPinAction = { onSelectProfile(profile) }
                                                } else {
                                                    onSelectProfile(profile)
                                                }
                                            },
                                            containerColor = XuperColors.GoldPrimary,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) { Text("Usar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    }
                                    TvFocusButton(
                                        onClick = {
                                            onClearProfileError()
                                            if (profile.pin.length == 4) {
                                                pendingPinProfile = profile
                                                pendingPinAction = { editingProfile = profile }
                                            } else {
                                                editingProfile = profile
                                            }
                                        },
                                        containerColor = XuperColors.SurfaceCard,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) { Text("Editar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                                    if (profiles.size > 1) {
                                        TvFocusButton(
                                            onClick = {
                                                if (profile.pin.length == 4) {
                                                    pendingPinProfile = profile
                                                    pendingPinAction = { confirmDeleteProfile = profile }
                                                } else {
                                                    confirmDeleteProfile = profile
                                                }
                                            },
                                            containerColor = Color(0xFF7F1D1D),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) { Text("Eliminar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                        if (profiles.size <= 1) {
                            Text(
                                text = "Debe existir al menos un perfil.",
                                color = XuperColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

        // 2. UI Sound & Maintenance
        item {
            SettingsCard("Experiencia y Mantenimiento") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvFocusButton(
                        onClick = onToggleUiSounds,
                        containerColor = if (profileData.uiSoundsEnabled) XuperColors.GoldPrimary else XuperColors.SurfaceElevated
                    ) {
                        Icon(
                            imageVector = if (profileData.uiSoundsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (profileData.uiSoundsEnabled) "Sonidos TV: ON" else "Sonidos TV: OFF",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TvFocusButton(
                        onClick = onToggleHeroAutoPreview,
                        containerColor = if (profileData.heroAutoPreview) XuperColors.GoldPrimary else XuperColors.SurfaceElevated
                    ) {
                        Text(
                            text = if (profileData.heroAutoPreview) "Vista Previa Hero: ON" else "Vista Previa Hero: OFF",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TvFocusButton(
                        onClick = onClearHistory,
                        containerColor = XuperColors.SurfaceElevated
                    ) { Text("Limpiar historial", color = Color.White) }
                    TvFocusButton(
                        onClick = onClearCache,
                        containerColor = XuperColors.SurfaceElevated
                    ) { Text("Limpiar caché", color = Color.White) }
                }
            }
        }

        // 2b. Multi-Device Sync (Wi-Fi LAN + Cloud GitHub Gist)
        item {
            var tokenInput by remember(cloudSyncConfig.githubToken) { mutableStateOf(cloudSyncConfig.githubToken) }
            var gistInput by remember(cloudSyncConfig.gistId) { mutableStateOf(cloudSyncConfig.gistId) }
            var fbCodeInput by remember(cloudSyncConfig.firebaseSyncCode) { mutableStateOf(cloudSyncConfig.firebaseSyncCode) }
            var fbPinInput by remember { mutableStateOf("") }
            var lanPeerInput by remember { mutableStateOf("") }

            SettingsCard("Sincronización Multi-Dispositivo (TV ↔ Celular)") {
                Text(
                    text = "Modo Nube Firebase (código corto + PIN): crea o ingresa tu código (ej. DTV4829) y un PIN de 4 dígitos para sincronizar perfiles, Mi Lista e historial entre TV y celular al instante.",
                    color = XuperColors.TextSecondary,
                    fontSize = 12.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = fbCodeInput,
                        onValueChange = { fbCodeInput = it.uppercase().take(10) },
                        singleLine = true,
                        placeholder = { Text("Código (vacío = crear nuevo)", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(210.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    OutlinedTextField(
                        value = fbPinInput,
                        onValueChange = { fbPinInput = it.filter { c -> c.isDigit() }.take(6) },
                        singleLine = true,
                        placeholder = { Text("PIN (4+ dígitos)", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!isSyncingCloud) onSyncFirebaseCode(fbCodeInput, fbPinInput) }),
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(160.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    TvFocusButton(
                        onClick = { if (!isSyncingCloud) onSyncFirebaseCode(fbCodeInput, fbPinInput) },
                        containerColor = XuperColors.GoldPrimary
                    ) {
                        Text(
                            if (isSyncingCloud) "Sincronizando..." else if (fbCodeInput.isBlank()) "Crear Código Nube" else "Sincronizar Firebase",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (cloudSyncConfig.firebaseSyncCode.isNotBlank()) {
                    Text(
                        text = "Código vinculado en este dispositivo: ${cloudSyncConfig.firebaseSyncCode}",
                        color = Color(0xFF46D369),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Modo Wi-Fi Local (sin cuentas): activa el servidor en tu TV e ingresa su IP en tu celular para fusionar historial por episodio y Mi Lista.",
                    color = XuperColors.TextSecondary,
                    fontSize = 12.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvFocusButton(
                        onClick = onToggleLanSync,
                        containerColor = if (lanSyncAddress != null) Color(0xFF059669) else XuperColors.GoldPrimary
                    ) {
                        Text(
                            text = if (lanSyncAddress != null) "Wi-Fi Activo: $lanSyncAddress" else "Activar Servidor Wi-Fi",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedTextField(
                        value = lanPeerInput,
                        onValueChange = { lanPeerInput = it },
                        singleLine = true,
                        placeholder = { Text("IP del otro equipo (ej. 192.168.1.15)", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!isSyncingCloud) onSyncLanPeer(lanPeerInput) }),
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(260.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    TvFocusButton(
                        onClick = { if (!isSyncingCloud) onSyncLanPeer(lanPeerInput) },
                        containerColor = XuperColors.SurfaceElevated
                    ) {
                        Text(if (isSyncingCloud) "Sincronizando..." else "Sincronizar Wi-Fi", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Modo Nube Global (GitHub Gist privado): pega tu Token (permiso 'gist') una vez para sincronizar desde cualquier lugar.",
                    color = XuperColors.TextSecondary,
                    fontSize = 12.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        singleLine = true,
                        placeholder = { Text("GitHub Token (ghp_...)", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(240.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    OutlinedTextField(
                        value = gistInput,
                        onValueChange = { gistInput = it },
                        singleLine = true,
                        placeholder = { Text("Gist ID (vacío = crear nuevo)", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onSaveCloudSync(tokenInput, gistInput) }),
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(220.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    TvFocusButton(
                        onClick = { onSaveCloudSync(tokenInput, gistInput) },
                        containerColor = XuperColors.GoldPrimary
                    ) {
                        Text("Guardar y Sincronizar", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    if (cloudSyncConfig.githubToken.isNotBlank()) {
                        TvFocusButton(
                            onClick = { if (!isSyncingCloud) onSyncCloudNow() },
                            containerColor = Color(0xFF059669)
                        ) {
                            Text(if (isSyncingCloud) "Sincronizando..." else "Sincronizar Nube ahora", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Parental PIN
        if (activeProfile != null) {
            item {
                fun submitPin() {
                    if (pinInput.isNotEmpty() && pinInput.length != 4) {
                        pinError = "El PIN debe tener exactamente 4 dígitos (o déjalo vacío para quitarlo)"
                    } else {
                        pinError = null
                        onSavePin(pinInput)
                    }
                }
                SettingsCard("Seguridad y PIN Parental (${activeProfile.name})") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = {
                                pinInput = it.filter { c -> c.isDigit() }.take(4)
                                pinError = null
                            },
                            singleLine = true,
                            isError = pinError != null,
                            placeholder = { Text("4 dígitos (vacío = sin PIN)", color = XuperColors.TextMuted, fontSize = 12.sp) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitPin() }),
                            modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(280.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = XuperColors.TextPrimary,
                                unfocusedTextColor = XuperColors.TextPrimary,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = XuperColors.BorderSubtle
                            )
                        )
                        TvFocusButton(
                            onClick = { submitPin() },
                            containerColor = XuperColors.GoldPrimary
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Guardar PIN", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (!pinError.isNullOrBlank()) {
                        Text(
                            text = pinError!!,
                            color = Color(0xFFF87171),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 3. Custom IPTV M3U Lists
        item {
            SettingsCard("Listas IPTV M3U personalizadas") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = m3uName,
                        onValueChange = { m3uName = it },
                        singleLine = true,
                        placeholder = { Text("Nombre", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(180.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    OutlinedTextField(
                        value = m3uUrl,
                        onValueChange = { m3uUrl = it },
                        singleLine = true,
                        placeholder = { Text("https://.../lista.m3u", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (m3uUrl.isNotBlank()) {
                                    onAddM3u(m3uName, m3uUrl)
                                    m3uName = ""
                                    m3uUrl = ""
                                }
                            }
                        ),
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(300.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    TvFocusButton(
                        onClick = {
                            if (m3uUrl.isNotBlank()) {
                                onAddM3u(m3uName, m3uUrl)
                                m3uName = ""
                                m3uUrl = ""
                            }
                        },
                        containerColor = XuperColors.GoldPrimary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("Agregar", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                if (profileData.customM3uSources.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    profileData.customM3uSources.forEach { src ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(XuperColors.SurfaceElevated, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.name, color = XuperColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(src.url, color = XuperColors.TextMuted, fontSize = 12.sp)
                            }
                            TvFocusButton(
                                onClick = { onRemoveM3u(src.id) },
                                containerColor = XuperColors.GoldBadgeBg
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = XuperColors.GoldHighlight)
                            }
                        }
                    }
                }
            }
        }

        // 3b. JSON Addons Engine (Stremio-compatible manifest.json)
        item {
            var addonUrlInput by remember { mutableStateOf("") }
            SettingsCard("Motor de Addons JSON (Catálogos Externos)") {
                Text(
                    text = "Conecta addons compatibles (manifest.json) para sumar más catálogos y servidores sin actualizar la app.",
                    color = XuperColors.TextSecondary,
                    fontSize = 12.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = addonUrlInput,
                        onValueChange = { addonUrlInput = it },
                        singleLine = true,
                        placeholder = { Text("https://.../manifest.json", color = XuperColors.TextMuted, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (addonUrlInput.isNotBlank()) {
                                onInstallAddon(addonUrlInput)
                                addonUrlInput = ""
                            }
                        }),
                        modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(340.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = XuperColors.TextPrimary,
                            unfocusedTextColor = XuperColors.TextPrimary,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = XuperColors.BorderSubtle
                        )
                    )
                    TvFocusButton(
                        onClick = {
                            if (addonUrlInput.isNotBlank()) {
                                onInstallAddon(addonUrlInput)
                                addonUrlInput = ""
                            }
                        },
                        containerColor = XuperColors.GoldPrimary
                    ) {
                        Text("Instalar Addon", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                if (installedAddons.isNotEmpty()) {
                    installedAddons.forEach { addon ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(XuperColors.SurfaceCard, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(addon.name, color = XuperColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(addon.baseUrl, color = XuperColors.TextMuted, fontSize = 12.sp, maxLines = 1)
                            }
                            TvFocusButton(
                                onClick = { onRemoveAddon(addon.id) },
                                containerColor = XuperColors.GoldBadgeBg
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Eliminar Addon", tint = XuperColors.GoldHighlight)
                            }
                        }
                    }
                }
            }
        }

        // 4. Network & Server Diagnostics
        item {
            SettingsCard("Diagnóstico de Red y Servidores") {
                TvFocusButton(
                    onClick = onRunDiagnostics,
                    containerColor = XuperColors.GoldPrimary
                ) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Ejecutar diagnóstico ahora", color = Color.White, fontWeight = FontWeight.Bold)
                }

                if (isRunningDiagnostics) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = XuperColors.GoldPrimary)
                        Text("Probando conectividad con servidores...", color = XuperColors.TextSecondary, fontSize = 14.sp)
                    }
                } else if (diagnostics.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    diagnostics.forEach { res ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(XuperColors.SurfaceElevated, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (res.ok) Color(0xFF10B981) else Color(0xFFEF4444))
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(res.name, color = XuperColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(res.detail, color = if (res.ok) Color(0xFF6EE7B7) else Color(0xFFFCA5A5), fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Subtitles & Default Audio Preferences
        item {
            SettingsCard(title = "Subtítulos y Audio por Defecto") {
                Text("Tamaño de subtítulos", color = XuperColors.TextSecondary, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SMALL" to "Pequeño", "MEDIUM" to "Mediano", "LARGE" to "Grande").forEach { (id, label) ->
                        val sel = profileData.subtitleSize == id
                        TvFocusButton(
                            onClick = { onUpdateSubtitlePrefs(id, null, null) },
                            containerColor = if (sel) XuperColors.GoldPrimary else XuperColors.SurfaceElevated,
                            selected = sel
                        ) { Text(label, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) }
                    }
                }
                Text("Color de subtítulos", color = XuperColors.TextSecondary, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("WHITE" to "Blanco Clásico", "YELLOW" to "Amarillo Cine").forEach { (id, label) ->
                        val sel = profileData.subtitleColor == id
                        TvFocusButton(
                            onClick = { onUpdateSubtitlePrefs(null, id, null) },
                            containerColor = if (sel) XuperColors.GoldPrimary else XuperColors.SurfaceElevated,
                            selected = sel
                        ) { Text(label, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) }
                    }
                }
                Text("Idioma de audio preferido", color = XuperColors.TextSecondary, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("es" to "Español / Latino", "en" to "Inglés", "orig" to "Original").forEach { (id, label) ->
                        val sel = profileData.preferredAudioLang == id
                        TvFocusButton(
                            onClick = { onUpdateSubtitlePrefs(null, null, id) },
                            containerColor = if (sel) XuperColors.GoldPrimary else XuperColors.SurfaceElevated,
                            selected = sel
                        ) { Text(label, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) }
                    }
                }
            }
        }

        // Backup & Sync JSON
        item {
            SettingsCard(title = "Respaldo de Perfiles, Mi Lista y Listas M3U (JSON)") {
                Text(
                    "Exporta tus perfiles, historial, favoritos y canales M3U a xuper-tv-backup.json o restáuralos en otro equipo.",
                    color = XuperColors.TextSecondary,
                    fontSize = 13.sp
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvFocusButton(
                        onClick = onExportBackup,
                        containerColor = XuperColors.GoldPrimary
                    ) { Text("Exportar respaldo", color = Color.White, fontWeight = FontWeight.Bold) }
                    TvFocusButton(
                        onClick = onImportBackup,
                        containerColor = XuperColors.SurfaceElevated
                    ) { Text("Importar respaldo", color = Color.White, fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        // OTA App Updater
        item {
            SettingsCard(title = "Actualizaciones de DEATH TV (OTA)") {
                Text(
                    "Comprueba si hay una nueva versión disponible para descargar e instalar directamente en el televisor.",
                    color = XuperColors.TextSecondary,
                    fontSize = 13.sp
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvFocusButton(
                        onClick = { if (!isCheckingOta) onCheckUpdates() },
                        containerColor = XuperColors.GoldPrimary
                    ) { Text(if (isCheckingOta) "Comprobando..." else "Buscar actualizaciones", color = Color.White, fontWeight = FontWeight.Bold) }
                    if (!otaDownloadUrl.isNullOrBlank()) {
                        TvFocusButton(
                            onClick = { if (!isCheckingOta) onInstallUpdate() },
                            containerColor = Color(0xFF059669)
                        ) { Text("Descargar e instalar", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // Comunidad WhatsApp, Pedidos y Apoyo Discreto
        item {
            SettingsCard(title = "Comunidad y Proyecto") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "DEATH TV es 100% gratis, sin anuncios ni rastreo.",
                        color = XuperColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (onlineUsersCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0x2210B981),
                            border = BorderStroke(1.dp, Color(0x6610B981))
                        ) {
                            Text(
                                text = "● $onlineUsersCount en línea",
                                color = Color(0xFF34D399),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvFocusButton(
                        onClick = {
                            if (uiMode.isTv) {
                                showWhatsappInfo = true
                            } else {
                                val opened = runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(CommunityPulseManager.WHATSAPP_COMMUNITY_URL))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.isSuccess
                                if (!opened) showWhatsappInfo = true
                            }
                        },
                        containerColor = Color(0xFF065F46)
                    ) { Text("Comunidad WhatsApp", color = Color.White, fontWeight = FontWeight.Bold) }
                    TvFocusButton(
                        onClick = { showRequestModal = true },
                        containerColor = XuperColors.SurfaceElevated
                    ) { Text("Pedir título / Reportar", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    TvFocusButton(
                        onClick = {
                            copiedNuKey = false
                            showDonationQr = true
                        },
                        containerColor = XuperColors.SurfaceElevated
                    ) { Text("Apoyar proyecto (QR)", color = XuperColors.TextWarm, fontWeight = FontWeight.Medium) }
                }
            }
        }
        }
        }

        if (hasProfileModal) {
            val modalInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD8060608))
                    .imePadding()
                    .clickable(interactionSource = modalInteraction, indication = null) {
                        when {
                            pendingPinProfile != null -> {
                                pendingPinProfile = null
                                pendingPinAction = null
                            }
                            confirmDeleteProfile != null -> confirmDeleteProfile = null
                            showCreateProfile -> {
                                showCreateProfile = false
                                onClearProfileError()
                            }
                            editingProfile != null -> {
                                editingProfile = null
                                onClearProfileError()
                            }
                            showDonationQr -> showDonationQr = false
                            showRequestModal -> showRequestModal = false
                            showWhatsappInfo -> showWhatsappInfo = false
                        }
                    }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) {
                    when {
                        pendingPinProfile != null -> {
                            val target = pendingPinProfile!!
                            ProfilePinEntryPanel(
                                profile = target,
                                onCancel = {
                                    pendingPinProfile = null
                                    pendingPinAction = null
                                },
                                onUnlocked = {
                                    val action = pendingPinAction
                                    pendingPinProfile = null
                                    pendingPinAction = null
                                    action?.invoke()
                                }
                            )
                        }
                        confirmDeleteProfile != null -> {
                            val target = confirmDeleteProfile!!
                            val cancelFocus = remember { FocusRequester() }
                            LaunchedEffect(target.id) {
                                runCatching { cancelFocus.requestFocus() }
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = XuperColors.SurfaceCard,
                                border = BorderStroke(1.5.dp, Color(0xFF991B1B)),
                                modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 440.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Eliminar perfil",
                                        color = XuperColors.TextPrimary,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "¿Eliminar el perfil \"${target.name}\"? Se borrarán su historial y favoritos.",
                                        color = XuperColors.TextWarm,
                                        fontSize = 14.sp
                                    )
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TvFocusButton(
                                            onClick = { confirmDeleteProfile = null },
                                            modifier = Modifier.focusRequester(cancelFocus),
                                            containerColor = XuperColors.SurfaceElevated
                                        ) { Text("Cancelar", color = Color.White) }
                                        TvFocusButton(
                                            onClick = {
                                                onDeleteProfile(target.id)
                                                confirmDeleteProfile = null
                                            },
                                            containerColor = Color(0xFF991B1B)
                                        ) { Text("Confirmar", color = Color.White, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                        showCreateProfile -> {
                            ProfileEditorPanel(
                                initial = null,
                                existingNames = profiles.map { it.name },
                                canDelete = false,
                                externalError = profileError,
                                onClearError = onClearProfileError,
                                onCancel = {
                                    onClearProfileError()
                                    showCreateProfile = false
                                },
                                onDelete = {},
                                onConfirm = { name, color, isKids, pin, style ->
                                    onClearProfileError()
                                    onCreateProfile(name, color, isKids, pin, style)
                                    showCreateProfile = false
                                }
                            )
                        }
                        editingProfile != null -> {
                            val target = editingProfile!!
                            ProfileEditorPanel(
                                initial = target,
                                existingNames = profiles.filter { it.id != target.id }.map { it.name },
                                canDelete = profiles.size > 1,
                                externalError = profileError,
                                onClearError = onClearProfileError,
                                onCancel = {
                                    onClearProfileError()
                                    editingProfile = null
                                },
                                onDelete = {
                                    onClearProfileError()
                                    onDeleteProfile(target.id)
                                    editingProfile = null
                                },
                                onConfirm = { name, color, isKids, pin, style ->
                                    onClearProfileError()
                                    onEditProfile(target.id, name, color, isKids, pin, style)
                                    editingProfile = null
                                }
                            )
                        }
                        showDonationQr -> {
                            val closeFocus = remember { FocusRequester() }
                            LaunchedEffect(Unit) { if (uiMode.isTv) runCatching { closeFocus.requestFocus() } }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = XuperColors.SurfaceCard,
                                border = BorderStroke(1.dp, XuperColors.BorderSubtle),
                                modifier = Modifier.widthIn(max = 420.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        "Apoyo 100% Voluntario",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "DEATH TV siempre será gratis y sin anuncios. Si deseas invitar un café para mantener servidores:",
                                        color = XuperColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                    Image(
                                        painter = painterResource(id = R.drawable.qr_nu_donacion),
                                        contentDescription = "QR Nu @BPA301",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(210.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White)
                                    )
                                    Text(
                                        "Tu Llave Nu: ${CommunityPulseManager.NU_DONATION_KEY}",
                                        color = Color(0xFFC084FC),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TvFocusButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(CommunityPulseManager.NU_DONATION_KEY))
                                                copiedNuKey = true
                                            },
                                            containerColor = Color(0xFF6D28D9)
                                        ) {
                                            Text(
                                                if (copiedNuKey) "¡Llave copiada!" else "Copiar ${CommunityPulseManager.NU_DONATION_KEY}",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        TvFocusButton(
                                            onClick = { showDonationQr = false },
                                            modifier = Modifier.focusRequester(closeFocus),
                                            containerColor = XuperColors.SurfaceElevated
                                        ) { Text("Cerrar", color = Color.White) }
                                    }
                                }
                            }
                        }
                        showWhatsappInfo -> {
                            var copiedWa by remember { mutableStateOf(false) }
                            val closeFocus = remember { FocusRequester() }
                            LaunchedEffect(Unit) { if (uiMode.isTv) runCatching { closeFocus.requestFocus() } }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = XuperColors.SurfaceCard,
                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
                                modifier = Modifier.widthIn(max = 440.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Comunidad WhatsApp DEATH TV", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Únete desde tu celular para enterarte de estrenos, reportar fallos y proponer ideas:",
                                        color = XuperColors.TextSecondary,
                                        fontSize = 13.sp
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = XuperColors.SurfaceElevated,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            CommunityPulseManager.WHATSAPP_COMMUNITY_URL,
                                            color = Color(0xFF34D399),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                                    ) {
                                        TvFocusButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(CommunityPulseManager.WHATSAPP_COMMUNITY_URL))
                                                copiedWa = true
                                            },
                                            containerColor = Color(0xFF065F46)
                                        ) { Text(if (copiedWa) "¡Enlace copiado!" else "Copiar enlace", color = Color.White, fontWeight = FontWeight.Bold) }
                                        TvFocusButton(
                                            onClick = { showWhatsappInfo = false },
                                            modifier = Modifier.focusRequester(closeFocus),
                                            containerColor = XuperColors.SurfaceElevated
                                        ) { Text("Cerrar", color = Color.White) }
                                    }
                                }
                            }
                        }
                        showRequestModal -> {
                            var reqType by remember { mutableStateOf("request") }
                            var reqTitle by remember { mutableStateOf("") }
                            var reqNote by remember { mutableStateOf("") }
                            var reqFeedback by remember { mutableStateOf<String?>(null) }
                            var isSending by remember { mutableStateOf(false) }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = XuperColors.SurfaceCard,
                                border = BorderStroke(1.dp, XuperColors.BorderSubtle),
                                modifier = Modifier.widthIn(max = 460.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Pedir Título o Reportar Fallo", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TvFocusButton(
                                            onClick = { reqType = "request" },
                                            containerColor = if (reqType == "request") XuperColors.GoldPrimary else XuperColors.SurfaceElevated,
                                            selected = reqType == "request"
                                        ) { Text("Pedir película/serie", color = Color.White) }
                                        TvFocusButton(
                                            onClick = { reqType = "report" },
                                            containerColor = if (reqType == "report") Color(0xFFB91C1C) else XuperColors.SurfaceElevated,
                                            selected = reqType == "report"
                                        ) { Text("Reportar enlace caído", color = Color.White) }
                                    }
                                    OutlinedTextField(
                                        value = reqTitle,
                                        onValueChange = { reqTitle = it },
                                        singleLine = true,
                                        label = { Text("Título de la película o serie", color = XuperColors.TextSecondary) },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = XuperColors.GoldPrimary,
                                            unfocusedBorderColor = XuperColors.BorderSubtle
                                        )
                                    )
                                    OutlinedTextField(
                                        value = reqNote,
                                        onValueChange = { reqNote = it },
                                        maxLines = 2,
                                        label = { Text("Detalle opcional (año, idioma, servidor...)", color = XuperColors.TextSecondary) },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = XuperColors.GoldPrimary,
                                            unfocusedBorderColor = XuperColors.BorderSubtle
                                        )
                                    )
                                    if (!reqFeedback.isNullOrBlank()) {
                                        Text(reqFeedback!!, color = Color(0xFF34D399), fontSize = 12.sp)
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                                    ) {
                                        TvFocusButton(
                                            onClick = { showRequestModal = false },
                                            containerColor = XuperColors.SurfaceElevated
                                        ) { Text("Cerrar", color = Color.White) }
                                        TvFocusButton(
                                            onClick = {
                                                if (!isSending && reqTitle.isNotBlank()) {
                                                    isSending = true
                                                    onSubmitCommunityRequest(reqType, reqTitle, reqNote) { ok, msg ->
                                                        isSending = false
                                                        reqFeedback = msg
                                                        if (ok) {
                                                            reqTitle = ""
                                                            reqNote = ""
                                                        }
                                                    }
                                                }
                                            },
                                            containerColor = XuperColors.GoldPrimary
                                        ) { Text(if (isSending) "Enviando..." else "Enviar", color = Color.White, fontWeight = FontWeight.Bold) }
                                    }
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
fun TvFocusButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    containerColor: Color = XuperColors.SurfaceElevated,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .scale(if (focused) 1.04f else 1f)
            .shadow(if (focused) 12.dp else 0.dp, RoundedCornerShape(12.dp))
            .onPreviewKeyEvent { ev ->
                if (enabled && ev.type == KeyEventType.KeyDown) {
                    when (ev.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            onClick()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
        border = BorderStroke(
            width = if (focused) 2.5.dp else if (selected) 1.5.dp else 1.dp,
            color = when {
                focused -> Color.White
                selected -> Color(0xCCFFFFFF)
                else -> XuperColors.BorderSubtle
            }
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (focused && containerColor == XuperColors.SurfaceElevated) {
                Color(0xFF2D2D3A)
            } else {
                containerColor
            }
        ),
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val uiMode = LocalDeviceUiMode.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF13131A),
        border = BorderStroke(1.dp, Color(0x28FFFFFF)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(if (uiMode.isPhone) 14.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(XuperColors.GoldPrimary)
                )
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = if (uiMode.isPhone) 15.sp else 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}
