package lab.banco;

import lab.contratos.Evento;
import java.util.*;

/** Simula transações e a restrição de unicidade do consumidor. Não é persistente. */
public final class BancoEmMemoria {
    public record Linha(Evento evento, boolean enviada) {}

    private final Map<String, Evento> pedidos = new LinkedHashMap<>();
    private final Map<String, Linha> outbox = new LinkedHashMap<>();
    private final Set<String> inbox = new HashSet<>();
    private int reservas;
    private int avisos;

    public synchronized void gravar(Evento evento, boolean usarOutbox) {
        if (pedidos.putIfAbsent(evento.pedidoId(), evento) != null) {
            throw new IllegalStateException("Pedido já existe");
        }
        if (usarOutbox) outbox.put(evento.id(), new Linha(evento, false));
    }

    public synchronized List<Linha> outbox() { return List.copyOf(outbox.values()); }

    public synchronized void marcarEnviada(Evento evento) {
        if (!outbox.containsKey(evento.id())) throw new IllegalArgumentException("Evento fora da outbox");
        outbox.put(evento.id(), new Linha(evento, true));
    }

    public synchronized boolean reservar(Evento evento) {
        if (!inbox.add("estoque:" + evento.id())) return false;
        reservas += evento.quantidade();
        return true;
    }

    public synchronized boolean avisar(Evento evento) {
        if (!inbox.add("avisos:" + evento.id())) return false;
        avisos++;
        return true;
    }

    public synchronized int pedidos() { return pedidos.size(); }
    public synchronized int reservas() { return reservas; }
    public synchronized int avisos() { return avisos; }
}
