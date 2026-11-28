package com.brootp.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.brootp.app.ui.AdminSessionStage
import com.brootp.app.ui.BroOtpViewModel
import com.brootp.app.ui.MainTab
import com.brootp.app.ui.theme.BroBlack
import com.brootp.app.ui.theme.BroBorder
import com.brootp.app.ui.theme.BroMutedText
import com.brootp.app.ui.theme.BroSurface
import com.brootp.app.ui.theme.BroSurfaceSubtle
import com.brootp.app.ui.theme.BroWhite

@Composable
fun BroOtpRootScreen(viewModel: BroOtpViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val adminAuthState by viewModel.adminAuthState.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BroBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        if (adminAuthState.stage == AdminSessionStage.UNLOCKED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                AdminPanelScreen(viewModel = viewModel)
            }
        } else {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                containerColor = BroBlack,
                contentWindowInsets = WindowInsets.statusBars,
                bottomBar = {
                    NavigationBar(
                        containerColor = BroSurface,
                        contentColor = BroWhite,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MainTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                MainTab.RELAY -> Icons.Outlined.PowerSettingsNew
                                MainTab.INBOX -> Icons.Outlined.Inbox
                                MainTab.RULES -> Icons.Outlined.Tune
                            }
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(imageVector = icon, contentDescription = tab.title) },
                                label = {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BroWhite,
                                    selectedTextColor = BroWhite,
                                    indicatorColor = BroSurfaceSubtle,
                                    unselectedIconColor = BroMutedText,
                                    unselectedTextColor = BroMutedText
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    HorizontalDivider(color = BroBorder, thickness = 1.dp)
                    when (selectedTab) {
                        MainTab.RELAY -> RelayScreen(viewModel = viewModel)
                        MainTab.INBOX -> InboxScreen(viewModel = viewModel)
                        MainTab.RULES -> RulesScreen(viewModel = viewModel)
                    }
                }
            }

            if (adminAuthState.stage != AdminSessionStage.LOCKED &&
                adminAuthState.stage != AdminSessionStage.UNLOCKED
            ) {
                AdminAuthDialog(viewModel = viewModel)
            }
        }
    }
}
