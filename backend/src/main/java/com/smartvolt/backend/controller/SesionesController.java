package com.smartvolt.backend.controller;

import com.smartvolt.backend.dto.SesionDto;
import com.smartvolt.backend.security.SesionesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Sesiones de sincronización", description = "Token de larga duración para enviar marcaciones pendientes.")
public class SesionesController {
    private final SesionesService sesiones;

    public SesionesController(SesionesService sesiones) {
        this.sesiones = sesiones;
    }

    @PostMapping("/api/sesiones-envio")
    @Operation(summary = "Crear token de envío", description = "Entrega un token para sincronizar marcaciones guardadas sin conexión.")
    @SecurityRequirement(name = "basicAuth")
    @Transactional
    public ResponseEntity<SesionDto> crear(Principal usuario) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new SesionDto(sesiones.emitir(usuario.getName(), "ENVIO")));
    }
}
