# Nuance

Personal context-first English vocabulary lookup & FSRS spaced-repetition app.
Built around **Warm Editorial & Native Craft** aesthetics across a shared Cloudflare Workers backend and parallel native clients for **macOS (SwiftUI)** and **Android (Jetpack Compose)**.

## Monorepo Layout

```text
nuance/
├── shared-spec/          # OpenAPI 3.1 contract shared by backend, macOS, and Android
│   └── openapi.yaml
├── backend/              # Cloudflare Workers (Hono + TypeScript + D1 + R2)
│   ├── migrations/
│   └── src/
├── macos/                # SwiftUI + AppKit + SwiftData (SwiftPM macOS 15+)
│   └── Sources/NuanceApp/
├── android/              # Jetpack Compose + Material 3 + Room + PROCESS_TEXT
│   └── app/
└── docs/
    └── SPEC.md           # Finalized product & technical requirements
```

## Warm Editorial Design Tokens

| Token | Light | Dark |
| :--- | :--- | :--- |
| Background | `#FAF8F4` | `#181715` |
| Surface | `#FFFFFF` | `#22201D` |
| Ink | `#1C1917` | `#F5F2EB` |
| Muted | `#6B645C` | `#A8A095` |
| Accent (Terracotta / Amber) | `#C25934` | `#E07A52` |
| Saved (Sage) | `#2F6F4E` | `#68B88E` |

Typography: Android pairs **Editorial Serif** for English headwords with **System Sans**. macOS uses **SF Rounded** for English text and **System Sans** for UI and Vietnamese notes.

### Register scale (macOS)

Each word has a level from 1 to 5 (`registerLevel` in the API). Never show a level by color alone: always show its name, and one sentence about when to use it (`RegisterLevel.swift`).

| Level | Name | Light | Dark |
| :--- | :--- | :--- | :--- |
| 1 | Rất thân mật | `#B54B29` | `#EC8A64` |
| 2 | Thân mật | `#966300` | `#DDAA4C` |
| 3 | Trung tính | `#37754F` | `#72C097` |
| 4 | Công việc | `#25707C` | `#62B6C2` |
| 5 | Trang trọng | `#3B5C98` | `#93B1E8` |

## Quick Start

### 1. Shared Backend (`backend/`)
```bash
cd backend
cp .dev.vars.example .dev.vars
# Fill PERSONAL_API_TOKEN, ANTHROPIC_API_KEY, ELEVENLABS_API_KEY (and optional GEMINI_API_KEY / GOOGLE_TTS_API_KEY)
pnpm install
pnpm typecheck
pnpm db:migrate:local
pnpm dev
```

Generate a Personal Bearer Token:
```bash
openssl rand -base64 32
```

### 2. macOS App (`macos/`)
```bash
cd macos
swift build
swift run NuanceApp
scripts/build-app.sh   # release build in .build/Nuance.app
```

`build-app.sh` signs with your Apple Development certificate when the Mac has one. Then macOS does not ask for the Keychain password after each new build. Without a certificate it uses an ad-hoc signature.

The app supports macOS 15 and builds with Xcode 16. Liquid Glass appears only when you build with Xcode 26 or newer and run on macOS 26 or newer.

To test without your real cards and token, run a debug build with `NUANCE_STORE`, `NUANCE_API` and `NUANCE_TOKEN` (see `DebugOverrides.swift`).

### 3. Android App (`android/`)
```bash
cd android
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:compileDebugKotlin
```

## Daily Review Loop
- Default daily cap: **15 cards/day** (new + due).
- Polite daily notification at **07:00 AM** (customizable in Settings on both macOS and Android).
- Offline-first FSRS sync via `SwiftData` (macOS) and `Room` (Android) with `POST /v1/sync`.
