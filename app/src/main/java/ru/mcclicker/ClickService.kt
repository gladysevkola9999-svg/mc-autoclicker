package ru.mcclicker

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent

/**
 * Работает в отдельном процессе с uid 2000 (shell) через Shizuku.
 * Инжектит события МЫШИ (SOURCE_MOUSE, BUTTON_PRIMARY) через
 * InputManagerGlobal.injectInputEvent — это НЕ dispatchGesture,
 * поэтому чужие касания (джойстик, прыжок) не отменяются.
 */
class ClickService : IClickService.Stub() {

    // Shizuku создаёт UserService через конструктор (Context).
    @Suppress("unused")
    constructor(context: Context) : super()

    @Volatile
    private var error: String = ""

    // Android 11+ — InputManagerGlobal, Android 8–10 — InputManager.
    private val imClass: Class<*> by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Class.forName("android.hardware.input.InputManagerGlobal")
        } else {
            Class.forName("android.hardware.input.InputManager")
        }
    }
    private val imInstance: Any by lazy {
        imClass.getMethod("getInstance").invoke(null)
    }
    private val injectMethod by lazy {
        imClass.getMethod(
            "injectInputEvent",
            InputEvent::class.java,
            Int::class.javaPrimitiveType
        )
    }

    override fun isReady(): Boolean = true

    override fun lastError(): String = error

    override fun destroy() {
        try {
            System.exit(0)
        } catch (_: Throwable) {
        }
    }

    override fun clickMouse(x: Int, y: Int, holdMs: Int) {
        try {
            val down = buildEvent(MotionEvent.ACTION_DOWN, x, y, MotionEvent.BUTTON_PRIMARY)
            inject(down)
            down.recycle()

            if (holdMs > 0) SystemClock.sleep(holdMs.toLong())

            val up = buildEvent(MotionEvent.ACTION_UP, x, y, 0)
            inject(up)
            up.recycle()
        } catch (t: Throwable) {
            error = t.toString()
        }
    }

    private fun buildEvent(action: Int, x: Int, y: Int, buttonState: Int): MotionEvent {
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_MOUSE
            }
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x.toFloat()
                this.y = y.toFloat()
                pressure = 1f
                size = 1f
            }
        )
        val now = SystemClock.uptimeMillis()
        return MotionEvent.obtain(
            now, now, action, 1, props, coords,
            0, buttonState, 1f, 1f, 0, 0,
            InputDevice.SOURCE_MOUSE, 0
        )
    }

    private fun inject(ev: InputEvent) {
        injectMethod.invoke(imInstance, ev, 0)
    }
}
