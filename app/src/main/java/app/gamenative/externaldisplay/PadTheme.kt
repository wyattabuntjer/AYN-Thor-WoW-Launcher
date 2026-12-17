package app.gamenative.externaldisplay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable

/**
 * Look of the second-screen pad: dark stone panels with gold trim and cream serif lettering.
 * All colors and shapes are drawn in code, so no game artwork is used.
 */
data class PadTheme(
    val background: Int,
    val keyTop: Int,
    val keyBottom: Int,
    val pressedTop: Int,
    val pressedBottom: Int,
    val border: Int,
    val borderInner: Int,
    val borderBright: Int,
    val text: Int,
    val textPressed: Int,
    /** Slightly lighter resting face, for the buttons that should stand out (the action buttons). */
    val raisedTop: Int = 0xFF3D3226.toInt(),
    val raisedBottom: Int = 0xFF261D15.toInt(),
) {
    val typeface: Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)

    private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

    /** Faint gold panel behind a group of buttons, with a beveled frame. [strong] is for the main group. */
    fun groupBackground(density: Float, strong: Boolean): Drawable {
        // The number block's backing follows its Outline and Face settings (their average): at 0% it matches
        // the other panels, at 100% it is the standard stronger look.
        val t = if (strong) (PadSettings.int(PadSettings.NUM_OUTLINE) + PadSettings.int(PadSettings.NUM_FACE)) / 200f else 0f
        // The "backing panels" setting then scales every panel's fill and edge together.
        val all = PadSettings.int(PadSettings.PANEL_LEVEL) / 100f
        fun mix(plain: Int, bold: Int) = ((plain + (bold - plain) * t) * all).toInt().coerceIn(0, 0xFF)
        val edgeAlpha = mix(0x2E, 0x59)
        return PanelDrawable(
            density = density,
            radiusDp = 12f,
            fill = withAlpha(border, mix(0x0F, 0x21)),
            edgeHi = withAlpha(borderBright, (edgeAlpha * 2.4f).toInt().coerceAtMost(0xFF)),
            edgeLo = withAlpha(blend(border, Color.BLACK, 0.6f), (edgeAlpha * 2.2f).toInt().coerceAtMost(0xFF)),
        )
    }

    /** Dim, thinner trim for secondary buttons, so the action buttons stand out. */
    private fun borderMuted(base: Int): Int = blend(base, keyBottom, PadSettings.mutedAmount)
    private fun borderInnerMuted(base: Int): Int = blend(base, keyBottom, PadSettings.mutedAmount)

    private fun blend(from: Int, to: Int, amount: Float): Int {
        fun mix(a: Int, b: Int) = (a + (b - a) * amount).toInt()
        return Color.argb(
            mix(Color.alpha(from), Color.alpha(to)),
            mix(Color.red(from), Color.red(to)),
            mix(Color.green(from), Color.green(to)),
            mix(Color.blue(from), Color.blue(to)),
        )
    }

    /**
     * One button face, beveled like a WoW frame: a light edge top-left, a dark edge bottom-right, a thin inner line.
     * [emphasized] gives it the bright outline and inner glow used for "locked".
     * [muted] dims the trim of a resting button; pressed or emphasized buttons always keep the full trim.
     * [flash] adds the warm burst on a pressed button.
     */
    fun buttonBackground(
        density: Float,
        radiusDp: Float,
        active: Boolean,
        emphasized: Boolean = false,
        muted: Boolean = false,
        raised: Boolean = false,
        /** The number block's buttons: their outline and face follow the number block settings. */
        numbers: Boolean = false,
        /** A user-chosen trim color replacing the gold. */
        accent: Int? = null,
        /** How strong the outline is, 0 (faded into the key face) to 1 (normal). */
        edgeLevel: Float = 1f,
        /** Kept for callers; a lit (pressed or active) button always gets the burst, so every one looks the same. */
        flash: Boolean = false,
        /** A resting button that is tapped (not just toggled) also lights up while the finger is down. */
        pressable: Boolean = false,
    ): Drawable {
        val edge = accent ?: border
        val edgeInner = if (accent != null) blend(accent, keyBottom, 0.55f) else borderInner
        val edgeBright = if (accent != null) blend(accent, Color.WHITE, 0.3f) else borderBright
        val dim = muted && !active && !emphasized
        // Number buttons at rest sit between the other buttons' look (0) and the standard bold number look (1).
        val custom = numbers && !active && !emphasized
        val outline = PadSettings.int(PadSettings.NUM_OUTLINE) / 100f
        val face = PadSettings.int(PadSettings.NUM_FACE) / 100f
        val recess = if (custom) PadSettings.int(PadSettings.NUM_RECESS) / 100f else 0f
        var top = if (active) pressedTop else if (custom) blend(keyTop, raisedTop, face) else if (raised) raisedTop else keyTop
        var bottom = if (active) pressedBottom else if (custom) blend(keyBottom, raisedBottom, face) else if (raised) raisedBottom else keyBottom
        // The number block's buttons are recessed, action-bar style: a darker face with an inner shadow.
        if (custom) {
            top = blend(top, Color.BLACK, 0.35f * recess)
            bottom = blend(bottom, Color.BLACK, 0.45f * recess)
        }
        val strokeDp = if (emphasized) 4f else if (custom) 2f + outline else if (dim) 2f else 3f
        val strokeColor = when {
            active || emphasized -> edgeBright
            custom -> blend(borderMuted(edge), edge, outline)
            dim -> borderMuted(edge)
            else -> edge
        }
        val innerColor = if (custom) blend(borderInnerMuted(edgeInner), edgeInner, outline) else if (dim) borderInnerMuted(edgeInner) else edgeInner
        fun fade(color: Int) = if (edgeLevel < 1f) blend(color, bottom, 1f - edgeLevel) else color
        val lit = when {
            emphasized -> withAlpha(edgeBright, 0xFF)
            active -> withAlpha(edgeBright, 0xFF)
            else -> 0
        }
        return BevelDrawable(
            density = density,
            radiusDp = if (custom) radiusDp * (1f - 0.4f * recess) else radiusDp,
            faceTop = top,
            faceBottom = bottom,
            edgeHi = fade(blend(strokeColor, Color.WHITE, 0.35f)),
            edgeMid = fade(strokeColor),
            edgeLo = fade(blend(strokeColor, Color.BLACK, 0.45f)),
            innerLine = fade(innerColor),
            strokeDp = strokeDp,
            recess = recess,
            glow = lit,
            flash = active,
            glowStrength = if (emphasized) 1f else 0.35f,
        ).let { bevel ->
            if (!pressable || active) bevel
            else StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), buttonBackground(density, radiusDp, active = true, accent = accent))
                addState(intArrayOf(), bevel)
            }
        }
    }

    /** A slider's thumb: a small raised bevel button, like the pad's buttons. */
    fun sliderThumb(density: Float): Drawable =
        android.graphics.drawable.LayerDrawable(arrayOf<Drawable>(buttonBackground(density, 7f, active = false, raised = true))).apply {
            val size = (26 * density).toInt()
            setLayerSize(0, size, size)
        }

    /** A slider's track: a recessed bevel groove with a gold fill for the part that is set. */
    fun sliderTrack(density: Float): Drawable {
        val height = (12 * density).toInt()
        val inset = (3 * density).toInt()
        val fill = android.graphics.drawable.ClipDrawable(
            android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 4 * density
                setColor(withAlpha(border, 0xD0))
            },
            android.view.Gravity.START,
            android.graphics.drawable.ClipDrawable.HORIZONTAL,
        )
        return android.graphics.drawable.LayerDrawable(arrayOf<Drawable>(buttonBackground(density, 6f, active = false, muted = true), fill)).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
            setLayerSize(0, -1, height)
            setLayerGravity(0, android.view.Gravity.CENTER_VERTICAL or android.view.Gravity.FILL_HORIZONTAL)
            setLayerSize(1, -1, height - 2 * inset)
            setLayerGravity(1, android.view.Gravity.CENTER_VERTICAL or android.view.Gravity.FILL_HORIZONTAL)
            setLayerInsetLeft(1, inset)
            setLayerInsetRight(1, inset)
        }
    }

    /** Normal face, switching to the glowing face while pressed. */
    fun buttonStates(density: Float, radiusDp: Float, muted: Boolean = false, numbers: Boolean = false, accent: Int? = null): StateListDrawable =
        StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), buttonBackground(density, radiusDp, active = true, accent = accent, flash = true))
            addState(intArrayOf(), buttonBackground(density, radiusDp, active = false, muted = muted, numbers = numbers, accent = accent))
        }

    companion object {
        val DEFAULT = PadTheme(
            background = 0xFF0A0807.toInt(),
            keyTop = 0xFF28201A.toInt(),
            keyBottom = 0xFF16110E.toInt(),
            pressedTop = 0xFFC08A28.toInt(),
            pressedBottom = 0xFF70480F.toInt(),
            border = 0xFFB08C40.toInt(),
            borderInner = 0xFF5E461C.toInt(),
            borderBright = 0xFFDEBA64.toInt(),
            text = 0xFFECDEBA.toInt(),
            textPressed = 0xFFFFF6D8.toInt(),
        )
    }
}

/**
 * A button face drawn by hand: gradient face, an edge that is light top-left and dark bottom-right, a thin inner
 * line, and a faint inner highlight and shadow. [recess] (0 to 1) adds an inner shadow (the number slots); [glow] adds a
 * gold glow just inside the edge; [flash] adds the warm burst of a pressed button.
 */
private class BevelDrawable(
    private val density: Float,
    private val radiusDp: Float,
    private val faceTop: Int,
    private val faceBottom: Int,
    private val edgeHi: Int,
    private val edgeMid: Int,
    private val edgeLo: Int,
    private val innerLine: Int,
    private val strokeDp: Float,
    private val recess: Float,
    private val glow: Int,
    private val flash: Boolean,
    /** 1 for the full inner glow (locked buttons); a pressed button's is lighter. */
    private val glowStrength: Float = 1f,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var faceShader: Shader? = null
    private var edgeShader: Shader? = null
    private var bevelShader: Shader? = null
    private var flashShader: Shader? = null

    private val built = Rect()

    /** Shaders follow the bounds they were built for; they are checked on every draw, so a state switch can never show stale ones. */
    private fun buildShaders() {
        val box = getBounds()
        if (box.isEmpty || box == built) return
        built.set(box)
        val l = box.left.toFloat()
        val t = box.top.toFloat()
        val r = box.right.toFloat()
        val b = box.bottom.toFloat()
        faceShader = LinearGradient(0f, t, 0f, b, faceTop, faceBottom, Shader.TileMode.CLAMP)
        edgeShader = LinearGradient(l, t, r, b, intArrayOf(edgeHi, edgeMid, edgeLo), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        bevelShader = LinearGradient(
            l, t, r, b,
            intArrayOf(Color.argb(0x38, 0xFF, 0xE0, 0xA0), Color.argb(0, 0, 0, 0), Color.argb(0x70, 0, 0, 0)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        flashShader = if (flash) {
            RadialGradient(
                (l + r) / 2f, t + (b - t) * 0.45f, maxOf(r - l, b - t) * 0.6f,
                Color.argb(0x44, 0xFF, 0xF8, 0xDC), Color.argb(0, 0xFF, 0xF8, 0xDC), Shader.TileMode.CLAMP,
            )
        } else {
            null
        }
    }

    override fun onBoundsChange(bounds: Rect) {
        invalidateSelf()
    }

    private fun ring(inset: Float) {
        rect.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset)
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        buildShaders()
        val radius = radiusDp * density
        val edgeWidth = strokeDp * density
        val px = density.coerceAtLeast(1f)

        // Face.
        paint.style = Paint.Style.FILL
        paint.shader = faceShader
        paint.color = Color.BLACK // a shader is scaled by the paint's alpha, so never inherit the last frame's color
        ring(edgeWidth / 2f)
        canvas.drawRoundRect(rect, radius, radius, paint)

        // Inner shadow for the recessed slots.
        paint.style = Paint.Style.STROKE
        paint.shader = null
        paint.strokeWidth = px
        if (recess > 0.01f) {
            for (i in 0..2) {
                paint.color = Color.argb(((120 - i * 40) * recess).toInt(), 0, 0, 0)
                ring(edgeWidth + px * (i + 0.5f))
                val r = (radius - edgeWidth - px * i).coerceAtLeast(2f)
                canvas.drawRoundRect(rect, r, r, paint)
            }
        }

        // Warm burst on a pressed button.
        flashShader?.let {
            paint.style = Paint.Style.FILL
            paint.shader = it
            paint.color = Color.BLACK // a shader is scaled by the paint's alpha, so never inherit the last frame's color
            ring(edgeWidth)
            val r = (radius - edgeWidth).coerceAtLeast(2f)
            canvas.drawRoundRect(rect, r, r, paint)
        }

        // The beveled edge: light top-left, dark bottom-right.
        paint.style = Paint.Style.STROKE
        paint.shader = edgeShader
        paint.color = Color.BLACK // a shader is scaled by the paint's alpha, so never inherit the last frame's color
        paint.strokeWidth = edgeWidth
        ring(edgeWidth / 2f)
        canvas.drawRoundRect(rect, radius, radius, paint)

        // Thin inner line.
        val inner = (radius - edgeWidth).coerceAtLeast(2f)
        paint.shader = null
        paint.strokeWidth = px
        paint.color = innerLine
        ring(edgeWidth + px * 0.5f)
        canvas.drawRoundRect(rect, inner, inner, paint)

        // Faint inner highlight and shadow, to give the edge some thickness.
        paint.shader = bevelShader
        paint.color = Color.BLACK // a shader is scaled by the paint's alpha, so never inherit the last frame's color
        paint.strokeWidth = px * 1.5f
        ring(edgeWidth + px * 2f)
        val bevelRadius = (inner - px).coerceAtLeast(2f)
        canvas.drawRoundRect(rect, bevelRadius, bevelRadius, paint)

        // Gold glow just inside the edge, for locked and pressed buttons.
        if (glow != 0) {
            paint.shader = null
            paint.strokeWidth = px
            for (i in 0..2) {
                paint.color = Color.argb(((150 - i * 50) * glowStrength).toInt(), Color.red(glow), Color.green(glow), Color.blue(glow))
                ring(edgeWidth + px * (i + 0.5f))
                val r = (radius - edgeWidth - px * i).coerceAtLeast(2f)
                canvas.drawRoundRect(rect, r, r, paint)
            }
        }
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** The faint backing panel behind a group of buttons, with a beveled frame. */
private class PanelDrawable(
    private val density: Float,
    private val radiusDp: Float,
    private val fill: Int,
    private val edgeHi: Int,
    private val edgeLo: Int,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var edgeShader: Shader? = null

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.isEmpty) return
        edgeShader = LinearGradient(
            bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(),
            edgeHi, edgeLo, Shader.TileMode.CLAMP,
        )
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val radius = radiusDp * density
        val edgeWidth = 2f * density
        paint.style = Paint.Style.FILL
        paint.shader = null
        paint.color = fill
        rect.set(bounds)
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.shader = edgeShader
        paint.strokeWidth = edgeWidth
        rect.set(bounds.left + edgeWidth / 2f, bounds.top + edgeWidth / 2f, bounds.right - edgeWidth / 2f, bounds.bottom - edgeWidth / 2f)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
