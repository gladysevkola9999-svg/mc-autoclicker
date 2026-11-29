package ru.mcclicker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import kotlin.math.hypot

/**
 * Два окна поверх игры:
 *  - КРУЖОК (BallView) — управление: тап = старт/стоп, перетаскивание = перемещение.
 *  - ПРИЦЕЛ (TargetView) — точка, куда уходят клики. Перетаскивается, пока клики выключены.
 *
 * Пока клики идут, окно прицела становится NOT_TOUCHABLE, чтобы инжектированные
 * события мыши проходили в игру, а не в оверлей.
 */
class OverlayService : Service() {

    companion object {
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        const val EXTRA_CPS = "cps"
        private const val CHANNEL_ID = "mc_clicker"
        private const val NOTIF_ID = 1001
        private const val BALL_DP = 64
        private const val TARGET_DP = 48
        private const val TAP_SLOP_DP = 8
    }

    private lateinit var wm: WindowManager
    private var ball: BallView? = null
    private var ballLp: WindowManager.LayoutParams? = null
    private var target: TargetView? = null
    private var targetLp: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())

    private var cps = 20
    private var clicking = false

    private val clickRunnable = object : Runnable {
        override fun run() {
            if (!clicking) return
            val lp = targetLp
            if (lp == null) {
                stopClicking()
                return
            }
            val cx = lp.x + dp(TARGET_DP) / 2
            val cy = lp.y + dp(TARGET_DP) / 2
            val hold = (1000 / cps / 2).coerceIn(8, 40)
            val ok = ShizukuBridge.click(cx, cy, hold)
            if (!ok) {
                stopClicking()
                toast("Ошибка клика: ${ShizukuBridge.lastError}")
                return
            }
            handler.postDelayed(this, (1000L / cps).coerceAtLeast(20L))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopClicking()
                removeViews()
                stopForeground(true)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                cps = intent?.getIntExtra(EXTRA_CPS, 20) ?: 20
                startForeground(NOTIF_ID, buildNotification())
                if (ball == null) addViews()
            }
        }
        return START_STICKY
    }

    private fun baseFlags() =
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

    private fun overlayType() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun addViews() {
        val metrics = resources.displayMetrics

        // --- прицел ---
        val tSize = dp(TARGET_DP)
        val tv = TargetView(this)
        val tlp = WindowManager.LayoutParams(
            tSize, tSize, overlayType(), baseFlags(), PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = metrics.widthPixels / 2 - tSize / 2
            y = metrics.heightPixels / 2 - tSize / 2
        }

        // --- кружок ---
        val bSize = dp(BALL_DP)
        val bv = BallView(this)
        val blp = WindowManager.LayoutParams(
            bSize, bSize, overlayType(), baseFlags(), PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(24)
            y = metrics.heightPixels / 3
        }

        try {
            wm.addView(tv, tlp)
            wm.addView(bv, blp)
            target = tv
            targetLp = tlp
            ball = bv
            ballLp = blp
        } catch (t: Throwable) {
            toast("Не удалось показать оверлей: ${t.message}")
            stopSelf()
        }
    }

    private fun removeViews() {
        ball?.let { runCatching { wm.removeView(it) } }
        target?.let { runCatching { wm.removeView(it) } }
        ball = null
        target = null
        ballLp = null
        targetLp = null
    }

    private fun setTargetTouchable(touchable: Boolean) {
        val v = target ?: return
        val lp = targetLp ?: return
        lp.flags = if (touchable) baseFlags()
        else baseFlags() or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        runCatching { wm.updateViewLayout(v, lp) }
    }

    private fun startClicking() {
        if (!ShizukuBridge.isReady()) {
            toast("Shizuku-канал не готов: ${ShizukuBridge.lastError}")
            return
        }
        clicking = true
        setTargetTouchable(false)
        ball?.invalidate()
        handler.removeCallbacks(clickRunnable)
        handler.post(clickRunnable)
    }

    private fun stopClicking() {
        clicking = false
        handler.removeCallbacks(clickRunnable)
        setTargetTouchable(true)
        ball?.invalidate()
    }

    private fun toast(msg: String) {
        handler.post { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID, "Автокликер", NotificationManager.IMPORTANCE_LOW
            )
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CHANNEL_ID)
        else
            @Suppress("DEPRECATION") Notification.Builder(this)
        return builder
            .setContentTitle("MC Mouse Clicker")
            .setContentText("Кружок активен · CPS $cps")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_delete, "Стоп", stopIntent)
            .build()
    }

    override fun onDestroy() {
        stopClicking()
        removeViews()
        super.onDestroy()
    }

    /** Общая логика перетаскивания. */
    private abstract inner class DragView(ctx: Context) : View(ctx) {
        protected var downRawX = 0f
        protected var downRawY = 0f
        protected var startX = 0
        protected var startY = 0
        protected var dragging = false

        protected abstract fun layoutParamsRef(): WindowManager.LayoutParams?

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val lp = layoutParamsRef() ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = lp.x
                    startY = lp.y
                    dragging = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && hypot(dx, dy) > dp(TAP_SLOP_DP)) dragging = true
                    if (dragging) {
                        lp.x = startX + dx.toInt()
                        lp.y = startY + dy.toInt()
                        runCatching { wm.updateViewLayout(this, lp) }
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) onTap()
                    return true
                }
            }
            return false
        }

        protected open fun onTap() {}
    }

    /** Кружок управления. */
    private inner class BallView(ctx: Context) : DragView(ctx) {

        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E53935")
        }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(3).toFloat()
            color = Color.WHITE
        }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = dp(13).toFloat()
            isFakeBoldText = true
        }

        override fun layoutParamsRef() = ballLp

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = (minOf(width, height) / 2f) - dp(3)
            fill.color = if (clicking) Color.parseColor("#43A047") else Color.parseColor("#E53935")
            canvas.drawCircle(cx, cy, r, fill)
            canvas.drawCircle(cx, cy, r, ring)
            canvas.drawText(if (clicking) "СТОП" else "КЛИК", cx, cy + text.textSize / 3f, text)
        }

        override fun onTap() {
            if (clicking) stopClicking() else startClicking()
        }
    }

    /** Прицел — точка, куда уходят клики. */
    private inner class TargetView(ctx: Context) : DragView(ctx) {

        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2).toFloat()
            color = Color.parseColor("#00E5FF")
        }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
        }

        override fun layoutParamsRef() = targetLp

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = (minOf(width, height) / 2f) - dp(2)
            canvas.drawCircle(cx, cy, r, stroke)
            canvas.drawLine(cx - r, cy, cx + r, cy, stroke)
            canvas.drawLine(cx, cy - r, cx, cy + r, stroke)
            canvas.drawCircle(cx, cy, dp(3).toFloat(), dot)
        }
    }
}
