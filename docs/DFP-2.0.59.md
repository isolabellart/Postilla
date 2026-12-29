# Postilla Android · Preview 2.0.59 (262) · 29 dicembre 2026

Base della [PR 88](https://github.com/isolabellart/Postilla/pull/88) 5d409ccf50966cf194d1526d89ce5a2ed861746f · [22 prove superate](https://github.com/isolabellart/Postilla/pull/88#issuecomment-8181865844) · backup verificato backup/postilla-2.0.58-b261-20261229. Ramo staging/postilla-v2.0.59-20261229.
Archivio privato DFP del 29 dicembre, revisione 1ab2b2b5e2a12d9475e9d2647abcf32a7044e77b. Approvazione di Carlo in chat per la sola staging. Si applica la correzione finale «in alto a dx».

|Richiesta approvata|Originale o comportamento|Sorgenti principali|Verifica prima della build|Evidenza da acquisire|
|---|---|---|---|---|
|Z1 · Totali Zap|Ricevute verificate NIP-57|ZapReceipts, ZapTarget, ZapLedger, EventRepository, LiveStreamRepository, OutboxRouter, EventRouter, NotificationRepository|Filtri distinti per e e a, senza cursore delle notifiche. Conteggio per pagamento e somma in msat. Firme e vincolo di importo conservati.|Preview262Test, ZapLedgerTest, ZapReceiptTest. Confrontare lo stesso post fra viste, più relay e revisioni, senza pagamenti.|
|B1 · Avatar + scorrevole|Tavola B 261, StoryRail-261.kt|StoryRail|Un solo LazyRow con story-create prima della sequenza e gestore in fondo.|Video o verifica nei due sensi, tap + e nomi.|
|P1 · Pallino arancione e Articoli|R1 e ProfileSections-260.kt|ProfileSections, UserProfileScreen invariato|Blob identico al 260, raggio 3,5 dp, #B8734F. Articoli in terza posizione.|Profilo proprio e altrui, tap e swipe.|
|T1 · Tendenze con articoli|Schede 261|DittoTrendingQuery, FeedSubscriptionManager|Note e articoli richiesti separatamente. Ultima revisione per autore e identificatore.|Preview262Test, prova con indice Ditto disponibile e assente.|
|N1 · Nome e avatar Android|Notifica nativa e avatar in memoria della 2.0.42|PostillaNotificationService, NoticeIdentity|Profilo locale, cache limitata, fino a tre relay per eventi pubblici. Nessuna chiave abbreviata o identità della busta.|Preview262Test, Realme con account noto, sconosciuto e DM.|
|S6 · Pennellate in alto a destra|Avvio, asset chiaro e scuro 261, SplashScreen e FormaHeader|LoadingScreen|Fascia alta 60 dp sotto la barra di stato come in SplashScreen, asset intatti.|Confronto su avvio e riapertura in entrambi i temi.|

I controlli sul sorgente sono stati eseguiti. Test JVM, build e audit sono tracciati su Actions e nella PR. Confronto visivo e accettazione su telefono ancora aperti. Regole attive su main e release. Il gate grafico richiede accettazione esplicita. Nessun merge o rilascio autorizzato.

Per un post pubblico con ricevuta coerente il servizio Lightning può osservare l’indirizzo pubblico verificato e l’IP di uscita della richiesta HTTPS. Non vengono chieste fatture o inviati pagamenti. Relay, indice e chiavi del servizio possono essere incompleti o indisponibili.

## Identità dei file della revisione

|File|Git blob|
|---|---|
|app/build.gradle.kts|c78b8c7aff7b601197c640da0f29108354cd4589|
|app/src/main/kotlin/com/darkwisp/app/nostr/CatalogCapability.kt|7ad967c22b409c50492a606fb08838681ab3a60d|
|app/src/main/kotlin/com/darkwisp/app/nostr/ZapReceipts.kt|4d296bf4d385170a48d98804149ba198d3330f69|
|app/src/main/kotlin/com/darkwisp/app/NoticeIdentity.kt|5a12f92811249ce07a441738811fe2c36ee16fe8|
|app/src/main/kotlin/com/darkwisp/app/PostillaNotificationService.kt|f60a088206fe8e29c9d1c7e4c3a892803286dd1f|
|app/src/main/kotlin/com/darkwisp/app/relay/OutboxRouter.kt|aaffb374b85f07aa91f2e21d052f6be23fc1775a|
|app/src/main/kotlin/com/darkwisp/app/relay/RelayEventDedupPolicy.kt|95d06348f206c75931da89506038764bcb4fe00c|
|app/src/main/kotlin/com/darkwisp/app/repo/DittoTrendingQuery.kt|5c4ebef20bc542cbd0aea28edaf22c29359cb013|
|app/src/main/kotlin/com/darkwisp/app/repo/EventRepository.kt|9de3197a8d84404be06c8134f620492bada3584f|
|app/src/main/kotlin/com/darkwisp/app/repo/LiveStreamRepository.kt|ec29212c0bc4a04adf757315e2faac43183b4f19|
|app/src/main/kotlin/com/darkwisp/app/repo/NotificationRepository.kt|679ef1e7054c0103ebf20979f37b4a08affbb1d4|
|app/src/main/kotlin/com/darkwisp/app/repo/ZapLedger.kt|55bf630f6edde753ea763544a984b8d5cdf31fc9|
|app/src/main/kotlin/com/darkwisp/app/repo/ZapTarget.kt|b88aa73919a6876b21eae65744d974e9f4b6eee6|
|app/src/main/kotlin/com/darkwisp/app/ui/component/StoryRail.kt|a0510e027ddfec11633ecea025602009cfba7149|
|app/src/main/kotlin/com/darkwisp/app/ui/screen/LoadingScreen.kt|c9926ebb5e6000e852199fcf5b36a9806dfb3b47|
|app/src/main/kotlin/com/darkwisp/app/ui/screen/ProfileSections.kt|0beb225e18b0afa641e59df47ab50b25b69e5478|
|app/src/main/kotlin/com/darkwisp/app/viewmodel/EventRouter.kt|852996eadb90cd6e6180d838a488038e3a81fd07|
|app/src/main/kotlin/com/darkwisp/app/viewmodel/FeedSubscriptionManager.kt|86bfde7230778b129905fad234587a565d32e420|
|app/src/main/kotlin/com/darkwisp/app/viewmodel/FeedViewModel.kt|55a14004d2436695e7e6f7d0e3567e9eb576b0ec|
|app/src/main/kotlin/com/darkwisp/app/viewmodel/HashtagFeedViewModel.kt|824608c64015522c5b7697acab0bbbfdfacbaf26|
|app/src/main/kotlin/com/darkwisp/app/viewmodel/UserProfileViewModel.kt|bde7d0a899bdc5da439543a29dbfdb4c460ce896|
|app/src/test/kotlin/com/darkwisp/app/Preview262Test.kt|35a0b44c47ff37b1cb6b5dbeca66e6a29b2d27b9|
|docs/PRIVACY.md|a88251a48c37ea6979d5fb8162882c9af0f4b541|
