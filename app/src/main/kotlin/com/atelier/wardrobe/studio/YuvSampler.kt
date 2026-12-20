package com.atelier.wardrobe.studio

import androidx.camera.core.ImageProxy

/**
 * Downsamples CameraX YUV_420_888 frames into upright small planes aligned with the
 * rotated (upright) landmark coordinate space, so analyzer boxes line up with the pose.
 */
object YuvSampler {

    /** Sensor column for upright normalised (nx, ny) after rotating the buffer by [rotation] CW. */
    internal fun sensorX(nx: Float, ny: Float, rotation: Int, srcW: Int, srcH: Int): Int {
        val v = when (rotation) {
            90 -> ny * srcW
            180 -> (1f - nx) * srcW
            270 -> (1f - ny) * srcW
            else -> nx * srcW
        }
        return v.toInt().coerceIn(0, srcW - 1)
    }

    /** Sensor row for upright normalised (nx, ny) after rotating the buffer by [rotation] CW. */
    internal fun sensorY(nx: Float, ny: Float, rotation: Int, srcW: Int, srcH: Int): Int {
        val v = when (rotation) {
            90 -> (1f - nx) * srcH
            180 -> (1f - ny) * srcH
            270 -> nx * srcH
            else -> ny * srcH
        }
        return v.toInt().coerceIn(0, srcH - 1)
    }

    fun lumaPlane(image: ImageProxy, outW: Int = 72, outH: Int = 96): LuminancePlane {
        val srcW = image.width
        val srcH = image.height
        val rot = image.imageInfo.rotationDegrees
        val yPlane = image.planes[0]
        val yBuf = yPlane.buffer
        val rowStride = yPlane.rowStride
        val pixStride = yPlane.pixelStride
        val limit = yBuf.limit()
        val data = FloatArray(outW * outH)
        for (oy in 0 until outH) {
            val ny = (oy + 0.5f) / outH
            for (ox in 0 until outW) {
                val nx = (ox + 0.5f) / outW
                val sx = sensorX(nx, ny, rot, srcW, srcH)
                val sy = sensorY(nx, ny, rot, srcW, srcH)
                val idx = (sy * rowStride + sx * pixStride).coerceIn(0, limit - 1)
                data[oy * outW + ox] = (yBuf.get(idx).toInt() and 0xFF).toFloat()
            }
        }
        return LuminancePlane(outW, outH, data)
    }

    fun rgbImage(image: ImageProxy, outW: Int = 48, outH: Int = 64): RgbImage {
        val srcW = image.width
        val srcH = image.height
        val rot = image.imageInfo.rotationDegrees
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val yLimit = yBuf.limit()
        val uLimit = uBuf.limit()
        val vLimit = vBuf.limit()
        val pixels = IntArray(outW * outH)
        for (oy in 0 until outH) {
            val ny = (oy + 0.5f) / outH
            for (ox in 0 until outW) {
                val nx = (ox + 0.5f) / outW
                val sx = sensorX(nx, ny, rot, srcW, srcH)
                val sy = sensorY(nx, ny, rot, srcW, srcH)
                val yVal = yBuf.get((sy * yPlane.rowStride + sx * yPlane.pixelStride).coerceIn(0, yLimit - 1)).toInt() and 0xFF
                val cxp = sx / 2
                val cyp = sy / 2
                val uVal = uBuf.get((cyp * uPlane.rowStride + cxp * uPlane.pixelStride).coerceIn(0, uLimit - 1)).toInt() and 0xFF
                val vVal = vBuf.get((cyp * vPlane.rowStride + cxp * vPlane.pixelStride).coerceIn(0, vLimit - 1)).toInt() and 0xFF
                val yf = yVal.toFloat()
                val uf = uVal - 128f
                val vf = vVal - 128f
                val r = (yf + 1.402f * vf).toInt().coerceIn(0, 255)
                val g = (yf - 0.344136f * uf - 0.714136f * vf).toInt().coerceIn(0, 255)
                val b = (yf + 1.772f * uf).toInt().coerceIn(0, 255)
                pixels[oy * outW + ox] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return RgbImage(outW, outH, pixels)
    }
}
