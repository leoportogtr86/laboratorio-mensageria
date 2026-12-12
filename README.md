# Laboratório de Mensageria

Um monorepo Java para descobrir **o que acontece entre gravar um pedido e confirmar a entrega de uma mensagem**. Dá para interromper o fluxo, observar a fila e ver um evento ser entregue duas vezes sem reservar estoque duas vezes.

![Painel do laboratório com um pedido de exemplo, timeline e JSON selecionado](docs/painel.jpg)

## Ligue o laboratório

Requisitos: **JDK 17 ou superior** e **Maven 3.6.3 ou superior**. Sem Docker, RabbitMQ instalado, banco externo, conta ou chave de API. A primeira compilação Maven pode precisar de internet para baixar plugins.

```bash
git clone https://github.com/leoportogtr86/laboratorio-mensageria.git
cd laboratorio-mensageria
mvn package
java -jar app/target/app-1.0.0.jar
```

Abra **http://127.0.0.1:8080**. Os mesmos comandos funcionam no PowerShell. Se a porta estiver ocupada, passe outra: `java -jar app/target/app-1.0.0.jar 8081`.

No macOS, Linux ou WSL, a alternativa sem Maven e sem rede é `bash scripts/compilar.sh`, seguida do mesmo comando `java -jar`. O script compila os sete módulos separadamente com o JDK.

## Faça o primeiro experimento

1. Escolha **Fluxo normal** e clique em **Criar pedido**. O pedido e sua linha na outbox existem, mas nenhuma fila recebeu a mensagem ainda.
2. Clique **Próximo passo**. O relay publica e o broker cria duas entregas, uma em Estoque e outra em Avisos.
3. Avance mais duas vezes. Cada consumidor grava seu efeito e confirma a entrega com um **ACK**.
4. Clique no nome de um evento na timeline. Compare o `id` e o `correlationId` entre a publicação e as entregas. É a mesma mensagem lógica em duas filas.
5. Troque o cenário para **ACK perdido**, crie outro pedido e avance. No segundo recebimento do Estoque, procure `DUPLICATA_IGNORADA` e confira que o contador não aumenta.

O seletor de cenário só afeta **novos pedidos**. O filtro **Pedido** não muda os contadores globais. Reiniciar limpa a sessão; fechar o servidor também. Duas abas do mesmo servidor compartilham o laboratório.

## O mapa do código

| Módulo | Responsabilidade |
| --- | --- |
| [contratos](contratos/) | Evento Java com identificador, tipo e ID de correlação |
| [pedidos](pedidos/) | Produtor: cria o pedido e seu evento |
| [banco](banco/) | Transação simulada, outbox e chaves de idempotência por consumidor |
| [broker](broker/) | Duas filas, entrega em voo, ACK, reagendamento e DLQ |
| [consumidores](consumidores/) | Aplica a reserva de estoque e registra o aviso simulado |
| [simulador](simulador/) | Orquestra o relay da outbox, o relógio virtual e as falhas; gera a timeline |
| [app](app/) | Servidor HTTP local e painel HTML/CSS/JS, servido pelo próprio Java |

```text
Pedidos → Banco (pedido + outbox)
              ↓ relay lê pendentes
            Broker
              ├── fila Estoque → reserva → ACK
              └── fila Avisos  → registro de aviso → ACK
                   Em caso de falha: retry → DLQ se esgotar
```

Acesse a [trilha de estudos](docs/trilha.md) para os sete experimentos, perguntas e próximos passos.

## Validação

Depois da compilação, execute a bateria de testes:

```bash
java -cp app/target/app-1.0.0.jar tests/CenariosTest.java
```

Os testes exercitam o Java que o painel usa: fluxo normal, backoff, reenvio da DLQ, duplicatas, indisponibilidade e falha sem outbox. O painel também é servido localmente; **GitHub Pages não executa o servidor Java**.

**Escopo:** é um simulador determinístico em memória, não um broker AMQP, banco durável ou sistema distribuído. Não mede latência nem prova garantias de produção. A publicação e a confirmação do consumidor são passos distintos; o cenário de falha em memória não mata o processo Java.
