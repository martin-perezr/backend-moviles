package cl.duoc.mpazneb.backend.dto;

public record ActualizarPerfilRequest(
    String alias,
    String claveActual,
    String nuevaClave
) {}