# Smart Performance — documentazione tecnica F2.6 (21 dicembre 2026)

Baseline 2.0.50/253. Profilo selezionato salvato in postilla_performance/mode; default SMART; aggiornamento StateFlow. Nessuna telemetria.

| Politica | Intelligente (SMART) | Performance (FAST) | Risparmio (SAVE) |
|---|---|---|---|
| Prefetch opportunistico avatar | ritardo 180 ms, massimo due; stop su rete a consumo | 90 ms, massimo due; cellulare a consumo solo con esplicito permesso e cache non Wi-Fi-only | disabilitato |
| Media visibili | preferenze utente, rete attiva | identico | caricamento automatico e autoplay disabilitati; azione esplicita possibile |
| Video automatici | solo Wi-Fi, foreground, preferenza, no restrizioni e no PiP | identico | disabilitati |
| Buffer player inline | 4–16 s / target 8 MiB se non constrained e RAM >256 MiB | identico | 4–8 s / target 4 MiB; preview 1–2 s, 1 MiB in tutti i profili |
| Restrizioni OS, background, memory pressure | rispettate | rispettate | rispettate |
| Cache immagini / disco | impostazioni qualità separate; nessuna modifica agli originali | identico | qualità immagini configurabile separatamente |
| Relay, verifica firme, DM, notifiche, pagamenti, ricerca, storico | invariate | invariate | invariate |

Fonti interne: PerformanceMode.kt, RuntimePolicy.kt, MainActivity.kt, PublicImages.kt, ImagePolicy.kt, HttpClientFactory.kt, FeedScreen.kt. La modifica F2.6 evita prefetch SMART su connessione a consumo e invalida l'effetto viewport al cambio modalità. Non altera i meccanismi di riconnessione/REQ, autenticazione, cache persistente, verifiche e lettura dei contenuti. Le richieste esplicite restano governate dai consensi e preferenze esistenti.

L'osservazione dell'utente in treno sulla 2.0.50 è qualitativa. Nessuna percentuale su batteria, RAM o velocità è dichiarata. Confronto manuale: stessa cache, account, rete e modalità, 5 startup freddi/caldi, PSS/runtime/rete/REQ/counter presenti nel pannello Performance Preview, durata e condizioni annotati. Misurare consumo Android separatamente.
