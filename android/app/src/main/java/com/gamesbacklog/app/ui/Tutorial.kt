package com.gamesbacklog.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamesbacklog.app.LocalRepository
import com.gamesbacklog.app.LocalSnackbar
import com.gamesbacklog.app.Routes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One tip: what can be done and how. [targets] are the keys of the elements it points at, if any. */
data class TutorialTip(
    val icon: ImageVector,
    val title: String,
    val text: String,
    val targets: List<String> = emptyList(),
)

data class TutorialPage(val key: String, val title: String, val tips: List<TutorialTip>)

/**
 * First-use tips for each screen. The tips of a screen show the first time it is opened, as a card
 * over a dimmed screen that points at the element it talks about; they can be skipped and seen
 * again from Ajustes > Tutorial e dicas.
 */
object Tutorial {
    val pages = listOf(
        TutorialPage(
            "backlog", "Meus jogos",
            listOf(
                TutorialTip(
                    Icons.Rounded.Lightbulb, "Bem-vindo!",
                    "Este é o seu backlog: todos os seus jogos num lugar só. Vamos ver rapidinho o que dá para fazer. Toque em qualquer lugar para avançar.",
                ),
                TutorialTip(
                    Icons.Rounded.SportsEsports, "Três abas",
                    "Para você traz recomendações do seu gosto, Meus jogos é a sua lista e O que jogar? sorteia o próximo jogo da sua fila.",
                    listOf(TutorialTargets.NAV_BAR),
                ),
                TutorialTip(
                    Icons.Rounded.Add, "Adicionar jogos",
                    "Busque pelo nome, escolha a plataforma e o status (Quero jogar, Jogando, Zerado ou Platinado).",
                    listOf(TutorialTargets.ADD),
                ),
                TutorialTip(
                    Icons.Rounded.FilterList, "Buscar, ordenar e filtrar",
                    "Pesquise na sua lista, mude a ordem em ⇅ e filtre por plataforma, status, duração, coleção ou franquia. Toque num filtro ativo para tirá-lo.",
                    listOf(TutorialTargets.FILTERS),
                ),
                TutorialTip(
                    Icons.Rounded.PlayArrow, "Jogando agora",
                    "Os jogos com status Jogando ficam no topo da lista. Toque num card para abrir o jogo. Para mudar a ordem, segure um card e arraste até o lugar de outro.",
                ),
                TutorialTip(
                    Icons.Rounded.Event, "Atalhos no topo",
                    "Aguardados (com a contagem até o próximo lançamento), Notícias e trailers, Estatísticas e Ajustes.",
                    listOf(TutorialTargets.UPCOMING, TutorialTargets.NEWS, TutorialTargets.STATS, TutorialTargets.SETTINGS),
                ),
                TutorialTip(
                    Icons.Rounded.Widgets, "Widgets",
                    "Segure um espaço vazio da tela inicial do Android e escolha Widgets para ter o backlog ou os próximos lançamentos sempre à vista.",
                ),
            ),
        ),
        TutorialPage(
            "game", "Detalhes do jogo",
            listOf(
                TutorialTip(
                    Icons.Rounded.Swipe, "Deslize para o lado",
                    "Arraste para a esquerda ou direita para ir ao próximo jogo ou ao anterior da lista de onde você veio, na mesma ordem e com os mesmos filtros.",
                ),
                TutorialTip(
                    Icons.Rounded.Fullscreen, "Capa em tela cheia",
                    "Toque na capa para vê-la grande.",
                ),
                TutorialTip(
                    Icons.Rounded.Tune, "A tela muda com o status",
                    "Na fila aparece Começar a jogar. Jogando mostra tempo, sessões, troféus e diário. Finalizado põe a sua nota em primeiro lugar. Status, plataforma e coleções ficam no fim da tela.",
                ),
                TutorialTip(
                    Icons.Rounded.Save, "Salvar alterações",
                    "Mudou nota, status ou horas? O botão Salvar alterações aparece embaixo. Enquanto houver algo sem salvar, o deslizar entre jogos fica travado.",
                ),
                TutorialTip(
                    Icons.Rounded.Share, "Compartilhar e excluir",
                    "No topo, envie o jogo para um amigo ou exclua da lista. Ao excluir, dá para desfazer logo em seguida.",
                ),
            ),
        ),
        TutorialPage(
            "game.v2", "Novidades no jogo",
            listOf(
                TutorialTip(
                    Icons.Rounded.UnfoldLess, "Tela mais limpa",
                    "Agora só a nota fica aberta. Troféus, diário, tempo de jogo (com as sessões) e o resto viram grupos fechados, com um resumo de uma linha. Toque no título de um grupo para abrir ou fechar; ele fica aberto ao passar para o próximo jogo.",
                ),
                TutorialTip(
                    Icons.Rounded.Star, "Nota simples primeiro",
                    "A nota abre sempre no modo direto. A avaliação detalhada continua a um toque, em Nota detalhada.",
                ),
                TutorialTip(
                    Icons.Rounded.LibraryMusic, "Trilha, guias e vídeos",
                    "No grupo Trilha, guias e vídeos: a trilha sonora no Spotify, o detonado no YouTube e o guia de troféus na web.",
                ),
                TutorialTip(
                    Icons.Rounded.EmojiEvents, "Dificuldade da platina",
                    "O grupo Troféus mostra quantos jogadores têm a platina e se ela é fácil ou difícil. Nos jogos da fila, abra o grupo Platina para buscar a lista.",
                ),
            ),
        ),
        TutorialPage(
            "trophies.v2", "Guias de troféus",
            listOf(
                TutorialTip(
                    Icons.AutoMirrored.Rounded.HelpOutline, "Travou num troféu?",
                    "Toque no ? ao lado de um troféu que falta para abrir um vídeo no YouTube ou um guia escrito só daquele troféu.",
                ),
            ),
        ),
        TutorialPage(
            "stats.v2", "Sua história",
            listOf(
                TutorialTip(
                    Icons.Rounded.Timeline, "Linha do tempo, Retrospectiva e Caçador de platina",
                    "No topo das Estatísticas: seus jogos ano a ano, o resumo do ano no estilo Wrapped e as platinas mais fáceis que faltam. Tudo montado com as datas dos troféus da PSN e da Steam.",
                ),
            ),
        ),
        TutorialPage(
            "timeline", "Linha do tempo",
            listOf(
                TutorialTip(
                    Icons.Rounded.Timeline, "Sua vida gamer",
                    "Cada jogo entra no ano em que você jogou por último, com o período, os troféus, a platina e as fotos do diário. Toque num ano para abrir ou fechar e num jogo para ver os detalhes.",
                ),
                TutorialTip(
                    Icons.Rounded.Event, "Jogos sem data",
                    "Os que ainda não têm nenhuma data ficam no fim. Marque um troféu, registre uma sessão, adicione uma foto ou escolha a data de término para eles entrarem.",
                ),
            ),
        ),
        TutorialPage(
            "wrapped", "Retrospectiva",
            listOf(
                TutorialTip(
                    Icons.Rounded.AutoAwesome, "Seu ano em jogos",
                    "Jogo do ano, platinas, troféu mais raro, mês mais ativo e maior nota. Troque o ano no topo para ver os anteriores.",
                ),
            ),
        ),
        TutorialPage(
            "stats.v3", "Notas mais críticas",
            listOf(
                TutorialTip(
                    Icons.Rounded.CompareArrows, "Duelo de notas",
                    "Notas muito altas? Em Sua história > Duelo de notas, escolha o melhor de dois jogos várias vezes e o app sugere notas novas de 4 a 10.",
                ),
            ),
        ),
        TutorialPage(
            "duel", "Duelo de notas",
            listOf(
                TutorialTip(
                    Icons.Rounded.CompareArrows, "Toque no melhor dos dois",
                    "Compare só o que você sentiu jogando, não o que o jogo propôs. Na dúvida, pense em qual recomendaria primeiro a um amigo. A nota atual fica escondida para não influenciar.",
                ),
                TutorialTip(
                    Icons.Rounded.CheckCircle, "Notas novas, de 4 a 10",
                    "Cada jogo precisa de 2 duelos para ganhar uma nota sugerida, e quanto mais duelos, mais ela se afasta da nota atual. Dá para desfazer as aceitas. Em Ver notas sugeridas, aceite todas de uma vez ou uma por uma. Empate, Pular e Desfazer ajudam nos casos difíceis.",
                ),
            ),
        ),
        TutorialPage(
            "platinum", "Caçador de platina",
            listOf(
                TutorialTip(
                    Icons.Rounded.EmojiEvents, "Platinas ao seu alcance",
                    "A dificuldade vem da porcentagem de jogadores com a platina; o tempo, do 100% do IGDB menos o que você já pegou. Ordene por Mais fáceis, Mais rápidas ou Mais perto.",
                ),
                TutorialTip(
                    Icons.Rounded.Search, "Inclua a sua fila",
                    "Jogos da fila ainda sem lista de troféus não entram. Use Buscar troféus para trazer as listas de todos de uma vez.",
                ),
            ),
        ),
        TutorialPage(
            "upcoming.v2", "Aviso de lançamento",
            listOf(
                TutorialTip(
                    Icons.Rounded.NotificationsActive, "Com trailer",
                    "No dia em que um jogo aguardado lança, o aviso agora tem o botão Ver trailer, além de abrir o jogo.",
                ),
            ),
        ),
        TutorialPage(
            "recommend", "Para você",
            listOf(
                TutorialTip(
                    Icons.Rounded.TouchApp, "Adicionar do seu jeito",
                    "Quero jogar adiciona na hora. Toque no card para escolher plataforma e status. Segure o card para abrir a tela completa de adicionar.",
                ),
                TutorialTip(
                    Icons.Rounded.Close, "Não curtiu?",
                    "Toque no X do card e o jogo não volta a ser recomendado. O ▶ abre uma review no YouTube.",
                ),
                TutorialTip(
                    Icons.Rounded.Refresh, "Mais sugestões",
                    "Novas sugestões traz outro lote. Em Período você limita pelo ano de lançamento.",
                ),
            ),
        ),
        TutorialPage(
            "tournament", "O que jogar?",
            listOf(
                TutorialTip(
                    Icons.Rounded.Mood, "Escolha o humor",
                    "O sorteio usa os jogos marcados como Quero jogar. Escolha um humor (curto, longo...) para filtrar a fila.",
                ),
                TutorialTip(
                    Icons.Rounded.Casino, "Sortear",
                    "Toque em Sortear e veja o escolhido. Não gostou? Sortear de novo.",
                ),
            ),
        ),
        TutorialPage(
            "add", "Adicionar jogo",
            listOf(
                TutorialTip(
                    Icons.Rounded.Search, "Busque na IGDB",
                    "Digite o nome e escolha o resultado certo: capa, gêneros e tempo para zerar vêm junto. A busca precisa das chaves da IGDB em Ajustes > APIs e contas.",
                ),
                TutorialTip(
                    Icons.Rounded.CheckCircle, "Não achou?",
                    "Dá para adicionar o jogo sem capa, só com o nome que você digitou.",
                ),
            ),
        ),
        TutorialPage(
            "trophies", "Troféus",
            listOf(
                TutorialTip(
                    Icons.Rounded.EmojiEvents, "Lista automática",
                    "A lista vem sozinha: da PSN para jogos de PlayStation e da Steam para PC. Se veio a versão errada, use Trocar lista.",
                ),
                TutorialTip(
                    Icons.Rounded.TouchApp, "Marque o que pegou",
                    "Toque num troféu para marcar ou desmarcar. Os filtros separam os que faltam dos conquistados. No ⋮ há Marcar todos e Atualizar lista.",
                ),
            ),
        ),
        TutorialPage(
            "diary", "Diário",
            listOf(
                TutorialTip(
                    Icons.Rounded.AddPhotoAlternate, "Suas fotos e prints",
                    "Adicione fotos do jogo; elas ficam separadas por dia. Toque numa foto para vê-la em tela cheia e deslize para passar entre elas.",
                ),
                TutorialTip(
                    Icons.Rounded.Edit, "Legenda e onde parei",
                    "Na foto aberta dá para pôr legenda, compartilhar ou remover. Onde parei é uma anotação opcional: ela aparece quando você der ▶ de novo (no app ou no widget), e Fechar apaga.",
                ),
            ),
        ),
        TutorialPage(
            "sessions", "Sessões de jogo",
            listOf(
                TutorialTip(
                    Icons.Rounded.Timer, "Cronômetro",
                    "Começar a jogar agora liga um cronômetro com notificação. Ao parar, o tempo entra nas horas do jogo.",
                ),
            ),
        ),
        TutorialPage(
            "upcoming", "Aguardados",
            listOf(
                TutorialTip(
                    Icons.Rounded.NotificationsActive, "Lançamentos que você espera",
                    "Jogos da sua lista que ainda não saíram, com os dias até o lançamento. Ative o aviso para ser lembrado no dia.",
                ),
            ),
        ),
        TutorialPage(
            "news", "Notícias e trailers",
            listOf(
                TutorialTip(
                    Icons.Rounded.Newspaper, "Dos jogos que você segue",
                    "Notícias e trailers dos seus jogos e franquias. Use os filtros no topo e toque num item para abrir.",
                ),
            ),
        ),
        TutorialPage(
            "stats", "Estatísticas",
            listOf(
                TutorialTip(
                    Icons.Rounded.BarChart, "Seus números",
                    "Quanto você jogou, zerou e platinou, por plataforma e gênero.",
                ),
            ),
        ),
        TutorialPage(
            "compare", "Comparar com amigo",
            listOf(
                TutorialTip(
                    Icons.Rounded.CompareArrows, "Troque listas",
                    "Envie seu link ou mostre o QR para um amigo. Abrindo o link dele, você vê o que os dois têm em comum e o que ele recomenda.",
                ),
                TutorialTip(
                    Icons.Rounded.QrCode, "Indicados por amigos",
                    "Jogos que amigos te indicaram ficam guardados em Indicados por amigos, prontos para virar Quero jogar.",
                ),
            ),
        ),
    )

    fun page(key: String?): TutorialPage? = pages.firstOrNull { it.key == key }

    /**
     * Pages of tips for a navigation route, in order: the screen's own page, then pages of later
     * novelties ("game.v2"...), which also show to people who already saw the first one.
     */
    fun keysFor(route: String?): List<String> {
        val base = keyFor(route) ?: return emptyList()
        return listOf(base) + pages.map { it.key }.filter { it.startsWith("$base.v") }
    }

    /** Which page of tips belongs to a navigation route. */
    fun keyFor(route: String?): String? = when (route) {
        Routes.BACKLOG -> "backlog"
        Routes.GAME -> "game"
        Routes.RECOMMEND -> "recommend"
        Routes.TOURNAMENT -> "tournament"
        Routes.ADD -> "add"
        Routes.TROPHIES -> "trophies"
        Routes.DIARY -> "diary"
        Routes.UPCOMING -> "upcoming"
        Routes.NEWS -> "news"
        Routes.STATS -> "stats"
        Routes.COMPARE -> "compare"
        Routes.TIMELINE -> "timeline"
        Routes.WRAPPED -> "wrapped"
        Routes.PLATINUM -> "platinum"
        Routes.DUEL -> "duel"
        else -> null
    }
}

/** Where the elements the tips point at are on screen, in root coordinates. */
object TutorialTargets {
    const val NAV_BAR = "navbar"
    const val ADD = "add"
    const val FILTERS = "filters"
    const val UPCOMING = "upcoming"
    const val NEWS = "news"
    const val STATS = "stats"
    const val SETTINGS = "settings"

    val bounds = mutableStateMapOf<String, Rect>()
}

/** Marks an element a tip can point at. */
fun Modifier.tutorialTarget(key: String): Modifier = onGloballyPositioned { TutorialTargets.bounds[key] = it.boundsInRoot() }

/**
 * Shows the tips of [route]'s screen the first time it is opened. Put it over the whole app so the
 * dimmed layer covers the bars too.
 */
@Composable
fun TutorialHost(route: String?) {
    val repo = LocalRepository.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val seen by repo.tutorialSeen.collectAsState(initial = null)
    val off by repo.tutorialOff.collectAsState(initial = null)
    val keys = Tutorial.keysFor(route)
    var showing by remember { mutableStateOf<TutorialPage?>(null) }

    LaunchedEffect(keys, seen, off) {
        val s = seen ?: return@LaunchedEffect
        val key = keys.firstOrNull { it !in s }
        if (off != false || key == null) {
            if (showing?.key != key) showing = null
            return@LaunchedEffect
        }
        if (showing?.key == key) return@LaunchedEffect
        showing = null
        // Let the screen draw first, so the tip points at the right place.
        delay(700)
        showing = Tutorial.page(key)
    }

    val page = showing
    AnimatedVisibility(visible = page != null, enter = fadeIn(), exit = fadeOut()) {
        val current = page ?: return@AnimatedVisibility
        TutorialOverlay(
            page = current,
            onDone = {
                showing = null
                scope.launch { repo.markTutorialSeen(current.key) }
            },
            onSkipAll = {
                showing = null
                scope.launch {
                    repo.markTutorialSeen(current.key)
                    repo.setTutorialOff(true)
                    snackbar.showSnackbar("Tutorial desligado. Dá para rever em Ajustes > Tutorial e dicas.")
                }
            },
        )
    }
}

@Composable
private fun TutorialOverlay(page: TutorialPage, onDone: () -> Unit, onSkipAll: () -> Unit) {
    var step by remember(page.key) { mutableIntStateOf(0) }
    val tip = page.tips[step.coerceIn(0, page.tips.lastIndex)]
    val last = step >= page.tips.lastIndex
    fun next() = if (last) onDone() else step++

    BackHandler(onBack = onDone)

    val density = LocalDensity.current
    val pad = with(density) { 6.dp.toPx() }
    val primary = MaterialTheme.colorScheme.primary
    val scrim = Color.Black.copy(alpha = 0.66f)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        // Union of the targets that are on screen now; a target scrolled away is left out.
        val hole = tip.targets
            .mapNotNull { TutorialTargets.bounds[it] }
            .filter { it.width > 0f && it.height > 0f && it.bottom > 0f && it.top < screenH && it.right > 0f && it.left < screenW }
            .reduceOrNull { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }
            ?.let { Rect(it.left - pad, it.top - pad, it.right + pad, it.bottom + pad) }

        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .pointerInput(page.key) { detectTapGestures { next() } },
        ) {
            drawRect(scrim)
            if (hole != null) {
                val radius = CornerRadius(minOf(hole.height / 2f, 28.dp.toPx()))
                drawRoundRect(Color.Transparent, hole.topLeft, hole.size, radius, blendMode = BlendMode.Clear)
                drawRoundRect(primary, hole.topLeft, hole.size, radius, style = Stroke(2.dp.toPx()))
            }
        }

        // The card goes on the half of the screen the highlight is not in.
        val cardOnTop = hole != null && hole.center.y > screenH / 2f
        Box(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            contentAlignment = if (cardOnTop) Alignment.TopCenter else Alignment.BottomCenter,
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
            ) {
                Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 8.dp)) {
                    AnimatedContent(tip, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tip") { t ->
                        Column(Modifier.padding(end = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(t.icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(
                                        page.title.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                t.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (page.tips.size > 1) StepDots(step, page.tips.size)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onSkipAll) { Text("Pular tutorial") }
                        Spacer(Modifier.width(4.dp))
                        Button(onClick = ::next) { Text(if (last) "Entendi" else "Próximo") }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepDots(step: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val active = i == step
            Box(
                Modifier
                    .size(if (active) 8.dp else 6.dp)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
            )
        }
    }
}

/** Ajustes > Tutorial e dicas: turn the tips on or off, start over, and read every tip. */
@Composable
fun TutorialSection(onRestart: () -> Unit) {
    val repo = LocalRepository.current
    val scope = rememberCoroutineScope()
    val off by repo.tutorialOff.collectAsState(initial = false)

    SectionCard(null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mostrar dicas", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Na primeira vez que você abre cada tela",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = !off, onCheckedChange = { on -> scope.launch { repo.setTutorialOff(!on) } })
        }
        OutlinedButton(
            onClick = { scope.launch { repo.resetTutorial(); onRestart() } },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
            Text("  Rever tutorial do começo")
        }
    }
    Tutorial.pages.forEach { page ->
        SectionCard(page.title) {
            Column {
                page.tips.forEachIndexed { i, tip ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text(tip.title, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text(tip.text) },
                        leadingContent = { Icon(tip.icon, null, tint = MaterialTheme.colorScheme.primary) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
        }
    }
}
