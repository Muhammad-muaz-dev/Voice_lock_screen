package com.futurecode.voicelockscreen.ui.intruder

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.CaptureFailure
import android.hardware.camera2.TotalCaptureResult
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

internal class IntruderCaptureUseCase(private val context: Context) {
    suspend fun capture(attempt: Int, method: String): Boolean {
        if (!hasCameraPermission()) return false
        return try {
            captureWithCamera2(attempt, method)
            true
        } catch (cancelled: kotlinx.coroutines.TimeoutCancellationException) {
            Log.w(TAG, "Intruder photo timed out", cancelled)
            false
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Intruder photo unavailable", error)
            false
        }
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private suspend fun captureWithCamera2(attempt: Int, method: String): File = withContext(Dispatchers.IO) {
        val cameraManager = context.getSystemService(CameraManager::class.java)
        val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_FRONT
        } ?: error("No front camera available")
        val sensorOrientation = cameraManager.getCameraCharacteristics(cameraId)
            .get(CameraCharacteristics.SENSOR_ORIENTATION) ?: JPEG_ORIENTATION_NONE

        val outputDir = File(context.filesDir, "intruder_selfies").also { it.mkdirs() }
        val outputFile = File(outputDir, "${System.currentTimeMillis()}_${attempt}_${method}_${UUID.randomUUID()}.jpg")
        val tempFile = File(outputDir, "${outputFile.name}.tmp")
        val thread = HandlerThread("IntruderSelfieCamera").also { it.start() }
        val handler = Handler(thread.looper)
        val imageReader = ImageReader.newInstance(
            IMAGE_WIDTH,
            IMAGE_HEIGHT,
            ImageFormat.JPEG,
            1
        )
        // Drain preview frames so auto exposure/white balance can settle before the JPEG.
        val previewReader = ImageReader.newInstance(IMAGE_WIDTH, IMAGE_HEIGHT, ImageFormat.YUV_420_888, 2)
        previewReader.setOnImageAvailableListener({ reader ->
            runCatching { reader.acquireLatestImage()?.close() }
        }, handler)
        var cameraDevice: CameraDevice? = null
        var captureSession: CameraCaptureSession? = null

        try {
            withTimeout(CAPTURE_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                val resumed = AtomicBoolean(false)
                fun finish(result: Result<File>) {
                    if (resumed.compareAndSet(false, true)) {
                        result.fold(
                            onSuccess = { cont.resume(it) },
                            onFailure = { cont.cancel(it) }
                        )
                    }
                }

                imageReader.setOnImageAvailableListener({ reader ->
                    runCatching {
                        requireNotNull(reader.acquireLatestImage()).use { image ->
                            val buffer = image.planes[0].buffer
                            val bytes = ByteArray(buffer.remaining())
                            buffer.get(bytes)
                            writePortraitJpeg(bytes, tempFile, sensorOrientation)
                            check(cont.isActive) { "Capture was cancelled" }
                            check(tempFile.renameTo(outputFile)) { "Unable to save photo" }
                        }
                        outputFile
                    }.let(::finish)
                }, handler)

                cameraManager.openCamera(
                    cameraId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            if (!cont.isActive) { camera.close(); return }
                            cameraDevice = camera
                            val request = camera.createCaptureRequest(
                                CameraDevice.TEMPLATE_STILL_CAPTURE
                            ).apply {
                                addTarget(imageReader.surface)
                                set(CaptureRequest.JPEG_ORIENTATION, JPEG_ORIENTATION_NONE)
                                set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                            }

                            camera.createCaptureSession(
                                listOf(imageReader.surface, previewReader.surface),
                                object : CameraCaptureSession.StateCallback() {
                                    override fun onConfigured(session: CameraCaptureSession) {
                                        captureSession = session
                                        var shutterRequested = false
                                        var previewFrames = 0
                                        fun takePhoto() {
                                            if (shutterRequested || !cont.isActive) return
                                            shutterRequested = true
                                            runCatching {
                                                session.stopRepeating()
                                                session.capture(request.build(), object : CameraCaptureSession.CaptureCallback() {
                                                    override fun onCaptureFailed(session: CameraCaptureSession, request: CaptureRequest, failure: CaptureFailure) {
                                                        finish(Result.failure(IllegalStateException("JPEG capture failed: ${failure.reason}")))
                                                    }
                                                }, handler)
                                            }.onFailure { finish(Result.failure(it)) }
                                        }
                                        val preview = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                            addTarget(previewReader.surface)
                                            set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                            set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                                        }
                                        runCatching {
                                            session.setRepeatingRequest(preview.build(), object : CameraCaptureSession.CaptureCallback() {
                                                override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                                                    previewFrames++
                                                    val ae = result.get(CaptureResult.CONTROL_AE_STATE)
                                                    val awb = result.get(CaptureResult.CONTROL_AWB_STATE)
                                                    val exposureReady = ae == null || ae == CaptureResult.CONTROL_AE_STATE_CONVERGED ||
                                                        ae == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED || ae == CaptureResult.CONTROL_AE_STATE_LOCKED
                                                    val colorReady = awb == null || awb == CaptureResult.CONTROL_AWB_STATE_CONVERGED ||
                                                        awb == CaptureResult.CONTROL_AWB_STATE_LOCKED
                                                    if (previewFrames >= MIN_PREVIEW_FRAMES && exposureReady && colorReady) takePhoto()
                                                }
                                            }, handler)
                                            // Some devices never report converged 3A metadata; bound the wait.
                                            handler.postDelayed({ takePhoto() }, EXPOSURE_WAIT_MS)
                                        }.onFailure { finish(Result.failure(it)) }
                                    }

                                    override fun onConfigureFailed(session: CameraCaptureSession) {
                                        finish(Result.failure(IllegalStateException("Camera configure failed")))
                                    }
                                },
                                handler
                            )
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            camera.close()
                            finish(Result.failure(IllegalStateException("Camera disconnected")))
                        }

                        override fun onError(camera: CameraDevice, error: Int) {
                            camera.close()
                            finish(Result.failure(IllegalStateException("Camera error $error")))
                        }
                    },
                    handler
                )
                }
            }
        } catch (error: Throwable) {
            tempFile.delete()
            outputFile.delete()
            throw error
        } finally {
            handler.removeCallbacksAndMessages(null)
            runCatching { captureSession?.close() }
            runCatching { cameraDevice?.close() }
            imageReader.close()
            previewReader.close()
            thread.quitSafely()
        }
    }

    private fun writePortraitJpeg(
        jpegBytes: ByteArray,
        outputFile: File,
        sensorOrientation: Int
    ) {
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)) {
            "Camera returned an invalid JPEG"
        }

        val portraitBitmap = if (bitmap.width > bitmap.height) {
            rotateBitmap(bitmap, sensorOrientation)
        } else {
            bitmap
        }

        outputFile.outputStream().use { stream ->
            check(portraitBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) {
                "Unable to encode intruder selfie"
            }
        }

        if (portraitBitmap !== bitmap) {
            portraitBitmap.recycle()
        }
        bitmap.recycle()
    }

    private fun rotateBitmap(bitmap: Bitmap, sensorOrientation: Int): Bitmap {
        val rotation = sensorOrientation.takeIf { it in 1..359 } ?: PORTRAIT_FALLBACK_ROTATION
        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            Matrix().apply { postRotate(rotation.toFloat()) },
            true
        )
    }

    private companion object {
        const val TAG = "IntruderCapture"
        const val IMAGE_WIDTH = 640
        const val IMAGE_HEIGHT = 480
        const val JPEG_ORIENTATION_NONE = 0
        const val JPEG_QUALITY = 92
        const val PORTRAIT_FALLBACK_ROTATION = 270
        const val MIN_PREVIEW_FRAMES = 6
        const val EXPOSURE_WAIT_MS = 1_500L
        const val CAPTURE_TIMEOUT_MS = 8_000L
    }
}


