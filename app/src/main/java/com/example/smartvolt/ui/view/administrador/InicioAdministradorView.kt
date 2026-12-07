
package com.example.smartvolt.ui.view.administrador

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.datos.remoto.DirectorioRemoto
import com.example.smartvolt.datos.repositorio.FaenaRepositorio
import com.example.smartvolt.datos.repositorio.UsuarioRepositorio
import com.example.smartvolt.modelo.Usuario
import com.example.smartvolt.ui.components.AccesoInicio
import com.example.smartvolt.ui.components.AccesosInicio
import com.example.smartvolt.ui.components.BienvenidaInicio
import com.example.smartvolt.ui.components.PanelPrincipalView
import com.example.smartvolt.ui.components.PerfilUsuarioView
import com.example.smartvolt.viewmodel.FaenaViewModel
import com.example.smartvolt.viewmodel.FaenaViewModelFactory
import com.example.smartvolt.viewmodel.UsuarioViewModel
import com.example.smartvolt.viewmodel.UsuarioViewModelFactory

@Composable
fun InicioAdministradorView(
    usuario: Usuario,
    onCerrarSesion: () -> Unit
) {
    val context = LocalContext.current
    val directorio = remember(context) { DirectorioRemoto.obtener(context) }

    val usuarioDAO = remember {
        AppDataBase.obtenerBaseDatos(context).usuarioDAO()
    }

    val repositorio = remember(usuarioDAO, directorio, usuario.id) {
        UsuarioRepositorio(usuarioDAO, directorio, usuario.id)
    }

    val factory = remember(repositorio) {
        UsuarioViewModelFactory(repositorio)
    }

    val usuarioViewModel: UsuarioViewModel = viewModel(
        factory = factory
    )

    val faenaDAO = remember {
        AppDataBase.obtenerBaseDatos(context).faenaDAO()
    }

    val faenaRepositorio = remember(faenaDAO, directorio, usuario.id) {
        FaenaRepositorio(faenaDAO, directorio, usuario.id)
    }

    val faenaFactory = remember(faenaRepositorio) {
        FaenaViewModelFactory(faenaRepositorio)
    }

    val faenaViewModel: FaenaViewModel = viewModel(
        factory = faenaFactory
    )

    PanelPrincipalView(
        nombreRol = "ADMINISTRADOR",
        titulo = "Administración de SmartVolt",
        subtitulo = "Gestiona usuarios, parámetros y recursos del sistema.",
        modulos = listOf(
            "Gestión de usuarios",
            "Gestión de faenas",
            "Mi perfil"
        ),
        onCerrarSesion = onCerrarSesion,
        contenidoPersonalizado = { indice, cambiarSeccion ->
            when (indice) {
                0 -> ContenidoInicioAdministrador(
                    nombreUsuario = usuario.nombreCompleto,
                    onCambiarSeccion = cambiarSeccion
                )

                1 -> GestionUsuariosView(
                    usuarioViewModel = usuarioViewModel
                )

                2 -> GestionFaenasView(
                    faenaViewModel = faenaViewModel,
                    usuarioViewModel = usuarioViewModel
                )

                3 -> {
                    val estado = usuarioViewModel.uiState.collectAsState().value
                    val perfil = estado.usuarios.firstOrNull { it.id == usuario.id } ?: usuario
                    PerfilUsuarioView(perfil)
                }
            }
        }
    )
}

@Composable
private fun ContenidoInicioAdministrador(
    nombreUsuario: String,
    onCambiarSeccion: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        BienvenidaInicio(
            nombreUsuario = nombreUsuario,
            area = "ADMINISTRACIÓN",
            descripcion = "Gestiona las cuentas del personal, las faenas y sus asignaciones."
        )
        AccesosInicio(
            accesos = listOf(
                AccesoInicio("Gestionar usuarios", "Cuentas, roles y acceso del personal", Icons.Filled.People, 1),
                AccesoInicio("Gestionar faenas", "Faenas y asignaciones de operarios", Icons.Filled.Place, 2),
                AccesoInicio("Mi perfil", "Datos de tu cuenta", Icons.Filled.Person, 3)
            ),
            onCambiarSeccion = onCambiarSeccion
        )
    }
}
