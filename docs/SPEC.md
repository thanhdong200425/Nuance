# Nuance — Product & Technical Spec (v1)

> Project path: `/Users/thanh/myapps/active/nuance`  
> Nguồn ý tưởng: Todoist task `6jFxWfH7RGqv5JhH` — *"Xây 1 app mà có thể giúp mình tra từ theo kiểu tìm"*

## 1. Tổng quan & Mục tiêu
App cá nhân (single-user) giúp **tra cứu cách diễn đạt tiếng Anh theo ngữ cảnh & ý niệm** thay vì dịch máy từng từ, sau đó lưu 1 chạm và ôn theo **thuật toán FSRS 2 tầng** (nhớ nhanh + thực hành đặt câu *Apply* có AI sửa) trên cả **macOS** và **Android**.

## 2. Quyết định Sản phẩm & Kiến trúc đã chốt

| Hạng mục | Quyết định |
| :--- | :--- |
| **Tên app** | **Nuance** (`/ˈnjuː.ɑːns/` — sắc thái tinh tế giữa các cách diễn đạt gần nghĩa) |
| **Phạm vi tra cứu** | 1 ô tìm kiếm thông minh duy nhất, tự nhận diện 3 chiều: **(1)** khái niệm Việt → Anh (kèm so sánh sắc thái), **(2)** tình huống giao tiếp Việt → Anh (bôi sáng cụm đắt giá để lưu lẻ), **(3)** cụm từ Anh bắt gặp → giải thích nghĩa thật, sắc thái & ví dụ. |
| **Ôn tập & Apply** | Tự build **FSRS** 2 tầng: **Tầng 1 (Ôn nhanh)** — gợi ý tình huống Việt hoặc điền khuyết Cloze → bật ra cụm Anh; **Tầng 2 (Apply)** — tự đặt câu theo ngữ cảnh, AI chấm, diff lỗi & gợi ý câu tự nhiên hơn. |
| **Platform & Chiến lược** | **Shared Backend** + build **song song** 2 native app ngay từ v1: **macOS (SwiftUI)** và **Android (Jetpack Compose)**. |
| **Đặc quyền Native v1** | • **macOS**: Global Hotkey (`⌘⇧Space`) + Floating Panel (kiểu Spotlight/Raycast).<br>• **Android**: Text-Selection Action (`PROCESS_TEXT` trên menu Copy/Paste mở Bottom Sheet tra & lưu).<br>• **Cả 2 nền tảng**: Offline-first SRS (`SwiftData` / `Room`), đồng bộ ngầm với backend khi có mạng. |
| **Âm thanh & Phát âm** | **ElevenLabs TTS** (`eleven_flash_v2_5`, MP3 `128kbps`, giọng US/UK Infinity voices — dùng gói **ElevenLabs Starter** 30k credits/tháng ≈ 60k ký tự/tháng), cache file audio vĩnh viễn trên **Cloudflare R2** và local device để nghe lại offline. Giữ adapter **Google Cloud TTS** làm fallback qua env. |
| **Tổ chức kho từ** | Lưu 1 chạm không cần chọn deck thủ công. AI tự gắn tag ngữ cảnh/sắc thái (`#Work`, `#Casual`, `#Idiom`, `#Tech`…); hỗ trợ lọc & ôn theo tag hoặc toàn bộ kho. |
| **Nhịp ôn tập** | Nhẹ nhàng, không áp lực: mặc định tối đa **15 thẻ/ngày** (mới + đến hạn) + **1 notification lịch sự lúc 07:00 AM** (có thể điều chỉnh tự do trong Settings trên cả macOS & Android) khi còn thẻ đến hạn. Thêm **cảnh báo khi có hơn 5 thẻ đến hạn** (gộp Từ vựng + Writing, chỉ tính số thẻ còn trong hạn mức ngày của từng track): cách nhau tối thiểu 4 giờ, im lặng 22:00–07:00. Không làm streak đỏ. |
| **AI Provider** | Backend thiết kế adapter interface linh hoạt: mặc định dùng **Claude Haiku 5.5** (`claude-haiku-5-5` qua Anthropic API), giữ adapter **Gemini API** làm fallback (đổi hoặc phân tách model tra cứu vs chấm câu Apply bằng env). |
| **Backend & Hosting** | **TypeScript (Hono)** trên **Cloudflare Workers** + **D1** (SQLite database) + **R2** (cache audio TTS). |
| **Xác thực & Sync** | **Personal Bearer Token** (1 secret duy nhất lưu trong macOS Keychain & Android Keystore / `EncryptedSharedPreferences`). Không cần màn hình login. |
| **Ngôn ngữ thiết kế** | **Warm Editorial & Native Craft** (Things 3 / Craft / Apple Books):<br>• *Light*: warm paper `#FAF8F4`, surface `#FFFFFF`, ink `#1C1917`, muted `#6B645C`, terracotta `#C25934`, sage `#2F6F4E`.<br>• *Dark*: warm charcoal `#181715`, elevated `#22201D`, cream `#F5F2EB`, warm amber `#E07A52`.<br>• *Typography*: Android: Editorial Serif (headword tiếng Anh) + System Sans. macOS: SF Rounded (tiếng Anh) + System Sans (UI & giải thích tiếng Việt).<br>• *Thang sắc thái* (macOS): 5 mức từ Rất thân mật đến Trang trọng, luôn ghi tên mức và câu giải thích, không chỉ dùng màu. |

## 3. Cấu trúc hệ thống (Monorepo)

```text
nuance/
├── backend/                  # Cloudflare Workers (Hono + TypeScript)
│   ├── src/
│   │   ├── routes/           # /v1/lookup, /v1/apply/evaluate, /v1/tts, /v1/audio/:key, /v1/sync
│   │   ├── ai/               # Provider interface (Claude Haiku 5.5 primary, Gemini fallback) + JSON prompts
│   │   ├── tts/              # ElevenLabs TTS adapter (Google Cloud TTS fallback) + R2 cache lookup/store
│   │   └── middleware/       # Personal Bearer Token auth
│   ├── migrations/           # D1 SQL migrations
│   └── wrangler.toml
├── macos/                    # SwiftUI + AppKit (Floating Panel, Global Hotkey) + SwiftData
├── android/                  # Jetpack Compose (Material 3) + Room + PROCESS_TEXT
├── shared-spec/              # OpenAPI 3.1 spec dùng chung (openapi.yaml)
└── docs/                     # Tài liệu dự án (SPEC.md)
```

## 4. Schema cốt lõi (D1 + SwiftData/Room)

- `cards`: `id`, `term`, `ipa`, `part_of_speech`, `register`, `nuance_vi`, `example_en`, `example_vi`, `cloze_prompt`, `cue_vi`, `tags_json`, `audio_us_key`, `audio_uk_key`, `source_query`, `created_at`, `updated_at`, `deleted_at`
- `fsrs_states`: `card_id`, `due_at`, `stability`, `difficulty`, `elapsed_days`, `scheduled_days`, `reps`, `lapses`, `state`, `last_review_at`, `updated_at`
- `review_logs`: `id`, `card_id`, `mode` (`recall` | `cloze` | `apply`), `rating` (`1..4`), `user_sentence`, `ai_feedback_json`, `reviewed_at`
- `lookup_history`: `id`, `query`, `mode` (`vi_concept` | `vi_situation` | `en_explain`), `response_json`, `created_at`
- `tts_cache`: `audio_key`, `text`, `accent`, `voice_name`, `content_type`, `byte_size`, `created_at`

## 5. Bước tiếp theo
1. Tạo API key **Anthropic** (Claude Haiku 5.5) và copy API key từ **ElevenLabs** (gói Starter).
2. Điền `.dev.vars`, chạy migration D1 local & test endpoint backend đầu tiên.
3. Hoàn thiện từng tính năng song song trên macOS & Android.
