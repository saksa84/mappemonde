package io.github.saksa84.mappemonde.data

import io.github.saksa84.mappemonde.map.MapGeometry
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class Continent { EUROPE, ASIA, AFRICA, AMERICA, OCEANIA }

/**
 * Un pays du jeu.
 * @param id code ISO à deux lettres (« FR »), aussi utilisé pour son contour et son drapeau
 * @param note précision affichée après la réponse (capitale contestée, plusieurs capitales…)
 */
@Serializable
data class Country(
    val id: String,
    val name: String,
    val capital: String,
    val continent: Continent,
    val note: String? = null,
)

@Serializable
private data class CountriesFile(val schemaVersion: Int, val countries: List<Country>)

/** Pays et carte, lus dans assets/geo (fichiers produits par tools/build_world.py). */
class World(val countries: List<Country>, val geometry: MapGeometry) {
    private val byId = countries.associateBy { it.id }

    operator fun get(id: String): Country? = byId[id]

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(countriesJson: String, geometryJson: String): World {
            val file = json.decodeFromString<CountriesFile>(countriesJson)
            require(file.schemaVersion == 1) { "Version de données non prise en charge : ${file.schemaVersion}" }
            val geometry = MapGeometry.parse(geometryJson)
            val missing = file.countries.filter { geometry[it.id] == null }.map { it.id }
            require(missing.isEmpty()) { "Pays sans contour : $missing" }
            return World(file.countries, geometry)
        }
    }
}
