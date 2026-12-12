package lab.broker;

import lab.contratos.Evento;
import java.util.*;

/** Broker didático: fan-out, uma entrega em voo por vez e relógio virtual. */
public final class Broker {
    public enum Fila { ESTOQUE, AVISOS }

    public record Entrega(Fila fila, Evento evento, int tentativa, int disponivelEm, boolean reprocessada) {}

    private final List<Entrega> fila = new ArrayList<>();
    private final List<Entrega> mortas = new ArrayList<>();
    private Entrega emVoo;

    public void publicar(Evento evento, int agora) {
        for (Fila destino : Fila.values()) fila.add(new Entrega(destino, evento, 1, agora, false));
    }

    public Optional<Entrega> receber(int agora) {
        if (emVoo != null) throw new IllegalStateException("Entrega anterior sem desfecho");
        for (var iterator = fila.iterator(); iterator.hasNext();) {
            Entrega candidata = iterator.next();
            if (candidata.disponivelEm() <= agora) {
                iterator.remove();
                emVoo = candidata;
                return Optional.of(candidata);
            }
        }
        return Optional.empty();
    }

    public void ack(Entrega entrega) { concluir(entrega); }

    public void reagendar(Entrega entrega, int quando) {
        concluir(entrega);
        fila.add(new Entrega(entrega.fila(), entrega.evento(), entrega.tentativa() + 1, quando, entrega.reprocessada()));
    }

    public void enviarDlq(Entrega entrega) {
        concluir(entrega);
        mortas.add(entrega);
    }

    public Optional<Entrega> reprocessar(int agora) {
        if (mortas.isEmpty()) return Optional.empty();
        Entrega anterior = mortas.remove(0);
        fila.add(new Entrega(anterior.fila(), anterior.evento(), 1, agora, true));
        return Optional.of(anterior);
    }

    private void concluir(Entrega entrega) {
        if (emVoo != entrega) throw new IllegalStateException("Entrega não está em voo");
        emVoo = null;
    }

    public List<Entrega> pendentes() { return List.copyOf(fila); }
    public List<Entrega> dlq() { return List.copyOf(mortas); }
}
