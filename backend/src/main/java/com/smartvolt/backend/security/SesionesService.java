package com.smartvolt.backend.security;

import com.smartvolt.backend.repository.SesionRepository;
import com.smartvolt.backend.repository.SesionRepository.Acceso;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Emite tokens aleatorios y valida sus permisos; el token plano solo se entrega al cliente. */
@Service
public class SesionesService {
    private static final long DURACION_MS = Duration.ofDays(30).toMillis();
    private final SesionRepository sesiones;
    private final SecureRandom random = new SecureRandom();

    public SesionesService(SesionRepository sesiones) {
        this.sesiones = sesiones;
    }

    public String emitir(String usuario, String alcance) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        long ahora = System.currentTimeMillis();
        sesiones.eliminarVencidas(ahora);
        sesiones.guardar(hash(token), usuario, ahora + DURACION_MS, alcance);
        return token;
    }

    public Optional<Acceso> validar(String token, boolean envio) {
        return sesiones.buscarAcceso(hash(token), System.currentTimeMillis(), envio);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
