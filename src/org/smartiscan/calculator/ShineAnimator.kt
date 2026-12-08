package org.smartiscan.calculator

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ValueAnimator

/**
 * The "copied" shine (A11 ShineValueAnimator): every digit dims to [MIN_ALPHA] in 100 ms and comes back in
 * 300 ms, digit i starting (i + 2) x 30 ms after the start. A11 wired it to the input row, which
 * never showed it; here it runs on the result row, which is what it was made for.
 */
class ShineAnimator(private val onUpdate: (Map<Int, Float>) -> Unit) {
    private val alphas = HashMap<Int, Float>()
    private val sets = ArrayList<AnimatorSet>()
    var running = false
        private set

    fun start(size: Int) {
        cancel()
        if (size <= 0) return
        running = true
        for (i in 0 until size) {
            val out = animator(i, MAX_ALPHA, MIN_ALPHA, DIM_OUT_MS, (i + 2) * UNIT_DELAY_MS)
            val back = animator(i, MIN_ALPHA, MAX_ALPHA, DIM_IN_MS, 0)
            val set = AnimatorSet()
            set.playSequentially(out, back)
            if (i == size - 1) {
                set.addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        finish()
                    }
                })
            }
            sets.add(set)
            set.start()
        }
    }

    fun cancel() {
        val old = ArrayList(sets)
        sets.clear()
        for (s in old) s.cancel()
        if (alphas.isNotEmpty() || running) finish()
    }

    private fun finish() {
        running = false
        alphas.clear()
        onUpdate(emptyMap())
    }

    private fun animator(i: Int, from: Float, to: Float, duration: Long, delay: Int): ValueAnimator =
        ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            startDelay = delay.toLong()
            addUpdateListener {
                if (running) {
                    alphas[i] = it.animatedValue as Float
                    onUpdate(HashMap(alphas))
                }
            }
        }

    companion object {
        const val MIN_ALPHA = 0.1f
        const val MAX_ALPHA = 1.0f
        const val UNIT_DELAY_MS = 30
        const val DIM_OUT_MS = 100L
        const val DIM_IN_MS = 300L
    }
}
