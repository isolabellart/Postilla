# Preview 2.0.57 · Inventario di conservazione del 28 dicembre 2026

Origine [259](https://github.com/isolabellart/Postilla/commit/45228a5e68be6376ab863f2624883551a5801028) e ripristino su ramo separato da backup/postilla-2.0.56-b259-20261228. Nessun downgrade con dati attivi.
[Approvazione per tutte le righe](https://github.com/isolabellart/Postilla/pull/86#issuecomment-8160563296) · [R1, sorgente e tavole](https://github.com/isolabellart/Isolabellart-Archivio/tree/9193d90f5f43c48815c5e18590f84e4d08cfd69f/Postilla/DFP/2026-12-28/Consolidamento).
Commit archivio 9193d90f5f43c48815c5e18590f84e4d08cfd69f. Lo stato iniziale della proposta è superato dalla ricevuta. Dati dimostrativi esclusi.

| Asset | Git blob verificato |
|---|---|
| HTML R1 | 83300839a7ead15e3cc1eebb83e916d2eed39aac |
| P · R1-profilo.png | 1e43f675b93a32f7223d1b5eab7277760d9a840e |
| S · R1-impostazioni.png | d50669cfa4e1c5c8fa8df906b6daab797d2961df |
| R1.md | 635cff2d9b9cf5ae98ba6d5518f3b7801550c2e5 |

Confrontati SHA-256 delle due PNG, HTML, marchio, relay e pennellate con R1.md e tracciati SVG delle 27 icone con gli XML. Le righe P riguardano UserProfileScreen.kt e ProfileSections.kt, le S SettingsHubScreen.kt, R1Settings.kt e Navigation.kt. Directory ui/screen sotto app/src/main/kotlin/com/darkwisp/app, salvo Navigation alla radice Kotlin del package. Per ogni riga valgono SHA, esiti e ricevute indicati nella PR della 260. Le prove su dispositivo restano da eseguire fino a registrazione. Nessuna accettazione automatica.

| ID | 259 → 260 | Prova sul dispositivo ed evidenza richiesta |
|---|---|---|
| P01 | Barra → barra e menu sull’avatar | Indietro, lente ripetuta, QR, condividi, copia npub, aggiungi/rimuovi/crea lista privata e pubblica, blocca/sblocca |
| P02 | Testata → copertina e identità | Ingrandisci banner e avatar, prova anello Storia, modifica proprio profilo, segui/smetti, DM, silenzia, verifica utente incompleto |
| P03 | Identità → biografia e collegamenti | NIP-05, segue te, espandi/riduci, hashtag, menzioni, vetrina NIP-99 e catalogo personale, contatori e avatar della rete |
| P04 | Pagamenti → azioni e metodi | Icona Bitcoin/fulmine, apri e annulla QR, Zap, privato ove previsto, CLINK, destinazioni NIP-A3. Nessun invio |
| P05 | Lista unica → sette sezioni | Verifica asse, bordi, interruzione, inversione, puntino, tap, scroll separati, rotazione e ritorno da dettaglio |
| P06 | Note e Risposte → schede 1 e 2 | Blocco e rivela, fissati, ripristino dopo repost, paginazione, bozze, articoli, schede galleria, avatar, anteprime, citazioni, hashtag, posizione |
| P07 | Azioni scheda → stesse schede | Risposta, repost, citazione, reazioni, traduzione, relay, Zap e dettagli, emoji, gruppi, Live, sondaggi, pin, elimina, liste, condivisione Storia, fatture, annunci, raccolte. Annulla azioni irreversibili |
| P08 | Galleria e Media → schede 3 e 4 | Tutti/foto/video, due colonne, apri dettaglio, immagine/video a schermo intero, modifica video, griglia media e paginazione |
| P09 | Relazioni e relay → schede 5–7 | Seguiti, petname, seguaci, caricamento, segui e apri profilo, relay R/W e suggerimenti |
| P10 | Visualizzatore Storie → avatar | Viste, reazioni, risposta, originale, profilo, elimina/conserva, stato Zap. Nessun pagamento |
| S01 | Interfaccia → Interfaccia | Tre temi e tre dimensioni, barre e aptica. Apri dettaglio per drawer, discovery, nuovi post, client, media e rete mobile, autoplay, layout, Stories/Live, ricevute, feed notifiche, icona Zap e diagnostica |
| S02 | Lingua da Interfaccia e Traduzioni → Lingua e traduzioni | Cambia lingua, verifica motore locale e DeepL, apri dettaglio lingue, modelli e chiave senza esporla |
| S03 | Notifiche → Notifiche | NotificationSettingsScreen.kt, permessi, servizio, menzioni, risposte, reazioni, DM, Zap, repost, Android, batteria e avvisi relay |
| S04 | Grafo, emoji, PoW, server, Media Center, Living Mark → Contenuti | Apri i sei percorsi e torna senza modificare contenuti |
| S05 | Chiavi, Sicurezza, Privacy, destinazioni e compatibilità DM → Privacy e sicurezza | Verifica navigazione e valore NIP-04 senza attivarlo né mostrare chiavi |
| S06 | Relay, salute → Relay | Apri entrambe le schermate e verifica ritorno |
| S07 | Cache, prestazioni, console e prova avvio → Prestazioni e diagnostica | Ritorno da cache anche via prestazioni. Prova avvio solo in staging |
| S08 | Versione e aggiornamenti da Interfaccia → Informazioni | Confronta versione, controllo manuale, sorgente, Zapstore, changelog, licenze e crediti. Diagnostica avanzata resta in Interfaccia |
| S09 | 18 voci e prova Preview → otto gruppi | Una apertura, richiudi, ritorno, ripristino preferenze, cambio account, font grande, IME, tre tasti, gesture e rotazione |

Confrontare su Android entrambe le viste chiare e scure con le tavole e il prototipo. Verificare il [collaudo 259](https://github.com/isolabellart/Postilla/pull/86#issuecomment-8160459422), DM Amber, memoria, fluidità e batteria. Restano aperti crash prolungato, report cifrato, Zap Storie e delta. Gate grafico aperto fino al confronto e all’accettazione. Nessun merge o pubblicazione.
