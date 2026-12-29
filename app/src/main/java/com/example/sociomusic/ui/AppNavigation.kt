package com.example.sociomusic.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.*
import com.example.sociomusic.data.AccentTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun AppNavigation(vm: MainViewModel = viewModel(), openLyrics: Boolean = false, onOpened: () -> Unit = {}) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val tabs = listOf(
        Triple("wave", "Волна", Icons.Filled.GraphicEq),
        Triple("search", "Поиск", Icons.Filled.Search),
        Triple("library", "Медиатека", Icons.Filled.LibraryMusic)
    )
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val track by remember { vm.player.state.map { it.track }.distinctUntilChanged() }.collectAsStateWithLifecycle(null)
    val cover = rememberCoverColor(if (settings.accentFromCover) track?.artworkUrl else null)
    val accent by androidx.compose.animation.animateColorAsState(cover ?: settings.theme.accent(), tween(700), label = "accent")
    val mainRoute = route in listOf("wave", "search", "library")

    SocioTheme(accent, settings.theme == AccentTheme.AMOLED) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().background(Brush.verticalGradient(0f to accent.copy(alpha = .16f), .55f to Color.Transparent)).background(Color(0xFF08080A).copy(alpha = .78f))) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    if (mainRoute) Row(Modifier.fillMaxWidth().height(48.dp).padding(end = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { nav.navigate("profile") { launchSingleTop = true } }) {
                            Icon(Icons.Filled.Person, "Профиль и настройки", tint = Color.White)
                        }
                    }
                },
                bottomBar = {
                    if (route !in listOf("player", "lyrics", "wrapped")) Column {
                        MiniPlayer(vm) { nav.navigate("player") { launchSingleTop = true } }
                        if (mainRoute) NavigationBar(containerColor = Color(0xFF0D0D10)) {
                            tabs.forEach { (id, label, icon) ->
                                NavigationBarItem(selected = route == id, onClick = {
                                    nav.navigate(id) { popUpTo("wave") { saveState = true }; launchSingleTop = true; restoreState = true }
                                }, icon = { Icon(icon, null) }, label = { Text(label) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.Black, selectedTextColor = Color.White, indicatorColor = Color.White.copy(alpha = .14f), unselectedIconColor = Color(0xFF888891), unselectedTextColor = Color(0xFF888891)))
                            }
                        }
                    }
                }
            ) { padding ->
                NavHost(
                    navController = nav,
                    startDestination = "wave",
                    modifier = Modifier.padding(padding),
                    enterTransition = {
                        when (targetState.destination.route) {
                            "player", "lyrics", "wrapped" -> slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(240))
                            "profile", "playlist/{id}" -> slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)) { it } + fadeIn(tween(220))
                            else -> fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.8f))
                        }
                    },
                    exitTransition = {
                        when (targetState.destination.route) {
                            "player", "lyrics", "wrapped" -> scaleOut(targetScale = 0.94f, animationSpec = tween(240)) + fadeOut(tween(200))
                            "profile", "playlist/{id}" -> slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(200))
                            else -> fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160))
                        }
                    },
                    popEnterTransition = {
                        when (initialState.destination.route) {
                            "player", "lyrics", "wrapped" -> scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.82f)) + fadeIn(tween(240))
                            "profile", "playlist/{id}" -> slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(220))
                            else -> fadeIn(tween(220)) + scaleIn(initialScale = 0.95f, animationSpec = tween(220))
                        }
                    },
                    popExitTransition = {
                        when (initialState.destination.route) {
                            "player", "lyrics", "wrapped" -> slideOutVertically(tween(260)) { it } + fadeOut(tween(200))
                            "profile", "playlist/{id}" -> slideOutHorizontally(tween(240)) { it } + fadeOut(tween(200))
                            else -> fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160))
                        }
                    }
                ) {
                    composable("wave") { HomeScreen(vm) }
                    composable("library") { LibraryScreen(vm) { id -> nav.navigate("playlist/$id") } }
                    composable("search") { SearchScreen(vm) { id -> nav.navigate("playlist/$id") } }
                    composable("profile") { ProfileScreen(vm, { nav.popBackStack() }) { nav.navigate("wrapped") { launchSingleTop = true } } }
                    composable("wrapped") { WrappedScreen(vm) { nav.popBackStack() } }
                    composable("playlist/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                        val id = entry.arguments?.getLong("id") ?: -1L
                        val playlist = playlists.firstOrNull { it.id == id }
                        if (playlist != null) PlaylistDetailScreen(vm, playlist) { nav.popBackStack() }
                        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Плейлист не найден", color = Color.White) }
                    }
                    composable("player") { NowPlayingScreen(vm, { nav.popBackStack() }) { nav.navigate("lyrics") { launchSingleTop = true } } }
                    composable("lyrics") { LyricsScreen(vm) { nav.popBackStack() } }
                }
                LaunchedEffect(openLyrics) {
                    if (openLyrics) { nav.navigate("lyrics") { launchSingleTop = true }; onOpened() }
                }
            }
        }
    }
}
