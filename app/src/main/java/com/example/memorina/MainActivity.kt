package com.example.memorina

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val cardViews = ArrayList<ImageView>()
    private var firstCard: ImageView? = null
    private var turnInProgress = false
    private var remainingPairs = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val layout = findViewById<LinearLayout>(R.id.main)
        val gap = (6 * resources.displayMetrics.density).toInt()

        // Восемь разных картинок, каждая встречается ровно два раза.
        val pictures = listOf(
            R.drawable.card_apple, R.drawable.card_sun,
            R.drawable.card_heart, R.drawable.card_star,
            R.drawable.card_moon, R.drawable.card_flower,
            R.drawable.card_fish, R.drawable.card_diamond
        )
        val cards = (pictures + pictures).shuffled()
        remainingPairs = pictures.size

        val rows = Array(4) {
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
        }

        for (i in cards.indices) {
            val card = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
                ).apply { setMargins(gap, gap, gap, gap) }
                setPadding(gap, gap, gap, gap)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setBackgroundResource(R.drawable.card_back)
                // В теге хранится ресурс лицевой стороны этой карты.
                tag = cards[i]
                contentDescription = getString(R.string.closed_card, i + 1)
                cameraDistance = 8000 * resources.displayMetrics.density
                setOnClickListener(colorListener)
            }
            cardViews.add(card)
            rows[i / 4].addView(card)
        }
        for (row in rows) layout.addView(row)

        ViewCompat.setOnApplyWindowInsetsListener(layout) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left + gap, bars.top + gap,
                bars.right + gap, bars.bottom + gap)
            insets
        }
        ViewCompat.requestApplyInsets(layout)
    }

    // Поворот на 90 градусов, смена картинки, завершение переворота.
    private suspend fun flipCard(card: ImageView, picture: Int) {
        card.animate().rotationY(90f).setDuration(150).start()
        delay(170)
        if (picture == R.drawable.card_back) {
            card.setImageDrawable(null)
            card.setBackgroundResource(R.drawable.card_back)
        } else {
            card.setBackgroundResource(R.drawable.card_frame)
            card.setImageResource(picture)
        }
        card.rotationY = -90f
        card.animate().rotationY(0f).setDuration(150).start()
        delay(170)
    }

    private val colorListener = View.OnClickListener { view ->
        val card = view as ImageView
        if (!turnInProgress && card !== firstCard) {
            turnInProgress = true
            scope.launch {
                playTurn(card)
                turnInProgress = false
            }
        }
    }

    private suspend fun playTurn(card: ImageView) {
        val picture = card.tag as Int
        flipCard(card, picture)
        card.contentDescription = getString(R.string.open_card, cardViews.indexOf(card) + 1)

        val first = firstCard
        if (first == null) {
            firstCard = card
            return
        }

        if (first.tag == card.tag) {
            // Небольшая пауза, чтобы игрок успел увидеть одинаковые картинки.
            delay(350)
            first.visibility = View.INVISIBLE
            card.visibility = View.INVISIBLE
            remainingPairs--
        } else {
            delay(1000)
            coroutineScope {
                launch { closeCard(first) }
                closeCard(card)
            }
        }
        firstCard = null

        if (remainingPairs == 0) {
            AlertDialog.Builder(this)
                .setTitle(R.string.win_title)
                .setMessage(R.string.win_message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private suspend fun closeCard(card: ImageView) {
        flipCard(card, R.drawable.card_back)
        card.contentDescription = getString(R.string.closed_card, cardViews.indexOf(card) + 1)
    }

    override fun onDestroy() {
        scope.cancel()
        for (card in cardViews) card.animate().cancel()
        super.onDestroy()
    }
}