package com.example.game

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import com.example.game.gl.TacticalRenderer

/**
 * Full-bleed OpenGL ES 3.0 tactical FPS surface view with responsive right-side drag camera look.
 * Left-side virtual movement joystick and right tactical trigger controls are rendered smoothly in Compose.
 */
class TacticalSurfaceView(
    context: Context,
    val engine: GameEngine
) : GLSurfaceView(context) {
    private val renderer: TacticalRenderer
    private var lookPointerId = -1
    private var lastLookX = 0f
    private var lastLookY = 0f

    init {
        holder.setFormat(PixelFormat.OPAQUE)
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 0, 24, 0)
        preserveEGLContextOnPause = true
        renderer = TacticalRenderer(engine)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (engine.phase != GamePhase.PLAYING) return super.onTouchEvent(event)
        val idx = event.actionIndex
        val pid = event.getPointerId(idx)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (lookPointerId == -1) {
                    lookPointerId = pid
                    lastLookX = event.getX(idx)
                    lastLookY = event.getY(idx)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val pIdx = event.findPointerIndex(lookPointerId)
                if (pIdx != -1) {
                    val nx = event.getX(pIdx)
                    val ny = event.getY(pIdx)
                    val dx = nx - lastLookX
                    val dy = ny - lastLookY
                    lastLookX = nx
                    lastLookY = ny
                    engine.addLookDelta(dx, dy)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (pid == lookPointerId || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    lookPointerId = -1
                }
            }
        }
        return true
    }

    fun cleanup() {
        queueEvent { renderer.release() }
        engine.release()
    }
}
