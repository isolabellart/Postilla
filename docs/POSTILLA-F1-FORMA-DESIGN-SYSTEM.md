# POSTILLA v2.5 — Forma & Pigmento | F1 Design System
Revisione del mandato 2.0 — 21 dicembre 2026.

## Baseline e gate
- Base collaudata: Preview 2.0.46 (249), `daa085ccf4dad9b6c1d647cbce98186a11bcfd33`, F0.2 12/12 su Realme GT 7; F0.1 10/10.
- PR F0.2 #69, checkpoint F0.2 associato. Backup indipendente verificato `backup/postilla-v2.5-f0.2-20261221`: medesimo SHA.
- F1 Preview 2.0.47 (250), ramo dedicato. Nessun merge, release o pubblicazione Zapstore. main intatto. F2 bloccata fino al collaudo.
- Riferimenti: mandato rev2.0 e Studio 24.8, 29.1 (solo riferimento cromatico/materico, nessuna modifica Living Mark), 37, 38.2; correzione finale iconografia universale 24 dp e materiali Dark/Light. Non tutti i prototipi interattivi originali erano recuperabili come sorgente; forme già implementate e specifiche approvate sono conservate, resa da confermare in Preview. Non spacciare screenshot di riferimento per schermate renderizzate.

## Fondamenta
- Palette esatta avorio #F5F0E6, ebano #292B2A, pigmento #B8734F, pietra #817C70, oro #D8B363, dot #F08331. Ruoli testati: foreground light #8C4B31; neutri #625D54 e #B8B1A5; errori accessibili #9E3029/#FF9A90. Superfici e selezione traslucida (0,15); capsule già esistente 0,88; menu 0,94 per contrasto. Nessun gradiente introdotto.
- Manrope 400/500/600 locali, con fallback Android per CJK, simboli/emoji. Font upstream: Google Fonts distribuzione del progetto Manrope, blob Git `75274da58537d6123b14f2cd0c355ad4681fc2b3`, SHA256 `3ae11c49db0455a3cc33e37d380f20fdb8c7f8b41dc07625c177e3d87a9d6ae6`; upstream metadata commit `6f81ebecdf65e4463b798cc07b16a4f8d5216917`, fonte https://github.com/google/fonts/tree/main/ofl/manrope (consultata 21-12-2026). Licenza SIL OFL 1.1 in assets/licenses/manrope-OFL.txt; istanze statiche ricavate con fontTools 4.61.1, 678 codepoint, Latin/Cyrillic, feature tnum verificata; nessun servizio, runtime o rete Google Fonts. CJK (ja/ko/zh) usa il font di sistema. Niente nuovi SDK o dipendenze.
- Titoli 20sp semibold; titoli articolo 22sp (headlineMedium), nomi 15sp, note 16sp, menu 14sp, secondario 12sp, contatori 11sp tnum, saldo 32sp tnum, pesi disponibili. Piccolo/Medio/Grande 14/16/18sp al riferimento corpo 16sp e scala font Android; migrazione della preferenza legacy large_text. 11 lingue complete per nuove stringhe. Gli elementi grafici ufficiali (logo, wordmark, avatar) non vengono ridisegnati né scalati dalla preferenza testo.
- Iconografia: 24dp, stroke 1,75dp, target 48dp per controlli condivisi, 85 vettori geometrici, mapping per 95 nomi/azioni esistenti, preservando glifi di stato/brand senza equivalente e indicatori inline non interattivi. Componenti FormaIcon, FormaIconButton, FormaTopAppBar, PostillaNavigationTab, PostillaDropdownMenu, WispBottomBar, PostillaSettingsTitle. Nessun cambio alla posizione o disponibilità delle azioni. Home: pennellata dietro header e 24dp tab già disponibili, barra flottante e logo invariati; non anticipare F2 (6 slot, drawer, presenza, stories/live, scroll) o riordino menu F4.
- Riferimento materico originale `pennellate per nuova grafica postilla.webp`, SHA256 `d2f7739b99c4e543601295afa01d251c9a5caa040c0561f6a5728d0e0714a768`. Due ritagli pixel del pigmento e maschere alpha per rimuovere fondo, senza testo, screenshot, vettorializzazione o generazione di pigmento sintetico. 134 × 79 pixel ciascuno, WebP lossless. Risorse locali statiche, alpha selettiva (0,32 senza azioni, 0,20 con azioni) e contenuti sopra l'arte; nessun timer, download o animazione.
- SHA256 risorse:
  - manrope_regular.ttf ad415dd773b99e64aaba91864cabd1e4c78fc004fa49f6d402dd159b9e24411a
  - manrope_medium.ttf 6a1a5608cb4a952b1d0c4f9171949dfa601025fcbc23c01737bedd18871a7d6e
  - manrope_semibold.ttf 2ee4b4cf44d06f53b0e51b21c093d917a8b2ce6f9d6a6d163b9add886d739603
  - forma_pigment_dark.webp f852c0a2ad0a42c14c6a680b2f03306ef9593c0043aafb7f6f5a40d2f44bc574
  - forma_pigment_light.webp 05b6dd7aadeeb86ea633f170fb2f89a925ddebd3bcd01c9dcef0a015bb0ee913

## Confini e rischi
Nessun cambiamento a protocolli, wallet Spark/NWC, relay, pagamenti, repository dati, permessi, firme, package, cache, Smart Performance, image pipeline e sessioni. Nessun pagamento reale. Il cambiamento alle preferenze riguarda solo la dimensione testo e aggiorna in modo compatibile il booleano precedente. Altre preferenze restano intatte. I glifi piccoli funzionali non interattivi (stato, emoji, contatori, player, media) non sono forzati a 24dp; i controlli V2.5 non ancora implementati restano demandati alle rispettive fasi. Il cambio di metrica tipografica può influire sulla densità, le lingue lunghe e il rendering CJK: verifica manuale obbligatoria. La famiglia Manrope non comprende corsivo nativo. Nessuna dichiarazione di font/schermata perfetti senza dispositivo; il test automatico misura ruoli di contrasto, non ogni pixel compreso il pigmento.

## Gate manuale mirato
1. Avvio, logo ufficiale invariato, Home Dark/Light, pigmento materico aderente al riferimento, nessun bordo di screenshot o animazione.
2. Header in Home, Chat, Notifiche, Wallet, Marketplace, Profilo, Media Center, Settings; coerenza 24dp, allineamenti, contrasto e leggibilità.
3. Barra flottante, selezione, dot, notifiche e animazioni esistenti; stesso comportamento e gesto aptico.
4. Menu nota: icone, 24dp, moderazione/azioni esistenti e selezione corretta, nessuna azione persa. Controllare tap di traduzione/tre puntini.
5. Impostazioni: tre dimensioni, persistenza dopo riapertura, nessun reset delle preferenze.
6. 11 lingue incluse giapponese, coreano, cinese, russo; nessun carattere mancante e nessuna etichetta critica troncata; provare testi grandi e font Android aumentato.
7. Screenshot Dark/Light su Realme GT 7: conferma visiva prima di F2.
8. Amber, cambio account, DM NIP-17, modalità offline, Smart Performance, Smart Image Cache, PiP/autoplay, Marketplace e wallet Spark/NWC senza eseguire pagamenti. Verifica build, firma, APK, audit Google-free e regressioni.
