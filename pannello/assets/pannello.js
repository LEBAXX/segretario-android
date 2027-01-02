'use strict';
const $ = id => document.getElementById(id);
const tel = window.Telefono;
const MIN = 60e3, ORA = 60 * MIN;

function crea(tag, classe, testo) {
  const e = document.createElement(tag);
  if (classe) e.className = classe;
  if (testo !== undefined) e.textContent = testo; // mai innerHTML: i nomi arrivano da fuori
  return e;
}
const oraMin = d => String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');

/* ---------- Ora e data ---------- */
let stato = {};
function orologio() {
  const d = new Date();
  $('ora').textContent = $('oretta').textContent = oraMin(d);
  $('data').replaceChildren(d.toLocaleDateString('it-IT', {weekday: 'long'}) + ' ',
    crea('b', '', d.toLocaleDateString('it-IT', {day: 'numeric', month: 'long'})));
  // Sposta tutto di qualche pixel ogni minuto, per non lasciare aloni sullo schermo.
  const m = d.getMinutes();
  $('riposo').style.transform = `translate(${m % 5 - 2}px,${Math.floor(m / 5) % 5 - 2}px)`;
  regolaSchermo();
}

/* ---------- Schermo: di notte spento, salvo quando lo si usa ---------- */
let svegliaFino = 0, schermoOra = '';
function regolaSchermo() {
  const inUso = comandiAperti() || Date.now() < svegliaFino;
  const notte = !!tel && tel.eNotte(), buio = notte && !inUso;
  const luce = stato.gradi >= 42 ? 0.05 : buio ? 0.01 : notte ? 0.15 : inUso ? 0.6 : 0.35;
  document.body.classList.toggle('notte', buio);
  const nuovo = [notte, buio, luce].join();
  if (nuovo !== schermoOra) { schermoOra = nuovo; if (tel) { tel.luce(luce); tel.notte(notte, buio); } }
}
/* Il telefono si e' riacceso (tasto, presa in mano, mattina): di notte resta visibile un minuto. */
const tieniAcceso = () => { svegliaFino = Date.now() + (tel && tel.eNotte() ? 60e3 : 20e3); };
/* Di notte il primo tocco accende e basta: si ignora tutto, da quando il dito scende a dopo che si alza.
   Vale con la pagina nera e nel secondo dopo l'accensione, quando il dito puo' essere ancora sul vetro. */
let sordoFino = 0, primoTocco = false;
const ignora = e => { e.stopPropagation(); e.preventDefault(); };
document.addEventListener('pointerdown', e => {
  primoTocco = document.body.classList.contains('notte') || Date.now() < sordoFino;
  if (primoTocco) { ignora(e); tieniAcceso(); regolaSchermo(); }
}, true);
for (const fine of ['pointerup', 'pointercancel']) document.addEventListener(fine, e => {
  if (primoTocco) { primoTocco = false; sordoFino = Date.now() + 400; ignora(e); }
}, true);
document.addEventListener('click', e => { if (primoTocco || Date.now() < sordoFino) ignora(e); }, true);
window.risveglio = () => { if (tel && tel.eNotte()) sordoFino = Date.now() + 1000; tieniAcceso(); orologio(); if (!casa.errore) aggiorna(); };
document.addEventListener('pointerdown', () => { tieniAcceso(); regolaSchermo(); });

/* ---------- Meteo ---------- */
const CIELO = [[0, 'Sereno', 'sole'], [1, 'Quasi sereno', 'sole'], [2, 'Poco nuvoloso', 'poco'], [3, 'Coperto', 'nuvola'],
  [48, 'Nebbia', 'nebbia'], [57, 'Pioviggine', 'pioggia'], [65, 'Pioggia', 'pioggia'], [67, 'Pioggia gelata', 'pioggia'],
  [77, 'Neve', 'neve'], [82, 'Rovesci', 'pioggia'], [86, 'Rovesci di neve', 'neve'], [99, 'Temporale', 'temporale']];
const gradi = t => Math.round(t) + '°';

function mostraMeteo() {
  const box = $('meteo'), l = tel ? JSON.parse(tel.luogo()) : {};
  box.replaceChildren();
  if (!l.nome) { box.append(crea('div', 'vuoto', 'Meteo: luogo da impostare')); return; }
  let salvato = null;
  try { salvato = JSON.parse(localStorage.getItem('meteo')); } catch (e) { /* copia rovinata */ }
  // Una previsione di oltre 6 ore fa non si mostra: meglio niente che un dato vecchio.
  if (!salvato || salvato.luogo !== l.nome || Date.now() - salvato.quando > 6 * ORA) {
    box.append(crea('div', 'vuoto', 'Meteo non disponibile'));
    return;
  }
  const h = salvato.dati.hourly;
  const i = h.time.findIndex(t => t * 1000 > Date.now() - ORA); // secondi, indipendenti dal fuso
  if (i < 0) return;
  const [, parola, segno] = CIELO.find(([fino]) => h.weather_code[i] <= fino) || [0, '', 'nuvola'];
  const buio = h.is_day && !h.is_day[i];
  const testo = crea('div', 'cielo');
  testo.append(crea('div', '', parola), crea('div', '', l.nome));
  box.append(icona(segno === 'sole' && buio ? 'luna' : segno), crea('div', 'gradi', gradi(h.temperature_2m[i])), testo);
  const poi = crea('div', 'poi');
  for (const j of [i + 3, i + 6, i + 9]) {
    if (j >= h.time.length) break;
    const c = crea('div', '', new Date(h.time[j] * 1000).getHours() + ':00');
    c.prepend(crea('b', '', gradi(h.temperature_2m[j])));
    poi.append(c);
  }
  box.append(poi);
}
async function scaricaMeteo() {
  const l = tel ? JSON.parse(tel.luogo()) : {};
  if (l.nome) {
    try {
      const r = await fetch('https://api.open-meteo.com/v1/forecast?latitude=' + l.lat + '&longitude=' + l.lon
        + '&hourly=temperature_2m,weather_code,is_day&forecast_days=3&timeformat=unixtime');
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

/* ---------- A riposo: luci accese, PC, avvisi ---------- */
let confermaFino = 0, firmaRiposo = '';
function mostraRiposo() {
  stato = tel ? JSON.parse(tel.stato()) : {};
  // Chi passa dalle frasi ad Alexa (presunto) non ha uno stato vero: non si conta.
  const luci = casa.cose.filter(c => !c.pc && !c.presunto && /^(light|switch)\./.test(c.id));
  const accese = luci.filter(c => c.stato === 'on'), pc = casa.cose.find(c => c.pc);
  const conferma = Date.now() < confermaFino;
  const avviso = !stato.rete ? 'Il telefono è senza rete' : casa.errore ? 'Home Assistant ' + casa.errore
    : stato.gradi >= 42 ? 'Telefono caldo: ' + Math.round(stato.gradi) + '°'
    : !stato.corrente ? 'A batteria, ' + stato.carica + '%' : '';
  const firma = JSON.stringify([accese.map(c => [c.id, c.nome]), luci.length, avviso, pc && pc.stato, conferma, [...casa.invio.keys()]]);
  if (firma === firmaRiposo) return;
  firmaRiposo = firma;

  document.documentElement.style.setProperty('--luce', accese.length ? Math.min(1, .35 + accese.length * .09) : 0);
  const riassunto = accese.length === 1 ? 'luce accesa' : 'luci accese';
  $('riassunto').textContent = casa.errore ? '' : accese.length ? accese.length + ' ' + riassunto : 'Tutto spento';
  $('avviso').textContent = avviso;
  $('conto').replaceChildren(); $('accese').replaceChildren(); $('accese').className = '';
  if (casa.errore || !luci.length) { /* l'avviso dice gia' tutto */ }
  else if (!accese.length) {
    $('accese').className = 'quiete';
    $('accese').append(icona('luna'), crea('div', '', 'Tutto spento'), crea('small', '', 'Tocca per i comandi della casa'));
  } else {
    const t = crea('span');
    t.append(riassunto.split(' ')[0], crea('br'), riassunto.split(' ')[1]);
    $('conto').append(crea('b', '', accese.length), t);
    const POSTI = pc || avviso ? 8 : 10; // quelle righe tolgono spazio
    const mostrate = accese.length > POSTI ? accese.slice(0, POSTI - 1) : accese;
    for (const c of mostrate) {
      const b = crea('button', 'accesa' + (casa.invio.has(c.id) ? ' inviando' : ''));
      b.setAttribute('aria-label', 'Spegni ' + c.nome);
      b.append(icona(iconaDi(c)), crea('span', '', c.nome.replace(/^luce (?=\S{3})/i, '')));
      b.onclick = e => { e.stopPropagation(); comanda(c, 'turn_off', {}, 'off'); };
      $('accese').append(b);
    }
    if (mostrate.length < accese.length) $('accese').append(crea('div', 'accesa altre', 'Altre ' + (accese.length - mostrate.length)));
  }

  $('pc').replaceChildren();
  if (pc && !casa.errore && (pc.stato === 'on' || pc.stato === 'off')) {
    const si = pc.stato === 'on', b = crea('button', '', !si ? 'Accendi' : conferma ? 'Tocca ancora' : 'Spegni');
    b.onclick = e => {
      e.stopPropagation(); // non deve aprire i comandi della casa
      // Spegnere il PC chiede due tocchi: un dito distratto non deve far perdere lavoro.
      if (si && !conferma) confermaFino = Date.now() + 5e3;
      else { confermaFino = 0; comanda(pc, si ? 'turn_off' : 'turn_on', {}, si ? 'off' : 'on'); }
      mostraRiposo();
    };
    $('pc').append(crea('span', '', si ? 'PC acceso' : 'PC spento'), b);
  }
}

/* Un errore in un riquadro non deve fermare gli altri. */
function ogni(ms, f) {
  const giro = () => { try { f(); } catch (e) { console.error(e); } };
  giro(); setInterval(giro, ms);
}
document.fonts.ready.then(() => {
  $('chiudi').append(icona('chiudi'));
  avviaCasa();
  ogni(2e3, mostraRiposo);
  ogni(1e3, orologio);
  ogni(5 * MIN, mostraMeteo);
  scaricaMeteo();
});
