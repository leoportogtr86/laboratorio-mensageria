import { cenarios } from './cenarios.js';
import { criarPainel } from './painel.js';

const id = (nome) => document.getElementById(nome);
const painel = criarPainel();
const seletor = id('cenario');
const botoes = Object.fromEntries(['criar', 'avancar', 'reiniciar', 'reprocessar'].map((nome) => [nome, id(nome)]));
let estado;
let ocupado = false;

for (const [valor, [rotulo]] of Object.entries(cenarios)) seletor.add(new Option(rotulo, valor));
const atualizarDica = () => { id('dica').textContent = cenarios[seletor.value][1]; };
seletor.addEventListener('change', atualizarDica);
atualizarDica();

function atualizarBotoes() {
  botoes.criar.disabled = ocupado || !estado || estado.pedidos >= 50;
  botoes.avancar.disabled = ocupado || !estado?.podeAvancar;
  botoes.reiniciar.disabled = ocupado || !estado?.pedidos;
  botoes.reprocessar.hidden = !estado?.dlq.length;
  botoes.reprocessar.disabled = ocupado || !estado?.dlq.length;
}

function avisar(texto, erro = false) {
  id('status').textContent = texto;
  id('status').classList.toggle('erro', erro);
}

async function solicitar(acao = 'estado', query = '') {
  if (ocupado) return;
  ocupado = true;
  atualizarBotoes();
  try {
    const resposta = await fetch('./api/' + acao + query, acao === 'estado' ? {} : {
      method: 'POST',
      headers: { 'X-Laboratorio': '1' },
    });
    const dados = await resposta.json();
    if (!resposta.ok) throw new Error(dados.erro ?? 'Não foi possível atualizar o laboratório.');
    estado = dados;
    painel.mostrar(estado, { seguir: acao !== 'estado', reiniciar: acao === 'reiniciar' });
    if (acao === 'reiniciar') avisar('Laboratório reiniciado.');
    else if (!estado.pedidos) avisar('');
    else if (estado.pedidos >= 50) avisar('Limite de 50 pedidos. Você pode avançar ou reiniciar.');
    else if (estado.podeAvancar) avisar('Há trabalho pendente. Use Próximo passo.');
    else if (estado.dlq.length) avisar('A fila normal terminou. Há uma entrega na DLQ para revisar.');
    else avisar('Não há entregas pendentes.');
  } catch (erro) {
    avisar(erro.message === 'Failed to fetch' ? 'O servidor Java não respondeu. Confira o terminal e recarregue o painel.' : erro.message, true);
  } finally {
    ocupado = false;
    atualizarBotoes();
  }
}

botoes.criar.addEventListener('click', () => solicitar('criar', '?cenario=' + encodeURIComponent(seletor.value)));
botoes.avancar.addEventListener('click', () => solicitar('avancar'));
botoes.reprocessar.addEventListener('click', () => solicitar('reprocessar'));
botoes.reiniciar.addEventListener('click', () => {
  if (window.confirm('Apagar os pedidos e a timeline desta sessão?')) solicitar('reiniciar');
});
solicitar();
