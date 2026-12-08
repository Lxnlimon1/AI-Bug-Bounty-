# Security Policy & Responsible Use

## Authorized Research Only
BountyScope is strictly designed for authorized bug bounty research, defensive security validation, and local Safe Lab education.

## Hardcoded Safety Controls
1. **Scope & SSRF Guard (`ScopeAuthorizationEngine`)**: Denies malformed schemes, embedded credentials, private/loopback/metadata IPs (except explicit `SAFE_LAB` `localhost`), out-of-scope rules, and cross-scope redirects before any HTTP call.
2. **Human-in-the-Loop**: Active probing (`humanApproved`) and report export (`humanApprovedForExport`) remain disabled until explicitly approved by the researcher.
3. **No Automated Submissions**: Reports are exported locally as Markdown/HTML or shared manually via Android Share Sheet.
4. **Secret Protection**: Optional third-party API keys are encrypted on-device via Android Keystore AES-256-GCM (`EncryptedKeyVault`) and automatically redacted from AI prompts, logs, and exported reports.

## Reporting Security Issues in BountyScope
Please do not disclose suspected vulnerabilities in BountyScope publicly before reporting them privately to the repository maintainer with minimal non-sensitive reproduction steps.
