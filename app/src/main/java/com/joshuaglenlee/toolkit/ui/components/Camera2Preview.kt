package com.joshuaglenlee.toolkit.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.max

/**
 * Pure Android Camera2 preview + optional torch and Cr-plane red-signal analyzer.
 * Uses only platform android.hardware.camera2 APIs (zero bundled native .so libraries).
 */
@Composable
fun Camera2Preview(
    modifier: Modifier = Modifier,
    enableTorch: Boolean = false,
    onRedSignalSampled: ((redMean: Double, timestampMs: Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentSampleCallback by rememberUpdatedState(onRedSignalSampled)

    val controller = remember(context, enableTorch, onRedSignalSampled != null) {
        Camera2SessionController(
            context = context.applicationContext,
            enableTorch = enableTorch,
            needsAnalysis = onRedSignalSampled != null,
            onRedSample = { red, ts -> currentSampleCallback?.invoke(red, ts) }
        )
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.resume()
                Lifecycle.Event.ON_PAUSE -> controller.closeCamera()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).also { tv ->
                controller.attachTextureView(tv)
            }
        },
        modifier = modifier
    )
}

private class Camera2SessionController(
    private val context: Context,
    private val enableTorch: Boolean,
    private val needsAnalysis: Boolean,
    private val onRedSample: (Double, Long) -> Unit
) {
    private val lock = Any()

    private var textureView: TextureView? = null
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewSurface: Surface? = null
    private var previewSize: Size = Size(640, 480)
    private var sensorOrientation: Int = 90
    private var isReleased = false
    private var isOpening = false

    fun attachTextureView(view: TextureView) {
        textureView = view
        view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                startBackgroundThread()
                openCamera(width, height)
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                configureTransform(width, height)
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                closeCamera()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }
        if (view.isAvailable) {
            startBackgroundThread()
            openCamera(view.width, view.height)
        }
    }

    fun resume() {
        val view = textureView ?: return
        synchronized(lock) {
            if (isReleased || cameraDevice != null || isOpening) return
        }
        if (view.isAvailable) {
            startBackgroundThread()
            openCamera(view.width, view.height)
        }
    }

    private fun startBackgroundThread() {
        synchronized(lock) {
            if (isReleased) return
            if (backgroundThread == null) {
                val thread = HandlerThread("ToolKitCamera2").apply { start() }
                backgroundThread = thread
                backgroundHandler = Handler(thread.looper)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(viewWidth: Int, viewHeight: Int) {
        val handler: Handler?
        synchronized(lock) {
            if (isReleased || isOpening || cameraDevice != null) return
            handler = backgroundHandler
            if (handler == null) return
            isOpening = true
        }

        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: run {
            synchronized(lock) { isOpening = false }
            return
        }

        try {
            val cameraId = selectBackCameraId(manager) ?: run {
                synchronized(lock) { isOpening = false }
                return
            }
            val characteristics = manager.getCameraCharacteristics(cameraId)
            sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            val flashAvailable = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)

            val previewChoices = map?.getOutputSizes(SurfaceTexture::class.java)
            previewSize = chooseOptimalSize(previewChoices, 1280, 720)
            configureTransform(viewWidth, viewHeight)

            val reader = if (needsAnalysis) {
                val analysisChoices = map?.getOutputSizes(ImageFormat.YUV_420_888)
                val analysisSize = chooseSmallestSize(analysisChoices)
                ImageReader.newInstance(
                    analysisSize.width,
                    analysisSize.height,
                    ImageFormat.YUV_420_888,
                    2
                ).apply {
                    setOnImageAvailableListener({ r ->
                        val image = try {
                            r.acquireLatestImage()
                        } catch (_: Exception) {
                            null
                        } ?: return@setOnImageAvailableListener
                        try {
                            val redMean = extractCrChannelMean(image)
                            onRedSample(redMean, System.currentTimeMillis())
                        } finally {
                            image.close()
                        }
                    }, handler)
                }
            } else null

            synchronized(lock) {
                if (isReleased) {
                    reader?.close()
                    isOpening = false
                    return
                }
                imageReader?.close()
                imageReader = reader
            }

            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    val isAlive: Boolean
                    synchronized(lock) {
                        isOpening = false
                        isAlive = !isReleased
                        if (isAlive) {
                            cameraDevice = camera
                        }
                    }
                    if (!isAlive) {
                        camera.close()
                        return
                    }
                    createPreviewSession(camera, flashAvailable)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    synchronized(lock) {
                        isOpening = false
                        if (cameraDevice === camera) cameraDevice = null
                    }
                    camera.close()
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    synchronized(lock) {
                        isOpening = false
                        if (cameraDevice === camera) cameraDevice = null
                    }
                    camera.close()
                }
            }, handler)
        } catch (_: Exception) {
            synchronized(lock) { isOpening = false }
        }
    }

    private fun createPreviewSession(camera: CameraDevice, flashAvailable: Boolean) {
        val view = textureView ?: return
        val surfaceTexture = view.surfaceTexture ?: return
        val handler: Handler
        val readerSurface: Surface?
        synchronized(lock) {
            if (isReleased || cameraDevice !== camera) return
            handler = backgroundHandler ?: return
            readerSurface = imageReader?.surface
        }

        surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
        val surface = Surface(surfaceTexture)
        synchronized(lock) {
            previewSurface?.release()
            previewSurface = surface
        }

        val stateCallback = object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(session: CameraCaptureSession) {
                synchronized(lock) {
                    if (isReleased || cameraDevice !== camera) {
                        session.close()
                        return
                    }
                    captureSession = session
                }
                try {
                    val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                        addTarget(surface)
                        if (readerSurface != null) {
                            addTarget(readerSurface)
                        }
                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                        if (enableTorch && flashAvailable) {
                            set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                        }
                    }
                    session.setRepeatingRequest(builder.build(), null, handler)
                } catch (_: Exception) {
                }
            }

            override fun onConfigureFailed(session: CameraCaptureSession) = Unit
        }

        try {
            val targets = if (readerSurface != null) listOf(surface, readerSurface) else listOf(surface)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val configs = targets.map { OutputConfiguration(it) }
                val sessionConfig = SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    configs,
                    { runnable -> handler.post(runnable) },
                    stateCallback
                )
                camera.createCaptureSession(sessionConfig)
            } else {
                @Suppress("DEPRECATION")
                camera.createCaptureSession(targets, stateCallback, handler)
            }
        } catch (_: Exception) {
        }
    }

    private fun configureTransform(viewWidth: Int, viewHeight: Int) {
        val view = textureView ?: return
        if (viewWidth <= 0 || viewHeight <= 0) return

        val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
        val matrix = Matrix()
        val centerX = viewWidth / 2f
        val centerY = viewHeight / 2f

        val swapped = when (displayRotation) {
            Surface.ROTATION_90, Surface.ROTATION_270 -> sensorOrientation == 0 || sensorOrientation == 180
            else -> sensorOrientation == 90 || sensorOrientation == 270
        }

        val bufferW = (if (swapped) previewSize.height else previewSize.width).toFloat()
        val bufferH = (if (swapped) previewSize.width else previewSize.height).toFloat()

        // Scale so camera preview center-crops cleanly to match container aspect ratio
        val viewScaleX = bufferW / viewWidth
        val viewScaleY = bufferH / viewHeight
        val fillScale = max(1f / viewScaleX, 1f / viewScaleY)
        matrix.setScale(viewScaleX * fillScale, viewScaleY * fillScale, centerX, centerY)

        when (displayRotation) {
            Surface.ROTATION_90, Surface.ROTATION_270 -> {
                matrix.postRotate(90f * (displayRotation - 2), centerX, centerY)
            }
            Surface.ROTATION_180 -> {
                matrix.postRotate(180f, centerX, centerY)
            }
        }
        view.post {
            val released = synchronized(lock) { isReleased }
            if (!released && view.isAttachedToWindow) {
                view.setTransform(matrix)
            }
        }
    }

    fun closeCamera() {
        val sessionToClose: CameraCaptureSession?
        val deviceToClose: CameraDevice?
        val readerToClose: ImageReader?
        val surfaceToRelease: Surface?
        synchronized(lock) {
            isOpening = false
            sessionToClose = captureSession
            captureSession = null
            deviceToClose = cameraDevice
            cameraDevice = null
            readerToClose = imageReader
            imageReader = null
            surfaceToRelease = previewSurface
            previewSurface = null
        }
        try {
            sessionToClose?.close()
        } catch (_: Exception) {
        }
        try {
            deviceToClose?.close()
        } catch (_: Exception) {
        }
        try {
            readerToClose?.close()
        } catch (_: Exception) {
        }
        try {
            surfaceToRelease?.release()
        } catch (_: Exception) {
        }
    }

    fun release() {
        val threadToQuit: HandlerThread?
        synchronized(lock) {
            isReleased = true
            threadToQuit = backgroundThread
            backgroundThread = null
            backgroundHandler = null
        }
        closeCamera()
        threadToQuit?.quitSafely()
        textureView?.surfaceTextureListener = null
        textureView = null
    }

    private companion object {
        fun selectBackCameraId(manager: CameraManager): String? {
            for (id in manager.cameraIdList) {
                val facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) return id
            }
            return manager.cameraIdList.firstOrNull()
        }

        fun chooseOptimalSize(choices: Array<Size>?, targetW: Int, targetH: Int): Size {
            if (choices.isNullOrEmpty()) return Size(640, 480)
            var best = choices[0]
            var bestScore = Int.MAX_VALUE
            for (size in choices) {
                val score = abs(size.width - targetW) + abs(size.height - targetH)
                if (score < bestScore) {
                    bestScore = score
                    best = size
                }
            }
            return best
        }

        fun chooseSmallestSize(choices: Array<Size>?): Size {
            if (choices.isNullOrEmpty()) return Size(320, 240)
            var best = choices[0]
            for (size in choices) {
                if (size.width >= 160 && size.height >= 120 &&
                    (size.width * size.height < best.width * best.height || best.width < 160)
                ) {
                    best = size
                }
            }
            return best
        }

        fun extractCrChannelMean(image: Image): Double {
            val crPlane = image.planes.getOrNull(2) ?: return 0.0
            val buf = crPlane.buffer
            val len = buf.remaining()
            if (len == 0) return 0.0
            var sum = 0L
            var samples = 0
            val step = (len / 256).coerceAtLeast(1)
            var i = 0
            while (i < len) {
                sum += (buf.get(i).toInt() and 0xFF)
                samples++
                i += step
            }
            return if (samples > 0) sum.toDouble() / samples else 0.0
        }
    }
}
