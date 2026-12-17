@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamesbacklog.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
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
import com.gamesbacklog.app.ui.CompareScreen
import com.gamesbacklog.app.ui.FriendPicksScreen
import com.gamesbacklog.app.ui.StatsScreen
import com.gamesbacklog.app.ui.ConfigScreen
import com.gamesbacklog.app.ui.ConfigSection
import com.gamesbacklog.app.ui.ConfigSectionScreen
import com.gamesbacklog.app.ui.GameDetailScreen
import com.gamesbacklog.app.ui.LocalDarkTheme
import com.gamesbacklog.app.ui.RecommendationScreen
import com.gamesbacklog.app.ui.ThemeMode
import com.gamesbacklog.app.ui.SpecialTheme
import com.gamesbacklog.app.ui.SharedGameScreen
import com.gamesbacklog.core.ShareLink
import com.gamesbacklog.core.SharedGame
import com.gamesbacklog.app.ui.TournamentScreen
import com.gamesbacklog.app.ui.TutorialHost
import com.gamesbacklog.app.ui.TutorialTargets
import com.gamesbacklog.app.ui.tutorialTarget
import androidx.compose.foundation.layout.fillMaxSize
import com.gamesbacklog.app.ui.UpdateDialog
import com.gamesbacklog.app.widget.WidgetLinks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

val LocalRepository = staticCompositionLocalOf<BacklogRepository> { error("Repository not provided") }
val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("Snackbar not provided") }
val LocalUpdater = staticCompositionLocalOf<com.gamesbacklog.app.data.Updater> { error("Updater not provided") }

object Routes {
    const val BACKLOG = "backlog"
    const val ADD = "add?name={name}&fromRecommendation={fromRecommendation}"
    const val RECOMMEND = "recommend"
    const val TOURNAMENT = "tournament"
    const val CONFIG = "config"
    const val CONFIG_SECTION = "config/{section}"
    const val GAME = "game/{id}"
    const val STATS = "stats"
    const val COMPARE = "compare"
    const val SHARED = "shared?n={n}&id={id}&de={de}&rec={rec}"
    const val PICKS = "picks"
    const val UPCOMING = "upcoming"
    const val DIARY = "diary/{id}"
    const val TROPHIES = "trophies/{id}"
    const val NEWS = "news"
    const val TIMELINE = "timeline"
    const val WRAPPED = "wrapped"
    const val PLATINUM = "platinum"
    const val DUEL = "duel"

    fun add(name: String = "", fromRecommendation: Boolean = false) =
        "add?name=${android.net.Uri.encode(name)}&fromRecommendation=$fromRecommendation"

    fun game(id: Long) = "game/$id"

    fun diary(id: Long) = "diary/$id"

    fun trophies(id: Long) = "trophies/$id"

    fun config(section: ConfigSection) = "config/${section.key}"

    fun shared(game: SharedGame, record: Boolean = true) =
        "shared?n=${android.net.Uri.encode(game.name)}&id=${game.igdbId ?: 0L}&de=${android.net.Uri.encode(game.from.orEmpty())}&rec=$record"
}

private data class Tab(
    val route: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
    val label: String,
    val title: String,
    val target: String = route,
)

private val tabs = listOf(
    Tab(Routes.RECOMMEND, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "Para você", "Recomendações"),
    Tab(Routes.BACKLOG, Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports, "Meus jogos", "Meus jogos"),
    Tab(Routes.TOURNAMENT, Icons.Rounded.Casino, Icons.Outlined.Casino, "O que jogar?", "O que jogar?"),
)

class MainActivity : ComponentActivity() {
    private val widgetLink = MutableStateFlow<WidgetLink?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        widgetLink.value = WidgetLink.from(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) widgetLink.value = WidgetLink.from(intent)
        enableEdgeToEdge()
        val repository = (application as BacklogApp).repository
        val updater = (application as BacklogApp).updater
        updater.checkOnStart()
        setContent {
            val modeName by repository.themeMode.collectAsState(initial = ThemeMode.SYSTEM.name)
            val mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
            val specialId by repository.specialTheme.collectAsState(initial = "")
            val themedCards by repository.themedCards.collectAsState(initial = false)
            BacklogTheme(mode, SpecialTheme.fromId(specialId), themedCards) {
                val dark = LocalDarkTheme.current
                DisposableEffect(dark) {
                    val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    onDispose {}
                }
                val snackbar = remember { SnackbarHostState() }
                CompositionLocalProvider(LocalRepository provides repository, LocalSnackbar provides snackbar, LocalUpdater provides updater) {
                    App(snackbar, mode, widgetLink)
                    UpdateDialog()
                }
            }
        }
    }
}

@Composable
private fun App(snackbar: SnackbarHostState, themeMode: ThemeMode, widgetLink: MutableStateFlow<WidgetLink?>) {
    val nav = rememberNavController()
    val link by widgetLink.collectAsState()
    // "Joguei hoje" from the widget (0 = choose the game).
    var sessionFor by remember { mutableStateOf<Long?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(link) {
        val l = link ?: return@LaunchedEffect
        widgetLink.value = null
        when {
            l.friend != null -> {
                com.gamesbacklog.app.ui.FriendInbox.pending.value = l.friend
                nav.switchTab(Routes.BACKLOG)
                nav.navigate(Routes.COMPARE) { launchSingleTop = true }
            }
            l.shared != null -> {
                nav.switchTab(Routes.BACKLOG)
                nav.navigate(Routes.shared(l.shared))
            }
            l.gameId != null -> {
                nav.switchTab(Routes.BACKLOG)
                nav.navigate(Routes.game(l.gameId))
            }
            l.logSession != null -> sessionFor = l.logSession
        }
    }
    val logSession = com.gamesbacklog.app.ui.rememberSessionLogger()
    sessionFor?.let { target ->
        com.gamesbacklog.app.ui.SessionSheet(gameId = target.takeIf { it > 0 }, onDismiss = { sessionFor = null }, onConfirm = logSession)
    }
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val isDetail = current == Routes.GAME || current == Routes.SHARED
    val tab = tabs.firstOrNull { it.route == current }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (!isDetail) {
                TopAppBar(
                    title = {
                        val title = tab?.title ?: when (current) {
                            Routes.STATS -> "Estatísticas"
                            Routes.COMPARE -> "Comparar com amigo"
                            Routes.PICKS -> "Indicados por amigos"
                            Routes.CONFIG_SECTION -> ConfigSection.from(backStack?.arguments?.getString("section"))?.title ?: "Ajustes"
                            Routes.UPCOMING -> "Aguardados"
                            Routes.DIARY -> "Diário"
                            Routes.TROPHIES -> "Troféus"
                            Routes.NEWS -> "Notícias e trailers"
                            Routes.TIMELINE -> "Linha do tempo"
                            Routes.WRAPPED -> "Retrospectiva"
                            Routes.PLATINUM -> "Caçador de platina"
                            Routes.DUEL -> "Duelo de notas"
                            Routes.ADD -> "Adicionar jogo"
                            else -> "Ajustes"
                        }
                        Text(title, fontWeight = FontWeight.Bold)
                    },
                    navigationIcon = {
                        if (tab == null) {
                            IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
                        }
                    },
                    actions = {
                        if (current == Routes.BACKLOG) {
                            // Countdown to the nearest awaited launch with an exact date ("12D", "3M", "1Y").
                            val upcoming = com.gamesbacklog.app.ui.rememberUpcoming().orEmpty()
                            val countdown = com.gamesbacklog.core.Releases.badge(upcoming.map { it.release }, java.time.LocalDate.now())
                            // Plain text beside the icon, same color: a quiet hint, not a notification badge.
                            val iconColor = androidx.compose.material3.LocalContentColor.current
                            androidx.compose.material3.TextButton(
                                onClick = { nav.navigate(Routes.UPCOMING) { launchSingleTop = true } },
                                modifier = Modifier.tutorialTarget(TutorialTargets.UPCOMING),
                                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = iconColor),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                            ) {
                                if (countdown != null) {
                                    Text(countdown, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 4.dp), maxLines = 1, softWrap = false)
                                }
                                Icon(Icons.Rounded.Event, if (countdown != null) "Aguardados, próximo lançamento: $countdown" else "Aguardados")
                            }
                        }
                        if (current == Routes.BACKLOG) {
                            IconButton(onClick = { nav.navigate(Routes.NEWS) { launchSingleTop = true } }, Modifier.tutorialTarget(TutorialTargets.NEWS)) {
                                Icon(Icons.Rounded.Newspaper, "Notícias e trailers")
                            }
                            IconButton(onClick = { nav.navigate(Routes.STATS) { launchSingleTop = true } }, Modifier.tutorialTarget(TutorialTargets.STATS)) {
                                Icon(Icons.Rounded.BarChart, "Estatísticas")
                            }
                        }
                        if (current != Routes.CONFIG && current != Routes.CONFIG_SECTION) {
                            IconButton(onClick = { nav.navigate(Routes.CONFIG) { launchSingleTop = true } }, Modifier.tutorialTarget(TutorialTargets.SETTINGS)) {
                                Icon(Icons.Rounded.Settings, "Ajustes")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        bottomBar = {
            if (!isDetail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.tutorialTarget(TutorialTargets.NAV_BAR)) {
                    val special = com.gamesbacklog.app.ui.LocalSpecialTheme.current
                    tabs.forEach { t ->
                        val selected = current == t.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.switchTab(t.target) },
                            icon = { Icon(if (t.route == Routes.BACKLOG && special != null) special.icon else if (selected) t.selectedIcon else t.icon, null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (current == Routes.BACKLOG) {
                ExtendedFloatingActionButton(
                    onClick = { nav.openAdd("") },
                    icon = { Icon(Icons.Rounded.Add, null) },
                    text = { Text("Adicionar") },
                    expanded = scrollBehavior.state.contentOffset > -1f,
                    modifier = Modifier.tutorialTarget(TutorialTargets.ADD),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        NavHost(nav, startDestination = Routes.BACKLOG, modifier = Modifier.padding(padding)) {
            composable(Routes.BACKLOG) {
                BacklogScreen(
                    onAdd = { name -> nav.openAdd(name) },
                    onImport = { nav.navigate(Routes.config(ConfigSection.BACKUP)) { launchSingleTop = true } },
                    onOpenGame = { nav.navigate(Routes.game(it)) },
                )
            }
            composable(Routes.GAME, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                com.gamesbacklog.app.ui.GameDetailPager(
                    startId = entry.arguments?.getLong("id") ?: 0L,
                    onBack = { nav.popBackStack() },
                    onOpenDiary = { nav.navigate(Routes.diary(it)) { launchSingleTop = true } },
                    onOpenTrophies = { nav.navigate(Routes.trophies(it)) { launchSingleTop = true } },
                    // Stays on the game after saving, so more edits don't need reopening it.
                    onSaved = {
                        snackbar.currentSnackbarData?.dismiss()
                        scope.launch { snackbar.showSnackbar("Alterações salvas", duration = androidx.compose.material3.SnackbarDuration.Short) }
                    },
                    onDelete = { game, leave ->
                        if (leave) nav.popBackStack()
                        scope.launch {
                            repo.delete(game.id)
                            val r = snackbar.showSnackbar("\"${game.title}\" removido", "Desfazer", duration = androidx.compose.material3.SnackbarDuration.Long)
                            if (r == SnackbarResult.ActionPerformed) repo.restore(game)
                        }
                    },
                )
            }
            composable(
                Routes.SHARED,
                arguments = listOf(
                    navArgument("n") { type = NavType.StringType; defaultValue = "" },
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("de") { type = NavType.StringType; defaultValue = "" },
                    navArgument("rec") { type = NavType.BoolType; defaultValue = true },
                ),
            ) { entry ->
                val shared = SharedGame(
                    entry.arguments?.getString("n").orEmpty(),
                    entry.arguments?.getLong("id")?.takeIf { it > 0 },
                    entry.arguments?.getString("de")?.takeIf { it.isNotBlank() },
                )
                fun openGame(id: Long) = nav.navigate(Routes.game(id)) { popUpTo(Routes.SHARED) { inclusive = true } }
                SharedGameScreen(
                    shared = shared,
                    onBack = { nav.popBackStack() },
                    record = entry.arguments?.getBoolean("rec") ?: true,
                    onOwned = { id ->
                        openGame(id)
                        scope.launch { snackbar.showSnackbar("Esse jogo já está nos seus jogos") }
                    },
                    onAdded = { id ->
                        openGame(id)
                        scope.launch { snackbar.showSnackbar("Adicionado aos seus jogos") }
                    },
                    onOpenConfig = { nav.navigate(Routes.config(ConfigSection.IGDB)) { launchSingleTop = true } },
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
                    onBack = { nav.switchTab(Routes.RECOMMEND) },
                    onOpenBacklog = { nav.switchTab(Routes.BACKLOG) },
                    onOpenConfig = { nav.navigate(Routes.config(ConfigSection.IGDB)) },
                    onOpenGame = { nav.navigate(Routes.game(it)) },
                )
            }
            composable(Routes.RECOMMEND) {
                RecommendationScreen(
                    onAdd = { name -> nav.openAdd(name, fromRecommendation = true) },
                    onOpenConfig = { nav.navigate(Routes.config(ConfigSection.IGDB)) },
                )
            }
            composable(Routes.TOURNAMENT) {
                TournamentScreen(onOpenGame = { nav.navigate(Routes.game(it)) }, onAdd = { nav.openAdd("") })
            }
            composable(Routes.CONFIG) {
                ConfigScreen(themeMode = themeMode, onOpenSection = { nav.navigate(Routes.config(it)) { launchSingleTop = true } })
            }
            composable(Routes.CONFIG_SECTION) { entry ->
                val section = ConfigSection.from(entry.arguments?.getString("section")) ?: ConfigSection.APPEARANCE
                ConfigSectionScreen(
                    section = section,
                    themeMode = themeMode,
                    onOpenBacklog = { nav.switchTab(Routes.BACKLOG) },
                    onCompare = { nav.navigate(Routes.COMPARE) { launchSingleTop = true } },
                    onOpenPicks = { nav.navigate(Routes.PICKS) { launchSingleTop = true } },
                    onOpenGame = { nav.navigate(Routes.game(it)) },
                )
            }
            composable(Routes.STATS) { StatsScreen(onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
            composable(Routes.TIMELINE) { com.gamesbacklog.app.ui.TimelineScreen(onOpenGame = { nav.navigate(Routes.game(it)) }) }
            composable(Routes.WRAPPED) { com.gamesbacklog.app.ui.WrappedScreen(onOpenGame = { nav.navigate(Routes.game(it)) }) }
            composable(Routes.PLATINUM) { com.gamesbacklog.app.ui.PlatinumHunterScreen(onOpenGame = { nav.navigate(Routes.game(it)) }) }
            composable(Routes.DUEL) { com.gamesbacklog.app.ui.DuelScreen(onOpenGame = { nav.navigate(Routes.game(it)) }) }
            composable(Routes.NEWS) { com.gamesbacklog.app.ui.NewsScreen() }
            composable(Routes.DIARY, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                com.gamesbacklog.app.ui.DiaryScreen(entry.arguments?.getLong("id") ?: 0L)
            }
            composable(Routes.TROPHIES, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                com.gamesbacklog.app.ui.TrophyScreen(entry.arguments?.getLong("id") ?: 0L)
            }
            composable(Routes.COMPARE) { CompareScreen(onOpenPicks = { nav.navigate(Routes.PICKS) { launchSingleTop = true } }) }
            composable(Routes.PICKS) {
                FriendPicksScreen(
                    onOpenGame = { nav.navigate(Routes.game(it)) },
                    onOpenShared = { nav.navigate(Routes.shared(SharedGame(it.title, it.igdbId, it.from.ifBlank { null }), record = false)) },
                    onCompare = { nav.navigate(Routes.COMPARE) { launchSingleTop = true } },
                )
            }
            composable(Routes.UPCOMING) { com.gamesbacklog.app.ui.UpcomingScreen(onOpenGame = { nav.navigate(Routes.game(it)) }) }
        }
    }
    TutorialHost(current)
    }
}

data class WidgetLink(
    val gameId: Long?,
    val tab: String?,
    val shared: SharedGame? = null,
    val friend: com.gamesbacklog.core.FriendBacklog? = null,
    val logSession: Long? = null,
) {
    companion object {
        fun from(intent: Intent?): WidgetLink? {
            // Link a friend shared (https App Link or gamesbacklog://game).
            intent?.data?.let { uri ->
                if (intent.action == Intent.ACTION_VIEW) {
                    val shared = ShareLink.parse(uri.scheme, uri.host, uri.path, uri.encodedQuery)
                    if (shared != null) return WidgetLink(null, null, shared)
                    // A friend's backlog summary (https …/c/#payload or gamesbacklog://compare?d=payload).
                    val friend = com.gamesbacklog.core.FriendLink.parse(uri.scheme, uri.host, uri.path, uri.encodedQuery, uri.encodedFragment)
                    if (friend != null) return WidgetLink(null, null, friend = friend)
                }
            }
            val extras = intent?.extras ?: return null
            if (extras.containsKey(WidgetLinks.LOG_SESSION)) return WidgetLink(null, null, logSession = extras.getLong(WidgetLinks.LOG_SESSION, 0L))
            val id = extras.getLong(WidgetLinks.GAME_ID, -1L).takeIf { it > 0 }
            val tab = extras.getString(WidgetLinks.TAB)
            return if (id == null && tab == null) null else WidgetLink(id, tab)
        }
    }
}

private fun NavHostController.openAdd(name: String, fromRecommendation: Boolean = false) {
    navigate(Routes.add(name, fromRecommendation)) {
        launchSingleTop = true
    }
}

private val tabRoutes = setOf(Routes.BACKLOG, Routes.RECOMMEND, Routes.TOURNAMENT)

private fun NavHostController.switchTab(route: String) {
    // Telas fora das abas (Ajustes, Estatísticas, Comparar, detalhes) não entram no estado salvo da aba:
    // senão, ao restaurar a aba, a tela de Ajustes volta junto e a navbar parece não responder.
    while (currentDestination?.route !in tabRoutes && previousBackStackEntry != null) {
        if (!popBackStack()) break
    }
    if (route == Routes.BACKLOG) {
        popBackStack(graph.findStartDestination().id, inclusive = false)
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
