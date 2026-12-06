(() => {
  const $ = (id) => document.getElementById(id);
  const holder = $('holder'), pan = $('pan'), exp = $('exp'), cvv = $('cvv');
  const form = $('payForm'), btn = $('payBtn'), payText = $('payText'), err = $('error');
  const chain = [holder, pan, exp, cvv];
  const digits = (v) => v.replace(/\D/g, '');

  // Алгоритм Луна: только подсказка для пользователя, настоящую проверку делает сервер
  function luhn(n) {
    let sum = 0, dbl = false;
    for (let i = n.length - 1; i >= 0; i--) {
      let d = +n[i];
      if (dbl) { d *= 2; if (d > 9) d -= 9; }
      sum += d; dbl = !dbl;
    }
    return n.length >= 13 && sum % 10 === 0;
  }
  const expiryOk = (d) => {
    if (d.length !== 4) return false;
    const m = +d.slice(0, 2), y = 2000 + +d.slice(2), now = new Date();
    return m >= 1 && m <= 12 && (y > now.getFullYear() || (y === now.getFullYear() && m >= now.getMonth() + 1));
  };
  const next = (el) => { const i = chain.indexOf(el); (chain[i + 1] || btn).focus(); };
  const mark = (el, bad) => el.classList.toggle('bad', bad);

  holder.addEventListener('input', () => {
    holder.value = holder.value.toUpperCase().replace(/[^A-Z .'-]/g, '');
  });

  pan.addEventListener('input', () => {
    const d = digits(pan.value).slice(0, 19);
    pan.value = d.replace(/(.{4})/g, '$1 ').trim();
    mark(pan, false);
    if (d.length === 19 || (d.length === 16 && luhn(d))) next(pan);
    else if (d.length === 16) mark(pan, true); // 16 цифр, но номер не прошёл проверку
  });

  exp.addEventListener('input', () => {
    let d = digits(exp.value).slice(0, 4);
    if (d.length === 1 && +d > 1) d = '0' + d;          // «5» превращается в «05»
    exp.value = d.length > 2 ? d.slice(0, 2) + ' / ' + d.slice(2) : d;
    mark(exp, false);
    if (d.length === 4) { if (expiryOk(d)) next(exp); else mark(exp, true); }
  });

  cvv.addEventListener('input', () => {
    cvv.value = digits(cvv.value).slice(0, 3);
    mark(cvv, false);
    if (cvv.value.length === 3) btn.focus();
  });

  chain.forEach((el) => el.addEventListener('keydown', (e) => {
    if (e.key === 'Backspace' && el.value === '') {      // пустое поле: вернуться к предыдущему
      const prev = chain[chain.indexOf(el) - 1]; if (prev) { e.preventDefault(); prev.focus(); }
    }
    if (e.key === 'Enter' && el !== cvv) { e.preventDefault(); next(el); }
  }));

  let sent = false;
  form.addEventListener('submit', (e) => {
    const p = digits(pan.value), x = digits(exp.value);
    const bad = { pan: !luhn(p), exp: !expiryOk(x), cvv: cvv.value.length !== 3 };
    mark(pan, bad.pan); mark(exp, bad.exp); mark(cvv, bad.cvv);
    const msg = bad.pan ? 'Проверьте номер карты' : bad.exp ? 'Проверьте срок действия карты' : bad.cvv ? 'Введите три цифры с обратной стороны карты' : '';
    err.textContent = msg;
    if (msg || sent) { e.preventDefault(); return; }
    $('h-pan').value = p; $('h-month').value = +x.slice(0, 2); $('h-year').value = 2000 + +x.slice(2); $('h-cvv').value = cvv.value;
    sent = true; payText.textContent = 'ОБРАБОТКА…'; setTimeout(() => { btn.disabled = true; }, 0);
  });

  window.addEventListener('pageshow', (e) => {            // «Назад» в браузере: сбросить состояние кнопки
    if (e.persisted) { sent = false; btn.disabled = false; payText.textContent = 'ОПЛАТИТЬ'; }
  });
  holder.focus();
})();