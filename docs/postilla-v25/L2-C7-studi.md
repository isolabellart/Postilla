# Postilla v2.5 · L2 · C6–C7 · verifiche indipendenti del 26 dicembre 2026

Indicazioni per il collaudo e la fattibilità. Nessun nuovo motore, formato di pagamento, servizio o aggiornamento in app autorizzato. Fonti GitHub consultate alla revisione indicata. Le asserzioni dei rispettivi README non sono prove di interoperabilità.

## Aggiornamenti incrementali

La voce è presente in L2 C7 e nel promemoria del 22 dicembre. L'obiettivo di 1–2 MB riguarda il trasferimento. La fattibilità per Postilla non è ancora dimostrata. Confrontare in Actions APK ufficiali dello stesso canale, package e firmatario. Matrice minima con due passaggi consecutivi e uno con una versione saltata. Tenere separati staging e produzione. Conservare per ciascuna coppia digest iniziale e finale, byte originali, byte trasferiti, rapporto, picco RAM, tempo, spazio temporaneo e digest ricalcolato dopo applicazione. Non usare dimensioni del diff dei sorgenti come stima.

Un futuro progetto richiederebbe firma del manifesto, verifica della base esatta, autenticità e dimensione della patch, file temporaneo, ricostruzione byte per byte, SHA-256 del file finale, package, certificato e versione crescente prima della consegna all'installatore Android. Prevedere conferma richiesta dal sistema. Se la base diverge, manca spazio, il file è troncato o il download si interrompe, conservare l'installazione corrente e offrire l'APK integrale verificato. Nessuna modifica di GitHub Releases o Zapstore. Misure non eseguite e nessun updater introdotto.

## Live

[NIP-53](https://github.com/nostr-protocol/nips/blob/d3918715dcf5419cb8f17d93d580754112f6119c/53.md) descrive l'annuncio indirizzabile 30311. Il solo annuncio non risolve acquisizione, codifica e consegna dello stream. Con emittente esterna il dispositivo può limitarsi alla gestione dell'annuncio, previa verifica della sorgente e del suo stato. Con trasmissione nativa servirebbero destinazione concordata, autorizzazioni contestuali a camera e microfono, encoder compatibile e controllo immediato di arresto. Restano da misurare consumo, temperatura, bitrate, costi di distribuzione e comportamento su chiamata, rotazione, cambio rete, revoca dei permessi e blocco schermo. Verificare assenza di ripartenza involontaria o stream dichiarato attivo dopo un errore. Nessun accesso Live aggiunto al pulsante +.

## Scruple ed ecash

[Scroop](https://github.com/scruple-money/scroop/blob/1c88928c5e5b9c5668caa9739bc77cd0151461fb/README.md) descrive un client in anteprima con eCash SIP-0002. [Scruple Android](https://github.com/scruple-money/scruple-android/blob/44a4909ba20fb873bbdfa8fd4f24e64f26b67105/README.md) descrive anche un wallet XSL e la gestione di nodi. Nessuna equivalenza accertata fra un trasferimento di quel sistema e una ricevuta Lightning NIP-57. Escludere il percorso da v2.5. Ogni valutazione successiva richiede contabilità e unità separate, recupero dopo perdita del dispositivo, affidabilità dell'emittente, riscatto, supporto offline, licenze e verifica indipendente. Non modificare il wallet predefinito, la semantica dei sats, Living Mark o il conteggio degli Zap.

## Discovery e consenso

[NIP-89](https://github.com/nostr-protocol/nips/blob/d3918715dcf5419cb8f17d93d580754112f6119c/89.md) indica applicazioni capaci di gestire tipi di evento. Da solo non prova la titolarità di un dominio, l'identità del negozio o il consenso a firmare. [NIP-07](https://github.com/nostr-protocol/nips/blob/d3918715dcf5419cb8f17d93d580754112f6119c/07.md) riguarda il provider della pagina. [NIP-46](https://github.com/nostr-protocol/nips/blob/d3918715dcf5419cb8f17d93d580754112f6119c/46.md) riguarda il firmatario remoto. Per #79 tenere sperimentale il manifesto, con verifica del dominio, sessione, scadenza, rifiuto, cambio account e revoca. Nessun marchio inferito dal solo nome, login senza consenso o checkout obbligatorio.

## Condivisione nelle Stories

Confronto fra [Mialuna](https://github.com/Lwb89dev/mialuna/blob/f98e8cdb64685974cdd9cfa77dd9e47cbc87d215/docs/stories.md) e [Stories.kt](https://github.com/isolabellart/Postilla/blob/928ba964a3110f2db28e07f2a1514e76d2d4b042/app/src/main/kotlin/com/darkwisp/app/nostr/Stories.kt). La convenzione 1418 non è un NIP. Una sola immagine o un solo video, imeta, etichette L/l, scadenza entro 24 ore. Per una scheda con evento usare il riferimento q con ID, relay effettivo e autore, e area story-card normalizzata. Nessun p per l'attribuzione. Verificare la lettura dei precedenti 20/22 etichettati senza confonderli con il feed. Il sorgente documenta il supporto di base, lo scambio fra client resta da provare.

|Origine pubblica da verificare|Vincolo sulla scheda e controllo da eseguire|
|---|---|
|Nota, citazione, thread|Evento preciso, autore originale, radice distinta dalla risposta. Verificare destinazione del tap, delle risposte e degli Zap.|
|Articolo, annuncio, vetrina, evento, raccolta fondi|Conservare identità, versione e coordinate quando applicabili. Verificare modifiche e ritiro senza ripubblicare il contenuto.|
|Foto, galleria, video, musica, audio, podcast|Anteprima unica e rimando alla fonte. Non duplicare interi media o copiare URL privati.|
|Profilo, link, hashtag|Conservare identità o indirizzo pubblico verificato. Non inventare un evento q. Se manca un riferimento compatibile sospendere.|
|Sondaggio, raccolta pubblica, Starter Pack, app Nostr, badge pubblico|Accertare visibilità dei componenti, provenienza e scadenza. Azioni solo sulla destinazione originale.|
|Altra Story|Solo originale pubblico attivo. Non estenderne la durata né cancellare i file dell'autore.|
|Community NIP-29|Esclusa per correzione R2. Nessun percorso sostitutivo.|
|Live, DM, privati, bozze, programmati inediti, wallet, NWC, fonti incerte|Esclusi prima di produrre anteprima o upload. Media locali solo per creazione volontaria.|

Per tutte le righe l'interfaccia è da approvare. Provare scadenza con orologio incoerente, contenuto non più reperibile, passaggi A/B/A e assenza di sottoscrizioni superflue. La scadenza della scheda non garantisce cancellazione sui relay.

## Web

[Base Web ispezionata](https://github.com/isolabellart/isolabellart.github.io/tree/2216e3cf5ed2cb05475a358221b804b73c9a1135/web-src/src/lib). Riesaminare in useAuthStore il completamento asincrono del ripristino NIP-07/46 dopo logout e la corrispondenza con il titolare memorizzato. In nostr/pool.ts misurare la crescita del Set seen per sottoscrizione lunga. Provare separatamente NIP-49, chiave IndexedDB e NWC AES-GCM, preferenze e revoca dopo un riavvio. Misurare bundle, doppia lingua, rendering, riconnessione e service worker prima di attribuire ritardi all'hosting. Ipotesi di prova, nessun esito runtime. Nessuna modifica Web o distribuzione.
