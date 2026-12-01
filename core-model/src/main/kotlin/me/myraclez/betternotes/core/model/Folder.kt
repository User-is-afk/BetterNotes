package me.myraclez.betternotes.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber
import java.util.UUID

/** A library folder (decision 0010). Field numbers are part of the file format. */
@Serializable
data class Folder(
    @ProtoNumber(1) val id: String,
    @ProtoNumber(2) val name: String,
    /** "" for the top level. */
    @ProtoNumber(3) val parentId: String = TOP_LEVEL,
    @ProtoNumber(4) val createdAtMillis: Long = 0,
) {
    companion object {
        const val TOP_LEVEL = ""

        fun new(name: String, parentId: String, now: Long) = Folder(UUID.randomUUID().toString(), name, parentId, now)
    }
}

/** The `folders.pb` file. */
@Serializable
data class FolderList(@ProtoNumber(1) val folders: List<Folder> = emptyList())

/**
 * Folder structure for the library. Never hides anything: unknown parents and unknown notebook folders count as
 * the top level, and a parent chain with a loop is cut where it repeats (decision 0010).
 */
class FolderTree(folders: List<Folder>) {
    private val byId = folders.associateBy { it.id }

    /** Parent as shown: the stored parent if it exists and does not lead back to the folder itself. */
    private val parentOf: Map<String, String> = folders.associate { folder -> folder.id to shownParent(folder) }

    private fun shownParent(folder: Folder): String {
        val seen = hashSetOf(folder.id)
        var current = folder.parentId
        while (current != Folder.TOP_LEVEL) {
            val next = byId[current] ?: return Folder.TOP_LEVEL
            if (!seen.add(current)) return Folder.TOP_LEVEL
            current = next.parentId
        }
        return if (byId.containsKey(folder.parentId)) folder.parentId else Folder.TOP_LEVEL
    }

    fun find(id: String): Folder? = byId[id]

    /** The folder a notebook (or folder) with this stored folder id is shown in. */
    fun shownFolder(folderId: String): String = if (byId.containsKey(folderId)) folderId else Folder.TOP_LEVEL

    /** Folders directly inside `parentId`, by name. */
    fun children(parentId: String): List<Folder> =
        byId.values.filter { parentOf[it.id] == parentId }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    /** From the top level down to `folderId`, both included; empty for the top level. */
    fun path(folderId: String): List<Folder> {
        val path = ArrayList<Folder>()
        var current = shownFolder(folderId)
        while (current != Folder.TOP_LEVEL) {
            val folder = byId.getValue(current)
            path.add(folder)
            current = parentOf.getValue(current)
        }
        return path.asReversed()
    }

    /** `folderId` and every folder inside it, at any depth. */
    fun withDescendants(folderId: String): Set<String> {
        val result = linkedSetOf(folderId)
        val queue = ArrayDeque(listOf(folderId))
        while (queue.isNotEmpty()) {
            for (child in children(queue.removeFirst())) {
                if (result.add(child.id)) queue.addLast(child.id)
            }
        }
        return result
    }

    /** Every folder, depth first, with its depth: for "Move to folder" lists. */
    fun flattened(): List<Pair<Folder, Int>> {
        val result = ArrayList<Pair<Folder, Int>>()
        fun visit(parent: String, depth: Int) {
            for (child in children(parent)) {
                result.add(child to depth)
                visit(child.id, depth + 1)
            }
        }
        visit(Folder.TOP_LEVEL, 0)
        return result
    }
}
