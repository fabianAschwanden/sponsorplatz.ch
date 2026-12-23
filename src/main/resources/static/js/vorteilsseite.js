/* Feste Adresse für Link, Chat-Text, Mail und QR-Code. Teilen-Links tragen nie ?kunde=. */
const SEITEN_URL = new URL("/kunde/", window.location.origin).toString();
(function () {
  'use strict';

  /* ---------- Helfer ---------- */
  const $ = (s, r) => (r || document).querySelector(s);
  const $$ = (s, r) => Array.from((r || document).querySelectorAll(s));
  const byId = (id) => document.getElementById(id);
  const root = document.documentElement;
  const texte = byId('vorteilsseite-texte').dataset;
  const params = new URLSearchParams(window.location.search);
  const vorauswahl = params.get('kunde');
  root.setAttribute('data-kunde',
    vorauswahl === 'ja' || vorauswahl === 'nein' ? vorauswahl : 'offen');
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
  const behavior = () => (reduceMotion.matches ? 'auto' : 'smooth');
  const store = {
    get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } },
    set(k, v) { try { localStorage.setItem(k, v); } catch (e) { /* nichts */ } },
    del(k) { try { localStorage.removeItem(k); } catch (e) { /* nichts */ } }
  };
  function el(tag, cls, text) {
    const n = document.createElement(tag);
    if (cls) n.className = cls;
    if (text != null) n.textContent = text;
    return n;
  }

  /* ---------- Kunden-Weiche: offen | ja | nein, nur im Speicher der Seite ---------- */
  const STATUS = { ja: texte.statusJa, nein: texte.statusNein };
  const zustand = () => root.getAttribute('data-kunde');
  function setZustand(z) {
    const alt = zustand();
    root.setAttribute('data-kunde', z);
    root.removeAttribute('data-grund');
    $$('input[name="kunde"]').forEach(function (r) { r.checked = r.value === z; });
    byId('weiche-status').textContent = STATUS[z] || '';
    if (alt !== z && (alt === 'ja' || z === 'ja')) {
      // Zeilen, deren Etikett umspringt, kurz aufleuchten lassen
      $$('#vk-list .vk-zusatz').forEach(function (li) {
        li.classList.remove('is-new');
        void li.offsetWidth;
        li.classList.add('is-new');
      });
    }
  }
  function geheZu(id, fokusId) {
    byId(id).scrollIntoView({ behavior: behavior(), block: 'start' });
    const f = byId(fokusId);
    if (f) f.focus({ preventScroll: true });
  }
  /* Einlösen gehört zum Weg «ja», die Beratung zum Weg «nein». Wer bei der Partnerin versichert, aber unsicher ist,
     erreicht das Formular, ohne die Weiche umzustellen (data-grund). */
  function oeffne(ziel) {
    if (ziel === 'einloesen') {
      if (zustand() !== 'ja') setZustand('ja');
    } else if (zustand() === 'ja') {
      root.setAttribute('data-grund', '1');
    } else if (zustand() !== 'nein') {
      setZustand('nein');
    }
    geheZu(ziel, ziel + '-titel');
  }
  $$('input[name="kunde"]').forEach(function (r) {
    r.addEventListener('change', function () { if (r.checked) setZustand(r.value); });
  });
  document.addEventListener('click', function (e) {
    const a = e.target.closest('a[href="#einloesen"], a[href="#beratung"]');
    if (a) {
      e.preventDefault();
      oeffne(a.getAttribute('href').slice(1));
      return;
    }
    const w = e.target.closest('[data-waehle]');
    if (w) {
      setZustand(w.getAttribute('data-waehle'));
      geheZu('karte', 'schritt');
      return;
    }
    if (e.target.closest('a[href="#weitergeben"]')) byId('kit').open = true;
  });

  /* ---------- Beratungsanfrage: Prototyp ohne Übermittlung (kein fetch, kein Speichern) ---------- */
  const form = byId('anfrage');
  const erfolg = byId('b-erfolg');
  const RX_MAIL = /^[A-Za-z0-9._%+\-]+@[A-Za-z0-9](?:[A-Za-z0-9\-]*[A-Za-z0-9])?(?:\.[A-Za-z0-9](?:[A-Za-z0-9\-]*[A-Za-z0-9])?)*\.[A-Za-z]{2,}$/;
  const RX_LETTER = /[A-Za-zÀ-ÖØ-öø-ÿ]/;
  const weg = () => (byId('b-weg-mail').checked ? 'email' : 'telefon');
  const felder = () => ['b-vorname', 'b-nachname', weg() === 'email' ? 'b-email' : 'b-telefon', 'b-einwilligung'];
  function pruefe(id) {
    const n = byId(id);
    const v = n.value.trim();
    switch (id) {
      case 'b-vorname': return RX_LETTER.test(v) ? '' : texte.errorVorname;
      case 'b-nachname': return RX_LETTER.test(v) ? '' : texte.errorNachname;
      case 'b-telefon': return /^[+0-9 ()\/.\-]+$/.test(v) && v.replace(/\D/g, '').length >= 9 ? '' : texte.errorTelefon;
      case 'b-email': return RX_MAIL.test(v) ? '' : texte.errorEmail;
      case 'b-einwilligung': return n.checked ? '' : texte.errorEinwilligung;
    }
    return '';
  }
  function zeigeFehler(id, text) {
    const n = byId(id);
    const p = byId('err-' + id);
    p.textContent = text;
    p.hidden = !text;
    if (text) n.setAttribute('aria-invalid', 'true'); else n.removeAttribute('aria-invalid');
  }
  function updateWeg() {
    const mail = weg() === 'email';
    byId('b-feld-email').hidden = !mail;
    byId('b-feld-telefon').hidden = mail;
    const verborgen = mail ? 'b-telefon' : 'b-email';
    zeigeFehler(verborgen, '');
    const eintrag = $('#b-fehler-liste a[href="#' + verborgen + '"]');
    if (eintrag) eintrag.parentNode.remove();
    if (!byId('b-fehler-liste').children.length) byId('b-fehler').hidden = true;
  }
  $$('input[name="kontaktweg"]', form).forEach(function (r) { r.addEventListener('change', updateWeg); });
  ['b-vorname', 'b-nachname', 'b-telefon', 'b-email', 'b-einwilligung'].forEach(function (id) {
    const n = byId(id);
    n.addEventListener(n.type === 'checkbox' ? 'change' : 'input', function () {
      if (n.getAttribute('aria-invalid') === 'true') zeigeFehler(id, pruefe(id));
    });
  });
  form.addEventListener('submit', function (e) {
    e.preventDefault();
    const box = byId('b-fehler');
    const liste = byId('b-fehler-liste');
    liste.textContent = '';
    let fehler = 0;
    felder().forEach(function (id) {
      const text = pruefe(id);
      zeigeFehler(id, text);
      if (!text) return;
      fehler++;
      const li = el('li');
      const a = el('a', null, text);
      a.href = '#' + id;
      a.addEventListener('click', function (ev) { ev.preventDefault(); byId(id).focus(); });
      li.appendChild(a);
      liste.appendChild(li);
    });
    box.hidden = !fehler;
    if (fehler) { box.focus(); return; }

    const vorname = byId('b-vorname').value.trim();
    byId('b-erfolg-titel').textContent = texte.successPrefix + vorname + texte.successSuffix;
    const zf = byId('b-zusammenfassung');
    zf.textContent = '';
    [[texte.nameLabel, vorname + ' ' + byId('b-nachname').value.trim()],
     [weg() === 'email' ? texte.emailLabel : texte.phoneLabel, byId(weg() === 'email' ? 'b-email' : 'b-telefon').value.trim()],
     [texte.referenceLabel, texte.clubName]].forEach(function (z) {
      const zeile = el('p', 'zf-zeile');
      const s = el('span');
      s.appendChild(el('b', null, z[0]));
      s.appendChild(document.createTextNode(z[1]));
      zeile.appendChild(s);
      zf.appendChild(zeile);
    });
    form.hidden = true;
    erfolg.hidden = false;
    byId('b-erfolg-titel').focus();
  });
  byId('b-verwerfen').addEventListener('click', function () {
    form.reset();
    updateWeg();
    felder().concat(['b-telefon', 'b-email']).forEach(function (id) { zeigeFehler(id, ''); });
    byId('b-fehler').hidden = true;
    byId('b-zusammenfassung').textContent = '';
    erfolg.hidden = true;
    form.hidden = false;
    byId('beratung-titel').focus();
  });
  updateWeg();
  byId('b-senden').disabled = false;
  window.addEventListener('pageshow', function () {
    $$('input[name="kunde"]').forEach(function (r) { r.checked = r.value === zustand(); });
    updateWeg();
  });

  /* ---------- Kopieren, Teilen, Mail ---------- */
  function kopiere(btn, text, okText, feld) {
    const original = btn.dataset.text || btn.textContent;
    btn.dataset.text = original;
    const status = byId('kopier-status');
    const done = function () {
      btn.textContent = okText;
      status.textContent = okText;
      clearTimeout(btn._t);
      btn._t = setTimeout(function () { btn.textContent = original; status.textContent = ''; }, 3000);
    };
    const fail = function () {
      const wrap = feld.closest('[hidden]');
      if (wrap) wrap.hidden = false;
      feld.value = text;
      feld.focus();
      feld.select();
      status.textContent = texte.copyFailure;
    };
    try {
      if (navigator.clipboard && window.isSecureContext) navigator.clipboard.writeText(text).then(done, fail);
      else fail();
    } catch (e) { fail(); }
  }
  $$('[data-kopiere]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      const feld = byId(btn.getAttribute('data-kopiere'));
      kopiere(btn, feld.value, btn.getAttribute('data-ok'), feld);
    });
  });
  byId('e-kopieren').addEventListener('click', function () {
    kopiere(this, SEITEN_URL, texte.copyLink, byId('e-feld'));
  });
  if (navigator.share) {
    $$('[data-teilen]').forEach(function (btn) {
      btn.hidden = false;
      btn.addEventListener('click', function () {
        navigator.share({
          title: texte.shareTitle,
          text: texte.shareText,
          url: SEITEN_URL
        }).catch(function () { /* abgebrochen */ });
      });
    });
  }
  byId('k-mailto').href = 'mailto:?subject=' + encodeURIComponent(byId('k-betreff').value) + '&body=' + encodeURIComponent(byId('k-mail').value);

  /* ---------- Plakat drucken: Kopie nach #druck, nur diese wird gedruckt ---------- */
  const druck = byId('druck');
  byId('k-drucken').addEventListener('click', function () {
    druck.textContent = '';
    const kopie = byId('plakat').cloneNode(true);
    kopie.removeAttribute('id');
    kopie.removeAttribute('style');
    druck.appendChild(kopie);
    document.body.classList.add('druck-plakat');
    window.print();
  });
  window.addEventListener('afterprint', function () {
    document.body.classList.remove('druck-plakat');
    druck.textContent = '';
  });

  /* ---------- Daumenleiste: ausblenden, solange Weiche, Einlösen oder Formular im Bild sind ---------- */
  const bar = byId('mobile-cta');
  if ('IntersectionObserver' in window) {
    const sichtbar = new Set();
    const io = new IntersectionObserver(function (entries) {
      entries.forEach(function (en) { if (en.isIntersecting) sichtbar.add(en.target); else sichtbar.delete(en.target); });
      bar.classList.toggle('is-hidden', sichtbar.size > 0);
      bar.inert = sichtbar.size > 0;
    }, { threshold: 0 });
    [byId('weiche'), byId('einloesen'), byId('beratung')].forEach(function (n) { io.observe(n); });
  }

  /* ---------- Start: Deep-Links ?kunde=ja|nein, ?fuer=vorstand, #einloesen, #beratung ---------- */
  const start = zustand();
  if (start === 'ja' || start === 'nein') setZustand(start);
  if (params.has('kunde')) {
    // Die Wahl bleibt nicht in der Adresse stehen: Wer die Adresse teilt, gibt sonst seinen Versicherungsstatus weiter.
    params.delete('kunde');
    const rest = params.toString();
    try { history.replaceState(null, '', location.pathname + (rest ? '?' + rest : '') + location.hash); } catch (e) { /* nichts */ }
  }
  const sprung = function () {
    const h = location.hash.slice(1);
    if (h === 'einloesen' || h === 'beratung') oeffne(h);
    else if (h === 'weitergeben' || params.get('fuer') === 'vorstand') {
      byId('kit').open = true;
      byId('weitergeben').scrollIntoView({ block: 'start' });
      if (document.activeElement === document.body) $('summary', byId('kit')).focus({ preventScroll: true });
    }
  };
  sprung();
  // Nach dem Laden der Schriften nochmals ausrichten, aber nur, solange niemand die Seite bedient hat
  let beruehrt = false;
  ['pointerdown', 'keydown', 'wheel', 'touchmove'].forEach(function (typ) {
    window.addEventListener(typ, function () { beruehrt = true; }, { once: true, passive: true, capture: true });
  });
  if (document.fonts && document.fonts.ready && (location.hash || params.get('fuer') === 'vorstand')) {
    document.fonts.ready.then(function () { if (!beruehrt) sprung(); });
  }
  window.addEventListener('hashchange', function () {
    const h = location.hash.slice(1);
    if (h === 'einloesen' || h === 'beratung') oeffne(h);
    else if (h === 'weitergeben') byId('kit').open = true;
  });
})();
