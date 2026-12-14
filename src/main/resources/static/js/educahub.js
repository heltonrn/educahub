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
