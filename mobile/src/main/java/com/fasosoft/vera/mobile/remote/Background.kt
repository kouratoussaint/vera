package com.fasosoft.vera.mobile.remote

import android.os.Handler
import android.os.Looper

/** Un travail hors du fil principal (réseau, déchiffrement), puis la suite sur le fil principal. */
internal object Background {
    private val main = Handler(Looper.getMainLooper())

    fun <T> run(work: () -> T, done: (T) -> Unit) {
        Thread {
            val result = work()
            main.post { done(result) }
        }.start()
    }

    fun later(delayMs: Long, action: () -> Unit) {
        main.postDelayed(action, delayMs)
    }
}
