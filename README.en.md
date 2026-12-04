# 📱 Segretario Android

**Turn an old Android phone into an always-on personal assistant powered by Claude, controlled from Telegram.**

*[Versione italiana](README.md)*

That phone sitting in a drawer still has a CPU, Wi-Fi and a battery. That's enough to run **Claude Code** 24/7: no PC running, no root, no paid server.

You message it on Telegram like you would a person. It answers, searches, reads web pages, remembers your preferences and runs scheduled jobs on its own. It always reports back on Telegram.

> The scripts and the bot instructions are written in Italian (the author's language), but Claude answers in whatever language you write to it.

---

## ✨ What it does

- 💬 **Telegram chat**: ask questions, request research and comparisons, have it read a page or set a reminder.
- ⏰ **Scheduled automations**: describe the job in plain words ("every morning at 8 send me…"). It creates the routine and runs it by itself.
- 🌐 **A real browser**: headless Chromium is built in, so it can read modern JavaScript pages and take screenshots.
- 🧠 **Memory**: it writes down preferences and decisions in a file, so it keeps them across its nightly restart.
- 🛟 **Self-healing**: a watchdog checks the bot, network and services every 2 minutes and restarts anything that gets stuck. Everything starts again automatically after a reboot.
- 🔒 **Only answers you**: the bot accepts messages from your Telegram account only.

### 🧩 Endlessly extensible
This project is a foundation. It already ships an **optional WhatsApp module** (in [`moduli/whatsapp`](moduli/whatsapp/LEGGIMI.md)), and many more can be added.

Since the phone has a browser, **anything that works in a web page can potentially work here too**. The limits are the phone's RAM and each site's rules: no bypassing captchas or anti-bot protections.

---

## 🧰 Requirements

| | |
|---|---|
| 📱 An Android phone | 64-bit (arm64), 3 GB+ RAM recommended. Tested on Android 13. No root needed |
| 🔌 A charger and home Wi-Fi | It stays on all the time |
| 🤖 A Claude account | With a subscription (e.g. **Claude Pro**), which Claude Code needs to run |
| ✈️ Telegram | To create your personal bot (free, via @BotFather) |

---

## 🚀 Installation

### ⭐ The easy way: let Claude do it
If you have **Claude Code** on your computer (Windows, Mac or Linux), it sets up the phone for you:

1. Download this project (green **Code → Download ZIP**, then extract), or `git clone` it.
2. Plug the phone into the computer with a USB cable.
3. Open the folder in Claude Code and tell it: **"Install the Segretario on my phone"**.

Claude reads the project instructions ([`CLAUDE.md`](CLAUDE.md)) and does everything itself: it checks the phone, installs the apps, sets up Linux and the bot, protects it from Android's background killing, and verifies that everything works. It only asks you for what only you can do: tap on the phone, create the Telegram bot and log in. You enter the bot token yourself with a script, so it never goes through the chat.

### Manual installation (no computer)
1. **Install Termux, Termux:API and Termux:Boot** from [F-Droid](https://f-droid.org/packages/com.termux/) or [Termux's GitHub releases](https://github.com/termux/termux-app/releases). Not from the Play Store: that version is outdated.
2. Open Termux and run:
   ```bash
   pkg install -y git
   git clone https://github.com/LEBAXX/segretario-android
   cd segretario-android
   bash installa.sh
   ```
3. The installer asks for:
   - your **bot token**: message **@BotFather** on Telegram and send `/newbot`;
   - your **Telegram ID**: message **@userinfobot**;
   - a one-time **Claude login**.
4. Open the **Termux:Boot** app once. In *Settings → Apps → Termux → Battery*, choose **"Unrestricted"**.
5. Say "hi" to your bot. 🎉

It takes about 20–30 minutes, mostly downloads.

---

## 🏗️ How it works

```
Android ─ Termux ─┬─ Termux:Boot  → autostart
                  ├─ crond        → automation schedule
                  ├─ watchdog     → fixes bot / Wi-Fi / services
                  └─ Debian (proot)
                       ├─ Claude Code + Telegram plugin  → the chat
                       ├─ claude -p (automations)        → scheduled jobs
                       └─ headless Chromium              → the browser
```

More in [`docs/come-funziona.md`](docs/come-funziona.md). Problems already solved, and how to avoid them, are in [`docs/problemi-risolti.md`](docs/problemi-risolti.md).

---

## 🔒 Security

- The bot only answers your Telegram ID and refuses requests to change who can use it.
- The bot token is protected: Claude is not allowed to read it, only the scripts use it.
- Turn on **two-step verification in Telegram**: whoever gets into your Telegram controls the bot.
- Set a **screen PIN** on the phone.

---

## ⚖️ Notes

Personal, unofficial project, **not affiliated with Anthropic, Telegram or WhatsApp**. Respect the terms of the services you connect. The WhatsApp module uses an unofficial library: read the warnings in its [LEGGIMI](moduli/whatsapp/LEGGIMI.md) first.

[MIT](LICENSE) license.
