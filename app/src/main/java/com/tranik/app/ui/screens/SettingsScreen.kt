package com.tranik.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tranik.app.R
import com.tranik.app.ui.theme.*
import androidx.compose.ui.res.stringResource
import com.tranik.app.ui.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    onBack: () -> Unit
) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    var showAboutDialog by remember { mutableStateOf(false) }
    var showBugReportDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showFoldersDialog by remember { mutableStateOf(false) }

    // پیام نتیجه‌ی عملیات (بکاپ/بازیابی/حذف)
    LaunchedEffect(state.message, state.error) {
        val text = state.message ?: state.error
        if (text != null) {
            android.widget.Toast
                .makeText(context, text, android.widget.Toast.LENGTH_LONG)
                .show()
            vm.consumeMessage()
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(horizontal = 18.dp)
    ) {

        // Header
        item {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.content_back), tint = TextSecondary)
                }
                Text(stringResource(R.string.settings_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
            Spacer(Modifier.height(20.dp))
        }

        // Version Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = stringResource(R.string.app_icon), tint = Accent, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stringResource(R.string.app_name), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(stringResource(R.string.app_version, state.versionName), fontSize = 12.sp, color = TextHint)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        // === ظاهر ===
        item { SectionHeader(stringResource(R.string.settings_appearance)) }

        item {
            Text(stringResource(R.string.settings_theme), fontSize = 13.sp, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val themeOptions = listOf(
                    "dark" to "🌙 " + stringResource(R.string.theme_dark),
                    "light" to "☀️ " + stringResource(R.string.theme_light),
                    "system" to "🔄 " + stringResource(R.string.theme_system),
                )
                themeOptions.forEach { (key, label) ->
                    FilterChip(
                        selected = state.theme == key,
                        onClick = { vm.setTheme(key) },
                        label = { Text(label, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // === کتابخانه ===
        item { SectionHeader(stringResource(R.string.settings_library)) }

        item {
            SettingsItem(
                icon = Icons.Default.DeleteSweep,
                title = stringResource(R.string.settings_cache),
                subtitle = stringResource(R.string.settings_cache_sub, state.cacheSize),
                onClick = { vm.clearCache(context) }
            )
            Spacer(Modifier.height(4.dp))
        }

        item {
            SettingsSwitch(
                icon = Icons.Default.Sync,
                title = stringResource(R.string.settings_auto_sync),
                checked = state.autoSync,
                onCheckedChange = { vm.setAutoSync(it) }
            )
            Spacer(Modifier.height(4.dp))
        }

        item {
            SettingsSwitch(
                icon = Icons.Default.Image,
                title = stringResource(R.string.settings_download_covers),
                checked = state.downloadCovers,
                onCheckedChange = { vm.setDownloadCovers(it) }
            )
            Spacer(Modifier.height(16.dp))
        }

        // === کتابخانه ===
        item { SectionHeader(stringResource(R.string.settings_library)) }

        item {
            SettingsItem(
                icon = Icons.Default.FolderOpen,
                title = stringResource(R.string.settings_scan_folders),
                subtitle = if (state.scanFolders.isEmpty()) stringResource(R.string.settings_scan_folders_all)
                else stringResource(R.string.settings_scan_folders_count, state.scanFolders.size),
                onClick = {
                    vm.loadScanFolderOptions()
                    showFoldersDialog = true
                }
            )
            Spacer(Modifier.height(16.dp))
        }

        // === پشتیبان‌گیری ===
        item { SectionHeader(stringResource(R.string.settings_backup)) }

        item {
            SettingsItem(
                icon = Icons.Default.SaveAlt,
                title = stringResource(R.string.settings_create_backup),
                subtitle = if (state.isBusy) stringResource(R.string.tag_saving) else stringResource(R.string.settings_create_backup_sub),
                onClick = { vm.createBackup() }
            )
            Spacer(Modifier.height(4.dp))
        }

        item {
            SettingsItem(
                icon = Icons.Default.SettingsBackupRestore,
                title = stringResource(R.string.settings_restore_backup),
                subtitle = stringResource(R.string.settings_backup_count, state.backupFiles.size),
                onClick = {
                    vm.refreshBackups()
                    showBackupDialog = true
                }
            )
            Spacer(Modifier.height(16.dp))
        }

        // === درباره ===
        item { SectionHeader(stringResource(R.string.settings_about)) }

        item {
            SettingsItem(
                icon = Icons.Default.Info,
                title = stringResource(R.string.settings_about_title),
                subtitle = stringResource(R.string.settings_about_sub, state.versionName),
                onClick = { showAboutDialog = true }
            )
            Spacer(Modifier.height(4.dp))
        }

        item {
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = stringResource(R.string.settings_bug_report),
                subtitle = stringResource(R.string.settings_bug_report_sub),
                onClick = { showBugReportDialog = true }
            )
            Spacer(Modifier.height(4.dp))
        }

        item {
            SettingsItem(
                icon = Icons.Default.Star,
                title = stringResource(R.string.settings_rate),
                subtitle = stringResource(R.string.settings_rate_sub),
                onClick = { openStorePage(context) }
            )
            Spacer(Modifier.height(4.dp))
        }

        item {
            SettingsItem(
                icon = Icons.Default.Share,
                title = stringResource(R.string.settings_share),
                subtitle = stringResource(R.string.settings_share_sub),
                onClick = { shareApp(context) }
            )
        }
    }

    // ✅ About Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text(stringResource(R.string.settings_about_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.app_version, state.versionName), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.about_body))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.about_made_in), color = TextTertiary, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.about_tech), color = TextHint, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }

    // ✅ Scan Folders Dialog
    if (showFoldersDialog) {
        AlertDialog(
            onDismissRequest = { showFoldersDialog = false },
            title = { Text(stringResource(R.string.settings_scan_folders)) },
            text = {
                Column(Modifier.heightIn(max = 360.dp)) {
                    if (state.isLoadingFolders) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Accent
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.settings_loading_folders), fontSize = 13.sp, color = TextTertiary)
                        }
                    } else if (state.availableFolders.isEmpty()) {
                        Text(stringResource(R.string.settings_scan_folders_empty), color = TextTertiary, fontSize = 13.sp)
                    } else {
                        Text(
                            stringResource(R.string.settings_scan_folders_hint),
                            fontSize = 12.sp,
                            color = TextHint,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        state.availableFolders.forEach { (path, count) ->
                            val checked = path in state.scanFolders
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { vm.toggleScanFolder(path, !checked) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { vm.toggleScanFolder(path, it) },
                                    colors = CheckboxDefaults.colors(checkedColor = Accent)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        path.substringAfterLast("/"),
                                        fontSize = 13.sp,
                                        color = TextPrimary,
                                        maxLines = 1
                                    )
                                    Text(path, fontSize = 10.sp, color = TextHint, maxLines = 1)
                                }
                                Text(stringResource(R.string.track_count, count), fontSize = 11.sp, color = TextTertiary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.clearScanFolders() }) { Text(stringResource(R.string.settings_scan_folders_all)) }
            },
            dismissButton = {
                TextButton(onClick = { showFoldersDialog = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }

    // ✅ Backup Dialog
    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text(stringResource(R.string.settings_restore_backup)) },
            text = {
                Column(Modifier.heightIn(max = 320.dp)) {
                    if (state.backupFiles.isEmpty()) {
                        Text(stringResource(R.string.backup_none), color = TextTertiary, fontSize = 13.sp)
                    } else {
                        state.backupFiles.forEach { path ->
                            val name = path.substringAfterLast("/")
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        vm.restoreBackup(path)
                                        showBackupDialog = false
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Description,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name, fontSize = 13.sp, color = TextPrimary, maxLines = 1)
                                    Text(path, fontSize = 10.sp, color = TextHint, maxLines = 1)
                                }
                                IconButton(onClick = { vm.deleteBackup(path) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.delete),
                                        tint = Error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.createBackup() }) { Text(stringResource(R.string.new_backup)) }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }

    // ✅ Bug Report Dialog
    if (showBugReportDialog) {
        AlertDialog(
            onDismissRequest = { showBugReportDialog = false },
            title = { Text(stringResource(R.string.settings_bug_report)) },
            text = {
                Column {
                    Text(stringResource(R.string.bug_intro))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.bug_step), fontSize = 13.sp)
                    Text(stringResource(R.string.bug_error), fontSize = 13.sp)
                    Text(stringResource(R.string.bug_device), fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.bug_via_email), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("taranik.app@gmail.com", color = Accent, fontSize = 14.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    sendBugReportEmail(context, state.versionName)
                    showBugReportDialog = false
                }) { Text(stringResource(R.string.send_email)) }
            },
            dismissButton = {
                TextButton(onClick = { showBugReportDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

private fun openStorePage(context: Context) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.tranik.app"))
        context.startActivity(intent)
    } catch (e: Exception) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.tranik.app"))
        context.startActivity(intent)
    }
}

private fun shareApp(context: Context) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_subject))
        putExtra(Intent.EXTRA_TEXT, context.getString(R.string.share_body))
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_chooser)))
}

private fun sendBugReportEmail(context: Context, versionName: String) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:taranik.app@gmail.com")
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.bug_subject))
        putExtra(
            Intent.EXTRA_TEXT,
            context.getString(R.string.bug_body, versionName)
        )
    }
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        // اپ ایمیل نصب نیست
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, fontSize = 12.sp, color = TextHint, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun SettingsItem(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onClick() }.padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = TextSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = TextHint)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.content_more), tint = TextHint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsSwitch(icon: ImageVector, title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = title, tint = TextSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, fontSize = 14.sp, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedTrackColor = Accent))
    }
}
