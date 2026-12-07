package com.smartvolt.backend.controller;

import com.smartvolt.backend.dto.DirectorioDtos.AsignarFaena;
import com.smartvolt.backend.dto.DirectorioDtos.DatosFaena;
import com.smartvolt.backend.dto.DirectorioDtos.DatosUsuario;
import com.smartvolt.backend.dto.DirectorioDtos.Directorio;
import com.smartvolt.backend.dto.DirectorioDtos.Estado;
import com.smartvolt.backend.dto.DirectorioDtos.FaenaDirectorio;
import com.smartvolt.backend.dto.DirectorioDtos.FaenaNueva;
import com.smartvolt.backend.dto.DirectorioDtos.InicioSesion;
import com.smartvolt.backend.dto.DirectorioDtos.UsuarioDirectorio;
import com.smartvolt.backend.dto.DirectorioDtos.UsuarioNuevo;
import com.smartvolt.backend.service.DirectorioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Directorio y administración", description = "Usuarios, faenas y asignaciones del sistema.")
public class DirectorioController {
    private final DirectorioService servicio;

    public DirectorioController(DirectorioService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/api/sesion")
    @Operation(summary = "Iniciar sesión", description = "Usa autenticación Basic. Devuelve el directorio y un token Bearer.")
    @SecurityRequirement(name = "basicAuth")
    public ResponseEntity<InicioSesion> iniciarSesion(Principal principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(servicio.iniciarSesion(principal.getName()));
    }

    @GetMapping("/api/directorio")
    @Operation(summary = "Consultar directorio", description = "Entrega los usuarios y faenas visibles para la cuenta autenticada.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio consultar(Principal principal) {
        return servicio.consultar(principal.getName());
    }

    @GetMapping("/api/usuarios")
    @Operation(summary = "Listar usuarios", description = "Disponible para administradores.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public List<UsuarioDirectorio> listarUsuarios(Principal principal) {
        return servicio.listarUsuarios(principal.getName());
    }

    @GetMapping("/api/faenas")
    @Operation(summary = "Listar faenas", description = "Disponible para administradores.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public List<FaenaDirectorio> listarFaenas(Principal principal) {
        return servicio.listarFaenas(principal.getName());
    }

    @PostMapping("/api/admin/usuarios")
    @Operation(summary = "Crear usuario")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio crearUsuario(@Valid @RequestBody UsuarioNuevo nuevo, Principal principal) {
        return servicio.crearUsuario(nuevo, principal);
    }

    @PutMapping("/api/admin/usuarios/{id}")
    @Operation(summary = "Editar usuario")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio editarUsuario(@PathVariable String id, @Valid @RequestBody DatosUsuario datos,
                                    Principal principal) {
        return servicio.editarUsuario(id, datos, principal);
    }

    @PutMapping("/api/admin/usuarios/{id}/estado")
    @Operation(summary = "Activar o desactivar usuario")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio estadoUsuario(@PathVariable String id, @Valid @RequestBody Estado estado,
                                    Principal principal) {
        return servicio.estadoUsuario(id, estado, principal);
    }

    @DeleteMapping("/api/admin/usuarios/{id}")
    @Operation(summary = "Archivar usuario", description = "Desactiva y conserva el historial relacionado.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio archivarUsuario(@PathVariable String id, Principal principal) {
        return servicio.archivarUsuario(id, principal);
    }

    @PutMapping("/api/admin/usuarios/{id}/faena")
    @Operation(summary = "Asignar faena a operario")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio asignarFaena(@PathVariable String id, @RequestBody AsignarFaena datos,
                                   Principal principal) {
        return servicio.asignarFaena(id, datos, principal);
    }

    @PostMapping("/api/admin/faenas")
    @Operation(summary = "Crear faena")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio crearFaena(@Valid @RequestBody FaenaNueva nueva, Principal principal) {
        return servicio.crearFaena(nueva, principal);
    }

    @PutMapping("/api/admin/faenas/{id}")
    @Operation(summary = "Editar faena")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio editarFaena(@PathVariable long id, @Valid @RequestBody DatosFaena datos,
                                  Principal principal) {
        return servicio.editarFaena(id, datos, principal);
    }

    @DeleteMapping("/api/admin/faenas/{id}")
    @Operation(summary = "Archivar faena", description = "Desactiva la faena y conserva las asistencias históricas.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio archivarFaena(@PathVariable long id, Principal principal) {
        return servicio.archivarFaena(id, principal);
    }

    @PutMapping("/api/admin/faenas/{id}/estado")
    @Operation(summary = "Activar o desactivar faena")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public Directorio estadoFaena(@PathVariable long id, @Valid @RequestBody Estado estado,
                                  Principal principal) {
        return servicio.estadoFaena(id, estado, principal);
    }
}
