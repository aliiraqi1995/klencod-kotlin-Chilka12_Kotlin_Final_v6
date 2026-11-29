package com.chilka12.game

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var state = GameState()
    private val aiHandler = Handler(Looper.getMainLooper())
    private var boardView: ChilkaBoardView? = null
    private var p1CounterText: TextView? = null
    private var p2CounterText: TextView? = null
    private var endBannerText: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showMainMenu()
    }

    private fun showMainMenu() {
        aiHandler.removeCallbacksAndMessages(null)
        boardView = null
        p1CounterText = null
        p2CounterText = null
        endBannerText = null

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F2ECE1"))
            setPadding(44, 32, 44, 32)
        }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_chilka_logo)
            layoutParams = LinearLayout.LayoutParams(190, 190)
        }

        val title = TextView(this).apply {
            text = "الچلكة"
            textSize = 32f
            setTextColor(Color.parseColor("#1D1917"))
            setPadding(0, 14, 0, 2)
        }

        val subtitle = TextView(this).apply {
            text = "الچلكة أم ١٢ — ثلاث مربعات متداخلة"
            textSize = 14f
            setTextColor(Color.parseColor("#57493E"))
            setPadding(0, 0, 0, 24)
        }

        fun makeMenuButton(label: String, bgHex: String, textHex: String, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                textSize = 16f
                setBackgroundColor(Color.parseColor(bgHex))
                setTextColor(Color.parseColor(textHex))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 10 }
                setOnClickListener { onClick() }
            }
        }

        val startBtn = makeMenuButton("ابدأ اللعب", "#4E2B14", "#FFFFFF") {
            startGame(state.aiEnabled)
        }
        val settingsBtn = makeMenuButton("الإعدادات", "#FFFFFF", "#1D1917") {
            showSettingsDialog()
        }
        val howToBtn = makeMenuButton("كيفية اللعب", "#FFFFFF", "#1D1917") {
            AlertDialog.Builder(this)
                .setTitle("كيفية اللعب")
                .setMessage(
                    "• إنزال 12 قطعة ثم التحريك إلى نقطة متصلة.\n" +
                        "• عند تكوين صف يُزال من يد الخصم أولاً (ولو بقيت قطعة واحدة)، ومن الرقعة إذا فرغت يده.\n" +
                        "• إذا انحصر لاعب تسقط محاولته ويذهب الدور للخصم، وتنتهي اللعبة بحصر كل اللعب."
                )
                .setPositiveButton("حسناً", null)
                .show()
        }
        val aboutBtn = makeMenuButton("حول المطور", "#FFFFFF", "#1D1917") {
            AlertDialog.Builder(this)
                .setTitle("حول المطور")
                .setMessage("لعبة الچلكة 12 — أندرويد وكوتلن.")
                .setPositiveButton("حسناً", null)
                .show()
        }
        val exitBtn = makeMenuButton("خروج", "#4E2B14", "#FFFFFF") {
            finishAffinity()
        }

        root.addView(logo)
        root.addView(title)
        root.addView(subtitle)
        root.addView(startBtn)
        root.addView(settingsBtn)
        root.addView(howToBtn)
        root.addView(aboutBtn)
        root.addView(exitBtn)

        setContentView(root)
    }

    private fun showSettingsDialog() {
        val modeText = if (state.aiEnabled) "ضد الجهاز" else "لاعبان"
        val soundText = if (SoundEffects.enabled) "مفعل" else "مغلق"
        AlertDialog.Builder(this)
            .setTitle("الإعدادات")
            .setMessage("النمط: $modeText\nالصوت: $soundText")
            .setPositiveButton("تبديل النمط (${if (state.aiEnabled) "لاعبان" else "ضد الجهاز"})") { _, _ ->
                state = state.copy(aiEnabled = !state.aiEnabled)
                showSettingsDialog()
            }
            .setNeutralButton("تبديل الصوت") { _, _ ->
                SoundEffects.enabled = !SoundEffects.enabled
                showSettingsDialog()
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun startGame(aiEnabled: Boolean) {
        aiHandler.removeCallbacksAndMessages(null)
        state = GameState(aiEnabled = aiEnabled)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#F2ECE1"))
            setPadding(12, 14, 12, 12)
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val restartBtn = Button(this).apply {
            text = "إعادة"
            setBackgroundColor(Color.parseColor("#D97706"))
            setTextColor(Color.parseColor("#FFFFFF"))
            setOnClickListener { startGame(state.aiEnabled) }
        }

        val menuBtn = Button(this).apply {
            text = "القائمة"
            setBackgroundColor(Color.parseColor("#4E2B14"))
            setTextColor(Color.parseColor("#FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = 8 }
            setOnClickListener { showMainMenu() }
        }

        topRow.addView(restartBtn)
        topRow.addView(menuBtn)

        val countersCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#FAF5EC"))
            setPadding(14, 8, 14, 8)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 8; bottomMargin = 8 }
        }

        p1CounterText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#4A2511"))
        }

        p2CounterText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#334155"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 2 }
        }

        countersCard.addView(p1CounterText)
        countersCard.addView(p2CounterText)

        endBannerText = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#7C2D12"))
            setPadding(0, 2, 0, 4)
        }

        val boardWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val bv = ChilkaBoardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            onPointSelected = { idx ->
                if (!(state.aiEnabled && state.currentPlayer == Player.TWO)) {
                    applyState(Chilka12Engine.tapPoint(state, idx))
                }
            }
        }
        boardView = bv
        boardWrapper.addView(bv)

        root.addView(topRow)
        root.addView(countersCard)
        root.addView(endBannerText)
        root.addView(boardWrapper)

        setContentView(root)
        applyState(state)
    }

    private fun applyState(newState: GameState) {
        when (newState.soundEvent) {
            SoundEvent.PLACE -> SoundEffects.playPlace()
            SoundEvent.CAPTURE -> SoundEffects.playCapture()
            SoundEvent.NONE -> Unit
        }

        state = newState.copy(soundEvent = SoundEvent.NONE)
        boardView?.renderState(state)

        val p1Hand = state.unplacedPieces[Player.ONE] ?: 0
        val p1Board = Chilka12Engine.countPieces(state.board, Player.ONE)
        val p2Hand = state.unplacedPieces[Player.TWO] ?: 0
        val p2Board = Chilka12Engine.countPieces(state.board, Player.TWO)

        val m1 = if (state.currentPlayer == Player.ONE) "▶ " else ""
        val m2 = if (state.currentPlayer == Player.TWO) "▶ " else ""

        p1CounterText?.text = "${m1}في اليد : $p1Hand          في الأرض : $p1Board"
        p2CounterText?.text = "${m2}في اليد : $p2Hand          في الأرض : $p2Board"
        endBannerText?.text = if (state.phase == GamePhase.GAME_OVER) state.statusMessage else ""

        if (state.aiEnabled && state.phase != GamePhase.GAME_OVER && state.currentPlayer == Player.TWO) {
            aiHandler.postDelayed({
                val moveIdx = Chilka12Engine.computeAiMove(state)
                if (moveIdx != null && state.aiEnabled && state.currentPlayer == Player.TWO) {
                    applyState(Chilka12Engine.tapPoint(state, moveIdx))
                }
            }, 120L)
        }
    }

    override fun onDestroy() {
        aiHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
