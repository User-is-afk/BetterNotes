package me.myraclez.betternotes.core.storage

import android.content.Context
import android.database.SQLException
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import me.myraclez.betternotes.core.model.NotebookId
import me.myraclez.betternotes.core.model.NotebookMeta
import me.myraclez.betternotes.core.model.ProtoCodec

/** The library index (decision 0011) and the search index (decision 0014) in one SQLite database via Room. */
class RoomLibraryIndex internal constructor(private val database: LibraryIndexDatabase) : LibraryIndex, SearchIndex {
    /** Cheap: Room opens the file on the first query, which runs on the repository's IO dispatcher. */
    constructor(context: Context) : this(
        Room.databaseBuilder(context.applicationContext, LibraryIndexDatabase::class.java, DATABASE_NAME)
            // The index is rebuilt from the files, so a schema change simply starts empty.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build(),
    )

    private val dao get() = database.notebooks()
    private val searchDao get() = database.search()

    override fun readAll(): List<NotebookMeta>? = guarded(null) {
        dao.metas().mapNotNull { bytes ->
            try {
                ProtoCodec.decodeNotebookMeta(bytes)
            } catch (_: IllegalArgumentException) {
                null // Left out here; the stamp check finds the missing row and reads the file again.
            }
        }
    }

    override fun stamps(): Map<String, String> = guarded(emptyMap()) { dao.stamps().associate { it.id to it.stamp } }

    override fun put(meta: NotebookMeta, stamp: String) = guarded(Unit) { dao.put(NotebookRow.of(meta, stamp), titleRow(meta)) }

    override fun remove(id: String) = guarded(Unit) { dao.remove(id) }

    override fun replaceAll(entries: List<Pair<NotebookMeta, String>>) = guarded(Unit) {
        dao.replaceAll(entries.map { (meta, stamp) -> NotebookRow.of(meta, stamp) }, entries.map { titleRow(it.first) })
    }

    private fun titleRow(meta: NotebookMeta) = SearchRow(notebookId = meta.id, pageId = "", source = SearchSource.TITLE.code, text = SearchText.prepare(meta.title))

    override fun putPageTexts(notebookId: String, pages: List<PageText>) = guarded(Unit) {
        searchDao.putPages(
            pages.map { it.pageId },
            pages.filter { it.text.isNotBlank() }.map { SearchRow(notebookId = notebookId, pageId = it.pageId, source = SearchSource.TEXT.code, text = it.text) },
            pages.map { SearchPageRow(it.pageId, notebookId, it.stamp) },
        )
    }

    override fun putPdfPageTexts(notebookId: String, pages: List<PageText>) = guarded(Unit) {
        searchDao.putPdfPages(
            pages.filter { it.text.isNotBlank() }.map { SearchRow(notebookId = notebookId, pageId = it.pageId, source = SearchSource.PDF.code, text = it.text) },
            pages.map { SearchPdfPageRow(it.pageId, notebookId, it.stamp) },
        )
    }

    override fun removePdfPages(pageIds: Collection<String>) = guarded(Unit) { searchDao.removePdfPages(pageIds.toList()) }

    override fun removePages(pageIds: Collection<String>) = guarded(Unit) { searchDao.removePages(pageIds.toList()) }

    override fun pageStamps(): Map<String, String> = guarded(emptyMap()) { searchDao.pages().associate { it.pageId to it.stamp } }

    override fun pdfPageStamps(): Map<String, String> = guarded(emptyMap()) { searchDao.pdfPages().associate { it.pageId to it.stamp } }

    override fun pageNotebooks(): Map<String, String> = guarded(emptyMap()) {
        searchDao.pageOwners().associate { it.pageId to it.notebookId }
    }

    override fun search(query: String, limit: Int): List<SearchHit>? {
        val match = SearchText.matchExpression(query) ?: return emptyList()
        return guarded(null) {
            searchDao.search(match, SearchHit.HIT_START.toString(), SearchHit.HIT_END.toString(), limit).mapNotNull(SearchHitRow::asHit)
        }
    }

    override fun observeNotebookSearch(id: NotebookId, query: String): Flow<List<SearchHit>> {
        val match = SearchText.matchExpression(query) ?: return flowOf(emptyList())
        return searchDao.observeNotebookSearch(id.value, match, SearchHit.HIT_START.toString(), SearchHit.HIT_END.toString())
            .map { rows -> rows.mapNotNull(SearchHitRow::asHit) }
            .catch { failure ->
                when (failure) {
                    is SQLException, is IllegalStateException -> emit(emptyList())
                    else -> throw failure
                }
            }
    }

    fun close() = database.close()

    internal fun database() = database

    /** The index is a cache: a database error must never stop the library from working. */
    private inline fun <T> guarded(fallback: T, block: () -> T): T = try {
        block()
    } catch (_: SQLException) {
        fallback
    } catch (_: IllegalStateException) {
        // Room reports a database it cannot open or migrate this way.
        fallback
    }

    companion object {
        const val DATABASE_NAME = "library-index.db"

        internal fun inMemory(context: Context) = RoomLibraryIndex(
            Room.inMemoryDatabaseBuilder(context.applicationContext, LibraryIndexDatabase::class.java)
                .allowMainThreadQueries()
                .build(),
        )
    }
}

// Older versions are dropped and rebuilt from the files (decisions 0011, 0014 and 0016).
@Database(entities = [NotebookRow::class, SearchRow::class, SearchPageRow::class, SearchPdfPageRow::class], version = 3, exportSchema = false)
internal abstract class LibraryIndexDatabase : RoomDatabase() {
    abstract fun notebooks(): NotebookIndexDao

    abstract fun search(): SearchDao
}

/** Searchable columns for later queries (M2), plus the exact `notebook.pb` bytes the library is built from. */
@Entity(tableName = "notebooks")
internal class NotebookRow(
    @PrimaryKey val id: String,
    val title: String,
    @ColumnInfo(name = "folder_id") val folderId: String,
    @ColumnInfo(name = "modified_at_millis") val modifiedAtMillis: Long,
    @ColumnInfo(name = "trashed_at_millis") val trashedAtMillis: Long,
    val favorite: Boolean,
    val stamp: String,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB) val meta: ByteArray,
) {
    companion object {
        fun of(meta: NotebookMeta, stamp: String) = NotebookRow(
            id = meta.id,
            title = meta.title,
            folderId = meta.folderId,
            modifiedAtMillis = meta.modifiedAtMillis,
            trashedAtMillis = meta.trashedAtMillis,
            favorite = meta.favorite,
            stamp = stamp,
            meta = ProtoCodec.encode(meta),
        )
    }
}

internal class StampRow(val id: String, val stamp: String)

@Dao
internal abstract class NotebookIndexDao {
    @Query("SELECT meta FROM notebooks")
    abstract fun metas(): List<ByteArray>

    @Query("SELECT id, stamp FROM notebooks")
    abstract fun stamps(): List<StampRow>

    @Upsert
    abstract fun upsert(row: NotebookRow)

    @Query("DELETE FROM notebooks WHERE id = :id")
    abstract fun delete(id: String)

    @Query("DELETE FROM notebooks")
    abstract fun clear()

    @Insert
    abstract fun insertAll(rows: List<NotebookRow>)

    @Insert
    abstract fun insertSearch(rows: List<SearchRow>)

    @Query("DELETE FROM search WHERE notebook_id = :id AND source = 0")
    abstract fun deleteTitle(id: String)

    @Query("DELETE FROM search WHERE source = 0")
    abstract fun clearTitles()

    @Query("DELETE FROM search WHERE notebook_id = :id")
    abstract fun deleteSearch(id: String)

    @Query("DELETE FROM search_pages WHERE notebook_id = :id")
    abstract fun deleteSearchPages(id: String)

    @Query("DELETE FROM search_pdf_pages WHERE notebook_id = :id")
    abstract fun deleteSearchPdfPages(id: String)

    /** The notebook row and its title row change together, so search never shows an old title. */
    @Transaction
    open fun put(row: NotebookRow, title: SearchRow) {
        upsert(row)
        deleteTitle(row.id)
        insertSearch(listOf(title))
    }

    @Transaction
    open fun remove(id: String) {
        delete(id)
        deleteSearch(id)
        deleteSearchPages(id)
        deleteSearchPdfPages(id)
    }

    /** Page text stays: the background check (decision 0014) drops pages that are gone. */
    @Transaction
    open fun replaceAll(rows: List<NotebookRow>, titles: List<SearchRow>) {
        clear()
        insertAll(rows)
        clearTitles()
        insertSearch(titles)
    }
}

/** Full-text rows (decision 0014): only `text` is indexed; the other columns say where it came from. */
@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61, notIndexed = ["notebook_id", "page_id", "source"])
@Entity(tableName = "search")
internal class SearchRow(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "rowid") val rowId: Int = 0,
    @ColumnInfo(name = "notebook_id") val notebookId: String,
    @ColumnInfo(name = "page_id") val pageId: String,
    val source: Int,
    val text: String,
)

/** The page log stamp each page's text was read from, so a changed page is read again. */
@Entity(tableName = "search_pages")
internal class SearchPageRow(
    @PrimaryKey @ColumnInfo(name = "page_id") val pageId: String,
    @ColumnInfo(name = "notebook_id") val notebookId: String,
    val stamp: String,
)

@Entity(tableName = "search_pdf_pages")
internal class SearchPdfPageRow(
    @PrimaryKey @ColumnInfo(name = "page_id") val pageId: String,
    @ColumnInfo(name = "notebook_id") val notebookId: String,
    val stamp: String,
)

internal class SearchPageOwner(val pageId: String, val notebookId: String)

internal class SearchHitRow(val notebookId: String, val pageId: String, val source: Int, val snippet: String) {
    fun asHit(): SearchHit? = SearchSource.of(source)?.let { SearchHit(NotebookId(notebookId), pageId, it, snippet) }
}

@Dao
internal abstract class SearchDao {
    @Insert
    abstract fun insert(rows: List<SearchRow>)

    @Upsert
    abstract fun upsertPages(rows: List<SearchPageRow>)

    @Upsert
    abstract fun upsertPdfPages(rows: List<SearchPdfPageRow>)

    @Query("DELETE FROM search WHERE page_id IN (:pageIds) AND source = 1")
    abstract fun deleteTexts(pageIds: List<String>)

    @Query("DELETE FROM search WHERE page_id IN (:pageIds) AND source = 2")
    abstract fun deletePdfTexts(pageIds: List<String>)

    @Query("DELETE FROM search WHERE page_id IN (:pageIds)")
    abstract fun deleteRows(pageIds: List<String>)

    @Query("DELETE FROM search_pages WHERE page_id IN (:pageIds)")
    abstract fun deletePages(pageIds: List<String>)

    @Query("DELETE FROM search_pdf_pages WHERE page_id IN (:pageIds)")
    abstract fun deletePdfPages(pageIds: List<String>)

    @Query("SELECT * FROM search_pages")
    abstract fun pages(): List<SearchPageRow>

    @Query("SELECT * FROM search_pdf_pages")
    abstract fun pdfPages(): List<SearchPdfPageRow>

    @Query("SELECT page_id FROM search_pdf_pages WHERE page_id IN (:pageIds)")
    abstract fun indexedPdfPageIds(pageIds: List<String>): List<String>

    @Query(
        """SELECT page_id AS pageId, notebook_id AS notebookId FROM search_pages
           UNION SELECT page_id, notebook_id FROM search_pdf_pages""",
    )
    abstract fun pageOwners(): List<SearchPageOwner>

    @Transaction
    open fun putPages(pageIds: List<String>, texts: List<SearchRow>, stamps: List<SearchPageRow>) {
        pageIds.chunked(MAX_VARIABLES).forEach(::deleteTexts)
        insert(texts)
        upsertPages(stamps)
    }

    @Transaction
    open fun putPdfPages(texts: List<SearchRow>, stamps: List<SearchPdfPageRow>) {
        // An FTS delete by unindexed page ID scans the FTS table. Most imports insert rows for the first time.
        for (ids in stamps.map { it.pageId }.chunked(MAX_VARIABLES)) {
            val existing = indexedPdfPageIds(ids)
            if (existing.isNotEmpty()) deletePdfTexts(existing)
        }
        insert(texts)
        upsertPdfPages(stamps)
    }

    @Transaction
    open fun removePdfPages(pageIds: List<String>) {
        pageIds.chunked(MAX_VARIABLES).forEach {
            deletePdfTexts(it)
            deletePdfPages(it)
        }
    }

    @Transaction
    open fun removePages(pageIds: List<String>) {
        pageIds.chunked(MAX_VARIABLES).forEach {
            deleteRows(it)
            deletePages(it)
            deletePdfPages(it)
        }
    }

    // Titles first, then typed text, PDF text and handwriting; within each, recently changed notebooks first.
    @Query(
        """
        SELECT search.notebook_id AS notebookId, search.page_id AS pageId, search.source AS source,
               snippet(search, :hitStart, :hitEnd, '…', -1, 12) AS snippet
        FROM search JOIN notebooks ON notebooks.id = search.notebook_id
        WHERE search MATCH :match AND notebooks.trashed_at_millis = 0
        ORDER BY search.source, notebooks.modified_at_millis DESC
        LIMIT :limit
        """,
    )
    abstract fun search(match: String, hitStart: String, hitEnd: String, limit: Int): List<SearchHitRow>

    @Query(
        """
        SELECT search.notebook_id AS notebookId, search.page_id AS pageId, search.source AS source,
               snippet(search, :hitStart, :hitEnd, '…', -1, 12) AS snippet
        FROM search JOIN notebooks ON notebooks.id = search.notebook_id
        WHERE search MATCH :match AND search.notebook_id = :notebookId AND search.page_id != ''
          AND notebooks.trashed_at_millis = 0
        ORDER BY search.source
        """,
    )
    abstract fun observeNotebookSearch(notebookId: String, match: String, hitStart: String, hitEnd: String): Flow<List<SearchHitRow>>

    private companion object {
        // SQLite's limit on bound values per statement is 999 on older versions.
        const val MAX_VARIABLES = 900
    }
}
