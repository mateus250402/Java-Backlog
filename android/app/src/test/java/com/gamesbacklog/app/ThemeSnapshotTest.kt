package com.gamesbacklog.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.gamesbacklog.app.ui.BacklogTheme
import com.gamesbacklog.app.ui.GameCard
import com.gamesbacklog.app.ui.SpecialTheme
import com.gamesbacklog.core.Game
import org.junit.Rule
import org.junit.Test

/** Renders each special theme so its fonts, colors and card motifs can be reviewed as images. */
class ThemeSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Test
    fun themes() {
        SpecialTheme.entries.forEach { theme ->
            paparazzi.snapshot(name = theme.name) {
                BacklogTheme(special = theme, themedCards = true) {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Meu Backlog", style = MaterialTheme.typography.headlineMedium)
                            Text("GOTY ${theme.year} · ${theme.game}", style = MaterialTheme.typography.titleMedium)
                            Text("Texto corrido continua legível.", style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = {}) { Text("Sortear") }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.weight(1f)) {
                                    GameCard(Game(id = 1, title = "Jogo finalizado", platform = "PlayStation", played = true, score = 9.5)) {}
                                }
                                Box(Modifier.weight(1f)) {
                                    GameCard(Game(id = 2, title = "Na fila para jogar", platform = "PC")) {}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
