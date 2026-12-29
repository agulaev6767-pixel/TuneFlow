package com.example.tuneflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*

@Composable
fun AppNavigation(vm: MainViewModel = viewModel()) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val tabs = listOf(Triple("home", "Главная", Icons.Filled.Home), Triple("search", "Поиск", Icons.Filled.Search))

    Scaffold(bottomBar = {
        if (route == "home" || route == "search") Column {
            MiniPlayer(vm) { nav.navigate("player") { launchSingleTop = true } }
            NavigationBar {
                tabs.forEach { (id, label, icon) ->
                    NavigationBarItem(
                        selected = route == id,
                        onClick = {
                            nav.navigate(id) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(icon, null) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(vm) }
            composable("search") { SearchScreen(vm) }
            composable("player") {
                NowPlayingScreen(vm, { nav.popBackStack() }) { nav.navigate("lyrics") { launchSingleTop = true } }
            }
            composable("lyrics") { LyricsScreen(vm) { nav.popBackStack() } }
        }
    }
}
