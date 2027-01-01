# Postilla 2.5.2 Stability Gate · Preview 2.0.63 (268)

Data: 2027-01-01. Mandato di Carlo Isolabella. Nessuna autorizzazione al merge o alla pubblicazione.

## Provenienza e backup verificati

- Release pubblica [v2.5.1 (267)](https://github.com/isolabellart/Postilla/releases/tag/v2.5.1), tag e ramo `release/postilla-v2.5.1` = `0b171250fb74fa5a2820cc8b5269e110e4b22d99`; main = `a201249bc595c36a98d891e078f9c8f9df40f565`. Non usare main come base.
- Backup [backup/postilla-v2.5.1-b267-before-stability-20270101](https://github.com/isolabellart/Postilla/tree/backup/postilla-v2.5.1-b267-before-stability-20270101), ref riletto e coincidente con tag.
- [Candidata firmata 267](https://github.com/isolabellart/Postilla/actions/runs/52830589770/artifacts/18275596038): digest dello ZIP ricalcolato `ff5c08f555b74106371b121ddfc8261cd1a4ee9e666539642c40b9b49343135f`. APK 47 792 575 byte, SHA-256 ricalcolato `255733408c2ccae73eef89a446e896dccaa1e57acd3c9a69acdbf5b4f953866b`, uguale alla release e al mapping. [Promozione](https://github.com/isolabellart/Postilla/actions/runs/52835616272) completata.
- [Archivio R8 cifrato](https://github.com/isolabellart/Postilla/actions/runs/52830589770/artifacts/18275251897), zip SHA-256 ricalcolato `77d03f8d55d2280ae6996c8f9a18e0251c3a929957d51bef459f6223fadc0c00`; test ZIP OK, presenti esclusivamente mapping.cms e provenance.txt. Digest CMS ricalcolato `86a123d94e48241c63370dd52116d3d41e0164d85fd42e1d6546a061f76ee330`, coincide con provenance. Identità R8 `a878fef448b288e494b60cddcfdecbc38abde6714c2278e1661882558d70eba2`, coincide esattamente con il crash, commit/run/attempt 1/APK corrispondenti. SHA-256 plaintext dichiarato `be4ed32318198fa9446b30beb934924274a465bcad3aaaa5ff55d70c1e60dcfb`, non ricalcolabile senza chiave privata offline. Non decifrato, nessuna chiave ricevuta/trasmessa, nessun mapping in chiaro.
- [Report integrale Pixel 8 API 37](stability/crash-b267-pixel8-20270101.txt) del 2027-01-01 22:19:09, fornito da Carlo; nessuna riproduzione fisica ancora.

## Diagnosi verificata del componente

Analisi in lettura dell'APK originale, senza SDK/Java/Gradle locale: classes2.dex, metodo `Lu73;.A(Context,Ltf5;)V`, unità di codice 201 `const-class Lcom/darkwisp/app/PostillaNotificationService;`, 203 costruttore Intent(Context,Class), 214 `invoke-virtual Context.startForegroundService(Intent)`, 218 `Context.stopService(Intent)`. I riferimenti DEX coincidono con il punto del report (PC 214, indicazione 215) e il metodo sorgente NotificationServiceController.apply. `Lu73;.l0(Context,String,List)V` invoca A al PC 50 e coincide per firma/struttura con updateDmRelays; classes.dex `Lci;.invoke` invoca l0 al PC 2160. La componente è quindi identificata con evidenza diretta dal DEX, non per congettura sul nome offuscato. Retrace integrale della catena resta da effettuare offline se necessario. La particolare condizione temporale che provoca il watchdog non è stata riprodotta.

Rischio confermato nel sorgente: ogni aggiornamento delle fonti DM chiamava startForegroundService, anche con servizio già attivo, e stopService poteva annullare una richiesta pendente. Android impone promozione rapida dopo startForegroundService ([documentazione Android](https://developer.android.com/develop/background-work/services/fgs/troubleshooting), consultata 2027-01-01). Il fix serializza le richieste, non cancella una promessa pendente, usa startService per refresh del servizio già promosso con fallback controllato, e ripromuove prima di leggere preferenze su IO.

## Audit FGS (manifest del tag 267)

| Componente | Evidenza | Intervento / limite |
|---|---|---|
| PostillaNotificationService specialUse | DEX sopra, controller, boot receiver, FeedViewModel callback onDmRelaysChanged, Navigation e NotificationSettingsScreen | Correzione start/refresh/stop; promozione prima di config; caricamento preferenze asincrono. Test gate aggiunti. Verificare su API 37, permesso notifiche concesso/negato, avvio a freddo, boot/upgrade, on/off rapido, cambi account, DM NIP-17/NIP-04. |
| WispPlaybackService mediaPlayback | AudioMediaSession/VideoMediaSession usano startService; Media3 gestisce foreground, stop se nessun player attivo; manifest e permessi coerenti | Nessun delta. Test play/pause, full screen, background, stop, sessione audio/video alternata. |
| TorService specialUse | TorManager usa kmp-tor foreground; boot fail-closed; tentativi di bind già presenti; Tor non è il servizio del crash | Nessun cambio a Tor, proxy o dipendenze; test Tor on/off, privacy fail-closed e cold start. |
| Main thread / lifecycle | WispApp inizializza ancora ObjectBox sul main, preferenze controller da vari call site, socket setup nel servizio; non è accertato che questo causi il timeout. | Lettura statica mirata, non misurazione su dispositivo. Non spostare globalmente ObjectBox, signer o runtime senza evidenza e test. |

API build: compileSdk 37, targetSdk 35, minSdk 26; nessun cambiamento. La validazione reale API 37 resta indispensabile.

## Matrice requisito, sorgente, approvazione, prova

| Requisito | Modifiche / file | Evidenza / verifica richiesta |
|---|---|---|
| FGS timeout 267 | NotificationServiceController.kt, NotificationStartGate.kt, PostillaNotificationService.kt | Test NotificationStartGateTest (cold, refresh, pending, stop, fail); prove fisiche sopra. |
| Programmazione nota: niente falso successo | ComposeViewModel.kt, RelayPool.kt | ACK positivo del relay scheduler per ID esatto; auth collector pre-connessione, riuso sessione, no coda EVENT disconnessa; testo e data rimangono in caso di mancato OK. Test PublishProgressTest, test relay reale con consenso di prova e account separato. |
| Recupero note programmate | DraftsViewModel.kt, RelayPool.kt, RelayEventDedupPolicy.kt | Collector prima del REQ e EOSE anche su lista vuota; query non contamina feed/local relay; previene dedup globale; rimozione soltanto dopo OK. Test RelayEventDedupPolicyTest; aprire due volte, vuoto, logout, errori relay, data futura. |
| Bozze | ComposeViewModel.kt, Navigation.kt, ComposeScreen.kt, DraftsViewModel.kt, ArticleComposerViewModel.kt | Save esplicito chiude solo dopo conferma; evita doppio autosave al dispose, preserva testo su errore; collector per account e subscription, revisioni ordinate NIP-01, cancellazione e reset; articolo non marcato clean senza conferma. Test relay con NIP-37, Amber, cambi account, due revisioni/tombstone, rete offline, riapertura, nessun dato perso. Autosave in route-scoped VM può ancora essere annullato da distruzione VM: collaudo necessario, non promettere persistenza offline. |
| DFP | Baseline [DFP 2.0.62](DFP-2.0.62.md), precedenti approvazioni della release 2.5.1 (PR #96, #98); risorse, font, asset, layout, palette, logo e package invariati in sorgente. ComposeScreen cambia solo abilitazione del bottone durante salvataggio; Navigation modifica il ciclo di vita, non layout. | Confrontare gli screenshot approvati dalla 2.0.62 e 2.5.1 in APK 268; non accettato prima di prova. Nessuna nuova risorsa o stringa. Il messaggio preesistente error_publish_unconfirmed è riusato. |
| Versioning | app/build.gradle.kts: 2.0.63 / 268 per unica Preview, package staging preesistente | CI staging e CodeQL; APK firmato, SHA/certificato/package, audit Google-free, mapping cifrato, collaudo DFP. Produzione 2.5.2 separata solo dopo consenso, versionCode nuovo. |

## Criteri di chiusura

1. CI staging/CodeQL completati, test unitari verdi, firma e provenienza APK controllate, scansioni riesaminate.
2. Una sola Preview con confronto grafico e prove su Realme e Pixel 8 API 37 (specifico crash). Se Pixel non disponibile, lasciare il caso aperto.
3. Provare avvio a freddo, ritorno background, rapida attivazione/disattivazione notifiche, relay refresh NIP-17, cambio profilo, boot/aggiornamento. Verificare notifiche DM reali senza duplicati. Tor on/off e audio/video.
4. Scheduler: futuro, rifiuto/assenza ACK, AUTH, riapertura, cancellazione, isolamento feed e local relay. Usare testo non sensibile, non anticipare l'invio; nessuna pubblicazione reale da CI.
5. Bozze: salva, riprendi, aggiorna, cancella, rete assente, errore signer, cambio account, chiusura e riavvio. Verificare che un errore non apra una falsa conferma. Articoli e note, senza modifiche grafiche.
6. Rischi e stato da aggiornare nella PR. Nessun merge, tag/release o pubblicazione senza approvazione esplicita di Carlo.

Stato iniziale: implementazione sorgente proposta; CI e collaudo non ancora attestati. Il crash è localizzato ma non dichiarato risolto prima della prova.
