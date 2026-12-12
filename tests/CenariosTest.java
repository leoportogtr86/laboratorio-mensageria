import lab.simulador.Cenario;
import lab.simulador.Laboratorio;
import java.util.List;

class CenariosTest {
    public static void main(String[] args) {
        fluxoNormal();
        falhaTemporaria();
        dlqEReplay();
        ackPerdido();
        relayDuplicado();
        semOutbox();
        brokerIndisponivel();
        pedidosMisturados();
        System.out.println("8 testes de cenário passaram.");
    }

    private static Laboratorio novo(Cenario cenario) {
        Laboratorio lab = new Laboratorio();
        lab.criar(cenario);
        return lab;
    }

    private static void fluxoNormal() {
        var lab = novo(Cenario.NORMAL);
        checar(lab.estado().pedidos() == 1 && !lab.estado().outbox().get(0).enviada(), "commit com outbox");
        checar(lab.estado().fila().isEmpty(), "fila vazia antes do relay");
        lab.avancar();
        checar(lab.estado().outbox().get(0).enviada() && lab.estado().fila().size() == 2, "fanout");
        esgotar(lab);
        efeitos(lab, 1, 1);
        checar(contar(lab, "ACK") == 2, "ACK separado em cada fila");
    }

    private static void falhaTemporaria() {
        var lab = novo(Cenario.TRANSITORIA);
        esgotar(lab);
        efeitos(lab, 1, 1);
        checar(contar(lab, "NACK") == 2 && contar(lab, "RETRY") == 2, "duas falhas temporárias");
        var passos = lab.estado().linhaDoTempo().stream()
            .filter(p -> p.etapa().equals("estoque") && p.codigo().equals("ENTREGA"))
            .map(Laboratorio.Passo::tick).toList();
        checar(passos.equals(List.of(2, 4, 8)), "backoff virtual de 2 e 4 passos");
    }

    private static void dlqEReplay() {
        var lab = novo(Cenario.PERMANENTE);
        esgotar(lab);
        efeitos(lab, 0, 1);
        checar(lab.estado().dlq().size() == 1 && lab.estado().dlq().get(0).tentativa() == 3, "DLQ depois de três entregas");
        var original = lab.estado().dlq().get(0).evento();
        lab.reprocessar();
        checar(lab.estado().fila().size() == 1 && lab.estado().fila().get(0).evento().equals(original), "replay preserva ID e destino");
        esgotar(lab);
        efeitos(lab, 1, 1);
        checar(lab.estado().dlq().isEmpty(), "DLQ esvaziada");
    }

    private static void ackPerdido() {
        var lab = novo(Cenario.ACK_PERDIDO);
        lab.avancar();
        lab.avancar();
        efeitos(lab, 1, 0);
        checar(contar(lab, "ACK") == 0, "efeito veio antes do ACK");
        esgotar(lab);
        efeitos(lab, 1, 1);
        checar(contar(lab, "DUPLICATA_IGNORADA") == 1, "ACK perdido não duplica efeito");
    }

    private static void relayDuplicado() {
        var lab = novo(Cenario.RELAY_DUPLICADO);
        lab.avancar();
        checar(!lab.estado().outbox().get(0).enviada() && lab.estado().fila().size() == 2, "broker aceitou antes da baixa");
        lab.avancar();
        checar(lab.estado().outbox().get(0).enviada() && lab.estado().fila().size() == 4, "relay publica duas vezes");
        esgotar(lab);
        efeitos(lab, 1, 1);
        checar(contar(lab, "DUPLICATA_IGNORADA") == 2, "deduplicação independente");
    }

    private static void semOutbox() {
        var lab = novo(Cenario.SEM_OUTBOX);
        esgotar(lab);
        efeitos(lab, 0, 0);
        checar(lab.estado().pedidos() == 1 && lab.estado().outbox().isEmpty() && contar(lab, "EVENTO_PERDIDO") == 1,
            "commit sem mensagem recuperável");
    }

    private static void brokerIndisponivel() {
        var lab = novo(Cenario.BROKER_INDISPONIVEL);
        lab.avancar();
        checar(lab.estado().fila().isEmpty() && !lab.estado().outbox().get(0).enviada(), "outbox guarda publicação não aceita");
        esgotar(lab);
        efeitos(lab, 1, 1);
    }

    private static void pedidosMisturados() {
        var lab = novo(Cenario.TRANSITORIA);
        lab.criar(Cenario.NORMAL);
        esgotar(lab);
        efeitos(lab, 2, 2);
        checar(lab.estado().linhaDoTempo().stream().filter(p -> p.codigo().equals("NACK"))
            .allMatch(p -> p.evento().pedidoId().equals("PED-1")), "falha fica no primeiro pedido");
    }

    private static long contar(Laboratorio lab, String codigo) {
        return lab.estado().linhaDoTempo().stream().filter(p -> p.codigo().equals(codigo)).count();
    }

    private static void esgotar(Laboratorio lab) {
        for (int passo = 0; passo < 100 && lab.estado().podeAvancar(); passo++) lab.avancar();
        checar(!lab.estado().podeAvancar(), "o fluxo chegou a um estado estável");
    }

    private static void efeitos(Laboratorio lab, int estoque, int avisos) {
        checar(lab.estado().reservas() == estoque && lab.estado().avisos() == avisos, "contagem de efeitos");
    }

    private static void checar(boolean ok, String mensagem) {
        if (!ok) throw new AssertionError(mensagem);
    }
}
