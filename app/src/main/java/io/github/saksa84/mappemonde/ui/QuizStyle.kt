package io.github.saksa84.mappemonde.ui

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.saksa84.mappemonde.R

/** Palette de France Geography Quiz, avec un bleu clair pour les icônes des menus. */
object QuizColors {
    val BackgroundTop = Color(0xFF0E4F57)
    val BackgroundBottom = Color(0xFF138C93)
    val Tile = Color(0xFF0A3B41)
    val Icon = Color(0xFF8CCBEA)
    val OnDark = Color(0xFFF2F5F5)
    val Muted = Color(0xFFB5CACC)
    val Accent = Color(0xFFFFC94D) // consigne, sélection en attente
    val Correct = Color(0xFF3CC56E)
    val Wrong = Color(0xFFE5534B)

    // Carte : terres grises neutres (aucun indice) et frontières blanches.
    val Sea = Color(0xFF1D5E66)
    val Land = Color(0xFFC9CFCF)
    val LandOutOfLevel = Color(0xFF6C8487)
    val Border = Color.White
    val Outline = Color(0xFF263033)
}

@Composable
fun QuizTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = QuizColors.Accent, onPrimary = QuizColors.Tile, background = QuizColors.BackgroundTop, onBackground = QuizColors.OnDark,
        surface = QuizColors.Tile, onSurface = QuizColors.OnDark, surfaceContainerHigh = QuizColors.Tile, onSurfaceVariant = QuizColors.Muted,
    ),
    content = content,
)

/** Fond dégradé, contenu tenu à l'écart des barres système. */
@Composable
fun QuizBackground(content: @Composable BoxScope.() -> Unit) = Box(
    Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(QuizColors.BackgroundTop, QuizColors.BackgroundBottom)))
        .safeDrawingPadding(),
    content = content,
)

/** Titre d'écran, avec un bouton retour sauf sur l'accueil. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null) =
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            BackButton(onBack)
            Spacer(Modifier.width(12.dp))
        }
        Column {
            Text(title, color = QuizColors.OnDark, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = QuizColors.Muted, fontSize = 16.sp)
        }
    }

@Composable
fun BackButton(onBack: () -> Unit) {
    val description = stringResource(R.string.back)
    Box(
        Modifier.size(48.dp).background(QuizColors.Tile.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text("‹", color = QuizColors.OnDark, fontSize = 32.sp) }
}

/** Grille des menus : trois tuiles par ligne sur un téléphone, davantage en paysage. */
@Composable
fun MenuGrid(content: LazyGridScope.() -> Unit) = LazyVerticalGrid(
    columns = GridCells.Adaptive(104.dp),
    contentPadding = PaddingValues(12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    content = content,
)

/**
 * Tuile de menu : icône bleue, nom, puis barre de progression.
 * @param progress de 0 à 1 ; null pour ne pas afficher de barre
 * @param perfect étoile : niveau réussi sans faute
 */
@Composable
fun MenuTile(@DrawableRes icon: Int, title: String, onClick: () -> Unit, detail: String? = null, progress: Float? = null, perfect: Boolean = false) = Box(
    Modifier.aspectRatio(0.82f).background(QuizColors.Tile, RoundedCornerShape(4.dp)).clickable(role = Role.Button, onClick = onClick).padding(8.dp),
) {
    if (perfect) Text("★", Modifier.align(Alignment.TopEnd), color = QuizColors.Accent, fontSize = 20.sp)
    Column(Modifier.align(Alignment.Center).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(icon), null, Modifier.size(58.dp), tint = QuizColors.Icon)
        Text(
            title, Modifier.padding(top = 6.dp), color = QuizColors.OnDark, fontSize = if (title.length > 10) 15.sp else 18.sp,
            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1,
        )
        if (detail != null) Text(detail, color = QuizColors.Muted, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1)
    }
    if (progress != null) Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
        LinearProgressIndicator(
            { progress }, Modifier.fillMaxWidth(0.9f), color = QuizColors.OnDark, trackColor = QuizColors.Muted.copy(alpha = 0.35f), drawStopIndicator = {},
        )
        Text(stringResource(R.string.percent, (progress * 100).toInt()), color = QuizColors.Muted, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
fun GameButton(text: String, onClick: () -> Unit, enabled: Boolean = true) = Button(
    onClick, Modifier.fillMaxWidth().height(56.dp), enabled, shape = RoundedCornerShape(4.dp),
    colors = ButtonDefaults.buttonColors(
        containerColor = QuizColors.Tile, contentColor = QuizColors.OnDark,
        disabledContainerColor = QuizColors.Tile.copy(alpha = 0.4f), disabledContentColor = QuizColors.OnDark.copy(alpha = 0.4f),
    ),
) { Text(text, fontSize = 22.sp, maxLines = 1) }

/** Drapeau à sa vraie forme : le cadre épouse ses proportions (carré pour la Suisse, fanions pour le Népal). */
@Composable
fun Flag(id: String, description: String?, height: Dp, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val image = remember(id) { assets.open("flags/$id.webp").use(BitmapFactory::decodeStream).asImageBitmap() }
    val frame = if (id == "NP") Modifier else Modifier.border(1.dp, QuizColors.Muted)
    Image(image, description, modifier.height(height).then(frame), contentScale = ContentScale.Fit)
}

/** 83 456 ms → « 1:23.4 ». */
fun formatDuration(ms: Long): String {
    val tenths = ms / 100
    return "%d:%02d.%d".format(tenths / 600, tenths / 10 % 60, tenths % 10)
}
