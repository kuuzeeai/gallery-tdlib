package com.fibelatti.photowidget.backup

import android.content.Context
import android.net.Uri
import com.fibelatti.photowidget.widget.RestoreWidgetUseCase
import com.fibelatti.photowidget.widget.SavePhotoWidgetUseCase
import com.fibelatti.photowidget.widget.data.PhotoWidgetStorage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.flow.first
import timber.log.Timber

/** Copia de widgets para que Gallery la guarde en su canal. */
object CopiaWidgets {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Piezas {
        fun crear(): CreateBackupUseCase
        fun abrir(): RestoreBackupUseCase
        fun restaurar(): RestoreWidgetUseCase
        fun guardar(): SavePhotoWidgetUseCase
        fun almacen(): PhotoWidgetStorage
    }

    private fun piezas(ctx: Context) = EntryPointAccessors.fromApplication(ctx.applicationContext, Piezas::class.java)

    suspend fun hayWidgets(ctx: Context): Boolean = piezas(ctx).almacen().getKnownWidgetIds().first().isNotEmpty()

    /** Cuenta también los borradores de «Mis widgets», como los recién restaurados. */
    suspend fun quedaAlguno(ctx: Context): Boolean =
        hayWidgets(ctx) || piezas(ctx).almacen().getDraftWidgetIds().first().isNotEmpty()

    /** El zip con los widgets, o null si no hay ninguno que copiar. */
    suspend fun crear(ctx: Context): File? = piezas(ctx).crear().invoke()

    /** Resumen del contenido; no cambia por la fecha que lleva el nombre de la carpeta. */
    fun huella(zip: File): String = ZipFile(zip).use { z ->
        z.entries().asSequence()
            .map { it.name.substringAfter('/') + ":" + it.crc }
            .sorted()
            .joinToString("|")
            .hashCode()
            .toString()
    }

    /** Deja cada widget de la copia como borrador en «Mis widgets». */
    suspend fun restaurar(ctx: Context, zip: File) {
        val p = piezas(ctx)
        val (carpeta, widgets) = p.abrir().invoke(Uri.fromFile(zip))
        try {
            widgets.forEach { widget ->
                runCatching {
                    val id = p.almacen().createNewDraftId()
                    val listo = p.restaurar().invoke(originalWidget = widget, newAppWidgetId = id)
                    p.guardar().invoke(draftWidgetId = id, appWidgetId = id, photoWidget = listo)
                }.onFailure { Timber.e(it, "No se pudo restaurar un widget") }
            }
        } finally {
            carpeta?.deleteRecursively()
        }
    }
}
