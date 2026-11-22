package com.canopy.cartera.data

import android.content.Context
import android.graphics.Color
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.text.DateFormat
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Almacén local de pases. Cada .pkpass se descomprime en filesDir/passes/<id>/ conservando solo
 * pass.json, las imágenes PNG de primer nivel y los pass.strings de cada idioma.
 */
object PassStore {
    private lateinit var root: File
    val passes = mutableStateListOf<Pass>()

    fun init(ctx: Context) {
        root = File(ctx.filesDir, "passes").apply { mkdirs() }
        reload()
    }

    fun reload() {
        val list = root.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.mapNotNull { runCatching { load(it) }.getOrNull() }
            ?.sortedByDescending { it.addedMs }
            ?: emptyList()
        passes.clear()
        passes.addAll(list)
    }

    fun delete(id: String) {
        File(root, id).deleteRecursively()
        reload()
    }

    /** Importa un .pkpass desde una Uri. Devuelve el id del pase. */
    fun import(ctx: Context, uri: Uri): Result<String> = runCatching {
        val tmp = File(root, ".tmp-" + System.nanoTime()).also { it.mkdirs() }
        try {
            val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("No se pudo abrir el archivo")
            input.use { unzip(it, tmp) }
            val json = JSONObject(File(tmp, "pass.json").readText(Charsets.UTF_8).removePrefix("\uFEFF"))
            val serial = json.optString("serialNumber")
            val key = if (serial.isNotEmpty()) json.optString("passTypeIdentifier") + "|" + serial else json.toString()
            val id = sha1(key)
            val dest = File(root, id)
            dest.deleteRecursively()
            if (!tmp.renameTo(dest)) throw IOException("No se pudo guardar el pase")
            dest.setLastModified(System.currentTimeMillis())
            id
        } catch (e: Throwable) {
            tmp.deleteRecursively()
            throw e
        }
    }

    // ---------------------------------------------------------------- descompresión segura

    private val WANTED = Regex("""^(pass\.json|[A-Za-z0-9_\-]+(@[23]x)?\.png|[A-Za-z0-9_\-]+\.lproj/pass\.strings)$""")

    private fun unzip(input: InputStream, dest: File) {
        val base = dest.canonicalFile
        var count = 0
        var total = 0L
        ZipInputStream(BufferedInputStream(input)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                if (!e.isDirectory && WANTED.matches(e.name)) {
                    if (++count > 300) throw IOException("Archivo demasiado grande")
                    val out = File(base, e.name).canonicalFile
                    if (!out.path.startsWith(base.path + File.separator)) throw IOException("Ruta no válida")
                    out.parentFile?.mkdirs()
                    out.outputStream().use { o ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val n = zis.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > 20_000_000L) throw IOException("Archivo demasiado grande")
                            o.write(buf, 0, n)
                        }
                    }
                }
                e = zis.nextEntry
            }
        }
        if (!File(base, "pass.json").isFile) throw IOException("No es un .pkpass válido (falta pass.json)")
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    // ---------------------------------------------------------------- lectura de pass.json

    private val TYPES = listOf("boardingPass", "coupon", "eventTicket", "storeCard", "generic")
    private val SUPPORTED = setOf(
        "PKBarcodeFormatQR", "PKBarcodeFormatPDF417", "PKBarcodeFormatAztec", "PKBarcodeFormatCode128",
    )

    private fun load(dir: File): Pass {
        val j = JSONObject(File(dir, "pass.json").readText(Charsets.UTF_8).removePrefix("\uFEFF"))
        val str = strings(dir)
        val tr: (String) -> String = { str[it] ?: it }

        val type = TYPES.firstOrNull { j.has(it) } ?: "generic"
        val st = j.optJSONObject(type)

        val fgDefault = Color.BLACK
        val fg = color(j.optString("foregroundColor"), fgDefault)
        val bg = color(j.optString("backgroundColor"), Color.WHITE)
        val lbl = color(j.optString("labelColor"), Color.argb(170, Color.red(fg), Color.green(fg), Color.blue(fg)))

        return Pass(
            id = dir.name,
            type = type,
            org = tr(j.optString("organizationName")),
            description = tr(j.optString("description")),
            logoText = j.optString("logoText").ifBlank { null }?.let(tr),
            bg = bg, fg = fg, label = lbl,
            header = fields(st, "headerFields", tr),
            primary = fields(st, "primaryFields", tr),
            secondary = fields(st, "secondaryFields", tr),
            auxiliary = fields(st, "auxiliaryFields", tr),
            back = fields(st, "backFields", tr),
            code = code(j),
            expiresMs = parseDate(j.optString("expirationDate")),
            voided = j.optBoolean("voided", false),
            dir = dir,
            addedMs = dir.lastModified(),
        )
    }

    private fun fields(o: JSONObject?, key: String, tr: (String) -> String): List<Fld> {
        val a = o?.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<Fld>()
        for (i in 0 until a.length()) {
            val f = a.optJSONObject(i) ?: continue
            val fld = Fld(tr(f.optString("label")), formatValue(f, tr), f.optString("textAlignment"))
            if (fld.value.isNotBlank() || fld.label.isNotBlank()) out.add(fld)
        }
        return out
    }

    private fun formatValue(f: JSONObject, tr: (String) -> String): String {
        val v = f.opt("value")
        if (v == null || v == JSONObject.NULL) return ""
        if (v is Number) {
            val cur = f.optString("currencyCode")
            if (cur.isNotEmpty()) {
                return runCatching {
                    NumberFormat.getCurrencyInstance().apply { currency = Currency.getInstance(cur) }.format(v.toDouble())
                }.getOrDefault(v.toString())
            }
            return NumberFormat.getInstance().format(v.toDouble())
        }
        val s = tr(v.toString())
        if (f.has("dateStyle") || f.has("timeStyle")) {
            val ms = parseDate(s)
            if (ms != null) return fmtDate(ms, f.optString("dateStyle"), f.optString("timeStyle"))
        }
        return s
    }

    private fun code(j: JSONObject): Code? {
        val cands = ArrayList<JSONObject>()
        val arr = j.optJSONArray("barcodes")
        if (arr != null) for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { cands.add(it) }
        j.optJSONObject("barcode")?.let { cands.add(it) }
        val b = cands.firstOrNull { it.optString("format") in SUPPORTED && it.optString("message").isNotEmpty() }
            ?: return null
        return Code(
            format = b.optString("format"),
            message = b.optString("message"),
            alt = b.optString("altText").ifBlank { null },
            encoding = b.optString("messageEncoding").ifBlank { "iso-8859-1" },
        )
    }

    // ---------------------------------------------------------------- colores y fechas

    private val RGB = Regex("""rgb\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)""", RegexOption.IGNORE_CASE)

    private fun color(s: String?, def: Int): Int {
        if (s.isNullOrBlank()) return def
        val m = RGB.matchEntire(s.trim())
        if (m != null) {
            val (r, g, b) = m.destructured
            return Color.rgb(r.toInt().coerceIn(0, 255), g.toInt().coerceIn(0, 255), b.toInt().coerceIn(0, 255))
        }
        return runCatching { Color.parseColor(s.trim()) }.getOrDefault(def)
    }

    fun parseDate(s: String?): Long? {
        if (s.isNullOrBlank()) return null
        runCatching { return OffsetDateTime.parse(s).toInstant().toEpochMilli() }
        runCatching {
            return OffsetDateTime.parse(s, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm[:ss]Z"))
                .toInstant().toEpochMilli()
        }
        runCatching { return LocalDateTime.parse(s).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
        runCatching { return LocalDate.parse(s).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
        return null
    }

    private fun style(s: String): Int = when (s) {
        "PKDateStyleShort" -> DateFormat.SHORT
        "PKDateStyleMedium" -> DateFormat.MEDIUM
        "PKDateStyleLong" -> DateFormat.LONG
        "PKDateStyleFull" -> DateFormat.FULL
        else -> -1
    }

    fun fmtDate(ms: Long, ds: String, ts: String): String {
        val d = style(ds)
        val t = style(ts)
        val f = when {
            d >= 0 && t >= 0 -> DateFormat.getDateTimeInstance(d, t)
            d >= 0 -> DateFormat.getDateInstance(d)
            t >= 0 -> DateFormat.getTimeInstance(t)
            else -> DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        }
        return f.format(Date(ms))
    }

    // ---------------------------------------------------------------- localización (pass.strings)

    private val KV = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*=\\s*\"((?:[^\"\\\\]|\\\\.)*)\"\\s*;")

    private fun strings(dir: File): Map<String, String> {
        val lprojs = dir.listFiles { f -> f.isDirectory && f.name.endsWith(".lproj") } ?: return emptyMap()
        val loc = Locale.getDefault()
        val tags = listOf(loc.toLanguageTag().lowercase(), loc.language.lowercase(), "en", "base")
        for (t in tags) {
            val d = lprojs.firstOrNull { it.name.removeSuffix(".lproj").replace('_', '-').lowercase() == t } ?: continue
            val f = File(d, "pass.strings")
            if (f.isFile) return parseStrings(f.readBytes())
        }
        return emptyMap()
    }

    private fun parseStrings(b: ByteArray): Map<String, String> {
        val text = when {
            b.size >= 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte() -> String(b, 2, b.size - 2, Charsets.UTF_16BE)
            b.size >= 2 && b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte() -> String(b, 2, b.size - 2, Charsets.UTF_16LE)
            else -> String(b, Charsets.UTF_8).removePrefix("\uFEFF")
        }
        val out = HashMap<String, String>()
        for (m in KV.findAll(text)) out[unescape(m.groupValues[1])] = unescape(m.groupValues[2])
        return out
    }

    private fun unescape(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                i++
                sb.append(
                    when (val d = s[i]) {
                        'n' -> '\n'
                        't' -> '\t'
                        else -> d
                    },
                )
            } else {
                sb.append(c)
            }
            i++
        }
        return sb.toString()
    }
}
