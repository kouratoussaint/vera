package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.core.sync.SyncException
import com.fasosoft.vera.core.sync.SyncFailure
import com.fasosoft.vera.mobile.pairing.LinkState
import com.fasosoft.vera.mobile.pairing.Problem
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Association, protocole 2 : QR code refusé avant toute liaison, raisons de Vera, état de la liaison. */
class ProblemTest {
    private val secret = ByteArray(32) { it.toByte() }

    private fun code(expiresAt: Long?) = PairingCode("id-essai", secret, "Vera", "00:11:22:33:44:55", null, expiresAt)

    @Test
    fun `QR code expire refuse avant la liaison`() {
        assertEquals(Problem.EXPIRED, Problem.beforeLink(code(expiresAt = 1_000L), nowSeconds = 1_001L))
        assertNull(Problem.beforeLink(code(expiresAt = 1_000L), nowSeconds = 1_000L))
        assertEquals(Problem.WRONG_QR, Problem.beforeLink(null, nowSeconds = 0L))
    }

    @Test
    fun `QR code du protocole 1 refuse`() {
        val old = "vera://associer?v=1&id=abc&s=AAAA&nom=Vera"
        assertEquals(Problem.WRONG_QR, Problem.beforeLink(PairingCode.parse(old), nowSeconds = 0L))
    }

    @Test
    fun `raisons de Vera`() {
        val cases = mapOf(
            SyncFailure.EXPIRED to Problem.EXPIRED,
            SyncFailure.MOVING to Problem.MOVING,
            SyncFailure.FULL to Problem.FULL,
            SyncFailure.DECLINED to Problem.DECLINED,
            SyncFailure.UNKNOWN_PHONE to Problem.UNKNOWN,
            SyncFailure.BAD_KEY to Problem.UNKNOWN,
            SyncFailure.VERSION to Problem.VERSION,
            SyncFailure.CLOSED to Problem.LOST,
        )
        cases.forEach { (failure, problem) -> assertEquals(problem, Problem.of(SyncException(failure))) }
        assertEquals(Problem.NOT_FOUND, Problem.of(ConnectException(ConnectProblem.NOT_FOUND)))
        assertEquals(Problem.BLUETOOTH_OFF, Problem.of(ConnectException(ConnectProblem.BLUETOOTH_OFF)))
        assertEquals(Problem.UNREACHABLE, Problem.of(ConnectException(ConnectProblem.REFUSED)))
        assertEquals(Problem.LOST, Problem.of(IOException("coupé")))
    }

    @Test
    fun `etat de la liaison apres verification`() {
        assertEquals(LinkState.REACHED, LinkState.after(null, asked = true))
        assertEquals(LinkState.OUT_OF_RANGE, LinkState.after(Problem.NOT_FOUND, asked = false))
        assertEquals(LinkState.STILL_OUT, LinkState.after(Problem.UNREACHABLE, asked = true))
        assertEquals(LinkState.FORGOTTEN, LinkState.after(Problem.UNKNOWN, asked = true))
        assertEquals(LinkState.OUTDATED, LinkState.after(Problem.VERSION, asked = false))
    }
}
