package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentMatcherTest {
    private val matcher = IntentMatcher.loadFrench()

    /**
     * Banc de 50 phrases, telles que la reconnaissance vocale peut les rendre (sans ponctuation,
     * avec hésitations ou mot de réveil). Le critère de la v0.3 est d'en comprendre au moins 80 %
     * en voiture ; au niveau du texte, toutes doivent passer.
     */
    private val bench = listOf(
        "vera quelle heure est-il" to (Intent.TIME to null),
        "quelle heure il est" to (Intent.TIME to null),
        "euh vera il est quelle heure" to (Intent.TIME to null),
        "donne moi l'heure s'il te plaît" to (Intent.TIME to null),
        "vera l'heure" to (Intent.TIME to null),
        "c'est quelle heure là" to (Intent.TIME to null),
        "quel jour sommes-nous" to (Intent.DATE to null),
        "on est quel jour aujourd'hui" to (Intent.DATE to null),
        "vera quelle est la date" to (Intent.DATE to null),
        "c'est quelle date" to (Intent.DATE to null),
        "dis-moi la date" to (Intent.DATE to null),
        "quel jour on est" to (Intent.DATE to null),
        "quelle est ma vitesse" to (Intent.SPEED to null),
        "je roule à combien" to (Intent.SPEED to null),
        "vera à quelle vitesse je roule" to (Intent.SPEED to null),
        "ma vitesse" to (Intent.SPEED to null),
        "c'est quelle vitesse" to (Intent.SPEED to null),
        "vera mode ville" to (Intent.PROFILE to "ville"),
        "mode ville" to (Intent.PROFILE to "ville"),
        "passe en mode ville" to (Intent.PROFILE to "ville"),
        "on est en ville" to (Intent.PROFILE to "ville"),
        "profil ville" to (Intent.PROFILE to "ville"),
        "vera mode route" to (Intent.PROFILE to "route"),
        "passe en mode route" to (Intent.PROFILE to "route"),
        "profil route" to (Intent.PROFILE to "route"),
        "mode autoroute" to (Intent.PROFILE to "autoroute"),
        "vera passe en mode autoroute" to (Intent.PROFILE to "autoroute"),
        "on est sur l'autoroute" to (Intent.PROFILE to "autoroute"),
        "profil autoroute" to (Intent.PROFILE to "autoroute"),
        "répète" to (Intent.REPEAT to null),
        "tu peux répéter" to (Intent.REPEAT to null),
        "vera redis" to (Intent.REPEAT to null),
        "pardon" to (Intent.REPEAT to null),
        "repete s'il te plait" to (Intent.REPEAT to null),
        "tais-toi" to (Intent.STOP to null),
        "vera stop" to (Intent.STOP to null),
        "silence" to (Intent.STOP to null),
        "arrête" to (Intent.STOP to null),
        "ça suffit" to (Intent.STOP to null),
        "aide" to (Intent.HELP to null),
        "vera aide-moi" to (Intent.HELP to null),
        "qu'est-ce que tu sais faire" to (Intent.HELP to null),
        "que sais-tu faire" to (Intent.HELP to null),
        "c'est quoi tes commandes" to (Intent.HELP to null),
        "bonjour vera" to (Intent.GREETING to null),
        "salut" to (Intent.GREETING to null),
        "bonsoir" to (Intent.GREETING to null),
        "merci" to (Intent.THANKS to null),
        "merci beaucoup vera" to (Intent.THANKS to null),
        "vera chante une chanson" to (Intent.UNKNOWN to null),
    )

    @Test
    fun `banc de 50 phrases`() {
        assertEquals(50, bench.size)
        val failures = bench.filter { (heard, expected) ->
            val command = matcher.match(heard)
            command.intent != expected.first || command.argument != expected.second
        }
        assertTrue("Phrases mal comprises : $failures", failures.isEmpty())
    }

    @Test
    fun `fin de conversation`() {
        assertEquals(Intent.END, matcher.match("c'est terminé").intent)
        assertEquals(Intent.END, matcher.match("Vera merci c'est tout").intent)
        assertEquals(Intent.THANKS, matcher.match("merci").intent)
        assertEquals(Intent.STOP, matcher.match("tais-toi").intent)
    }

    @Test
    fun `la formulation la plus longue l'emporte`() {
        // « mode autoroute » ne doit pas être pris pour « mode route »
        assertEquals("autoroute", matcher.match("mode autoroute").argument)
    }

    @Test
    fun `phrase vide ou seulement le mot de reveil`() {
        assertEquals(Intent.UNKNOWN, matcher.match("").intent)
        assertEquals(Intent.UNKNOWN, matcher.match("Vera").intent)
    }

    @Test
    fun `le texte entendu est conserve`() {
        assertEquals("Vera, quelle heure ?", matcher.match("Vera, quelle heure ?").heard)
    }

    @Test
    fun `grammaire de reconnaissance`() {
        val grammar = matcher.grammar()
        assertTrue("quelle heure est-il" in grammar)
        assertTrue("vera" in grammar)
        assertEquals(grammar.size, grammar.distinct().size)
    }
}
