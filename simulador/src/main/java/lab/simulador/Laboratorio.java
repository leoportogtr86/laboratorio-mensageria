package lab.simulador;

import lab.banco.BancoEmMemoria;
import lab.broker.Broker;
import lab.broker.Broker.Entrega;
import lab.consumidores.Consumidores;
import lab.contratos.Evento;
import lab.pedidos.Pedidos;
import java.util.*;

/** Orquestra os blocos e produz uma trilha de estudo. Cada passo é determinístico. */
public final class Laboratorio {
    private static final int MAX_PEDIDOS = 50;
    private static final int MAX_TENTATIVAS = 3;

    public record Passo(int numero, int tick, String etapa, String codigo, String detalhe, Evento evento) {}
    public record Estado(int tick, int pedidos, int reservas, int avisos, boolean podeAvancar,
                         List<BancoEmMemoria.Linha> outbox, List<Entrega> fila, List<Entrega> dlq,
                         List<Passo> linhaDoTempo) {}

    private final BancoEmMemoria banco = new BancoEmMemoria();
    private final Broker broker = new Broker();
    private final Pedidos pedidos = new Pedidos(banco);
    private final Consumidores consumidores = new Consumidores(banco);
    private final Map<String, Cenario> cenarios = new HashMap<>();
    private final Set<String> falhasRelay = new HashSet<>();
    private final List<Passo> passos = new ArrayList<>();
    private int tick;

    public void criar(Cenario cenario) {
        if (banco.pedidos() >= MAX_PEDIDOS) throw new IllegalStateException("Limite de 50 pedidos. Reinicie o laboratório.");
        boolean usarOutbox = cenario != Cenario.SEM_OUTBOX;
        Evento evento = pedidos.criar(usarOutbox);
        cenarios.put(evento.id(), cenario);
        registrar("pedidos", "COMMIT", usarOutbox
            ? "Pedido e linha da outbox gravados juntos, na mesma transação simulada."
            : "Pedido gravado sozinho, sem uma linha na outbox.", evento);
        if (!usarOutbox) registrar("broker", "EVENTO_PERDIDO",
            "O envio direto falhou depois do commit. O pedido existe, mas não há evento pendente para recuperar.", evento);
    }

    public void avancar() {
        if (!temTrabalho()) return;
        tick++;
        var proxima = banco.outbox().stream().filter(linha -> !linha.enviada()).findFirst();
        if (proxima.isPresent()) {
            publicar(proxima.get().evento());
            return;
        }
        Optional<Entrega> entrega = broker.receber(tick);
        if (entrega.isPresent()) {
            consumir(entrega.get());
            return;
        }
        registrar("broker", "ESPERA", "O relógio avançou. O retry está no intervalo de espera.", null);
    }

    private void publicar(Evento evento) {
        var cenario = cenarios.get(evento.id());
        if (cenario == Cenario.BROKER_INDISPONIVEL && falhasRelay.add(evento.id())) {
            registrar("outbox", "BROKER_OFFLINE", "O broker não aceitou o evento. A outbox continua pendente; o relay pode tentar de novo.", evento);
            return;
        }
        broker.publicar(evento, tick);
        registrar("broker", "FANOUT", "O broker aceitou o evento e colocou uma cópia na fila Estoque e outra na fila Avisos.", evento);
        if (cenario == Cenario.RELAY_DUPLICADO && falhasRelay.add(evento.id())) {
            registrar("outbox", "RELAY_INTERROMPIDO", "O relay parou antes de marcar a linha como enviada. A próxima publicação usará o mesmo eventId.", evento);
            return;
        }
        banco.marcarEnviada(evento);
        registrar("outbox", "OUTBOX_ENVIADA", "O relay marcou a linha como enviada após a aceitação pelo broker. Isso não é o ACK do consumidor.", evento);
    }

    private void consumir(Entrega entrega) {
        Evento evento = entrega.evento();
        String etapa = entrega.fila() == Broker.Fila.ESTOQUE ? "estoque" : "avisos";
        Cenario cenario = entrega.reprocessada() || entrega.fila() != Broker.Fila.ESTOQUE
            ? Cenario.NORMAL : cenarios.get(evento.id());
        int tentativa = entrega.tentativa();
        registrar(etapa, "ENTREGA", "Fila " + etapa + " · tentativa " + tentativa + ".", evento);
        if (cenario == Cenario.PERMANENTE || (cenario == Cenario.TRANSITORIA && tentativa < MAX_TENTATIVAS)) {
            registrar(etapa, "NACK", "Falha antes de gravar o efeito. A entrega não recebeu ACK.", evento);
            if (tentativa >= MAX_TENTATIVAS) {
                broker.enviarDlq(entrega);
                registrar("broker", "DLQ", "Limite de 3 tentativas: estoque foi para a DLQ. A fila Avisos é independente.", evento);
            } else {
                reagendar(entrega);
            }
            return;
        }
        boolean aplicado = consumidores.aplicar(entrega.fila(), evento);
        registrar(etapa, aplicado ? "EFEITO_GRAVADO" : "DUPLICATA_IGNORADA", aplicado
            ? "Efeito e chave de idempotência gravados juntos no banco simulado."
            : "Este consumidor já tem a chave de idempotência. O efeito não foi repetido.", evento);
        if (cenario == Cenario.ACK_PERDIDO && tentativa == 1) {
            registrar(etapa, "ACK_PERDIDO", "O efeito foi gravado, mas o broker não recebeu o ACK. Pode entregar o mesmo evento outra vez.", evento);
            reagendar(entrega);
            return;
        }
        broker.ack(entrega);
        registrar(etapa, "ACK", "Consumidor confirmou a entrega ao broker.", evento);
    }

    private void reagendar(Entrega entrega) {
        int atraso = 1 << entrega.tentativa(); // 2, 4 passos virtuais
        broker.reagendar(entrega, tick + atraso);
        registrar("broker", "RETRY", "A tentativa " + (entrega.tentativa() + 1) + " fica disponível no passo " + (tick + atraso) + ".", entrega.evento());
    }

    public void reprocessar() {
        broker.reprocessar(tick).ifPresent(entrega -> registrar("broker", "REPLAY",
            "O operador corrigiu a causa simulada. Só a fila que falhou recebe de novo o mesmo eventId.", entrega.evento()));
    }

    public Estado estado() {
        return new Estado(tick, banco.pedidos(), banco.reservas(), banco.avisos(), temTrabalho(),
            banco.outbox(), broker.pendentes(), broker.dlq(), List.copyOf(passos));
    }

    private boolean temTrabalho() {
        return !broker.pendentes().isEmpty() || banco.outbox().stream().anyMatch(linha -> !linha.enviada());
    }

    private void registrar(String etapa, String codigo, String detalhe, Evento evento) {
        passos.add(new Passo(passos.size() + 1, tick, etapa, codigo, detalhe, evento));
    }
}
