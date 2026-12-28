package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.AppSettingsState
import com.example.ui.AutoNextMode
import com.example.ui.DEFAULT_FONT_SCALE_PERCENT
import com.example.ui.MAX_AUTO_NEXT_SECONDS
import com.example.ui.MAX_FONT_SCALE_PERCENT
import com.example.ui.MIN_AUTO_NEXT_SECONDS
import com.example.ui.MIN_FONT_SCALE_PERCENT
import com.example.util.BrainwaveTrack

@Composable
fun SettingsDialog(
    settings: AppSettingsState,
    hasVietnameseVoice: Boolean,
    onToggleSoundEffects: (Boolean) -> Unit,
    onToggleVoice: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onToggleBgm: (Boolean) -> Unit,
    onSelectBgmTrack: (BrainwaveTrack) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onAutoNextModeChange: (AutoNextMode) -> Unit,
    onAutoNextSecondsChange: (Int) -> Unit,
    onIncreaseFontSize: () -> Unit,
    onDecreaseFontSize: () -> Unit,
    onResetFontSize: () -> Unit,
    onToggleTestMode: (Boolean) -> Unit,
    onRequestReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val canDecrease = settings.fontScalePercent > MIN_FONT_SCALE_PERCENT
    val canIncrease = settings.fontScalePercent < MAX_FONT_SCALE_PERCENT

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surface,
            border = BorderStroke(2.dp, colors.primary.copy(alpha = 0.45f)),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "⚙️ Cài đặt",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_button"),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }

                // 1. Dark Mode / Light Mode
                SettingSwitchRow(
                    icon = { Icon(Icons.Filled.DarkMode, contentDescription = null, tint = colors.primary) },
                    title = "Chế độ nền tối",
                    subtitle = if (settings.darkMode) "Đang bật nền tối dịu mắt" else "Đang bật nền sáng tươi vui",
                    checked = settings.darkMode,
                    onCheckedChange = onDarkModeChange,
                    testTag = "setting_dark_mode_switch",
                )

                HorizontalDivider(color = colors.outline)

                // 2. Smooth Font Size Stepper (- / +)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.FormatSize, contentDescription = null, tint = colors.primary)
                        Column {
                            Text(
                                text = "Cỡ chữ (${settings.fontScalePercent}%)",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                            )
                            Text(
                                text = "Bấm + để chữ to dần, bấm − để nhỏ lại",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalIconButton(
                            onClick = onDecreaseFontSize,
                            enabled = canDecrease,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("setting_font_minus"),
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Giảm cỡ chữ")
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .testTag("setting_font_reset")
                                .clickable { onResetFontSize() },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceVariant,
                            border = BorderStroke(1.5.dp, colors.outline),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "${settings.fontScalePercent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                )
                                if (settings.fontScalePercent != DEFAULT_FONT_SCALE_PERCENT) {
                                    Text(
                                        text = "Chạm về mặc định",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onIncreaseFontSize,
                            enabled = canIncrease,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                                disabledContainerColor = colors.outline.copy(alpha = 0.4f),
                                disabledContentColor = colors.onSurfaceVariant,
                            ),
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("setting_font_plus"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Tăng cỡ chữ")
                        }
                    }

                    // Live preview box so user watches text grow/shrink instantly
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Xem thử: 35 đọc là ba mươi lăm.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                HorizontalDivider(color = colors.outline)

                // 3. Vietnamese Voice Reading Toggle + Preview
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingSwitchRow(
                        icon = { Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = colors.primary) },
                        title = "Giọng đọc tiếng Việt",
                        subtitle = if (settings.voiceEnabled) {
                            "Đọc số chuẩn (vd: 35 → ba mươi lăm)"
                        } else {
                            "Đang tắt giọng đọc"
                        },
                        checked = settings.voiceEnabled,
                        onCheckedChange = onToggleVoice,
                        testTag = "setting_voice_switch",
                    )

                    OutlinedButton(
                        onClick = onTestVoice,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("setting_voice_test_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Nghe thử giọng đọc (35 + 14 = 49)")
                    }

                    if (!hasVietnameseVoice) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Thiết bị chưa có gói giọng Tiếng Việt (app đang tạm dùng giọng mặc định). Bố mẹ có thể tải Tiếng Việt trong Cài đặt máy → Văn bản thành giọng nói.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.outline)

                // 4. Cheerful background music for 7-year-olds (5 songs)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingSwitchRow(
                        icon = { Icon(Icons.Filled.MusicNote, contentDescription = null, tint = colors.primary) },
                        title = "Nhạc vui vẻ cho bé (5 bài)",
                        subtitle = if (settings.bgmEnabled) {
                            "Đang phát: ${settings.bgmTrack.emoji} ${settings.bgmTrack.label}"
                        } else {
                            "Đang tắt nhạc nền"
                        },
                        checked = settings.bgmEnabled,
                        onCheckedChange = onToggleBgm,
                        testTag = "setting_bgm_switch",
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrainwaveTrack.entries.forEach { track ->
                            val selected = settings.bgmEnabled && settings.bgmTrack == track
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .testTag("setting_bgm_${track.key}")
                                    .clickable { onSelectBgmTrack(track) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) colors.tertiaryContainer else colors.surfaceVariant,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.2.dp,
                                    color = if (selected) colors.tertiary else colors.outline,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(text = track.emoji, style = MaterialTheme.typography.titleLarge)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) colors.onTertiaryContainer else colors.onSurface,
                                        )
                                        Text(
                                            text = track.description,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) colors.onTertiaryContainer.copy(alpha = 0.85f) else colors.onSurfaceVariant,
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = "Đang bật",
                                            tint = colors.tertiary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.outline)

                // 5. Auto-advance to next question (Off / Custom seconds input / After speech ends)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.FastForward, contentDescription = null, tint = colors.primary)
                        Column {
                            Text(
                                text = "Tự động qua câu tiếp",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                            )
                            Text(
                                text = when (settings.autoNextMode) {
                                    AutoNextMode.OFF -> "Bé tự bấm nút Câu tiếp"
                                    AutoNextMode.AFTER_SECONDS -> "Tự qua sau ${settings.autoNextSeconds} giây"
                                    AutoNextMode.AFTER_SPEECH -> "Tự qua ngay khi giọng đọc xong"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AutoNextMode.entries.forEach { mode ->
                            val selected = settings.autoNextMode == mode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("setting_auto_mode_${mode.key}")
                                    .clickable { onAutoNextModeChange(mode) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) colors.tertiary else colors.surfaceVariant,
                                border = BorderStroke(1.5.dp, if (selected) colors.tertiary else colors.outline),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) colors.onTertiary else colors.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (settings.autoNextMode == AutoNextMode.AFTER_SECONDS) {
                        var secondsText by remember { mutableStateOf(settings.autoNextSeconds.toString()) }
                        LaunchedEffect(settings.autoNextSeconds) {
                            if (secondsText.toIntOrNull() != settings.autoNextSeconds) {
                                secondsText = settings.autoNextSeconds.toString()
                            }
                        }
                        OutlinedTextField(
                            value = secondsText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() }.take(2)
                                secondsText = filtered
                                val parsed = filtered.toIntOrNull()
                                if (parsed != null && parsed in MIN_AUTO_NEXT_SECONDS..MAX_AUTO_NEXT_SECONDS) {
                                    onAutoNextSecondsChange(parsed)
                                }
                            },
                            label = { Text("Nhập số giây ($MIN_AUTO_NEXT_SECONDS–$MAX_AUTO_NEXT_SECONDS)") },
                            suffix = { Text("giây") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setting_auto_sec_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(2, 3, 5, 10).forEach { sec ->
                                val selected = settings.autoNextSeconds == sec
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .testTag("setting_auto_sec_$sec")
                                        .clickable {
                                            secondsText = sec.toString()
                                            onAutoNextSecondsChange(sec)
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) colors.primaryContainer else colors.surfaceVariant,
                                    border = BorderStroke(1.5.dp, if (selected) colors.primary else colors.outline),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${sec}s",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    } else if (settings.autoNextMode == AutoNextMode.AFTER_SPEECH) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (settings.voiceEnabled) {
                                    "Máy sẽ đọc đầy đủ lời khen và lời giải (vd: \"Đúng rồi! Bé giỏi quá! 3 + 3 = 6\"), đọc xong sẽ tự qua câu tiếp."
                                } else {
                                    "Lưu ý: Bạn đang tắt giọng đọc, nên app sẽ tự qua câu sau ${settings.autoNextSeconds.coerceAtLeast(2)} giây."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onPrimaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.outline)

                // 6. Sound effects (chimes)
                SettingSwitchRow(
                    icon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = colors.primary) },
                    title = "Âm thanh hiệu ứng",
                    subtitle = if (settings.soundEnabled) "Chuông đúng / sai / kim cương" else "Đang tắt chuông",
                    checked = settings.soundEnabled,
                    onCheckedChange = onToggleSoundEffects,
                    testTag = "setting_sound_switch",
                )

                HorizontalDivider(color = colors.outline)

                // 7. Parent Test Mode (unlock all lessons & Supermarket)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (settings.testModeEnabled) {
                        colors.secondaryContainer
                    } else {
                        colors.surfaceVariant.copy(alpha = 0.7f)
                    },
                    border = BorderStroke(
                        width = if (settings.testModeEnabled) 2.dp else 1.2.dp,
                        color = if (settings.testModeEnabled) colors.secondary else colors.outline,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        SettingSwitchRow(
                            icon = {
                                Icon(
                                    Icons.Filled.Science,
                                    contentDescription = null,
                                    tint = if (settings.testModeEnabled) colors.secondary else colors.onSurfaceVariant,
                                )
                            },
                            title = "Chế độ Test (Bố mẹ)",
                            subtitle = if (settings.testModeEnabled) {
                                "Đang mở khóa tất cả 21 bài & Siêu Thị"
                            } else {
                                "Mở tất cả màn để test nhanh (không mất điểm thật)"
                            },
                            checked = settings.testModeEnabled,
                            onCheckedChange = onToggleTestMode,
                            testTag = "setting_test_mode_switch",
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                // 8. Reset progress button
                OutlinedButton(
                    onClick = onRequestReset,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("setting_reset_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Xóa tiến độ chơi lại", color = colors.error)
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("setting_done_button"),
                ) {
                    Text("Xong", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            icon()
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
