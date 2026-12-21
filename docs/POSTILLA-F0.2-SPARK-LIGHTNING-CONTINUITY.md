# POSTILLA v2.5 — Forma & Pigmento • F0.2 Spark Lightning Continuity

Checkpoint preparation • 2026-12-21. Awaiting CI and owner device validation. No release, no merge, no F1.

- F0.1 Preview 2.0.45 (248) accepted by owner: 10/10 on Realme GT 7.
- Parent: 35dff50f672d3831f303c7f94489a8a77ef876bd
- Verified backup: backup/postilla-v2.5-f0.1-20261221 (same SHA).
- Proposed Preview: 2.0.46 (249). Package/signing workflow unchanged.
- Issue #64 and original PR #66: Marc26z, commit 8680b05e08ca03cb502af5f208691b20c86b079d. Credit preserved; original PR remains separate.
- Original fork CI/CodeQL required maintainer action; no execution of external fork workflow.

## Provider evidence (consulted 2026-12-21)
- https://github.com/breez/spark-sdk/blob/0.23.1/crates/breez-sdk/core/src/sdk/mod.rs — default MAINNET LNURL domain is breez.tips.
- https://github.com/breez/spark-sdk/blob/0.23.1/crates/breez-sdk/core/src/sdk/init.rs — SDK recovers owned Lightning address at startup.
- https://github.com/breez/spark-sdk/commit/e745ea1b67c5cf66f6197624ea4f07fd57377223 — 2026-11-02 upstream explains stale domain cache, subsequent SDK improvement.
- https://github.com/breez/spark-sdk/blob/0238768d8854263c9447455da615a20c91b1e41e/crates/breez-sdk/lnurl/README.md — documented alias mechanism, not a guarantee of production alias configuration.
- https://github.com/isolabellart/Postilla/issues/64 — community report of old versus new domain behavior.
- No verified official public cutoff date or guarantee of redirects found. Do not infer identity or recipient from domain substitution alone.

## Scope
Retain already-collaudato SDK 0.23.1 with an explicit LNURL domain configuration; wait for SDK-owned authenticated recovery, do not synthesize a financial address from a legacy cache. Pending/unknown addresses cannot be registered, copied or QR-coded through the Spark address setting; retry lookup/reopen online. No automatic creation/deletion/transfer, no changes to seed or storage directory. Current SDK may return legacy cache until recovery; if recovery fails do not claim new address is active. Only Spark path modified; external payment destinations, NWC, invoice generation, zap verification, fee calculation, key storage, history, balances, Smart Performance and Smart Image Cache unchanged. Localized messages in all 11 existing languages.

Profile migration requires exact matching legacy username, Spark current address from SDK, current account and explicit consent. Fetch recent signed kind 0 from configured connected read/write relays; abort without completed responses, valid current event or matching previous lud16. Preserve tags and unknown metadata; abort malformed JSON, changed profile or signer mismatch; relay acceptance required before local cache update. Decline remembered for account and exact address. Newly registered addresses also use the verified metadata path; if no signed prior profile is returned, user must use profile editor instead of risking field loss. No payments invoked.

## Acceptance checklist
1. Existing wallet opens; identity, balance and transaction list unchanged.
2. With network, recovered address, dashboard copy and QR all match the SDK-owned breez.cash address. Check after restart; offline/pending does not invent an address or offer unintended new registration.
3. New address setup suffix/availability; do not register if not needed.
4. Existing profile matching same legacy address offers consent showing exact old/new; decline leaves profile untouched; retry on another test account.
5. Explicit confirm with Amber: verified profile update persisted, other fields/tags unchanged; rejection/offline does not claim success.
6. Profile with different provider/username/modern or no address is not migrated. Account switch and wallet switch do not carry prompt or address across.
7. Generate unpaid invoice, verify amount/expiry; inspect send/Zap confirmation, cancel before any payment. Live transfer only if separately authorized by owner.
8. NWC existing connection, balance, history, QR unaffected; no secrets exposed.
9. F0.1 regression: PiP audio, previews, offline notice, per-account feed; Smart Image Cache and Amber/NIP-17.
10. CI, JVM tests, CodeQL, Google-free runtime and DEX audit, signed APK identity/digest and provenance; actual status recorded in PR after run.
