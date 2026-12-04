#!/data/data/com.termux/files/usr/bin/python
# Diagnosi del Segretario: stato, ultime chat Telegram, log.
# Uso (da Termux): python ~/diagnosi.py [numero_messaggi]   -- lo lancia il PC con Diagnosi-telefono.ps1
import glob, json, os, subprocess, sys, time
from datetime import datetime

N = int(sys.argv[1]) if len(sys.argv) > 1 else 30
H = os.path.expanduser('~')
P = '/data/data/com.termux/files/usr'
R = P + '/var/lib/proot-distro/containers/debian/rootfs/root'


def sh(cmd):
    try:
        return subprocess.run(cmd, shell=True, capture_output=True, text=True, timeout=20).stdout.strip()
    except Exception as e:
        return f'(errore: {e})'


def coda(path, n=8):
    if not os.path.exists(path):
        return '(nessun file)'
    with open(path, encoding='utf8', errors='replace') as f:
        righe = [r.rstrip() for r in f if r.strip()]
    return '\n'.join(righe[-n:]) or '(vuoto)'


def titolo(t):
    print(f'\n===== {t} =====')


print('DIAGNOSI SEGRETARIO -', datetime.now().strftime('%d/%m/%Y %H:%M:%S'))

# ---------- STATO ----------
titolo('STATO')
ps = sh('ps -eo pid,etime,args')
def conta(s):
    n = 0
    for r in ps.splitlines()[1:]:
        parti = r.split(None, 2)
        if len(parti) == 3 and (parti[2].startswith(s) or parti[2].endswith(s)):
            n += 1
    return n
ok = lambda b: 'OK' if b else 'PROBLEMA'
tm = sh('tmux ls 2>&1')
claude = conta('claude --channels')
server = conta('bun server.ts')
print(f"bot Telegram (claude): {claude}  -> {ok(claude == 1)}")
print(f"server Telegram (riceve i messaggi): {server}  -> {ok(server == 1)}{'  (2+ = doppioni che si rubano i messaggi)' if server > 1 else ''}")
print(f"WhatsApp ascoltatore: {conta('node ascolta.mjs')}  -> {ok(conta('node ascolta.mjs') == 1)}")
try:
    st = json.load(open(H + '/whatsapp/stato.json'))
    print(f"WhatsApp stato: {st.get('stato')} (dal {st.get('aggiornato')})")
except Exception:
    print('WhatsApp stato: (file mancante)')
gp = open(H + '/.guardiano.pid').read().strip() if os.path.exists(H + '/.guardiano.pid') else ''
print(f"guardiano: {ok(gp and os.path.exists('/proc/' + gp))}")
print(f"sshd: {ok(sh('pgrep -x sshd'))}   crond: {ok(sh('pgrep -x crond'))}")
print('sessioni tmux:', tm.replace('\n', ' | '))
print('internet (api.telegram.org):', ok(sh('ping -c1 -W3 api.telegram.org >/dev/null && echo s')))
try:
    b = json.loads(sh('timeout 10 termux-battery-status'))
    print(f"batteria: {b.get('percentage')}% {b.get('status')} {b.get('plugged')} {b.get('temperature')}°C")
except Exception:
    print('batteria: (non letta)')
print('RAM:', sh("free -m | awk 'NR==2{print $3\" MB usati, \"$7\" MB disponibili\"}'"))
print('spazio:', sh(f"df -h {H} | awk 'NR==2{{print $4\" liberi\"}}'"))
print('versione Claude Code:', sh(f'ls {R}/.local/share/claude/versions 2>/dev/null | sort -V | tail -1'))

# ---------- CHAT TELEGRAM ----------
titolo(f'ULTIMI {N} MESSAGGI TELEGRAM (← tu, → bot)')
eventi = []
for f in glob.glob(R + '/.claude/projects/-root-segretario/*.jsonl'):
    try:
        righe = open(f, encoding='utf8', errors='replace').readlines()
    except Exception:
        continue
    for l in righe:
        try:
            d = json.loads(l)
        except Exception:
            continue
        if d.get('type') not in ('user', 'assistant'):
            continue
        ts = d.get('timestamp', '')
        c = (d.get('message') or {}).get('content')
        blocchi = [{'type': 'text', 'text': c}] if isinstance(c, str) else (c or [])
        for b in blocchi:
            if not isinstance(b, dict):
                continue
            if b.get('type') == 'text' and '<channel source="plugin:telegram' in b.get('text', ''):
                t = b['text']
                corpo = t.split('>', 1)[1].rsplit('</channel>', 1)[0].strip() if '>' in t else t
                eventi.append((ts, '←', corpo))
            elif b.get('type') == 'tool_use' and b.get('name', '').startswith('mcp__plugin_telegram'):
                inp = b.get('input') or {}
                nome = b['name'].split('__')[-1]
                testo = inp.get('text') or inp.get('emoji') or json.dumps(inp, ensure_ascii=False)
                eventi.append((ts, '→' if nome == 'reply' else f'→[{nome}]', testo))
            elif b.get('type') == 'tool_result' and b.get('is_error'):
                cont = b.get('content')
                cont = cont if isinstance(cont, str) else json.dumps(cont, ensure_ascii=False)
                if 'telegram' in cont.lower():
                    eventi.append((ts, '⚠️ERRORE', cont))
visti = set()
uniq = []
for e in sorted(eventi):
    k = (e[1], e[2][:200])
    if k in visti:
        continue
    visti.add(k)
    uniq.append(e)
def ora(ts):
    try:
        return datetime.fromtimestamp(datetime.fromisoformat(ts.replace('Z', '+00:00')).timestamp()).strftime('%d/%m %H:%M')
    except Exception:
        return ts[:16]
for ts, dir_, testo in uniq[-N:]:
    t = testo.replace('\n', ' ⏎ ')
    print(f"{ora(ts)} {dir_} {t[:400]}{'…' if len(t) > 400 else ''}")
if uniq:
    ultimo_in = [e for e in uniq if e[1] == '←']
    ultimo_out = [e for e in uniq if e[1].startswith('→')]
    if ultimo_in and (not ultimo_out or ultimo_in[-1][0] > ultimo_out[-1][0]):
        print(f"⚠️ L'ultimo tuo messaggio ({ora(ultimo_in[-1][0])}) non ha ancora risposta.")

# ---------- SCHERMO DEL BOT ----------
titolo('SCHERMO DEL BOT (tmux bot)')
print(sh("tmux capture-pane -pt bot 2>&1 | grep -v '^\\s*$' | tail -15"))

# ---------- LOG ----------
titolo('GUARDIANO (riparazioni automatiche)')
print(coda(H + '/guardiano.log', 10))
titolo('RIAVVII DEL BOT')
print(coda(H + '/bot.log', 5))
titolo('ERRORI AUTOMAZIONI')
print(coda(R + '/automazioni/errori.log', 8))
titolo('ULTIME ESECUZIONI AUTOMAZIONI')
for d in sorted(glob.glob(R + '/automazioni/*/')):
    nome = os.path.basename(d.rstrip('/'))
    log = d + 'esecuzioni.log'
    if not os.path.exists(log):
        print(f'- {nome}: mai eseguita (o non serviva)')
        continue
    txt = open(log, encoding='utf8', errors='replace').read()
    parti = txt.split('=== ')
    ultima = parti[-1].strip() if len(parti) > 1 else txt.strip()
    agg = time.strftime('%d/%m %H:%M', time.localtime(os.path.getmtime(log)))
    print(f"- {nome} (file aggiornato {agg}): {ultima[:300].replace(chr(10), ' ⏎ ')}")
titolo('WHATSAPP')
print(coda(H + '/whatsapp/ascolta.log', 6))
titolo('ORARI (cron)')
print(sh(f"sed 's#{P}/bin/proot-distro login debian -- /root/bin/esegui-automazione.sh##' {P}/var/spool/cron/$(id -un)"))
