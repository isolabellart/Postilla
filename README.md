<p align="center"><img width="100" src="docs/launch-250/logo.png" alt="Postilla"></p>

# Postilla 2.5.0

**A place for things worth sharing.**

Postilla is an independent, open-source Nostr client for Android. Take a sketch from your camera roll to a Story, turn your notes into an article, or offer a finished work in your storefront. Readers can follow you, write to you or send a Lightning Zap.

[Download the latest signed APK](https://github.com/isolabellart/Postilla/releases/latest) · [Zapstore](https://zapstore.dev/apps/com.isolabellart.darkwispenhanced) · [Website](https://postilla.isolabellart.it.com) · [What's changed · EN / IT](docs/releases/v2.5.0.md)

## Security & Authenticity · Sicurezza e autenticità

**Production package / Package di produzione:** `com.isolabellart.darkwispenhanced`

**Official signing certificate / Certificato ufficiale di firma (SHA-256):**

```text
86868a3659729a6531f3e8a31d5dcfe04405e2a86866f3e0eb0abb6965cdb841
```

Compare the APK signing certificate with this fingerprint (for example using AppVerifier or `apksigner verify --print-certs`). The SHA-256 of the APK file itself is different and is listed in its [GitHub Release](https://github.com/isolabellart/Postilla/releases/latest). These checks establish authenticity and file integrity, not a guarantee of safety or exemption from Play Protect scans.

Confronta il certificato di firma dell'APK con questa impronta (per esempio con AppVerifier o `apksigner verify --print-certs`). Lo SHA-256 del file APK è diverso ed è indicato nella relativa [release GitHub](https://github.com/isolabellart/Postilla/releases/latest). Questi controlli verificano autenticità e integrità del file, non garantiscono la sicurezza assoluta né l'esenzione dalle scansioni di Play Protect.

## Smart Relay Discovery

**Not more relays, but more relevant ones.**

A friend sends you a listing. Your usual relays might never have seen it. Postilla can read relay hints in the link and check where the author publishes. When you choose **All** in Marketplace, it can also search external sources. Temporary connections leave your personal relay list intact. Postilla remembers useful sources for later searches.

This worked with Scruple Marketplace during testing. We also checked public listings on Barattolo, Plebeian and Conduit. Results depend on relay availability, access policies and retention. A listing can be readable even if its currency is unsupported for payment.

<p align="center"><img src="fastlane/metadata/android/en-US/images/zapstore/01-home.png" width="23%" alt="Home">
<img src="fastlane/metadata/android/en-US/images/zapstore/02-profile.png" width="23%" alt="Profile">
<img src="fastlane/metadata/android/en-US/images/zapstore/03-marketplace.png" width="23%" alt="Marketplace">
<img src="fastlane/metadata/android/en-US/images/zapstore/04-quick-follow.png" width="23%" alt="Quick Follow"></p>

## Make it yours

- **Get started.** Long-press a suggested profile in Quick Follow and confirm, or skip the step. Swipe between feeds and profile tabs.
- **Read and publish.** Write Markdown articles, replace covers, share photos and video, manage Blossom uploads in Media Center and follow Stories and live streams.
- **Open a storefront.** Publish NIP-99 listings, filter by category or location, keep a wishlist and contact sellers. Your profile can also point to an external store.
- **Talk privately.** Use encrypted NIP-17 messages and translate a conversation on demand. Legacy NIP-04 has different privacy properties.
- **Support creators.** Connect a compatible wallet through Nostr Wallet Connect and send Bitcoin over Lightning. Check the recipient, amount and wallet permissions before confirming.
- **Set the pace.** Expand one settings section at a time. Choose a theme, text size, tactile feedback and whether the bars hide as you scroll.

<p align="center"><img src="fastlane/metadata/android/en-US/images/zapstore/05-interface.png" width="23%" alt="Interface settings">
<img src="fastlane/metadata/android/en-US/images/zapstore/06-settings.png" width="23%" alt="Settings">
<img src="fastlane/metadata/android/en-US/images/zapstore/07-drawer.png" width="23%" alt="Account menu"></p>

## Identity and privacy

Postilla runs without Google Play Services. You can use an external signer such as Amber. Keep a safe backup of your keys. Public posts can be copied, and relays you contact can observe network requests. Review [privacy details](docs/PRIVACY.md) before choosing services.

## Development

Android · Kotlin · Jetpack Compose. For distribution, see [release signing](RELEASE_SIGNING.md). Report reproducible problems in [Issues](https://github.com/isolabellart/Postilla/issues) without private keys, messages or wallet credentials.

## Lineage and license

Wisp and Dark Wisp already provide much of the underlying Nostr functionality: relay-aware networking, encrypted messaging, remote signing, Lightning, feeds and rich media. Postilla builds on that shared work; it does not claim inherited capabilities as original innovations.

Postilla is an independent fork of [Dark Wisp for Android](https://github.com/barrydeen/dark-wisp-android), itself based on [Wisp](https://github.com/barrydeen/wisp). It is not affiliated with or endorsed by either upstream project. Distributed under the [MIT License](LICENSE).

Thanks to [Marc26z](https://github.com/isolabellart/Postilla/pull/66) for the contribution behind the Breez address update.

🟠 Follow the dot.
