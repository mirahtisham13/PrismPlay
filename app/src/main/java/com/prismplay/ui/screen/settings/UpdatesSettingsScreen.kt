package com.prismplay.ui.screen.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.prismplay.BuildConfig
import com.prismplay.data.update.UpdateChecker
import com.prismplay.ui.common.components.IosSection
import com.prismplay.ui.common.components.IosSettingsPage
import com.prismplay.ui.common.components.UpdateDialog
import kotlinx.coroutines.launch

/** Settings → Updates: current version, automatic check switch and a manual check. */
@Composable
fun UpdatesSettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var autoCheck by remember { mutableStateOf(UpdateChecker.isAutoCheckEnabled(context)) }
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Look for a newer version on GitHub") }
    var available by remember { mutableStateOf<UpdateChecker.UpdateInfo?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    IosSettingsPage(
        title = "Updates",
        onBack = onNavigateBack,
        spacing = 16.dp
    ) {
        IosSection(hasHeader = false) {
            SettingClickableCard(
                icon = Icons.Default.Info,
                title = "Current version",
                subtitle = "PrismPlay ${BuildConfig.VERSION_NAME}",
                onClick = {}
            )
            SettingToggleCard(
                icon = Icons.Default.Autorenew,
                title = "Check for updates automatically",
                subtitle = "Show a popup with the changelog when a new version is released",
                checked = autoCheck,
                onCheckedChange = {
                    autoCheck = it
                    UpdateChecker.setAutoCheckEnabled(context, it)
                }
            )
            SettingClickableCard(
                icon = Icons.Default.SystemUpdate,
                title = if (checking) "Checking…" else "Check for updates now",
                subtitle = status,
                enabled = !checking,
                onClick = {
                    checking = true
                    status = "Checking…"
                    scope.launch {
                        when (val result = UpdateChecker.check(context)) {
                            is UpdateChecker.Result.UpToDate -> {
                                available = null
                                status = "You have the latest version"
                            }
                            is UpdateChecker.Result.Available -> {
                                available = result.info
                                status = "Version ${result.info.version} is available. Tap to see what's new."
                                showDialog = true
                            }
                            is UpdateChecker.Result.Failed -> status = result.message
                        }
                        checking = false
                    }
                }
            )
            SettingClickableCard(
                icon = Icons.Default.NewReleases,
                title = "All releases",
                subtitle = "See every version and its changelog on GitHub",
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.RELEASES_URL)))
                    }
                }
            )
        }
    }

    val info = available
    if (showDialog && info != null) {
        UpdateDialog(info = info, onDismiss = { showDialog = false })
    }
}
