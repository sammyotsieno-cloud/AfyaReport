package ke.co.afyareport.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RegisterScheme = lightColorScheme(
    primary = Indigo, onPrimary = Color.White,
    primaryContainer = IndigoSoft, onPrimaryContainer = IndigoDeep,
    secondary = Stamp, onSecondary = Color.White,
    secondaryContainer = StampSoft, onSecondaryContainer = StampDeep,
    tertiary = Amber, onTertiary = Color.White,
    tertiaryContainer = AmberSoft, onTertiaryContainer = AmberDeep,
    background = Paper, onBackground = Ink,
    surface = Paper, onSurface = Ink,
    surfaceVariant = PaperSunk, onSurfaceVariant = InkSoft,
    surfaceContainerLowest = PaperRaised, surfaceContainerLow = Paper,
    surfaceContainer = PaperMid, surfaceContainerHigh = PaperSunk,
    surfaceContainerHighest = PaperDeep,
    outline = RuleStrong, outlineVariant = Rule,
    error = Alert, onError = Color.White,
    errorContainer = AlertSoft, onErrorContainer = Alert
)

private val RegisterShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/** Register Book is a paper look, so it stays light even when the phone is in dark mode. */
@Composable
fun AfyaTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(colorScheme = RegisterScheme, typography = AfyaTypography, shapes = RegisterShapes, content = content)
}
