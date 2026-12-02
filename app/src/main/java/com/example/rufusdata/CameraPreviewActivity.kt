package com.example.rufusdata

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
 
import android.view.Gravity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.example.rufusdata.camera.CameraRecorderService

import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class CameraPreviewActivity : ComponentActivity() {

    private lateinit var previewView: PreviewView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        previewView = PreviewView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }

        val confirmButton = Button(this).apply {
            text = "Confirmar gravação"
            textSize = 16f
            setTextColor(Color.WHITE)
            isAllCaps = false

            background = GradientDrawable().apply {
                setColor(Color.rgb(145, 179, 66)) // #91B342
                cornerRadius = dp(14).toFloat()
            }

            elevation = dp(3).toFloat()

            setPadding(
                dp(20),
                dp(12),
                dp(20),
                dp(12)
            )

            setOnClickListener {
                startRecording()
            }
        }

        val buttonParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        ).apply {
            leftMargin = dp(20)
            rightMargin = dp(20)
            bottomMargin = dp(24)
        }

        val root = FrameLayout(this).apply {
            addView(previewView)

            addView(confirmButton, buttonParams)
        }

        // Considera a altura dos botões de navegação do Android.
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->

            val navigationBarHeight = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars()
            ).bottom

            buttonParams.bottomMargin = navigationBarHeight + dp(24)

            confirmButton.layoutParams = buttonParams

            insets
        }

        setContentView(root)

        ViewCompat.requestApplyInsets(root)

        startCameraPreview() 
    }

    private fun startCameraPreview() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = androidx.camera.core.Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview
                )
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun startRecording() {
        val intent = Intent(this, CameraRecorderService::class.java).apply {
            action = CameraRecorderService.ACTION_START
        }
        ContextCompat.startForegroundService(this, intent)

        finish()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}