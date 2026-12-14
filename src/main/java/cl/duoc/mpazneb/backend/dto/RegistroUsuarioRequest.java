package cl.duoc.mpazneb.backend.dto;

public record RegistroUsuarioRequest(
    String alias,
    String clave
) {}