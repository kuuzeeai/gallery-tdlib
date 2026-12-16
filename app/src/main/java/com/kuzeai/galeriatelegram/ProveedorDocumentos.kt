package com.kuzeai.galeriatelegram

import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.content.res.AssetFileDescriptor
import android.graphics.Point
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** Muestra la galería (sin carpeta privada ni papelera) en el selector de archivos de Android. */
class ProveedorDocumentos : DocumentsProvider() {

    private var cache: List<ItemGaleria> = emptyList()
    private var cacheHora = 0L

    override fun onCreate(): Boolean = true

    private fun ctx() = context!!

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val c = MatrixCursor(projection ?: RAIZ_COLS)
        c.newRow().apply {
            add(Root.COLUMN_ROOT_ID, "galeria")
            add(Root.COLUMN_DOCUMENT_ID, "raiz")
            add(Root.COLUMN_TITLE, ctx().getString(R.string.s_picker_title))
            add(Root.COLUMN_ICON, ctx().applicationInfo.icon)
            add(Root.COLUMN_FLAGS, 0)
            add(Root.COLUMN_MIME_TYPES, "image/*\nvideo/*")
        }
        return c
    }

    /** Lista del canal ya filtrada; vacía si Telegram no está listo o no hay sesión. */
    private fun items(): List<ItemGaleria> {
        val ahora = System.currentTimeMillis()
        if (cache.isNotEmpty() && ahora - cacheHora < 60_000) return cache
        val ctx = ctx()
        Papelera.iniciar(ctx)
        TelegramAuth.iniciar(ctx)
        val lista = runBlocking {
            val listo = withTimeoutOrNull(20_000) {
                TelegramAuth.estado.first { it is TelegramAuth.Estado.Listo }
            }
            val c = TelegramAuth.cliente
            if (listo == null || c == null) return@runBlocking emptyList<ItemGaleria>()
            val canal = buscarCanalExistente(ctx, c) ?: return@runBlocking emptyList<ItemGaleria>()
            val ocultos = Privada.leer(ctx)
            val papelera = Papelera.estado.value.keys
            runCatching { cargarItems(canal, c) }.getOrDefault(emptyList())
                .filter { it.id !in ocultos && it.id !in papelera }
        }
        if (lista.isNotEmpty()) { cache = lista; cacheHora = ahora }
        return lista
    }

    private fun buscar(docId: String): ItemGaleria {
        val id = docId.removePrefix("m").toLongOrNull() ?: throw FileNotFoundException(docId)
        return items().firstOrNull { it.id == id } ?: throw FileNotFoundException(docId)
    }

    private fun mime(n: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor {
        val c = MatrixCursor(projection ?: DOC_COLS)
        if (parentDocumentId != "raiz") return c
        for (it in items().sortedByDescending { it.fecha }) fila(c, it)
        return c
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val c = MatrixCursor(projection ?: DOC_COLS)
        if (documentId == "raiz") {
            c.newRow().apply {
                add(Document.COLUMN_DOCUMENT_ID, "raiz")
                add(Document.COLUMN_DISPLAY_NAME, ctx().getString(R.string.s_picker_title))
                add(Document.COLUMN_MIME_TYPE, Document.MIME_TYPE_DIR)
                add(Document.COLUMN_FLAGS, 0)
                add(Document.COLUMN_SIZE, 0L)
            }
        } else fila(c, buscar(documentId))
        return c
    }

    private fun fila(c: MatrixCursor, it: ItemGaleria) {
        c.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, "m${it.id}")
            add(Document.COLUMN_DISPLAY_NAME, it.nombre)
            add(Document.COLUMN_MIME_TYPE, mime(it.nombre))
            add(Document.COLUMN_SIZE, it.tamano)
            add(Document.COLUMN_LAST_MODIFIED, it.fecha * 1000L)
            val mini = it.miniId != null || !it.esVideo
            add(Document.COLUMN_FLAGS, if (mini) Document.FLAG_SUPPORTS_THUMBNAIL else 0)
        }
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean =
        parentDocumentId == "raiz" && documentId.startsWith("m")

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        if (mode.any { it == 'w' }) throw FileNotFoundException("solo lectura")
        val item = buscar(documentId)
        val c = TelegramAuth.cliente ?: throw FileNotFoundException("sin sesión")
        val ruta = runBlocking { Miniaturas.rutaArchivo(c, item.archivoId) }
            ?: throw FileNotFoundException("no se pudo descargar")
        return ParcelFileDescriptor.open(File(ruta), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun openDocumentThumbnail(documentId: String, sizeHint: Point?, signal: CancellationSignal?): AssetFileDescriptor {
        val item = buscar(documentId)
        val c = TelegramAuth.cliente ?: throw FileNotFoundException("sin sesión")
        val fid = item.miniId ?: if (!item.esVideo) item.archivoId else throw FileNotFoundException("sin miniatura")
        val b: Bitmap = runBlocking { Miniaturas.bitmap(c, fid, 256, false) }
            ?: throw FileNotFoundException("sin miniatura")
        val dir = File(ctx().cacheDir, "docmini").apply { mkdirs() }
        val f = File(dir, "${item.id}.jpg")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }

    private companion object {
        val RAIZ_COLS = arrayOf(Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_TITLE, Root.COLUMN_ICON, Root.COLUMN_FLAGS, Root.COLUMN_MIME_TYPES)
        val DOC_COLS = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS)
    }
}
