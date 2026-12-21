# F2.0 — Hashtag Navigation Continuity — checkpoint 21 dicembre 2026

Baseline approvata 2.0.49 build 252, SHA 68b381c41c9b0a6609d7c978d98c8f57afe93617; backup verificato backup/postilla-v2.5-f2-20261221. main de2ef2937fb3e196b68b743390be24c7ab2408c6. CI baseline 50805983238, CodeQL 50805983340 success; 568 test da report precedente. Mandato Forma & Pigmento rev2.0 recuperato integralmente, F0/F1.1 e approvazioni consolidate; sorgenti eseguibili degli Studio non tutti disponibili.

Audit 21/12 riutilizzato: UserProfileScreen e NavHost non passavano callback hashtag; stesso difetto precedente alla 2.0.49. Implementazione: callback comune su route esistente, profilo note/pinned/replies/bio, quote compatte, chiavi remember, protezione tap stesso hashtag, identificatori subscription distinti tra destinazioni. Preserva case e Unicode (tag relay esatti), nessuna nuova ricerca, nessuna modifica a cache o protocolli. Non estendere implicitamente la ricerca pubblica ai DM.

Stato: modifica sorgente e test unitari aggiunti, NON ancora compilata/collaudata. Da verificare: nav Compose back/posizione in profilo, gallerie, articoli e altri renderer, subscription effettive, Unicode, case, test CI; audit rimanente F2.0 prima del gate. F2.1–F2.5 non ancora implementate. First Impression esclusa. Branch feature per checkpoint senza staging ad ogni commit; staging/2.0.50-f2-atelier-navigation-20261221 resta alla baseline fino a validazione finale. Nessun merge o pubblicazione.

## F2.1 — header (parziale, non validato)
Panel inline presenza e relay, esclusivi e chiudibili, avatar 42dp max due righe, link profilo e connessioni reali, espansione URL/copia e navigazione relay, nessun polling. Rimosse duplicazioni drawer. Le statistiche esistenti non espongono RTT passivo corrente: stato Connected/Disconnected, non inventare ms. Restano da verificare layout 48dp, trasferimento filtri/avatar in F2.2, visuale compatta e stato account. Nessuna compilazione o collaudo ancora. F2.0 follow-up d144ea9 ha rimosso argomento non supportato dalla card bozze articolo.

## F2.2 — bottom navigation (checkpoint intermedio)
Header 48dp e tre azioni. Barra conserva capsule/inset, quattro destinazioni, triangolo filtri, avatar; Wallet solo dal drawer. Riusa filtri effettivi ALL/text/articles/gallery/polls/marketplace/stories/live. Foto/video/audio/link separati non esistevano nella baseline: da implementare o mantenere evidenza senza fingere. Avatar attualmente apre Home/drawer; global overlay non ancora migrato (F2.5). Lampo 1s; animazioni e riduzione movimento da validare. Non compilato.

## F2.3 — Home (checkpoint intermedio)
Stories & Live nello stesso LazyRow prima delle quattro sezioni. Tile 48dp con avatar sovrapposto, clipping vero del corner, linguetta estratta dal path originale del marchio, preview video solo se presente e nessun autoplay. Live apre dialog titolo/autore. Ordine stories stabilizzato durante scroll; archivio, gruppo proprio, composer e viewer conservati. Aggiornato headerCount per ReadingPosition e viewport. Restano controllo dot/iconografia, nuove categorie, test e sincronizzazione. Nessun test automatico eseguito.

## F2.4 — chrome (checkpoint intermedio)
Stories/Live e sezioni nello stesso AnimatedVisibility, barra inferiore con lo stesso stato esistente; auto-hide default true soltanto se preferenza non presente. Gating su scroll e startup per non nascondere le barre a ripristino iniziale, header fisso. Tab 48dp icon-only, semantica ed indicatore dot; sparkle senza persona. Da collaudare flicker, offset e safe area su dispositivo. Non compilato.

## F2.5 — Atelier Drawer (checkpoint intermedio)
Drawer globale da avatar, non cambia destinazione alla apertura, pop-up focusable ancorato sopra barra, rispetta preferenza lato accessibile, chiusura back/route/account. Riutilizza contenuto e percorsi originali, callback logout estratta senza alterare operazioni, wallet refresh solo apertura, Anon/Tor preservati. Nuove voci Media Center e Living Mark; Communities conservate perché distinte da Rooms. Nessun cambiamento a protocolli o storage. Da verificare compilazione, layout e navigazione reale; F2.0–F2.5 implementazione sorgente intermedia, non gate superati.

## Consolidamento filtri
Nuove categorie foto/video/audio/link con classificazione locale tramite renderer RichContent e imeta; i filtri storici Galleria/Sondaggi/Marketplace/Tutti restano disponibili. Nessuna richiesta aggiuntiva. Test aggiunti. Versione candidata 2.0.50 build 253; tag/ramo staging non risultavano occupati all'avvio, necessaria verifica prima della promozione. Tutti gli esiti automatici e manuali rimangono in attesa.

## Pre-CI follow-up
Corretti due Flow<Int> profilo (collectAsState initial 0), altezza effettiva del box header, rimozione collector Home non più usati, fallback nav filtro, selezione circolare e pulsazione limitata del dot notifiche. Nessun test ridotto. La CI precedente è stata avviata per il candidato bbe044e; il nuovo SHA la sostituisce usando concurrency già presente, non due staging distinte.
