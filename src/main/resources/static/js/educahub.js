/* EducaHub — menu mobile (hambúrguer). Sem dependências. */
(function () {
  var body = document.body;
  var toggle = document.querySelector('.menu-toggle');
  var backdrop = document.querySelector('.backdrop');
  if (!toggle) return;

  function setOpen(open) {
    body.classList.toggle('menu-open', open);
    toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
    if (backdrop) backdrop.hidden = !open;
  }

  toggle.addEventListener('click', function () {
    setOpen(!body.classList.contains('menu-open'));
  });
  if (backdrop) backdrop.addEventListener('click', function () { setOpen(false); });
  document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape' && body.classList.contains('menu-open')) { setOpen(false); toggle.focus(); }
  });
  // Fecha a gaveta se a tela voltar a ser larga
  window.matchMedia('(min-width: 761px)').addEventListener('change', function (m) {
    if (m.matches) setOpen(false);
  });
})();

/* EducaHub — seletor "Visualizando como": troca ao escolher, sem precisar do botão. */
(function () {
  document.querySelectorAll('select[data-autosubmit]').forEach(function (select) {
    var botao = select.form && select.form.querySelector('.perfil-ir');
    if (botao) botao.hidden = true;
    select.addEventListener('change', function () { select.form.submit(); });
  });
})();

/* EducaHub — mostrar/ocultar senha (botão com data-toggle-password="<id do campo>"). */
(function () {
  document.querySelectorAll('[data-toggle-password]').forEach(function (botao) {
    var campo = document.getElementById(botao.getAttribute('data-toggle-password'));
    if (!campo) return;
    botao.addEventListener('click', function () {
      var mostrar = campo.type === 'password';
      campo.type = mostrar ? 'text' : 'password';
      botao.setAttribute('aria-pressed', String(mostrar));
      botao.setAttribute('aria-label', mostrar ? 'Ocultar senha' : 'Mostrar senha');
    });
  });
})();

/* EducaHub — copiar texto de um campo (botão com data-copiar="<id do campo>"). */
(function () {
  document.querySelectorAll('[data-copiar]').forEach(function (botao) {
    var campo = document.getElementById(botao.getAttribute('data-copiar'));
    if (!campo) return;
    var rotulo = botao.textContent;
    botao.addEventListener('click', function () {
      var pronto = function () {
        botao.textContent = 'Copiado';
        setTimeout(function () { botao.textContent = rotulo; }, 2000);
      };
      if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(campo.value).then(pronto, function () { campo.select(); });
      } else {
        campo.select();
        try { document.execCommand('copy'); pronto(); } catch (e) { /* o campo fica selecionado */ }
      }
    });
  });
})();

/* EducaHub — editor de texto simples (materiais do tipo TEXTO). Sem JS, o textarea continua
   funcionando. O HTML é sempre limpo no servidor; aqui só se ajuda a formatar. */
(function () {
  document.querySelectorAll('[data-editor]').forEach(function (caixa) {
    var campo = document.getElementById(caixa.getAttribute('data-editor'));
    var area = caixa.querySelector('.editor-area');
    if (!campo || !area || !document.execCommand) return;
    area.innerHTML = campo.value;
    campo.hidden = true;
    caixa.hidden = false;
    try { document.execCommand('defaultParagraphSeparator', false, 'p'); } catch (e) { /* opcional */ }

    caixa.querySelectorAll('[data-cmd]').forEach(function (botao) {
      botao.addEventListener('mousedown', function (e) { e.preventDefault(); }); // mantém a seleção
      botao.addEventListener('click', function () {
        var cmd = botao.getAttribute('data-cmd');
        var valor = botao.getAttribute('data-valor');
        area.focus();
        if (cmd === 'createLink') {
          valor = window.prompt('Endereço do link (comece com https://)', 'https://');
          if (!valor || !/^(https?:\/\/|mailto:)/i.test(valor)) return;
        }
        document.execCommand(cmd, false, valor);
      });
    });

    // Colar sempre como texto puro: evita trazer estilos do Word ou de sites.
    area.addEventListener('paste', function (e) {
      e.preventDefault();
      var texto = (e.clipboardData || window.clipboardData).getData('text/plain');
      document.execCommand('insertText', false, texto);
    });

    var form = caixa.closest('form');
    if (form) form.addEventListener('submit', function () { campo.value = area.innerHTML; });
  });
})();

/* EducaHub — avisa antes do envio se o arquivo passa do limite (data-max-bytes). */
(function () {
  document.querySelectorAll('input[type=file][data-max-bytes]').forEach(function (campo) {
    var maximo = parseInt(campo.getAttribute('data-max-bytes'), 10);
    campo.addEventListener('change', function () {
      var arquivo = campo.files && campo.files[0];
      var mb = Math.round(maximo / 1048576);
      campo.setCustomValidity(arquivo && arquivo.size > maximo ? 'O arquivo passa do limite de ' + mb + ' MB.' : '');
      campo.reportValidity();
    });
  });
})();

/* EducaHub — quadros recolhíveis (fragments/quadro.html, padrão do Hub).
   O botão de seta (Recolher/Mostrar) ou um clique no espaço livre do cabeçalho alterna o quadro.
   A escolha fica no navegador, por usuário (data-quadro-chave) e por quadro (data-quadro). */
(function () {
  'use strict';

  function ler(chave) {
    try { return window.localStorage.getItem(chave) === 'recolhido'; } catch (e) { return false; }
  }

  function guardar(chave, recolhido) {
    try {
      if (recolhido) window.localStorage.setItem(chave, 'recolhido');
      else window.localStorage.removeItem(chave);
    } catch (e) {
      // Navegador sem armazenamento: o quadro só não lembra a escolha.
    }
  }

  document.querySelectorAll('[data-quadro]').forEach(function (quadro) {
    var cabeca = quadro.querySelector('.quadro-cabeca');
    var botao = quadro.querySelector('[data-quadro-alternar]');
    var corpo = quadro.querySelector('[data-quadro-corpo]');
    var rotulo = quadro.querySelector('[data-quadro-rotulo]');
    if (!cabeca || !botao || !corpo) return;
    var chave = 'educahub.quadro.' + quadro.dataset.quadro + '.' + (quadro.dataset.quadroChave || 'usuario');

    function mostrar(recolhido) {
      corpo.hidden = recolhido;
      quadro.classList.toggle('is-recolhido', recolhido);
      botao.setAttribute('aria-expanded', String(!recolhido));
      var texto = recolhido ? 'Mostrar' : 'Recolher';
      if (rotulo) rotulo.textContent = texto;
      botao.title = texto;
    }

    function alternar() {
      var recolher = !corpo.hidden;
      mostrar(recolher);
      guardar(chave, recolher);
    }

    if (ler(chave)) mostrar(true);
    botao.addEventListener('click', alternar);
    cabeca.addEventListener('click', function (evento) {
      if (evento.target.closest('a, button, input, select, textarea, label')) return;
      alternar();
    });
  });
})();

/* EducaHub — simulado em andamento: salva cada resposta ao clicar (o formulário continua funcionando sem JS). */
(function () {
  var form = document.querySelector('form[data-prova]');
  if (!form) return;
  var url = form.getAttribute('data-prova');
  var csrf = form.querySelector('input[name="_csrf"]');
  var contagem = form.querySelector('[data-prova-contagem]');
  var aviso = form.querySelector('[data-prova-salvo]');

  function atualizarContagem() {
    if (!contagem) return;
    var nomes = {};
    form.querySelectorAll('input[type="radio"]:checked').forEach(function (r) { nomes[r.name] = true; });
    contagem.textContent = String(Object.keys(nomes).length);
  }

  function avisar(texto, erro) {
    if (!aviso) return;
    aviso.textContent = texto;
    aviso.classList.toggle('erro-texto', !!erro);
  }

  form.addEventListener('change', function (evento) {
    var radio = evento.target;
    if (!radio.matches('input[type="radio"][data-ordem]')) return;
    atualizarContagem();
    avisar('Salvando…', false);
    var corpo = new URLSearchParams();
    corpo.append('ordem', radio.getAttribute('data-ordem'));
    corpo.append('alternativa', radio.value);
    if (csrf) corpo.append('_csrf', csrf.value);
    fetch(url, { method: 'POST', body: corpo, credentials: 'same-origin', headers: { 'Accept': 'text/plain' } })
      .then(function (resposta) {
        if (resposta.ok) { avisar('Resposta salva.', false); return; }
        return resposta.text().then(function (texto) {
          avisar(texto || 'Não foi possível salvar. Use o botão "Salvar Respostas".', true);
          if (resposta.status === 409) window.location.reload();
        });
      })
      .catch(function () { avisar('Sem conexão. Sua resposta será enviada ao clicar em "Salvar Respostas".', true); });
  });
})();

/* EducaHub — catálogo de tecnologias: filtro por nome (o campo só aparece com JS). */
(function () {
  document.querySelectorAll('[data-catalogo]').forEach(function (cat) {
    var filtro = cat.querySelector('[data-filtro-catalogo]');
    if (!filtro) return;
    filtro.hidden = false;
    filtro.addEventListener('input', function () {
      var termo = filtro.value.trim().toLowerCase();
      cat.querySelectorAll('.grupo-tec').forEach(function (grupo) {
        var visiveis = 0;
        grupo.querySelectorAll('.opcao-tec').forEach(function (op) {
          var mostra = !termo || op.getAttribute('data-nome').indexOf(termo) >= 0;
          op.hidden = !mostra;
          if (mostra) visiveis++;
        });
        grupo.hidden = visiveis === 0;
      });
    });
  });
})();

/* EducaHub — Meu Perfil: área e nível só aparecem para quem faz estágio ou trabalha em TI. */
(function () {
  var situacao = document.querySelector('[data-situacao]');
  if (!situacao) return;
  var form = situacao.closest('form');
  function aplicar() {
    var opcao = situacao.options[situacao.selectedIndex];
    var atua = opcao && opcao.getAttribute('data-atua') === 'true';
    form.querySelectorAll('.so-quem-atua').forEach(function (el) { el.hidden = !atua; });
  }
  situacao.addEventListener('change', aplicar);
  aplicar();
})();

/* EducaHub — cartão de apresentação: clicar no nome abre o cartão num painel lateral.
   Sem JS (ou se o carregamento falhar), o link abre a página /pessoas/{id}. */
(function () {
  var painel = null;
  var origem = null;
  function fechar() {
    if (!painel) return;
    painel.hidden = true;
    painel.innerHTML = '';
    if (origem) origem.focus();
  }
  document.addEventListener('click', function (ev) {
    var link = ev.target.closest('a[data-cartao]');
    if (link) {
      if (ev.ctrlKey || ev.metaKey || ev.shiftKey || ev.button !== 0) return;
      ev.preventDefault();
      origem = link;
      fetch(link.getAttribute('data-cartao'), { headers: { 'X-Requested-With': 'fetch' } })
        .then(function (r) { if (!r.ok) throw new Error(r.status); return r.text(); })
        .then(function (html) {
          if (!painel) {
            painel = document.createElement('aside');
            painel.className = 'painel-cartao';
            painel.setAttribute('aria-label', 'Cartão de apresentação');
            painel.tabIndex = -1;
            document.body.appendChild(painel);
          }
          painel.innerHTML = html;
          painel.hidden = false;
          painel.focus();
        })
        .catch(function () { window.location.href = link.href; });
      return;
    }
    if (ev.target.closest('[data-fechar-cartao]')) fechar();
  });
  document.addEventListener('keydown', function (ev) {
    if (ev.key === 'Escape' && painel && !painel.hidden) fechar();
  });
})();
