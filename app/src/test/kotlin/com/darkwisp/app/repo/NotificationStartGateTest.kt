package com.darkwisp.app.repo

import org.junit.Assert.assertEquals
import org.junit.Test
import com.darkwisp.app.repo.NotificationStartGate.Request

class NotificationStartGateTest {
    @Test fun rapidUpdatesAndDisableCannotCancelColdForegroundPromise() {
        val gate = NotificationStartGate()
        assertEquals(Request.START_FOREGROUND, gate.request(true))
        repeat(30) { assertEquals(Request.NONE, gate.request(true)) }
        assertEquals(Request.NONE, gate.request(false))
        gate.delivered(true)
        assertEquals(Request.STOP, gate.request(false))
        gate.destroyed()
        assertEquals(Request.START_FOREGROUND, gate.request(true))
    }

    @Test fun runningServiceRefreshesWithoutAnotherForegroundStart() {
        val gate = NotificationStartGate()
        assertEquals(Request.START_FOREGROUND, gate.request(true))
        gate.delivered(true)
        assertEquals(Request.REFRESH, gate.request(true))
        assertEquals(Request.NONE, gate.request(true))
        gate.delivered(true)
        assertEquals(Request.REFRESH, gate.request(true))
        gate.coldFallback()
        gate.failed()
        assertEquals(Request.START_FOREGROUND, gate.request(true))
    }

    @Test fun failedOrDestroyedServiceCanRestart() {
        val gate = NotificationStartGate()
        assertEquals(Request.START_FOREGROUND, gate.request(true))
        gate.failed()
        assertEquals(Request.START_FOREGROUND, gate.request(true))
        gate.delivered(false)
        assertEquals(Request.START_FOREGROUND, gate.request(true))
        gate.delivered(true)
        gate.destroyed()
        assertEquals(Request.START_FOREGROUND, gate.request(true))
    }

    @Test fun destroyingOldInstanceDoesNotReleaseNewPendingStart() {
        val gate = NotificationStartGate()
        gate.request(true)
        gate.delivered(true)
        assertEquals(Request.REFRESH, gate.request(true))
        gate.destroyed()
        assertEquals(Request.NONE, gate.request(false))
        gate.delivered(true)
        assertEquals(Request.STOP, gate.request(false))
    }
}
