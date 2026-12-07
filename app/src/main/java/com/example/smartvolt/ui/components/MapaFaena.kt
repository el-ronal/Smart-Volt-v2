package com.example.smartvolt.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.smartvolt.modelo.Faena
import com.example.smartvolt.ui.theme.BosqueProfundo
import com.example.smartvolt.ui.theme.Fondo
import com.example.smartvolt.ui.theme.TextoSecundario
import com.example.smartvolt.ui.theme.VerdePrincipal
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun MapaFaena(
    faena: Faena?,
    modifier: Modifier = Modifier
) {
    val contexto = LocalContext.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Fondo)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ubicación de mi faena",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BosqueProfundo
            )

            val lat = faena?.latitud
            val lon = faena?.longitud

            if (faena == null) {
                Text(
                    text = "Aún no tienes una faena asignada.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextoSecundario
                )
            } else if (lat == null || lon == null) {
                Text(
                    text = "La faena \"${faena.nombre}\" no tiene coordenadas registradas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextoSecundario
                )
            } else {
                val mapView = remember(contexto) {
                    val prefs = contexto.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
                    Configuration.getInstance().apply {
                        load(contexto, prefs)
                        userAgentValue = "SmartVoltApp/1.0 (${contexto.packageName})"
                    }
                    val fuenteEsri = object : OnlineTileSourceBase(
                        "EsriWorldStreetMap",
                        0,
                        19,
                        256,
                        "",
                        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/")
                    ) {
                        override fun getTileURLString(pMapTileIndex: Long): String {
                            val z = MapTileIndex.getZoom(pMapTileIndex)
                            val y = MapTileIndex.getY(pMapTileIndex)
                            val x = MapTileIndex.getX(pMapTileIndex)
                            return "$baseUrl$z/$y/$x"
                        }
                    }
                    MapView(contexto).apply {
                        setTileSource(fuenteEsri)
                        setMultiTouchControls(true)
                    }
                }

                DisposableEffect(mapView) {
                    mapView.onResume()
                    onDispose {
                        mapView.onPause()
                        mapView.onDetach()
                    }
                }

                AndroidView(
                    factory = { mapView },
                    update = { vista ->
                        val punto = GeoPoint(lat, lon)
                        vista.controller.setZoom(16.0)
                        vista.controller.setCenter(punto)
                        vista.overlays.clear()
                        val marcador = Marker(vista).apply {
                            position = punto
                            title = faena.nombre
                            snippet = faena.ubicacion
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            showInfoWindow()
                        }
                        vista.overlays.add(marcador)
                        vista.invalidate()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                )

                Text(
                    text = "${faena.nombre} — ${faena.ubicacion} (${"%.5f".format(lat)}, ${"%.5f".format(lon)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextoSecundario
                )

                Button(
                    onClick = {
                        val uri = Uri.parse(
                            "geo:$lat,$lon?q=$lat,$lon(${Uri.encode(faena.nombre)})"
                        )
                        val intent = Intent(Intent.ACTION_VIEW, uri)
                        if (intent.resolveActivity(contexto.packageManager) != null) {
                            contexto.startActivity(intent)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VerdePrincipal),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir en app de mapas")
                }
            }
        }
    }
}
