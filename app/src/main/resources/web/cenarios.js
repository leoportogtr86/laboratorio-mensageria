export const cenarios = {
  NORMAL: ['Fluxo normal', 'Veja a outbox publicar, duas filas receberem e cada consumidor confirmar com ACK.'],
  TRANSITORIA: ['Falha temporária', 'O estoque falha duas vezes. Observe o intervalo virtual aumentar de 2 para 4 passos.'],
  PERMANENTE: ['Falha permanente → DLQ', 'O estoque falha três vezes; Avisos segue normalmente. Corrija e reenvie só a entrega da DLQ.'],
  ACK_PERDIDO: ['ACK perdido', 'O estoque grava a reserva, mas o ACK não chega. Veja a reentrega sem nova reserva.'],
  RELAY_DUPLICADO: ['Publicação duplicada', 'O relay para depois de publicar e antes de marcar a outbox. As duas filas recebem duplicatas.'],
  SEM_OUTBOX: ['Envio direto sem outbox', 'O pedido é gravado, mas o envio direto falha. Compare com Broker indisponível.'],
  BROKER_INDISPONIVEL: ['Broker indisponível', 'Na primeira tentativa o broker não aceita. A outbox guarda o evento até o próximo passo.'],
};
