package com.example.smartvolt.ui.components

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smartvolt.modelo.Faena
import com.example.smartvolt.ui.theme.BosqueProfundo
import com.example.smartvolt.ui.theme.Fondo
import com.example.smartvolt.ui.theme.TextoSecundario
import com.example.smartvolt.ui.theme.VerdePrincipal
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState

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
                val posicion = remember(lat, lon) { LatLng(lat, lon) }
                val cameraPositionState = rememberCameraPositionState {
                    position = CameraPosition.fromLatLngZoom(posicion, 15f)
                }

                GoogleMap(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    cameraPositionState = cameraPositionState
                ) {
                    Marker(
                        state = remember(posicion) { MarkerState(position = posicion) },
                        title = faena.nombre,
                        snippet = faena.ubicacion
                    )
                }

                Text(
                    text = "${faena.nombre} — ${faena.ubicacion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextoSecundario
                )

                Button(
                    onClick = {
                        val uri = Uri.parse(
                            "geo:$lat,$lon?q=$lat,$lon(${Uri.encode(faena.nombre)})"
                        )
                        val intent = Intent(Intent.ACTION_VIEW, uri)
                        contexto.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VerdePrincipal),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir ruta en Google Maps")
                }
            }
        }
    }
}
