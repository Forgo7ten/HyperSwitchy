package com.lee.hyperswitchy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun AuthorizationPicker(access: Access, dhizukuInstalled: Boolean, onAccess: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val action = when (access) {
        Access.Missing -> R.string.install
        Access.Pending -> R.string.authorize
        Access.Denied, Access.Stopped -> R.string.open
        Access.Failed -> R.string.retry
        else -> null
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Setting(stringResource(R.string.access_method), R.drawable.ic_shield,
            stringResource(access.label), onClick = { expanded = true }) {
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Shizuku", style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.Default.ArrowDropDown, null)
                }
            }
        }
        DropdownMenu(
            expanded = expanded, onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(22.dp), modifier = Modifier.widthIn(min = 220.dp)
        ) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Shizuku")
                        Text(stringResource(action ?: access.label), style = MaterialTheme.typography.bodySmall)
                    }
                },
                trailingIcon = { Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary) },
                onClick = {
                    expanded = false
                    if (action != null) onAccess()
                }
            )
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Dhizuku")
                        Text(stringResource(if (dhizukuInstalled) R.string.reserved else R.string.missing),
                            style = MaterialTheme.typography.bodySmall)
                    }
                },
                enabled = false,
                onClick = {}
            )
        }
    }
}
