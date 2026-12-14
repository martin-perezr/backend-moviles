package cl.duoc.mpazneb.backend.controller;

import cl.duoc.mpazneb.backend.dto.ActualizarPerfilRequest;
import cl.duoc.mpazneb.backend.dto.LoginUsuarioRequest;
import cl.duoc.mpazneb.backend.dto.RegistroUsuarioRequest;
import cl.duoc.mpazneb.backend.dto.RestablecerClaveRequest;
import cl.duoc.mpazneb.backend.service.UsuarioServicio;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioServicio servicio;

    public UsuarioController(UsuarioServicio servicio) {
        this.servicio = servicio;
    }

    // REGISTRO DE DOCENTES
    @PostMapping("/registro")
    public ResponseEntity<?> registrar(
        @RequestBody RegistroUsuarioRequest solicitud
    ) {
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(servicio.registrar(
                solicitud.alias(),
                solicitud.clave()
            ));
    }

    // INICIO DE SESIÓN
    @PostMapping("/login")
    public ResponseEntity<?> ingresar(
        @RequestBody LoginUsuarioRequest solicitud
    ) {
        return ResponseEntity.ok(
            servicio.ingresar(
                solicitud.alias(),
                solicitud.clave()
            )
        );
    }

    // CONSULTAR PERFIL
    @GetMapping("/perfil")
    public ResponseEntity<?> obtenerPerfil(
        @RequestHeader("Authorization") String authorization
    ) {
        return ResponseEntity.ok(
            servicio.obtenerPerfil(extraerToken(authorization))
        );
    }

    // MODIFICAR PERFIL
    @PutMapping("/perfil")
    public ResponseEntity<?> actualizarPerfil(
        @RequestHeader("Authorization") String authorization,
        @RequestBody ActualizarPerfilRequest solicitud
    ) {
        return ResponseEntity.ok(
            servicio.actualizarPerfil(
                extraerToken(authorization),
                solicitud.alias(),
                solicitud.claveActual(),
                solicitud.nuevaClave()
            )
        );
    }

    // LISTAR USUARIOS: SOLO UTP
    @GetMapping
    public ResponseEntity<?> listarUsuarios(
        @RequestHeader("Authorization") String authorization
    ) {
        return ResponseEntity.ok(
            servicio.listarUsuarios(extraerToken(authorization))
        );
    }

    // RESTABLECER CONTRASEÑA: SOLO UTP
    @PutMapping("/{id}/clave")
    public ResponseEntity<?> restablecerClave(
        @RequestHeader("Authorization") String authorization,
        @PathVariable long id,
        @RequestBody RestablecerClaveRequest solicitud
    ) {
        servicio.restablecerClave(
            extraerToken(authorization),
            id,
            solicitud.nuevaClave()
        );

        return ResponseEntity.noContent().build();
    }

    // CERRAR SESIÓN
    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(
        @RequestHeader("Authorization") String authorization
    ) {
        servicio.cerrarSesion(extraerToken(authorization));
        return ResponseEntity.noContent().build();
    }

    private String extraerToken(String authorization) {
        if (authorization == null ||
            !authorization.regionMatches(
                true, 0, "Bearer ", 0, 7
            )) {
            throw new UsuarioServicio.ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "Token de autenticación requerido."
            );
        }

        String token = authorization.substring(7).trim();

        if (token.isBlank()) {
            throw new UsuarioServicio.ErrorUsuario(
                HttpStatus.UNAUTHORIZED,
                "Token de autenticación requerido."
            );
        }

        return token;
    }

    @ExceptionHandler(UsuarioServicio.ErrorUsuario.class)
    public ResponseEntity<?> manejarError(
        UsuarioServicio.ErrorUsuario error
    ) {
        return ResponseEntity
            .status(error.getEstado())
            .body(Map.of("error", error.getMessage()));
    }
}