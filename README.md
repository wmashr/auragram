<div align="center">

<img src="docs/assets/auragram-logo.png" alt="AuraGram Pigeon Logo" width="128" height="128" style="border-radius: 24px;" />

# AuraGram

### **The Privacy-First, Family-Safe, Zero-Clutter Telegram Client for Android**

*Think of AuraGram as the **Brave** approach to Telegram: fast, distraction-free, ad-free, AI-assisted, and safe for families, students, and focused minds.*

[![Website](https://img.shields.io/badge/Website-wmashr.github.io%2Fauragram-22D3EE?style=for-the-badge&logo=githubpages&logoColor=0B1220)](https://wmashr.github.io/auragram/)
[![Developer](https://img.shields.io/badge/Maintainer-@wmashr-10B981?style=for-the-badge&logo=github&logoColor=white)](https://github.com/wmashr)
[![Platform](https://img.shields.io/badge/Android-6.0%2B%20(API%2023--36)-0F172A?style=for-the-badge&logo=android&logoColor=2DD4BF)](https://github.com/wmashr/auragram/releases)
[![AI Engine](https://img.shields.io/badge/AI%20Shield-Gemini%202.5%20Flash--Lite-38BDF8?style=for-the-badge&logo=googlegemini&logoColor=0B1220)](https://aistudio.google.com/)
[![License](https://img.shields.io/badge/License-GPL%20v2%2B-14B8A6?style=for-the-badge)](LICENSE)

[🌐 Official Website](https://wmashr.github.io/auragram/) • [✨ Explore Features](#-interactive-feature-guide) • [🏗️ Architecture](#-how-auragram-shield-works) • [🛠️ Build From Source](#-build-from-source)

</div>

---

## 🌟 Why AuraGram?

Modern messaging apps are packed with algorithmic feeds, sponsored ads, noisy stories, and unmoderated public media that make them stressful for focused work and unsafe for kids and families.

**AuraGram** is an independent, open-source Android client built directly on top of official `Telegram-Android` (GPL v2+) with **privacy, family safety, and calm productivity** engineered into the core:

- 🛡️ **AI Family Safety Shield** — Gemini AI automatically screens public group/channel photos and verifies community links before joining, keeping feeds clean and kid-safe while leaving personal 1-on-1 DMs completely untouched.
- 🚫 **Zero Clutter & Ad-Free** — Hides Proxy Sponsor channels, sponsored channel ads, Stories, Similar Channels, and Premium/Stars upsell banners.
- 🤖 **Built-in Gemini AI Tools** — One-tap **AI Message Translation** and **AI Voice-Note Transcription** right from any message menu—no paid subscription required.
- ⚡ **Faster, Calmer, More Private** — 8-chunk parallel download boost, hidden phone number in Settings, hidden typing indicator, confirmation prompts before accidental voice/sticker/call sends, timestamps with seconds, double-tap to reply, and more.

---

## ✨ Interactive Feature Guide

Click any section below to explore what AuraGram includes out of the box:

<details open>
<summary><b>🛡️ 1. Family-Safe & Kid-Friendly AI Shield (Always-On Core)</b></summary>

- **Zero-Waste AI Trust Audit + Offline STEM Education Fallback:** Instead of burning API quotas scanning thousands of individual photos while you scroll, AuraGram pauses media in unverified public groups by default (**0 API calls**). When you tap **Trust Group (24h)**, Gemini AI verifies the **latest 10 messages** in **one single request**:
  - **AI Verified Safe** → Starts a tamper-proof **24-hour Telegram server-clock cooldown** before full media unlocks.
  - **AI Unavailable (Offline / Rate-Limited)** → Checks an offline dictionary of **35,000+ Combined Maths, Physics, ICT, and Revision 2026/2027 educational keywords**:
    - Study / Revision group match → **Auto-approved immediately** (so students never lose access to class diagrams or past papers).
    - Other clean groups → Starts a **48-hour server-clock cooldown** so you still unlock full images within 48 hours.
  - **Unsafe / Restricted** → Permanently denied.
- **Pre-Join Community Verification:** Before opening or joining a public channel/group (`t.me/username`) or invite link (`t.me/+...`), AuraGram AI reviews the community's metadata and latest messages in 1 check to keep unsafe communities out.
- **1-on-1 DMs & Group Avatars Stay Normal:** Direct personal chats with friends and family are never sent to AI and work normally, and standard group profile photos display cleanly.
- **Locked Safe Content Filter & Protected Discovery:** Global discovery search, Stories, Similar Channels, inline media bots, and the in-app browser stay cleanly out of the way.

</details>

<details>
<summary><b>🧹 2. Zero Clutter & Ad Removal</b></summary>

- **Hide Proxy Sponsor Channel:** Automatically suppresses the pinned proxy sponsor banner when an MTProto/SOCKS5 proxy is enabled.
- **Hide Sponsored Channel Messages:** Clean reading experience in public channels without injected ad cards.
- **Hide Upsell Clutter:** Removes Telegram Premium, Stars, Business, and Gift promotional rows from Settings.
- **Calm Feed:** Stories bar, channel recommendations, and bulk shared folder popups are disabled.

</details>

<details>
<summary><b>🤖 3. Client-Side Gemini AI Productivity Tools</b></summary>

- **AI Translate (Gemini):** Tap any message in any chat → **AI Translate (Gemini)** for instant natural translation with one-tap copy.
- **AI Voice-Note Transcription (Gemini):** Tap any voice message → **AI Transcribe Voice (Gemini)** to read audio messages silently in class, meetings, or transit.
- **Bring Your Own Key:** Works with your own free Gemini API key configured in `local.properties` or directly inside **Settings → AuraGram Shield**.

</details>

<details>
<summary><b>⚡ 4. Speed, Privacy & Chat Comfort</b></summary>

| Feature | Description |
| :--- | :--- |
| **Download Speed Boost** | Increases concurrent `FileLoadOperation` chunks to 8 parallel requests |
| **Calm UI Mode** | Pauses distracting auto-playing animated stickers and animated emoji |
| **Clean Attach Sheet** | Disables live camera preview when opening the gallery picker |
| **Phone Number Privacy** | Hides your phone number in Settings and account info (anti-shoulder-surfing) |
| **Stealth Typing** | Stops broadcasting `typing...` / `recording...` indicators |
| **Accidental-Tap Protection** | Confirmation prompts before sending voice notes, stickers, or placing calls |
| **Precise Timestamps** | Shows exact seconds (`HH:mm:ss`) on messages |
| **Profile ID & Datacenter** | Displays User/Chat ID & DC number on every profile (tap to copy) |
| **Double-Tap to Reply** | Double-tap any message to reply instantly instead of reacting |
| **Jump to First Message** | One-tap jump to the beginning of any chat or channel from the 3-dot menu |
| **Extended Tabs & Folders** | Toggleable: hide "All Chats" tab, move folder bar to bottom, or use icon-only folder tabs |
| **Hidden Chat Vault + Secret Code** | WhatsApp-style Secret Code: move chats to a hidden vault that disappears from Settings and unlocks only when you type your secret code in the main Search Bar |
| **Unlimited Local Pins** | Pin unlimited chats locally at the top of your chat list without hitting the 5-pin cap |
| **Android System Font** | Toggle between Android's native system font and AuraGram's bundled font |

</details>

---

## 🏗️ How AuraGram Shield Works

```mermaid
flowchart LR
    A["Incoming Group / Channel"] --> B{"1-on-1 DM or<br/>Trusted Group?"}
    B -- "Yes" --> C["✅ Full Normal Media<br/>(0 AI Calls)"]
    B -- "No (Unverified Group)" --> D["🛡️ Media Paused (Text-Only)<br/>(0 AI Calls While Scrolling)"]
    D --> E["User Taps 'Trust Group (24h)'"]
    E --> F["🤖 1 Gemini AI Audit<br/>(Latest 10 Messages + Metadata)"]
    F -- "Verified Safe" --> G["⏳ 24h Server-Clock Cooldown<br/>→ Unlocks Full Media"]
    F -- "Unsafe" --> H["🔒 Permanently Restricted"]
```

---

## 📊 Official Telegram vs. AuraGram

| Capability | Official Telegram | AuraGram |
| :--- | :---: | :---: |
| **Open-Source (GPL v2+)** | ✅ | ✅ |
| **1-Call AI Group Safety Audit (10 Msgs)** | ❌ | ✅ *(Gemini AI)* |
| **Pre-Join Community Safety Check** | ❌ | ✅ *(Gemini AI)* |
| **24-Hour Server-Clock Trust Cooldown** | ❌ | ✅ |
| **Hide Proxy Sponsor & Channel Ads** | Paid Only | ✅ *(Client-Side)* |
| **AI Message Translation** | Paid Only | ✅ *(BYO Gemini Key)* |
| **AI Voice-Note Transcription** | Paid Only | ✅ *(BYO Gemini Key)* |
| **Hide Phone Number & Typing Status** | Partial / ❌ | ✅ |
| **Confirm Voice / Sticker / Call Sends** | ❌ | ✅ |
| **Profile User/Chat ID & DC Display** | ❌ | ✅ |
| **Double-Tap to Reply & Jump to Top** | ❌ | ✅ |

---

## 🛠️ Build From Source

AuraGram keeps **zero private API keys or keystores** in Git. To compile your own signed APK:

### Prerequisites
- **JDK 17** (Eclipse Temurin 17 recommended)
- **Android SDK 36**, **Build-Tools `36.0.0`**, **CMake `3.22.1`**, and **NDK `27.2.12479018`**
- Your own free Telegram `API_ID` & `API_HASH` from [my.telegram.org](https://my.telegram.org)
- *(Optional)* A free Gemini API key from [aistudio.google.com/apikey](https://aistudio.google.com/apikey)

### Steps
```bash
# 1. Clone with submodules
git clone --depth=1 --recursive --shallow-submodules https://github.com/wmashr/auragram.git
cd auragram

# 2. Configure your local keys (git-ignored)
cp local.properties.example local.properties
# Edit local.properties with sdk.dir, TELEGRAM_API_ID, TELEGRAM_API_HASH, and optional GEMINI_API_KEY

# 3. Build the standalone release APK
./gradlew :TMessagesProj_AppStandalone:assembleAfatStandalone
```

Your compiled APK will be generated at:
`TMessagesProj_AppStandalone/build/outputs/apk/afat/standalone/AuraGram.apk`

> **Note for First-Time Sign-In:** Telegram delivers login verification codes first to an already logged-in Telegram session. Keep your existing Telegram session open while signing into AuraGram for the first time.

---

## 👨‍💻 Developer & License

- **Developer & Maintainer:** [**wmashr**](https://github.com/wmashr)
- **Website:** [https://wmashr.github.io/auragram/](https://wmashr.github.io/auragram/)
- **Upstream Base:** Built on the official open-source [Telegram-Android](https://github.com/TelegramMessenger/Telegram-Android) codebase.
- **Disclaimer:** AuraGram is an independent, unofficial open-source Telegram client and is not affiliated with or endorsed by Telegram FZ-LLC.
- **License:** Distributed under the **GNU General Public License v2.0 or later** — see [LICENSE](LICENSE).
