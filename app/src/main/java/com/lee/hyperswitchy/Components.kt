package com.lee.hyperswitchy

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun Glyph(icon: Int, modifier: Modifier = Modifier) {
    Icon(painterResource(icon), contentDescription = null, modifier = modifier)
}

@Composable
fun AppIcon(app: Assistant?) {
    if (app?.icon != null) {
        Image(app.icon.asImageBitmap(), null, Modifier.size(40.dp))
    } else {
        BadgeIcon(R.drawable.ic_assistant)
    }
}

@Composable
fun BadgeIcon(icon: Int) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.size(40.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Glyph(icon, Modifier.size(22.dp))
        }
    }
}

@Composable
fun Group(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Text(stringResource(title), style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 14.dp, top = 20.dp, bottom = 9.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)),
        verticalArrangement = Arrangement.spacedBy(3.dp), content = content)
}

@Composable
fun Setting(
    title: String,
    icon: Int,
    detail: String? = null,
    app: Assistant? = null,
    providerIcon: Bitmap? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: @Composable (() -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            when {
                providerIcon != null -> Image(providerIcon.asImageBitmap(), null, Modifier.size(40.dp))
                app != null -> AppIcon(app)
                else -> BadgeIcon(icon)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (!detail.isNullOrBlank()) {
                    Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (trailing != null) trailing()
            else if (onClick != null) Glyph(R.drawable.ic_chevron, Modifier.size(18.dp))
        }
    }
    val color = MaterialTheme.colorScheme.surfaceContainerLow
    val shape = RoundedCornerShape(5.dp)
    if (onClick == null) Surface(shape = shape, color = color, content = content)
    else Surface(onClick = onClick, enabled = enabled, shape = shape, color = color, content = content)
}

@Composable
fun Notice(title: String, message: String, action: String, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(top = 12.dp), shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(message, Modifier.padding(top = 6.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onClick) { Text(action) }
        }
    }
}

@Composable
fun AccessNotice(access: Access, onAccess: () -> Unit) {
    val hint = when (access) {
        Access.Stopped -> R.string.start_hint
        Access.Denied -> R.string.denied_hint
        else -> R.string.access_hint
    }
    val action = when (access) {
        Access.Missing -> R.string.install
        Access.Pending -> R.string.authorize
        Access.Stopped, Access.Denied -> R.string.open
        else -> R.string.retry
    }
    Notice("Shizuku · " + stringResource(access.label), stringResource(hint), stringResource(action), onAccess)
}

@Composable
fun powerLabel(value: String) = when (value) {
    FOLLOW -> stringResource(R.string.follow)
    XIAOAI -> stringResource(R.string.xiaomi)
    MENU -> stringResource(R.string.menu)
    "null" -> stringResource(R.string.none_action)
    else -> value
}

@Composable
fun DeviceState.labelFor(id: String) = candidates.find { it.id == id }?.name
    ?: id.ifEmpty { stringResource(R.string.no_assistant) }
