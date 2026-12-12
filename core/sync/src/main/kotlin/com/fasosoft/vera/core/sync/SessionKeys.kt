package com.fasosoft.vera.core.sync

/**
 * Clés d'une séance : une par sens, dérivées par HKDF du secret du QR code et des deux nonces
 * tirés au hasard à chaque connexion (une clé neuve par connexion).
 */
class SessionKeys private constructor(private val phoneToVera: ByteArray, private val veraToPhone: ByteArray) {
    /** Côté téléphone : chiffre vers Vera, déchiffre ce qui vient de Vera. */
    fun phone(): Pair<ChannelCipher, ChannelCipher> = sending(phoneToVera, ChannelCipher.PHONE_TO_VERA) to
        sending(veraToPhone, ChannelCipher.VERA_TO_PHONE)

    /** Côté Vera : chiffre vers le téléphone, déchiffre ce qui vient du téléphone. */
    fun vera(): Pair<ChannelCipher, ChannelCipher> = sending(veraToPhone, ChannelCipher.VERA_TO_PHONE) to
        sending(phoneToVera, ChannelCipher.PHONE_TO_VERA)

    private fun sending(key: ByteArray, direction: Int) = ChannelCipher(key, direction)

    companion object {
        private const val KEY_BYTES = 32

        /** [protocol] : version annoncée par le téléphone dans « hello » (protocole 2 ou 3). */
        fun derive(
            secret: ByteArray,
            phoneNonce: ByteArray,
            veraNonce: ByteArray,
            pairId: String,
            protocol: Int = SyncProtocol.VERSION,
        ): SessionKeys {
            val both = Hkdf.derive(
                secret,
                phoneNonce + veraNonce,
                "vera-sync-$protocol $pairId".toByteArray(Charsets.UTF_8),
                2 * KEY_BYTES,
            )
            return SessionKeys(both.copyOfRange(0, KEY_BYTES), both.copyOfRange(KEY_BYTES, 2 * KEY_BYTES))
        }
    }
}
