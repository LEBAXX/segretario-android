'use strict';
const $ = id => document.getElementById(id);
const tel = window.Telefono;
const MIN = 60e3, ORA = 60 * MIN;

function crea(tag, classe, testo) {
  const e = document.createElement(tag);
  if (classe) e.className = classe;
  if (testo !== undefined) e.textContent = testo; // mai innerHTML: i titoli arrivano da fuori
  return e;
}
const oraMin = d => d.toLocaleTimeString('it-IT', {hour: '2-digit', minute: '2-digit'});
const chiave = d => d.getFullYear() * 10000 + d.getMonth() * 100 + d.getDate();

/* ---------- Ora e data ---------- */
let toccoFino = 0, stato = {};
function orologio() {
  const d = new Date();
  $('hh').textContent = String(d.getHours()).padStart(2, '0');
  $('mm').textContent = String(d.getMinutes()).padStart(2, '0');
  $('settimana').textContent = d.toLocaleDateString('it-IT', {weekday: 'long'});
  $('giorno').textContent = d.getDate();
  $('mese').textContent = d.toLocaleDateString('it-IT', {month: 'long'});
  $('oretta').textContent = oraMin(d);
  // Sposta tutto di qualche pixel ogni minuto, per non lasciare aloni sullo schermo.
  const m = d.getMinutes();
  $('tutto').style.transform = `translate(${m % 5 - 2}px,${Math.floor(m / 5) % 5 - 2}px)`;
  regolaLuce(d);
}

/* Luce: piena mentre si usa, media a riposo, minima di notte o se il telefono scalda. */
function luceGiusta(d, s, inUso) {
  const notte = d.getHours() >= 23 || d.getHours() < 7;
  if (s.gradi >= 42) return 0.05;
  if (inUso) return notte ? 0.2 : 0.6;
  return notte ? 0.02 : 0.25;
}
let luceOra = -1;
function regolaLuce(d) {
  const l = luceGiusta(d, stato, Date.now() < toccoFino || document.body.classList.contains('comandi'));
  if (l !== luceOra) { luceOra = l; if (tel) tel.luce(l); }
}
document.addEventListener('pointerdown', () => {
  toccoFino = Date.now() + MIN;
  regolaLuce(new Date());
});

/* ---------- Meteo ---------- */
const CIELO = [[0, 'Sereno'], [1, 'Quasi sereno'], [2, 'Poco nuvoloso'], [3, 'Coperto'], [48, 'Nebbia'],
  [57, 'Pioviggine'], [65, 'Pioggia'], [67, 'Pioggia gelata'], [77, 'Neve'], [82, 'Rovesci'],
  [86, 'Rovesci di neve'], [99, 'Temporale']];
const cielo = c => (CIELO.find(([fino]) => c <= fino) || [0, ''])[1];
const gradi = t => Math.round(t) + '°';

function mostraMeteo() {
  const box = $('ore'), ora = $('adesso');
  box.replaceChildren(); ora.replaceChildren();
  const l = tel ? JSON.parse(tel.luogo()) : {};
  if (!l.nome) { box.append(crea('div', 'vuoto', 'Meteo: luogo da impostare')); return; }
  let salvato = null;
  try { salvato = JSON.parse(localStorage.getItem('meteo')); } catch (e) { /* copia rovinata */ }
  // Una previsione di oltre 6 ore fa non si mostra: meglio niente che un dato vecchio.
  if (!salvato || salvato.luogo !== l.nome || Date.now() - salvato.quando > 6 * ORA) {
    box.append(crea('div', 'vuoto', 'Meteo non disponibile'));
    return;
  }
  const h = salvato.dati.hourly;
  // timeformat=unixtime: secondi, indipendenti dal fuso
  const i = h.time.findIndex(t => t * 1000 > Date.now() - ORA);
  if (i < 0) return;
  ora.append(crea('b', '', gradi(h.temperature_2m[i])), crea('span', '', cielo(h.weather_code[i])),
    crea('span', 'spento', l.nome));
  for (let n = 1; n <= 5; n++) {
    const j = i + n * 3;
    if (j >= h.time.length) break;
    const c = crea('div');
    const p = h.precipitation_probability[j];
    c.append(crea('span', 'spento', 'ore ' + new Date(h.time[j] * 1000).getHours()),
      crea('b', '', gradi(h.temperature_2m[j])),
      crea('span', 'acqua', p >= 20 ? p + '%' : ''));
    box.append(c);
  }
}
async function scaricaMeteo() {
  const l = tel ? JSON.parse(tel.luogo()) : {};
  if (l.nome) {
    try {
      const r = await fetch('https://api.open-meteo.com/v1/forecast?latitude=' + l.lat + '&longitude=' + l.lon
        + '&hourly=temperature_2m,weather_code,precipitation_probability&forecast_days=3&timeformat=unixtime');
      if (!r.ok) throw new Error(r.status);
      const dati = await r.json();
      if (!dati.hourly) throw new Error('risposta vuota');
      localStorage.setItem('meteo', JSON.stringify({luogo: l.nome, quando: Date.now(), dati}));
      setTimeout(scaricaMeteo, 30 * MIN);
    } catch (e) {
      setTimeout(scaricaMeteo, 3 * MIN);
    }
  }
  mostraMeteo();
}

/* ---------- Calendario ---------- */
function prepara(lista, adesso) {
  return lista.map(e => {
    let a = new Date(e.inizio), b = new Date(e.fine);
    if (e.giorno) { // giornata intera: salvata a mezzanotte UTC, va letta come data locale
      a = new Date(a.getUTCFullYear(), a.getUTCMonth(), a.getUTCDate());
      b = new Date(b.getUTCFullYear(), b.getUTCMonth(), b.getUTCDate());
    }
    return {...e, a, b};
  }).filter(e => e.b > adesso).sort((x, y) => x.a - y.a);
}
function nomeGiorno(a, adesso) {
  const domani = new Date(adesso); domani.setDate(domani.getDate() + 1);
  if (a <= adesso || chiave(a) === chiave(adesso)) return 'oggi';
  if (chiave(a) === chiave(domani)) return 'domani';
  return a.toLocaleDateString('it-IT', {weekday: 'short', day: 'numeric'});
}
function mostraImpegni() {
  const box = $('impegni'), r = tel ? JSON.parse(tel.impegni()) : {};
  box.replaceChildren();
  // Prima i calendari del telefono; se non ce ne sono, quelli di Home Assistant.
  const daCasa = !r.calendari && casa.calendario && Date.now() - casa.calendario.quando < 6 * ORA;
  if (daCasa) Object.assign(r, casa.calendario, {permesso: true});
  const avviso = r.calendari ? '' : r.permesso === false ? 'Calendario: permesso da dare' : 'Nessun calendario collegato';
  if (avviso) { box.append(crea('div', 'vuoto', avviso)); return; }
  const adesso = new Date(), lista = prepara(r.lista, adesso);
  if (!lista.length) { box.append(crea('div', 'vuoto', 'Nessun impegno nei prossimi 14 giorni')); return; }
  for (const e of lista) {
    const inCorso = e.a <= adesso && !e.giorno;
    const riga = crea('div', inCorso ? 'imp ora' : 'imp'), q = crea('div', 'q'), t = crea('div');
    q.append(crea('b', '', e.giorno ? nomeGiorno(e.a, adesso) : inCorso ? 'ora' : oraMin(e.a)),
      crea('span', '', e.giorno ? 'tutto il dì' : inCorso ? 'fino ' + oraMin(e.b) : nomeGiorno(e.a, adesso)));
    t.append(crea('div', 't', e.titolo || 'Senza titolo'));
    if (e.dove) t.append(crea('div', 'd', e.dove));
    riga.append(q, t);
    box.append(riga);
    // Solo righe intere: quella che non ci sta si toglie.
    if (box.scrollHeight > box.clientHeight) { riga.remove(); break; }
  }
}

/* ---------- Riga in basso: PC (se Home Assistant lo conosce) e telefono ---------- */
let confermaFino = 0;
function mostraStato() {
  stato = tel ? JSON.parse(tel.stato()) : {};
  const box = $('pc'), t = crea('div'), pc = casa.cose.find(c => c.pc);
  const caldo = stato.gradi >= 42;
  const telefono = 'Telefono ' + Math.round(stato.gradi) + '°' + (stato.corrente ? '' : ', batteria ' + stato.carica + '%');
  const acceso = casa.cose.filter(c => !c.pc && !c.presunto && c.id.startsWith('light.') && c.stato === 'on').length;
  // Se qualche luce passa da Alexa il conto sarebbe falso: si dice solo che la casa e' collegata.
  const buio = casa.cose.some(c => c.presunto && c.id.startsWith('light.')) || !casa.cose.some(c => c.id.startsWith('light.'));
  const luci = casa.errore ? 'Casa ' + casa.errore : buio ? 'Casa collegata' : acceso === 0 ? 'Luci spente' : acceso === 1 ? '1 luce accesa' : acceso + ' luci accese';
  const sotto = !stato.rete ? 'Senza rete' : caldo ? 'Telefono caldo, ' + Math.round(stato.gradi) + '°' : '';
  box.className = 'vano' + (pc && pc.stato === 'on' ? ' si' : '');
  if (!pc || casa.errore) {
    t.append(crea('b', '', luci), crea('span', sotto ? 'male' : 'spento', sotto || telefono));
    box.replaceChildren(t);
    return;
  }
  const si = pc.stato === 'on', noto = si || pc.stato === 'off', conferma = Date.now() < confermaFino;
  t.append(crea('b', '', !noto ? 'PC non raggiungibile' : si ? 'PC acceso' : 'PC spento'),
    crea('span', sotto ? 'male' : 'spento', sotto || luci));
  box.replaceChildren(crea('div', 'led'), t);
  if (!noto) return;
  const b = crea('button', '', !si ? 'Accendi' : conferma ? 'Tocca ancora' : 'Spegni');
  b.onclick = e => {
    e.stopPropagation(); // non deve aprire i comandi della casa
    // Spegnere il PC chiede due tocchi: un dito distratto non deve far perdere lavoro.
    if (si && !conferma) confermaFino = Date.now() + 5e3;
    else { confermaFino = 0; comanda(pc, si ? 'turn_off' : 'turn_on', {}, si ? 'off' : 'on'); }
    mostraStato();
  };
  box.append(b);
}

/* Un errore in un riquadro non deve fermare gli altri. */
function ogni(ms, f) {
  const giro = () => { try { f(); } catch (e) { console.error(e); } };
  giro(); setInterval(giro, ms);
}
document.fonts.ready.then(() => {
  avviaCasa();
  ogni(5e3, mostraStato);
  ogni(1e3, orologio);
  ogni(MIN, mostraImpegni);
  ogni(5 * MIN, mostraMeteo);
  scaricaMeteo();
});
window.addEventListener('resize', () => { try { mostraImpegni(); } catch (e) { console.error(e); } });
