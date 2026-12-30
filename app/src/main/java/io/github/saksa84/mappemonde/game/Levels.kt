package io.github.saksa84.mappemonde.game

import io.github.saksa84.mappemonde.data.Continent
import io.github.saksa84.mappemonde.data.Country
import io.github.saksa84.mappemonde.map.MapBounds
import io.github.saksa84.mappemonde.map.Mercator
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ce que montre la consigne ; on touche toujours le pays sur la carte. */
enum class Topic {
    COUNTRY, CAPITAL, FLAG;

    /** Clé de progression : une par thème, avec le mode pour pouvoir en ajouter d'autres. */
    val progressKey: String get() = "FIND_$name"
}

/**
 * Niveau décrit par des critères, dans assets/game/levels.json.
 * @param continents pays de ces continents ; absent : tous
 * @param memberIds liste explicite de pays (prévu pour l'UE, l'OTAN…)
 * @param focus cadrage de départ : ouest, sud, est, nord, en degrés
 */
@Serializable
data class LevelConfig(
    val id: String,
    val name: String,
    val continents: List<Continent>? = null,
    val memberIds: List<String>? = null,
    val focus: List<Double>? = null,
)

@Serializable
private data class LevelsFile(val schemaVersion: Int, val levels: List<LevelConfig>)

/**
 * @param targetIds pays demandés
 * @param playableIds pays qu'on peut toucher : tout le niveau, même quand on ne rejoue que quelques erreurs, sinon
 *   les seuls pays clairs de la carte donneraient la réponse
 * @param partial partie qui ne porte que sur des erreurs : elle compte dans les statistiques, pas dans les records
 */
data class Level(
    val id: String,
    val name: String,
    val targetIds: List<String>,
    val focus: MapBounds?,
    val playableIds: List<String> = targetIds,
    val partial: Boolean = false,
) {
    /** Partie d'entraînement limitée à [ids]. */
    fun training(ids: List<String>) = copy(targetIds = ids, partial = true)
}

object Levels {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String, countries: List<Country>): List<Level> {
        val file = json.decodeFromString<LevelsFile>(text)
        require(file.schemaVersion == 1) { "Version de niveaux non prise en charge : ${file.schemaVersion}" }
        return file.levels.map { level ->
            val ids = countries.filter {
                (level.continents == null || it.continent in level.continents) && (level.memberIds == null || it.id in level.memberIds)
            }.map { it.id }
            require(ids.isNotEmpty()) { "Niveau vide : ${level.id}" }
            Level(level.id, level.name, ids, level.focus?.let { (west, south, east, north) -> Mercator.bounds(west, south, east, north) })
        }
    }
}
