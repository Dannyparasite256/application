package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.VpnServerProfile
import com.example.ui.theme.HighDensityBorderSubtle
import com.example.ui.theme.HighDensityError
import com.example.ui.theme.HighDensityPrimary
import com.example.ui.theme.HighDensityPrimaryContainer
import com.example.ui.theme.HighDensitySuccess
import com.example.ui.theme.HighDensitySuccessDark
import com.example.ui.theme.HighDensitySuccessLight
import com.example.ui.theme.TextSlate400
import com.example.ui.theme.TextSlate500
import com.example.ui.theme.TextSlate600
import com.example.ui.theme.TextSlate800

@Composable
fun ServersScreen(
    servers: List<VpnServerProfile>,
    selectedServer: VpnServerProfile?,
    isEmbeddedServerRunning: Boolean,
    embeddedServerClients: List<String>,
    onSelectServer: (VpnServerProfile) -> Unit,
    onSaveServer: (VpnServerProfile) -> Unit,
    onDeleteServer: (VpnServerProfile) -> Unit,
    onToggleEmbeddedServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddEditDialog by remember { mutableStateOf(false) }
    var serverToEdit by remember { mutableStateOf<VpnServerProfile?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Text(
                    text = "VPN SERVERS & NODES",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = HighDensityPrimary,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Select remote servers or host a Java VPN Server locally on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSlate500
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Embedded Local Server Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isEmbeddedServerRunning) HighDensitySuccessLight else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isEmbeddedServerRunning) HighDensitySuccess else HighDensityBorderSubtle
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = if (isEmbeddedServerRunning) HighDensitySuccess.copy(alpha = 0.2f) else HighDensityPrimaryContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Router,
                                            contentDescription = "Embedded Server",
                                            tint = if (isEmbeddedServerRunning) HighDensitySuccessDark else HighDensityPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Embedded Java VPN Server",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextSlate800
                                    )
                                    Text(
                                        text = "Port 51820 • UDP • Gateway 10.8.0.1",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSlate500,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Button(
                                onClick = onToggleEmbeddedServer,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isEmbeddedServerRunning) HighDensityError else HighDensitySuccessDark,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.testTag("toggle_embedded_server_btn")
                            ) {
                                Icon(
                                    imageVector = if (isEmbeddedServerRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isEmbeddedServerRunning) "STOP" else "START",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        // Connected Clients Accordion
                        AnimatedVisibility(visible = isEmbeddedServerRunning) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                Text(
                                    text = "CONNECTED CLIENTS (${embeddedServerClients.size}):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HighDensitySuccessDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                                if (embeddedServerClients.isEmpty()) {
                                    Text(
                                        text = "No active clients connected yet. Connect using 127.0.0.1!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSlate500,
                                        fontSize = 11.sp
                                    )
                                } else {
                                    embeddedServerClients.forEach { clientInfo ->
                                        Text(
                                            text = "• $clientInfo",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = TextSlate800
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "SAVED SERVER PROFILES (${servers.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextSlate400,
                    fontSize = 11.sp
                )
            }

            // Server Profile Cards
            items(servers, key = { it.id }) { server ->
                val isSelected = selectedServer?.id == server.id

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectServer(server) }
                        .testTag("server_card_${server.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) HighDensityPrimaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) HighDensityPrimary else HighDensityBorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = if (isSelected) HighDensityPrimary else HighDensityPrimaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Default.Check else Icons.Default.Public,
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else HighDensityPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = server.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextSlate800
                                    )
                                    if (server.isDefault) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = HighDensityPrimaryContainer,
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "DEFAULT",
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                color = HighDensityPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "${server.host}:${server.port} • MTU ${server.mtu} • DNS ${server.dns}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSlate500,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Row {
                            IconButton(
                                onClick = {
                                    serverToEdit = server
                                    showAddEditDialog = true
                                },
                                modifier = Modifier.testTag("edit_server_${server.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Server",
                                    tint = TextSlate500,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            if (!server.isDefault && servers.size > 1) {
                                IconButton(
                                    onClick = { onDeleteServer(server) },
                                    modifier = Modifier.testTag("delete_server_${server.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Server",
                                        tint = HighDensityError.copy(alpha = 0.8f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }

        // Floating Action Button to Add Server
        FloatingActionButton(
            onClick = {
                serverToEdit = null
                showAddEditDialog = true
            },
            containerColor = HighDensityPrimary,
            contentColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_server_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add VPN Server")
        }
    }

    // Add / Edit Server Dialog
    if (showAddEditDialog) {
        AddEditServerDialog(
            initialServer = serverToEdit,
            onDismiss = { showAddEditDialog = false },
            onSave = { saved ->
                onSaveServer(saved)
                showAddEditDialog = false
            }
        )
    }
}

@Composable
fun AddEditServerDialog(
    initialServer: VpnServerProfile?,
    onDismiss: () -> Unit,
    onSave: (VpnServerProfile) -> Unit
) {
    var name by remember { mutableStateOf(initialServer?.name ?: "") }
    var host by remember { mutableStateOf(initialServer?.host ?: "") }
    var port by remember { mutableStateOf(initialServer?.port?.toString() ?: "51820") }
    var pskSecret by remember { mutableStateOf(initialServer?.pskSecret ?: "JavaVpnSecurePskSecretKey2026") }
    var dns by remember { mutableStateOf(initialServer?.dns ?: "1.1.1.1") }
    var mtu by remember { mutableStateOf(initialServer?.mtu?.toString() ?: "1420") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialServer == null) "Add VPN Server" else "Edit Server Profile",
                fontWeight = FontWeight.Bold,
                color = HighDensityPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Server Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_server_name")
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Host / IP Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_server_host")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_server_port")
                    )
                    OutlinedTextField(
                        value = mtu,
                        onValueChange = { mtu = it },
                        label = { Text("MTU") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_server_mtu")
                    )
                }
                OutlinedTextField(
                    value = dns,
                    onValueChange = { dns = it },
                    label = { Text("DNS Server") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_server_dns")
                )
                OutlinedTextField(
                    value = pskSecret,
                    onValueChange = { pskSecret = it },
                    label = { Text("Pre-Shared Key (PSK)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_server_psk")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && host.isNotBlank()) {
                        val profile = initialServer?.copy(
                            name = name.trim(),
                            host = host.trim(),
                            port = port.toIntOrNull() ?: 51820,
                            pskSecret = pskSecret.trim(),
                            dns = dns.trim(),
                            mtu = mtu.toIntOrNull() ?: 1420
                        ) ?: VpnServerProfile(
                            name = name.trim(),
                            host = host.trim(),
                            port = port.toIntOrNull() ?: 51820,
                            pskSecret = pskSecret.trim(),
                            dns = dns.trim(),
                            mtu = mtu.toIntOrNull() ?: 1420
                        )
                        onSave(profile)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = HighDensityPrimary, contentColor = Color.White),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("save_server_btn")
            ) {
                Text("SAVE", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TextSlate600)
            }
        }
    )
}
