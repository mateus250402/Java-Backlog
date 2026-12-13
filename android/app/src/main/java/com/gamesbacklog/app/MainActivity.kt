@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamesbacklog.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gamesbacklog.app.data.BacklogRepository
import com.gamesbacklog.app.ui.AddGameScreen
import com.gamesbacklog.app.ui.BacklogScreen
import com.gamesbacklog.app.ui.BacklogTheme
import com.gamesbacklog.app.ui.Bs
import com.gamesbacklog.app.ui.ConfigScreen
import com.gamesbacklog.app.ui.RecommendationScreen
import com.gamesbacklog.app.ui.TournamentScreen

val LocalRepository = staticCompositionLocalOf<BacklogRepository> { error("Repository not provided") }
val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("Snackbar not provided") }

object Routes {
    const val BACKLOG = "backlog"
    const val ADD = "add?name={name}&fromRecommendation={fromRecommendation}"
    const val RECOMMEND = "recommend"
    const val TOURNAMENT = "tournament"
    const val CONFIG = "config"

    fun add(name: String = "", fromRecommendation: Boolean = false) =
        "add?name=${android.net.Uri.encode(name)}&fromRecommendation=$fromRecommendation"
}

private data class Tab(val route: String, val icon: String, val label: String, val target: String = route)

private val tabs = listOf(
    Tab(Routes.BACKLOG, "🎮", "Backlog"),
    Tab(Routes.ADD, "➕", "Adicionar", Routes.add()),
    Tab(Routes.RECOMMEND, "✨", "Para você"),
    Tab(Routes.TOURNAMENT, "🏆", "O que jogar?"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as BacklogApp).repository
        setContent {
            BacklogTheme {
                val snackbar = remember { SnackbarHostState() }
                CompositionLocalProvider(LocalRepository provides repository, LocalSnackbar provides snackbar) {
                    App(snackbar)
                }
            }
        }
    }
}

@Composable
private fun App(snackbar: SnackbarHostState) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("🎮 Games Backlog", fontWeight = FontWeight.Medium) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bs.Primary, titleContentColor = Color.White),
                actions = {
                    TextButton(onClick = { nav.navigate(Routes.CONFIG) { launchSingleTop = true } }) {
                        Text("⚙️ Ajustes", color = Color.White)
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = { nav.switchTab(tab.target) },
                        icon = { Text(tab.icon, fontSize = 20.sp) },
                        label = { Text(tab.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedTextColor = Bs.Primary, indicatorColor = Bs.Primary.copy(alpha = 0.12f)),
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        NavHost(nav, startDestination = Routes.BACKLOG, modifier = Modifier.padding(padding)) {
            composable(Routes.BACKLOG) {
                BacklogScreen(
                    onAdd = { nav.switchTab(Routes.add()) },
                    onTournament = { nav.switchTab(Routes.TOURNAMENT) },
                    onImport = { nav.navigate(Routes.CONFIG) { launchSingleTop = true } },
                )
            }
            composable(
                Routes.ADD,
                arguments = listOf(
                    navArgument("name") { type = NavType.StringType; defaultValue = "" },
                    navArgument("fromRecommendation") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                AddGameScreen(
                    initialName = entry.arguments?.getString("name").orEmpty(),
                    fromRecommendation = entry.arguments?.getBoolean("fromRecommendation") ?: false,
                    onBack = { nav.popBackStack() },
                    onOpenBacklog = { nav.switchTab(Routes.BACKLOG) },
                    onOpenConfig = { nav.navigate(Routes.CONFIG) },
                )
            }
            composable(Routes.RECOMMEND) {
                RecommendationScreen(
                    onAdd = { name -> nav.navigate(Routes.add(name, fromRecommendation = true)) },
                    onOpenConfig = { nav.navigate(Routes.CONFIG) },
                )
            }
            composable(Routes.TOURNAMENT) {
                TournamentScreen(onBacklog = { nav.switchTab(Routes.BACKLOG) }, onAdd = { nav.switchTab(Routes.add()) })
            }
            composable(Routes.CONFIG) {
                ConfigScreen(onOpenBacklog = { nav.switchTab(Routes.BACKLOG) })
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
