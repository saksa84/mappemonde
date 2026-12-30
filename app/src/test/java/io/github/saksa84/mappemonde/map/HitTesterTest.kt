package io.github.saksa84.mappemonde.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HitTesterTest {
    private fun square(id: String, x: Float, y: Float, side: Float, reach: Float = 0f) = MapShape(
        id, listOf(floatArrayOf(x, y, x + side, y, x + side, y + side, x, y + side)), MapPoint(x + side / 2, y + side / 2), reach = reach,
    )

    private val big = square("big", 0f, 0f, 100f)
    private val enclave = square("enclave", 70f, 70f, 1f)
    private val island = square("island", 200f, 0f, 2f, reach = 30f)
    private val tester = HitTester(listOf(big, enclave, island))

    @Test
    fun tinyEnclaveWinsNearItsMarker() = assertEquals("enclave", tester.hit(MapPoint(74f, 70f), tolerance = 10f, markerArea = 25f))

    @Test
    fun bigCountryWinsAwayFromTheMarker() = assertEquals("big", tester.hit(MapPoint(60f, 60f), tolerance = 10f, markerArea = 25f))

    @Test
    fun enclaveIsNoLongerEnlargedOnceZoomedIn() = assertEquals("big", tester.hit(MapPoint(74f, 70f), tolerance = 10f, markerArea = 0.5f))

    @Test
    fun seaNearAnIslandStateSelectsIt() = assertEquals("island", tester.hit(MapPoint(225f, 0f), tolerance = 1f))

    @Test
    fun openSeaSelectsNothing() = assertNull(tester.hit(MapPoint(300f, 300f), tolerance = 10f))

    @Test
    fun countriesOutsideTheLevelAreIgnored() = assertNull(tester.hit(MapPoint(50f, 50f)) { it.id == "island" })
}
