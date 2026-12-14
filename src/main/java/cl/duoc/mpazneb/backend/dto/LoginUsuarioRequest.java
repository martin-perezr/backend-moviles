package cl.duoc.mpazneb.backend.dto;

public record LoginUsuarioRequest(
    String alias,
    String clave
) {}