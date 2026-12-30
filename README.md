<p align="center"><img width="100" src="docs/launch-250/logo.png" alt="Postilla"></p>

# Postilla 2.5.0

**A place for things worth sharing.**

Postilla is an independent, open-source Nostr client for Android. Take a sketch from your camera roll to a Story, turn your notes into an article, or offer a finished work in your storefront. Readers can follow you, write to you or send a Lightning Zap.

[Download the latest signed APK](https://github.com/isolabellart/Postilla/releases/latest) · [Zapstore](https://zapstore.dev/apps/com.isolabellart.darkwispenhanced) · [Website](https://postilla.isolabellart.it.com) · [What's changed · EN / IT](docs/releases/v2.5.0.md)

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

## Fixes in 2.5.0

Fixes address stalled Story replies and reactions. The image cache limits repeat downloads. Crash reports use encrypted messages.

## Italiano · Postilla per Android

Postilla è un’app indipendente e open source per Nostr. Condividi uno schizzo in una Storia, raccogli le tue idee in un articolo o presenta un’opera nella tua vetrina. Chi ti segue può scriverti in privato o sostenerti con uno Zap in bitcoin.

[Scarica l’APK firmato](https://github.com/isolabellart/Postilla/releases/latest) · [Zapstore](https://zapstore.dev/apps/com.isolabellart.darkwispenhanced) · [Sito](https://postilla.isolabellart.it.com) · [Novità dalla 2.0.42](docs/releases/v2.5.0.md)

### Smart Relay Discovery

Apri un annuncio che un amico ti ha inviato. Se i tuoi relay non lo conoscono, Postilla può seguire gli indizi nel link e cercare dove pubblica l’autore. Nel Marketplace scegli **Tutti** per estendere la ricerca a fonti esterne. Le connessioni temporanee si chiudono dopo la ricerca e la tua lista resta invariata. I risultati dipendono dai relay disponibili. Trovare un annuncio non garantisce il supporto alla valuta indicata.

### Dentro Postilla

- **Primi passi.** In Quick Follow tieni premuto un profilo suggerito e conferma per seguirlo. Puoi anche saltare questo passaggio.
- **Home e profili.** Scorri tra i feed e le schede di note, articoli e gallerie. Dalla barra in alto apri le Storie e le dirette.
- **Pubblicazione.** Scrivi in Markdown, cambia copertina e immagini degli articoli e gestisci i caricamenti Blossom nel Media Center.
- **Marketplace.** Pubblica annunci, filtra per categoria o luogo e salva i preferiti. Dal profilo puoi collegare la tua vetrina.
- **Chat e Lightning.** Traduci i messaggi su richiesta. Per inviare Zap puoi collegare un wallet NWC. Verifica destinatario, importo e autorizzazioni prima di confermare.
- **Impostazioni.** Apri le sezioni a tendina per regolare tema, dimensione del testo, feedback aptico e barre a scomparsa.

### Identità e riservatezza

Postilla funziona senza Google Play Services. Puoi firmare con Amber. Conserva una copia sicura delle chiavi. I messaggi NIP-17 sono cifrati. Il formato precedente NIP-04 offre garanzie diverse. I contenuti pubblici possono essere copiati.

### Correzioni nella 2.5.0

Corretti blocchi nell’invio di reazioni e risposte alle Storie. La cache delle immagini limita i download ripetuti. I rapporti di arresto usano messaggi cifrati.

## Development · Sviluppo

Android · Kotlin · Jetpack Compose. For distribution, see [release signing](RELEASE_SIGNING.md). Report reproducible problems in [Issues](https://github.com/isolabellart/Postilla/issues) without private keys, messages or wallet credentials.

## Lineage and license · Origini e licenza

Wisp and Dark Wisp already provide much of the underlying Nostr functionality: relay-aware networking, encrypted messaging, remote signing, Lightning, feeds and rich media. Postilla builds on that shared work; it does not claim inherited capabilities as original innovations.

Postilla is an independent fork of [Dark Wisp for Android](https://github.com/barrydeen/dark-wisp-android), itself based on [Wisp](https://github.com/barrydeen/wisp). It is not affiliated with or endorsed by either upstream project. Distributed under the [MIT License](LICENSE).

Thanks to [Marc26z](https://github.com/isolabellart/Postilla/pull/66) for the contribution behind the Breez address update.

Postilla deriva da Dark Wisp per Android, a sua volta basato su Wisp. È un progetto indipendente con licenza MIT. Grazie a Marc26z per il contributo all’aggiornamento dell’indirizzo Breez. [Crediti di terze parti](THIRD_PARTY_NOTICES.md).

🟠 Follow the dot.
