(() => {
  const knoepfe = Array.from(document.querySelectorAll('[data-weg-waehlen]'));
  if (!knoepfe.length) return;

  const abschnitte = Array.from(document.querySelectorAll('[data-weg-hinweis], [data-weg-nur]'));
  const vorteile = Array.from(document.querySelectorAll('[data-zielgruppe="VERSICHERTE"]'));

  function waehle(weg) {
    document.documentElement.dataset.vorteilsseiteWeg = weg || '';
    knoepfe.forEach((knopf) => {
      knopf.setAttribute('aria-pressed', String(knopf.dataset.wegWaehlen === weg));
    });
    abschnitte.forEach((abschnitt) => {
      const benoetigterWeg = abschnitt.dataset.wegHinweis || abschnitt.dataset.wegNur;
      abschnitt.hidden = Boolean(weg && benoetigterWeg !== weg);
    });
    vorteile.forEach((vorteil) => {
      vorteil.hidden = weg === 'anderswo';
    });
  }

  knoepfe.forEach((knopf) => {
    knopf.addEventListener('click', () => waehle(knopf.dataset.wegWaehlen));
  });

  const url = new URL(window.location.href);
  const vorauswahl = url.searchParams.get('kunde');
  const weg = vorauswahl === 'ja' ? 'partnerin' : vorauswahl === 'nein' ? 'anderswo' : '';
  waehle(weg);
  if (weg) {
    url.searchParams.delete('kunde');
    window.history.replaceState(window.history.state, '', url.pathname + url.search + url.hash);
  }
  document.getElementById('vorteilsseite-weiche').hidden = false;
})();
