package com.prismplay.ui.common.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prismplay.BuildConfig
import com.prismplay.data.update.UpdateChecker

/**
 * "Update available" popup with the release's changelog. Download opens the APK link
 * (or the release page) in the browser; Skip hides this version from automatic checks.
 */
@Composable
fun UpdateDialog(
    info: UpdateChecker.UpdateInfo,
    onDismiss: () -> Unit,
    onSkip: (() -> Unit)? = null
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(26.dp),
        title = { Text("Update available") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "PrismPlay ${info.version} is available. You have ${BuildConfig.VERSION_NAME}.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ChangelogText(info.notes)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val url = info.apkUrl ?: info.pageUrl
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                onDismiss()
            }) { Text("Download", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            Row {
                if (onSkip != null) {
                    TextButton(onClick = onSkip) { Text("Skip version") }
                }
                TextButton(onClick = onDismiss) { Text("Later") }
            }
        }
    )
}

/** Shows the release notes' simple Markdown (headings and bullet lists) as plain styled text. */
@Composable
private fun ChangelogText(markdown: String) {
    markdown.lines()
        .map { it.trimEnd() }
        .filter { it.isNotBlank() && !it.startsWith("**Install:**") }
        .forEach { raw ->
            val line = raw.replace("**", "").replace("`", "")
            when {
                line.startsWith("#") -> Text(
                    line.trimStart('#', ' '),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                line.startsWith("- ") || line.startsWith("* ") -> Text(
                    "•  " + line.drop(2),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                else -> Text(line, style = MaterialTheme.typography.bodySmall)
            }
        }
}
