package lab.pedidos;

import lab.banco.BancoEmMemoria;
import lab.contratos.Evento;

public final class Pedidos {
    private final BancoEmMemoria banco;
    private int sequencia;

    public Pedidos(BancoEmMemoria banco) { this.banco = banco; }

    public Evento criar(boolean usarOutbox) {
        int numero = ++sequencia;
        Evento evento = new Evento("evt-" + numero, "PED-" + numero, "corr-" + numero, "PedidoCriado", 1);
        banco.gravar(evento, usarOutbox);
        return evento;
    }
}
