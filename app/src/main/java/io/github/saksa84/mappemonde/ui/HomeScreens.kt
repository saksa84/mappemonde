package io.github.saksa84.mappemonde.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saksa84.mappemonde.R
import io.github.saksa84.mappemonde.game.Level
import io.github.saksa84.mappemonde.game.Topic

/** Accueil : que veut-on réviser ? Pays, capitales ou drapeaux. */
@Composable
fun HomeScreen(vm: AppViewModel, levels: List<Level>) = Column {
    val sizes = levels.map { it.id to it.targetIds.size }
    ScreenHeader(stringResource(R.string.app_name), stringResource(R.string.home_subtitle))
    MenuGrid {
        items(Topic.entries) { topic ->
            MenuTile(topicIcon(topic), stringResource(topicName(topic)), { vm.chooseTopic(topic) }, progress = vm.progress.completion(topic.progressKey, sizes))
        }
        item { MenuTile(R.drawable.ic_menu_stats, stringResource(R.string.stats), { vm.openStats(Screen.HOME) }) }
        item { MenuTile(R.drawable.ic_menu_settings, stringResource(R.string.settings), vm::openSettings) }
    }
}

/** Après le thème : quelle partie du monde ? Le mode est toujours Trouver. */
@Composable
fun LevelsScreen(vm: AppViewModel, levels: List<Level>) = Column {
    ScreenHeader(stringResource(topicName(vm.topic)), stringResource(R.string.mode_find)) { vm.back() }
    MenuGrid {
        items(levels, key = { it.id }) { level ->
            val best = vm.progress.bestFor(vm.topic.progressKey, level.id)
            MenuTile(
                levelIcon(level.id), level.name, { vm.start(level) },
                // Le record (score et temps) remplace le nombre de pays dès qu'on a joué.
                detail = best?.let { stringResource(R.string.level_best, it.correct, it.total, formatDuration(it.timeMs)) }
                    ?: stringResource(R.string.level_count, level.targetIds.size),
                progress = best?.fraction ?: 0f,
                perfect = best?.perfect == true,
            )
        }
        item { MenuTile(R.drawable.ic_menu_review, stringResource(R.string.review), { vm.openStats(Screen.LEVELS) }) }
    }
}

@StringRes
internal fun topicName(topic: Topic) = when (topic) {
    Topic.COUNTRY -> R.string.topic_country
    Topic.CAPITAL -> R.string.topic_capital
    Topic.FLAG -> R.string.topic_flag
}

@DrawableRes
private fun topicIcon(topic: Topic) = when (topic) {
    Topic.COUNTRY -> R.drawable.ic_topic_country
    Topic.CAPITAL -> R.drawable.ic_topic_capital
    Topic.FLAG -> R.drawable.ic_topic_flag
}

/** Silhouettes produites par tools/build_icons.py ; un niveau sans icône prend celle du monde. */
@DrawableRes
internal fun levelIcon(id: String) = when (id) {
    "europe" -> R.drawable.ic_level_europe
    "asia" -> R.drawable.ic_level_asia
    "africa" -> R.drawable.ic_level_africa
    "america" -> R.drawable.ic_level_america
    "oceania" -> R.drawable.ic_level_oceania
    else -> R.drawable.ic_level_world
}

@Composable
fun SettingsScreen(vm: AppViewModel) = Column {
    var asking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" }
    ScreenHeader(stringResource(R.string.settings)) { vm.back() }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth().background(QuizColors.Tile, RoundedCornerShape(4.dp))
                .toggleable(vm.settings.answerSounds, role = Role.Switch, onValueChange = vm::setSounds).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.sounds), Modifier.weight(1f), color = QuizColors.OnDark, fontSize = 18.sp)
            Switch(
                vm.settings.answerSounds, onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = QuizColors.Accent, checkedThumbColor = QuizColors.Tile),
            )
        }
        GameButton(stringResource(R.string.reset), { asking = true })
        Text(stringResource(R.string.about_title), color = QuizColors.Accent, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.about_text, version), color = QuizColors.OnDark)
        Text(stringResource(R.string.about_choices), color = QuizColors.OnDark)
        Text(stringResource(R.string.about_sources), color = QuizColors.Muted)
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.reset)) },
        text = { Text(stringResource(R.string.reset_message)) },
        confirmButton = { TextButton({ asking = false; vm.resetProgress() }) { Text(stringResource(R.string.reset_confirm)) } },
        dismissButton = { TextButton({ asking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
