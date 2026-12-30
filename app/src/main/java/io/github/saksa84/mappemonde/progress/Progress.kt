package io.github.saksa84.mappemonde.progress

import io.github.saksa84.mappemonde.game.QuizSummary
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Meilleur résultat obtenu sur un niveau d'un mode. */
@Serializable
data class LevelBest(
    /** Lieux trouvés du premier coup. */
    val correct: Int,
    val total: Int,
    val timeMs: Long,
    /** Erreurs (compte surtout en mode Éliminer, où elles sont illimitées). */
    val errors: Int = 0,
) {
    val perfect: Boolean get() = total > 0 && correct == total
    val fraction: Float get() = if (total == 0) 0f else correct.toFloat() / total

    /** Plus de bonnes réponses ; à égalité, moins d'erreurs ; puis plus rapide. */
    fun isBetterThan(other: LevelBest?): Boolean = when {
        other == null -> true
        correct != other.correct -> correct > other.correct
        errors != other.errors -> errors < other.errors
        else -> timeMs < other.timeMs
    }
}

/**
 * Progression sauvegardée sur le téléphone : meilleurs résultats par niveau, mode et type de question,
 * et nombre de fois où chaque lieu a été manqué ou trouvé (statistiques et erreurs fréquentes).
 * Objet immuable : chaque partie produit une nouvelle progression.
 */
@Serializable
data class Progress(
    val schemaVersion: Int = 1,
    /** Clé : [key] (mode + niveau). */
    val best: Map<String, LevelBest> = emptyMap(),
    /** Clé d'erreur ([missKey] : type de question + lieu) → nombre de parties où elle a été commise. */
    val missCounts: Map<String, Int> = emptyMap(),
    /** Même clé → nombre de parties où le lieu a été trouvé. */
    val foundCounts: Map<String, Int> = emptyMap(),
    /** Même clé → nombre de fois de suite où le lieu a été trouvé depuis la dernière erreur. */
    val foundInARow: Map<String, Int> = emptyMap(),
    val gamesPlayed: Int = 0,
) {
    fun bestFor(mode: String, levelId: String): LevelBest? = best[key(mode, levelId)]

    /**
     * Ajoute une partie terminée.
     * @param countsForBest false pour une partie « rejouer les erreurs » : elle ne porte que sur
     *   une partie du niveau et ne doit pas devenir son meilleur score
     * @param question type de question de la partie : manquer le numéro du Cantal n'est pas manquer son nom
     */
    fun record(mode: String, levelId: String, summary: QuizSummary, question: String, countsForBest: Boolean = true): RecordOutcome {
        val result = LevelBest(summary.correct, summary.total, summary.durationMs, summary.mistakes.size)
        val k = key(mode, levelId)
        val newRecord = countsForBest && summary.total > 0 && result.isBetterThan(best[k])
        val misses = missCounts.toMutableMap()
        summary.missedTargetIds.forEach { id -> missKey(question, id).let { misses[it] = (misses[it] ?: 0) + 1 } }
        val found = foundCounts.toMutableMap()
        val streaks = foundInARow.toMutableMap()
        summary.missedTargetIds.forEach { streaks.remove(missKey(question, it)) }
        (summary.answers.map { it.targetId }.distinct() - summary.missedTargetIds.toSet()).forEach { id ->
            val m = missKey(question, id)
            found[m] = (found[m] ?: 0) + 1
            streaks[m] = (streaks[m] ?: 0) + 1
        }
        val updated = copy(
            best = if (newRecord) best + (k to result) else best,
            missCounts = misses,
            foundCounts = found,
            foundInARow = streaks,
            gamesPlayed = gamesPlayed + 1,
        )
        return RecordOutcome(updated, newRecord)
    }

    /** Part des lieux trouvés du premier coup, cumulée sur les meilleurs résultats d'un mode (0 à 1). */
    fun completion(mode: String, levels: List<Pair<String, Int>>): Float {
        val total = levels.sumOf { it.second }
        if (total == 0) return 0f
        val done = levels.sumOf { (id, size) -> (bestFor(mode, id)?.correct ?: 0).coerceAtMost(size) }
        return done.toFloat() / total
    }

    /** Erreurs et réussites cumulées sur ces lieux, pour un type de question. */
    fun tally(question: String, ids: Collection<String>) = Tally(
        missed = ids.sumOf { missCounts[missKey(question, it)] ?: 0 },
        found = ids.sumOf { foundCounts[missKey(question, it)] ?: 0 },
    )

    /**
     * Lieux les plus souvent manqués parmi [ids], du plus manqué au moins manqué ; à égalité, le moins souvent trouvé
     * d'abord. Un lieu trouvé [LEARNED] fois de suite est acquis : il quitte la liste jusqu'à la prochaine erreur.
     */
    fun frequentMisses(question: String, ids: Collection<String>, limit: Int): List<Pair<String, Tally>> =
        ids.filter { (foundInARow[missKey(question, it)] ?: 0) < LEARNED }
            .map { it to tally(question, listOf(it)) }
            .filter { it.second.missed > 0 }
            .sortedWith(compareByDescending<Pair<String, Tally>> { it.second.missed }.thenBy { it.second.found }.thenBy { it.first })
            .take(limit)

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        /** Réussites de suite qui font sortir un lieu des erreurs fréquentes. */
        const val LEARNED = 3

        private val json = Json { ignoreUnknownKeys = true }

        fun key(mode: String, levelId: String) = "$mode/$levelId"

        /** « CODE:DEP-15 » : le numéro du Cantal a été manqué. */
        fun missKey(question: String, id: String) = "$question:$id"

        /** Lecture tolérante : des données illisibles ne doivent jamais bloquer l'application. */
        fun fromJson(text: String?): Progress =
            text?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() } ?: Progress()
    }
}

data class RecordOutcome(val progress: Progress, val newRecord: Boolean)

/** Nombre d'erreurs et de réussites. */
data class Tally(val missed: Int, val found: Int) {
    val answers: Int get() = missed + found
    /** Part de réussite, de 0 à 1 ; null si rien n'a été joué. */
    val successRate: Float? get() = if (answers == 0) null else found.toFloat() / answers
}
