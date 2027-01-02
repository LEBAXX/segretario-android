'use strict';
/* Icone disegnate apposta, griglia 24x24, solo tratto. */
const NUVOLA = 'M7 17.5a4 4 0 0 1-.4-8A5.6 5.6 0 0 1 17.2 9a4.3 4.3 0 0 1-.2 8.5Z';
const NUVOLA_ALTA = 'M7 14a3.7 3.7 0 0 1-.4-7.3A5.4 5.4 0 0 1 17 6.4a3.9 3.9 0 0 1 0 7.6Z';
const TRATTI = {
  lampadina: 'M9.5 17.5h5M10.5 20.5h3M12 3a6 6 0 0 0-3.7 10.7c.8.7 1.2 1.6 1.2 2.6v1.2h5v-1.2c0-1 .4-1.9 1.2-2.6A6 6 0 0 0 12 3Z',
  sospesa: 'M12 3v6M5 16a7 7 0 0 1 14 0ZM10 18.5a2.2 2.2 0 0 0 4 0',
  comodino: 'M9 4h6l3 8H6ZM12 12v7.5M8 20h8',
  piantana: 'M9.5 3h5l2.5 6H7ZM12 9v12M8.5 21h7',
  led: 'M3 8h18v4H3ZM6 15.5l-1 3M12 15.5v3.5M18 15.5l1 3',
  giardino: 'M12 21v-9M12 12.5c-4 0-6-2.4-6-6 4 0 6 2.4 6 6ZM12 16c3.6 0 5.6-2 5.6-5.2-3.6 0-5.6 2-5.6 5.2Z',
  bagno: 'M12 3.5c3.2 4 5 6.6 5 9.3a5 5 0 0 1-10 0c0-2.7 1.8-5.3 5-9.3Z',
  presa: 'M9 3v5M15 3v5M6 8h12v3a6 6 0 0 1-12 0ZM12 17v4',
  avvia: 'M8 5.5 18 12 8 18.5Z',
  tv: 'M3 5.5h18v11H3ZM9 20h6',
  tutti: 'M4 4h6v6H4ZM14 4h6v6h-6ZM4 14h6v6H4ZM14 14h6v6h-6Z',
  chiudi: 'M6 6l12 12M18 6 6 18',
  luna: 'M20 14.6A8.2 8.2 0 1 1 9.4 4a6.6 6.6 0 0 0 10.6 10.6Z',
  sole: 'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8ZM12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4',
  poco: 'M8 9.2A4 4 0 0 1 15.4 7M10.5 1.8v1.4M4.4 4.4l1 1M16.6 4.4l-1 1M8.5 19a3.6 3.6 0 0 1-.3-7.2 5 5 0 0 1 9.5-.4 3.8 3.8 0 0 1-.2 7.6Z',
  nuvola: NUVOLA,
  nebbia: 'M4 8h16M6 12h14M4 16h13',
  pioggia: NUVOLA_ALTA + 'M8.5 17l-1 3M12.5 17l-1 3M16.5 17l-1 3',
  neve: NUVOLA_ALTA + 'M8 18h.01M12 17.5h.01M16 18h.01M10 21h.01M14 21h.01',
  temporale: NUVOLA_ALTA + 'M13 14l-3 4h4l-2.5 3.5',
};
function icona(nome) {
  const NS = 'http://www.w3.org/2000/svg';
  const s = document.createElementNS(NS, 'svg'), p = document.createElementNS(NS, 'path');
  s.setAttribute('viewBox', '0 0 24 24');
  s.setAttribute('aria-hidden', 'true');
  p.setAttribute('d', TRATTI[nome] || TRATTI.lampadina);
  s.append(p);
  return s;
}
function iconaDi(c) {
  const tipo = c.id.split('.')[0], n = (c.nome + ' ' + c.stanza).toLowerCase();
  if (['scene', 'script', 'button', 'input_button'].includes(tipo)) return 'avvia';
  if (tipo === 'media_player') return 'tv';
  if (/comodino|abat|scrivania/.test(n)) return 'comodino';
  if (/piantana/.test(n)) return 'piantana';
  if (/\bled\b/.test(n)) return 'led';
  if (/giardino|esterno|terrazz/.test(n)) return 'giardino';
  if (/bagno/.test(n)) return 'bagno';
  if (/cucina|salotto|soggiorno|pranzo/.test(n)) return 'sospesa';
  return tipo === 'light' ? 'lampadina' : 'presa';
}
