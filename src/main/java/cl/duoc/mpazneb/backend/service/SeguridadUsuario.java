package cl.duoc.mpazneb.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

public final class SeguridadUsuario {

    private static final SecureRandom RANDOM = new SecureRandom();

    private SeguridadUsuario() {}

    public static String nuevaSal() {
        return generarHex(16);
    }

    public static String nuevoToken() {
        return generarHex(32);
    }

    private static String generarHex(int bytes) {
        byte[] valor = new byte[bytes];
        RANDOM.nextBytes(valor);
        return HexFormat.of().formatHex(valor);
    }

    // Compatible con Hash.sha256() de Android.
    public static String sha256(String clave, String sal) {
        return calcularHash(sal + clave);
    }

    public static String hashToken(String token) {
        return calcularHash(token);
    }

    public static boolean verificarClave(
        String clave,
        String sal,
        String hashGuardado
    ) {
        String calculado = sha256(clave, sal);

        return MessageDigest.isEqual(
            calculado.getBytes(StandardCharsets.UTF_8),
            hashGuardado.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String calcularHash(String valor) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                digest.digest(valor.getBytes(StandardCharsets.UTF_8))
            );

        } catch (Exception e) {
            throw new IllegalStateException(
                "No se pudo calcular el hash.",
                e
            );
        }
    }
}