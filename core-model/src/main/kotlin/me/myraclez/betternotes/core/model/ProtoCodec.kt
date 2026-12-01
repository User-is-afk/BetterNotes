package me.myraclez.betternotes.core.model

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf

/**
 * Encodes the file-format messages as Protocol Buffers. The only place that knows the encoding.
 * Every decode function throws only [IllegalArgumentException] for bytes that are not a valid message, so callers
 * can skip a damaged file with one catch.
 */
@OptIn(ExperimentalSerializationApi::class)
object ProtoCodec {
    private val proto = ProtoBuf { encodeDefaults = false }

    fun encode(entry: PageLogEntry): ByteArray = proto.encodeToByteArray(PageLogEntry.serializer(), entry)

    fun decodePageLogEntry(bytes: ByteArray): PageLogEntry = decode(PageLogEntry.serializer(), bytes)

    fun encode(meta: NotebookMeta): ByteArray = proto.encodeToByteArray(NotebookMeta.serializer(), meta)

    fun decodeNotebookMeta(bytes: ByteArray): NotebookMeta = decode(NotebookMeta.serializer(), bytes)

    fun encode(settings: AppSettings): ByteArray = proto.encodeToByteArray(AppSettings.serializer(), settings)

    fun decodeAppSettings(bytes: ByteArray): AppSettings = decode(AppSettings.serializer(), bytes)

    fun encode(folders: FolderList): ByteArray = proto.encodeToByteArray(FolderList.serializer(), folders)

    fun decodeFolderList(bytes: ByteArray): FolderList = decode(FolderList.serializer(), bytes)

    private fun <T> decode(strategy: DeserializationStrategy<T>, bytes: ByteArray): T = try {
        proto.decodeFromByteArray(strategy, bytes)
    } catch (e: IllegalArgumentException) {
        throw e
    } catch (e: RuntimeException) {
        // Damaged bytes can also fail as IndexOutOfBounds or similar inside the decoder (for example a length
        // that points past the end). Report every such case the same way.
        throw IllegalArgumentException("Not a valid ${strategy.descriptor.serialName} message", e)
    }
}
