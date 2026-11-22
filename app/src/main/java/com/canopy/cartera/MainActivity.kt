package com.canopy.cartera

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.canopy.cartera.data.PassStore
import com.canopy.cartera.ui.CarteraTheme
import com.canopy.cartera.ui.DetailScreen
import com.canopy.cartera.ui.ListScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val openId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PassStore.init(applicationContext)
        if (savedInstanceState == null) handle(intent)
        setContent {
            CarteraTheme { App(openId) { importUris(it) } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        if (i == null) return
        val uris = ArrayList<Uri>()
        when (i.action) {
            Intent.ACTION_VIEW -> i.data?.let { uris.add(it) }
            Intent.ACTION_SEND ->
                IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)?.let { uris.add(it) }
        }
        if (uris.isNotEmpty()) importUris(uris)
    }

    private fun importUris(uris: List<Uri>) {
        lifecycleScope.launch {
            var ok = 0
            var last: String? = null
            var err: String? = null
            withContext(Dispatchers.IO) {
                for (u in uris) {
                    val r = PassStore.import(applicationContext, u)
                    val id = r.getOrNull()
                    if (id != null) {
                        ok++
                        last = id
                    } else {
                        err = r.exceptionOrNull()?.message ?: "Error al leer el archivo"
                    }
                }
                PassStore.reload()
            }
            if (ok > 0) {
                openId.value = if (ok == 1) last else null
                Toast.makeText(
                    this@MainActivity,
                    if (ok == 1) "Pase añadido" else "$ok pases añadidos",
                    Toast.LENGTH_SHORT,
                ).show()
            }
            err?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_LONG).show() }
        }
    }
}

@Composable
private fun App(openId: MutableState<String?>, onImport: (List<Uri>) -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { onImport(it) }
    val sel = PassStore.passes.firstOrNull { it.id == openId.value }
    BackHandler(enabled = sel != null) { openId.value = null }
    if (sel != null) {
        DetailScreen(
            p = sel,
            onBack = { openId.value = null },
            onDelete = {
                openId.value = null
                PassStore.delete(sel.id)
            },
        )
    } else {
        ListScreen(onOpen = { openId.value = it }, onAdd = { picker.launch(arrayOf("*/*")) })
    }
}
