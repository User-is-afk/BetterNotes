package me.myraclez.betternotes.library

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.storage.NotebookRepository
import me.myraclez.betternotes.design.Bn
import me.myraclez.betternotes.design.BnType
import me.myraclez.betternotes.design.MessageDialog
import me.myraclez.betternotes.design.PasswordDialog
import me.myraclez.betternotes.pdf.PdfException
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Importing a PDF from start to end (M2-T5, M2-T6): the system file picker, a short "Importing" note, the password
 * prompt, the import dialog, then the notebook opens. Lives at the app root, so the library (new notebook) and the
 * editor (Add page → Insert PDF pages) share it.
 */
class PdfImportState internal constructor(
    private val importer: PdfImporter,
    private val repository: NotebookRepository,
    private val scope: CoroutineScope,
    private val resolver: ContentResolver,
    private val onDone: (NotebookId, firstPage: Int) -> Unit,
) {
    sealed interface Step {
        data object Idle : Step
        data object Working : Step
        data class Password(val pending: PdfImporter.Pending, val wrongPassword: Boolean) : Step
        data class Choose(val pdf: PdfImporter.Opened, val choices: ImportChoices) : Step
        data class Problem(val reason: PdfException.Reason) : Step
    }

    var step by mutableStateOf<Step>(Step.Idle)
        private set

    private var target: PdfImportTarget = PdfImportTarget.NewNotebook()
    internal var launchPicker: () -> Unit = {}

    /** Opens the system file picker; the rest follows from the picked file. */
    fun start(target: PdfImportTarget) {
        if (step != Step.Idle) return
        this.target = target
        launchPicker()
    }

    /**
     * Imports a PDF another app handed over ("Open with", "Share", M2-T7), skipping the picker. The file is copied at
     * once, while the sender's read grant is still valid. False while another import is running.
     */
    fun openFile(uri: Uri, target: PdfImportTarget): Boolean {
        if (step != Step.Idle) return false
        this.target = target
        onPicked(uri)
        return true
    }

    internal fun onPicked(uri: Uri?) {
        if (uri == null || step != Step.Idle) return
        open {
            importer.open(
                displayName = { displayName(uri) },
                open = { resolver.openInputStream(uri) ?: throw FileNotFoundException("No data for $uri") },
            )
        }
    }

    fun unlock(pending: PdfImporter.Pending, password: String) = open { importer.retry(pending, password) }

    fun cancelPassword(pending: PdfImporter.Pending) {
        step = Step.Idle
        scope.launch { importer.cancel(pending) }
    }

    fun confirm(choose: Step.Choose) {
        val choices = choose.choices
        if (!choices.canConfirm) return
        step = Step.Working
        scope.launch {
            step = try {
                finish(choose.pdf, choices)
            } catch (_: IOException) {
                Step.Problem(PdfException.Reason.FILE) // Disk full or the package vanished.
            }
        }
    }

    private suspend fun finish(pdf: PdfImporter.Opened, choices: ImportChoices): Step {
        val pages = choices.selected.toList()
        if (choices.mode == ImportChoices.Mode.NEW) {
            val notebook = importer.createNotebook(pdf, pages, choices.title, choices.cover, choices.folderId, choices.keepLinks)
            onDone(notebook.notebookId, 0)
            return Step.Idle
        }
        val id = choices.notebookId ?: return Step.Problem(PdfException.Reason.OTHER)
        val at = choices.insertIndex(repository.find(id)?.pages?.size ?: 0)
        val updated = importer.addToNotebook(pdf, pages, id, at, choices.keepLinks) ?: return Step.Problem(PdfException.Reason.OTHER)
        onDone(updated.notebookId, at)
        return Step.Idle
    }

    fun cancelChoose(choose: Step.Choose) {
        step = Step.Idle
        scope.launch { importer.discard(choose.pdf) }
    }

    fun dismissProblem() {
        step = Step.Idle
    }

    private fun open(work: suspend () -> PdfImporter.OpenOutcome) {
        step = Step.Working
        scope.launch {
            step = when (val outcome = work()) {
                is PdfImporter.OpenOutcome.Ready -> Step.Choose(outcome.pdf, choicesFor(outcome.pdf))
                is PdfImporter.OpenOutcome.NeedsPassword -> Step.Password(outcome.pending, outcome.wrongPassword)
                is PdfImporter.OpenOutcome.Failed -> Step.Problem(outcome.reason)
            }
        }
    }

    private fun choicesFor(pdf: PdfImporter.Opened) = ImportChoices(
        pageCount = pdf.pageCount,
        defaultTitle = pdf.title,
        target = target,
        notebooks = repository.notebooks.value.filter { !it.isTrashed }.sortedByDescending { it.lastOpenedAtMillis },
    )

    /** Runs on the importer's background thread. */
    private fun displayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
}

/** The app's import flow; show [PdfImportDialogs] once, above every screen. */
@Composable
fun rememberPdfImport(importer: PdfImporter, repository: NotebookRepository, onDone: (NotebookId, firstPage: Int) -> Unit): PdfImportState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnDone by rememberUpdatedState(onDone)
    val state = remember(importer) {
        PdfImportState(importer, repository, scope, context.contentResolver, onDone = { id, page -> currentOnDone(id, page) })
    }
    // The system picker needs no storage permission; the file is copied while its read grant is valid.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { state.onPicked(it) }
    state.launchPicker = { picker.launch(arrayOf(PDF_MIME_TYPE)) }
    return state
}

@Composable
fun PdfImportDialogs(state: PdfImportState) {
    when (val step = state.step) {
        PdfImportState.Step.Idle -> Unit
        PdfImportState.Step.Working -> ImportingNote()
        is PdfImportState.Step.Password -> PasswordDialog(
            title = "Password needed",
            message = "“${step.pending.title.ifEmpty { "This PDF" }}” is protected. BetterNotes keeps the password only until the app closes.",
            wrongPassword = step.wrongPassword,
            onUnlock = { state.unlock(step.pending, it) },
            onDismiss = { state.cancelPassword(step.pending) },
        )
        is PdfImportState.Step.Choose -> ImportPdfDialog(
            fileName = step.pdf.fileName.ifEmpty { step.pdf.title },
            fileSize = step.pdf.fileSize,
            document = step.pdf.document,
            choices = step.choices,
            onConfirm = { state.confirm(step) },
            onCancel = { state.cancelChoose(step) },
        )
        is PdfImportState.Step.Problem -> MessageDialog(
            title = "Cannot import this PDF",
            message = problemText(step.reason),
            onDismiss = state::dismissProblem,
        )
    }
}

internal fun problemText(reason: PdfException.Reason): String = when (reason) {
    PdfException.Reason.FILE -> "The file could not be read or saved. Try again."
    PdfException.Reason.DAMAGED -> "The file seems to be damaged or is not a PDF."
    PdfException.Reason.UNSUPPORTED -> "The PDF uses a kind of protection BetterNotes cannot open."
    PdfException.Reason.PASSWORD, PdfException.Reason.OTHER -> "Something went wrong while importing the PDF."
}

@Composable
private fun ImportingNote() {
    val colors = Bn.colors
    Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, -96)) {
        Box(Modifier.clip(RoundedCornerShape(17.dp)).background(colors.bgMenu).padding(horizontal = 16.dp, vertical = 9.dp)) {
            Text("Importing PDF…", style = BnType.body, color = colors.text)
        }
    }
}

private const val PDF_MIME_TYPE = "application/pdf"
