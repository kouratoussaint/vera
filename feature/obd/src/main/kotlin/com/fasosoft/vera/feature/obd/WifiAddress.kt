package com.fasosoft.vera.feature.obd

/**
 * Adresse d'un boîtier ELM327 Wi-Fi. Seules les adresses d'un réseau local sont acceptées
 * (10.x, 172.16 à 172.31.x, 192.168.x) : Vera n'ouvre jamais de connexion vers internet (ADR 0010).
 */
data class WifiAddress(val host: String, val port: Int) {
    override fun toString() = "$host:$port"

    companion object {
        const val DEFAULT_PORT = 35_000

        /** Adresses les plus répandues sur les boîtiers du marché, essayées dans l'ordre. */
        val common = listOf(
            WifiAddress("192.168.0.10", DEFAULT_PORT),
            WifiAddress("192.168.0.123", DEFAULT_PORT),
            WifiAddress("192.168.1.10", DEFAULT_PORT),
            WifiAddress("192.168.0.74", 23),
        )

        /** Adresse saisie par le conducteur, ou `null` si elle n'est pas une adresse locale valide. */
        fun parse(host: String, port: String): WifiAddress? {
            val number = port.trim().toIntOrNull()?.takeIf { it in 1..MAX_PORT } ?: return null
            return host.trim().takeIf(::isPrivateIpv4)?.let { WifiAddress(it, number) }
        }

        /** Adresses à essayer : celle choisie d'abord (si elle existe), puis les adresses courantes. */
        fun candidates(chosen: WifiAddress?): List<WifiAddress> = (listOfNotNull(chosen) + common).distinct()

        fun isPrivateIpv4(host: String): Boolean {
            val parts = host.split('.').map { it.toIntOrNull() }
            if (parts.size != IPV4_PARTS || parts.any { it == null || it !in 0..MAX_BYTE }) return false
            val (a, b) = parts.map { checkNotNull(it) }
            return a == TEN || (a == PRIVATE_172 && b in PRIVATE_172_RANGE) || (a == PRIVATE_192 && b == PRIVATE_168)
        }

        private const val MAX_PORT = 65_535
        private const val IPV4_PARTS = 4
        private const val MAX_BYTE = 255
        private const val TEN = 10
        private const val PRIVATE_172 = 172
        private val PRIVATE_172_RANGE = 16..31
        private const val PRIVATE_192 = 192
        private const val PRIVATE_168 = 168
    }
}
