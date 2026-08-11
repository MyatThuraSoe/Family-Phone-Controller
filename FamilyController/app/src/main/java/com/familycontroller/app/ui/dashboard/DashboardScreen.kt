package com.familycontroller.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.familycontroller.app.data.model.FamilyDevice
import com.familycontroller.app.ui.theme.OnlineGreen
import com.familycontroller.app.ui.theme.OfflineRed
import com.familycontroller.app.ui.theme.ConnectingOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen() {
    var devices by remember { mutableStateOf<List<FamilyDevice>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    
    // TODO: Connect to DeviceRepository to load actual devices
    // This is a placeholder UI for Phase 1
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Family Devices") },
                actions = {
                    IconButton(onClick = { /* TODO: Add device */ }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Device")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            if (devices.isEmpty()) {
                EmptyDeviceList(
                    onSearchClick = {
                        isSearching = true
                        // TODO: Start discovery
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(devices) { device ->
                        DeviceCard(
                            device = device,
                            onClick = { /* TODO: Navigate to device control screen */ }
                        )
                    }
                }
            }
            
            if (isSearching) {
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Searching for devices...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun EmptyDeviceList(onSearchClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Devices,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No paired devices",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tap the + button to discover and pair a family device",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onSearchClick) {
                Text("Search for Devices")
            }
        }
    }
}

@Composable
fun DeviceCard(device: FamilyDevice, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = device.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(getStatusColor(device.connectionState))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = getConnectionText(device.connectionState),
                                style = MaterialTheme.typography.bodySmall,
                                color = getStatusColor(device.connectionState)
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusItem(
                    icon = Icons.Default.BatteryChargingFull,
                    value = if (device.batteryLevel >= 0) "${device.batteryLevel}%" else "--",
                    label = "Battery"
                )
                StatusItem(
                    icon = Icons.Default.Wifi,
                    value = if (device.wifiConnected) "Connected" else "Offline",
                    label = "Wi-Fi"
                )
                StatusItem(
                    icon = Icons.Default.VolumeUp,
                    value = if (device.mediaVolume >= 0) "${device.mediaVolume}%" else "--",
                    label = "Volume"
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = "Last seen: ${device.getLastSeenText()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Control")
            }
        }
    }
}

@Composable
fun StatusItem(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun getStatusColor(state: FamilyDevice.ConnectionState): Color {
    return when (state) {
        FamilyDevice.ConnectionState.ONLINE -> OnlineGreen
        FamilyDevice.ConnectionState.OFFLINE -> OfflineRed
        FamilyDevice.ConnectionState.CONNECTING -> ConnectingOrange
    }
}

@Composable
private fun getConnectionText(state: FamilyDevice.ConnectionState): String {
    return when (state) {
        FamilyDevice.ConnectionState.ONLINE -> "Online"
        FamilyDevice.ConnectionState.OFFLINE -> "Offline"
        FamilyDevice.ConnectionState.CONNECTING -> "Connecting"
    }
}
