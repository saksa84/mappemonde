package io.github.saksa84.mappemonde.data

import io.github.saksa84.mappemonde.game.Levels
import io.github.saksa84.mappemonde.map.HitTester
import io.github.saksa84.mappemonde.map.MapPoint
import io.github.saksa84.mappemonde.map.Mercator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

/** Vérifie les vrais fichiers livrés dans l'application. */
class RealWorldTest {
    private val assets = File("src/main/assets")
    private val world = World.parse(File(assets, "geo/countries.json").readText(), File(assets, "geo/world.geometry.json").readText())
    private val levels = Levels.parse(File(assets, "game/levels.json").readText(), world.countries)
    private val hitTester = HitTester(world.geometry.shapes, Mercator.WORLD_WIDTH)

    @Test
    fun has197CountriesWithUniqueIdsNamesAndCapitals() {
        assertEquals(197, world.countries.size)
        assertEquals(197, world.countries.map { it.id }.toSet().size)
        assertEquals(197, world.countries.map { it.name }.toSet().size)
        assertEquals(197, world.countries.map { it.capital }.toSet().size)
    }

    @Test
    fun everyCountryHasItsFlag() {
        val flags = File(assets, "flags").list()!!.toSet()
        assertEquals(world.countries.map { it.id + ".webp" }.toSet(), flags)
    }

    @Test
    fun continentsAreSeparateAndCoverTheWorld() {
        assertEquals(listOf("europe", "asia", "africa", "america", "oceania", "world"), levels.map { it.id })
        val continents = levels.dropLast(1).flatMap { it.targetIds }
        assertEquals(197, continents.size)
        assertEquals(levels.last().targetIds.toSet(), continents.toSet())
    }

    @Test
    fun everyCapitalIsInOrNextToItsCountry() {
        val wrong = world.geometry.shapes.filter { s ->
            !s.contains(s.marker.x, s.marker.y) && s.distanceToEdge(s.marker.x, s.marker.y) > 150f // 15 km
        }.map { it.id }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun everyCountryIsInsideTheStartingViewOfItsLevel() {
        for (level in levels) {
            val focus = level.focus ?: world.geometry.bounds
            val outside = level.targetIds.filter { id -> world.geometry[id]!!.marker.let { !focus.contains(it.x, it.y) } }
            assertEquals(level.id, emptyList<String>(), outside)
        }
    }

    /** Sur un écran de 412 dp de large, dans la vue de départ de chaque continent, viser le point suffit. */
    @Test
    fun everyTinyCountryCanBeTouchedInItsStartingView() {
        for (level in levels.dropLast(1)) {
            val dp = level.focus!!.width / 412f
            val accepted = level.targetIds.toSet()
            for (id in level.targetIds) {
                val shape = world.geometry[id]!!
                if (shape.area >= 64 * dp * dp) continue
                assertEquals(id, hitTester.hit(shape.marker, 18 * dp, 64 * dp * dp) { it.id in accepted })
            }
        }
    }

    /** Une fois zoomé, l'intérieur de chaque pays sélectionne bien ce pays, enclaves comprises. */
    @Test
    fun theInsideOfEveryCountrySelectsIt() {
        for (shape in world.geometry.shapes) {
            assertTrue(shape.id, shape.contains(shape.label.x, shape.label.y))
            assertEquals(shape.id, hitTester.hit(shape.label))
        }
    }

    /** La carte boucle : un pays répond de la même façon un ou deux tours plus loin. */
    @Test
    fun everyCountryCanBeTouchedAfterGoingAroundTheWorld() {
        for (shape in world.geometry.shapes) for (turn in listOf(-2, -1, 1, 2)) {
            assertEquals(shape.id, hitTester.hit(shape.label.copy(x = shape.label.x + turn * Mercator.WORLD_WIDTH), tolerance = 1f))
        }
    }

    @Test
    fun touchingTheSeaBetweenIslandsSelectsTheIslandState() {
        for (id in listOf("MV", "KI", "TV", "MH", "FM", "SC")) {
            val shape = world.geometry[id]!!
            assertTrue(id, shape.reach > 0)
            assertEquals(id, hitTester.hit(MapPoint(shape.marker.x + 120f, shape.marker.y + 120f)))
        }
    }

    @Test
    fun lookAlikeFlagsAreOnDifferentContinents() {
        for ((a, b) in listOf("TD" to "RO", "ID" to "MC")) assertFalse(world[a]!!.continent == world[b]!!.continent)
    }

    @Test
    fun pacificIsNotSplit() {
        val oceania = levels.first { it.id == "oceania" }.targetIds.map { world.geometry[it]!!.marker }
        assertTrue(oceania.all { a -> oceania.all { b -> hypot(a.x - b.x, a.y - b.y) < 110_000f } })
    }
}
