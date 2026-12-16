package com.example.callerpopup

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.example.R
import com.example.data.AppDatabase
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToInt

/**
 * Manages the `TYPE_APPLICATION_OVERLAY` popup card over incoming/outgoing call screens
 * strictly following KhataWise Caller Popup Guidelines v1.0 (§2.2, §3, §4, §7).
 *
 * - Renders with exact Dark/Light v2 tokens (no drop shadow, 1px Border strong, 18dp radius).
 * - Dismisses on CALL_STATE_IDLE (via TelephonyCallback/PhoneStateListener), Close button,
 *   swipe-up gesture, replacement by another call, or backup timeout (20s call / 5s test).
 * - Never writes phone numbers to logs.
 */
object CallerPopupOverlayManager {

    private data class OverlayPalette(
        val cardBg: Int,
        val raisedBg: Int,
        val border: Int,
        val borderStrong: Int,
        val text: Int,
        val secondary: Int,
        val avatarGold: Int
    )

    private val darkPalette = OverlayPalette(
        cardBg = Color.parseColor("#141A17"),
        raisedBg = Color.parseColor("#1C2420"),
        border = Color.parseColor("#26312C"),
        borderStrong = Color.parseColor("#33413A"),
        text = Color.parseColor("#F4F1EA"),
        secondary = Color.parseColor("#A7B2AC"),
        avatarGold = Color.parseColor("#D9B675")
    )

    private val lightPalette = OverlayPalette(
        cardBg = Color.parseColor("#FFFFFF"),
        raisedBg = Color.parseColor("#F0EDE6"),
        border = Color.parseColor("#E3DDD1"),
        borderStrong = Color.parseColor("#D6CFC1"),
        text = Color.parseColor("#141F1A"),
        secondary = Color.parseColor("#4D5B54"),
        avatarGold = Color.parseColor("#8A5F10")
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var activeOverlayView: View? = null
    private var dismissRunnable: Runnable? = null

    private var activeTelephonyManager: TelephonyManager? = null
    private var activeTelephonyCallback: Any? = null
    @Suppress("DEPRECATION")
    private var activePhoneStateListener: PhoneStateListener? = null
    private var sawNonIdleCallState: Boolean = false

    fun showTestPopup(
        context: Context,
        config: CallerPopupConfig,
        isDarkTheme: Boolean
    ): Boolean {
        return showPopup(
            context = context,
            payload = CallerPopupLogic.SAMPLE_TEST_PAYLOAD,
            config = config,
            isDarkTheme = isDarkTheme,
            autoDismissMs = CallerPopupLogic.AUTO_DISMISS_TEST_MS,
            listenForCallEnd = false
        )
    }

    fun showCallPopup(
        context: Context,
        payload: CallerPopupPayload,
        config: CallerPopupConfig,
        isDarkTheme: Boolean
    ): Boolean {
        return showPopup(
            context = context,
            payload = payload,
            config = config,
            isDarkTheme = isDarkTheme,
            autoDismissMs = CallerPopupLogic.AUTO_DISMISS_CALL_MS,
            listenForCallEnd = true
        )
    }

    /**
     * Shows an interactive draggable overlay directly on the user's screen so they can drag
     * the popup card up or down to avoid their specific phone dialer's buttons and save it.
     */
    fun showPositionAdjustmentOverlay(
        context: Context,
        config: CallerPopupConfig,
        isDarkTheme: Boolean,
        onPositionSaved: (Int) -> Unit
    ): Boolean {
        val appContext = context.applicationContext
        if (!CallerPopupPermissionsHelper.hasOverlayPermission(appContext)) {
            return false
        }

        mainHandler.post {
            try {
                removeOverlayInternal()

                val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    ?: return@post
                windowManager = wm

                val palette = if (isDarkTheme) darkPalette else lightPalette
                val screenHeightPx = getScreenHeightPx(appContext, wm)
                val statusBarPx = getStatusBarHeightPx(appContext)
                val navBarPx = getNavigationBarHeightPx(appContext)
                val topMarginPx = dp(appContext, CallerPopupLogic.TOP_MARGIN_BELOW_STATUS_BAR_DP)
                val bottomMarginPx = dp(appContext, CallerPopupLogic.CUSTOM_BOTTOM_MARGIN_DP)
                val estimatedCardHeightPx = estimateCardHeightPx(appContext, config)

                val initialPercent = CallerPopupLogic.presetToPercent(
                    position = config.position,
                    customPositionPercent = config.customPositionPercent
                )
                var currentPercent = initialPercent

                val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                @Suppress("DEPRECATION")
                val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    layoutType,
                    flags,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = CallerPopupLogic.computeCustomYOffsetPx(
                        screenHeightPx = screenHeightPx,
                        statusBarHeightPx = statusBarPx,
                        navBarHeightPx = navBarPx,
                        estimatedCardHeightPx = estimatedCardHeightPx,
                        topMarginPx = topMarginPx,
                        bottomMarginPx = bottomMarginPx,
                        customPositionPercent = initialPercent
                    )
                }

                val rootContainer = LinearLayout(appContext).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    clipChildren = false
                    clipToPadding = false
                }

                val hintPillBg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(appContext, 14).toFloat()
                    setColor(Color.parseColor("#0A5C44"))
                }
                val hintRow = LinearLayout(appContext).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = hintPillBg
                    setPadding(dp(appContext, 14), dp(appContext, 8), dp(appContext, 10), dp(appContext, 8))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = dp(appContext, CallerPopupLogic.HORIZONTAL_MARGIN_DP)
                        marginEnd = dp(appContext, CallerPopupLogic.HORIZONTAL_MARGIN_DP)
                        bottomMargin = dp(appContext, 6)
                    }
                }

                val hintLabel = TextView(appContext).apply {
                    text = "Drag card up or down ($currentPercent%)"
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                hintRow.addView(hintLabel)

                val doneBg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(appContext, 10).toFloat()
                    setColor(Color.WHITE)
                }
                val doneBtn = TextView(appContext).apply {
                    text = "Save"
                    setTextColor(Color.parseColor("#0A5C44"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    background = doneBg
                    setPadding(dp(appContext, 14), dp(appContext, 6), dp(appContext, 14), dp(appContext, 6))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        onPositionSaved(currentPercent)
                        dismiss()
                    }
                }
                hintRow.addView(doneBtn)
                rootContainer.addView(hintRow)

                val previewCard = buildPopupView(
                    context = appContext,
                    payload = CallerPopupLogic.SAMPLE_TEST_PAYLOAD,
                    config = config,
                    palette = palette,
                    enableSwipeUpDismiss = false
                )
                rootContainer.addView(previewCard)

                var startRawY = 0f
                var startWindowY = params.y
                val dragTouchListener = View.OnTouchListener { _, event ->
                    val actualHeight = rootContainer.height.takeIf { it > 0 } ?: (estimatedCardHeightPx + dp(appContext, 44))
                    val minY = (statusBarPx + topMarginPx).coerceAtLeast(0)
                    val maxY = (screenHeightPx - navBarPx - actualHeight - bottomMarginPx).coerceAtLeast(minY)
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            startRawY = event.rawY
                            startWindowY = params.y
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val nextY = (startWindowY + (event.rawY - startRawY)).roundToInt().coerceIn(minY, maxY)
                            params.y = nextY
                            currentPercent = CallerPopupLogic.computePercentFromYOffsetPx(
                                yPx = nextY,
                                screenHeightPx = screenHeightPx,
                                statusBarHeightPx = statusBarPx,
                                navBarHeightPx = navBarPx,
                                estimatedCardHeightPx = actualHeight,
                                topMarginPx = topMarginPx,
                                bottomMarginPx = bottomMarginPx
                            )
                            hintLabel.text = "Drag card up or down ($currentPercent%)"
                            try {
                                wm.updateViewLayout(rootContainer, params)
                            } catch (_: Throwable) {}
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            onPositionSaved(currentPercent)
                            true
                        }
                        else -> false
                    }
                }
                previewCard.setOnTouchListener(dragTouchListener)
                hintLabel.setOnTouchListener(dragTouchListener)

                rootContainer.alpha = 0f
                wm.addView(rootContainer, params)
                activeOverlayView = rootContainer
                rootContainer.animate()
                    .alpha(1f)
                    .setDuration(CallerPopupLogic.FADE_ANIMATION_MS)
                    .start()

                val timeoutRunnable = Runnable {
                    dismiss()
                }
                dismissRunnable = timeoutRunnable
                mainHandler.postDelayed(timeoutRunnable, CallerPopupLogic.AUTO_DISMISS_POSITION_PICKER_MS)
            } catch (_: Throwable) {
                removeOverlayInternal()
            }
        }
        return true
    }

    suspend fun resolveAppDarkThemeSuspend(context: Context): Boolean {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val themeMode = AppDatabase.getInstance(context.applicationContext).settingsDao().getSettings()?.themeMode
                when (themeMode) {
                    "DARK" -> true
                    "SYSTEM" -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                    else -> false
                }
            } catch (_: Throwable) {
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    fun resolveAppDarkTheme(context: Context): Boolean {
        return try {
            val themeMode = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                AppDatabase.getInstance(context.applicationContext).settingsDao().getSettings()?.themeMode
            }
            when (themeMode) {
                "DARK" -> true
                "SYSTEM" -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                else -> false
            }
        } catch (_: Throwable) {
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    private fun showPopup(
        context: Context,
        payload: CallerPopupPayload,
        config: CallerPopupConfig,
        isDarkTheme: Boolean,
        autoDismissMs: Long,
        listenForCallEnd: Boolean
    ): Boolean {
        val appContext = context.applicationContext
        if (!CallerPopupPermissionsHelper.hasOverlayPermission(appContext)) {
            return false
        }

        mainHandler.post {
            try {
                // Two calls one after another -> replace existing card immediately (§7)
                removeOverlayInternal()

                val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    ?: return@post
                windowManager = wm

                val palette = if (isDarkTheme) darkPalette else lightPalette
                val cardRoot = buildPopupView(appContext, payload, config, palette)

                val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                @Suppress("DEPRECATION")
                var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

                if (config.showOnLockScreen) {
                    @Suppress("DEPRECATION")
                    flags = flags or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                }

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    layoutType,
                    flags,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    when (config.position) {
                        CallerPopupPosition.TOP -> {
                            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                            y = getStatusBarHeightPx(appContext) + dp(appContext, CallerPopupLogic.TOP_MARGIN_BELOW_STATUS_BAR_DP)
                        }
                        CallerPopupPosition.MIDDLE -> {
                            gravity = Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
                            y = 0
                        }
                        CallerPopupPosition.BOTTOM -> {
                            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                            // At least 180dp above the bottom edge so Answer & Decline are never covered (§4)
                            y = dp(appContext, CallerPopupLogic.BOTTOM_SAFE_MARGIN_DP)
                        }
                        CallerPopupPosition.CUSTOM -> {
                            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                            y = CallerPopupLogic.computeCustomYOffsetPx(
                                screenHeightPx = getScreenHeightPx(appContext, wm),
                                statusBarHeightPx = getStatusBarHeightPx(appContext),
                                navBarHeightPx = getNavigationBarHeightPx(appContext),
                                estimatedCardHeightPx = estimateCardHeightPx(appContext, config),
                                topMarginPx = dp(appContext, CallerPopupLogic.TOP_MARGIN_BELOW_STATUS_BAR_DP),
                                bottomMarginPx = dp(appContext, CallerPopupLogic.CUSTOM_BOTTOM_MARGIN_DP),
                                customPositionPercent = config.customPositionPercent
                            )
                        }
                    }
                }

                // 120ms fade-in only; no sound or vibration (§3)
                cardRoot.alpha = 0f
                wm.addView(cardRoot, params)
                activeOverlayView = cardRoot

                cardRoot.animate()
                    .alpha(1f)
                    .setDuration(CallerPopupLogic.FADE_ANIMATION_MS)
                    .start()

                // Polite TalkBack live region announcement (§3 Accessibility)
                val announcement = CallerPopupLogic.buildTalkBackAnnouncement(payload, config)
                cardRoot.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                cardRoot.contentDescription = announcement
                @Suppress("DEPRECATION")
                cardRoot.announceForAccessibility(announcement)

                if (listenForCallEnd) {
                    registerCallEndListener(appContext)
                }

                // Backup timeout dismissal (20s call / 5s test)
                val timeoutRunnable = Runnable {
                    dismiss()
                }
                dismissRunnable = timeoutRunnable
                mainHandler.postDelayed(timeoutRunnable, autoDismissMs)
            } catch (_: Throwable) {
                removeOverlayInternal()
            }
        }
        return true
    }

    fun dismiss() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            removeOverlayInternal()
        } else {
            mainHandler.post { removeOverlayInternal() }
        }
    }

    private fun removeOverlayInternal() {
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        dismissRunnable = null
        unregisterCallEndListener()

        val view = activeOverlayView
        activeOverlayView = null
        if (view != null) {
            try {
                view.animate().cancel()
                windowManager?.removeViewImmediate(view)
            } catch (_: Throwable) {
                try {
                    windowManager?.removeView(view)
                } catch (_: Throwable) {}
            }
        }
    }

    private fun registerCallEndListener(context: Context) {
        if (!CallerPopupPermissionsHelper.hasPhoneStatePermission(context)) return
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        activeTelephonyManager = tm
        sawNonIdleCallState = false

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                registerTelephonyCallbackApi31(context, tm)
            } else {
                registerLegacyPhoneStateListener(tm)
            }
        } catch (_: Throwable) {}
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerTelephonyCallbackApi31(context: Context, tm: TelephonyManager) {
        val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                handleCallStateChange(state)
            }
        }
        tm.registerTelephonyCallback(context.mainExecutor, callback)
        activeTelephonyCallback = callback
    }

    @Suppress("DEPRECATION")
    private fun registerLegacyPhoneStateListener(tm: TelephonyManager) {
        val listener = object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                handleCallStateChange(state)
            }
        }
        tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        activePhoneStateListener = listener
    }

    private fun handleCallStateChange(state: Int) {
        when (state) {
            TelephonyManager.CALL_STATE_RINGING,
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                sawNonIdleCallState = true
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                if (sawNonIdleCallState) {
                    dismiss()
                }
            }
        }
    }

    private fun unregisterCallEndListener() {
        val tm = activeTelephonyManager
        activeTelephonyManager = null
        sawNonIdleCallState = false
        if (tm == null) return

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val cb = activeTelephonyCallback as? TelephonyCallback
                if (cb != null) {
                    tm.unregisterTelephonyCallback(cb)
                }
            } else {
                @Suppress("DEPRECATION")
                val listener = activePhoneStateListener
                if (listener != null) {
                    @Suppress("DEPRECATION")
                    tm.listen(listener, PhoneStateListener.LISTEN_NONE)
                }
            }
        } catch (_: Throwable) {
        } finally {
            activeTelephonyCallback = null
            activePhoneStateListener = null
        }
    }

    private fun buildPopupView(
        context: Context,
        payload: CallerPopupPayload,
        config: CallerPopupConfig,
        palette: OverlayPalette,
        enableSwipeUpDismiss: Boolean = true
    ): View {
        val outerWrapper = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            val sideMargin = dp(context, CallerPopupLogic.HORIZONTAL_MARGIN_DP)
            setPadding(sideMargin, 0, sideMargin, 0)
            clipChildren = false
            clipToPadding = false
        }

        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, 18).toFloat()
            setColor(palette.cardBg)
            setStroke(dp(context, 1), palette.borderStrong)
        }

        val cardPadding = dp(context, config.size.cardPaddingDp)
        val cardRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg
            elevation = 0f // Strictly no drop shadow (§3)
            setPadding(cardPadding, cardPadding, cardPadding, cardPadding)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Swipe up dismisses; tapping the card does nothing (§3)
        if (enableSwipeUpDismiss) {
            val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
            var downY = 0f
            var draggingUp = false
            cardRow.setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downY = event.rawY
                        draggingUp = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val deltaY = event.rawY - downY
                        if (deltaY < -touchSlop) {
                            draggingUp = true
                            view.translationY = deltaY
                            view.alpha = (1f + deltaY / dp(context, 120).toFloat()).coerceIn(0.25f, 1f)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val deltaY = event.rawY - downY
                        if (draggingUp && deltaY < -dp(context, 40)) {
                            dismiss()
                        } else if (draggingUp) {
                            view.animate().translationY(0f).alpha(1f).setDuration(120L).start()
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        // 1. Avatar: first letter of name, wheat gold on Raised, 1px Border, circle 40/48/56
        val avatarPx = dp(context, config.size.avatarSizeDp)
        val avatarBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(palette.raisedBg)
            setStroke(dp(context, 1), palette.border)
        }
        val avatarText = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(avatarPx, avatarPx)
            background = avatarBg
            gravity = Gravity.CENTER
            text = CallerPopupLogic.avatarInitial(payload.name)
            setTextColor(palette.avatarGold)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, (config.size.avatarSizeDp * 0.42f))
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        cardRow.addView(avatarText)

        // Center column: Name + S/o Father · Village + Direction pill
        val centerCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(context, 12)
                marginEnd = dp(context, 10)
            }
        }

        // 2. Name: 17/19/22sp Bold, Text color, one line, ellipsis
        val nameHasDevanagari = CallerPopupLogic.containsDevanagari(payload.name)
        val effectiveNameSp = if (nameHasDevanagari) config.fontSize.nameSp * 1.05f else config.fontSize.nameSp
        val nameView = TextView(context).apply {
            text = payload.name.trim()
            setTextColor(palette.text)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, effectiveNameSp)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            if (nameHasDevanagari) {
                setLineSpacing(0f, 1.5f)
            }
        }
        centerCol.addView(nameView)

        // 3. S/o Father · Village: Father comes first so it is never cut off; Village cuts first (§3)
        val subline = CallerPopupLogic.formatSubline(payload.fatherName, payload.village, config)
        if (subline.hasAnyContent) {
            val subHasDevanagari = CallerPopupLogic.containsDevanagari(subline.joined())
            val effectiveSubSp = if (subHasDevanagari) config.fontSize.sublineSp * 1.05f else config.fontSize.sublineSp

            val subRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(context, 2)
                }
            }

            if (subline.fatherSegment.isNotBlank()) {
                val fatherView = TextView(context).apply {
                    text = subline.fatherSegment
                    setTextColor(palette.secondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, effectiveSubSp)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = if (subline.villageSegment.isNotBlank()) {
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    } else {
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    }
                    if (subHasDevanagari) setLineSpacing(0f, 1.5f)
                }
                subRow.addView(fatherView)
            }

            if (subline.fatherSegment.isNotBlank() && subline.villageSegment.isNotBlank()) {
                val dotView = TextView(context).apply {
                    text = " · "
                    setTextColor(palette.secondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, effectiveSubSp)
                    maxLines = 1
                }
                subRow.addView(dotView)
            }

            if (subline.villageSegment.isNotBlank()) {
                val villageView = TextView(context).apply {
                    text = subline.villageSegment
                    setTextColor(palette.secondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, effectiveSubSp)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                    if (subHasDevanagari) setLineSpacing(0f, 1.5f)
                }
                subRow.addView(villageView)
            }

            centerCol.addView(subRow)
        }

        // 4. Tag pill: "Incoming" or "Outgoing" with phone icon, Raised, 1px Border, 12sp/600, Secondary, height 24dp
        val tagLabel = CallerPopupLogic.formatDirectionTag(payload.direction, config)
        if (tagLabel != null) {
            val pillBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(context, 12).toFloat()
                setColor(palette.raisedBg)
                setStroke(dp(context, 1), palette.border)
            }
            val pillRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg
                setPadding(dp(context, 8), 0, dp(context, 9), 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(context, 24)
                ).apply {
                    topMargin = dp(context, 7)
                }
            }

            val phoneIcon = ImageView(context).apply {
                val drawable = ContextCompat.getDrawable(context, R.drawable.ic_caller_phone)?.mutate()
                if (drawable != null) {
                    DrawableCompat.setTint(drawable, palette.secondary)
                    setImageDrawable(drawable)
                }
                layoutParams = LinearLayout.LayoutParams(dp(context, 12), dp(context, 12)).apply {
                    marginEnd = dp(context, 5)
                }
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            pillRow.addView(phoneIcon)

            val pillText = TextView(context).apply {
                text = tagLabel
                setTextColor(palette.secondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            pillRow.addView(pillText)
            centerCol.addView(pillRow)
        }

        cardRow.addView(centerCol)

        // 5. Close X: 44x44 tap target, radius 14dp, Raised, 1px Border, label "Dismiss" (§3)
        val closeBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, 14).toFloat()
            setColor(palette.raisedBg)
            setStroke(dp(context, 1), palette.border)
        }
        val closeBtn = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(context, 44), dp(context, 44))
            background = closeBg
            contentDescription = "Dismiss"
            isClickable = true
            isFocusable = true
            setOnClickListener { dismiss() }
        }
        val closeIcon = ImageView(context).apply {
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_caller_close)?.mutate()
            if (drawable != null) {
                DrawableCompat.setTint(drawable, palette.secondary)
                setImageDrawable(drawable)
            }
            layoutParams = FrameLayout.LayoutParams(dp(context, 18), dp(context, 18), Gravity.CENTER)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        closeBtn.addView(closeIcon)
        cardRow.addView(closeBtn)

        outerWrapper.addView(cardRow)
        return outerWrapper
    }

    private fun getScreenHeightPx(context: Context, wm: WindowManager): Int {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                wm.currentWindowMetrics.bounds.height()
            } else {
                context.resources.displayMetrics.heightPixels
            }
        } catch (_: Throwable) {
            context.resources.displayMetrics.heightPixels
        }
    }

    private fun getStatusBarHeightPx(context: Context): Int {
        return try {
            val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId > 0) context.resources.getDimensionPixelSize(resId) else dp(context, 24)
        } catch (_: Throwable) {
            dp(context, 24)
        }
    }

    private fun getNavigationBarHeightPx(context: Context): Int {
        return try {
            val resId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (resId > 0) context.resources.getDimensionPixelSize(resId) else dp(context, 48)
        } catch (_: Throwable) {
            dp(context, 48)
        }
    }

    private fun estimateCardHeightPx(context: Context, config: CallerPopupConfig): Int {
        val baseDp = when (config.size) {
            CallerPopupSize.COMPACT -> 96
            CallerPopupSize.REGULAR -> 112
            CallerPopupSize.LARGE -> 128
        }
        return dp(context, baseDp)
    }

    private fun dp(context: Context, value: Int): Int {
        return (value * context.resources.displayMetrics.density).roundToInt()
    }
}
