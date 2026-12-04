// Modulo WhatsApp (facoltativo) - SOLO LETTURA.
// Si collega come "dispositivo collegato" e salva i messaggi SOLO delle chat in chat.json.
// Tutti gli altri messaggi vengono scartati subito, senza salvarli.
// Questo programma NON invia messaggi, NON segna come letto (niente spunte blu), NON si mostra "online".
import makeWASocket, { useMultiFileAuthState, DisconnectReason, jidNormalizedUser, Browsers, fetchLatestWaWebVersion } from 'baileys'
import QRCode from 'qrcode'
import pino from 'pino'
import fs from 'fs'
import path from 'path'

const DIR = path.join(process.env.HOME, 'whatsapp')
const MSG_DIR = path.join(DIR, 'messaggi')
const QR_DIR = path.join(DIR, 'qr')
const CHAT_FILE = path.join(DIR, 'chat.json')
const STATO_FILE = path.join(DIR, 'stato.json')
const RICERCA_FILE = path.join(DIR, 'ricerca.txt')
const LOG = path.join(DIR, 'ascolta.log')
const GIORNI_STORICO = 21

fs.mkdirSync(MSG_DIR, { recursive: true })

const log = (t) => {
  const riga = `${new Date().toLocaleString('it-IT', { timeZone: 'Europe/Rome' })} ${t}\n`
  fs.appendFileSync(LOG, riga)
  try { if (fs.statSync(LOG).size > 1_000_000) fs.writeFileSync(LOG, '') } catch {}
}
const stato = (s, extra = {}) =>
  fs.writeFileSync(STATO_FILE, JSON.stringify({ stato: s, aggiornato: new Date().toISOString(), ...extra }, null, 1))

// chat.json: [{ "nome": "Mario", "nomeRubrica": "Mario Rossi", "cerca": "mario", "file": "mario.jsonl", "jids": [] }, ...]
const leggiChat = () => JSON.parse(fs.readFileSync(CHAT_FILE, 'utf8'))
let chat = leggiChat()
const salvaChat = () => fs.writeFileSync(CHAT_FILE, JSON.stringify(chat, null, 1))
const norm = (s) => (s || '').normalize('NFC').trim().toLowerCase()

const chatDi = (jid) => {
  if (!jid) return null
  const j = jidNormalizedUser(jid)
  return chat.find((c) => c.jids.includes(j)) || null
}

// Impara gli ID (numero e LID) delle chat scelte dal nome salvato in rubrica.
// Per le altre persone tiene solo nome+ID se il nome contiene una parola di "cerca" (serve solo a trovarle).
const trovati = new Set(fs.existsSync(RICERCA_FILE) ? fs.readFileSync(RICERCA_FILE, 'utf8').split('\n') : [])
const imparaContatto = (c) => {
  const nome = c.name || c.notify || c.verifiedName
  if (!nome) return
  const ids = [c.id, c.lid, c.phoneNumber].filter((x) => x && x.includes('@')).map((x) => jidNormalizedUser(x))
  for (const voce of chat) {
    if (norm(voce.nomeRubrica) && norm(nome) === norm(voce.nomeRubrica)) {
      let cambiato = false
      for (const id of ids) if (!voce.jids.includes(id)) { voce.jids.push(id); cambiato = true }
      if (cambiato) {
        salvaChat(); log(`chat "${voce.nome}": ID aggiornati (${voce.jids.length})`)
        const ancora = pendenti.splice(0); ancora.forEach((m) => gestisciMessaggio(m, 'storico'))
      }
    }
    if (voce.cerca && norm(nome).includes(norm(voce.cerca))) {
      const riga = `${nome} | ${ids.join(' ')}`
      if (!trovati.has(riga)) { trovati.add(riga); fs.appendFileSync(RICERCA_FILE, riga + '\n') }
    }
  }
}

// Messaggi recenti dello storico arrivati prima di conoscere gli ID: tenuti SOLO in memoria
// (mai su disco) finché non si capisce se sono delle chat scelte; poi scartati.
let pendenti = []

// Messaggi già salvati (per non duplicare)
const visti = new Set()
for (const f of fs.readdirSync(MSG_DIR)) {
  for (const r of fs.readFileSync(path.join(MSG_DIR, f), 'utf8').split('\n')) {
    try { visti.add(JSON.parse(r).id) } catch {}
  }
}

const testoDi = (m) => {
  if (!m) return null
  if (m.ephemeralMessage) return testoDi(m.ephemeralMessage.message)
  if (m.viewOnceMessage) return testoDi(m.viewOnceMessage.message)
  if (m.viewOnceMessageV2) return testoDi(m.viewOnceMessageV2.message)
  if (m.editedMessage) return testoDi(m.editedMessage.message)
  if (m.protocolMessage?.editedMessage) return '[modificato] ' + (testoDi(m.protocolMessage.editedMessage) || '')
  if (m.protocolMessage || m.senderKeyDistributionMessage && Object.keys(m).length === 1) return null
  if (m.reactionMessage) return m.reactionMessage.text ? `[reazione ${m.reactionMessage.text}]` : null
  if (m.conversation) return m.conversation
  if (m.extendedTextMessage) return m.extendedTextMessage.text
  if (m.imageMessage) return '[foto] ' + (m.imageMessage.caption || '')
  if (m.videoMessage) return '[video] ' + (m.videoMessage.caption || '')
  if (m.audioMessage) return '[messaggio vocale]'
  if (m.documentMessage) return '[documento] ' + (m.documentMessage.fileName || '')
  if (m.stickerMessage) return '[sticker]'
  if (m.locationMessage) return '[posizione]'
  if (m.contactMessage) return '[contatto] ' + (m.contactMessage.displayName || '')
  if (m.pollCreationMessage || m.pollCreationMessageV3) return '[sondaggio] ' + ((m.pollCreationMessage || m.pollCreationMessageV3).name || '')
  return null
}

const gestisciMessaggio = (msg, origine) => {
  const k = msg.key || {}
  if (!k.id || !k.remoteJid || k.remoteJid.endsWith('@g.us') || k.remoteJid === 'status@broadcast') return
  const voce = chatDi(k.remoteJid) || chatDi(k.remoteJidAlt)
  if (!voce) { // chat non scelta: scartato, non salvato
    if (origine === 'storico' && Number(msg.messageTimestamp || 0) * 1000 > Date.now() - GIORNI_STORICO * 86400_000) {
      pendenti.push(msg); if (pendenti.length > 5000) pendenti = pendenti.slice(-5000)
    }
    return
  }
  if (visti.has(k.id)) return
  const testo = testoDi(msg.message)
  if (!testo) return
  const ts = Number(msg.messageTimestamp || 0) * 1000 || Date.now()
  if (Date.now() - ts > GIORNI_STORICO * 86400_000) return
  visti.add(k.id)
  const riga = {
    id: k.id,
    chat: voce.nome,
    quando: new Date(ts).toLocaleString('it-IT', { timeZone: 'Europe/Rome' }),
    ts,
    chiScrive: k.fromMe ? 'io' : voce.nome,
    testo: testo.trim()
  }
  const file = path.join(MSG_DIR, voce.file || voce.nome.replace(/[^a-z0-9]+/gi, '-').replace(/^-|-$/g, '').toLowerCase() + '.jsonl')
  fs.appendFileSync(file, JSON.stringify(riga) + '\n')
  log(`nuovo messaggio salvato (${voce.nome}, ${origine})`)
}

const avvia = async () => {
  const { state, saveCreds } = await useMultiFileAuthState(path.join(DIR, 'sessione'))
  // Versione di WhatsApp Web aggiornata (con una versione vecchia l'iPhone dà "controlla la connessione")
  let version
  try { version = (await fetchLatestWaWebVersion({})).version; log('versione WA Web ' + version.join('.')) } catch (e) { log('versione WA non trovata: ' + e.message) }
  const sock = makeWASocket({
    auth: state,
    ...(version ? { version } : {}),
    logger: pino({ level: 'silent' }),
    browser: Browsers.macOS('Chrome'),
    markOnlineOnConnect: false, // non risulta "online": le notifiche continuano ad arrivare sull'iPhone
    syncFullHistory: false,
    getMessage: async () => undefined
  })
  // Sicurezza: questo programma non deve mai scrivere a nessuno.
  sock.sendMessage = async () => { throw new Error('invio disattivato: ascoltatore in sola lettura') }
  sock.readMessages = async () => {}

  sock.ev.on('creds.update', saveCreds)
  sock.ev.on('connection.update', async ({ connection, lastDisconnect, qr }) => {
    if (qr) {
      fs.mkdirSync(QR_DIR, { recursive: true })
      await QRCode.toFile(path.join(QR_DIR, 'qr.png'), qr, { width: 420, margin: 2 })
      fs.writeFileSync(path.join(QR_DIR, 'index.html'),
        `<!doctype html><meta charset="utf-8"><meta http-equiv="refresh" content="4"><title>Collega WhatsApp</title>
<body style="font-family:Segoe UI,sans-serif;text-align:center;background:#f4f4f4;margin-top:30px">
<h2>Collega WhatsApp al Segretario</h2>
<p>Sull'iPhone: WhatsApp &rarr; Impostazioni &rarr; Dispositivi collegati &rarr; Collega un dispositivo.<br>Poi inquadra questo codice (si aggiorna da solo).</p>
<img src="qr.png?${Date.now()}" style="width:420px;border:8px solid white"></body>`)
      stato('in attesa QR')
      log('nuovo QR pronto')
    }
    if (connection === 'open') {
      fs.rmSync(QR_DIR, { recursive: true, force: true })
      stato('collegato')
      setTimeout(() => { pendenti = [] }, 10 * 60_000) // dopo 10 minuti lo storico non serve più
      log('collegato a WhatsApp')
    }
    if (connection === 'close') {
      const code = lastDisconnect?.error?.output?.statusCode
      log(`connessione chiusa (codice ${code})`)
      if (code === DisconnectReason.loggedOut) {
        stato('scollegato', { motivo: 'dispositivo rimosso dall\'iPhone o sessione scaduta' })
        fs.rmSync(path.join(DIR, 'sessione'), { recursive: true, force: true })
        process.exit(3)
      }
      process.exit(1) // il ciclo in avvia-whatsapp.sh riparte da solo
    }
  })

  sock.ev.on('contacts.upsert', (cs) => cs.forEach(imparaContatto))
  sock.ev.on('contacts.update', (cs) => cs.forEach(imparaContatto))
  sock.ev.on('chats.upsert', (cs) => cs.forEach((c) => c.name && imparaContatto({ id: c.id, name: c.name })))
  sock.ev.on('messaging-history.set', ({ contacts, chats, messages }) => {
    ;(contacts || []).forEach(imparaContatto)
    ;(chats || []).forEach((c) => c.name && imparaContatto({ id: c.id, name: c.name }))
    ;(messages || []).forEach((m) => gestisciMessaggio(m, 'storico'))
  })
  sock.ev.on('messages.upsert', ({ messages }) => messages.forEach((m) => gestisciMessaggio(m, 'nuovo')))
}

process.on('unhandledRejection', (e) => log('errore: ' + (e?.message || e)))
avvia().catch((e) => { log('errore avvio: ' + e.message); process.exit(1) })
