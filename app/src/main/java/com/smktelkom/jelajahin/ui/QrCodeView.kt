package com.smktelkom.jelajahin.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * High-contrast deterministic QR pass renderer matching the Figma E-Ticket design
 * (dark navy modules + crisp 3-corner finder patterns + central Jelajahin blue/gold emblem).
 */
class QrCodeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var codeSeed: String = "#JLH-2026-9812"
    private val gridSize = 21
    private val matrix = Array(gridSize) { BooleanArray(gridSize) }

    private val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#131B2E")
        style = Paint.Style.FILL
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val centerBluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#002779")
        style = Paint.Style.FILL
    }
    private val centerGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FEB700")
        style = Paint.Style.FILL
    }

    init {
        generateMatrix()
    }

    fun setQrCode(code: String) {
        if (code != codeSeed) {
            codeSeed = code
            generateMatrix()
            invalidate()
        }
    }

    private fun generateMatrix() {
        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                matrix[r][c] = false
            }
        }
        // 3 standard QR finder patterns (7x7)
        placeFinder(0, 0)
        placeFinder(0, gridSize - 7)
        placeFinder(gridSize - 7, 0)

        // Timing patterns
        for (i in 8 until gridSize - 8) {
            matrix[6][i] = (i % 2 == 0)
            matrix[i][6] = (i % 2 == 0)
        }

        // Deterministic hash pattern for remaining data cells
        var hash = 2166136261L
        for (ch in codeSeed) {
            hash = (hash xor ch.code.toLong()) * 16777619L
        }
        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                if (isReserved(r, c)) continue
                hash = (hash xor ((r * 31 + c * 17).toLong())) * 16777619L
                matrix[r][c] = ((hash ushr 12) and 1L) == 1L
            }
        }
    }

    private fun placeFinder(top: Int, left: Int) {
        for (r in 0 until 7) {
            for (c in 0 until 7) {
                val isBorder = r == 0 || r == 6 || c == 0 || c == 6
                val isInner = r in 2..4 && c in 2..4
                matrix[top + r][left + c] = isBorder || isInner
            }
        }
    }

    private fun isReserved(r: Int, c: Int): Boolean {
        val topLeft = r <= 7 && c <= 7
        val topRight = r <= 7 && c >= gridSize - 8
        val bottomLeft = r >= gridSize - 8 && c <= 7
        val timing = r == 6 || c == 6
        val centerLogo = r in 8..12 && c in 8..12
        return topLeft || topRight || bottomLeft || timing || centerLogo
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width - paddingLeft - paddingRight, height - paddingTop - paddingBottom).toFloat()
        if (size <= 0f) return
        val startX = paddingLeft + (width - paddingLeft - paddingRight - size) / 2f
        val startY = paddingTop + (height - paddingTop - paddingBottom - size) / 2f

        canvas.drawRoundRect(
            RectF(startX, startY, startX + size, startY + size),
            16f, 16f, bgPaint
        )

        val inset = size * 0.06f
        val cell = (size - inset * 2) / gridSize

        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                if (!matrix[r][c]) continue
                val left = startX + inset + c * cell
                val top = startY + inset + r * cell
                canvas.drawRoundRect(
                    RectF(left + 0.5f, top + 0.5f, left + cell - 0.5f, top + cell - 0.5f),
                    cell * 0.18f, cell * 0.18f, darkPaint
                )
            }
        }

        // Center Jelajahin Blue Square + Gold Circle badge matching Figma 111:150
        val centerSize = cell * 4.4f
        val cx = startX + size / 2f
        val cy = startY + size / 2f
        val badgeRect = RectF(cx - centerSize / 2f, cy - centerSize / 2f, cx + centerSize / 2f, cy + centerSize / 2f)
        canvas.drawRoundRect(badgeRect, cell * 0.8f, cell * 0.8f, centerBluePaint)
        canvas.drawCircle(cx, cy, centerSize * 0.28f, centerGoldPaint)
    }
}
