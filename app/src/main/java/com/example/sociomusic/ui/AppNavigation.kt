package com.example.sociomusic.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideIntoContainer
import androidx.compose.animation.slideOutOfContainer
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sociomusic.data.AccentTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*

@Composable
fun AppNavigation(vm: MainViewModel = viewModel(), openLyrics: Boolean = false, onOpened: () -> Unit = {}) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val tabs = listOf(
        Triple("wave", "Волна", Icons.Filled.GraphicEq), Triple("search", "Поиск", Icons.Filled.Search),
        Triple("library", "Медиатека", Icons.Filled.LibraryMusic), Triple("style", "Оформление", Icons.Filled.Palette)
    )
    val settings by vm.settings.collectAsStateWithLifecycle()
    val track by remember { vm.player.state.map { it.track }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(null)
    val cover = rememberCoverColor(if (settings.accentFromCover) track?.artworkUrl else null)
    val accent by animateColorAsState(cover ?: settings.theme.accent(), tween(700), label = "accent")

    SocioTheme(accent, settings.theme == AccentTheme.AMOLED) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .background(Brush.verticalGradient(0f to accent.copy(alpha = 0.28f), 0.55f to Color.Transparent))
    ) {
    Scaffold(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground, bottomBar = {
        if (tabs.any { it.first == route }) Column {
            MiniPlayer(vm) { nav.navigate("player") { launchSingleTop = true } }
            NavigationBar {
                tabs.forEach { (id, label, icon) ->
                    NavigationBarItem(
                        selected = route == id,
                        onClick = {
                            nav.navigate(id) {
                                popUpTo("wave") { saveState = true }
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
        NavHost(
            nav, startDestination = "wave", modifier = Modifier.padding(padding),
            enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(260)) },
            exitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(220)) },
            popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(260)) },
            popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(220)) }
        ) {
            composable("wave") { HomeScreen(vm) }
            composable("library") { LibraryScreen(vm) }
            composable("style") { StyleScreen(vm) }
            composable("search") { SearchScreen(vm) }
            composable("player") {
                NowPlayingScreen(vm, { nav.popBackStack() }) { nav.navigate("lyrics") { launchSingleTop = true } }
            }
            composable("lyrics") { LyricsScreen(vm) { nav.popBackStack() } }
        }
        LaunchedEffect(openLyrics) {
            if (openLyrics) {
                nav.navigate("lyrics") { launchSingleTop = true }
                onOpened()
            }
        }
    }
    }
    }
}
