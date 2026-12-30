# H2 · Preview 2.0.62 (266) · 30 dicembre 2026

Mandato H2 di Carlo Isolabella. Solo stabilizzazione, nessuna autorizzazione al merge o alla distribuzione. Backup verificato `backup/postilla-h2-v2.5.0-b265-20261230` sul tag v2.5.0. PR basata su release/postilla-v2.5.0. Main a201249b ha 573 file Android differenti. Conservare anche la correzione Zapstore #94 quando si prepara la candidata.

| Confronto integrale dei due alberi | Risultato e rischio |
|---|---|
| [264](https://github.com/isolabellart/Postilla/actions/runs/52536270448) 156c24631f26395a3016b4b88f85935c03d0ce78 | SHA-256 b8533e9891129d84bc871fc7a55aa1537669bf69b1bcb33cdad65bd0b1556e3a. Staging eredita release, R8 e shrinking attivi su entrambe. Package con suffisso .staging, dati, cookie e preferenze separati. Firma CI dopo la build staging. |
| [265](https://github.com/isolabellart/Postilla/actions/runs/52608069122) dbb383ed91135befa3348820b03c76bd7b5a15c3 | APK firmato in release, SHA-256 aa0ec3475eab9a56b2e3d050094391bf01b609c2f26d49eb15d18e8a1bb3e2af ricalcolato. [Zapstore 52672105488](https://github.com/isolabellart/Postilla/actions/runs/52672105488) conferma lo stesso hash e codice 265. |
| 16 file diversi | Gradle cambia solo nome e codice. Workflow release aggiorna l’elenco screenshot. README, note, logo, sette PNG e zapstore.yaml editoriali. Nessun altro delta in dipendenze, flavor, regole R8, manifest, rete o risorse Android. Nessun source set esclusivo delle varianti. I contatori immagini dipendono dal build type. |
| #92 dopo il collaudo | CatalogLogin e CatalogAuth più test. Vincoli HTTPS, ciclo di vita e consenso. Rischio concreto sul documento locale. Nessun cambiamento al feed video o alle cancellazioni. |
| Da v2.0.42 | Verificati preferenze rete, modifiche persistenza eventi, buste DM e valori opzionali. Nessuna modifica dello schema ObjectBox individuata. Provare l’aggiornamento reale con storico, account, preferenze, cookie e cache già presenti. |

| H2 · sorgente | Evidenza e test | Stato da confermare |
|---|---|---|
| 01 · DeletedEventsRepository, StartupCoordinator | DEX 265 classes2, PC 1874 → 25 → 32 → 13. EventRepository kind 5, markDeletedAddress, copia di deleted_event_addresses durante scritture concorrenti. Indici concorrenti e salvataggi aggregati su IO separati per account. DeletionIndexTest. | Stress relay, eliminazioni, account A/B/A e riavvio. Il secondo scrittore preciso non compare nello stack. |
| 02 · ImagePolicy | Filtro DNS e destinazione scartava il prefisso NAT64 standard. Controllare anche IPv4 incorporato. ImagePolicyTest. Nessuna modifica alle preferenze di traffico o a Tor. | Ipotesi per il Pixel. Avatar via Coil indipendenti dal tap richiesto di default su rete mobile. Media3 usa un altro client. Provare 4G, Wi-Fi, handover, più host e caricamento manuale. |
| 03 · RichContent, GalleryCard, ArticleScreen, ArticleMarkdown, FullScreenVideoPlayer | Il feed metteva in pausa il player e ne creava un altro perdendo lo stato al ritorno. Stessa istanza e trasferimento superficie per i clip inline. Live e PiP mantengono il percorso dedicato. | Verificare nero, pausa, posizione, volume, rotazione, standby, uscita e risorse. |
| 04 · CatalogLogin, CatalogAuth | Documento HTTPS locale monouso con messaggi vincolati alla singola apertura. Rimosso il conflitto tra loadDataWithBaseURL e filtro del frame principale. Logout del profilo con attesa callback cookie. CatalogDocumentTest e CatalogAuthTest. | Verificare dieci passaggi H2 su più WebView, sessioni scadute e browser ordinario. Nessuna prova sul server in produzione. |

DFP 264 R1 6163631fe572acc80b3c04802921d170ca49f367, nove blob verificati e otto checksum conformi. Alberi res 79f123377b120c2581d4d3dd6fc98a58cb1d02dd e assets fffab6f14d6213261ebd7c5f38a5423af99a68a4 invariati. Confronto screenshot e accettazione su dispositivo aperti per entrambe le varianti. Ruleset 27744883 e 27745069 attivi, nessun controllo DFP imposto da GitHub.

Candidata proposta 2.5.1 (267). L’updater usa releases/latest, nome canonico, versione crescente, digest e firma. Richiedere lo stesso commit, certificato, SHA-256 collaudato, mapping cifrato e nessuna ricompilazione. Nessun esito fisico implicito nella CI.
