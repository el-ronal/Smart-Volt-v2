package com.smartvolt.backend.service;

import com.smartvolt.backend.dto.DirectorioDtos.AsignarFaena;
import com.smartvolt.backend.dto.DirectorioDtos.Cuenta;
import com.smartvolt.backend.dto.DirectorioDtos.DatosFaena;
import com.smartvolt.backend.dto.DirectorioDtos.DatosUsuario;
import com.smartvolt.backend.dto.DirectorioDtos.Directorio;
import com.smartvolt.backend.dto.DirectorioDtos.Estado;
import com.smartvolt.backend.dto.DirectorioDtos.FaenaDirectorio;
import com.smartvolt.backend.dto.DirectorioDtos.FaenaNueva;
import com.smartvolt.backend.dto.DirectorioDtos.InicioSesion;
import com.smartvolt.backend.dto.DirectorioDtos.Rol;
import com.smartvolt.backend.dto.DirectorioDtos.UsuarioDirectorio;
import com.smartvolt.backend.dto.DirectorioDtos.UsuarioNuevo;
import com.smartvolt.backend.repository.DirectorioRepository;
import com.smartvolt.backend.security.SesionesService;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Reglas de negocio del directorio, usuarios, faenas y asignaciones. */
@Service
public class DirectorioService {
    private final DirectorioRepository directorio;
    private final PasswordEncoder passwords;
    private final SesionesService sesiones;

    public DirectorioService(DirectorioRepository directorio, PasswordEncoder passwords,
                             SesionesService sesiones) {
        this.directorio = directorio;
        this.passwords = passwords;
        this.sesiones = sesiones;
    }

    @Transactional
    public InicioSesion iniciarSesion(String usuarioId) {
        Directorio datos = directorio(usuarioId);
        return new InicioSesion(sesiones.emitir(usuarioId, "DIRECTORIO"), datos);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Directorio consultar(String usuarioId) {
        return directorio(usuarioId);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<UsuarioDirectorio> listarUsuarios(String usuarioId) {
        exigirAdministrador(usuarioId);
        return directorio(usuarioId).usuarios();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<FaenaDirectorio> listarFaenas(String usuarioId) {
        exigirAdministrador(usuarioId);
        return directorio(usuarioId).faenas();
    }

    @Transactional
    public Directorio crearUsuario(UsuarioNuevo nuevo, Principal actor) {
        if (nuevo.clave().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalido("La contraseña supera el máximo de 72 bytes.");
        }
        comprobarSupervisor(nuevo.id(), nuevo.datos());
        int creados = directorio.crearUsuario(nuevo, nuevo.datos(), passwords.encode(nuevo.clave()));
        if (creados == 0) throw conflicto("Ya existe un usuario con ese ID.");
        return directorio(actor.getName());
    }

    @Transactional
    public Directorio editarUsuario(String id, DatosUsuario datos, Principal actor) {
        Cuenta actual = bloquearUsuario(id);
        if (!actual.rol().equals(datos.rol().name())) {
            protegerCuentaAdministradora(id, actor);
            comprobarPersonal(id, false);
            if (actual.rol().equals("OPERARIO")) directorio.cerrarAsignacion(id, System.currentTimeMillis());
        }
        comprobarSupervisor(id, datos);
        directorio.editarUsuario(id, datos);
        return directorio(actor.getName());
    }

    @Transactional
    public Directorio estadoUsuario(String id, Estado estado, Principal actor) {
        Cuenta actual = bloquearUsuario(id);
        if (!estado.activo()) {
            protegerCuentaAdministradora(id, actor);
            comprobarPersonal(id, true);
        } else if (actual.supervisorId() != null) {
            comprobarSupervisor(id, new DatosUsuario("", "", Rol.OPERARIO, actual.supervisorId()));
        }
        directorio.estadoUsuario(id, estado.activo());
        return directorio(actor.getName());
    }

    @Transactional
    public Directorio archivarUsuario(String id, Principal actor) {
        bloquearUsuario(id);
        protegerCuentaAdministradora(id, actor);
        comprobarPersonal(id, false);
        directorio.cerrarAsignacion(id, System.currentTimeMillis());
        directorio.archivarUsuario(id);
        return directorio(actor.getName());
    }

    @Transactional
    public Directorio asignarFaena(String id, AsignarFaena asignacion, Principal actor) {
        Cuenta operario = bloquearUsuario(id);
        if (!operario.rol().equals("OPERARIO")) throw invalido("Solo se puede asignar una faena a un operario.");
        Long vigente = directorio.asignacionVigente(id);
        if (!java.util.Objects.equals(vigente, asignacion.faenaId())) {
            long ahora = System.currentTimeMillis();
            if (asignacion.faenaId() != null && !bloquearFaena(asignacion.faenaId())) {
                throw invalido("La faena debe estar activa.");
            }
            directorio.cerrarAsignacion(id, ahora);
            if (asignacion.faenaId() != null) directorio.crearAsignacion(id, asignacion.faenaId(), ahora);
        }
        return directorio(actor.getName());
    }

    @Transactional
    public Directorio crearFaena(FaenaNueva nueva, Principal actor) {
        validarCoordenadas(nueva.datos());
        directorio.crearFaena(nueva);
        return directorio(actor.getName());
    }

    @Transactional
    public Directorio editarFaena(long id, DatosFaena datos, Principal actor) {
        bloquearFaena(id);
        validarCoordenadas(datos);
        directorio.editarFaena(id, datos);
        return directorio(actor.getName());
    }

    @Transactional
    public Directorio archivarFaena(long id, Principal actor) {
        bloquearFaena(id);
        directorio.archivarFaena(id);
        return directorio(actor.getName());
    }

    @Transactional
    public Directorio estadoFaena(long id, Estado estado, Principal actor) {
        bloquearFaena(id);
        directorio.estadoFaena(id, estado.activo());
        return directorio(actor.getName());
    }

    private Directorio directorio(String id) {
        Directorio datos = directorio.construirDirectorio(id);
        if (datos == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta no está activa.");
        return datos;
    }

    private void exigirAdministrador(String id) {
        String rol = directorio.rolActivo(id);
        if (rol == null || !rol.equals("ADMINISTRADOR")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Se requiere rol administrador.");
        }
    }

    private Cuenta bloquearUsuario(String id) {
        Cuenta cuenta = directorio.bloquearUsuario(id);
        if (cuenta == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe el usuario.");
        return cuenta;
    }

    private boolean bloquearFaena(long id) {
        Boolean activa = directorio.bloquearFaena(id);
        if (activa == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe la faena.");
        return activa;
    }

    private void comprobarSupervisor(String id, DatosUsuario datos) {
        if (datos.supervisorId() == null) return;
        if (datos.rol() != Rol.OPERARIO || id.equals(datos.supervisorId())) {
            throw invalido("El supervisor debe ser distinto del operario.");
        }
        Cuenta supervisor = bloquearUsuario(datos.supervisorId());
        if (!supervisor.rol().equals("SUPERVISOR") || !supervisor.activo()) {
            throw invalido("El supervisor debe estar activo.");
        }
    }

    private void comprobarPersonal(String id, boolean soloActivos) {
        if (directorio.contarPersonal(id, soloActivos) > 0) {
            throw conflicto("Reasigna primero a los operarios de este supervisor.");
        }
    }

    private void protegerCuentaAdministradora(String id, Principal actor) {
        if (id.equals(actor.getName())) throw conflicto("No puedes desactivar, archivar o cambiar el rol de tu cuenta.");
    }

    private void validarCoordenadas(DatosFaena datos) {
        Double lat = datos.latitud();
        Double lon = datos.longitud();
        if (lat == null && lon == null) return;
        if (lat == null || lon == null || !Double.isFinite(lat) || !Double.isFinite(lon)
                || Math.abs(lat) > 90 || Math.abs(lon) > 180) {
            throw invalido("Ingresa coordenadas válidas para la faena.");
        }
    }

    private ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, mensaje);
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }
}
