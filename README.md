# BountyScope — Mobile-First Multi-AI Bug Bounty Research Platform

**BountyScope** is an Android (Kotlin + Jetpack Compose) cybersecurity research assistant designed to help researchers discover authorized bug bounty programs, enforce strict scope and SSRF boundaries, inspect targets passively, cross-verify findings using multiple AI models, score severity with CVSS 4.0, and export human-approved Markdown/HTML reports.

## Architecture (Phases 1–10)
- **Phase 1–2**: Kotlin/Compose Material 3 dark theme, Google Sign-In (`CredentialManager`), Firebase App Check, per-user Firestore data isolation, global Emergency Stop.
- **Phase 3**: Public bounty directory client (`HackerOne`, `Bugcrowd`, `Intigriti`, `YesWeHack`, `Direct VDP`) + deterministic & AI `PolicyParser`.
- **Phase 4**: `ScopeAuthorizationEngine` (URL normalization, SSRF private/metadata IP block, DNS check, redirect validation, sliding-window rate limiter).
- **Phase 5**: `SafePassiveScanner` (non-destructive HTTP/TLS/CORS/cookie/`security.txt`/`robots.txt` inspection + Safe Lab mode + Firestore `ScanJob` history).
- **Phase 6**: Multi-AI abstraction (`Gemini` via Firebase AI Logic + `Claude` / `GPT` / custom compatible endpoints via `EncryptedKeyVault` + free offline `RuleBasedFallbackProvider`) with prompt-injection boundaries.
- **Phase 7**: 7-stage evaluation pipeline, Jaccard duplicate detection, dual-model cross-review (`MANUAL_REVIEW_REQUIRED` on disagreement), and interactive `Cvss4Calculator`.
- **Phase 8**: 9-point blocking `ReportQualityChecker`, human export approval gate, and secret-redacted Markdown/HTML `ReportExporter` + Android Share Sheet.
- **Phase 9–10**: Least-privilege `.github/workflows/android-ci.yml`, local Safe Lab `docker-compose.lab.yml`, `SECURITY.md`, and `docs/SETUP_GUIDE_ANDROID.md`.

## Free vs. Paid Components
| Feature | Cost | Notes |
|---|---|---|
| Google Sign-In, Firestore & App Check | Free tier | Firebase Spark plan covers starter usage |
| Gemini AI Agent (Firebase AI Logic) | Keyless / Firebase quota | Works out of the box without user API keys |
| Rule-Based Policy Parser & Offline AI Fallback | 100% Free | Zero external API usage |
| Public Bug Bounty Feed & Safe Lab | 100% Free | Uses public open feeds + local OWASP Juice Shop |
| Anthropic Claude / OpenAI GPT (Optional) | Paid by user key | Optional keys stored locally via Android Keystore |

See [`docs/SETUP_GUIDE_ANDROID.md`](docs/SETUP_GUIDE_ANDROID.md) for mobile quick-start instructions.
