package com.atelier.wardrobe.ai

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

/** Minimal pure-Kotlin RGBA PNG encoder (8-bit, filter 0) for transparent cutouts. */
object PngEncoder {
    private val SIGNATURE = byteArrayOf(
        0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
        0x0D, 0x0A, 0x1A, 0x0A
    )

    fun encode(argb: IntArray, width: Int, height: Int): ByteArray {
        require(width > 0 && height > 0) { "width and height must be positive" }
        require(argb.size >= width * height) { "pixel array smaller than width * height" }

        val raw = ByteArrayOutputStream()
        val scanline = ByteArray(width * 4)
        for (y in 0 until height) {
            raw.write(0) // filter type: none
            var p = y * width
            var o = 0
            for (x in 0 until width) {
                val c = argb[p++]
                scanline[o++] = ((c ushr 16) and 0xFF).toByte()
                scanline[o++] = ((c ushr 8) and 0xFF).toByte()
                scanline[o++] = (c and 0xFF).toByte()
                scanline[o++] = ((c ushr 24) and 0xFF).toByte()
            }
            raw.write(scanline)
        }

        val idatBytes = ByteArrayOutputStream().use { out ->
            DeflaterOutputStream(out, Deflater(Deflater.BEST_COMPRESSION)).use { it.write(raw.toByteArray()) }
            out.toByteArray()
        }

        val ihdr = ByteArrayOutputStream().apply {
            writeInt(width)
            writeInt(height)
            write(8) // bit depth
            write(6) // colour type: RGBA
            write(0) // compression
            write(0) // filter
            write(0) // interlace
        }.toByteArray()

        val png = ByteArrayOutputStream()
        png.write(SIGNATURE)
        writeChunk(png, "IHDR".toByteArray(Charsets.US_ASCII), ihdr)
        writeChunk(png, "IDAT".toByteArray(Charsets.US_ASCII), idatBytes)
        writeChunk(png, "IEND".toByteArray(Charsets.US_ASCII), ByteArray(0))
        return png.toByteArray()
    }

    private fun ByteArrayOutputStream.writeInt(v: Int) {
        write((v ushr 24) and 0xFF)
        write((v ushr 16) and 0xFF)
        write((v ushr 8) and 0xFF)
        write(v and 0xFF)
    }

    private fun writeChunk(out: ByteArrayOutputStream, type: ByteArray, data: ByteArray) {
        out.writeInt(data.size)
        out.write(type)
        out.write(data)
        val crc = CRC32()
        crc.update(type)
        crc.update(data)
        out.writeInt(crc.value.toInt())
    }
}
