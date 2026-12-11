package com.cometchat.uikit.core.hub

import javax.crypto.AEADBadTagException
import org.junit.Assert.assertEquals
import org.junit.Test

class HubStoreTest {
    @Test
    fun `unreadable store restored from backup is reset and reopened`() {
        var stale = true
        var resets = 0
        val result = openOrReset(
            open = { if (stale) throw AEADBadTagException() else "fresh" },
            reset = {
                stale = false
                resets++
            }
        )
        assertEquals("fresh", result)
        assertEquals(1, resets)
    }
}
