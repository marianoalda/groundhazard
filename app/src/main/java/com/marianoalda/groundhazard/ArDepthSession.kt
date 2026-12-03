package com.marianoalda.groundhazard

import android.content.Context
import android.media.Image
import android.util.Log
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Session
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableException
import java.nio.ByteOrder

/**
 * Thin ARCore wrapper: session with depth enabled. Homemade temporal stereo is intentionally absent.
 */
class ArDepthSession(private val context: Context) {

    data class DepthFrameData(
        val depthMeters: FloatArray,
        val confidence: FloatArray?,
        val width: Int,
        val height: Int,
        val intrinsics: DepthIntrinsics,
    )

    var session: Session? = null
        private set

    var lastError: String? = null
        private set

    fun start(): Boolean {
        return try {
            val s = Session(context)
            val config = s.config
            if (s.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
                config.depthMode = Config.DepthMode.AUTOMATIC
            } else {
                lastError = "DepthMode.AUTOMATIC not supported on this device"
                Log.w(TAG, lastError!!)
                // Still configure for motion tracking; pipeline can run on synthetic frames in demo mode
            }
            config.updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
            s.configure(config)
            s.resume()
            session = s
            true
        } catch (e: UnavailableException) {
            lastError = "ARCore unavailable: ${e.message}"
            Log.e(TAG, lastError, e)
            false
        } catch (e: CameraNotAvailableException) {
            lastError = "Camera not available: ${e.message}"
            Log.e(TAG, lastError, e)
            false
        } catch (e: Exception) {
            lastError = "ARCore start failed: ${e.message}"
            Log.e(TAG, lastError, e)
            false
        }
    }

    fun pause() {
        try {
            session?.pause()
        } catch (_: Exception) {
        }
    }

    fun close() {
        try {
            session?.close()
        } catch (_: Exception) {
        }
        session = null
    }

    fun update(): Frame? {
        val s = session ?: return null
        return try {
            s.update()
        } catch (e: Exception) {
            lastError = e.message
            null
        }
    }

    /**
     * Acquire depth image if available. Returns null when depth not yet ready (needs device motion).
     */
    fun acquireDepth(frame: Frame): DepthFrameData? {
        val s = session ?: return null
        if (!frame.hasDisplayGeometryChanged() && !s.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
            // continue anyway
        }
        val depthImage: Image = try {
            frame.acquireDepthImage16Bits()
        } catch (e: Exception) {
            Log.d(TAG, "No depth yet: ${e.message}")
            return null
        }

        depthImage.use { image ->
            val w = image.width
            val h = image.height
            val plane = image.planes[0]
            val buf = plane.buffer.order(ByteOrder.nativeOrder())
            val depth = FloatArray(w * h)
            var i = 0
            while (buf.remaining() >= 2 && i < depth.size) {
                val mm = buf.short.toInt() and 0xFFFF
                depth[i] = mm / 1000f
                i++
            }

            val cam = frame.camera
            val intr = cam.textureIntrinsics
            // Depth image may differ in resolution from texture; scale principal point roughly
            val fx = intr.focalLength[0] * (w.toFloat() / intr.imageDimensions[0])
            val fy = intr.focalLength[1] * (h.toFloat() / intr.imageDimensions[1])
            val cx = intr.principalPoint[0] * (w.toFloat() / intr.imageDimensions[0])
            val cy = intr.principalPoint[1] * (h.toFloat() / intr.imageDimensions[1])

            return DepthFrameData(
                depthMeters = depth,
                confidence = null,
                width = w,
                height = h,
                intrinsics = DepthIntrinsics(fx, fy, cx, cy, w, h),
            )
        }
    }

    companion object {
        private const val TAG = "ArDepthSession"
    }
}

private inline fun <T> Image.use(block: (Image) -> T): T {
    try {
        return block(this)
    } finally {
        close()
    }
}
