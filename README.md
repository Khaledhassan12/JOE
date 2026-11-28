<div align="center">

# 🎙️ JOE

### A call recorder for unrooted Android: phone and messenger calls

**Both sides of the call. No root. No computer. No second app.**

[![License](https://img.shields.io/badge/license-Apache%202.0-blue?logo=apache)](LICENSE)
[![Android](https://img.shields.io/badge/Android-12%2B%20(API%2031)-3DDC84?logo=android&logoColor=white)](#-phones-and-android-versions)
[![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Privacy](https://img.shields.io/badge/privacy-nothing%20leaves%20the%20phone-success)](#-privacy-and-permissions)

[✨ Features](#-features) · [📱 Messenger calls](#-messenger-calls) · [🚀 Get started](#-get-started) · [🏗️ Architecture](#%EF%B8%8F-architecture) · [🔐 Privacy](#-privacy-and-permissions) · [🛠️ Developers](#%EF%B8%8F-for-developers) · [📜 Credits](#-credits-and-licence)

Created and maintained by **Khaled Hassan** ([@Khaledhassan12](https://github.com/Khaledhassan12))

</div>

---

## 📑 Table of contents

1. [Features](#-features)
2. [Messenger calls](#-messenger-calls)
3. [Get started](#-get-started)
4. [Architecture](#%EF%B8%8F-architecture)
5. [Phones and Android versions](#-phones-and-android-versions)
6. [Privacy and permissions](#-privacy-and-permissions)
7. [For developers](#%EF%B8%8F-for-developers)
8. [Credits and licence](#-credits-and-licence)

---

## ✨ Features

| | Feature | What it does |
| :---: | --- | --- |
| 🎧 | **Both sides** | Records you and the other person, for phone and messenger calls. |
| 🔓 | **No root** | No root, no Shizuku, no computer. The phone sets itself up. |
| 🔒 | **Private** | No account, no cloud, no analytics. Nothing leaves the phone. |
| 📲 | **Messenger apps** | WhatsApp, Telegram, Viber, Google Meet, Instagram and Messenger, each with its own switch. |
| 🙋 | **Your rules** | Record every call or be asked first. Keep only some people's calls. |
| 🧹 | **Auto-clean** | Old or very short recordings clear themselves away. |
| 🔔 | **Honest alerts** | A notification for a silent recording, a recorder that is down, or a call that went unrecorded. |
| 📞 | **Answering machine** | Takes a message when you cannot answer a phone call. Off until you switch it on. |
| 🩺 | **Self-test** | Tells you in about a second whether your phone hands over both sides of a call. |

---

## 📱 Messenger calls

Each app has its own switch in Settings, off until you turn it on.

| App | Supported |
| --- | :---: |
| 💬 WhatsApp | ✅ |
| ✈️ Telegram | ✅ |
| 📹 Viber | ✅ |
| 🎥 Google Meet | ✅ |
| 📸 Instagram | ✅ |
| 🗨️ Messenger | ✅ |

Messenger calls need **Android 14 or newer**.

> [!NOTE]
> Instagram and Messenger recording uses the same path as the other messenger
> calls. It has not yet been confirmed with a real call on a phone.

---

## 🚀 Get started

1. 📥 **Install** the APK from [Releases](https://github.com/Khaledhassan12/JOE/releases).
2. 🧭 **Follow the setup.** The app walks you through Developer options, USB and
   Wireless debugging, and pairing. The phone pairs with itself.
   Full steps: [docs/SETUP.md](docs/SETUP.md).
3. 🔋 **Let it keep running.** On phones that stop background apps, allow JOE in
   the phone's own battery screen.
4. 🩺 Run **Settings → Diagnostics → Self-test** to check your phone.

---

## 🏗️ Architecture

### 🧩 Big picture

Android's `voice-call` audio source carries both sides of a call, but only
system-level identities may read it. The identity an ADB session runs as, the
**shell**, is one of them. JOE makes the phone its own computer.

```mermaid
flowchart LR
    subgraph phone["📱 Your phone - nothing leaves it"]
        direction LR
        app["🖥️ JOE app"]
        adb["🔌 Wireless debugging<br/>(adbd)"]
        rec["🎙️ Recorder<br/>runs as the shell"]
        file[("💾 Recording<br/>Opus file")]
        app -- "① pairs over 127.0.0.1" --> adb
        adb -- "② starts it" --> rec
        rec -- "③ records both sides" --> file
        app -- "④ collects it,<br/>authenticated" --> rec
    end
```

### 🔄 Life of a recording

```mermaid
sequenceDiagram
    participant U as 👤 You
    participant A as 🖥️ JOE app
    participant D as 🎙️ Recorder (shell)
    participant S as 💾 Storage
    U->>A: Set up once (pair with own Wireless debugging)
    A->>D: Start the recorder
    Note over D: Watches calls in the background
    U->>D: Phone or messenger call starts
    D->>D: Detect call, capture both sides
    D->>S: Write Opus file
    A->>D: Collect finished file (authenticated)
    A->>U: Notification + entry in Calls tab
```

### 📞 Messenger call detection

```mermaid
flowchart TD
    A["Audio mode = in communication?"] -->|yes| B{"A switched-on app<br/>is playing call audio<br/>AND using the mic?"}
    A -->|no| X["Not a messenger call"]
    B -->|yes| C["🎙️ Record both sides<br/>(your mic + the call audio)"]
    B -->|no| X
    C --> D["💾 Save recording"]
```

### 🗂️ Components

| Component | Role |
| --- | --- |
| 🖥️ **App** (`app/`) | Interface, settings, setup, recordings list, playback. |
| 🎙️ **Recorder daemon** (`shellserver/`) | Runs as the shell. Watches calls, captures audio, writes files. |
| 📲 **Messenger registry** (`VoipApps.kt`) | The list of messenger apps and their on/off switches. |
| 📚 **Docs** (`docs/`) | Setup manual, architecture, developer guide. |

More detail: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## 📶 Phones and Android versions

| | 📞 Phone calls | 💬 Messenger calls |
| --- | :---: | :---: |
| **Android 12 and 13** | ✅ | ❌ not allowed by Android |
| **Android 14 and newer** | ✅ | ✅ |

Whether a phone hands over both sides depends on its audio hardware: some give
both, some one, some silence. The **Self-test** answers it on your own phone.

---

## 🔐 Privacy and permissions

- 🚫 **Nothing leaves the phone**, and nothing is collected about you.
- 👥 **Contacts and call log are optional**, used only to name callers.
- 🔓 **USB debugging stays on while JOE is on.** Now and then, check
  *Wireless debugging → Paired devices* and remove anything you do not recognise.

The full permission list, with the reason for each, is in
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

> [!IMPORTANT]
> ⚖️ **Recording calls is your responsibility.** Consent law differs by country
> and sometimes by state. JOE records what you tell it to and warns nobody on
> your behalf.

---

## 🛠️ For developers

Build with **JDK 21** and an Android SDK with platforms 37 and 36 and
build-tools 36.0.0:

```bash
./gradlew assembleDebug   # build
./gradlew test            # run the tests
```

| 📄 Doc | Content |
| --- | --- |
| [Architecture](docs/ARCHITECTURE.md) | Design, features in depth, permissions. |
| [Development](docs/DEVELOPMENT.md) | Building and testing. |
| [Setup](docs/SETUP.md) | The end-user manual. |

---

## 📜 Credits and licence

JOE is released under the **Apache License 2.0**. See [LICENSE](LICENSE).

JOE is based on [JemRec](https://github.com/jemcik/JemRec) by Yevhen
Yemchynskyi, copyright 2026 Yevhen Yemchynskyi, licensed under Apache-2.0.
Changes by Khaledhassan12 include Instagram and Messenger call recording.

Third-party code and its terms, including an audio-only fork of
[scrcpy](https://github.com/Genymobile/scrcpy) in `shellserver/`, are listed in
[NOTICE.md](NOTICE.md).
