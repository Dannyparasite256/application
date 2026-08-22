package com.example.ui.screens

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.VpnServerProfile
import com.example.ui.theme.HighDensityBorderSubtle
import com.example.ui.theme.HighDensityError
import com.example.ui.theme.HighDensityInfo
import com.example.ui.theme.HighDensityPrimary
import com.example.ui.theme.HighDensityPrimaryContainer
import com.example.ui.theme.HighDensityPrimaryPressed
import com.example.ui.theme.HighDensityShieldSurface
import com.example.ui.theme.HighDensitySuccess
import com.example.ui.theme.HighDensitySuccessDark
import com.example.ui.theme.HighDensitySuccessLight
import com.example.ui.theme.HighDensityTerminalBackground
import com.example.ui.theme.HighDensityTerminalBorder
import com.example.ui.theme.HighDensityTerminalMuted
import com.example.ui.theme.HighDensityTerminalText
import com.example.ui.theme.HighDensityWarning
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
            .padding(16.dp),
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
                    text = "Java VPN Core",
                    style = MaterialTheme.typography.titleLarge,
                    color = HighDensityPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "NIO ASYNC • AES-256-GCM • ECDH",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSlate400,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    fontSize = 10.sp
                )
            }

            // Local Server Quick Switch Pill
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onToggleEmbeddedServer() }
                    .testTag("toggle_embedded_server_badge"),
                color = if (isEmbeddedServerRunning) HighDensitySuccessLight else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (isEmbeddedServerRunning) HighDensitySuccess else HighDensityBorderSubtle
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                color = if (isEmbeddedServerRunning) HighDensitySuccess else TextSlate400,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isEmbeddedServerRunning) "Local Node: ON" else "Local Node: OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isEmbeddedServerRunning) HighDensitySuccessDark else TextSlate600,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // High Density Main Shield Hero Card (rounded 28.dp)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = HighDensityShieldSurface),
            border = BorderStroke(1.dp, HighDensityBorderSubtle)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Circular Connection Hero Control
                VpnConnectionHeroButton(
                    status = status,
                    onClick = handlePowerClick
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Connection State Badge & Title
                val stateColor = when (status.state) {
                    VpnStatus.State.CONNECTED -> HighDensitySuccessDark
                    VpnStatus.State.CONNECTING, VpnStatus.State.HANDSHAKING -> HighDensityWarning
                    VpnStatus.State.RECONNECTING, VpnStatus.State.ERROR -> HighDensityError
                    VpnStatus.State.DISCONNECTED -> TextSlate800
                }

                Surface(
                    color = when (status.state) {
                        VpnStatus.State.CONNECTED -> HighDensitySuccessLight
                        VpnStatus.State.CONNECTING, VpnStatus.State.HANDSHAKING -> Color(0xFFFEF3C7)
                        VpnStatus.State.RECONNECTING, VpnStatus.State.ERROR -> Color(0xFFFEE2E2)
                        VpnStatus.State.DISCONNECTED -> HighDensityPrimaryContainer.copy(alpha = 0.5f)
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = when (status.state) {
                            VpnStatus.State.CONNECTED -> "SECURE TUNNEL ACTIVE"
                            VpnStatus.State.CONNECTING -> "OPENING UDP NIO SOCKET..."
                            VpnStatus.State.HANDSHAKING -> "NEGOTIATING ECDH SHARED KEY..."
                            VpnStatus.State.RECONNECTING -> "AUTO-RECONNECTING..."
                            VpnStatus.State.ERROR -> "CONNECTION FAILED"
                            VpnStatus.State.DISCONNECTED -> "DISCONNECTED"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = stateColor,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = status.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSlate500,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Action Button Pill (full width, 28dp pill)
                Button(
                    onClick = handlePowerClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("action_connect_button"),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when (status.state) {
                            VpnStatus.State.CONNECTED -> HighDensityError
                            VpnStatus.State.CONNECTING, VpnStatus.State.HANDSHAKING -> HighDensityWarning
                            else -> HighDensityPrimary
                        },
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (status.isConnected) Icons.Default.PowerSettingsNew else Icons.Default.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (status.state) {
                            VpnStatus.State.CONNECTED -> "DISCONNECT"
                            VpnStatus.State.CONNECTING, VpnStatus.State.HANDSHAKING -> "CANCELING..."
                            else -> "CONNECT TO VPN"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // High Density Active Server Card (White Card with subtle border)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectServerClick() }
                .testTag("active_server_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, HighDensityBorderSubtle)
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
                            text = selectedServer?.name ?: "Select a Server",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextSlate800
                        )
                        Text(
                            text = "${selectedServer?.host ?: "127.0.0.1"}:${selectedServer?.port ?: 51820} • MTU ${selectedServer?.mtu ?: 1420}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSlate500,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "CHANGE",
                        style = MaterialTheme.typography.labelSmall,
                        color = HighDensityPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Change Server",
                        tint = HighDensityPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // High Density Real-Time Metrics (When Connected)
        AnimatedVisibility(visible = status.isConnected) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Download Speed Card
                    HighDensityMetricCard(
                        title = "DOWNLOAD",
                        value = status.formattedDownloadSpeed,
                        subValue = "Total: ${status.formattedBytesReceived}",
                        icon = Icons.Default.ArrowDownward,
                        tint = HighDensitySuccessDark,
                        modifier = Modifier.weight(1f)
                    )

                    // Upload Speed Card
                    HighDensityMetricCard(
                        title = "UPLOAD",
                        value = status.formattedUploadSpeed,
                        subValue = "Total: ${status.formattedBytesSent}",
                        icon = Icons.Default.ArrowUpward,
                        tint = HighDensityInfo,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // High Density Network Telemetry Strip
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, HighDensityBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        HighDensityTelemetryItem(label = "VIRTUAL IP", value = status.virtualIp)
                        HighDensityTelemetryItem(label = "PING", value = "${status.latencyMs} ms")
                        HighDensityTelemetryItem(label = "UPTIME", value = status.formattedDuration)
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
            border = BorderStroke(1.dp, HighDensityTerminalBorder)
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
                            contentDescription = "Diagnostics Terminal",
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LIVE DIAGNOSTICS STREAM",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4ADE80),
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                    }

                    Text(
                        text = if (status.isConnected) "STREAMING" else "IDLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (status.isConnected) Color(0xFF4ADE80) else HighDensityTerminalMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val line1 = if (status.isConnected) {
                    "[NIO-TUN] Interface tun0 UP • Virtual IP: ${status.virtualIp} • Cipher: AES-GCM"
                } else {
                    "[SYSTEM] Java NIO VPN Engine Initialized • Ready to tunnel"
                }
                val line2 = if (status.isConnected) {
                    "[METRICS] TX: ${status.formattedBytesSent} | RX: ${status.formattedBytesReceived} | Latency: ${status.latencyMs}ms"
                } else {
                    "[CRYPTO] Curve secp256r1 ECDH KeyExchange ready • Replay window: 128"
                }

                Text(
                    text = line1,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = HighDensityTerminalText,
                    fontSize = 10.5.sp
                )
                Text(
                    text = line2,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = HighDensityTerminalMuted,
                    fontSize = 10.5.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Security Protocol Specifications Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, HighDensityBorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "SECURITY PROTOCOL SPECIFICATION",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = HighDensityPrimary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                HighDensitySecuritySpecRow(icon = Icons.Default.Security, label = "Cipher", value = "AES-256-GCM (128-bit Tag)")
                HighDensitySecuritySpecRow(icon = Icons.Default.VpnKey, label = "Key Exchange", value = "ECDH Ephemeral (secp256r1)")
                HighDensitySecuritySpecRow(icon = Icons.Default.Lock, label = "Replay Shield", value = "128-Packet Sliding Window")
                HighDensitySecuritySpecRow(icon = Icons.Default.Dns, label = "Encapsulation", value = "IPv4 in UDP (1420 MTU)")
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
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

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
        modifier = Modifier.size(160.dp)
    ) {
        // Glowing animated pulse halo when connecting or connected
        if (status.isConnected || status.state == VpnStatus.State.CONNECTING || status.state == VpnStatus.State.HANDSHAKING) {
            Box(
                modifier = Modifier
                    .size(150.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                activeColor.copy(alpha = 0.25f),
                                activeColor.copy(alpha = 0.05f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Outer Ring
        Box(
            modifier = Modifier
                .size(136.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, activeColor.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Main Center Button
            Surface(
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .clickable { onClick() }
                    .testTag("vpn_power_button"),
                color = if (status.isConnected) HighDensitySuccessLight else HighDensityPrimaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(2.dp, activeColor)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (status.state == VpnStatus.State.CONNECTING || status.state == VpnStatus.State.HANDSHAKING) {
                        CircularProgressIndicator(
                            color = activeColor,
                            modifier = Modifier.size(48.dp),
                            strokeWidth = 3.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (status.isConnected) Icons.Default.Shield else Icons.Default.PowerSettingsNew,
                            contentDescription = "Toggle VPN",
                            tint = activeColor,
                            modifier = Modifier.size(48.dp)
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
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, HighDensityBorderSubtle)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSlate400,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp
                )
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tint,
                fontFamily = FontFamily.Monospace,
                fontSize = 15.sp
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.bodySmall,
                color = TextSlate500,
                fontSize = 10.5.sp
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
            color = TextSlate400,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = TextSlate800,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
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
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = HighDensityPrimary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSlate600,
            modifier = Modifier.weight(1f),
            fontSize = 12.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = TextSlate800,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.5.sp
        )
    }
}
