package cl.duoc.mpazneb.backend.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class UsuarioRepositorio {

    public record UsuarioDto(
        long id,
        String alias,
        String rol,
        boolean activo,
        Long ultimoAcceso
    ) {}

    public record Credenciales(
        UsuarioDto usuario,
        String hashClave,
        String sal
    ) {}

    private final JdbcTemplate jdbc;

    public UsuarioRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Long obtenerUltimoAcceso(ResultSet rs)
            throws SQLException {
        long valor = rs.getLong("ultimoAcceso");
        return rs.wasNull() ? null : valor;
    }

    private static final RowMapper<UsuarioDto> MAPPER = (rs, i) ->
        new UsuarioDto(
            rs.getLong("id"),
            rs.getString("alias"),
            rs.getString("rol"),
            rs.getInt("activo") == 1,
            obtenerUltimoAcceso(rs)
        );

    private static final RowMapper<Credenciales> CREDENCIALES_MAPPER =
        (rs, i) -> new Credenciales(
            new UsuarioDto(
                rs.getLong("id"),
                rs.getString("alias"),
                rs.getString("rol"),
                rs.getInt("activo") == 1,
                obtenerUltimoAcceso(rs)
            ),
            rs.getString("hashClave"),
            rs.getString("sal")
        );

    public List<UsuarioDto> listar() {
        return jdbc.query(
            "SELECT id, alias, rol, activo, ultimoAcceso " +
            "FROM usuarios ORDER BY alias",
            MAPPER
        );
    }

    public Optional<UsuarioDto> buscarPorId(long id) {
        return jdbc.query(
            "SELECT id, alias, rol, activo, ultimoAcceso " +
            "FROM usuarios WHERE id = ?",
            MAPPER,
            id
        ).stream().findFirst();
    }
    public Optional<Credenciales> buscarCredencialesPorId(long id) {
    return jdbc.query(
        "SELECT id, alias, rol, activo, ultimoAcceso, hashClave, sal " +
        "FROM usuarios WHERE id = ?",
        CREDENCIALES_MAPPER,
        id
    ).stream().findFirst();
}

    public boolean aliasUsadoPorOtro(String alias, long id) {
        Integer cantidad = jdbc.queryForObject(
            "SELECT COUNT(*) FROM usuarios WHERE alias = ? AND id != ?",
            Integer.class,
            alias.trim(),
            id
        );

        return cantidad != null && cantidad > 0;
    }

    public Optional<Credenciales> buscarCredenciales(String alias) {
        return jdbc.query(
            "SELECT id, alias, rol, activo, ultimoAcceso, hashClave, sal " +
            "FROM usuarios WHERE alias = ?",
            CREDENCIALES_MAPPER,
            alias.trim()
        ).stream().findFirst();
    }

    public boolean existeAlias(String alias) {
        Integer cantidad = jdbc.queryForObject(
            "SELECT COUNT(*) FROM usuarios WHERE alias = ?",
            Integer.class,
            alias.trim()
        );
        return cantidad != null && cantidad > 0;
    }

    public long crear(
        String alias,
        String rol,
        String hashClave,
        String sal
    ) {
        Long id = jdbc.queryForObject(
            "INSERT INTO usuarios " +
            "(alias, rol, hashClave, sal, activo) " +
            "VALUES (?, ?, ?, ?, 1) RETURNING id",
            Long.class,
            alias.trim(),
            rol,
            hashClave,
            sal
        );

        if (id == null) {
            throw new IllegalStateException(
                "No se pudo crear el usuario."
            );
        }

        return id;
    }

    public void actualizarAlias(long id, String alias) {
        jdbc.update(
            "UPDATE usuarios SET alias = ? WHERE id = ?",
            alias.trim(),
            id
        );
    }

    public void actualizarClave(
        long id,
        String hashClave,
        String sal
    ) {
        jdbc.update(
            "UPDATE usuarios SET hashClave = ?, sal = ? WHERE id = ?",
            hashClave,
            sal,
            id
        );
    }

    public void actualizarRol(long id, String rol) {
        jdbc.update(
            "UPDATE usuarios SET rol = ? WHERE id = ?",
            rol,
            id
        );
    }

    public void actualizarEstado(long id, boolean activo) {
        jdbc.update(
            "UPDATE usuarios SET activo = ? WHERE id = ?",
            activo ? 1 : 0,
            id
        );
    }

    public void registrarAcceso(long id, long fecha) {
        jdbc.update(
            "UPDATE usuarios SET ultimoAcceso = ? WHERE id = ?",
            fecha,
            id
        );
    }
        public void crearSesion(
        long usuarioId,
        String tokenHash,
        long creadaEn,
        long venceEn
    ) {
        jdbc.update(
            "INSERT INTO sesiones (usuarioId, tokenHash, creadaEn, venceEn) " +
            "VALUES (?, ?, ?, ?)",
            usuarioId,
            tokenHash,
            creadaEn,
            venceEn
        );
    }

    public Optional<Long> buscarUsuarioPorToken(
        String tokenHash,
        long ahora
    ) {
        return jdbc.query(
            "SELECT s.usuarioId FROM sesiones s " +
            "INNER JOIN usuarios u ON u.id = s.usuarioId " +
            "WHERE s.tokenHash = ? AND s.venceEn > ? AND u.activo = 1",
            (rs, rowNum) -> rs.getLong("usuarioId"),
            tokenHash,
            ahora
        ).stream().findFirst();
    }

    public int revocarSesion(String tokenHash) {
        return jdbc.update(
            "DELETE FROM sesiones WHERE tokenHash = ?",
            tokenHash
        );
    }

    public int revocarSesionesUsuario(long usuarioId) {
        return jdbc.update(
            "DELETE FROM sesiones WHERE usuarioId = ?",
            usuarioId
        );
    }

    public int limpiarSesionesVencidas(long ahora) {
        return jdbc.update(
            "DELETE FROM sesiones WHERE venceEn <= ?",
            ahora
        );
    }
}