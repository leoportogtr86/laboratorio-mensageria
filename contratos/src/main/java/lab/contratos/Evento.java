package lab.contratos;

/** Identidade estável: as tentativas não criam um evento novo. */
public record Evento(String id, String pedidoId, String correlationId, String tipo, int quantidade) {}
