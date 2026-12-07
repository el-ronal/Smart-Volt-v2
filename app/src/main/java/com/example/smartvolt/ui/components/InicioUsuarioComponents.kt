package com.example.smartvolt.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smartvolt.ui.theme.Blanco
import com.example.smartvolt.ui.theme.Borde
import com.example.smartvolt.ui.theme.BosqueProfundo
import com.example.smartvolt.ui.theme.SuperficieSuave
import com.example.smartvolt.ui.theme.TextoHeaderClaro
import com.example.smartvolt.ui.theme.TextoSecundario
import com.example.smartvolt.ui.theme.VerdePrincipal
import com.example.smartvolt.ui.theme.VerdeVolt

@Composable
internal fun BienvenidaInicio(nombreUsuario: String, area: String, descripcion: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BosqueProfundo,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(color = VerdePrincipal, shape = RoundedCornerShape(50.dp)) {
                Text(
                    text = area,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    color = VerdeVolt,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Bienvenido, $nombreUsuario",
                style = MaterialTheme.typography.headlineSmall,
                color = Blanco,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = descripcion,
                style = MaterialTheme.typography.bodyMedium,
                color = TextoHeaderClaro
            )
        }
    }
}

internal data class AccesoInicio(
    val titulo: String,
    val descripcion: String,
    val icono: ImageVector,
    val seccion: Int
)

@Composable
internal fun AccesosInicio(accesos: List<AccesoInicio>, onCambiarSeccion: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Accesos rápidos",
            color = BosqueProfundo,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Blanco),
            border = BorderStroke(1.dp, Borde)
        ) {
            accesos.forEachIndexed { indice, acceso ->
                if (indice > 0) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Borde)
                }
                Surface(
                    onClick = { onCambiarSeccion(acceso.seccion) },
                    modifier = Modifier.fillMaxWidth(),
                    color = Blanco
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = SuperficieSuave,
                            contentColor = VerdePrincipal
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(acceso.icono, contentDescription = null)
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                acceso.titulo,
                                color = BosqueProfundo,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                acceso.descripcion,
                                color = TextoSecundario,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = VerdePrincipal
                        )
                    }
                }
            }
        }
    }
}
