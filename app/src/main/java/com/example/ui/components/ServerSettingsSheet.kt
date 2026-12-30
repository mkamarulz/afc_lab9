package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.AppSettings
import com.example.ui.theme.LocalTransitStatusColors
import com.example.ui.theme.MonoStyles

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerSettingsSheet(
    currentUrl: String,
    onSaveUrl: (String) -> Unit,
    onSyncNow: () -> Unit,
    onClearLocal: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var urlText by remember(currentUrl) { mutableStateOf(currentUrl) }
    var showConfirmClear by remember { mutableStateOf(false) }
    val statusColors = LocalTransitStatusColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = statusColors.pending
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Central Server Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close settings")
                }
            }

            OutlinedTextField(
                value = urlText,
                onValueChange = { urlText = it },
                singleLine = true,
                label = { Text("Flask server base URL") },
                placeholder = { Text("http://10.0.2.2:5000/") },
                textStyle = MonoStyles.dataText.copy(color = MaterialTheme.colorScheme.onSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("server_url_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = urlText.contains("10.0.2.2"),
                    onClick = { urlText = AppSettings.DEFAULT_SERVER_URL },
                    leadingIcon = {
                        Icon(Icons.Rounded.PhoneAndroid, contentDescription = null)
                    },
                    label = { Text("Emulator 10.0.2.2") }
                )
                FilterChip(
                    selected = urlText.contains("192.168."),
                    onClick = { urlText = "http://192.168.1.100:5000/" },
                    label = { Text("LAN Example") }
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = if (BuildConfig.DEBUG) {
                            "DEBUG build: cleartext HTTP enabled for local teaching server."
                        } else {
                            "RELEASE build: cleartext HTTP is blocked (HTTPS required)."
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (BuildConfig.DEBUG) statusColors.pending else statusColors.synced
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Android Emulator uses 10.0.2.2 to reach localhost on your computer. A real phone must use your computer's Wi-Fi IP (e.g. 192.168.x.x:5000).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onSyncNow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sync now")
                }
                Button(
                    onClick = { onSaveUrl(urlText) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_server_url_button")
                ) {
                    Text("Save URL")
                }
            }

            HorizontalDivider()

            TextButton(
                onClick = { showConfirmClear = true },
                modifier = Modifier.align(Alignment.Start)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = statusColors.alert
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear local Room records", color = statusColors.alert)
            }
        }
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text("Clear local records?") },
            text = {
                Text("This removes all queued and synced transactions from this device's Room database only. Server records stay intact, so Compare will flag them as missing locally.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmClear = false
                        onClearLocal()
                    }
                ) {
                    Text("Clear local")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
