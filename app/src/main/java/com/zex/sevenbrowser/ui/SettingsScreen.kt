package com.zex.sevenbrowser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zex.sevenbrowser.BuildConfig
import com.zex.sevenbrowser.data.BrowserSettings
import com.zex.sevenbrowser.data.DownloadMode
import com.zex.sevenbrowser.data.SearchEngine
import com.zex.sevenbrowser.data.SitePermissionItem
import com.zex.sevenbrowser.data.ThemeMode
import com.zex.sevenbrowser.data.UrlUtils
import com.zex.sevenbrowser.ui.components.BrowserIcons

@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    ztdmInstalled: Boolean,
    sitePermissions: List<SitePermissionItem>,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onClearHistory: () -> Unit,
    onClearCookies: () -> Unit,
    onClearCache: () -> Unit,
    onDeletePermission: (Long) -> Unit,
    onClearPermissions: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSearchEnginePicker by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showDownloadModePicker by remember { mutableStateOf(false) }
    var showHomepageDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenHeader(title = "Settings", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            SectionTitle("General")
            SettingsRow(
                title = "Search engine",
                subtitle = settings.searchEngine.label,
                onClick = { showSearchEnginePicker = true }
            )
            SettingsRow(
                title = "Homepage",
                subtitle = if (UrlUtils.isHome(settings.homepageUrl)) "7 Browser start page" else settings.homepageUrl,
                onClick = { showHomepageDialog = true }
            )
            SettingsRow(
                title = "Theme",
                subtitle = settings.themeMode.label,
                onClick = { showThemePicker = true }
            )
            SettingsToggleRow(
                title = "Restore open tabs on launch",
                subtitle = "Keep standard tabs across app restarts",
                checked = settings.restoreTabsOnLaunch,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(restoreTabsOnLaunch = checked) } }
            )
            SettingsToggleRow(
                title = "Request desktop site by default",
                subtitle = "Apply to newly opened tabs",
                checked = settings.desktopModeDefault,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(desktopModeDefault = checked) } }
            )

            SectionDivider()
            SectionTitle("Display")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Page text scaling",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${settings.textZoomPercent}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.textZoomPercent.toFloat(),
                    onValueChange = { value ->
                        val snapped = ((value / 5f).toInt() * 5).coerceIn(75, 175)
                        onUpdateSettings { it.copy(textZoomPercent = snapped) }
                    },
                    valueRange = 75f..175f
                )
            }

            SectionDivider()
            SectionTitle("Downloads")
            SettingsRow(
                title = "Download handler",
                subtitle = buildString {
                    append(settings.downloadMode.label)
                    append(if (ztdmInstalled) " · ZTDM detected" else " · ZTDM not installed")
                },
                onClick = { showDownloadModePicker = true }
            )

            SectionDivider()
            SectionTitle("Privacy and site settings")
            SettingsToggleRow(
                title = "JavaScript",
                subtitle = "Required for interactive websites",
                checked = settings.javaScriptEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(javaScriptEnabled = checked) } }
            )
            SettingsToggleRow(
                title = "Cookies",
                subtitle = "Allow standard sites to store session cookies",
                checked = settings.cookiesEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(cookiesEnabled = checked) } }
            )
            SettingsToggleRow(
                title = "Block third-party cookies",
                subtitle = "Restrict cross-site tracking cookies",
                checked = settings.blockThirdPartyCookies,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(blockThirdPartyCookies = checked) } }
            )
            SettingsToggleRow(
                title = "Safe browsing checks",
                subtitle = "Warn on known unsafe pages when supported by WebView",
                checked = settings.safeBrowsingEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(safeBrowsingEnabled = checked) } }
            )
            SettingsToggleRow(
                title = "Clear history on exit",
                subtitle = "Delete browsing history when 7 Browser closes",
                checked = settings.clearHistoryOnExit,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(clearHistoryOnExit = checked) } }
            )
            SettingsRow(
                title = "Site permissions",
                subtitle = if (sitePermissions.isEmpty()) "No saved site grants" else "${sitePermissions.size} saved rule(s)",
                onClick = { showPermissionsDialog = true }
            )
            SettingsRow(
                title = "Clear browsing data",
                subtitle = "History, cookies, site storage, and cache",
                onClick = { showClearDataDialog = true }
            )

            SectionDivider()
            SectionTitle("About")
            SettingsRow(
                title = "7 Browser",
                subtitle = "Version ${BuildConfig.VERSION_NAME} · MIT License · ZEX (zex06)",
                onClick = {}
            )
        }
    }

    if (showSearchEnginePicker) {
        OptionPickerDialog(
            title = "Default search engine",
            options = SearchEngine.entries.map { it.label to (it == settings.searchEngine) },
            onSelect = { index ->
                val chosen = SearchEngine.entries[index]
                onUpdateSettings { it.copy(searchEngine = chosen) }
                showSearchEnginePicker = false
            },
            onDismiss = { showSearchEnginePicker = false }
        )
    }

    if (showThemePicker) {
        OptionPickerDialog(
            title = "Theme",
            options = ThemeMode.entries.map { it.label to (it == settings.themeMode) },
            onSelect = { index ->
                val chosen = ThemeMode.entries[index]
                onUpdateSettings { it.copy(themeMode = chosen) }
                showThemePicker = false
            },
            onDismiss = { showThemePicker = false }
        )
    }

    if (showDownloadModePicker) {
        OptionPickerDialog(
            title = "Download handler",
            options = DownloadMode.entries.map { "${it.label} (${it.summary})" to (it == settings.downloadMode) },
            onSelect = { index ->
                val chosen = DownloadMode.entries[index]
                onUpdateSettings { it.copy(downloadMode = chosen) }
                showDownloadModePicker = false
            },
            onDismiss = { showDownloadModePicker = false }
        )
    }

    if (showHomepageDialog) {
        var homepageInput by remember {
            mutableStateOf(if (UrlUtils.isHome(settings.homepageUrl)) "" else settings.homepageUrl)
        }
        AlertDialog(
            onDismissRequest = { showHomepageDialog = false },
            title = { Text("Homepage") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Leave empty to use the built-in 7 Browser start page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = homepageInput,
                        onValueChange = { homepageInput = it },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = homepageInput.trim()
                        val resolved = if (trimmed.isEmpty()) {
                            UrlUtils.HOME_URL
                        } else {
                            UrlUtils.resolveInput(trimmed, settings.searchEngine)
                        }
                        onUpdateSettings { it.copy(homepageUrl = resolved) }
                        showHomepageDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHomepageDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear browsing data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onClearHistory()
                            showClearDataDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear browsing history") }
                    TextButton(
                        onClick = {
                            onClearCookies()
                            showClearDataDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear cookies and site storage") }
                    TextButton(
                        onClick = {
                            onClearCache()
                            showClearDataDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear WebView cache") }
                    TextButton(
                        onClick = {
                            onClearHistory()
                            onClearCookies()
                            onClearCache()
                            showClearDataDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear all of the above", color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showPermissionsDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionsDialog = false },
            title = { Text("Site permissions") },
            text = {
                if (sitePermissions.isEmpty()) {
                    Text("No saved camera, microphone, or location permissions yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        sitePermissions.forEach { perm ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(perm.origin, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${perm.permissionType} · ${perm.decision.name.lowercase()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeletePermission(perm.id) }) {
                                    Icon(
                                        imageVector = BrowserIcons.Trash,
                                        contentDescription = "Remove rule for ${perm.origin}"
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (sitePermissions.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            onClearPermissions()
                            showPermissionsDialog = false
                        }
                    ) {
                        Text("Reset all", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SectionTitle(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun SectionDivider() {
    Spacer(Modifier.height(6.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun OptionPickerDialog(
    title: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEachIndexed { index, (label, selected) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(index) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = { onSelect(index) })
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
