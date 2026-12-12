package com.fasosoft.vera.core.sync

/**
 * Code à 6 chiffres de l'association (protocole 2, ADR 0042) : dérivé par HKDF du secret du QR code
 * et des deux nonces de la séance (info « vera-mobile code »), pris modulo 1 000 000. Le même code
 * s'affiche sur l'autoradio et sur le téléphone ; le conducteur confirme qu'ils sont identiques.
 */
object ConfirmCode {
    private const val INFO = "vera-mobile code"
    private const val BYTES = 4
    private const val MODULO = 1_000_000L
    private const val HALF = 3

    fun derive(secret: ByteArray, phoneNonce: ByteArray, veraNonce: ByteArray): String {
        val bytes = Hkdf.derive(secret, phoneNonce + veraNonce, INFO.toByteArray(Charsets.UTF_8), BYTES)
        val value = bytes.fold(0L) { acc, byte -> (acc shl Byte.SIZE_BITS) or (byte.toLong() and BYTE_MASK) }
        return (value % MODULO).toString().padStart(HALF * 2, '0')
    }

    /** « 482913 » → « 482 913 », comme sur la maquette. */
    fun display(code: String): String = if (code.length == HALF * 2) code.take(HALF) + " " + code.drop(HALF) else code

    private const val BYTE_MASK = 0xFFL
}
