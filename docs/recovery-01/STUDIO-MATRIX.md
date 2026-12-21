# RECOVERY-01 — Mappa Studio/approvazioni → sezioni
Ultime correzioni esplicite del 21 dicembre in #75 prevalgono. Le revisioni qui sono **citate nel mandato rev2.0 e in checkpoint F0**; il singolo prototipo originale con prova di approvazione non è stato integralmente recuperato. `Mandato` ≠ `mockup`.
Legenda: T = requisito testuale da mandato recuperato; V = riferimento visuale trovato (ma da verificare nesso alla revisione); M = mockup interattivo originale mancante; E = prova di difformità 2.0.51, non riferimento approvato. Tutti i gate restano aperti.

| Sezione | Studio/revisione citata | Evidenza oggi | Lacuna decisiva |
|---|---|---|---|
| Identità, palette, tipografia, icone | 37, 38, 38.1 + correzione finale pennellata | T; V O-01/O-03; asset implementati | M: prototipo e set icone approvato; F1-R01 KO |
| Header, online/relay, nav e filtri | 13, 24 e revisioni, 38.1 | T; E-51-01/02/03; README 2.0.42 | M; F2-R01/03/05/07/08 |
| Stories/Live, rail e Home | 10–13 | T; E-51-03 | M; F2-R04; approvazione vera linguetta/ritaglio |
| Smart Composer e preview | 26.2, 26.3 | T; contestazione proprietario | M, screenshot degli stati composer/preview |
| Smart Search | 28 | T; PR #72 esistente | M, verifica UI |
| Smart Context Menu | 27.1 sostituito da 38.2 | T; H-02/03 storici | M 38.2 + ordine/azioni approvate |
| Smart Chat DM | 17, 18 | T; README chat storico | M, dialoghi e stati approvati |
| Notifiche | 20 | T; README storico | M, set filtri e interazioni |
| Marketplace | 21, 21.3, 21.4 | T; README storico; segnalazione invarianza | M, card/tab e categorie |
| Listing, pubblicazione annunci | 34, 35.1 | T; segnalazione invarianza | M, dettagli ed editor |
| Essential Wishlist | 36.1 | T; V O-04 possibile riferimento | M, conferma approvazione asset |
| Profilo, vetrina | 22.3 | T; README storico | M, quattro tab e sottosezioni |
| Zapstore Developer Showcase | 32 | T | M, requisito verificabilità publisher |
| Social Constellation | 33 | T; H-04 storico | M, schema approvato |
| Wallet | 15 | T; README storico; segnalazione invarianza | M, card e menu operativi |
| Living Mark | 29.1 | T; V O-02 materiale organico | M, animazione e resa approvata |
| Media Center / Blossom | 23, 23.1 | T | M, grid e azioni server |
| Atelier Drawer | 30.2/30.3 | T; H-01 storico, E-51-01/02 difformi | M, trasparenza, voci e posizione approvate |
| Settings Accordion | 31.3 | T; H-05 storico | M, 8 accordion con stati interattivi |
| First Impression / splash onboarding | richiesta successiva 21/12, nessuno Studio concluso | Solo requisito preliminare, **non approvato** | Richiede progettazione + nuova approvazione documentata |
| README, Zapstore e screenshot launch | richiesta 20/12 | T: light su scuro, dark su chiaro | Approvazione futura della composizione |

## Contestazioni più recenti da non perdere
- [Drawer, pannello overlay, trigger filtri e 5 voci esatte](https://github.com/isolabellart/Postilla/issues/75#issuecomment-7920536491).
- [Tre screenshot 2.0.51 e F2 KO](https://github.com/isolabellart/Postilla/issues/75#issuecomment-7920693787).
- [Estensione a tutte le sezioni e FAB distanziato](https://github.com/isolabellart/Postilla/issues/75#issuecomment-7921507516).
- [Barra flottante con riquadro opaco](https://github.com/isolabellart/Postilla/issues/75#issuecomment-7923765560).
- Contestazione iconografia globale F1-R01 e prestazioni PERF-R01: seguire commenti originali in issue #75.
- Prestazioni positive: startup più rapido, assenza sfarfallio; passaggio Postilla → IsolabellArt rapido, inverso spesso lento (feedback qualitativo, non misurazione).

Per RECOVERY-02: espandere ogni area in righe atomiche approvazione/asset/file/commit/test, **ma non creare mockup autonomamente**. Bloccare la porzione senza originale o una nuova approvazione esplicita; non approvare per silenzio. Non avviare RECOVERY-03 finché mancano originali vincolanti.
