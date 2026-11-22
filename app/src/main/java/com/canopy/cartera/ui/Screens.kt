package com.canopy.cartera.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.canopy.cartera.data.Pass
import com.canopy.cartera.data.PassStore

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Mientras el pase está abierto: brillo al máximo y pantalla encendida (para que lo lea el escáner). */
@Composable
private fun BrightnessMax() {
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val w = ctx.findActivity()?.window
        if (w != null) {
            val lp = w.attributes
            lp.screenBrightness = 1f
            w.attributes = lp
            w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (w != null) {
                val lp = w.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = lp
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
}

@Composable
fun ListScreen(onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val passes = PassStore.passes
    val sorted = passes.sortedBy { it.inactive() }
    Column(Modifier.fillMaxSize().background(C.Paper).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tx("CARTERA", T.label)
                Tx("Pases", T.title)
            }
            Box(
                Modifier.clip(RoundedCornerShape(20.dp)).background(C.Ink).clickable { onAdd() }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) { Tx("Añadir", T.head.copy(color = C.Paper, fontSize = 15.sp)) }
        }
        if (sorted.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center) {
                Tx("Aún no hay pases", T.head)
                Spacer(Modifier.height(8.dp))
                Tx(
                    "Abre un archivo .pkpass desde el navegador, el correo o el gestor de archivos, " +
                        "compártelo con Cartera, o pulsa Añadir para elegirlo.\n\n" +
                        "Todo se guarda solo en este móvil. La app no tiene permiso de red.",
                    T.small,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(sorted, key = { it.id }) { p ->
                    MiniCard(p, Modifier.clickable { onOpen(p.id) })
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }
}

@Composable
fun DetailScreen(p: Pass, onBack: () -> Unit, onDelete: () -> Unit) {
    BrightnessMax()
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(C.Paper).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).clickable { onBack() }.padding(horizontal = 12.dp, vertical = 12.dp)) {
                Tx("‹  Pases", T.head)
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.clip(RoundedCornerShape(12.dp)).clickable { confirm = true }.padding(horizontal = 12.dp, vertical = 12.dp)) {
                Tx("Eliminar", T.head.copy(color = C.Red))
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PassCard(p)
            if (p.description.isNotBlank()) Tx(p.description, T.small)
            if (p.back.isNotEmpty()) {
                Column {
                    Tx("DETALLES", T.label)
                    Spacer(Modifier.height(8.dp))
                    p.back.forEach { f ->
                        HorizontalDivider(color = C.Line)
                        Column(Modifier.padding(vertical = 10.dp)) {
                            if (f.label.isNotBlank()) Tx(f.label.uppercase(), T.label)
                            Tx(f.value, T.body, textAlign = TextAlign.Start)
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(24.dp))
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Tx("Eliminar pase", T.head) },
            text = { Tx("Se borrará de este móvil. Podrás volver a añadirlo con el archivo .pkpass.", T.body) },
            confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Tx("Eliminar", T.head.copy(color = C.Red)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Tx("Cancelar", T.head) } },
            containerColor = C.Card,
        )
    }
}
