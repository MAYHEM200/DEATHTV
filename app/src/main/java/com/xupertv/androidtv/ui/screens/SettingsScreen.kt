package com.xupertv.androidtv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xupertv.androidtv.data.profile.CloudSyncConfig
import com.xupertv.androidtv.data.profile.ProfileData
import com.xupertv.androidtv.data.profile.UserProfile
import com.xupertv.androidtv.data.repository.ServiceCheckResult
import com.xupertv.androidtv.ui.theme.AppThemePreset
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
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onSavePin: (String) -> Unit,
    onAddM3u: (name: String, url: String) -> Unit,
    onRemoveM3u: (String) -> Unit,
    onRunDiagnostics: () -> Unit,
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit
) {
    val isCompact = LocalConfiguration.current.screenWidthDp < 600
    var m3uName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var pinInput by remember(activeProfile?.id) { mutableStateOf(activeProfile?.pin.orEmpty()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 14.dp else 18.dp),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item {
            Text(
                text = "Ajustes y Diagnóstico",
                color = XuperColors.TextPrimary,
                fontSize = if (isCompact) 21.sp else 26.sp,
                fontWeight = FontWeight.Bold
            )
            if (!statusMessage.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(statusMessage, color = XuperColors.GoldHighlight, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 1. Theme Selector per Profile
        item {
            SettingsCard("Tema visual del perfil") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemePreset.entries.forEachIndexed { idx, preset ->
                        val selected = preset.id.equals(profileData.themePresetId, ignoreCase = true)
                        TvFocusButton(
                            onClick = { onSelectTheme(preset) },
                            modifier = if (idx == 0) Modifier.focusRequester(firstFocusRequester) else Modifier,
                            containerColor = preset.primary,
                            selected = selected
                        ) {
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
            var lanPeerInput by remember { mutableStateOf("") }

            SettingsCard("Sincronización Multi-Dispositivo (TV ↔ Celular)") {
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
                SettingsCard("Seguridad y PIN Parental (${activeProfile.name})") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(4) },
                            singleLine = true,
                            placeholder = { Text("4 dígitos (vacío = sin PIN)", color = XuperColors.TextMuted, fontSize = 12.sp) },
                            modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(280.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = XuperColors.TextPrimary,
                                unfocusedTextColor = XuperColors.TextPrimary,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = XuperColors.BorderSubtle
                            )
                        )
                        TvFocusButton(
                            onClick = { onSavePin(pinInput) },
                            containerColor = XuperColors.GoldPrimary
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Guardar PIN", color = Color.White, fontWeight = FontWeight.Bold)
                        }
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
                    "Exporta tus perfiles, historial, favoritos y canales M3U a DEATH-TV-backup.json o restáuralos en otro TV Box.",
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
    }
}

@Composable
fun TvFocusButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    containerColor: Color = XuperColors.SurfaceElevated,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .scale(if (focused) 1.06f else 1f)
            .shadow(if (focused) 12.dp else 0.dp, RoundedCornerShape(999.dp)),
        border = BorderStroke(
            width = if (focused) 2.5.dp else if (selected) 1.5.dp else 1.dp,
            color = when {
                focused -> Color.White
                selected -> Color(0xAAFFFFFF)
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
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = XuperColors.SurfaceCard,
        border = BorderStroke(1.dp, XuperColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, color = XuperColors.GoldHighlight, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}
