package com.canopy.cartera.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.canopy.cartera.data.Code
import com.canopy.cartera.data.Codes
import com.canopy.cartera.data.Fld
import com.canopy.cartera.data.Pass
import com.canopy.cartera.data.PassStore

/** Imagen del pase (logo, strip, thumbnail…) respetando su proporción. */
@Composable
fun PassImage(p: Pass, name: String, modifier: Modifier, scale: ContentScale = ContentScale.Fit) {
    val bmp = remember(p.id, p.addedMs, name) {
        p.image(name)?.let { BitmapFactory.decodeFile(it.path) }
    }
    if (bmp != null && bmp.height > 0) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            modifier = modifier.aspectRatio(bmp.width.toFloat() / bmp.height),
            contentScale = scale,
        )
    }
}

private fun alignOf(f: Fld, last: Boolean, many: Boolean): Pair<Alignment.Horizontal, TextAlign> = when (f.align) {
    "PKTextAlignmentRight" -> Alignment.End to TextAlign.End
    "PKTextAlignmentCenter" -> Alignment.CenterHorizontally to TextAlign.Center
    "PKTextAlignmentLeft" -> Alignment.Start to TextAlign.Start
    else -> if (last && many) Alignment.End to TextAlign.End else Alignment.Start to TextAlign.Start
}

@Composable
fun FieldRow(fields: List<Fld>, fg: Color, lb: Color, big: Boolean, modifier: Modifier = Modifier) {
    if (fields.isEmpty()) return
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        fields.forEachIndexed { i, f ->
            val (hor, ta) = alignOf(f, i == fields.lastIndex, fields.size > 1)
            Column(Modifier.weight(1f), horizontalAlignment = hor) {
                if (f.label.isNotBlank()) {
                    Tx(f.label.uppercase(), T.label.copy(color = lb), textAlign = ta, maxLines = 1)
                }
                Tx(
                    f.value,
                    T.head.copy(
                        color = fg,
                        fontSize = if (big) 30.sp else 16.sp,
                        fontWeight = if (big) FontWeight.ExtraBold else FontWeight.SemiBold,
                        letterSpacing = if (big) (-0.5).sp else 0.sp,
                    ),
                    textAlign = ta,
                )
            }
        }
    }
}

@Composable
fun CodePanel(c: Code) {
    val bmp = remember(c) { Codes.bitmap(c)?.asImageBitmap() }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (bmp != null) {
            val w = if (Codes.isSquare(c)) Modifier.fillMaxWidth(0.78f) else Modifier.fillMaxWidth()
            Image(
                bitmap = bmp,
                contentDescription = "Código del pase",
                modifier = w.aspectRatio(bmp.width.toFloat() / bmp.height),
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.None,
            )
        } else {
            Tx("No se pudo generar el código", T.small)
        }
        if (c.alt != null) {
            Tx(c.alt, T.small.copy(color = Color.Black), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
fun PassCard(p: Pass) {
    val bg = Color(p.bg)
    val fg = Color(p.fg)
    val lb = Color(p.label)
    val hasStrip = p.type != "boardingPass" && p.image("strip") != null
    val hasThumb = p.type != "boardingPass" && p.image("thumbnail") != null

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg)) {
        // Cabecera
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            PassImage(p, "logo", Modifier.height(30.dp))
            val title = p.logoText ?: p.org
            if (title.isNotBlank()) {
                Tx(title, T.head.copy(color = fg), modifier = Modifier.padding(start = 10.dp), maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            if (p.header.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    p.header.take(3).forEach { f ->
                        Column(horizontalAlignment = Alignment.End) {
                            if (f.label.isNotBlank()) Tx(f.label.uppercase(), T.label.copy(color = lb), maxLines = 1)
                            Tx(f.value, T.head.copy(color = fg, fontSize = 15.sp), maxLines = 1)
                        }
                    }
                }
            }
        }

        if (hasStrip) PassImage(p, "strip", Modifier.fillMaxWidth(), ContentScale.FillWidth)

        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (p.primary.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FieldRow(p.primary, fg, lb, big = true, modifier = Modifier.weight(1f))
                    if (hasThumb) {
                        PassImage(p, "thumbnail", Modifier.padding(start = 12.dp).size(72.dp))
                    }
                }
            }
            FieldRow(p.secondary, fg, lb, big = false)
            FieldRow(p.auxiliary, fg, lb, big = false)

            if (p.voided) {
                Tx("ANULADO", T.label.copy(color = Color(0xFFE4472B), fontSize = 13.sp))
            } else if (p.expiresMs != null) {
                val txt = PassStore.fmtDate(p.expiresMs, "PKDateStyleMedium", "PKDateStyleShort")
                Tx(
                    (if (p.inactive()) "CADUCÓ " else "CADUCA ") + txt.uppercase(),
                    T.label.copy(color = if (p.inactive()) Color(0xFFE4472B) else lb),
                )
            }

            p.code?.let { CodePanel(it) }
        }
    }
}

/** Tarjeta compacta para la lista. */
@Composable
fun MiniCard(p: Pass, modifier: Modifier = Modifier) {
    val fg = Color(p.fg)
    val lb = Color(p.label)
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(p.bg)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PassImage(p, "logo", Modifier.height(24.dp))
            val title = p.logoText ?: p.org
            Tx(title, T.head.copy(color = fg, fontSize = 16.sp), modifier = Modifier.padding(start = if (p.image("logo") != null) 8.dp else 0.dp), maxLines = 1)
            Spacer(Modifier.weight(1f))
            if (p.voided) Tx("ANULADO", T.label.copy(color = Color(0xFFE4472B)))
            else if (p.inactive()) Tx("CADUCADO", T.label.copy(color = Color(0xFFE4472B)))
        }
        val first = p.primary.firstOrNull()
        if (first != null) {
            Tx(
                if (p.primary.size >= 2 && p.type == "boardingPass") first.value + "  →  " + p.primary[1].value else first.value,
                T.head.copy(color = fg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
            )
        }
        if (p.description.isNotBlank()) Tx(p.description, T.small.copy(color = lb), maxLines = 1)
    }
}
