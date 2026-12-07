package com.smartvolt.backend.controller;

import com.smartvolt.backend.dto.MarcacionDtos.Marcacion;
import com.smartvolt.backend.dto.MarcacionDtos.Solicitud;
import com.smartvolt.backend.service.MarcacionesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Asistencia", description = "Registro idempotente e historial de entradas y salidas.")
public class MarcacionesController {
    private final MarcacionesService servicio;

    public MarcacionesController(MarcacionesService servicio) {
        this.servicio = servicio;
    }

    @GetMapping(path = "/api/marcaciones", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Consultar historial de asistencia", description = "Devuelve las marcaciones del operario autenticado.")
    @SecurityRequirement(name = "basicAuth")
    public List<Marcacion> listar(Principal usuario) {
        return servicio.listar(usuario.getName());
    }

    @PostMapping(path = "/api/marcaciones", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Registrar una marcación", description = "Acepta el mismo UUID como reintento seguro y rechaza otra marcación duplicada del mismo tipo y jornada.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    public ResponseEntity<Marcacion> registrar(@Valid @RequestBody Solicitud solicitud, Principal usuario) {
        MarcacionesService.Resultado resultado = servicio.registrar(solicitud, usuario.getName());
        return ResponseEntity.status(resultado.creada() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(resultado.marcacion());
    }
}
