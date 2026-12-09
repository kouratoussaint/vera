package io.github.kouratoussaint.vera.feature.greeting

import java.time.Duration
import java.time.Instant

/**
 * Décide si Vera doit saluer. Beaucoup d'autoradios se mettent en veille au lieu de s'éteindre :
 * l'écran se rallume à chaque petit arrêt. On attend donc [cooldown] entre deux salutations.
 */
class GreetingPolicy(private val cooldown: Duration = DEFAULT_COOLDOWN) {

    fun shouldGreet(lastGreeting: Instant?, now: Instant): Boolean = when {
        lastGreeting == null -> true
        // Horloge remise à zéro au démarrage (fréquent avant la synchronisation GPS) : on salue
        now.isBefore(lastGreeting) -> true
        else -> Duration.between(lastGreeting, now) >= cooldown
    }

    companion object {
        val DEFAULT_COOLDOWN: Duration = Duration.ofMinutes(10)
    }
}
