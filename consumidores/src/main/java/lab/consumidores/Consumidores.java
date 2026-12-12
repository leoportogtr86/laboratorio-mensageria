package lab.consumidores;

import lab.banco.BancoEmMemoria;
import lab.broker.Broker;
import lab.contratos.Evento;

public final class Consumidores {
    private final BancoEmMemoria banco;

    public Consumidores(BancoEmMemoria banco) { this.banco = banco; }

    /** true significa que aplicamos o efeito agora; false significa duplicata. */
    public boolean aplicar(Broker.Fila fila, Evento evento) {
        return switch (fila) {
            case ESTOQUE -> banco.reservar(evento);
            case AVISOS -> banco.avisar(evento);
        };
    }
}
