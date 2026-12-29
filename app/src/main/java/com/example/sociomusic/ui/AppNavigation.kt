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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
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

    val order = listOf("wave", "search", "library")
    fun dir(from: String?, to: String?) = if (from in order && to in order) order.indexOf(to).compareTo(order.indexOf(from)) else 0
    val bouncy = spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow)
    fun tabIn(d: Int) = slideInHorizontally(bouncy) { it * d } + fadeIn(tween(220)) + scaleIn(initialScale = .95f)
    fun tabOut(d: Int) = slideOutHorizontally(bouncy) { -it * d } + fadeOut(tween(200))
    val blur by androidx.compose.animation.core.animateDpAsState(if (Popups.open > 0) 14.dp else 0.dp, label = "blur")
    SocioTheme(accent, settings.theme == AccentTheme.AMOLED) {
        Box(Modifier.fillMaxSize().blur(blur).background(MaterialTheme.colorScheme.background).statusBarsPadding().background(Brush.verticalGradient(0f to accent.copy(alpha = .16f), .55f to Color.Transparent)).background(Color(0xFF08080A).copy(alpha = .78f))) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    if (mainRoute) Row(Modifier.fillMaxWidth().height(48.dp).padding(end = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        BIconButton(onClick = { nav.navigate("profile") { launchSingleTop = true } }) {
                            Icon(Icons.Filled.Person, "Профиль и настройки", tint = Color.White)
                        }
                    }
                },
                bottomBar = {
                    if (route !in listOf("player", "lyrics", "wrapped")) Column {
                        MiniPlayer(vm) { nav.navigate("player") { launchSingleTop = true } }
                        if (mainRoute) BoxWithConstraints {
                            val item = maxWidth / tabs.size
                            val x by androidx.compose.animation.core.animateDpAsState(item * order.indexOf(route).coerceAtLeast(0) + item / 2 - 16.dp, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "indicator")
                        NavigationBar(containerColor = Color(0xFF0D0D10)) {
                            tabs.forEach { (id, label, icon) ->
                                val hop by androidx.compose.animation.core.animateFloatAsState(if (route == id) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "hop")
                                NavigationBarItem(modifier = Modifier.bounce(), selected = route == id, onClick = {
                                    nav.navigate(id) { popUpTo("wave") { saveState = true }; launchSingleTop = true; restoreState = true }
                                }, icon = { Icon(icon, null, Modifier.graphicsLayer { scaleX = 1f + hop * .2f; scaleY = scaleX; translationY = -hop * 3.dp.toPx() }) }, label = { Text(label) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color.Transparent, unselectedIconColor = Color(0xFF888891), unselectedTextColor = Color(0xFF888891)))
                            }
                        }
                            Box(Modifier.align(Alignment.BottomStart).navigationBarsPadding().offset(x = x, y = (-5).dp).size(32.dp, 3.dp).background(accent, androidx.compose.foundation.shape.CircleShape))
                        }
                    }
                }
            ) { padding ->
                NavHost(
                    navController = nav,
                    startDestination = "wave",
                    modifier = Modifier.padding(padding),
                    enterTransition = {
                        val d = dir(initialState.destination.route, targetState.destination.route)
                        if (d != 0) tabIn(d) else when (targetState.destination.route) {
                            "player", "lyrics", "wrapped" -> slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(240))
                            "profile", "playlist/{id}" -> slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)) { it } + fadeIn(tween(220))
                            else -> fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.8f))
                        }
                    },
                    exitTransition = {
                        val d = dir(initialState.destination.route, targetState.destination.route)
                        if (d != 0) tabOut(d) else when (targetState.destination.route) {
                            "player", "lyrics", "wrapped" -> scaleOut(targetScale = 0.94f, animationSpec = tween(240)) + fadeOut(tween(200))
                            "profile", "playlist/{id}" -> slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(200))
                            else -> fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160))
                        }
                    },
                    popEnterTransition = {
                        val d = dir(initialState.destination.route, targetState.destination.route)
                        if (d != 0) tabIn(d) else when (initialState.destination.route) {
                            "player", "lyrics", "wrapped" -> scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.82f)) + fadeIn(tween(240))
                            "profile", "playlist/{id}" -> slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(220))
                            else -> fadeIn(tween(220)) + scaleIn(initialScale = 0.95f, animationSpec = tween(220))
                        }
                    },
                    popExitTransition = {
                        val d = dir(initialState.destination.route, targetState.destination.route)
                        if (d != 0) tabOut(d) else when (initialState.destination.route) {
                            "player", "lyrics", "wrapped" -> slideOutVertically(tween(260)) { it } + fadeOut(tween(200))
                            "profile", "playlist/{id}" -> slideOutHorizontally(tween(240)) { it } + fadeOut(tween(200))
                            else -> fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160))
                        }
                    }
                ) {
                    composable("wave") { Screen { HomeScreen(vm) } }
                    composable("library") { Screen { LibraryScreen(vm) { id -> nav.navigate("playlist/$id") } } }
                    composable("search") { Screen { SearchScreen(vm) { id -> nav.navigate("playlist/$id") } } }
                    composable("profile") { Screen { ProfileScreen(vm, { nav.popBackStack() }) { nav.navigate("wrapped") { launchSingleTop = true } } } }
                    composable("wrapped") { Screen { WrappedScreen(vm) { nav.popBackStack() } } }
                    composable("playlist/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                        Screen {
                        val id = entry.arguments?.getLong("id") ?: -1L
                        val playlist = playlists.firstOrNull { it.id == id }
                        if (playlist != null) PlaylistDetailScreen(vm, playlist) { nav.popBackStack() }
                        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Плейлист не найден", color = Color.White) }
                        }
                    }
                    composable("player") { Screen { NowPlayingScreen(vm, { nav.popBackStack() }) { nav.navigate("lyrics") { launchSingleTop = true } } } }
                    composable("lyrics") { Screen { LyricsScreen(vm) { nav.popBackStack() } } }
                }
                LaunchedEffect(openLyrics) {
                    if (openLyrics) { nav.navigate("lyrics") { launchSingleTop = true }; onOpened() }
                }
            }
        }
    }
}

@Composable
private fun Screen(content: @Composable () -> Unit) =
    Surface(Modifier.fillMaxSize(), color = Color(0xFF08080A), contentColor = Color.White, content = content)
