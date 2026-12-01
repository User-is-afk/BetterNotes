package me.myraclez.betternotes

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container get() = (application as BetterNotesApplication).container

    /** A PDF from "Open with" or "Share" that the import flow has not taken yet. */
    private val incomingPdf = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After a restore the launch intent was handled already.
        if (savedInstanceState == null) incomingPdf.value = IncomingPdf.uriFrom(intent)
        // Cold start: no saved state and the library not loaded yet. The start animation only plays then, and not
        // when the app was opened for a file: the import dialog is what the user is waiting for.
        val coldStart = savedInstanceState == null && !container.notebooks.loaded.value && incomingPdf.value == null
        // Hold the system splash only until settings are known (a few ms), so the right theme shows first.
        splash.setKeepOnScreenCondition { !container.notebooks.loaded.value && !settingsRead }
        lifecycleScope.launch {
            container.settings.load()
            settingsRead = true
            container.loadLibrary()
            container.checkSearchOnce()
        }
        setContent {
            val pdf by incomingPdf.collectAsState()
            BetterNotesRoot(container, coldStart, BuildConfig.VERSION_NAME, pdf, onIncomingPdfTaken = { incomingPdf.value = null })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        IncomingPdf.uriFrom(intent)?.let { incomingPdf.value = it }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> container.editorInput.touchStarted()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> container.editorInput.touchEnded()
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onPause() {
        container.editorInput.touchEnded()
        super.onPause()
    }

    @Volatile
    private var settingsRead = false
}
