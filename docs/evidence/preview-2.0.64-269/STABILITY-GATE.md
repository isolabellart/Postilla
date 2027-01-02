# Postilla Stability Gate — Preview 2.0.64 (269)
Data: 2027-01-02. Baseline 2.0.63 (268), PR #99, a9b2149c9acd1f63041aacc116165e06425894e7. Backup verificato: backup/postilla-2.0.63-b268-before-269-20270102. Originali verificati byte per byte: [README](README.md), commit 248f902a46bfc478743712d0beddfbcf831d844c.
## Diagnosi
- Colloquio scheduler: documentazione e sorgente upstream https://github.com/barrydeen/nostrarchives-api/blob/main/src/scheduler/mod.rs consultati 2027-01-02: AUTH immediato NIP-42, evento firmato stesso autore, 60s–90 giorni, limite 100 pending, REQ isolata per autore, EOSE; cancellazione kind 5 con ACK anche quando zero record. La risposta HTTP da ambiente limitato è 503 (Envoy): non dimostra lo stato del relay originario; handshake WSS e collaudo con Amber sul dispositivo restano da verificare. Nessun relay alternativo, nessuna pubblicazione di test.
- 268 poteva proseguire dopo 5s senza positivo AUTH. Collector installati prima dell'apertura; attesa AUTH positiva fino a 30s; verifica socket/sessione; finestra validata; no enqueue del messaggio schedulato; esito ACK esatto, cancellazione solo con un record cancellato. REQ isolata, errore invece di lista vuota su mancata conferma; nessuna modifica a grafica approvata salvo testo di errore funzionale. 
- Bozze: locale cifrato AES256-SIV/GCM via Android Keystore/EncryptedSharedPreferences, app allowBackup=false; chiave logica autore + dTag, commit sincrono su IO, record pending, tombstone e merge delle revisioni. Ripresa nella schermata Bozze e al ritorno della rete mentre aperta; sincronizzazione NIP-37/NIP-44 verso write relay, non note pubbliche; ACK richiesto per togliere pending. Articoli inclusi. Errore dedicato in 11 lingue; formattazione data/ora localizzata senza pattern inglese.
- Limiti: nessun fallback di programmazione locale automatico/offline, scheduler remoto richiede rete; conservare testo come bozza. Conferma reale relay/AUTH, persistenza su Android dopo riavvio e comportamento Amber **da collaudare**. Test unitari di politica non equivalgono a test strumentali.
## DFP / matrice
| Requisito | File/test | Evidenza | Esito |
|---|---|---|---|
| Planning, recupero, cancellazione | ComposeViewModel, DraftsViewModel, RelayPool, SchedulerPolicyTest | 12512.webp; upstream | CI e collaudo |
| Offline, riavvio, account, sincronizzazione | LocalDraftRepository, Compose/Article/Drafts VM, LocalDraftPolicyTest | 12513.webp | CI e collaudo |
| Messaggio salvataggio, data italiana | strings.xml 11 lingue, ComposeScreen, DraftsScreen | 12512/12513 | collaudo |
| 7 OK 268 | nessuna variazione al FGS, DM, notifiche, relay/account, media/Tor e layout normale; ripetere anche bozze online | commento 8297034495 | non ancora verificato 269 |
## Gate
VersionName 2.0.64, VersionCode 269, unica build firmata tramite workflow staging esistente. CI/CodeQL, firma, APK, SHA256 e collaudo reale da verificare. Nessun merge, tag/release o pubblicazione. DFP visivo da confermare sul dispositivo. 
