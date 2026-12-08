package com.bdzilnik.crm.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bdzilnik.crm.AppContainer
import com.bdzilnik.crm.ui.components.AppHeader
import com.bdzilnik.crm.ui.screens.AnalyticsScreen
import com.bdzilnik.crm.ui.screens.ClientsScreen
import com.bdzilnik.crm.ui.screens.OrdersScreen
import com.bdzilnik.crm.ui.screens.SettingsScreen
import com.bdzilnik.crm.ui.theme.Crm

object Routes {
    const val ORDERS = "orders"
    const val CLIENTS = "clients"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"
}

private data class Tab(val route: String, val label: String, val emoji: String)

private val tabs = listOf(
    Tab(Routes.ORDERS, "Замовлення", "📦"),
    Tab(Routes.CLIENTS, "Клієнти", "👥"),
    Tab(Routes.ANALYTICS, "Аналітика", "📊"),
    Tab(Routes.SETTINGS, "Налаштування", "⚙️"),
)

@Composable
fun BdzilnikRoot(container: AppContainer) {
    val c = Crm.c
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: Routes.ORDERS
    val currentTab = tabs.firstOrNull { it.route == current } ?: tabs.first()

    Scaffold(
        containerColor = c.bg,
        topBar = { AppHeader("${currentTab.emoji} ${currentTab.label}") },
        bottomBar = {
            NavigationBar(containerColor = c.surface, tonalElevation = 0.dp) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(tab.emoji, fontSize = 20.sp) },
                        label = { Text(tab.label, maxLines = 1, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = c.green,
                            unselectedTextColor = c.textMuted,
                            indicatorColor = c.greenSoft,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.ORDERS, modifier = Modifier.padding(padding)) {
            composable(Routes.ORDERS) { OrdersScreen(container) }
            composable(Routes.CLIENTS) { ClientsScreen(container) }
            composable(Routes.ANALYTICS) { AnalyticsScreen(container) }
            composable(Routes.SETTINGS) { SettingsScreen(container) }
        }
    }
}
