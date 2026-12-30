package io.github.saksa84.mappemonde.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saksa84.mappemonde.R
import io.github.saksa84.mappemonde.data.World
import io.github.saksa84.mappemonde.game.Level
import io.github.saksa84.mappemonde.game.Topic
import io.github.saksa84.mappemonde.progress.Progress

/** Statistiques : un thème, puis le nombre d'erreurs et le taux de réussite de chaque continent. */
@Composable
fun StatsScreen(vm: AppViewModel, levels: List<Level>) = Column {
    ScreenHeader(stringResource(R.string.stats), stringResource(R.string.stats_subtitle)) { vm.back() }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).selectableGroup(), Arrangement.spacedBy(8.dp)) {
        for (topic in Topic.entries) {
            val selected = topic == vm.topic
            Box(
                Modifier.weight(1f).height(48.dp).background(if (selected) QuizColors.Accent else QuizColors.Tile, RoundedCornerShape(4.dp))
                    .selectable(selected, role = Role.Tab) { vm.showStatsOf(topic) },
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(topicName(topic)), color = if (selected) QuizColors.Tile else QuizColors.OnDark, fontWeight = FontWeight.Medium) }
        }
    }
    MenuGrid {
        items(levels, key = { it.id }) { level ->
            val tally = vm.progress.tally(vm.topic.name, level.targetIds)
            MenuTile(
                levelIcon(level.id), level.name, { vm.openStatsLevel(level) },
                detail = if (tally.answers == 0) stringResource(R.string.stats_never) else pluralStringResource(R.plurals.stats_misses, tally.missed, tally.missed),
                progress = tally.successRate,
            )
        }
    }
}

/** Les erreurs les plus fréquentes d'un thème sur un continent, avec leur nombre, et de quoi s'entraîner dessus. */
@Composable
fun StatsLevelScreen(vm: AppViewModel, world: World, level: Level) = Column(Modifier.fillMaxSize()) {
    val misses = vm.frequentMisses(level)
    val tally = vm.progress.tally(vm.topic.name, level.targetIds)
    ScreenHeader(
        stringResource(R.string.stats_level_title, stringResource(topicName(vm.topic)), level.name),
        if (tally.answers == 0) stringResource(R.string.stats_never) else pluralStringResource(R.plurals.stats_total, tally.missed, tally.missed, tally.answers),
    ) { vm.back() }
    if (misses.isEmpty()) Text(
        stringResource(if (tally.answers == 0) R.string.stats_empty_never else R.string.stats_empty), Modifier.padding(16.dp), color = QuizColors.OnDark, fontSize = 18.sp,
    )
    LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(misses, key = { _, (id, _) -> id }) { index, (id, count) ->
            val country = world[id] ?: return@itemsIndexed
            Row(Modifier.fillMaxWidth().background(QuizColors.Tile, RoundedCornerShape(4.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", Modifier.width(30.dp), color = QuizColors.Muted, fontSize = 18.sp)
                Column(Modifier.weight(1f)) {
                    val capital = vm.topic == Topic.CAPITAL
                    Text(if (capital) country.capital else country.name, color = QuizColors.OnDark, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    if (capital) Text(country.name, color = QuizColors.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.stats_missed, count.missed), color = QuizColors.Wrong)
                        if (count.found > 0) Text(stringResource(R.string.stats_found, count.found), color = QuizColors.Correct)
                    }
                }
                Flag(id, null, 36.dp, Modifier.padding(start = 12.dp))
            }
        }
        if (misses.isNotEmpty()) item {
            Text(stringResource(R.string.stats_rule, Progress.LEARNED), Modifier.padding(vertical = 8.dp), color = QuizColors.Muted, fontSize = 14.sp)
        }
    }
    if (misses.isNotEmpty()) Column(Modifier.padding(16.dp)) {
        GameButton(stringResource(R.string.stats_train, misses.size), vm::trainOnFrequentMisses)
    }
}
