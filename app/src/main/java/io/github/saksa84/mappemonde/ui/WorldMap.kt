package io.github.saksa84.mappemonde.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.saksa84.mappemonde.map.HitTester
import io.github.saksa84.mappemonde.map.MapBounds
import io.github.saksa84.mappemonde.map.MapGeometry
import io.github.saksa84.mappemonde.map.MapShape
import io.github.saksa84.mappemonde.map.MapViewport
import io.github.saksa84.mappemonde.map.Mercator

/**
 * Carte du monde : zoom à deux doigts, déplacement, toucher. Elle boucle : après l'Asie, vers l'est, vient l'Amérique.
 * @param playable pays du niveau ; les autres sont grisés et ne répondent pas
 * @param colors couleur des pays mis en évidence (sélection, bonne réponse, erreur)
 * @param reveal pays à montrer après une réponse : la carte s'y déplace, puis revient au cadrage du joueur
 * @param recenterKey changer cette valeur remet le cadrage de départ
 */
@Composable
fun WorldMap(
    geometry: MapGeometry,
    playable: Set<String>,
    colors: Map<String, Color>,
    focus: MapBounds?,
    reveal: String?,
    recenterKey: Int,
    onTap: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val paths = remember(geometry) { geometry.shapes.associate { it.id to it.toPath() } }
    val background = remember(geometry) { geometry.context.map { it to it.toPath() } }
    // Les grands pays d'abord : un petit État enclavé reste au-dessus de son voisin.
    val ordered = remember(geometry) { geometry.shapes.sortedByDescending { it.area } }
    val hitTester = remember(geometry) { HitTester(geometry.shapes, PERIOD) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var viewport by remember { mutableStateOf<MapViewport?>(null) }
    // Cadrage du joueur, à lui rendre après la réponse.
    var beforeReveal by remember { mutableStateOf<MapViewport?>(null) }

    LaunchedEffect(size, focus, recenterKey) {
        if (size == IntSize.Zero) return@LaunchedEffect
        val w = size.width.toFloat()
        val h = size.height.toFloat()
        beforeReveal = null
        viewport = focus?.let { MapViewport.focused(geometry.oneTurn, it, w, h, margin = 0.02f, maxZoom = geometry.maxZoom, wraps = true) }
            ?: MapViewport.fit(geometry.oneTurn, w, h, margin = 0f, maxZoom = geometry.maxZoom)
    }
    LaunchedEffect(reveal) {
        val current = viewport ?: return@LaunchedEffect
        val shape = reveal?.let { geometry[it] }
        if (shape == null) {
            beforeReveal?.let { viewport = it }
            beforeReveal = null
            return@LaunchedEffect
        }
        val w = size.width.toFloat()
        val h = size.height.toFloat()
        // Le haut de la carte est caché par la fiche de réponse.
        val marker = shape.marker.let { it.copy(x = it.x + current.nearestTurn(it.x, PERIOD, w) * PERIOD) }
        val at = current.toScreen(marker)
        if (at.x in w * 0.08f..w * 0.92f && at.y in h * 0.3f..h * 0.92f) return@LaunchedEffect
        beforeReveal = current
        // On recentre sur la réponse et on dézoome un peu, pour garder des repères autour d'elle.
        val scale = (current.scale / 2).coerceAtLeast(current.minScale)
        viewport = current.copy(scale = scale, offsetX = w / 2 - marker.x * scale, offsetY = h / 2 - marker.y * scale)
            .constrainedTo(geometry.oneTurn, w, h, wraps = true)
    }

    val currentTap by rememberUpdatedState(onTap)
    val currentPlayable by rememberUpdatedState(playable)

    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged { size = it }
            .pointerInput(geometry) {
                detectTransformGestures { center, pan, zoom, _ ->
                    viewport = viewport?.zoomedAt(center.x, center.y, zoom)?.pannedBy(pan.x, pan.y)
                        ?.constrainedTo(geometry.oneTurn, this.size.width.toFloat(), this.size.height.toFloat(), wraps = true)
                }
            }
            .pointerInput(geometry) {
                detectTapGestures { tap ->
                    val vp = viewport ?: return@detectTapGestures
                    val side = vp.markerRadius().toPx() * 2 / vp.scale
                    currentTap(hitTester.hit(vp.toMap(tap.x, tap.y), FINGER.toPx() / vp.scale, side * side) { it.id in currentPlayable })
                }
            },
    ) {
        drawRect(QuizColors.Sea)
        val vp = viewport ?: return@Canvas
        // Une copie de la carte par tour visible : d'habitude une ou deux, côte à côte.
        val views = vp.turns(geometry.bounds, PERIOD, this.size.width).map { vp.atTurn(it, PERIOD) }
        val border = Stroke(0.8.dp.toPx() / vp.scale, join = StrokeJoin.Round)
        val outline = Stroke(1.2.dp.toPx() / vp.scale, join = StrokeJoin.Round)
        val radius = vp.markerRadius().toPx()
        val markerSide = radius * 2 / vp.scale
        for (view in views) {
            val visible = view.visible(this.size.width, this.size.height)
            withTransform({
                translate(view.offsetX, view.offsetY)
                scale(view.scale, view.scale, pivot = Offset.Zero)
            }) {
                for ((shape, path) in background) {
                    if (!shape.bounds.overlaps(visible)) continue
                    drawPath(path, QuizColors.LandOutOfLevel)
                    drawPath(path, QuizColors.Border.copy(alpha = 0.4f), style = border)
                }
                for (shape in ordered) {
                    if (!shape.bounds.overlaps(visible)) continue
                    val path = paths.getValue(shape.id)
                    drawPath(path, colors[shape.id] ?: if (shape.id in playable) QuizColors.Land else QuizColors.LandOutOfLevel)
                    drawPath(path, QuizColors.Border, style = border)
                }
                for (id in colors.keys) paths[id]?.let { drawPath(it, QuizColors.Outline, style = outline) }
            }
        }
        // Pays mis en couleur mais petit à ce zoom : un cercle aide à le repérer.
        val small = 26.dp.toPx() / vp.scale
        for (view in views) for ((id, color) in colors) {
            val shape = geometry[id]?.takeIf { it.area < small * small } ?: continue
            val at = view.toScreen(if (shape.area < markerSide * markerSide) shape.marker else shape.label).let { Offset(it.x, it.y) }
            drawCircle(color.copy(alpha = 0.3f), 22.dp.toPx(), at)
            drawCircle(QuizColors.Border, 22.dp.toPx(), at, style = Stroke(2.dp.toPx()))
        }
        // Pays trop petits à ce zoom : un point de taille fixe, posé sur leur capitale.
        val markers = ordered.filter { it.id in playable && it.area < markerSide * markerSide }.sortedBy { it.id in colors }
        for (view in views) for (shape in markers) {
            val at = view.toScreen(shape.marker).let { Offset(it.x, it.y) }
            drawCircle(colors[shape.id] ?: QuizColors.Land, radius, at)
            drawCircle(QuizColors.Outline, radius, at, style = Stroke(1.2.dp.toPx()))
        }
    }
}

private val FINGER = 18.dp
private const val PERIOD = Mercator.WORLD_WIDTH

/** Rayon du point d'un petit pays : discret sur la vue du monde, où il cacherait ses voisins, plus gros en zoomant. */
private fun MapViewport.markerRadius() = (1f + 0.6f * scale / minScale).coerceAtMost(4f).dp

private fun MapShape.toPath() = Path().apply {
    fillType = PathFillType.EvenOdd
    for (ring in rings) {
        moveTo(ring[0], ring[1])
        for (i in 2 until ring.size step 2) lineTo(ring[i], ring[i + 1])
        close()
    }
}
