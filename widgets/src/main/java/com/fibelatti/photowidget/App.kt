package com.fibelatti.photowidget

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.fibelatti.photowidget.platform.ConfigurationChangedReceiver
import com.fibelatti.photowidget.platform.FileLoggingTree
import com.fibelatti.photowidget.platform.doWhenUserUnlocked
import com.fibelatti.photowidget.preferences.Appearance
import com.fibelatti.photowidget.preferences.UserPreferencesStorage
import com.fibelatti.photowidget.widget.DeleteStaleDataUseCase
import com.fibelatti.photowidget.widget.PhotoWidgetRescheduleWorker
import com.fibelatti.photowidget.widget.PhotoWidgetSyncWorker
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

/** Arranque de los widgets, llamado desde la App de Gallery. */
object InicioWidgets {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencias {
        fun preferencias(): UserPreferencesStorage
        fun alcance(): CoroutineScope
        fun limpieza(): DeleteStaleDataUseCase
        fun trabajos(): HiltWorkerFactory
        fun registro(): FileLoggingTree
    }

    private fun de(context: Context) =
        EntryPointAccessors.fromApplication(context, Dependencias::class.java)

    fun configuracionTrabajos(context: Context): Configuration =
        Configuration.Builder().setWorkerFactory(de(context).trabajos()).build()

    fun iniciar(app: Application) {
        val d = de(app)
        Timber.plant(d.registro())

        AppCompatDelegate.setDefaultNightMode(
            when (d.preferencias().appearance) {
                Appearance.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                Appearance.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            },
        )

        // Solo en las pantallas de widgets, para no tocar los colores de Gallery.
        DynamicColors.applyToActivitiesIfAvailable(
            app,
            DynamicColorsOptions.Builder()
                .setThemeOverlay(R.style.AppTheme_Overlay)
                .setPrecondition { activity, _ ->
                    activity.javaClass.name.startsWith("com.fibelatti.") && d.preferencias().dynamicColors
                }
                .build(),
        )

        d.alcance().launch { d.limpieza().invoke() }

        ConfigurationChangedReceiver.register(context = app)
        app.doWhenUserUnlocked { context ->
            PhotoWidgetRescheduleWorker.enqueueWork(context = context)
            PhotoWidgetSyncWorker.enqueueWork(context = context)
        }
    }
}
