package com.canopy.cartera.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.canopy.cartera.R

object C {
    val Paper = Color(0xFFECEAE4)
    val Card = Color(0xFFF7F5F0)
    val Ink = Color(0xFF151515)
    val Muted = Color(0xFF7A7872)
    val Line = Color(0xFFD6D3CB)
    val Orange = Color(0xFFF08A1C)
    val Red = Color(0xFFE4472B)
}

val Grotesk = FontFamily(
    Font(R.font.grotesk_400, FontWeight.Normal),
    Font(R.font.grotesk_600, FontWeight.SemiBold),
    Font(R.font.grotesk_800, FontWeight.ExtraBold),
)

object T {
    val title = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, letterSpacing = (-0.5).sp, color = C.Ink)
    val head = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = C.Ink)
    val body = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Normal, fontSize = 15.sp, color = C.Ink)
    val small = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Normal, fontSize = 13.sp, color = C.Muted)
    val label = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.6.sp, color = C.Muted)
}

@Composable
fun CarteraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.Ink, onPrimary = C.Paper, secondary = C.Orange,
            background = C.Paper, surface = C.Card, onSurface = C.Ink, onBackground = C.Ink,
            surfaceContainerHigh = C.Card, outline = C.Line,
        ),
        content = content,
    )
}

@Composable
fun Tx(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(text, modifier = modifier, style = style, textAlign = textAlign, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
