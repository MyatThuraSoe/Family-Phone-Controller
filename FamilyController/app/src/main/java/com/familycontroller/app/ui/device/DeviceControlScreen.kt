package com.familycontroller.app.ui.device

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.familycontroller.app.data.model.FamilyDevice

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceControlScreen(
    device: FamilyDevice,
    onVolumeChange: (Int) -> Unit,
    onMuteToggle: () -> Unit,
    onLockScreen: () -> Unit,
    onFindPhone: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSleepMode: () -> Unit,
    onBack: () -> Unit
) {
    var showVolumeSlider by remember { mutableStateOf(false) }
    var volumeValue by remember { mutableStateOf(device.mediaVolume.toFloat()) }
    var showMessageDialog by remember { mutableStateOf(false) }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(device.displayName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier.padding(end = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .let {
                                        if (device.online) it.background(MaterialTheme.colorScheme.primary)
                                        else it.background(MaterialTheme.colorScheme.error)
                                    }
                            ) {}
                            Text(
                                text = if (device.online) "Online" else "Offline",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Status Overview Card
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Device Status",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    
                    StatusRow(
                        icon = Icons.Default.BatteryChargingFull,
                        label = "Battery",
                        value = "${device.batteryLevel}%",
                        secondaryValue = if (device.isCharging) "Charging" else null
                    )
                    
                    StatusRow(
                        icon = Icons.Default.Wifi,
                        label = "Wi-Fi",
                        value = if (device.wifiConnected) "Connected" else "Disconnected",
                        secondaryValue = device.wifiSignalStrength
                    )
                    
                    StatusRow(
                        icon = Icons.Default.ScreenShare,
                        label = "Screen",
                        value = if (device.screenOn) "On" else "Off"
                    )
                    
                    StatusRow(
                        icon = Icons.Default.VolumeUp,
                        label = "Media Volume",
                        value = "${device.mediaVolume}%"
                    )
                    
                    StatusRow(
                        icon = Icons.Default.Storage,
                        label = "Storage",
                        value = "${formatBytes(device.usedStorage)} / ${formatBytes(device.totalStorage)}",
                        secondaryValue = "${device.getStoragePercentage()}% used"
                    )
                }
            }
            
            // Volume Control Card
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Volume Control",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    
                    Slider(
                        value = volumeValue,
                        onValueChange = { 
                            volumeValue = it
                            onVolumeChange(it.toInt())
                        },
                        valueRange = 0f..100f,
                        steps = 99,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        OutlinedButton(onClick = { 
                            val newValue = (volumeValue - 10).coerceAtLeast(0f)
                            volumeValue = newValue
                            onVolumeChange(newValue.toInt())
                        }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("-")
                        }
                        
                        Button(onClick = onMuteToggle) {
                            Icon(Icons.Default.VolumeOff, contentDescription = "Mute")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("MUTE")
                        }
                        
                        OutlinedButton(onClick = { 
                            val newValue = (volumeValue + 10).coerceAtMost(100f)
                            volumeValue = newValue
                            onVolumeChange(newValue.toInt())
                        }) {
                            Text("+")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.Add, contentDescription = "Increase")
                        }
                    }
                }
            }
            
            // Actions Card
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Actions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onLockScreen,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Lock Screen")
                        }
                        
                        Button(
                            onClick = onFindPhone,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find Phone")
                        }
                    }
                    
                    Button(
                        onClick = { showMessageDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Message, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Message")
                    }
                    
                    Button(
                        onClick = onSleepMode,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Icon(Icons.Default.Bedtime, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("🌙 Sleep Mode")
                    }
                }
            }
            
            // Device Info
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Device Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    
                    Text(
                        text = "Model: ${device.deviceModel ?: "Unknown"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    
                    Text(
                        text = "IP: ${device.ipAddress ?: "Unknown"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    
                    Text(
                        text = "Last seen: ${device.getLastSeenText()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
    
    // Message Dialog
    if (showMessageDialog) {
        var message by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMessageDialog = false },
            title = { Text("Send Message") },
            text = {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (message.isNotBlank()) {
                            onSendMessage(message)
                            showMessageDialog = false
                        }
                    },
                    enabled = message.isNotBlank()
                ) {
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMessageDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatusRow(
    icon: ImageVector,
    label: String,
    value: String,
    secondaryValue: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        Column(
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            secondaryValue?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
        else -> "${bytes / (1024 * 1024 * 1024)} GB"
    }
}
