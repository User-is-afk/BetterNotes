package me.myraclez.betternotes.core.storage

import me.myraclez.betternotes.core.model.FolderList
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.PageContent
import me.myraclez.betternotes.core.model.PageId
import me.myraclez.betternotes.core.model.ProtoCodec
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/**
 * Notebook packages on disk. Blocking calls: use only from an IO dispatcher (see [NotebookRepository]).
 *
 * ```
 * <root>/folders.pb                               library folders (decision 0010)
 * <root>/notebooks/<notebook id>/notebook.pb      NotebookMeta
 * <root>/notebooks/<notebook id>/pages/<page id>.log   page log
 * <root>/notebooks/<notebook id>/assets/<sha-256>.<ext>   unchanged originals of inserted pictures
 * <root>/notebooks/<notebook id>/thumbs/<page id>_<key>.png   page pictures (cache, see [pageStamp])
 * ```
 */
class NotebookStore(root: File) {
    val notebooksDir = File(root, "notebooks")
    private val foldersFile = AtomicFile(File(root, FOLDERS_FILE))

    /** Library folders. A missing or damaged file means no folders; notebooks then show at the top level. */
    fun readFolders(): FolderList {
        val bytes = try {
            foldersFile.readBytes()
        } catch (_: IOException) {
            null
        } ?: return FolderList()
        return try {
            ProtoCodec.decodeFolderList(bytes)
        } catch (_: IllegalArgumentException) {
            FolderList()
        }
    }

    fun writeFolders(folders: FolderList) {
        foldersFile.writeBytes(ProtoCodec.encode(folders))
    }

    fun packageDir(id: NotebookId) = File(notebooksDir, id.value)

    private fun metaFile(id: NotebookId) = AtomicFile(File(packageDir(id), META_FILE))

    fun pageLog(id: NotebookId, pageId: PageId) = PageLogFile(File(File(packageDir(id), PAGES_DIR), pageId.value + LOG_SUFFIX))

    /** Every readable notebook. A package with a damaged meta file is skipped, never deleted. */
    fun readAll(): List<NotebookMeta> {
        val dirs = notebooksDir.listFiles { file -> file.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir -> readMeta(NotebookId(dir.name)) }
    }

    fun readMeta(id: NotebookId): NotebookMeta? {
        val bytes = try {
            metaFile(id).readBytes()
        } catch (_: IOException) {
            null
        } ?: return null
        return try {
            ProtoCodec.decodeNotebookMeta(bytes)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun writeMeta(meta: NotebookMeta) {
        metaFile(meta.notebookId).writeBytes(ProtoCodec.encode(meta))
    }

    /**
     * Changes whenever `notebook.pb` is rewritten (every write renames a new file into place), so the library
     * index can tell a current row from a stale one without opening the file (decision 0011). Null: no file.
     */
    fun metaStamp(id: NotebookId): String? = metaStampIn(packageDir(id))

    /** [metaStamp] of every package that has a meta file, by notebook id. Looks at file sizes and times only. */
    fun metaStamps(): Map<String, String> {
        val dirs = notebooksDir.listFiles { file -> file.isDirectory } ?: return emptyMap()
        return dirs.mapNotNull { dir -> metaStampIn(dir)?.let { dir.name to it } }.toMap()
    }

    /** Like [AtomicFile.readBytes], a lone temp file (crash between delete and rename) stands in for the file. */
    private fun metaStampIn(dir: File): String? = stampOf(File(dir, META_FILE)) ?: stampOf(File(dir, META_FILE + ".tmp"))

    private fun stampOf(file: File): String? {
        val modified = file.lastModified()
        // lastModified is 0 for a missing file; checking it first saves a second system call per package.
        if (modified == 0L && !file.isFile) return null
        return "${file.length()}-$modified"
    }

    fun readPage(id: NotebookId, pageId: PageId): PageContent = PageContent.replay(pageLog(id, pageId).readAll())

    fun deletePage(id: NotebookId, pageId: PageId) {
        pageLog(id, pageId).file.delete()
        deleteThumbnails(id, pageId)
    }

    fun deletePackage(id: NotebookId) {
        val dir = packageDir(id)
        if (dir.exists() && !dir.deleteRecursively()) throw IOException("Could not delete ${dir.path}")
    }


    // --- Assets: unchanged originals of inserted pictures (decision 0008) --------------------------------

    fun assetsDir(id: NotebookId) = File(packageDir(id), ASSETS_DIR)

    private fun pdfTextDir(id: NotebookId) = File(packageDir(id), "pdf-text-v${PdfTextKey.CACHE_VERSION}")

    private fun pdfTextFile(id: NotebookId, key: PdfTextKey) = File(File(pdfTextDir(id), key.asset), "${key.pageIndex}.txt")

    internal fun readPdfText(id: NotebookId, key: PdfTextKey): String? =
        pdfTextFile(id, key).takeIf { it.isFile }?.readText()

    internal fun writePdfText(id: NotebookId, key: PdfTextKey, text: String) {
        AtomicFile(pdfTextFile(id, key)).writeBytes(text.toByteArray())
    }

    internal fun copyPdfText(from: NotebookId, to: NotebookId) {
        val source = pdfTextDir(from)
        if (source.isDirectory) {
            // A missing cache can be rebuilt after duplication, so copy only complete sidecars.
            source.walkTopDown().filter { it.isFile && it.extension == "txt" }.forEach { cached ->
                try {
                    val target = File(pdfTextDir(to), cached.relativeTo(source).path)
                    AtomicFile(target).write { output -> cached.inputStream().use { it.copyTo(output) } }
                } catch (_: IOException) {
                    // The worker can extract this page from the copied PDF.
                }
            }
        }
    }

    fun assetFile(id: NotebookId, name: String): File {
        require(ASSET_NAME.matches(name)) { "Not an asset name: $name" }
        return File(assetsDir(id), name)
    }

    /**
     * Copies `input` byte for byte into `assets/`, named by its SHA-256 so the same picture is stored once.
     * Written to a temp file and renamed when complete. Returns the asset name.
     */
    fun importAsset(id: NotebookId, input: InputStream, extension: String): String {
        require(EXTENSION.matches(extension)) { "Not a file extension: $extension" }
        val dir = assetsDir(id)
        dir.mkdirs()
        val temp = File.createTempFile("import", ".tmp", dir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileOutputStream(temp).use { out ->
                val buffer = ByteArray(COPY_BUFFER)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                    out.write(buffer, 0, read)
                }
                out.fd.sync()
            }
            val name = digest.digest().joinToString("") { "%02x".format(it) } + "." + extension
            val target = File(dir, name)
            if (target.exists()) {
                temp.delete()
            } else if (!temp.renameTo(target)) {
                throw IOException("Could not store asset $name")
            }
            return name
        } catch (e: IOException) {
            temp.delete()
            throw e
        }
    }

    /** Used when a notebook is duplicated: page records of the copy point to the same asset names. */
    fun copyAssets(from: NotebookId, to: NotebookId) {
        val source = assetsDir(from)
        if (source.isDirectory) source.copyRecursively(assetsDir(to), overwrite = true)
    }
    // --- Thumbnails: a cache. Losing or corrupting one only means it is rendered again. -------------------

    fun thumbsDir(id: NotebookId) = File(packageDir(id), THUMBS_DIR)

    /** Changes whenever the page log changes (append, compaction, deletion), so it can key cached pictures. */
    fun pageStamp(id: NotebookId, pageId: PageId): String {
        val file = pageLog(id, pageId).file
        return if (file.exists()) "${file.length()}-${file.lastModified()}" else "0"
    }

    fun readThumbnail(id: NotebookId, pageId: PageId, key: String): ByteArray? =
        File(thumbsDir(id), thumbnailName(pageId, key)).takeIf { it.isFile }?.readBytes()

    /** Saves a picture and removes older ones of the same page. */
    fun writeThumbnail(id: NotebookId, pageId: PageId, key: String, bytes: ByteArray) {
        val name = thumbnailName(pageId, key)
        AtomicFile(File(thumbsDir(id), name)).writeBytes(bytes)
        deleteThumbnails(id, pageId, keep = name)
    }

    fun deleteThumbnails(id: NotebookId, pageId: PageId, keep: String? = null) {
        val prefix = pageId.value + THUMB_SEPARATOR
        thumbsDir(id).listFiles { file -> file.name.startsWith(prefix) && file.name != keep }?.forEach { it.delete() }
    }

    private fun thumbnailName(pageId: PageId, key: String): String {
        require(key.all { it.isLetterOrDigit() || it == '-' }) { "Thumbnail key must be a plain file name part: $key" }
        return pageId.value + THUMB_SEPARATOR + key + THUMB_SUFFIX
    }

    companion object {
        const val META_FILE = "notebook.pb"
        const val FOLDERS_FILE = "folders.pb"
        const val PAGES_DIR = "pages"
        const val LOG_SUFFIX = ".log"
        const val THUMBS_DIR = "thumbs"
        const val ASSETS_DIR = "assets"
        private const val COPY_BUFFER = 64 * 1024
        private val EXTENSION = Regex("[a-z0-9]{1,5}")
        private val ASSET_NAME = Regex("""[0-9a-f]{64}\.[a-z0-9]{1,5}""")
        private const val THUMB_SEPARATOR = "_"
        private const val THUMB_SUFFIX = ".png"
    }
}
