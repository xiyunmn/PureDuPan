package com.xiyunmn.puredupan.hook.feature.baidu.shared.video.subtitle

import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.xiyunmn.puredupan.hook.ui.settings.SettingsReloadCleanup
import java.util.Locale
import kotlin.math.roundToInt

/** 颜色编辑只更新弹窗内的样例，确认后一次性应用。 */
internal object SubtitleColorDialog {
    val spectrum = intArrayOf(
        Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED,
    )

    fun show(context: Context, initial: Int, commit: (Int) -> Unit): Dialog {
        val density = context.resources.displayMetrics.density
        val config = context.resources.configuration
        val wide = config.screenWidthDp >= 540 && config.screenHeightDp < 460
        fun dp(value: Int) = (value * density).roundToInt()
        fun rounded(fill: Int, radius: Int) = GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
        }
        fun label(value: String, size: Float) = TextView(context).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        fun column() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        fun rowParams(height: Int, top: Int = 0) = LinearLayout.LayoutParams(MATCH_PARENT, dp(height)).apply {
            topMargin = dp(top)
        }

        val dialog = Dialog(context, android.R.style.Theme_Material_Dialog_NoActionBar)
        val root = column().apply {
            setPadding(dp(20), dp(17), dp(20), dp(17))
            background = rounded(0xff21242b.toInt(), 20)
        }
        root.addView(label("自定义字幕颜色", 16f).apply {
            gravity = Gravity.START
            typeface = Typeface.DEFAULT_BOLD
        })
        val controls = column()
        val actions = column()
        if (wide) {
            val columns = LinearLayout(context)
            columns.addView(controls, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            columns.addView(actions, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(18) })
            root.addView(columns)
        } else {
            root.addView(controls)
            root.addView(actions)
        }
        val sample = label("这是一行字幕", 20f).apply {
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(dp(2).toFloat(), 0f, density, Color.BLACK)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xff101824.toInt(), 0xff42506a.toInt(), 0xff151d29.toInt()),
            ).apply { cornerRadius = dp(9).toFloat() }
        }
        (if (wide) actions else controls).addView(sample, rowParams(54, 12))

        val hsv = FloatArray(3)
        Color.colorToHSV(initial, hsv)
        val plane = ColorPlane(context)
        controls.addView(plane, rowParams(if (wide) 116 else 130, 12))
        val hue = SeekBar(context).apply {
            contentDescription = "色相"
            max = 360
            progressDrawable = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, spectrum).apply {
                setSize(dp(200), dp(12))
                cornerRadius = dp(6).toFloat()
            }
            splitTrack = false
            setPadding(dp(10), dp(12), dp(10), dp(12))
        }
        val thumbShape = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setSize(dp(20), dp(20))
            setStroke(dp(2), Color.WHITE)
        }
        hue.thumb = thumbShape
        hue.thumbOffset = dp(10)
        controls.addView(hue, rowParams(38, 3))

        val code = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(12), 0)
            background = rounded(0xff30343c.toInt(), 9)
        }
        val chip = rounded(initial, 5)
        code.addView(View(context).apply { background = chip }, dp(22), dp(22))
        val hex = EditText(context).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(0xffa6adbc.toInt())
            setSingleLine()
            hint = "#RRGGBB"
            contentDescription = "十六进制颜色"
            textSize = 15f
            typeface = Typeface.MONOSPACE
            background = null
            setPadding(dp(10), 0, 0, 0)
            filters = arrayOf(InputFilter.LengthFilter(7), InputFilter.AllCaps())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }
        code.addView(hex, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        code.addView(label("HEX", 11f).apply { setTextColor(0xffabb3c0.toInt()) })
        actions.addView(code, rowParams(44, if (wide) 10 else 2))

        val buttons = LinearLayout(context)
        val cancel = label("取消", 14f).apply {
            background = rounded(0xff343840.toInt(), 22)
            setOnClickListener { dialog.dismiss() }
        }
        val confirm = label("确定", 14f).apply {
            background = rounded(0xff2985ff.toInt(), 22)
            setOnClickListener {
                commit(Color.HSVToColor(hsv))
                dialog.dismiss()
            }
        }
        buttons.addView(cancel, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        buttons.addView(confirm, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { marginStart = dp(12) })
        actions.addView(buttons, rowParams(44, 12))

        var editing = false
        fun refresh(updateHex: Boolean) {
            val selected = Color.HSVToColor(hsv)
            sample.setTextColor(selected)
            chip.setColor(selected)
            plane.update(hsv)
            hue.progress = hsv[0].roundToInt()
            thumbShape.setColor(plane.hueColor)
            confirm.isEnabled = true
            confirm.alpha = 1f
            hex.setTextColor(Color.WHITE)
            if (updateHex) {
                editing = true
                hex.setText(String.format(Locale.ROOT, "#%06X", selected and 0xffffff))
                hex.setSelection(hex.length())
                editing = false
            }
        }
        plane.onPick = { saturation, brightness ->
            hsv[1] = saturation
            hsv[2] = brightness
            refresh(true)
        }
        hue.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                if (!fromUser) return
                hsv[0] = value.toFloat()
                refresh(true)
            }
            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
        hex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable) {
                if (editing) return
                val digits = s.toString().removePrefix("#")
                val value = digits.takeIf { it.length == 6 && it.all { ch -> ch in '0'..'9' || ch in 'A'..'F' } }
                    ?.toIntOrNull(16)
                if (value == null) {
                    hex.setTextColor(0xffff958b.toInt())
                    confirm.isEnabled = false
                    confirm.alpha = 0.45f
                    return
                }
                Color.colorToHSV(value or Color.BLACK, hsv)
                refresh(false)
            }
        })
        refresh(true)
        dialog.setContentView(ScrollView(context).apply {
            isFocusableInTouchMode = true
            addView(root)
            requestFocus()
        })
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.46f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        }
        SettingsReloadCleanup.showDialog(dialog)
        val width = minOf(if (wide) 560 else 344, config.screenWidthDp - 32)
        dialog.window?.setLayout(dp(width), WRAP_CONTENT)
        return dialog
    }
}

private class ColorPlane(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hue = floatArrayOf(0f, 1f, 1f)
    private var saturation = 0f
    private var brightness = 1f
    private var horizontal: Shader? = null
    private var vertical: Shader? = null
    var onPick: ((Float, Float) -> Unit)? = null
    var hueColor = Color.RED
        private set

    init {
        contentDescription = "饱和度和明度"
        isClickable = true
    }

    fun update(hsv: FloatArray) {
        if (hue[0] != hsv[0]) {
            hue[0] = hsv[0]
            hueColor = Color.HSVToColor(hue)
            horizontal = null
        }
        saturation = hsv[1]
        brightness = hsv[2]
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        horizontal = null
        vertical = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (horizontal == null) {
            horizontal = LinearGradient(0f, 0f, w, 0f, Color.WHITE, hueColor, Shader.TileMode.CLAMP)
        }
        paint.style = Paint.Style.FILL
        paint.shader = horizontal
        val corner = 9 * density
        canvas.drawRoundRect(0f, 0f, w, h, corner, corner, paint)
        paint.shader = vertical
        canvas.drawRoundRect(0f, 0f, w, h, corner, corner, paint)
        paint.shader = null
        val radius = 7 * density
        val x = radius + saturation * (w - 2 * radius)
        val y = radius + (1f - brightness) * (h - 2 * radius)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3 * density
        paint.color = 0x66000000
        canvas.drawCircle(x, y, radius - density, paint)
        paint.strokeWidth = 2 * density
        paint.color = Color.WHITE
        canvas.drawCircle(x, y, radius - density, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> parent.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent.requestDisallowInterceptTouchEvent(false)
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
                return true
            }
            MotionEvent.ACTION_MOVE -> Unit
            else -> return true
        }
        val edge = 7 * density
        val x = ((event.x - edge) / (width - 2 * edge).coerceAtLeast(1f)).coerceIn(0f, 1f)
        val y = ((event.y - edge) / (height - 2 * edge).coerceAtLeast(1f)).coerceIn(0f, 1f)
        onPick?.invoke(x, 1f - y)
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
