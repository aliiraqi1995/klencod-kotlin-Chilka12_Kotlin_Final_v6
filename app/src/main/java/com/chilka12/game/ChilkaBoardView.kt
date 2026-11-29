package com.chilka12.game

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.hypot
import kotlin.math.min

class ChilkaBoardView(context: Context) : View(context) {

    var onPointSelected: ((Int) -> Unit)? = null

    private var gameState: GameState = GameState()
    private var animatingFrom: Int? = null
    private var animatingTo: Int? = null
    private var animatingPlayer: Player? = null
    private var animProgress: Float = 1f
    private var animator: ValueAnimator? = null

    private val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FAF5EC")
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4A2511")
        style = Paint.Style.STROKE
        strokeWidth = 7f
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D1917")
        style = Paint.Style.STROKE
        strokeWidth = 5.5f
    }

    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D1917")
        style = Paint.Style.FILL
    }

    private val validMoveFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#554A2511")
        style = Paint.Style.FILL
    }

    private val validMoveStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4A2511")
        style = Paint.Style.STROKE
        strokeWidth = 5.5f
    }

    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D97706")
        style = Paint.Style.STROKE
        strokeWidth = 8.5f
    }

    private val p1FillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6D3B1E")
        style = Paint.Style.FILL
    }

    private val p1StrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B1E0E")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }

    private val p2FillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B8C0C8")
        style = Paint.Style.FILL
    }

    private val p2StrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }

    fun renderState(newState: GameState) {
        val prevMove = gameState.lastMove
        val currMove = newState.lastMove
        gameState = newState

        if (currMove != null && currMove != prevMove && currMove.first != null) {
            animatingFrom = currMove.first
            animatingTo = currMove.second
            animatingPlayer = newState.board[currMove.second]
            animator?.cancel()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 110L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    animProgress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else {
            animatingFrom = null
            animatingTo = null
            animatingPlayer = null
            animProgress = 1f
            invalidate()
        }
    }

    private fun boardSide(): Float = min(width.toFloat(), height.toFloat())

    private fun pointCoords(index: Int): Pair<Float, Float> {
        val s = boardSide()
        val offsetX = (width - s) * 0.5f
        val offsetY = (height - s) * 0.5f
        val pad = s * 0.045f
        val span = s - pad * 2f
        val (nx, ny) = Chilka12Engine.points[index]
        return (offsetX + pad + nx * span) to (offsetY + pad + ny * span)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val s = boardSide()
        val left = (width - s) * 0.5f + 4f
        val top = (height - s) * 0.5f + 4f
        val right = (width + s) * 0.5f - 4f
        val bottom = (height + s) * 0.5f - 4f
        val radius = s * 0.045f

        canvas.drawRoundRect(left, top, right, bottom, 24f, 24f, boardPaint)
        canvas.drawRoundRect(left, top, right, bottom, 24f, 24f, borderPaint)

        for (line in Chilka12Engine.lines) {
            for (i in 0 until line.lastIndex) {
                val (x1, y1) = pointCoords(line[i])
                val (x2, y2) = pointCoords(line[i + 1])
                canvas.drawLine(x1, y1, x2, y2, linePaint)
            }
        }

        val selected = gameState.selectedPoint
        val allowedMoves = if (gameState.phase == GamePhase.MOVEMENT && selected != null) {
            Chilka12Engine.validDestinationsFor(gameState.board, selected, gameState.currentPlayer)
        } else {
            emptyList()
        }

        val captureTargets = if (gameState.phase == GamePhase.CAPTURE) {
            Chilka12Engine.capturableTargets(gameState.board, gameState.currentPlayer.opponent())
        } else {
            emptyList()
        }

        for (i in 0 until 24) {
            val (x, y) = pointCoords(i)
            canvas.drawCircle(x, y, radius * 0.34f, nodePaint)

            if (i in allowedMoves) {
                canvas.drawCircle(x, y, radius * 0.70f, validMoveFillPaint)
                canvas.drawCircle(x, y, radius * 0.70f, validMoveStrokePaint)
            }

            if (i == selected || i in captureTargets) {
                canvas.drawCircle(x, y, radius * 1.24f, highlightPaint)
            }

            val isAnimatedDestination = (animProgress < 1f && i == animatingTo)
            val occupant = gameState.board[i]
            if (occupant != null && !isAnimatedDestination) {
                val fill = if (occupant == Player.ONE) p1FillPaint else p2FillPaint
                val stroke = if (occupant == Player.ONE) p1StrokePaint else p2StrokePaint
                canvas.drawCircle(x, y, radius, fill)
                canvas.drawCircle(x, y, radius, stroke)
            }
        }

        val fromIdx = animatingFrom
        val toIdx = animatingTo
        val movingPlayer = animatingPlayer
        if (animProgress < 1f && fromIdx != null && toIdx != null && movingPlayer != null) {
            val (fx, fy) = pointCoords(fromIdx)
            val (tx, ty) = pointCoords(toIdx)
            val cx = fx + (tx - fx) * animProgress
            val cy = fy + (ty - fy) * animProgress
            val fill = if (movingPlayer == Player.ONE) p1FillPaint else p2FillPaint
            val stroke = if (movingPlayer == Player.ONE) p1StrokePaint else p2StrokePaint
            canvas.drawCircle(cx, cy, radius * 1.05f, fill)
            canvas.drawCircle(cx, cy, radius * 1.05f, stroke)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val touchRadius = boardSide() * 0.075f
            for (i in 0 until 24) {
                val (px, py) = pointCoords(i)
                if (hypot(event.x - px, event.y - py) <= touchRadius) {
                    onPointSelected?.invoke(i)
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }
}
