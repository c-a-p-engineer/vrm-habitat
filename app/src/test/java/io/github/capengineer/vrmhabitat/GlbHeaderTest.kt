package io.github.capengineer.vrmhabitat

import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class GlbHeaderTest {
    private fun header(length: Int = 24, version: Int = 2, magic: Int = 0x46546C67) =
        ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(magic).putInt(version).putInt(length).array()

    private fun probe(bytes: ByteArray) = GlbHeader.declaredLength(ByteArrayInputStream(bytes))

    @Test fun plausibleHeader() { assertEquals(24L, probe(header())) }
    @Test fun truncatedHeader() { assertNull(probe(header().copyOf(11))) }
    @Test fun wrongMagic() { assertNull(probe(header(magic = 0))) }
    @Test fun wrongVersion() { assertNull(probe(header(version = 1))) }
    @Test fun tooSmall() { assertNull(probe(header(length = 12))) }
    @Test fun notAligned() { assertNull(probe(header(length = 25))) }
    @Test fun oversizedUnsigned() { assertNull(probe(header(length = -4))) }
    @Test fun cap() {
        assertEquals(GlbHeader.MAX_DECLARED_BYTES, probe(header(GlbHeader.MAX_DECLARED_BYTES.toInt())))
        assertNull(probe(header(GlbHeader.MAX_DECLARED_BYTES.toInt() + 4)))
    }
}
