package me.myraclez.betternotes

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** A PDF handed to BetterNotes by another app: "Open with" (VIEW) or "Share" (SEND), M2-T7. */
internal object IncomingPdf {
    /**
     * The file in [intent], or null. Only content URIs: a file URI could point into our own private storage, and
     * reading other apps' files by path needs a permission we do not ask for. An intent replayed from Recents was
     * handled already, so it is ignored.
     */
    fun uriFrom(intent: Intent?): Uri? {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        val uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        return uri?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
    }
}
