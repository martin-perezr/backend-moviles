package cl.duoc.mpazneb.backend.service;

import cl.duoc.mpazneb.backend.repository.UsuarioRepositorio;
import cl.duoc.mpazneb.backend.repository.UsuarioRepositorio.UsuarioDto;
import cl.duoc.mpazneb.backend.repository.UsuarioRepositorio.Credenciales;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class UsuarioServicio {

    private static final long DURACION_SESION = 12 * 60 * 60 * 1000L;

    public record RespuestaSesion(
        UsuarioDto usuario,
        String token,
        long venceEn
    ) {}

    public static class ErrorUsuario extends RuntimeException {
        private final HttpStatus estado;

        public ErrorUsuario(HttpStatus estado, String mensaje) {
            super(mensaje);
            this.estado = estado;
        }

        public HttpStatus getEstado() {
            return estado;
        }
    }

    private final UsuarioRepositorio repositorio;

    public UsuarioServicio(UsuarioRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    // ---------------- REGISTRO ----------------

    public RespuestaSesion registrar(String alias, String clave) {
        validarAlias(alias);
        validarClave(clave);

        String aliasLimpio = alias.trim();

        if (repositorio.existeAlias(aliasLimpio)) {
            throw new ErrorUsuario(
                HttpStatus.CONFLICT,
                "Este alias ya está registrado."
            );
        }

        String sal = SeguridadUsuario.nuevaSal();
        String hash = SeguridadUsuario.sha256(clave, sal);

        try {
            long id = repositorio.crear(
                aliasLimpio,
                "DOCENTE",
                hash,
                sal
            );

            return crearSesion(id);

        } catch (DuplicateKeyException e) {
            throw new ErrorUsuario(
                HttpStatus.CONFLICT,
                "Este alias ya está registrado."
            );
        }
    }

    // ---------------- INICIO DE SESIÓN ----------------

    public RespuestaSesion ingresar(String alias, String clave) {
        if (alias == null || clave == null) {
            throw new ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "Alias o contraseña incorrectos."
            );
        }

        Credenciales credenciales = repositorio
            .buscarCredenciales(alias.trim())
            .orElseThrow(() -> new ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "Alias o contraseña incorrectos."
            ));

        UsuarioDto usuario = credenciales.usuario();

        if (!usuario.activo()) {
            throw new ErrorUsuario(
                HttpStatus.FORBIDDEN,
                "La cuenta está desactivada."
            );
        }

        if (!SeguridadUsuario.verificarClave(
            clave,
            credenciales.sal(),
            credenciales.hashClave()
        )) {
            throw new ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "Alias o contraseña incorrectos."
            );
        }

        long ahora = System.currentTimeMillis();

        repositorio.limpiarSesionesVencidas(ahora);
        repositorio.registrarAcceso(usuario.id(), ahora);

        return crearSesion(usuario.id());
    }

    // ---------------- PERFIL ----------------

    public UsuarioDto obtenerPerfil(String token) {
        return usuarioDesdeToken(token);
    }

    public UsuarioDto actualizarPerfil(
        String token,
        String alias,
        String claveActual,
        String nuevaClave
    ) {
        UsuarioDto usuario = usuarioDesdeToken(token);

        validarAlias(alias);

        Credenciales credenciales = repositorio
            .buscarCredencialesPorId(usuario.id())
            .orElseThrow(() -> new ErrorUsuario(
                HttpStatus.NOT_FOUND,
                "No se encontró el usuario."
            ));

        if (claveActual == null || !SeguridadUsuario.verificarClave(
            claveActual,
            credenciales.sal(),
            credenciales.hashClave()
        )) {
            throw new ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "La contraseña actual es incorrecta."
            );
        }

        String aliasLimpio = alias.trim();

        if (repositorio.aliasUsadoPorOtro(aliasLimpio, usuario.id())) {
            throw new ErrorUsuario(
                HttpStatus.CONFLICT,
                "Ese alias ya está registrado."
            );
        }

        repositorio.actualizarAlias(usuario.id(), aliasLimpio);

        if (nuevaClave != null && !nuevaClave.isBlank()) {
            validarClave(nuevaClave);

            String sal = SeguridadUsuario.nuevaSal();
            String hash = SeguridadUsuario.sha256(nuevaClave, sal);

            repositorio.actualizarClave(usuario.id(), hash, sal);

            // Conserva la sesión actual y revoca las demás.
            long ahora = System.currentTimeMillis();
            repositorio.revocarSesionesUsuario(usuario.id());
            repositorio.crearSesion(
                usuario.id(),
                SeguridadUsuario.hashToken(token),
                ahora,
                ahora + DURACION_SESION
            );
        }

        return repositorio.buscarPorId(usuario.id()).orElseThrow();
    }

    // ---------------- ADMINISTRACIÓN UTP ----------------

    public List<UsuarioDto> listarUsuarios(String token) {
        exigirUtp(token);
        return repositorio.listar();
    }

    public void restablecerClave(
        String token,
        long usuarioId,
        String nuevaClave
    ) {
        exigirUtp(token);
        validarClave(nuevaClave);

        Credenciales usuario = repositorio
            .buscarCredencialesPorId(usuarioId)
            .orElseThrow(() -> new ErrorUsuario(
                HttpStatus.NOT_FOUND,
                "No se encontró el usuario."
            ));

        String sal = SeguridadUsuario.nuevaSal();
        String hash = SeguridadUsuario.sha256(nuevaClave, sal);

        repositorio.actualizarClave(usuarioId, hash, sal);

        // Obliga al usuario a iniciar sesión nuevamente.
        repositorio.revocarSesionesUsuario(usuario.usuario().id());
    }

    // ---------------- CERRAR SESIÓN ----------------

    public void cerrarSesion(String token) {
        if (token == null || token.isBlank()) {
            throw new ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "Token no válido."
            );
        }

        repositorio.revocarSesion(
            SeguridadUsuario.hashToken(token)
        );
    }

    // ---------------- VALIDACIONES INTERNAS ----------------

    private RespuestaSesion crearSesion(long usuarioId) {
        long ahora = System.currentTimeMillis();
        long venceEn = ahora + DURACION_SESION;

        String token = SeguridadUsuario.nuevoToken();
        String tokenHash = SeguridadUsuario.hashToken(token);

        repositorio.crearSesion(
            usuarioId,
            tokenHash,
            ahora,
            venceEn
        );

        UsuarioDto usuario = repositorio.buscarPorId(usuarioId)
            .orElseThrow(() -> new ErrorUsuario(
                HttpStatus.NOT_FOUND,
                "No se encontró el usuario."
            ));

        return new RespuestaSesion(usuario, token, venceEn);
    }

    private UsuarioDto usuarioDesdeToken(String token) {
        if (token == null || token.isBlank()) {
            throw new ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "Debes iniciar sesión."
            );
        }

        long ahora = System.currentTimeMillis();

        long usuarioId = repositorio
            .buscarUsuarioPorToken(
                SeguridadUsuario.hashToken(token),
                ahora
            )
            .orElseThrow(() -> new ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "La sesión no es válida o ha vencido."
            ));

        return repositorio.buscarPorId(usuarioId)
            .orElseThrow(() -> new ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "La cuenta no existe."
            ));
    }

    private void exigirUtp(String token) {
        UsuarioDto usuario = usuarioDesdeToken(token);

        if (!"ADMIN".equals(usuario.rol())) {
            throw new ErrorUsuario(
                HttpStatus.FORBIDDEN,
                "Solo UTP puede administrar usuarios."
            );
        }
    }

    private void validarAlias(String alias) {
        if (alias == null || alias.isBlank()) {
            throw new ErrorUsuario(
                HttpStatus.BAD_REQUEST,
                "Ingresa tu alias."
            );
        }

        String limpio = alias.trim();

        if (limpio.length() < 4 || limpio.length() > 20 ||
            limpio.chars().anyMatch(Character::isWhitespace)) {
            throw new ErrorUsuario(
                HttpStatus.BAD_REQUEST,
                "El alias debe tener entre 4 y 20 caracteres, sin espacios."
            );
        }
    }

    private void validarClave(String clave) {
        if (clave == null || clave.length() < 6 ||
            clave.chars().noneMatch(Character::isLetter) ||
            clave.chars().noneMatch(Character::isDigit)) {
            throw new ErrorUsuario(
                HttpStatus.BAD_REQUEST,
                "La contraseña debe tener al menos 6 caracteres y combinar letras y números."
            );
        }
    }
}