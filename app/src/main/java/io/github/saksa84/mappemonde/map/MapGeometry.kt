package io.github.saksa84.mappemonde.map

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

/** Point dans le repère de la carte : unités de 100 m à l'équateur, y vers le bas. */
data class MapPoint(val x: Float, val y: Float)

data class MapBounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
    val width: Float get() = maxX - minX
    val height: Float get() = maxY - minY

    fun contains(x: Float, y: Float): Boolean = x in minX..maxX && y in minY..maxY
    fun expandedBy(margin: Float) = MapBounds(minX - margin, minY - margin, maxX + margin, maxY + margin)
    fun overlaps(other: MapBounds) = minX <= other.maxX && maxX >= other.minX && minY <= other.maxY && maxY >= other.minY
}

/** Même projection que tools/build_world.py : sert seulement à placer les cadrages des niveaux. */
object Mercator {
    private const val RADIUS = 63_781.37 // unités de 100 m

    /** Largeur d'un tour du monde (360°) : la carte se répète tous les [WORLD_WIDTH]. */
    const val WORLD_WIDTH = (2 * PI * RADIUS).toFloat()

    fun project(lon: Double, lat: Double) =
        MapPoint((RADIUS * lon * PI / 180).toFloat(), (-RADIUS * ln(tan(PI / 4 + lat * PI / 360))).toFloat())

    fun bounds(west: Double, south: Double, east: Double, north: Double): MapBounds {
        val a = project(west, north)
        val b = project(east, south)
        return MapBounds(a.x, a.y, b.x, b.y)
    }
}

/**
 * Contour d'un pays : anneaux fermés aplatis [x0, y0, x1, y1…], trous et îles compris (règle pair-impair).
 * @param label point intérieur, loin des bords
 * @param marker capitale : c'est là que se place le point d'un pays trop petit pour être vu
 * @param reach États insulaires : distance en mer jusqu'à laquelle un toucher sélectionne le pays (0 : aucune)
 */
class MapShape(
    val id: String,
    val rings: List<FloatArray>,
    val label: MapPoint,
    val marker: MapPoint = label,
    val reach: Float = 0f,
) {
    val bounds: MapBounds = run {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (ring in rings) for (i in ring.indices step 2) {
            minX = min(minX, ring[i]); maxX = max(maxX, ring[i])
            minY = min(minY, ring[i + 1]); maxY = max(maxY, ring[i + 1])
        }
        MapBounds(minX, minY, maxX, maxY)
    }

    /** Surface approchée (trous comptés en plus), en unités de carte au carré. */
    val area: Float = rings.sumOf { ring ->
        var twice = 0.0
        val n = ring.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            twice += ring[2 * i].toDouble() * ring[2 * j + 1] - ring[2 * j].toDouble() * ring[2 * i + 1]
        }
        abs(twice) / 2
    }.toFloat()

    fun contains(x: Float, y: Float): Boolean {
        if (!bounds.contains(x, y)) return false
        var inside = false
        for (ring in rings) {
            val n = ring.size / 2
            var j = n - 1
            for (i in 0 until n) {
                val xi = ring[2 * i]; val yi = ring[2 * i + 1]
                val xj = ring[2 * j]; val yj = ring[2 * j + 1]
                if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
                j = i
            }
        }
        return inside
    }

    fun distanceToEdge(x: Float, y: Float): Float {
        var best = Float.MAX_VALUE
        for (ring in rings) {
            val n = ring.size / 2
            var j = n - 1
            for (i in 0 until n) {
                best = min(best, distanceToSegment(x, y, ring[2 * j], ring[2 * j + 1], ring[2 * i], ring[2 * i + 1]))
                j = i
            }
        }
        return best
    }

    private fun distanceToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSq = dx * dx + dy * dy
        val t = if (lengthSq == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / lengthSq).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
}

/** Carte prête à dessiner, déjà projetée (world.geometry.json). [context] : territoires de fond, non touchables. */
class MapGeometry(val shapes: List<MapShape>, val context: List<MapShape>, val bounds: MapBounds, val maxZoom: Float) {
    private val byId = shapes.associateBy { it.id }

    /** Un tour du monde exactement. [bounds] est plus large : les îles du Pacifique y dépassent 180° pour rester groupées. */
    val oneTurn = bounds.copy(maxX = bounds.minX + Mercator.WORLD_WIDTH)

    operator fun get(id: String): MapShape? = byId[id]

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): MapGeometry {
            val file = json.decodeFromString<GeometryFile>(text)
            require(file.schemaVersion == 1) { "Version de géométrie non prise en charge : ${file.schemaVersion}" }
            return MapGeometry(
                shapes = file.features.map { f ->
                    MapShape(f.id, f.polygons.flatten().map { it.toFloatArray() }, f.label.toPoint(), f.capital.toPoint(), f.reach)
                },
                context = file.context.mapIndexed { i, c -> MapShape("fond-$i", c.polygons.flatten().map { it.toFloatArray() }, MapPoint(0f, 0f)) },
                bounds = MapBounds(file.bounds[0], file.bounds[1], file.bounds[2], file.bounds[3]),
                maxZoom = file.maxZoom,
            )
        }

        private fun List<Float>.toPoint() = MapPoint(this[0], this[1])
    }
}

@Serializable
private data class Feature(
    val id: String,
    val label: List<Float>,
    val capital: List<Float>,
    val reach: Float = 0f,
    val polygons: List<List<List<Float>>>,
)

@Serializable
private data class Background(val polygons: List<List<List<Float>>>)

@Serializable
private data class GeometryFile(
    val schemaVersion: Int,
    val bounds: List<Float>,
    val maxZoom: Float,
    val features: List<Feature>,
    val context: List<Background>,
)
