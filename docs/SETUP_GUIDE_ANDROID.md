# Android Quick-Start Guide (Beginner Friendly)

## 1. Sign In & Safe Defaults
1. Launch **BountyScope** and tap **Sign in with Google**.
2. Your workspace automatically initializes **OWASP Juice Shop (Local Safe Lab)** in **Passive-Only** mode (`humanApproved = false`).
3. The red **Emergency Stop** button in the top bar or Overview card immediately cancels running passive scans and blocks every outbound check.

## 2. Discovering & Importing Programs (Phase 3)
1. Open the **Programs** tab -> **Discover**.
2. Pick a platform (`Safe Lab`, `HackerOne`, `Bugcrowd`, `Intigriti`, `YesWeHack`, `Direct VDP`) and filter by **Paid Bounty** or **VDP Only**.
3. Tap **Import** to save a program into your workspace, or switch to **Policy Parser** to paste policy text and extract in-scope domains, exclusions, and rate limits automatically.

## 3. Verifying Scope & Running Safe Passive Scans (Phases 4–5)
1. Open **Scan & Scope** -> **Scope Guard** to test any URL or redirect header against SSRF, private IP, and scope rules before scanning.
2. Switch to **Safe Scanner**, pick an authorized program, and tap **Run Safe Passive Inspection** to collect real HTTP status, TLS cipher, `security.txt`, `robots.txt`, and header observations.
3. Check **Scan History** to view synced scan jobs.

## 4. Multi-AI Brain & Encrypted Vault (Phase 6)
1. Open **AI Brain** to choose your Primary model (**Google Gemini** runs keyless via Firebase AI Logic; **Rule-Based** runs 100% free offline) and Secondary cross-review model.
2. Optionally add **Claude** or **OpenAI** keys inside **On-Device Encrypted API Key Vault** (AES-256-GCM via Android Keystore; never synced to cloud).

## 5. Verification, CVSS 4.0, Quality Gate & Export (Phases 7–8)
1. Open **Findings** -> select any observation -> **Open 7-Stage, CVSS 4.0 & QC Export**.
2. Run **Dual-AI Cross-Review**; if models disagree, status automatically becomes `MANUAL_REVIEW_REQUIRED`.
3. Adjust **CVSS 4.0** metrics to align score and severity.
4. Resolve every blocking warning in the **9-Point Quality Control Gate**, enable **Human Approved for Export**, and export clean **Markdown** or **HTML** via Android Share / Clipboard.

## 6. Running a Local Safe Lab (Optional Desktop Docker)
```bash
docker compose -f docker-compose.lab.yml up -d
```
Target `http://localhost:3000` (or `http://10.0.2.2:3000` mapped via `localhost` Safe Lab rules in Android emulator).
