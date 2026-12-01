package me.myraclez.betternotes

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = Application::class)
class IncomingPdfTest {
    private val pdf = Uri.parse("content://com.example.files/document/Analyse.pdf")

    @Test
    fun openWithHandsOverTheFile() {
        assertEquals(pdf, IncomingPdf.uriFrom(Intent(Intent.ACTION_VIEW).setDataAndType(pdf, PDF)))
    }

    @Test
    fun shareHandsOverTheFile() {
        val share = Intent(Intent.ACTION_SEND).setType(PDF).putExtra(Intent.EXTRA_STREAM, pdf)

        assertEquals(pdf, IncomingPdf.uriFrom(share))
    }

    @Test
    fun fileUrisAreRefused() {
        val ownFile = Uri.parse("file:///data/data/me.myraclez.betternotes/files/notebooks/x.pdf")

        assertNull(IncomingPdf.uriFrom(Intent(Intent.ACTION_VIEW).setDataAndType(ownFile, PDF)))
        assertNull(IncomingPdf.uriFrom(Intent(Intent.ACTION_SEND).setType(PDF).putExtra(Intent.EXTRA_STREAM, ownFile)))
    }

    @Test
    fun aLaunchFromRecentsIsNotImportedAgain() {
        val replayed = Intent(Intent.ACTION_VIEW).setDataAndType(pdf, PDF).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        assertNull(IncomingPdf.uriFrom(replayed))
    }

    @Test
    fun aNormalStartHasNoFile() {
        assertNull(IncomingPdf.uriFrom(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)))
        assertNull(IncomingPdf.uriFrom(Intent(Intent.ACTION_SEND).setType(PDF)))
        assertNull(IncomingPdf.uriFrom(null))
    }

    @Test
    fun theManifestOffersBetterNotesForPdfs() {
        assertTrue(opensMainActivity(Intent(Intent.ACTION_VIEW).setDataAndType(pdf, PDF)))
        assertTrue(opensMainActivity(Intent(Intent.ACTION_SEND).setType(PDF).putExtra(Intent.EXTRA_STREAM, pdf)))
    }

    @Test
    fun theManifestDoesNotOfferBetterNotesForOtherFiles() {
        val image = Uri.parse("content://com.example.files/document/photo.png")

        assertTrue(!opensMainActivity(Intent(Intent.ACTION_VIEW).setDataAndType(image, "image/png")))
        assertTrue(!opensMainActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("file:///sdcard/a.pdf"), PDF)))
        assertTrue(!opensMainActivity(Intent(Intent.ACTION_SEND).setType("text/plain")))
    }

    private fun opensMainActivity(intent: Intent): Boolean {
        val context = ApplicationProvider.getApplicationContext<Application>()
        intent.addCategory(Intent.CATEGORY_DEFAULT).setPackage(context.packageName)
        return context.packageManager.queryIntentActivities(intent, 0).any { it.activityInfo.name == MainActivity::class.java.name }
    }

    private companion object {
        const val PDF = "application/pdf"
    }
}
