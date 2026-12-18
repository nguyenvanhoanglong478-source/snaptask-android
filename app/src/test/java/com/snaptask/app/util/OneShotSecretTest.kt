package com.snaptask.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OneShotSecretTest {
    @Test fun `consume returns staged value once then null`() {
        val s = OneShotSecret()
        s.stage("mat-khau")
        assertEquals("mat-khau", s.consume())
        assertNull(s.consume())
    }

    @Test fun `consume without stage is null`() = assertNull(OneShotSecret().consume())

    @Test fun `staging null or empty clears the secret`() {
        val s = OneShotSecret()
        s.stage("abc")
        s.stage(null)
        assertNull(s.consume())
        s.stage("abc")
        s.stage("")
        assertNull(s.consume())
    }

    @Test fun `restaging replaces the previous value`() {
        val s = OneShotSecret()
        s.stage("a1b2")
        s.stage("c3d4")
        assertEquals("c3d4", s.consume())
    }
}
