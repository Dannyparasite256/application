package com.example.ui.screens

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.data.entity.VpnServerProfile
import com.example.ui.theme.HighDensityBorderSubtle
import com.example.ui.theme.HighDensityError
import com.example.ui.theme.HighDensityOnPrimary
import com.example.ui.theme.HighDensityPrimary
import com.example.ui.theme.HighDensityPrimaryContainer
import com.example.ui.theme.HighDensityShieldSurface
import com.example.ui.theme.HighDensitySuccess
import com.example.ui.theme.HighDensitySuccessDark
import com.example.ui.theme.HighDensityTerminalBackground
import com.example.ui.theme.HighDensityTerminalBorder
import com.example.ui.theme.HighDensityTerminalMuted
import com.example.ui.theme.HighDensityTerminalText
import com.example.ui.theme.HighDensityWarning
import com.example.ui.theme.TextSlate300
import com.example.ui.theme.TextSlate400
import com.example.ui.theme.TextSlate500
import com.example.ui.theme.TextSlate600
import com.example.ui.theme.TextSlate800
import com.example.vpn.android.VpnManager
import com.example.vpn.android.VpnStatus

@Composable
fun DashboardScreen(
    status: VpnStatus,
    selectedServer: VpnServerProfile?,
    isEmbeddedServerRunning: Boolean,
    onConnectClick: (Context) -> Unit,
    onDisconnectClick: (Context) -> Unit,
    onToggleEmbeddedServer: () -> Unit,
    onSelectServerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // Activity launcher for Android VPN permission dialog
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onConnectClick(context)
        }
    }

    val handlePowerClick = {
        if (status.isConnected || status.state == VpnStatus.State.CONNECTING || status.state == VpnStatus.State.HANDSHAKING) {
            onDisconnectClick(context)
        } else {
            val prepareIntent = VpnManager.prepareVpn(context)
            if (prepareIntent != null) {
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                onConnectClick(context)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // High Density Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Java VPN",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextSlate800
                )
                Text(
                    text = "Private connection",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSlate500
                )
            }

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onToggleEmbeddedServer() }
                    .testTag("toggle_embedded_server_badge"),
                color = Color.Transparent,
                border = BorderStroke(1.dp, HighDensityBorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(
                                color = if (isEmbeddedServerRunning) HighDensitySuccess else TextSlate300,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isEmbeddedServerRunning) "Local on" else "Local off",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSlate600
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Connection control
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = HighDensityShieldSurface),
            border = BorderStroke(1.dp, HighDensityBorderSubtle),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Circular Connection Hero Control
                VpnConnectionHeroButton(
                    status = status,
                    onClick = handlePowerClick
                )

                Spacer(modifier = Modifier.height(20.dp))

                val stateColor = when (status.state) {
                    VpnStatus.State.CONNECTED -> HighDensitySuccessDark
                    VpnStatus.State.CONNECTING, VpnStatus.State.HANDSHAKING -> HighDensityWarning
                    VpnStatus.State.RECONNECTING, VpnStatus.State.ERROR -> HighDensityError
                    VpnStatus.State.DISCONNECTED -> TextSlate400
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(stateColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (status.state) {
                            VpnStatus.State.CONNECTED -> "Protected"
                            VpnStatus.State.CONNECTING -> "Connecting"
                            VpnStatus.State.HANDSHAKING -> "Securing"
                            VpnStatus.State.RECONNECTING -> "Reconnecting"
                            VpnStatus.State.ERROR -> "Unavailable"
                            VpnStatus.State.DISCONNECTED -> "Off"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSlate800
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = status.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSlate500
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Action Button Pill (full width, 28dp pill)
                Button(
                    onClick = handlePowerClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("action_connect_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HighDensityPrimary,
                        contentColor = HighDensityOnPrimary
                    )
                ) {
                    Text(
                        text = when (status.state) {
                            VpnStatus.State.CONNECTED -> "Disconnect"
                            VpnStatus.State.CONNECTING, VpnStatus.State.HANDSHAKING -> "Cancel"
                            else -> "Connect"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectServerClick() }
                .testTag("active_server_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, HighDensityBorderSubtle),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                        color = HighDensityPrimaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Router,
                                contentDescription = "Server Router",
                                tint = HighDensityPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = selectedServer?.name ?: "Choose a server",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSlate800
                        )
                        Text(
                            text = "${selectedServer?.host ?: "127.0.0.1"}:${selectedServer?.port ?: 51820}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSlate500,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Change server",
                    tint = TextSlate400,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        AnimatedVisibility(visible = status.isConnected) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Download Speed Card
                    HighDensityMetricCard(
                        title = "Down",
                        value = status.formattedDownloadSpeed,
                        subValue = status.formattedBytesReceived,
                        icon = Icons.Default.ArrowDownward,
                        modifier = Modifier.weight(1f)
                    )

                    HighDensityMetricCard(
                        title = "Up",
                        value = status.formattedUploadSpeed,
                        subValue = status.formattedBytesSent,
                        icon = Icons.Default.ArrowUpward,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // High Density Network Telemetry Strip
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HighDensityBorderSubtle),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        HighDensityTelemetryItem(label = "Address", value = status.virtualIp)
                        HighDensityTelemetryItem(label = "Latency", value = "${status.latencyMs} ms")
                        HighDensityTelemetryItem(label = "Time", value = status.formattedDuration)
                        HighDensityTelemetryItem(label = "MTU", value = "${status.mtu}")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // High Density Live Terminal Diagnostics Preview
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = HighDensityTerminalBackground),
            border = BorderStroke(1.dp, HighDensityTerminalBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = "Activity",
                            tint = HighDensityTerminalMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Activity",
                            style = MaterialTheme.typography.labelMedium,
                            color = HighDensityTerminalText
                        )
                    }

                    Text(
                        text = if (status.isConnected) "Live" else "Quiet",
                        style = MaterialTheme.typography.labelMedium,
                        color = HighDensityTerminalMuted
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val line1 = if (status.isConnected) {
                    "Tunnel up · ${status.virtualIp}"
                } else {
                    "Ready when you are."
                }
                val line2 = if (status.isConnected) {
                    "Sent ${status.formattedBytesSent} · Received ${status.formattedBytesReceived}"
                } else {
                    "AES-256. Keys stay on this device."
                }

                Text(
                    text = line1,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = HighDensityTerminalText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = line2,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = HighDensityTerminalMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Security Protocol Specifications Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, HighDensityBorderSubtle),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Protection",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSlate400
                )
                Spacer(modifier = Modifier.height(10.dp))
                HighDensitySecuritySpecRow(icon = Icons.Default.Security, label = "Cipher", value = "AES-256-GCM")
                HighDensitySecuritySpecRow(icon = Icons.Default.VpnKey, label = "Keys", value = "Ephemeral ECDH")
                HighDensitySecuritySpecRow(icon = Icons.Default.Lock, label = "Replay", value = "128-packet window")
                HighDensitySecuritySpecRow(icon = Icons.Default.Dns, label = "Tunnel", value = "IPv4 in UDP")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
fun VpnConnectionHeroButton(
    status: VpnStatus,
    onClick: () -> Unit
) {
    val activeColor by animateColorAsState(
        targetValue = when (status.state) {
            VpnStatus.State.CONNECTED -> HighDensitySuccess
            VpnStatus.State.CONNECTING, VpnStatus.State.HANDSHAKING -> HighDensityWarning
            VpnStatus.State.RECONNECTING, VpnStatus.State.ERROR -> HighDensityError
            VpnStatus.State.DISCONNECTED -> HighDensityPrimary
        },
        label = "heroBtnColor"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(148.dp)
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(CircleShape)
                .border(1.dp, HighDensityBorderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .clickable { onClick() }
                    .testTag("vpn_power_button"),
                color = HighDensityPrimaryContainer,
                border = BorderStroke(1.dp, activeColor.copy(alpha = 0.45f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (status.state == VpnStatus.State.CONNECTING || status.state == VpnStatus.State.HANDSHAKING) {
                        CircularProgressIndicator(
                            color = activeColor,
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 1.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (status.isConnected) Icons.Default.Shield else Icons.Default.PowerSettingsNew,
                            contentDescription = "Toggle VPN",
                            tint = activeColor,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HighDensityMetricCard(
    title: String,
    value: String,
    subValue: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HighDensityBorderSubtle),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSlate400
                )
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = TextSlate400,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = TextSlate800,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.bodySmall,
                color = TextSlate500
            )
        }
    }
}

@Composable
fun HighDensityTelemetryItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSlate400
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = TextSlate800,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun HighDensitySecuritySpecRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = TextSlate400,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSlate500,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = TextSlate800
        )
    }
}
