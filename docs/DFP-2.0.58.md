# Postilla 2.0.58 (261) · Verifica DFP, 29 dicembre 2026

Solo Preview, nessun merge. [PR 87, base 260](https://github.com/isolabellart/Postilla/commit/abf1d405feeaf40ad87c51740b7b3f31d96be657) · [Backup verificato](https://github.com/isolabellart/Postilla/tree/backup/postilla-2.0.57-b260-20261229) · [2.0.42](https://github.com/isolabellart/Postilla/tree/e2515ff92a01e16f83d0cbecf57a8e71ec31dac0).

L’approvazione dell’autore del 29 dicembre si applica a tutte le righe. [Mandato, tavole A/B, hash, sorgenti e immagini di riferimento](https://github.com/isolabellart/Isolabellart-Archivio/tree/14fb9efcd39c3922442d27d553ddfb2d89d86acf/Postilla/DFP/2026-12-29/2.0.58). PDF SHA-256 2a1d4b6c49d5062a8897f96ddf3f0744ece0c4c3fc3f5385ac7801b5693300d7. PDF e tavole riletti byte per byte. A 7f7dbb245688f4b7b7374a0086dc692d5d80f8d4b6e5040b281b60c1835693c1. B 1ed7f9d74c529f89c708c387e2e55c42761e707815effad45b245c94e4705840.

|ID · mandato|Riferimento approvato|File (SHA in fondo)|Prova ed evidenza richiesta|Esito prima della build|
|---|---|---|---|---|
|L1 · §2|Campo e aiuto|ProfileEditScreen, profile_links|11 lingue, salva e riapri, tastiera, dati preesistenti|77 stringhe XML verificate|
|L2 · §2–3|Matrice tre destinazioni|ProfileData, ProfileRepository, ProfileViewModel, CatalogCapability, Preview261Test|Website solo nel profilo, Vetrina nel drawer. Negozio su entrambi. Vuoto apre NIP-99 autore. Prova due account, metadati, relay e riavvio|Controllo sorgente, test e dispositivo aperti|
|L3 · §2–3|Drawer sotto Profilo, R1|UserProfileScreen, WispDrawerContent, Navigation|Confrontare due autori, shop e sito, drawer sempre dell’account attivo|Verificati percorsi seller, browser e catalogo|
|W1 · §3|Menu e consenso|CatalogLogin, CatalogCapability|Apri e chiudi, raggiungi ultima voce in verticale/orizzontale, verifica redirect esterno, logout, consenso e isolamento|Simulazione JS su sei altezze, due tagli con limite precedente. Da riprodurre e misurare in WebView|
|P1 · §3|R1, ic_bolt 2.0.42|UserProfileScreen|Proprio senza graffetta né pulsante Zap, altrui con DM e Zap, entrambi con e senza Lightning, Monero e CLINK. Annullare senza pagare|Confronto 18 dp, box 24 dp, gap 8 dp e selezione Bitcoin/fulmine|
|A1 · §4|A, R1|ProfileSections, UserProfileScreen, Preview261Test|Note, Risposte, Articoli, Galleria, Media, Seguiti, Seguaci, Relay. Tap, swipe diagonale, annulla, ritorno, rotazione, liste distinte|Indici e collegamenti verificati, confronto screenshot aperto|
|A2 · §4|A, scheda articolo 260|Nip23, UserProfileViewModel, UserProfileScreen, Preview261Test|Autore, aggiornamento a parità di coordinata, d vuoto, cronologia, assenza articoli, blocco, interazioni e Zap|Riuso dei flussi, prove relay e CI aperte|
|B1 · §5|B, prima icona 260 e ordine 242|StoryRail|Storia propria dopo il +, avatar 52 dp, badge 24 dp e 2 dp di distacco, nickname centrato troncato, filetto solo non viste, scadenza e archivio|Nessuna richiesta anteprime nella barra. Verificare temi, font e viste|
|B2 · §5|B, onde Live|StoryRail|Badge oro e onde nere, registrazione pulsazione, apertura stream, creazione, condivisione|Pulsazione solo nelle celle Live, viewer invariato|
|G1 · §6–7|Baseline 260|build.gradle.kts, test e diff della PR|CI, CodeQL, identità, DEX, R8. Collaudare feed, Broadcasting, risposte, reazioni, Zap su articoli, hashtag, immagini, DM, profili, impostazioni, Marketplace e wallet|Gate aperto|

### Limiti e collaudo

Il client considera la dichiarazione esplicita bancarella dei profili esistenti, usa website per un sito ordinario. Per un nuovo URL inserito dal titolare controlla via HTTPS le risposte anonime di /api/nostr/me e /api/nostr/login/challenge, senza redirect o cookie. Una risposta non valida o irraggiungibile ricade su Website. Si può reinserire e salvare il link per riprovare. Nessun sondaggio quando si visita un profilo. La compatibilità non autorizza una firma. Riferimenti [server](https://github.com/isolabellart/Bancarella/blob/d1173cd983dbdf435c614acc851f84a8351ac5cd/server/index.js#L3083) e [menu](https://github.com/isolabellart/Bancarella/blob/d1173cd983dbdf435c614acc851f84a8351ac5cd/client/src/styles/bancarella-original.css#L2248). Il test logico misura lo spazio dalla posizione reale fino al bordo visibile meno 8 px. Non conferma la causa sul Realme.

I ruleset 27744883 e 27745069 risultano attivi. Main richiede PR e test, i rami di release sono protetti da cancellazione e riscrittura. Nessun controllo DFP obbligatorio rilevato nelle regole. Tenere la PR in bozza. R1 è la tavola di progetto. Mancano catture native della 260 e del dettaglio Lightning della 242. Registrare screenshot di entrambe le tavole e del profilo, video Live e prove su Realme prima di dichiarare conformità. Nessuna credenziale o dato privato nelle evidenze.

### Impronte Git dei file della Preview

- `f82f63b77ee6663b163695ad5ff316c23f6a6cb5` · `app/build.gradle.kts`
- `50a2903ac252a8dd8d49479c422a1b1212f84505` · `app/src/main/kotlin/com/darkwisp/app/CatalogLogin.kt`
- `724d33252439a1fc190243c9662ab338903f64ce` · `app/src/main/kotlin/com/darkwisp/app/Navigation.kt`
- `b838204da25d5b7db6593b47862de0dea13cad19` · `app/src/main/kotlin/com/darkwisp/app/nostr/CatalogCapability.kt`
- `aec77e92da8e42e845642dcf9074f014d7f2cd61` · `app/src/main/kotlin/com/darkwisp/app/nostr/Nip23.kt`
- `b678b4d42812f269fd5e253fc57c00ead4618d93` · `app/src/main/kotlin/com/darkwisp/app/nostr/ProfileData.kt`
- `c02dab035f116f4f35db8b0c5e2986ba66462128` · `app/src/main/kotlin/com/darkwisp/app/repo/ProfileRepository.kt`
- `ee35f3d51f9bdd84c3cca7ef32bf34e34a7e8f6a` · `app/src/main/kotlin/com/darkwisp/app/ui/component/StoryRail.kt`
- `6d1d585fd43d7b37a3f99e9fa88a16120cea266d` · `app/src/main/kotlin/com/darkwisp/app/ui/component/WispDrawerContent.kt`
- `78533200bcc6427f3cb42de8cf354c3bf5e6604c` · `app/src/main/kotlin/com/darkwisp/app/ui/screen/ProfileEditScreen.kt`
- `7a2871a65710ceb30011a20b5027413333a92e9b` · `app/src/main/kotlin/com/darkwisp/app/ui/screen/ProfileSections.kt`
- `d4f0eb7df9e64051406e4c9cdda88869026bb3c3` · `app/src/main/kotlin/com/darkwisp/app/ui/screen/UserProfileScreen.kt`
- `c668e3093a37bf724b41fc8ba7d0be30d30c8f2e` · `app/src/main/kotlin/com/darkwisp/app/viewmodel/ProfileViewModel.kt`
- `e6560d6f04db1df37dde502bf538b8e1057e1ece` · `app/src/main/kotlin/com/darkwisp/app/viewmodel/UserProfileViewModel.kt`
- `626803422bf4452c0323bc3447ba2c86e757f076` · `app/src/main/res/values-de/profile_links.xml`
- `6788ed4c53cf925a5671ee3c271af3e23860e9c0` · `app/src/main/res/values-es/profile_links.xml`
- `8fb8996f6da9bace70202225205748b214c57406` · `app/src/main/res/values-fr/profile_links.xml`
- `a44565bed0e42ff8c73cb3e4a273da1b4cf8ed8f` · `app/src/main/res/values-it/profile_links.xml`
- `123feea07f59e0fe9e386693c637a0772fe0da91` · `app/src/main/res/values-ja/profile_links.xml`
- `72fc431245555a65a82a709d9837ff433ff711c6` · `app/src/main/res/values-ko/profile_links.xml`
- `4a85ff4e491524465507ff3d841191511b7a8740` · `app/src/main/res/values-nl/profile_links.xml`
- `c110b71b73d34768dea4a20c0cb109f30a641702` · `app/src/main/res/values-pt/profile_links.xml`
- `bd482f84df3dc4cb78e2bb74e8459df67aae6f16` · `app/src/main/res/values-ru/profile_links.xml`
- `4245b77f9c477cc08cd9916db7f7954a8503cff2` · `app/src/main/res/values-zh/profile_links.xml`
- `2492f1c8ed50b579fbb094843b1beb881e9bd9f3` · `app/src/main/res/values/profile_links.xml`
- `3b63c65767f4d360163907db864a086c9b9cce19` · `app/src/test/kotlin/com/darkwisp/app/Preview261Test.kt`
