const id = (nome) => document.getElementById(nome);

function elemento(tag, texto, classe) {
  const no = document.createElement(tag);
  if (texto != null) no.textContent = texto;
  if (classe) no.className = classe;
  return no;
}

export function criarPainel() {
  const filtro = id('filtro');
  let estado;
  let selecao;

  function mostrarEvento(passo) {
    selecao = passo;
    const etapa = ['estoque', 'avisos'].includes(passo?.etapa) ? 'consumidores' : passo?.etapa;
    document.querySelectorAll('[data-etapa]').forEach((no) => no.classList.toggle('ativa', no.dataset.etapa === etapa));
    document.querySelectorAll('[data-passo]').forEach((no) => {
      no.setAttribute('aria-pressed', String(Number(no.dataset.passo) === passo?.numero));
    });
    id('selecionado').textContent = passo
      ? `#${passo.numero} · ${passo.etapa} · ${passo.evento?.correlationId ?? 'relógio'}`
      : 'Nenhum evento selecionado.';
    id('payload').textContent = passo?.evento ? JSON.stringify(passo.evento, null, 2) : '—';
  }

  function renderizarTimeline(seguir) {
    const visiveis = estado.linhaDoTempo.filter((passo) => !filtro.value || passo.evento?.pedidoId === filtro.value);
    id('vazio').hidden = visiveis.length > 0;
    id('timeline').replaceChildren(...visiveis.map((passo) => {
      const linha = elemento('tr');
      const numero = elemento('td', null, 'numero');
      numero.append(elemento('span', passo.numero));
      const acao = elemento('button', passo.codigo, 'codigo');
      acao.type = 'button';
      acao.dataset.passo = passo.numero;
      acao.setAttribute('aria-label', `Inspecionar #${passo.numero}: ${passo.codigo}`);
      acao.addEventListener('click', () => mostrarEvento(passo));
      const evento = elemento('td');
      evento.append(acao);
      linha.append(numero, elemento('td', passo.tick), evento, elemento('td', passo.detalhe));
      return linha;
    }));
    mostrarEvento(seguir || !visiveis.includes(selecao) ? visiveis.at(-1) : selecao);
  }

  function renderizarEstado() {
    const metricas = [
      ['Relógio virtual', estado.tick], ['Pedidos gravados', estado.pedidos],
      ['Estoque reservado', estado.reservas], ['Avisos gravados', estado.avisos],
      ['Outbox pendente', estado.outbox.filter((linha) => !linha.enviada).length],
      ['Fila Estoque', estado.fila.filter((entrega) => entrega.fila === 'ESTOQUE').length],
      ['Fila Avisos', estado.fila.filter((entrega) => entrega.fila === 'AVISOS').length],
      ['DLQ', estado.dlq.length],
    ];
    id('metricas').replaceChildren(...metricas.flatMap(([rotulo, valor]) => [elemento('dt', rotulo), elemento('dd', valor)]));
    const pendencias = [
      ...estado.outbox.filter((linha) => !linha.enviada).map(({ evento }) => `Outbox · ${evento.id} · a publicar`),
      ...estado.fila.map((entrega) => `${entrega.fila} · ${entrega.evento.id} · tentativa ${entrega.tentativa} · liberada no passo ${entrega.disponivelEm}`),
      ...estado.dlq.map((entrega) => `DLQ ${entrega.fila} · ${entrega.evento.id} · ${entrega.tentativa} tentativas`),
    ];
    id('pendencias').replaceChildren(...(pendencias.length ? pendencias : ['Nada pendente.']).map((texto) => elemento('li', texto)));
  }

  filtro.addEventListener('change', () => renderizarTimeline(true));
  return {
    mostrar(dados, { seguir = false, reiniciar = false } = {}) {
      const pedido = reiniciar ? '' : filtro.value;
      estado = dados;
      const pedidos = [...new Set(estado.linhaDoTempo.map((passo) => passo.evento?.pedidoId).filter(Boolean))];
      filtro.replaceChildren(new Option('Todos', ''), ...pedidos.map((pedidoId) => new Option(pedidoId, pedidoId)));
      filtro.value = pedidos.includes(pedido) ? pedido : '';
      renderizarTimeline(seguir);
      renderizarEstado();
    },
  };
}
