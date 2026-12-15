@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Pantalla de Ajustes: aquí vive lo que antes estaba en la pantalla de inicio. */
@Composable
fun Ajustes(
    modifier: Modifier = Modifier,
    alVolver: () -> Unit = {},
    favoritos: Set<Long> = emptySet(),
    albumes: Map<String, Set<Long>> = emptyMap(),
    alRestaurar: (DatosGuardados) -> Unit = {},
    alPapelera: () -> Unit = {},
    enPapelera: Int = 0
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var abierta by remember { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            title = { Text("Ajustes", style = MaterialTheme.typography.headlineLargeEmphasized) },
            navigationIcon = {
                FilledTonalIconButton(
                    onClick = alVolver,
                    modifier = Modifier.padding(start = 8.dp).size(52.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_atras), contentDescription = "Atrás")
                }
            },
            scrollBehavior = scroll
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TarjetaAjuste(
                tonoFuerte = true
            ) {
                PerfilCuenta()
            }

            TituloSeccion("Respaldo")
            TarjetaAjuste(
                titulo = "Copia de seguridad",
                resumen = "Subida automática, favoritos y descargas",
                icono = R.drawable.ic_nube,
                forma = MaterialShapes.Cookie9Sided.toShape(),
                desplegable = true,
                abiertoFuera = abierta == "copia",
                alAlternar = { abierta = if (abierta == "copia") null else "copia" }
            ) {
                PanelSubida()
                PanelAutomatico()
                SubSeccion("Favoritos y álbumes") { PanelDatos(favoritos, albumes, alRestaurar) }
                SubSeccion("Descargar todo") { PanelRespaldo() }
            }

            TituloSeccion("Personalizar")
            TarjetaAjuste(
                titulo = "Apariencia",
                resumen = "Colores, tema y animaciones",
                icono = R.drawable.ic_galeria,
                forma = MaterialShapes.Sunny.toShape(),
                desplegable = true,
                abiertoFuera = abierta == "apariencia",
                alAlternar = { abierta = if (abierta == "apariencia") null else "apariencia" }
            ) {
                PanelApariencia()
            }
            TarjetaAjuste(
                titulo = "Reproducción",
                resumen = "Video y gestos del visor",
                icono = R.drawable.ic_play,
                forma = MaterialShapes.Cookie12Sided.toShape(),
                desplegable = true,
                abiertoFuera = abierta == "reproduccion",
                alAlternar = { abierta = if (abierta == "reproduccion") null else "reproduccion" }
            ) {
                PanelReproduccion()
            }

            TituloSeccion("Espacio")
            TarjetaAjuste(
                titulo = "Almacenamiento",
                resumen = "Liberar espacio y carpetas del dispositivo",
                icono = R.drawable.ic_almacen,
                forma = MaterialShapes.Sunny.toShape(),
                desplegable = true,
                abiertoFuera = abierta == "almacen",
                alAlternar = { abierta = if (abierta == "almacen") null else "almacen" }
            ) {
                BarraAlmacenamiento()
                BotonLimpiar()
                PanelLiberar()
                SubSeccion("Carpetas del dispositivo") { PanelCarpetas() }
            }
            TarjetaAjuste(
                titulo = "Papelera",
                resumen = if (enPapelera == 0) "Vacía" else "$enPapelera elementos",
                icono = R.drawable.ic_borrar,
                forma = MaterialShapes.Cookie7Sided.toShape(),
                desplegable = true,
                abiertoFuera = abierta == "papelera",
                alAlternar = { abierta = if (abierta == "papelera") null else "papelera" }
            ) {
                Text(
                    if (enPapelera == 0) "Lo que elimines desde la galería se guarda aquí 30 días antes de borrarse de Telegram."
                    else "Hay $enPapelera en la papelera. Se borran solos de Telegram a los 30 días.",
                    style = MaterialTheme.typography.bodyMedium
                )
                FilledTonalButton(onClick = alPapelera) { Text("Abrir papelera") }
            }
        }
    }
}

/** Sección plegable dentro de una burbuja de ajustes. */
@Composable
private fun SubSeccion(titulo: String, contenido: @Composable () -> Unit) {
    var abierta by remember { mutableStateOf(false) }
    val giro by animateFloatAsState(if (abierta) 90f else -90f, label = "flechaSub")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { abierta = !abierta },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    titulo,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painterResource(R.drawable.ic_atras), null,
                    Modifier.size(24.dp).graphicsLayer { rotationZ = giro }
                )
            }
            AnimatedVisibility(visible = abierta) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) { contenido() }
            }
        }
    }
}

/** Título pequeño que agrupa varias tarjetas de ajustes. */
@Composable
private fun TituloSeccion(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp)
    )
}

@Composable
private fun TarjetaAjuste(
    titulo: String? = null,
    icono: Int? = null,
    forma: Shape = MaterialShapes.Cookie12Sided.toShape(),
    tonoFuerte: Boolean = false,
    desplegable: Boolean = false,
    resumen: String? = null,
    abiertoFuera: Boolean? = null,
    alAlternar: (() -> Unit)? = null,
    contenido: @Composable () -> Unit
) {
    val c = MaterialTheme.colorScheme
    var abiertoLocal by remember { mutableStateOf(!desplegable) }
    val abierto = abiertoFuera ?: abiertoLocal
    val alternar: () -> Unit = { if (alAlternar != null) alAlternar() else abiertoLocal = !abiertoLocal }
    val giro by animateFloatAsState(if (abierto) 90f else -90f, label = "flechaTarjeta")
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = if (tonoFuerte) c.primaryContainer else c.surfaceContainerHigh,
        contentColor = if (tonoFuerte) c.onPrimaryContainer else c.onSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = if (desplegable) Arrangement.Top else Arrangement.spacedBy(16.dp)
        ) {
            if (titulo != null && icono != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (desplegable) Modifier.fillMaxWidth().clickable { alternar() } else Modifier
                ) {
                    Box(
                        Modifier.size(52.dp).background(
                            if (tonoFuerte) c.primary else c.secondaryContainer, forma
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(icono), null,
                            Modifier.size(26.dp),
                            tint = if (tonoFuerte) c.onPrimary else c.onSecondaryContainer
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(titulo, style = MaterialTheme.typography.titleLargeEmphasized)
                        if (resumen != null) {
                            Text(
                                resumen,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant
                            )
                        }
                    }
                    if (desplegable) {
                        Icon(
                            painterResource(R.drawable.ic_atras), null,
                            Modifier.size(24.dp).graphicsLayer { rotationZ = giro }
                        )
                    }
                }
            }
            if (desplegable) {
                AnimatedVisibility(visible = abierto) {
                    Column(
                        modifier = Modifier.padding(top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) { contenido() }
                }
            } else {
                contenido()
            }
        }
    }
}
