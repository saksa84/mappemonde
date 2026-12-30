package io.github.saksa84.mappemonde.ui

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.saksa84.mappemonde.data.World
import io.github.saksa84.mappemonde.game.AnswerRecord
import io.github.saksa84.mappemonde.game.Level
import io.github.saksa84.mappemonde.game.Levels
import io.github.saksa84.mappemonde.game.QuizSession
import io.github.saksa84.mappemonde.game.QuizSummary
import io.github.saksa84.mappemonde.game.Topic
import io.github.saksa84.mappemonde.progress.Progress
import io.github.saksa84.mappemonde.progress.ProgressStore
import io.github.saksa84.mappemonde.progress.Settings
import io.github.saksa84.mappemonde.progress.Tally
import io.github.saksa84.mappemonde.sound.AnswerSounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, LEVELS, GAME, RESULT, SETTINGS, STATS, STATS_LEVEL }

sealed interface LoadState {
    data object Loading : LoadState
    data class Ready(val world: World, val levels: List<Level>) : LoadState
    data class Failed(val message: String) : LoadState
}

/** Photo de la partie, refaite après chaque action pour que Compose redessine. */
data class GameState(
    val level: Level,
    val topic: Topic,
    val targetId: String,
    val number: Int,
    val total: Int,
    val score: Int,
    val selectedId: String? = null,
    /** Réponse donnée à la question en cours ; null tant qu'on cherche. */
    val answer: AnswerRecord? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    var load by mutableStateOf<LoadState>(LoadState.Loading)
        private set
    var screen by mutableStateOf(Screen.HOME)
        private set
    var topic by mutableStateOf(Topic.COUNTRY)
        private set
    var game by mutableStateOf<GameState?>(null)
        private set
    var summary by mutableStateOf<QuizSummary?>(null)
        private set
    var newRecord by mutableStateOf(false)
        private set
    /** Niveau dont on regarde les erreurs fréquentes. */
    var statsLevel by mutableStateOf<Level?>(null)
        private set
    var confirmingQuit by mutableStateOf(false)
        private set
    var progress by mutableStateOf(Progress())
        private set
    var settings by mutableStateOf(Settings())
        private set

    private val store = ProgressStore(application)
    private val sounds = AnswerSounds(application)
    private var session: QuizSession? = null
    private var level: Level? = null
    /** Écran d'où la partie a été lancée, et celui d'où les statistiques ont été ouvertes. */
    private var gameFrom = Screen.LEVELS
    private var statsFrom = Screen.HOME

    init {
        viewModelScope.launch { store.progress.collect { progress = it } }
        viewModelScope.launch { store.settings.collect { settings = it } }
        viewModelScope.launch {
            load = withContext(Dispatchers.IO) {
                runCatching {
                    fun read(path: String) = application.assets.open(path).bufferedReader().use { it.readText() }
                    val world = World.parse(read("geo/countries.json"), read("geo/world.geometry.json"))
                    LoadState.Ready(world, Levels.parse(read("game/levels.json"), world.countries))
                }.getOrElse { LoadState.Failed(it.message ?: it.toString()) }
            }
        }
    }

    fun chooseTopic(value: Topic) {
        topic = value
        screen = Screen.LEVELS
    }

    fun openSettings() { screen = Screen.SETTINGS }

    fun openStats(from: Screen) {
        statsFrom = from
        screen = Screen.STATS
    }

    fun showStatsOf(value: Topic) { topic = value }

    fun openStatsLevel(value: Level) {
        statsLevel = value
        screen = Screen.STATS_LEVEL
    }

    /** Erreurs fréquentes d'un niveau dans le thème choisi, avec leur nombre. */
    fun frequentMisses(of: Level): List<Pair<String, Tally>> = progress.frequentMisses(topic.name, of.targetIds, FREQUENT_SIZE)

    fun trainOnFrequentMisses() {
        val of = statsLevel ?: return
        val ids = frequentMisses(of).map { it.first }
        if (ids.isNotEmpty()) start(of.training(ids))
    }

    fun start(newLevel: Level) {
        // « Rejouer » part de l'écran de résultat : on garde alors le point de départ.
        if (screen != Screen.RESULT) gameFrom = screen
        level = newLevel
        session = QuizSession.shuffled(newLevel.targetIds, { SystemClock.elapsedRealtime() })
        summary = null
        refresh()
        screen = Screen.GAME
    }

    /** Un premier toucher sélectionne, un second sur le même pays valide. */
    fun tap(id: String?) {
        val state = game ?: return
        if (state.answer != null || id == null) return
        if (id == state.selectedId) confirm() else game = state.copy(selectedId = id)
    }

    fun confirm() {
        val selected = game?.selectedId ?: return
        val record = session?.answer(selected) ?: return
        if (settings.answerSounds) sounds.play(record.correct)
        refresh(record)
    }

    fun next() {
        val s = session ?: return
        s.next()
        if (s.phase == QuizSession.Phase.FINISHED) finish(s.summary()) else refresh()
    }

    private fun refresh(answer: AnswerRecord? = null) {
        val s = session ?: return
        val target = s.currentTarget ?: return
        game = GameState(level ?: return, topic, target, s.index + 1, s.total, s.score, answer?.selectedId, answer)
    }

    private fun finish(result: QuizSummary) {
        val current = level ?: return
        // Partie sur des erreurs, ou quittée avant la fin : elle compte dans les statistiques, pas dans les records.
        val whole = !current.partial && result.total == current.targetIds.size
        val outcome = progress.record(topic.progressKey, current.id, result, topic.name, countsForBest = whole)
        progress = outcome.progress
        newRecord = outcome.newRecord
        val saved = progress
        viewModelScope.launch { store.save(saved) }
        summary = result
        screen = Screen.RESULT
    }

    fun replay() { level?.let(::start) }

    fun replayMistakes() {
        val current = level ?: return
        val missed = summary?.missedTargetIds.orEmpty()
        if (missed.isNotEmpty()) start(current.training(missed))
    }

    fun elapsedMs(): Long = session?.elapsedMs() ?: 0

    /** Renvoie false sur l'accueil : Android ferme alors l'application. */
    fun back(): Boolean {
        when (screen) {
            Screen.HOME -> return false
            Screen.GAME -> confirmingQuit = true
            Screen.RESULT -> screen = gameFrom
            Screen.STATS -> screen = statsFrom
            Screen.STATS_LEVEL -> screen = Screen.STATS
            else -> screen = Screen.HOME
        }
        return true
    }

    /** Questions déjà jouées dans la partie en cours. */
    fun answered(): Int = session?.answers?.size ?: 0

    /** Quitter une partie entamée mène à son résultat, pour pouvoir rejouer les erreurs. */
    fun quit(really: Boolean) {
        confirmingQuit = false
        if (!really) return
        val played = session?.partialSummary()
        session = null
        if (played != null && played.total > 0) finish(played) else screen = gameFrom
    }

    fun setSounds(on: Boolean) { viewModelScope.launch { store.setAnswerSounds(on) } }

    fun resetProgress() { viewModelScope.launch { store.reset() } }

    override fun onCleared() = sounds.release()

    private companion object {
        const val FREQUENT_SIZE = 15
    }
}
