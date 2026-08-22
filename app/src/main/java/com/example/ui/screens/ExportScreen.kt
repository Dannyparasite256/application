package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.VpnServerProfile
import com.example.ui.theme.HighDensityBorderSubtle
import com.example.ui.theme.HighDensityPrimary
import com.example.ui.theme.HighDensityPrimaryContainer
import com.example.ui.theme.HighDensityTerminalBackground
import com.example.ui.theme.HighDensityTerminalBorder
import com.example.ui.theme.HighDensityTerminalText
import com.example.ui.theme.TextSlate400
import com.example.ui.theme.TextSlate500
import com.example.ui.theme.TextSlate800
import com.example.vpn.client.ClientConfig
import com.example.vpn.server.LinuxTunDevice
import com.example.vpn.server.ServerConfig
import java.security.KeyPair
import java.util.Base64

@Composable
fun ExportScreen(
    selectedServer: VpnServerProfile?,
    generatedKeyPair: KeyPair?,
    onRegenerateKeys: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    val serverConfig = remember(selectedServer) {
        ServerConfig(
            listenPort = selectedServer?.port ?: 51820,
            bindAddress = "0.0.0.0",
            virtualSubnet = selectedServer?.virtualSubnet ?: "10.8.0.0",
            dnsServers = listOf(selectedServer?.dns ?: "1.1.1.1"),
            mtu = selectedServer?.mtu ?: 1420,
            pskSecret = selectedServer?.pskSecret ?: "JavaVpnSecurePskSecretKey2026"
        )
    }

    val clientConfig = remember(selectedServer) {
        ClientConfig(
            serverHost = selectedServer?.host ?: "127.0.0.1",
            serverPort = selectedServer?.port ?: 51820,
            pskSecret = selectedServer?.pskSecret ?: "JavaVpnSecurePskSecretKey2026",
            mtu = selectedServer?.mtu ?: 1420,
            customDns = selectedServer?.dns
        )
    }

    val tabs = listOf("server.conf", "client.conf", "setup-linux.sh", "systemd.service")

    val activeContent = remember(selectedTabIndex, serverConfig, clientConfig) {
        when (selectedTabIndex) {
            0 -> serverConfig.toConfigFileContent()
            1 -> clientConfig.toConfigFileContent()
            2 -> LinuxTunDevice.generateLinuxSetupScript(serverConfig, "eth0")
            3 -> LinuxTunDevice.generateSystemdService()
            else -> ""
        }
    }

    fun copyToClipboard(text: String, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Copied $label to clipboard!", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(
            text = "DEPLOYMENT & SECURITY CONFIG",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = HighDensityPrimary,
            letterSpacing = 1.sp
        )
        Text(
            text = "Generate and export production configurations for Linux VPS and Java clients.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSlate500
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Cryptographic KeyPair Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, HighDensityBorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VpnKey,
                            contentDescription = "ECDH Keys",
                            tint = HighDensityPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "EPHEMERAL ECDH KEYPAIR",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextSlate800
                        )
                    }

                    IconButton(
                        onClick = onRegenerateKeys,
                        modifier = Modifier.testTag("btn_regen_keys")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Regenerate Keys",
                            tint = HighDensityPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val pubKeyBase64 = remember(generatedKeyPair) {
                    generatedKeyPair?.public?.encoded?.let { Base64.getEncoder().encodeToString(it) } ?: "Generating..."
                }

                Text(
                    text = "Public Key (Curve secp256r1 Base64):",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSlate500,
                    fontSize = 11.sp
                )

                Surface(
                    color = HighDensityTerminalBackground,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = pubKeyBase64.take(36) + "...",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = HighDensityTerminalText,
                            fontSize = 11.sp
                        )
                        IconButton(
                            onClick = { copyToClipboard(pubKeyBase64, "Public Key") },
                            modifier = Modifier.size(28.dp).testTag("copy_pubkey_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy",
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Tab Row for Config Files
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = HighDensityPrimary,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                    color = HighDensityPrimary
                )
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    text = {
                        Text(
                            text = title,
                            fontSize = 11.sp,
                            fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTabIndex == index) HighDensityPrimary else TextSlate500
                        )
                    },
                    modifier = Modifier.testTag("tab_export_$index")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Code Viewer Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, HighDensityBorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tabs[selectedTabIndex],
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = HighDensityPrimary
                    )

                    Button(
                        onClick = { copyToClipboard(activeContent, tabs[selectedTabIndex]) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HighDensityPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("copy_config_content_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("COPY", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = HighDensityTerminalBackground,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activeContent,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = HighDensityTerminalText,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
