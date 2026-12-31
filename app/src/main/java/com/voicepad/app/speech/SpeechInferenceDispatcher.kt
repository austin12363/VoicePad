package com.voicepad.app.speech

import java.util.concurrent.Executors
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher

/**
 * Dedicated single-threaded native inference dispatcher shared across Whisper ASR
 * and Stage 2 llama.cpp cleanup so chunks never execute concurrently and spike RAM.
 */
object SpeechInferenceDispatcher {
    val dispatcher: ExecutorCoroutineDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "voicepad-inference").apply {
            isDaemon = true
        }
    }.asCoroutineDispatcher()
}
