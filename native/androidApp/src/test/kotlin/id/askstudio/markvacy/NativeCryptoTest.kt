package id.askstudio.markvacy

import org.junit.Test
import org.junit.Assert.*
import java.util.Base64

class NativeCryptoTest {
    @Test fun authenticatedRoundTripAndWrongPassword(){
        val plain="synthetic test document".toByteArray()
        val first=NativeCrypto.seal(plain,"kata sandi uji aman")
        val second=NativeCrypto.seal(plain,"kata sandi uji aman")
        assertFalse(first.contentEquals(second))
        val (legacy,opened)=NativeCrypto.open(first,"kata sandi uji aman")
        assertFalse(legacy);assertArrayEquals(plain,opened)
        assertTrue(runCatching{NativeCrypto.open(first,"kata sandi salah")}.isFailure)
        first[first.lastIndex]=(first.last().toInt() xor 1).toByte()
        assertTrue(runCatching{NativeCrypto.open(first,"kata sandi uji aman")}.isFailure)
    }
    @Test fun independentWebCryptoCompatibleFixture(){
        val vector=Base64.getDecoder().decode("TUtWQkFLMDEAAQIDBAUGBwgJCgsMDQ4PAAECAwQFBgcICQoLNhP5u/Q1UioFuTM09AM0RYL+2hLEEH69KRbgYGlBzXdSFLNb5g==")
        val (legacy,plain)=NativeCrypto.open(vector,"uji kata sandi-✓123")
        assertTrue(legacy)
        assertEquals("SYNTHETIC-LEGACY-TEST",plain.toString(Charsets.UTF_8))
    }
}
