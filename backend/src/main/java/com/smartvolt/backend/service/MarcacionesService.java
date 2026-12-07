package com.smartvolt.backend.service;

import com.smartvolt.backend.dto.MarcacionDtos.Marcacion;
import com.smartvolt.backend.dto.MarcacionDtos.Solicitud;
import com.smartvolt.backend.dto.MarcacionDtos.Tipo;
import com.smartvolt.backend.repository.MarcacionRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Validaciones de jornada, asignación y duplicidad de las marcaciones. */
@Service
public class MarcacionesService {
    private final MarcacionRepository marcaciones;

    public MarcacionesService(MarcacionRepository marcaciones) {
        this.marcaciones = marcaciones;
    }

    @Transactional(readOnly = true)
    public List<Marcacion> listar(String usuario) {
        return marcaciones.listar(usuario);
    }

    @Transactional
    public Resultado registrar(Solicitud solicitud, String usuario) {
        if (!marcaciones.bloquearUsuario(usuario)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        Marcacion existente = marcaciones.buscar(solicitud.uuid());
        if (existente != null) return confirmarReintento(existente, solicitud, usuario);

        if (solicitud.tipo() == Tipo.ENTRADA && !solicitud.fechaHora().equals(solicitud.jornada())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "La entrada debe iniciar su jornada.");
        }
        if (solicitud.tipo() == Tipo.SALIDA
                && (!marcaciones.entradaExiste(usuario, solicitud.jornada(), solicitud.faenaId())
                    || solicitud.fechaHora() <= solicitud.jornada())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "La salida debe corresponder a una entrada previa de la misma jornada y faena.");
        }
        if (!marcaciones.faenaAsignada(usuario, solicitud.faenaId(), solicitud.jornada())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "La faena no corresponde a una asignación del operario para esta jornada.");
        }

        int insertadas = marcaciones.insertar(solicitud, usuario);
        Marcacion guardada = marcaciones.buscar(solicitud.uuid());
        if (insertadas == 1) return new Resultado(guardada, true);
        if (guardada != null) return confirmarReintento(guardada, solicitud, usuario);
        throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Ya existe una marcación de este tipo en esa jornada.");
    }

    private Resultado confirmarReintento(Marcacion guardada, Solicitud solicitud, String usuario) {
        if (!guardada.usuarioId().equals(usuario)
                || guardada.faenaId() != solicitud.faenaId()
                || guardada.tipo() != solicitud.tipo()
                || guardada.fechaHora() != solicitud.fechaHora()
                || guardada.jornada() != solicitud.jornada()
                || !guardada.metodoRegistro().equals(solicitud.metodoRegistro())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El UUID ya corresponde a otra marcación.");
        }
        return new Resultado(guardada, false);
    }

    public record Resultado(Marcacion marcacion, boolean creada) {}
}
