package app.harmonia.ytmusic.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.harmonia.ytmusic.BuildConfig
import app.harmonia.ytmusic.data.local.ThemePreference
import app.harmonia.ytmusic.data.local.UserSettings
import app.harmonia.ytmusic.data.model.AudioQuality
import app.harmonia.ytmusic.data.repository.DownloadRepository
import app.harmonia.ytmusic.ui.components.ScreenTopBar
import app.harmonia.ytmusic.ui.theme.HarmoniaEmerald
import app.harmonia.ytmusic.ui.theme.HarmoniaTextSecondary
import app.harmonia.ytmusic.util.DeviceOptimizationHelper
import app.harmonia.ytmusic.util.DeviceTelemetry

/** Settings: device card, then titled sections of plain rows. */
@Composable
fun SettingsScreen(
    settings: UserSettings,
    telemetry: DeviceTelemetry,
    storageUsedBytes: Long,
    onBack: () -> Unit,
    onSelectQuality: (AudioQuality) -> Unit,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleDynamicAccent: (Boolean) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onClearImageCache: () -> Unit,
    onClearAllDownloads: () -> Unit,
    onRefreshTelemetry: () -> Unit
) {
    val context = LocalContext.current
    var showQualityDialog by rememberSaveable { mutableStateOf(false) }
    var showConfirmClear by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen")
    ) {
        ScreenTopBar(title = "Settings", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            DeviceCard(telemetry = telemetry, onRefresh = onRefreshTelemetry)

            SectionTitle("Playback & Quality")
            SettingRow(
                title = "Audio Quality",
                subtitle = "${settings.audioQuality.label} · ${settings.audioQuality.summary}",
                onClick = { showQualityDialog = true },
                modifier = Modifier.testTag("setting_audio_quality")
            )
            SwitchSettingRow(
                title = "Autoplay Radio Queue",
                subtitle = "Automatically queue related tracks",
                checked = settings.autoplayRadio,
                onCheckedChange = onToggleAutoplay
            )
            SwitchSettingRow(
                title = "Dynamic Artwork Accent",
                subtitle = "Tint the player backdrop with the album cover colors",
                checked = settings.dynamicArtworkAccent,
                onCheckedChange = onToggleDynamicAccent
            )
            SettingRow(
                title = "Background Playback",
                subtitle = if (telemetry.isBatteryOptimizationExempt) {
                    "Battery use is unrestricted"
                } else {
                    "Battery use is restricted; tap to allow uninterrupted playback"
                },
                onClick = { DeviceOptimizationHelper.openBatteryOptimizationSettings(context) }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle("Downloads & Privacy")
            SwitchSettingRow(
                title = "Downloads Only",
                subtitle = "Play downloaded songs only; never stream",
                checked = settings.offlineModeOnly,
                onCheckedChange = onToggleOfflineOnly,
                tag = "switch_offline_mode"
            )
            SwitchSettingRow(
                title = "Download Over Wi-Fi Only",
                subtitle = "Pause downloads on mobile data",
                checked = settings.downloadOverWifiOnly,
                onCheckedChange = onToggleWifiOnly
            )
            SettingRow(
                title = "Clear Artwork Cache",
                subtitle = "Free cached album art storage",
                onClick = onClearImageCache
            )
            SettingRow(
                title = "Clear All Downloads",
                subtitle = "${DownloadRepository.formatBytes(storageUsedBytes)} of downloaded songs on this device",
                onClick = { showConfirmClear = true },
                modifier = Modifier.testTag("setting_clear_downloads")
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle("Appearance")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                ThemePreference.entries.forEach { pref ->
                    FilterChip(
                        selected = settings.themePreference == pref,
                        onClick = { onSetTheme(pref) },
                        label = { Text(pref.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        modifier = Modifier.testTag("theme_${pref.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle("About")
            SettingRow(
                title = "Musicora v${BuildConfig.VERSION_NAME}",
                subtitle = "Powered by NewPipeExtractor & AndroidX Media3",
                onClick = null
            )
        }
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = { Text("Audio Quality") },
            text = {
                Column {
                    AudioQuality.entries.forEach { q ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectQuality(q)
                                    showQualityDialog = false
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            RadioButton(
                                selected = settings.audioQuality == q,
                                onClick = {
                                    onSelectQuality(q)
                                    showQualityDialog = false
                                }
                            )
                            Column {
                                Text(text = q.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = q.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HarmoniaTextSecondary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) { Text("Close") }
            }
        )
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text("Remove all downloads?") },
            text = { Text("This deletes every downloaded song and its artwork from this device. It can't be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmClear = false
                        onClearAllDownloads()
                    }
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DeviceCard(telemetry: DeviceTelemetry, onRefresh: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, top = 6.dp, end = 4.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = HarmoniaEmerald
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Device Hardware Optimization",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRefresh) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh device stats",
                        tint = HarmoniaTextSecondary
                    )
                }
            }
            Text(
                text = "${telemetry.manufacturer} ${telemetry.deviceModel} · ${telemetry.androidVersion}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "RAM: ${telemetry.availableRamMb} MB free of ${telemetry.totalRamMb} MB\n" +
                    "ExoBuffer cap: ${telemetry.exoPlayerBufferCapMb} MB · Artwork decode: ${telemetry.artworkMaxPx}px RGB_565\n" +
                    "Background playback: " +
                    if (telemetry.isBatteryOptimizationExempt) "unrestricted" else "battery restricted",
                style = MaterialTheme.typography.bodySmall,
                color = HarmoniaTextSecondary,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = HarmoniaTextSecondary
        )
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String? = null
) {
    // The whole row toggles (standard Android settings behaviour), not just the switch, so the
    // row (which merges the switch's semantics) carries the test tag.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = HarmoniaTextSecondary
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
