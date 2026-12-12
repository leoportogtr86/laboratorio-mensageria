# Trilha de mensageria

Faça cada exercício antes de ler a última coluna. Use **Reiniciar** entre os cenários para comparar os contadores.

| Experimento | Pergunta para investigar | O que observar |
| --- | --- | --- |
| 1. Fluxo normal | Se eu gravar o pedido e não avançar, alguém recebeu o evento? | Não. O pedido e a outbox foram gravados, mas o relay não publicou. Após a publicação, as filas Estoque e Avisos avançam separadamente. |
| 2. Falha temporária | Avisos precisa esperar o Estoque se recuperar? | Não. O Estoque recebe duas falhas antes do sucesso; há intervalos virtuais de 2 e 4 passos. Avisos recebe e confirma de forma independente. |
| 3. Falha permanente | Por que não tentar para sempre? | Após três entregas para Estoque, essa entrega vai para a DLQ. Ao corrigir e reenviar, o mesmo ID volta só à fila Estoque. |
| 4. ACK perdido | A reserva foi gravada antes de o broker confirmar o fim da entrega? | Sim. A segunda entrega consulta a chave de idempotência. A reserva continua em 1. |
| 5. Publicação duplicada | E se o relay parar depois de publicar, mas antes de marcar a linha? | A outbox fica pendente, repete a publicação com o mesmo ID e cada consumidor aplica o efeito só uma vez. |
| 6. Envio direto sem outbox | O que sobra quando a gravação funciona e o envio falha? | Um pedido no banco, nenhum efeito nos consumidores e nada para o relay recuperar. |
| 7. Broker indisponível | Com outbox, a mesma falha perde o evento? | Não neste modelo. A linha continua pendente; o relay publica no segundo passo. |

## Glossário prático

- **Produtor:** cria ou publica a mensagem. **Broker:** aceita e roteia a publicação. **Consumidor:** lê e aplica o efeito.
- **Fila:** guarda entregas aguardando consumidores. **Fan-out:** a mesma publicação é roteada para várias filas; não é igual a ter vários workers disputando uma fila.
- **ACK:** confirmação de processamento enviada pelo consumidor. **NACK:** resposta negativa. Um *publisher confirm* é outra confirmação, do broker para o publicador, e não diz que um consumidor processou o evento.
- **Retry e backoff:** nova tentativa e o intervalo entre tentativas. Neste laboratório o relógio é um contador, não tempo de rede.
- **DLQ:** fila de mensagens/entregas que não devem seguir no fluxo normal sem inspeção. O exercício simula a correção antes do reenvio; reenviar repetidamente sem corrigir a causa não é solução.
- **Idempotência:** processar uma duplicata sem repetir o efeito. Aqui a chave é `consumidor + evento.id`, gravada junto do efeito. O `correlationId` serve para rastrear, e não deve substituir a identidade do evento para deduplicar.
- **Transactional Outbox:** gravar o dado de domínio e a mensagem pendente na mesma transação; um relay publica depois. Esta separação evita a lacuna do envio direto, mas não elimina duplicatas. Uma tabela que registra apenas os erros de envio depois do fato não é, por si só, uma outbox transacional.
- **Ao menos uma vez:** reentrega pode acontecer; aqui a prática é lidar com duplicatas, não prometer *exactly once*. Ordenação global e garantias de durabilidade não são simuladas.

## Exercícios de código

1. No simulador, faça o limite de retry depender da fila. Escreva um teste provando que alterar Estoque não altera Avisos.
2. No broker, modele dois consumidores competindo pela mesma fila; compare com as duas filas atuais. O que muda na quantidade de efeitos?
3. Troque as coleções por SQLite ou H2, mantendo pedido e outbox na mesma transação e a unicidade da inbox. Crie um teste que reinicia o processo.
4. Em uma etapa separada, troque o broker simulado por RabbitMQ ou Artemis e compare ACK, confirmações do publicador, configuração de DLQ, perda de conexão e redelivery. Refaça os testes; não suponha que o mesmo relógio ou ordem valha no broker real.
5. Modele um evento novo (`ReservaConfirmada`) correlacionado ao mesmo pedido, com outro ID. Pense em por que o novo tipo não deve ser engolido pela deduplicação.

## Referências

- [RabbitMQ: acknowledgements e publisher confirms](https://www.rabbitmq.com/docs/confirms)
- [RabbitMQ: confiabilidade e reentregas](https://www.rabbitmq.com/docs/reliability)
- [RabbitMQ: dead lettering](https://www.rabbitmq.com/docs/dlx)
- [Chris Richardson: Transactional Outbox](https://microservices.io/patterns/data/transactional-outbox)
- [Apache Maven: guia multimódulo](https://maven.apache.org/guides/mini/guide-multiple-modules.html)
