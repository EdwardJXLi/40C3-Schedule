package de.cccschedule

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class Theme(val label: String) {
    Congress("40C3 Theme"),
    Proportional("40C3 (proportional font)"),
    Previous("39C3 Theme"),
    Dark("Hub Theme - dark"),
    Contrast("Hub Theme - high contrast - dark"),
    Light("Hub Theme - light")
}

private val hack = FontFamily(Font(R.font.hack), Font(R.font.hack_bold, FontWeight.Bold))
val tracks = linkedMapOf(
    "Hardware" to Color(0xffc892d6),
    "Chaos Community Creations" to Color(0xff7eae83),
    "Art, Culture and Beauty" to Color(0xffffbc40),
    "Ethics, Society and Politics" to Color(0xffea6f82),
    "Science" to Color(0xff15ada3),
    "Security and Hacking" to Color(0xff9fa4e8),
    "Entertainment" to Color(0xffb69d93)
)

fun trackColor(track: String) = tracks[track]

val LocalGerman = staticCompositionLocalOf { false }
@Composable
fun tr(english: String, german: String) = if (LocalGerman.current) german else english

private val congress = darkColorScheme(
    primary = Color(0xffffbc40), onPrimary = Color(0xff001300),
    secondary = Color(0xff75b44b), tertiary = Color(0xff0dcaf0), onTertiary = Color(0xff001300),
    background = Color(0xff001300), onBackground = Color(0xffebedf0),
    surface = Color(0xff232623), onSurface = Color(0xffebedf0),
    surfaceVariant = Color(0xff495057), onSurfaceVariant = Color(0xffb7c1d1),
    surfaceContainer = Color(0xff232623), outline = Color(0xff495057),
    error = Color(0xffea6f82)
)

private val hubDark = congress.copy(
    background = Color.Black, surface = Color(0xff14171b), surfaceContainer = Color(0xff14171b),
    surfaceVariant = Color(0xff232931), primary = Color(0xff6ea8fe), secondary = Color(0xffdee2e6),
    tertiary = Color(0xffe2e7ef)
)

@Composable
fun ScheduleTheme(theme: Theme, german: Boolean, content: @Composable () -> Unit) {
    val scheme = when (theme) {
        Theme.Congress, Theme.Proportional -> congress
        Theme.Previous -> congress.copy(
            background = Color(0xff141414), surface = Color(0xff242424), surfaceContainer = Color(0xff242424),
            primary = Color(0xff66f666), secondary = Color(0xffb99fff), tertiary = Color(0xff00f000)
        )
        Theme.Dark -> hubDark
        Theme.Contrast -> hubDark.copy(
            onSurface = Color.White, onBackground = Color.White, onSurfaceVariant = Color.White,
            outline = Color.White, secondary = Color.White, primary = Color.Yellow
        )
        Theme.Light -> lightColorScheme(
            background = Color.White, surface = Color(0xfff7f8fb), surfaceContainer = Color.White,
            surfaceVariant = Color(0xffe9ecef), onSurfaceVariant = Color(0xff495057),
            onSurface = Color(0xff212529), onBackground = Color(0xff212529),
            primary = Color(0xff0757c5), secondary = Color(0xff495057),
            tertiary = Color(0xff263248), onTertiary = Color.White
        )
    }
    val font = if (theme == Theme.Congress) hack else FontFamily.SansSerif
    val type = Typography()
    val typography = type.copy(
        bodySmall = type.bodySmall.copy(fontFamily = font),
        bodyMedium = type.bodyMedium.copy(fontFamily = font),
        bodyLarge = type.bodyLarge.copy(fontFamily = font),
        headlineSmall = type.headlineSmall.copy(fontFamily = font),
        labelLarge = type.labelLarge.copy(fontFamily = font)
    )
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(
            LocalGerman provides german,
            LocalTextStyle provides TextStyle(fontFamily = font, fontSize = 15.sp, color = scheme.onBackground),
            content = content
        )
    }
}
