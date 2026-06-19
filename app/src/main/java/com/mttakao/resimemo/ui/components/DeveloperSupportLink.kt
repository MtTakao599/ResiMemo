package com.mttakao.resimemo.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable

const val DEVELOPER_SUPPORT_URL = "https://mttakao599.github.io/SnapSwift-site/#support"

fun openDeveloperSupportPage(context: android.content.Context): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DEVELOPER_SUPPORT_URL))
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

@Composable
fun DeveloperSupportLink(
    modifier: Modifier = Modifier,
    onOpenFailure: () -> Unit = {}
) {
    val context = LocalContext.current
    Text(
        text = "💙 開発支援",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        modifier = modifier.clickable {
            if (!openDeveloperSupportPage(context)) {
                onOpenFailure()
            }
        }
    )
}
