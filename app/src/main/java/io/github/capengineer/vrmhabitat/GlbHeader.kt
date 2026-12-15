package io.github.capengineer.vrmhabitat

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Header probe only; does not establish complete GLB or VRM validity. */
object GlbHeader {
    const val MAX_DECLARED_BYTES = 64L * 1024 * 1024

    fun declaredLength(input: InputStream): Long? {
        val header = ByteArray(12)
        for (i in header.indices) {
            val b = input.read()
            if (b < 0) return null
            header[i] = b.toByte()
        }
        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.int != 0x46546C67 || buf.int != 2) return null
        val length = buf.int.toLong() and 0xFFFFFFFFL
        return length.takeIf { it in 24L..MAX_DECLARED_BYTES && it % 4L == 0L }
    }
}
