'use strict';
/* Comandi della casa, tramite Home Assistant. Si aprono prendendo in mano il telefono o da "Tutti i dispositivi". */
const casa = {cose: [], errore: 'da collegare', mano: false, tocco: 0, firma: '', invio: new Map(), dito: false, scorre: 0};
const attese = new Map();
let numero = 0;

window.casaRisposta = (n, errore, testo) => {
  const a = attese.get(n); attese.delete(n);
  if (a) errore ? a.no(new Error(errore)) : a.si(testo);
};
const chiedi = f => new Promise((si, no) => { attese.set(++numero, {si, no}); f(numero); });

const comandiAperti = () => document.body.classList.contains('comandi');
function apri(si) {
  if (si === comandiAperti()) return;
  document.body.classList.toggle('comandi', si);
  casa.tocco = Date.now();
  tel.ruota(si);
  if (si) { $('stanze').scrollTop = 0; aggiorna(); } else svegliaFino = 0;
  orologio();
}
window.inMano = si => { casa.mano = si; if (si) apri(true); };

/* Si torna a riposo 20 s dopo l'ultimo tocco se il telefono e' al suo posto, 2 min se e' in mano. */
const daChiudere = (adesso, tocco, mano) => adesso - tocco > (mano ? 120e3 : 20e3);

function avvisa(testo) {
  $('esito').textContent = testo;
  clearTimeout(casa.avviso);
  casa.avviso = setTimeout(() => { $('esito').textContent = ''; }, 6e3);
}

let giro = 0;
async function aggiorna() {
  const mio = ++giro;
  try {
    const lista = JSON.parse(await chiedi(n => tel.casaStati(n)));
    if (mio !== giro) return; // nel frattempo e' partito un comando: questi stati sono vecchi
    casa.cose = lista.map(c => ({...c, pc: c.id === 'switch.pc'})); casa.errore = '';
  } catch (e) {
    if (mio !== giro) return;
    casa.errore = e.message === 'da collegare' ? e.message : 'non risponde';
  }
  mostraCasa();
}
/* Un comando alla volta per dispositivo: Amazon rifiuta le raffiche, e la coda di Alexa puo' durare. */
async function comanda(c, servizio, dati, nuovo) {
  if (casa.invio.has(c.id)) return;
  const prima = {...c}, partito = Date.now();
  giro++;
  casa.invio.set(c.id, servizio + JSON.stringify(dati));
  Object.assign(c, nuovo && typeof nuovo === 'object' ? nuovo : nuovo ? {stato: nuovo} : {});
  mostraCasa();
  try {
    await chiedi(n => tel.casaComando(n, c.id, servizio, JSON.stringify(dati)));
  } catch (e) {
    Object.assign(c, prima);
    const viaAlexa = c.presunto || c.id.startsWith('script.');
    // Mai reinviare da soli: il comando potrebbe essere arrivato lo stesso.
    avvisa(e.message === 'tempo' ? c.nome + ': nessuna risposta, controlla prima di riprovare'
      : e.message === 'rifiutato' && viaAlexa ? 'Alexa non ha accettato il comando, riprova tra poco'
      : c.nome + ': comando non riuscito');
  }
  // "Invio…" resta almeno un attimo, altrimenti non si capisce se il tocco e' arrivato.
  setTimeout(() => { casa.invio.delete(c.id); mostraCasa(); }, Math.max(0, 600 - (Date.now() - partito)));
  mostraCasa();
  // Tapparelle e PC ci mettono un po': si rilegge dopo un attimo.
  setTimeout(aggiorna, 1500);
}

const PAROLE = {on: 'Accesa', off: 'Spenta', open: 'Aperta', closed: 'Chiusa', opening: 'Si apre', closing: 'Si chiude',
  heat: 'Caldo', cool: 'Freddo', heat_cool: 'Automatico', auto: 'Automatico', dry: 'Deumidifica', fan_only: 'Ventola'};
function tasto(c, testo, servizio, dati, nuovo, nome) {
  const inCorso = casa.invio.get(c.id), questo = inCorso === servizio + JSON.stringify(dati);
  const b = crea('button', questo ? 'invio' : '', questo ? 'Invio…' : testo);
  if (nome) b.setAttribute('aria-label', nome);
  b.disabled = inCorso !== undefined || c.stato === 'unavailable';
  b.onclick = () => comanda(c, servizio, dati, nuovo);
  return b;
}
/* Sotto il titolo "Bagno Leo" basta "Luce", non "Luce Bagno Leo". Se resta troppo poco ("Cucina 1") non si tocca. */
function nomeCorto(c) {
  if (!c.stanza) return c.nome;
  const corto = c.nome.replace(c.stanza, '').replace(/\s+/g, ' ').trim();
  return /[a-zà-ù]{3}/i.test(corto) ? corto : c.nome;
}
function riquadro(c) {
  const tipo = c.id.split('.')[0], assente = c.stato === 'unavailable' || c.stato === 'unknown';
  const azione = ['scene', 'script', 'button', 'input_button'].includes(tipo);
  // Passando da Alexa non si sa se e' davvero acceso: due tasti, senza far credere di saperlo.
  const alBuio = c.presunto && !azione && tipo !== 'cover' && tipo !== 'climate';
  const larga = tipo === 'cover' || tipo === 'climate' || alBuio;
  const acceso = !azione && !alBuio && (tipo === 'media_player' ? !assente && !['off', 'standby'].includes(c.stato) : c.stato === 'on');
  // Le scene mai usate e i dispositivi via Alexa risultano "unknown": sono comunque utilizzabili.
  const fuori = c.stato === 'unavailable' || (assente && !azione && !c.presunto);
  const e = crea(larga ? 'div' : 'button', 'cosa' + (alBuio ? ' doppia' : larga ? ' larga' : '') + (acceso ? ' acceso' : '') + (fuori ? ' assente' : '') + (casa.invio.has(c.id) ? ' inviando' : ''));
  let parola = fuori ? 'Non disponibile' : azione ? 'Avvia' : PAROLE[c.stato] || c.stato;
  if (!fuori && (tipo === 'media_player' || tipo !== 'light' && (c.stato === 'on' || c.stato === 'off'))) parola = acceso ? 'Acceso' : 'Spento';
  if (tipo === 'light' && acceso && c.regolabile && c.luce) parola += ', ' + percento(c) + '%';
  if (tipo === 'climate' && !fuori && c.gradi != null) parola += ', ora ' + String(c.gradi).replace('.', ',') + '°';
  if (casa.invio.has(c.id) && azione) parola = 'Invio…';
  if (!fuori && c.presunto && larga) parola = '';
  if (!larga) {
    const t = crea('div');
    t.append(crea('div', 'n', nomeCorto(c)), crea('div', 's', parola));
    e.append(icona(iconaDi(c)), t);
    if (!fuori) e.onclick = () => azione
      ? comanda(c, tipo.endsWith('button') ? 'press' : 'turn_on', {})
      : comanda(c, acceso ? 'turn_off' : 'turn_on', {}, acceso ? 'off' : 'on');
    return e;
  }
  const t = crea('div', 'testo'), k = crea('div', 'tasti');
  t.append(crea('div', 'n', nomeCorto(c)), crea('div', 's', parola));
  e.append(t);
  if (fuori) return e;
  if (alBuio) k.append(
    tasto(c, 'Accendi', 'turn_on', {}),
    tasto(c, 'Spegni', 'turn_off', {}));
  else if (tipo === 'cover') k.append(
    tasto(c, 'Apri', 'open_cover', {}, 'opening'),
    tasto(c, 'Ferma', 'stop_cover', {}),
    tasto(c, 'Chiudi', 'close_cover', {}, 'closing'));
  else if (c.scelti != null) {
    const verso = (testo, d, nome) =>
      tasto(c, testo, 'set_temperature', {temperature: c.scelti + d}, {scelti: c.scelti + d}, nome);
    const v = crea('button', '', String(c.scelti).replace('.', ',') + '°'); v.disabled = true;
    k.append(verso('−', -.5, 'Meno caldo'), v, verso('+', .5, 'Più caldo'));
  }
  e.append(k);
  return e;
}
/* Script chiamati "Nome: azione" con lo stesso nome stanno in un riquadro solo, un tasto per azione. */
function unisci(cose) {
  const gruppi = new Map(), esito = [];
  for (const c of cose) {
    const m = c.id.startsWith('script.') && c.nome.match(/^(.+?):\s*(.+)$/);
    if (!m) { esito.push(c); continue; }
    let g = gruppi.get(m[1]);
    if (!g) { gruppi.set(m[1], g = {id: 'script.insieme', nome: m[1], voci: []}); esito.push(g); }
    g.voci.push({cosa: c, testo: m[2][0].toUpperCase() + m[2].slice(1)});
  }
  return esito;
}
function insieme(g) {
  const e = crea('div', 'cosa ' + (g.voci.length > 2 ? 'larga' : 'doppia')), k = crea('div', 'tasti');
  for (const {cosa, testo} of g.voci) {
    k.append(tasto(cosa, testo, 'turn_on', {}, null, g.nome + ': ' + testo));
  }
  e.append(crea('div', 'n', g.nome), k);
  return e;
}
const TITOLI = {light: 'Luci', switch: 'Prese e interruttori', cover: 'Tende e tapparelle', climate: 'Clima', media_player: 'TV e musica'};
const genere = c => TITOLI[c.id.split('.')[0]] || (c.nome.startsWith('Termostato') ? 'Clima' : 'Altro');

const percento = c => Math.max(1, Math.round(c.luce / 2.55));
/* Luci regolabili: un cursore d'intensita', solo se accese. */
function intensita(c) {
  const e = crea('div', 'cosa larga'), t = crea('div', 'testo'), r = crea('input'), v = crea('div', 's', percento(c) + '%');
  t.append(crea('div', 'n', 'Intensità ' + c.nome), v);
  r.type = 'range'; r.min = 5; r.max = 100; r.step = 5; r.value = percento(c);
  r.setAttribute('aria-label', 'Intensità ' + c.nome);
  r.disabled = casa.invio.has(c.id);
  // La sfera arriva a filo dei bordi: il riempimento va fino al suo centro.
  const riempi = () => { r.style.setProperty('--p', 5 + (r.value - 5) / 95 * 90 + '%'); v.textContent = r.value + '%'; };
  riempi();
  r.oninput = riempi;
  r.onchange = () => comanda(c, 'turn_on', {brightness_pct: +r.value}, {stato: 'on', luce: r.value * 2.55}); // solo quando si lascia
  e.append(t, r);
  return e;
}
function mostraCasa() {
  try { mostraRiposo(); } catch (e) { console.error(e); }
  const cose = casa.cose.filter(c => !c.pc);
  const firma = JSON.stringify([casa.errore, cose, [...casa.invio]]);
  if (firma === casa.firma) return;
  // Mai ridisegnare sotto il dito: fermerebbe lo scorrimento o farebbe toccare il tasto sbagliato.
  if (casa.dito || Date.now() - casa.scorre < 300) {
    clearTimeout(casa.dopo);
    casa.dopo = setTimeout(mostraCasa, 300);
    return;
  }
  casa.firma = firma;
  const box = $('stanze'), alto = box.scrollTop;
  box.replaceChildren();
  if (casa.errore || !cose.length) {
    box.append(crea('div', 'vuoto', casa.errore ? 'Home Assistant ' + casa.errore
      : 'Nessun dispositivo in group.pannello'));
    return;
  }
  // Senza stanze assegnate si divide per tipo, altrimenti sarebbe un elenco unico.
  const perTipo = cose.every(c => !c.stanza);
  const gruppi = new Map();
  for (const c of cose) {
    const n = perTipo ? genere(c) : c.stanza || 'Altro';
    gruppi.set(n, [...(gruppi.get(n) || []), c]);
  }
  const nomi = [...gruppi.keys()];
  if (!perTipo) nomi.sort((a, b) => (a === 'Altro') - (b === 'Altro') || a.localeCompare(b, 'it'));
  const larga = c => /^(cover|climate)\./.test(c.id);
  for (const n of nomi) {
    const g = crea('div', 'griglia'), l = unisci(gruppi.get(n));
    g.append(...l.filter(c => !larga(c)).map(c => c.voci ? insieme(c) : riquadro(c)),
      ...l.filter(c => c.regolabile && !c.presunto && c.stato === 'on').map(intensita), ...l.filter(larga).map(riquadro));
    const s = crea('section');
    // In orizzontale le stanze piccole stanno affiancate: ognuna occupa le colonne che le servono, fino a 4.
    let posti = 0;
    for (const e of g.children) posti += e.classList.contains('larga') ? 2 : e.classList.contains('doppia') ? 4 / 3 : 1;
    s.style.setProperty('--n', Math.min(4, Math.ceil(posti)));
    s.append(crea('h2', '', n), g);
    box.append(s);
  }
  box.append(crea('div', '', 'Meteo: Open-Meteo.com'));
  box.lastChild.id = 'fonte';
  box.scrollTop = alto;
}

function avviaCasa() {
  $('tutti').append(icona('tutti'), 'Tutti i dispositivi');
  $('tutti').onclick = () => apri(true);
  for (const e of ['touchstart', 'touchend', 'touchcancel']) {
    document.addEventListener(e, t => { casa.dito = t.touches.length > 0; }, {passive: true});
  }
  $('stanze').addEventListener('scroll', () => { casa.scorre = casa.tocco = Date.now(); }, {passive: true});
  $('chiudi').onclick = () => apri(false);
  document.addEventListener('pointerdown', () => { casa.tocco = Date.now(); });
  let ultimo = 0;
  ogni(1e3, () => {
    const adesso = Date.now();
    if (comandiAperti() && daChiudere(adesso, casa.tocco, casa.mano)) apri(false);
    if (adesso - ultimo >= (comandiAperti() ? 3e3 : 15e3)) { ultimo = adesso; aggiorna(); }
  });
}
