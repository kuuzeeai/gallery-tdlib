package com.fibelatti.photowidget.home

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fibelatti.photowidget.configure.CustomAspectRatioBottomSheet
import com.fibelatti.photowidget.configure.appWidgetId
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.model.PhotoWidgetStatus
import com.fibelatti.photowidget.model.canLock
import com.fibelatti.photowidget.model.canSync
import com.fibelatti.photowidget.model.isWidgetRemoved
import com.fibelatti.ui.component.rememberAppSheetState

private typealias NewWidgetClick = (PhotoWidgetAspectRatio, PhotoWidgetCustomAspectRatio?, PhotoWidgetSource?) -> Unit

/** La pantalla de widgets: formas para crear uno y debajo los ya creados. */
@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel,
    preparedIntent: Intent?,
    onIntentConsume: () -> Unit,
    onCreateNewWidgetClick: NewWidgetClick,
    onCreateTransparentWidgetClick: () -> Unit,
) {
    val currentWidgets by homeViewModel.currentWidgets.collectAsStateWithLifecycle()
    val highlightTransparentWidgets by homeViewModel.highlightTransparentWidgets.collectAsStateWithLifecycle()

    val existingWidgetMenuSheetState = rememberAppSheetState()
    val removedWidgetSheetState = rememberAppSheetState()
    val invalidWidgetSheetState = rememberAppSheetState()
    val draftWidgetSheetState = rememberAppSheetState()
    val customAspectRatioSheetState = rememberAppSheetState()

    val localContext: Context = LocalContext.current

    val onWidgetClick: (Int, PhotoWidget) -> Unit = { appWidgetId: Int, widget: PhotoWidget ->
        when {
            widget.status == PhotoWidgetStatus.DRAFT -> {
                draftWidgetSheetState.showBottomSheet(data = appWidgetId)
            }

            widget.status.isWidgetRemoved -> {
                removedWidgetSheetState.showBottomSheet(
                    data = RemovedWidgetBottomSheetData(appWidgetId = appWidgetId, status = widget.status),
                )
            }

            widget.status == PhotoWidgetStatus.INVALID -> {
                invalidWidgetSheetState.showBottomSheet(data = appWidgetId)
            }

            preparedIntent != null -> {
                preparedIntent.appWidgetId = appWidgetId
                onIntentConsume()
                localContext.startActivity(preparedIntent)
            }

            else -> {
                existingWidgetMenuSheetState.showBottomSheet(
                    data = ExistingWidgetMenuBottomSheetData(
                        appWidgetId = appWidgetId,
                        canSync = widget.canSync,
                        canLock = widget.canLock,
                        isLocked = widget.status == PhotoWidgetStatus.LOCKED,
                        isPaused = widget.status == PhotoWidgetStatus.PAUSED,
                    ),
                )
            }
        }
    }

    Scaffold(
        modifier = EstiloAnfitrion.fondo?.invoke() ?: Modifier,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = { BarraWidgets() },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center,
        ) {
            MyWidgetsScreen(
                widgets = currentWidgets,
                onWidgetClick = onWidgetClick,
                showCreateWidget = preparedIntent == null,
                onCreateWidgetClick = { source ->
                    onCreateNewWidgetClick(PhotoWidgetAspectRatio.SQUARE, null, source)
                },
                highlightTransparentWidgets = highlightTransparentWidgets,
                onHighlightTransparentWidgetsChange = homeViewModel::setHighlightTransparentWidgets,
                encabezado = {
                    NuevoWidget(
                        alCrear = { aspectRatio ->
                            if (aspectRatio == PhotoWidgetAspectRatio.CUSTOM) {
                                customAspectRatioSheetState.showBottomSheet()
                            } else {
                                onCreateNewWidgetClick(aspectRatio, null, null)
                            }
                        },
                        alCrearTransparente = onCreateTransparentWidgetClick,
                    )
                },
            )
        }
    }

    ExistingWidgetMenuBottomSheet(
        sheetState = existingWidgetMenuSheetState,
        onSync = homeViewModel::syncPhotos,
        onLock = homeViewModel::lockWidget,
        onUnlock = homeViewModel::unlockWidget,
        onResume = homeViewModel::resumeWidget,
    )

    RemovedWidgetBottomSheet(
        sheetState = removedWidgetSheetState,
        onKeep = homeViewModel::keepWidget,
        onDelete = homeViewModel::deleteWidget,
    )

    InvalidWidgetBottomSheet(
        sheetState = invalidWidgetSheetState,
        onDelete = homeViewModel::deleteWidget,
    )

    DraftWidgetBottomSheet(
        sheetState = draftWidgetSheetState,
        onDelete = homeViewModel::deleteWidget,
    )

    CustomAspectRatioBottomSheet(
        sheetState = customAspectRatioSheetState,
        currentValue = PhotoWidgetCustomAspectRatio.DEFAULT,
        onApplyClick = { customAspectRatio ->
            onCreateNewWidgetClick(PhotoWidgetAspectRatio.CUSTOM, customAspectRatio, null)
        },
    )
}
