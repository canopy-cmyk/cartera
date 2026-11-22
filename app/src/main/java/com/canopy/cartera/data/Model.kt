package com.canopy.cartera.data

import java.io.File

/** Un campo de la tarjeta (ya traducido y con fechas/importes formateados). */
data class Fld(val label: String, val value: String, val align: String)

/** Código de barras / QR del pase. */
data class Code(val format: String, val message: String, val alt: String?, val encoding: String)

data class Pass(
    val id: String,
    val type: String,          // boardingPass, coupon, eventTicket, generic, storeCard
    val org: String,
    val description: String,
    val logoText: String?,
    val bg: Int,
    val fg: Int,
    val label: Int,
    val header: List<Fld>,
    val primary: List<Fld>,
    val secondary: List<Fld>,
    val auxiliary: List<Fld>,
    val back: List<Fld>,
    val code: Code?,
    val expiresMs: Long?,
    val voided: Boolean,
    val dir: File,
    val addedMs: Long,
) {
    /** Mejor imagen disponible (@3x > @2x > normal) para "logo", "strip", "thumbnail"... */
    fun image(name: String): File? =
        listOf("$name@3x.png", "$name@2x.png", "$name.png").map { File(dir, it) }.firstOrNull { it.isFile }

    fun inactive(now: Long = System.currentTimeMillis()): Boolean =
        voided || (expiresMs != null && expiresMs < now)
}
