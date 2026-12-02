package com.example.paceia.data

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

/** Ejecuta trabajo bloqueante (BD, red, PDF) fuera del hilo principal y devuelve el resultado en el principal. */
object Bg {
    private val executor = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())

    fun <T> run(work: () -> T, done: (Result<T>) -> Unit) {
        executor.execute {
            val r = runCatching(work)
            main.post { done(r) }
        }
    }

    fun fire(work: () -> Unit) {
        executor.execute { runCatching(work) }
    }
}
