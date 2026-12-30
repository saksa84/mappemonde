package io.github.saksa84.mappemonde.map

import kotlin.math.hypot
import kotlin.math.min

/**
 * Trouve le pays touché. Un pays trop petit à l'écran est dessiné comme un point ; ce point est une cible à part
 * entière, sinon toucher le Vatican choisirait toujours l'Italie.
 *
 * Ordre : pays minuscule touché exactement ; point proche, s'il est plus près que le centre du grand pays touché ;
 * pays qui contient le toucher ; pays ou point le plus proche du doigt ; en mer, État insulaire voisin.
 *
 * @param period largeur d'un tour si la carte boucle d'est en ouest (0 : elle ne boucle pas)
 */
class HitTester(private val shapes: List<MapShape>, private val period: Float = 0f) {

    /**
     * @param tolerance rayon du doigt, en unités de carte
     * @param markerArea surface sous laquelle un pays est dessiné comme un point à ce zoom
     */
    fun hit(point: MapPoint, tolerance: Float = 0f, markerArea: Float = 0f, accept: (MapShape) -> Boolean = { true }): String? {
        val candidates = shapes.filter(accept)
        val points = copiesOf(point)
        val containing = candidates.filter { s -> points.any { s.contains(it.x, it.y) } }.minByOrNull { it.area }
        if (containing != null) {
            if (containing.area < markerArea) return containing.id
            val marker = candidates.filter { it.area < markerArea }.minByOrNull { it.markerDistance(points) }
            val distance = marker?.markerDistance(points) ?: Float.MAX_VALUE
            val toCenter = points.minOf { hypot(it.x - containing.label.x, it.y - containing.label.y) }
            return if (marker != null && distance <= tolerance * INSIDE && distance < toCenter) marker.id else containing.id
        }
        nearest(candidates, points) { tolerance to (it.area < markerArea) }?.let { return it }
        return nearest(candidates, points) { it.reach to false }
    }

    /** Le même endroit, un tour plus à l'ouest et plus à l'est. */
    private fun copiesOf(point: MapPoint): List<MapPoint> =
        if (period == 0f) listOf(point) else (-1..1).map { point.copy(x = point.x.mod(period) + it * period) }

    private fun nearest(candidates: List<MapShape>, points: List<MapPoint>, rule: (MapShape) -> Pair<Float, Boolean>): String? {
        var bestId: String? = null
        var best = Float.MAX_VALUE
        for (shape in candidates) {
            val (limit, isMarker) = rule(shape)
            if (limit <= 0f) continue
            val reachable = shape.bounds.expandedBy(limit)
            val near = points.filter { reachable.contains(it.x, it.y) }
            if (near.isEmpty()) continue
            var distance = near.minOf { shape.distanceToEdge(it.x, it.y) }
            if (isMarker) distance = min(distance, shape.markerDistance(near))
            if (distance <= limit && distance < best) {
                best = distance
                bestId = shape.id
            }
        }
        return bestId
    }

    private fun MapShape.markerDistance(points: List<MapPoint>) = points.minOf { hypot(it.x - marker.x, it.y - marker.y) }

    private companion object {
        /** À l'intérieur d'un grand pays, il faut viser le point voisin plus précisément qu'en mer. */
        const val INSIDE = 0.65f
    }
}
