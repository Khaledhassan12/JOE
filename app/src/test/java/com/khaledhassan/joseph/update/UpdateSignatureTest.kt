package com.khaledhassan.joseph.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateSignatureTest {
    @Test fun sameKeyIsNotADifference() = assertFalse(UpdateSignature.differs(setOf("a"), setOf("a")))

    @Test fun aRotationThatListsTheRunningKeyIsNotADifference() =
        assertFalse(UpdateSignature.differs(setOf("a"), setOf("b", "a")))

    @Test fun anotherKeyIsADifference() = assertTrue(UpdateSignature.differs(setOf("a"), setOf("b")))

    @Test fun anUnreadSideIsNeverADifference() {
        assertFalse(UpdateSignature.differs(emptySet(), setOf("b")))
        assertFalse(UpdateSignature.differs(setOf("a"), emptySet()))
    }
}
