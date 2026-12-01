package com.example.spam_block

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallScreeningPolicyTest {
    @Test
    fun blocksFirstUnknownCall() {
        assertTrue(
            CallScreeningPolicy.shouldBlockUnknown(
                isUnknown = true,
                blockingEnabled = true,
                previousCallAtMillis = null,
                nowMillis = 10_000L
            )
        )
    }

    @Test
    fun allowsRepeatUnknownCallWithinTwoMinutes() {
        assertFalse(
            CallScreeningPolicy.shouldBlockUnknown(
                isUnknown = true,
                blockingEnabled = true,
                previousCallAtMillis = 10_000L,
                nowMillis = 129_999L
            )
        )
    }

    @Test
    fun blocksUnknownCallAtTwoMinuteBoundary() {
        assertTrue(
            CallScreeningPolicy.shouldBlockUnknown(
                isUnknown = true,
                blockingEnabled = true,
                previousCallAtMillis = 10_000L,
                nowMillis = 130_000L
            )
        )
    }

    @Test
    fun neverBlocksKnownOrDisabledCall() {
        assertFalse(
            CallScreeningPolicy.shouldBlockUnknown(
                isUnknown = false,
                blockingEnabled = true,
                previousCallAtMillis = null,
                nowMillis = 10_000L
            )
        )
        assertFalse(
            CallScreeningPolicy.shouldBlockUnknown(
                isUnknown = true,
                blockingEnabled = false,
                previousCallAtMillis = null,
                nowMillis = 10_000L
            )
        )
    }
}
