# POSTILLA F2.6 — checkpoint rev1.1 — 21 dicembre 2026
Baseline 2.0.50/253 10bd56bb4c597becf1f9e290b7517ef1f5b6580e; backup verificato backup/postilla-v2.5-f26-20261221; main de2ef2937fb3e196b68b743390be24c7ab2408c6. CI 50824765876/50824765891 success baseline. Target 2.0.51/254 disponibile al controllo iniziale. Originale rev2.0 letto integralmente, F2 checkpoint riusato, screenshot 12225 visionato (pulsante Pubblica articolo coperto). Studio originali eseguibili non tutti recuperati; First Impression esclusa.

## F2.6.1 — connect public notification and bookmark hashtags
Causa confermata: NotifPostCardParams e i due NoteActions di ReferencedNotePostCard non propagano onHashtagClick; inoltre anteprime prive di callback creano LinkAnnotation inattive. Collegamento a openHashtag in notifiche/bookmark, reply pubbliche, guard per note private e assenza di falsa affordance. ThreadScreen già propagava il callback; da verificare tocco UI e Markdown nel follow-up. Nessuna compilazione ancora.

## F2.6.1 — continue hashtag routing across quotes and article markdown
Completato passaggio esplicito via card e quote compatte senza introdurre azioni fittizie nei bookmark; guard contenuti privati. Articoli: testo, titoli, quote, liste e tabelle con grammatica hashtag Unicode, senza trasformare codice e link Markdown in ricerche. Validazione composable e test automatici ancora richiesti.

## F2.6.2 — independent Stories and Live visibility
Rimosso accoppiamento dai due setter e dai due toggle. Le preferenze esplicite esistenti prevalgono e fallback legacy Stories/Live/None mantenuto, anche quando manca una delle chiavi; nessun opt-in forzato. Feed già gestisce due flag indipendenti ed espliciti filtri Stories/Live. Le sottoscrizioni condivise con profili/indicatori/notifiche non vengono disabilitate arbitrariamente; da verificare ottimizzazione mirata e test.

## F2.6.9 — reserve measured floating chrome and system insets
Root cause: Scaffold bottom slot reported layout(0,0), content ignored padding, editor relied on 88dp. Replaced with measured slot, actual system bottom WindowInsets, consumeWindowInsets for destinations; capsule hidden with IME; fixed offsets removed/reduced across 16 audited public app screens. Fullscreen video/status remain within safe viewport. Gesture/3-button, font scale, keyboard, scrolling, modal, and real-device interaction must still be verified; no claim of manual gate passed.

## F2.6.3–5 — measured relay snapshot, compact counters and direct chat
Contatori da snapshot effettivi e deduplicati, stesso elenco relay, limite visivo 99+ con semantica completa. Accesso DM nel pannello presenza tramite route esistente, niente protocollo nuovo. Misura EOSE passiva per feed pubblico su singolo socket, un campione/30s, non RTT, nessun ping/REQ aggiuntivo; disconnessione nasconde valore, reconnect reset. Stato collegato/scollegato reale; fase connecting non dedotta da assenza dati. Test e UI da validare.

## F2.6.4 — actual connection attempts and measured EOSE explanation
Aggiunta fase connecting dalle reali transizioni connect, senza timeout fittizi o richieste aggiuntive; spiegazione EOSE vs RTT in 11 lingue. Header spazio numerico stabile e scalabile. Verifica UI e test a gate.

## F2.6.6 — adaptive speculative media policy and documented modes
Audit delle tre modalità effettive: differenze prefetch 180/90ms, SAVE senza autoplay/prefetch e buffer ridotto; safety flags comuni. SMART evita trasferimenti speculativi su rete a consumo, FAST mantiene permessi espliciti, cambio profilo invalida effetto viewport. Nessun cambio a protocolli, connessione o cache persistente. Documento tecnico per il futuro lancio, nessuna metrica inventata.

## F2.6.7 — polish story tiles and measured Atelier anchor
Propria Story e creazione allineate alla tile 48dp con avatar/plus, profili aggiornati via Flow per tile, niente riordino durante scroll. Con Stories nascoste niente gruppi elaborati nella rail; discovery condivisa per profili/live/deep-link/notifiche preservata. Drawer ancorato all'altezza reale del chrome, chiuso all'IME; ulteriori compensazioni fisse eliminate. Nessun redesign First Impression.

## F2.6.8–9 — regression tests and quality gate safeguards
Aggiunti 13 test mirati: preferenze quattro combinazioni e compatibilità legacy, IME/auto-hide, policy prestazioni, misure EOSE, token hashtag Unicode/URL. Quote/footnote e URL maiuscole propagano correttamente ricerca. Pannello non avvia feed su relay privati non configurati per lettura pubblica. Nessun test eseguito localmente; gate GitHub Actions e collaudo fisico da eseguire.

## Preview 2.0.51 (254) — signed candidate for F2.6 gate
Numerazione riverificata: nessuna ref staging/2.0.51 o tag v2.0.51 esistente; ultima release pubblica v2.0.42. Solo incremento versione/build, package e firma invariati. Avviare staging CI e CodeQL; bloccante collaudo UI fisico gesture e 3 pulsanti, senza merge/pubblicazione.

## F2.6.9 — exhaustive floating navigation visibility matrix
Branch staging aperto e PR #74 draft; creazione ref ha avviato soltanto CodeQL (workflow staging filtrato per path). Aggiunta matrice completa 16 combinazioni e aggiornamento fast-forward staging per attivare test/build. Nessun cambiamento alle pipeline.
