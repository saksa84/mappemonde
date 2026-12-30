package io.github.saksa84.mappemonde.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saksa84.mappemonde.R
import io.github.saksa84.mappemonde.data.Continent
import io.github.saksa84.mappemonde.data.Country
import io.github.saksa84.mappemonde.data.World
import io.github.saksa84.mappemonde.game.Topic
import kotlinx.coroutines.delay

/**
 * Trouver : chrono et points en haut, carte en grand, consigne et bouton en bas.
 * Tout a une hauteur fixe : la carte ne bouge pas entre la question et la réponse.
 */
@Composable
fun GameScreen(vm: AppViewModel, world: World, state: GameState) = Column(Modifier.fillMaxSize()) {
    val answer = state.answer
    val target = world[state.targetId] ?: return@Column
    var recenter by remember(state.level) { mutableIntStateOf(0) }
    TopBar(vm, state)
    Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
        if (answer != null) Text(
            if (answer.correct) stringResource(R.string.correct) else stringResource(R.string.wrong, answer.selectedId?.let { world[it]?.name } ?: ""),
            color = if (answer.correct) QuizColors.Correct else QuizColors.Wrong, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            autoSize = TextAutoSize.StepBased(12.sp, 20.sp),
        )
    }

    Box(Modifier.weight(1f).fillMaxWidth()) {
        val colors = when {
            answer != null -> listOfNotNull(answer.selectedId?.let { it to QuizColors.Wrong }, answer.targetId to QuizColors.Correct).toMap()
            state.selectedId != null -> mapOf(state.selectedId to QuizColors.Accent)
            else -> emptyMap()
        }
        WorldMap(
            geometry = world.geometry,
            playable = remember(state.level) { state.level.playableIds.toSet() },
            colors = colors,
            focus = state.level.focus,
            reveal = answer?.targetId,
            recenterKey = recenter,
            onTap = vm::tap,
            modifier = Modifier.fillMaxSize(),
        )
        if (answer != null) AnswerCard(target, Modifier.align(Alignment.TopCenter))
        Text(
            stringResource(R.string.overview),
            Modifier.align(Alignment.BottomEnd).padding(8.dp).background(QuizColors.Tile.copy(alpha = 0.9f), RoundedCornerShape(4.dp))
                .clickable(role = Role.Button) { recenter++ }.padding(horizontal = 14.dp, vertical = 12.dp),
            color = QuizColors.OnDark,
        )
    }

    Column(Modifier.padding(8.dp)) {
        Prompt(state.topic, target)
        when {
            answer == null -> GameButton(stringResource(R.string.confirm), vm::confirm, enabled = state.selectedId != null)
            else -> GameButton(stringResource(if (state.number == state.total) R.string.see_result else R.string.next), vm::next)
        }
        val done = state.number - if (answer == null) 1 else 0
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            { done.toFloat() / state.total }, Modifier.fillMaxWidth(), color = QuizColors.OnDark, trackColor = QuizColors.Tile, drawStopIndicator = {},
        )
    }
}

@Composable
private fun TopBar(vm: AppViewModel, state: GameState) = Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
    var elapsed by remember { mutableLongStateOf(vm.elapsedMs()) }
    LaunchedEffect(Unit) { while (true) { elapsed = vm.elapsedMs(); delay(100) } }
    BackButton { vm.back() }
    Text(formatDuration(elapsed), Modifier.weight(1f).padding(start = 12.dp), color = QuizColors.OnDark, fontSize = 24.sp)
    Column(horizontalAlignment = Alignment.End) {
        Text(stringResource(R.string.points, state.score), color = QuizColors.OnDark, fontSize = 20.sp)
        Text(stringResource(R.string.round, state.number, state.total), color = QuizColors.OnDark)
    }
}

/** « Trouver : Cantal » devient ici un pays, une capitale ou un drapeau ; la consigne reste affichée avec la réponse. */
@Composable
private fun Prompt(topic: Topic, target: Country) = Column(
    Modifier.fillMaxWidth().height(if (topic == Topic.FLAG) 104.dp else 68.dp), Arrangement.Center, Alignment.CenterHorizontally,
) {
    when (topic) {
        Topic.COUNTRY -> PromptText(stringResource(R.string.prompt, target.name))
        Topic.CAPITAL -> PromptText(stringResource(R.string.prompt, target.capital))
        Topic.FLAG -> Flag(target.id, stringResource(R.string.flag_description), 72.dp)
    }
    when (topic) {
        Topic.COUNTRY -> Unit
        Topic.CAPITAL -> Caption(stringResource(R.string.prompt_capital))
        // Le continent départage les drapeaux presque identiques (Tchad et Roumanie, Indonésie et Monaco).
        Topic.FLAG -> Caption(stringResource(R.string.prompt_flag, continentName(target.continent)))
    }
}

@Composable
private fun PromptText(text: String) = Text(
    text, color = QuizColors.Accent, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1,
    autoSize = TextAutoSize.StepBased(14.sp, 28.sp),
)

@Composable
private fun Caption(text: String) = Text(text, color = QuizColors.Muted, fontSize = 15.sp)

/** Fiche du pays qu'il fallait trouver, posée sur le haut de la carte. */
@Composable
private fun AnswerCard(target: Country, modifier: Modifier) = Row(
    modifier.padding(8.dp).fillMaxWidth().heightIn(min = 76.dp).background(QuizColors.Tile.copy(alpha = 0.92f), RoundedCornerShape(6.dp)).padding(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(target.name, color = QuizColors.OnDark, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.card_capital, target.capital), color = QuizColors.OnDark)
        target.note?.let { Text(it, color = QuizColors.Muted, fontSize = 13.sp, lineHeight = 16.sp) }
    }
    Flag(target.id, null, 48.dp, Modifier.padding(start = 12.dp))
}

@Composable
private fun continentName(continent: Continent) = stringResource(
    when (continent) {
        Continent.EUROPE -> R.string.continent_europe
        Continent.ASIA -> R.string.continent_asia
        Continent.AFRICA -> R.string.continent_africa
        Continent.AMERICA -> R.string.continent_america
        Continent.OCEANIA -> R.string.continent_oceania
    },
)

/** Fin de partie, même écourtée : score, temps, erreurs, et de quoi rejouer. */
@Composable
fun ResultScreen(vm: AppViewModel, world: World) = Column(Modifier.fillMaxSize()) {
    val summary = vm.summary ?: return@Column
    ScreenHeader(stringResource(R.string.result_title), vm.game?.level?.name) { vm.back() }
    LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.percent, summary.percent.toInt()), color = QuizColors.OnDark, fontSize = 48.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.result_score, summary.correct, summary.total, formatDuration(summary.durationMs)), color = QuizColors.OnDark, fontSize = 20.sp)
                if (vm.newRecord) Text(stringResource(R.string.result_record), Modifier.padding(top = 8.dp), color = QuizColors.Accent, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            val perfect = summary.mistakes.isEmpty()
            Text(
                stringResource(if (perfect) R.string.result_perfect else R.string.result_mistakes),
                color = if (perfect) QuizColors.Correct else QuizColors.Accent, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        items(summary.mistakes) { miss ->
            val country = world[miss.targetId] ?: return@items
            Row(Modifier.fillMaxWidth().background(QuizColors.Tile, RoundedCornerShape(4.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(country.name, color = QuizColors.OnDark, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Text(stringResource(R.string.card_capital, country.capital), color = QuizColors.OnDark)
                    Text(stringResource(R.string.result_touched, miss.selectedId?.let { world[it]?.name } ?: ""), color = QuizColors.Wrong)
                }
                Flag(country.id, null, 42.dp, Modifier.padding(start = 12.dp))
            }
        }
    }
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
        val missed = summary.missedTargetIds.size
        if (missed > 0) GameButton(stringResource(R.string.replay_mistakes, missed), vm::replayMistakes)
        GameButton(stringResource(R.string.replay), vm::replay)
    }
}
