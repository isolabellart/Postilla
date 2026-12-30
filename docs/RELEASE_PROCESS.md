# Postilla — release process

## 1. Rules

- A public release starts from a staging candidate that passed CI and manual device testing.
- Record the staging commit and create a verifiable `backup/*` reference before preparing the release.
- Keep package IDs, permanent signing certificate, keystore and alias unchanged.
- Never reuse a published version code, Git tag or GitHub Release.
- Do not rebuild or replace a published release to repair a later Zapstore failure.
- Do not run a release or Zapstore workflow as part of ordinary integration work.

## 2. Staging and production candidate

1. Back up the verified public release, compare it with main, and build a signed staging Preview on the dedicated branch. Install it over the previous staging version. Its separate package cannot test production data migration.
2. Record the staging SHA, artifact SHA-256, test results and visual approval. Back up the accepted commit. Create the protected branch `release/postilla-vX.Y.Z` with the approved workflow, final version name, unused increasing code and bilingual notes in `docs/releases/vX.Y.Z.md`. Verify that approved app changes are intact. Run CodeQL on that branch.
3. Confirm the workflow revision on the selected branch supports the two operations below. The old workflow publishes immediately. If the selector does not offer both operations, stop.
4. Dispatch `postilla-release.yml` on that release branch with operation `candidate`. Leave both promotion fields empty and approval unchecked. This job has read access and does not publish. It tests, signs, checks package, version, certificate, Google-free runtime and DEX, then stores the APK and encrypted R8 mapping separately for 90 days. Retain the encrypted mapping and provenance in the authorized private archive before expiry. Never upload plaintext mappings or the recipient key.
5. Verify the APK SHA-256 against the summary, install the signed candidate over the official production version and complete the regression, migration and visual checks. Use a test device with an existing production installation. Downgrading over newer Android version codes is not a recovery plan. Record the candidate run ID, commit, SHA-256, certificate and device results. If anything changes, repeat with a fresh candidate and approval.

## 3. Promote the tested artifact

After explicit publication approval, the repository owner dispatches the same workflow on the same unchanged branch with operation `promote`, the candidate run ID, the tested APK SHA-256 and the device/DFP approval checked. Use `prerelease` only for an explicitly approved GitHub pre-release. A pre-release consumes its tag and code.

Promotion verifies the source run, commit, CodeQL, ZIP digests, APK, encrypted mapping provenance, package, version and signer again. It has no Gradle or keystore step. The workflow publishes the unchanged bytes under `Postilla-vX.Y.Z.apk` and compares the GitHub asset digest before handing that same hash to Zapstore. If the candidate expired or any check fails, stop. Never substitute an untested build.

## 4. Zapstore

The dedicated `zapstore-publish.yml` workflow is reusable by the release pipeline and also supports a manual dispatch with the exact tag for recovery.

Before publishing, it checks:
- the GitHub Release is stable, not draft and not a pre-release;
- the exact `Postilla-vX.Y.Z.apk` asset exists;
- package ID, version, version code, APK hash and certificate fingerprint match;
- the Zapstore delegated identity is confirmed through NIP-46.

After publication, the workflow checks that the catalog reports the same version code, APK hash and signing certificate. A successful `zsp publish` command alone is not sufficient confirmation.

Never run this workflow during reorganization, routine CI or staging validation.

## 5. Recovery

If GitHub Release succeeds but Zapstore fails, do not rebuild the APK, move the tag or recreate the release. Inspect the diagnostics and rerun only the Zapstore workflow manually with that already-published tag. Its preflight is designed to avoid duplicate publication and downgrades. The release and APK remain intact while Zapstore is repaired.

## 6. Recordkeeping

For each release record:
- source staging SHA and backup branch/SHA;
- release branch and commit;
- GitHub Actions run and conclusion;
- GitHub Release URL and asset name;
- APK SHA-256 and signing certificate SHA-256;
- Zapstore run and catalog confirmation.
