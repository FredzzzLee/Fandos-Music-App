/*
 * Fando's Music — Google Sign-In Deep-Link Callback Activity & Coordinator
 */

package com.fandos.music.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.fandos.music.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow

object FandoGoogleAuthCoordinator {
    const val ACTION_GOOGLE_AUTH_CALLBACK = "com.fandos.music.action.GOOGLE_AUTH_CALLBACK"

    val redirects =
        MutableSharedFlow<Uri>(
            replay = 1,
            extraBufferCapacity = 1,
        )

    fun emit(uri: Uri) {
        redirects.tryEmit(uri)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun clear() {
        redirects.resetReplayCache()
    }
}

class FandoGoogleAuthCallbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
        finish()
    }

    private fun handleIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        FandoGoogleAuthCoordinator.emit(uri)

        // Bring singleTask MainActivity straight to front with CLEAR_TOP so the Chrome Custom Tab
        // sitting above it is automatically dismissed and the user returns directly into the app!
        val returnIntent =
            Intent(this, MainActivity::class.java).apply {
                action = FandoGoogleAuthCoordinator.ACTION_GOOGLE_AUTH_CALLBACK
                data = uri
                addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NEW_TASK,
                )
            }
        startActivity(returnIntent)
    }
}
