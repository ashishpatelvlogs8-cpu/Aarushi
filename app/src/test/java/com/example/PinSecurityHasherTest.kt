package com.example

import com.example.security.PinSecurityHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityHasherTest {

    @Test
    fun validatesStrictlyFourNumericDigits() {
        assertTrue(PinSecurityHasher.isValidPin("0000"))
        assertTrue(PinSecurityHasher.isValidPin("4829"))
        assertFalse(PinSecurityHasher.isValidPin(""))
        assertFalse(PinSecurityHasher.isValidPin("123"))
        assertFalse(PinSecurityHasher.isValidPin("12345"))
        assertFalse(PinSecurityHasher.isValidPin("12a4"))
        assertFalse(PinSecurityHasher.isValidPin("12 4"))
    }

    @Test
    fun hashesWithUniqueRandomSaltAndVerifiesCorrectPinOnly() {
        val hashA = PinSecurityHasher.hashPin("7391")
        val hashB = PinSecurityHasher.hashPin("7391")
        assertNotNull(hashA)
        assertNotNull(hashB)
        assertNotEquals(hashA!!.saltHex, hashB!!.saltHex)
        assertNotEquals(hashA.hashHex, hashB.hashHex)
        assertFalse(hashA.hashHex.contains("7391"))

        assertTrue(PinSecurityHasher.verifyPin("7391", hashA.hashHex, hashA.saltHex))
        assertTrue(PinSecurityHasher.verifyPin("7391", hashB.hashHex, hashB.saltHex))

        assertFalse(PinSecurityHasher.verifyPin("7390", hashA.hashHex, hashA.saltHex))
        assertFalse(PinSecurityHasher.verifyPin("123", hashA.hashHex, hashA.saltHex))
        assertFalse(PinSecurityHasher.verifyPin("7391", "deadbeef", hashA.saltHex))
        assertFalse(PinSecurityHasher.verifyPin("7391", null, hashA.saltHex))
        assertFalse(PinSecurityHasher.verifyPin("7391", hashA.hashHex, null))
        assertNull(PinSecurityHasher.hashPin("abcd"))
    }
}
