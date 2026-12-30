package com.plutochannels.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.plutochannels.app.data.AppLanguage
import com.plutochannels.app.data.AppSettings
import com.plutochannels.app.data.AuthMode
import com.plutochannels.app.data.StreamMode
import com.plutochannels.app.i18n.LocalAppStrings
import com.plutochannels.app.ui.components.SectionHeader
import com.plutochannels.app.ui.theme.PlutoColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    availableCategories: List<String>,
    onSaveSettings: (AppSettings) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onToggleCategoryExcluded: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current

    var authMode by remember(settings.authMode) { mutableStateOf(settings.authMode) }
    var username by remember(settings.username) { mutableStateOf(settings.username) }
    var password by remember(settings.password) { mutableStateOf(settings.password) }
    var offsetText by remember(settings.startChannelOffset) { mutableStateOf(settings.startChannelOffset.toString()) }
    var portText by remember(settings.serverPort) { mutableStateOf(settings.serverPort.toString()) }
    var tunerSlider by remember(settings.tunerCount) { mutableFloatStateOf(settings.tunerCount.toFloat()) }
    var refreshHours by remember(settings.refreshIntervalHours) { mutableStateOf(settings.refreshIntervalHours) }
    var streamMode by remember(settings.streamMode) { mutableStateOf(settings.streamMode) }
    var autoStart by remember(settings.autoStartServer) { mutableStateOf(settings.autoStartServer) }
    var demoFallback by remember(settings.useDemoFallback) { mutableStateOf(settings.useDemoFallback) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PlutoColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Language Toggle
        item {
            SettingsCard {
                SectionHeader(title = s.languageSection)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = settings.language == AppLanguage.AR,
                        onClick = { onLanguageChange(AppLanguage.AR) },
                        label = { Text(s.languageArabic) },
                        colors = settingsChipColors()
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.EN,
                        onClick = { onLanguageChange(AppLanguage.EN) },
                        label = { Text(s.languageEnglish) },
                        colors = settingsChipColors()
                    )
                }
            }
        }

        // Authentication Mode
        item {
            SettingsCard {
                SectionHeader(title = s.authSection)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = authMode == AuthMode.ANONYMOUS,
                        onClick = { authMode = AuthMode.ANONYMOUS },
                        label = { Text(s.authModeAnonymous) },
                        colors = settingsChipColors()
                    )
                    FilterChip(
                        selected = authMode == AuthMode.CREDENTIALS,
                        onClick = { authMode = AuthMode.CREDENTIALS },
                        label = { Text(s.authModeCredentials) },
                        colors = settingsChipColors()
                    )
                    FilterChip(
                        selected = authMode == AuthMode.DEMO_PREVIEW,
                        onClick = { authMode = AuthMode.DEMO_PREVIEW },
                        label = { Text(s.authModeDemo) },
                        colors = settingsChipColors()
                    )
                }

                if (authMode == AuthMode.CREDENTIALS) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(s.emailLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(s.passwordLabel) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.demoFallbackToggle, color = PlutoColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text(s.demoFallbackDesc, color = PlutoColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = demoFallback,
                        onCheckedChange = { demoFallback = it },
                        colors = switchColors()
                    )
                }
            }
        }

        // Playlist & Server Config
        item {
            SettingsCard {
                SectionHeader(title = s.playlistConfigSection)
                OutlinedTextField(
                    value = offsetText,
                    onValueChange = { offsetText = it.filter(Char::isDigit) },
                    label = { Text(s.startOffsetLabel) },
                    supportingText = { Text(s.startOffsetHint, color = PlutoColors.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter(Char::isDigit) },
                    label = { Text(s.serverPortLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(s.tunerSlotsLabel, color = PlutoColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text("${tunerSlider.toInt()}", color = PlutoColors.Yellow, style = MaterialTheme.typography.titleMedium)
                    }
                    Slider(
                        value = tunerSlider,
                        onValueChange = { tunerSlider = it },
                        valueRange = 1f..12f,
                        steps = 10,
                        colors = SliderDefaults.colors(
                            thumbColor = PlutoColors.Yellow,
                            activeTrackColor = PlutoColors.Yellow,
                            inactiveTrackColor = PlutoColors.SurfaceHover
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.refreshIntervalLabel, color = PlutoColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 6, 12).forEach { hrs ->
                            FilterChip(
                                selected = refreshHours == hrs,
                                onClick = { refreshHours = hrs },
                                label = { Text("$hrs ${s.hoursSuffix}") },
                                colors = settingsChipColors()
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.streamModeSection, color = PlutoColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = streamMode == StreamMode.SMART_PROXY,
                            onClick = { streamMode = StreamMode.SMART_PROXY },
                            label = { Text(s.streamModeSmart) },
                            colors = settingsChipColors()
                        )
                        FilterChip(
                            selected = streamMode == StreamMode.LEGACY_MULTI_TUNER,
                            onClick = { streamMode = StreamMode.LEGACY_MULTI_TUNER },
                            label = { Text(s.streamModeLegacy) },
                            colors = settingsChipColors()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        s.autoStartServerLabel,
                        color = PlutoColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = autoStart,
                        onCheckedChange = { autoStart = it },
                        colors = switchColors()
                    )
                }
            }
        }

        // Category Filter
        if (availableCategories.isNotEmpty()) {
            item {
                SettingsCard {
                    SectionHeader(title = s.categoriesSection, subtitle = s.categoriesHint)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCategories.forEach { cat ->
                            val included = cat !in settings.excludedCategories
                            FilterChip(
                                selected = included,
                                onClick = { onToggleCategoryExcluded(cat) },
                                label = { Text(cat) },
                                colors = settingsChipColors()
                            )
                        }
                    }
                }
            }
        }

        // Save button
        item {
            Button(
                onClick = {
                    val updated = settings.copy(
                        authMode = authMode,
                        username = username.trim(),
                        password = password,
                        startChannelOffset = offsetText.toIntOrNull()?.coerceAtLeast(0) ?: 10000,
                        serverPort = portText.toIntOrNull()?.coerceIn(1024, 65535) ?: 8080,
                        tunerCount = tunerSlider.toInt().coerceIn(1, 12),
                        refreshIntervalHours = refreshHours,
                        streamMode = streamMode,
                        autoStartServer = autoStart,
                        useDemoFallback = demoFallback
                    )
                    onSaveSettings(updated)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PlutoColors.Yellow,
                    contentColor = PlutoColors.OnYellow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(s.saveAndSync, style = MaterialTheme.typography.titleMedium)
            }
        }

        // About Card
        item {
            SettingsCard {
                SectionHeader(title = s.aboutSection)
                Text(
                    s.aboutBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = PlutoColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PlutoColors.Surface)
            .border(1.dp, PlutoColors.Border, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
private fun settingsChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = PlutoColors.Background,
    labelColor = PlutoColors.TextSecondary,
    selectedContainerColor = PlutoColors.Yellow,
    selectedLabelColor = PlutoColors.OnYellow
)

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = PlutoColors.Background,
    unfocusedContainerColor = PlutoColors.Background,
    focusedBorderColor = PlutoColors.Yellow,
    unfocusedBorderColor = PlutoColors.Border,
    focusedTextColor = PlutoColors.TextPrimary,
    unfocusedTextColor = PlutoColors.TextPrimary,
    focusedLabelColor = PlutoColors.Yellow,
    unfocusedLabelColor = PlutoColors.TextSecondary
)

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = PlutoColors.OnYellow,
    checkedTrackColor = PlutoColors.Yellow,
    uncheckedThumbColor = PlutoColors.TextSecondary,
    uncheckedTrackColor = PlutoColors.SurfaceHover
)
