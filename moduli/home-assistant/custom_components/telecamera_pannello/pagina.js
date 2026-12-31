/* Pagina "Telecamera": aperta si guarda, chiusa (o messa in secondo piano) la telecamera si spegne. */
const STILE = `
:host{display:flex;flex-direction:column;height:100vh;height:100dvh;background:#0a0e17;color:#f4efe6;font-family:var(--paper-font-body1_-_font-family,sans-serif)}
header{display:flex;align-items:center;gap:8px;min-height:56px;padding:env(safe-area-inset-top) 12px 0;font-size:20px}
header span{flex:1}
button{font:inherit;font-size:16px;color:inherit;background:#ffffff1a;border:0;border-radius:22px;min-height:44px;padding:0 18px;cursor:pointer}
button[hidden],#stato[hidden],#rosso[hidden]{display:none}
#rosso{flex:none;width:12px;height:12px;border-radius:50%;background:#ff3b30}
main{flex:1;min-height:0;position:relative;display:grid;place-items:center}
img{position:absolute;inset:0;width:100%;height:100%;object-fit:contain}
#stato{position:relative;text-align:center;padding:24px;font-size:18px;line-height:1.5}
#stato button{display:block;margin:16px auto 0}
footer{display:flex;justify-content:center;padding:12px 12px calc(12px + env(safe-area-inset-bottom))}`;

class TelecameraPannello extends HTMLElement {
  constructor() {
    super();
    this.attachShadow({mode: 'open'}).innerHTML = `<style>${STILE}</style>
      <header><button id="menu" aria-label="Menu" hidden>☰</button><i id="rosso" hidden></i><span>Telecamera</span></header>
      <main><img id="foto" alt="" hidden><div id="stato"><div id="testo" role="status"></div><button id="riprova" hidden>Guarda di nuovo</button></div></main>
      <footer><button id="audio" hidden></button></footer>`;
    this.$ = id => this.shadowRoot.getElementById(id);
    this.$('menu').onclick = () =>
      this.dispatchEvent(new CustomEvent('hass-toggle-menu', {bubbles: true, composed: true}));
    this.$('riprova').onclick = () => this.apri();
    this.$('audio').onclick = () => this.cambiaAudio();
    this.visibile = () => document.hidden ? this.chiudi('In pausa') : this.apri();
  }

  set hass(h) { const prima = !this._hass; this._hass = h; if (prima && this.isConnected) this.apri(); }
  set narrow(n) { this.$('menu').hidden = !n; }
  connectedCallback() {
    document.addEventListener('visibilitychange', this.visibile);
    if (this._hass) this.apri();
  }
  disconnectedCallback() {
    document.removeEventListener('visibilitychange', this.visibile);
    this.chiudi('');
  }

  scrivi(testo, riprova) {
    this.$('testo').textContent = testo;
    this.$('stato').hidden = !testo;
    this.$('riprova').hidden = !riprova;
  }

  async apri() {
    if (this.taglio || document.hidden) return;
    const taglio = this.taglio = new AbortController();
    this.scrivi('Accendo la telecamera…', false);
    this.suono = new (window.AudioContext || window.webkitAudioContext)();
    this.suono.onstatechange = () => this.mostraAudio();
    this.prossimo = 0;
    this.mostraAudio();
    let motivo = 'Collegamento con Home Assistant interrotto';
    try {
      const r = await this._hass.fetchWithAuth('/api/telecamera_pannello/diretta', {signal: taglio.signal});
      if (!r.ok) throw new Error(r.status);
      const lettore = r.body.getReader();
      let resto = new Uint8Array(0);
      for (;;) {
        const {done, value} = await lettore.read();
        if (done) break;
        const tutto = new Uint8Array(resto.length + value.length);
        tutto.set(resto); tutto.set(value, resto.length);
        let da = 0;
        const vista = new DataView(tutto.buffer);
        while (tutto.length - da >= 5) {
          const fine = da + 5 + vista.getUint32(da + 1);
          if (tutto.length < fine) break;
          const tipo = String.fromCharCode(tutto[da]), dati = tutto.slice(da + 5, fine);
          if (tipo === 'v') this.foto(dati);
          else if (tipo === 'a') this.senti(dati);
          else if (tipo === 'f') motivo = new TextDecoder().decode(dati);
          da = fine;
        }
        resto = tutto.slice(da);
      }
    } catch (e) {
      if (taglio.signal.aborted) return; // chiusa da qui: ha gia' pensato a tutto chiudi()
    }
    if (this.taglio === taglio) this.chiudi(motivo);
  }

  chiudi(motivo) {
    if (this.taglio) this.taglio.abort();
    this.taglio = null;
    if (this.suono) { this.suono.onstatechange = null; this.suono.close(); }
    this.suono = null;
    const f = this.$('foto');
    f.hidden = true;
    if (f.src) URL.revokeObjectURL(f.src);
    f.removeAttribute('src');
    this.$('rosso').hidden = this.$('audio').hidden = true;
    this.scrivi(motivo, true);
  }

  foto(dati) {
    const f = this.$('foto'), vecchia = f.src;
    f.src = URL.createObjectURL(new Blob([dati], {type: 'image/jpeg'}));
    if (vecchia) URL.revokeObjectURL(vecchia);
    if (f.hidden) { f.hidden = false; this.$('rosso').hidden = false; this.scrivi('', false); }
  }

  /* PCM 16 bit, 16 kHz, mono. Un quarto di secondo di riserva copre i piccoli ritardi della rete. */
  senti(dati) {
    const s = this.suono;
    if (!s || s.state !== 'running' || this.muto) return;
    const n = dati.length >> 1, vista = new DataView(dati.buffer), b = s.createBuffer(1, n, 16000), c = b.getChannelData(0);
    for (let i = 0; i < n; i++) c[i] = vista.getInt16(i * 2, true) / 32768;
    if (this.prossimo > s.currentTime + 1) return; // troppo indietro: si salta un pezzo
    if (this.prossimo < s.currentTime) this.prossimo = s.currentTime + 0.25;
    const pezzo = s.createBufferSource();
    pezzo.buffer = b;
    pezzo.connect(s.destination);
    pezzo.start(this.prossimo);
    this.prossimo += b.duration;
  }

  /* Il browser puo' tenere muta la pagina finche' non la si tocca. */
  cambiaAudio() {
    if (this.suono.state !== 'running') { this.muto = false; this.suono.resume(); } else this.muto = !this.muto;
    this.mostraAudio();
  }
  mostraAudio() {
    const attivo = this.suono && this.suono.state === 'running' && !this.muto;
    this.$('audio').hidden = !this.suono;
    this.$('audio').textContent = attivo ? 'Togli l\'audio' : 'Attiva l\'audio';
  }
}
customElements.define('telecamera-pannello', TelecameraPannello);
