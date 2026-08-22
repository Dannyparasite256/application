package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.VpnViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.ServersScreen
import com.example.ui.theme.HighDensityBorderSubtle
import com.example.ui.theme.HighDensityPrimary
import com.example.ui.theme.HighDensityPrimaryContainer
import com.example.ui.theme.JavaVpnTheme
import com.example.ui.theme.TextSlate400

class MainActivity : ComponentActivity() {

    private val viewModel: VpnViewModel by viewModels {
        VpnViewModel.Factory((application as VpnApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            JavaVpnTheme {
                MainAppContent(viewModel = viewModel)
            }
        }
    }
}

sealed class NavTab(
    val title: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector,
    val testTag: String
) {
    data object Dashboard : NavTab("Tunnel", Icons.Filled.Security, Icons.Outlined.Security, "tab_dashboard")
    data object Servers : NavTab("Servers", Icons.Filled.Dns, Icons.Outlined.Dns, "tab_servers")
    data object Diagnostics : NavTab("Inspect", Icons.Filled.NetworkCheck, Icons.Outlined.NetworkCheck, "tab_diagnostics")
    data object Export : NavTab("Config", Icons.Filled.Code, Icons.Outlined.Code, "tab_export")
}

@Composable
fun MainAppContent(viewModel: VpnViewModel) {
    val navTabs = listOf(NavTab.Dashboard, NavTab.Servers, NavTab.Diagnostics, NavTab.Export)
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val status by viewModel.vpnStatus.collectAsStateWithLifecycle()
    val servers by viewModel.servers.collectAsStateWithLifecycle()
    val selectedServer by viewModel.selectedServer.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val isEmbeddedServerRunning by viewModel.isEmbeddedServerRunning.collectAsStateWithLifecycle()
    val embeddedServerClients by viewModel.embeddedServerClients.collectAsStateWithLifecycle()
    val generatedKeyPair by viewModel.generatedKeyPair.collectAsStateWithLifecycle()
    val pingResult by viewModel.pingResult.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("main_bottom_nav"),
                tonalElevation = 0.dp
            ) {
                navTabs.forEachIndexed { index, tab ->
                    val isSelected = selectedTabIndex == index
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedTabIndex = index },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) tab.filledIcon else tab.outlinedIcon,
                                contentDescription = tab.title
                            )
                        },
                        label = {
                            Text(
                                text = tab.title,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = HighDensityPrimary,
                            selectedTextColor = HighDensityPrimary,
                            indicatorColor = HighDensityPrimaryContainer,
                            unselectedIconColor = TextSlate400,
                            unselectedTextColor = TextSlate400
                        ),
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            when (selectedTabIndex) {
                0 -> DashboardScreen(
                    status = status,
                    selectedServer = selectedServer,
                    isEmbeddedServerRunning = isEmbeddedServerRunning,
                    onConnectClick = { context -> viewModel.connectSelectedServer(context) },
                    onDisconnectClick = { context -> viewModel.disconnect(context) },
                    onToggleEmbeddedServer = { viewModel.toggleEmbeddedServer() },
                    onSelectServerClick = { selectedTabIndex = 1 }
                )
                1 -> ServersScreen(
                    servers = servers,
                    selectedServer = selectedServer,
                    isEmbeddedServerRunning = isEmbeddedServerRunning,
                    embeddedServerClients = embeddedServerClients,
                    onSelectServer = { viewModel.selectServer(it) },
                    onSaveServer = { viewModel.saveServer(it) },
                    onDeleteServer = { viewModel.deleteServer(it) },
                    onToggleEmbeddedServer = { viewModel.toggleEmbeddedServer() }
                )
                2 -> DiagnosticsScreen(
                    logs = logs,
                    pingResult = pingResult,
                    onTestPing = { host -> viewModel.testPingHost(host) },
                    onClearLogs = { viewModel.clearLogs() }
                )
                3 -> ExportScreen(
                    selectedServer = selectedServer,
                    generatedKeyPair = generatedKeyPair,
                    onRegenerateKeys = { viewModel.generateNewKeyPair() }
                )
            }
        }
    }
}
