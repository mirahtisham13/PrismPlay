package com.prismplay.ui.screen.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismplay.BuildConfig
import com.prismplay.R
import com.prismplay.ui.common.components.IosSettingsLazyPage
import com.prismplay.ui.screen.SettingsGroupCard
import com.prismplay.ui.screen.SettingsItemRow
import com.prismplay.ui.screen.settingsSection
import com.prismplay.ui.theme.IosBlue
import com.prismplay.ui.theme.IosGray
import com.prismplay.ui.theme.IosGreen
import com.prismplay.ui.theme.IosRed

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showPrivacyDialog by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy") },
            text = {
                Text(
                    text = "PrismPlay is a free, open-source video player. It does not collect, store or share any personal data or usage statistics, and your videos, history and settings never leave your device. The only network request it makes is to GitHub, to check whether a newer version of PrismPlay has been released. You can turn this off in Settings → Updates.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            },
            shape = RoundedCornerShape(22.dp),
            containerColor = if (dark) Color(0xFF1C1C1E) else Color.White
        )
    }

    IosSettingsLazyPage(title = "About", onBack = onBack, spacing = 0.dp) {
        item { AboutHeaderCard() }

        settingsSection("Community & Support") {
            item {
                SettingsGroupCard {
                    SettingsItemRow(
                        icon = Icons.Default.Code,
                        iconColor = IosGray,
                        title = "GitHub Repository",
                        subtitle = "Browse the source code and contribute",
                        onClick = { openUrl(context, "https://github.com/mirahtisham13/PrismPlay") }
                    )
                    AboutDivider()
                    SettingsItemRow(
                        icon = Icons.Default.Update,
                        iconColor = IosBlue,
                        title = "Latest Release",
                        subtitle = "Release notes and downloads",
                        onClick = { openUrl(context, "https://github.com/mirahtisham13/PrismPlay/releases") }
                    )
                    AboutDivider()
                    SettingsItemRow(
                        icon = Icons.Default.BugReport,
                        iconColor = IosRed,
                        title = "Report an Issue",
                        subtitle = "Found a bug? Let us know",
                        onClick = { openUrl(context, "https://github.com/mirahtisham13/PrismPlay/issues") }
                    )
                    AboutDivider()
                    SettingsItemRow(
                        icon = Icons.Default.PrivacyTip,
                        iconColor = IosGreen,
                        title = "Privacy Policy",
                        subtitle = "No data collected; only checks GitHub for updates",
                        onClick = { showPrivacyDialog = true }
                    )
                }
            }
        }

        settingsSection("Device") {
            item {
                SettingsGroupCard {
                    InfoRow("Model", Build.MODEL)
                    AboutDivider(inset = 14.dp)
                    InfoRow("Brand", Build.BRAND.replaceFirstChar { it.uppercase() })
                    AboutDivider(inset = 14.dp)
                    InfoRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    AboutDivider(inset = 14.dp)
                    InfoRow("CPU", Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown")
                }
            }
        }
    }
}

/** App icon, name and version on a plain card, like the top of iOS "About". */
@Composable
private fun AboutHeaderCard() {
    SettingsGroupCard(modifier = Modifier.padding(top = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val drawable = androidx.core.content.ContextCompat.getDrawable(LocalContext.current, R.mipmap.ic_launcher)
            if (drawable != null) {
                val bitmap = remember(drawable) {
                    val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 192
                    val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 192
                    val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bmp)
                    drawable.setBounds(0, 0, w, h)
                    drawable.draw(canvas)
                    bmp.asImageBitmap()
                }
                Image(
                    bitmap = bitmap,
                    contentDescription = "App icon",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(17.dp))
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "A fast video player powered by MPV.",
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AboutDivider(inset: Dp = 58.dp) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    HorizontalDivider(
        modifier = Modifier.padding(start = inset),
        thickness = 0.5.dp,
        color = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(text = value, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
