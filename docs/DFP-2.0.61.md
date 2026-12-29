# Preview 2.0.61 (264) · 29 dicembre 2026

Solo staging. Base e backup/postilla-2.0.60-b263-20261229 = 86cdd89b50731b1e830fd98bfe45fc28d53f9269 (#90, run 52513037392). DFP privato R1 6163631fe572acc80b3c04802921d170ca49f367. Verifica remota 9/9. Accettazione grafica e collaudo sul Realme aperti.

|Mandato|Implementazione|Prova|
|---|---|---|
|§2|FormaHeader, ExistingUserOnboardingScreen. Maschera diagonale, 700 / 500–1000 / 800–1500 ms. Asset e tempi di permanenza originali.|Preview264Test e confronto su dispositivo|
|§3|QuickFollow, QuickFollowStep. Sei npub verificate, due chiavi 263, ordine salvato, avatar di riserva e badge esistente. Solo conferma esplicita su revisione sincronizzata.|Preview263Test, Preview264Test, pressione e persistenza sul dispositivo|
|§4.4–5|SearchViewModel, Navigation, Thread e Article, MetadataFetcher, RelayPool, RelayDiscovery. Lettura filtrata e verificata nell'ordine dei frame, prima di EOSE. Kind 10002 di scrittura. Nessuna modifica ai 10050.|SearchTargetTest, Preview264Test. Verificare anche avvio a freddo.|
|§4.6–8|MarketplaceViewModel, Nip11 e MarketplaceScreen. Tutti esplicito, NIP-50 se annunciato e accessibile, altrimenti pagina limitata. Unione per coordinate e filtri esistenti.|Verifica rete 29/12 e prove dentro Postilla ancora da completare|
|§4.9–11|DiscoveryPolicy, Relay, RelayDiscovery. WSS, DNS controllato al collegamento, redirect vietati, nessun signer temporaneo. Prezzo e stima riusano Nip99 e MarketplaceCurrencies.|Preview264Test, privacy, memoria, traffico e annullamento da collaudare|

## Limiti e risorse

La 263 poteva espellere il primo socket effimero durante la stessa ricerca al superamento del limite condiviso di 20. Il mancato risultato sul dispositivo non è attribuibile con certezza a un'unica causa. Tutti filtrava localmente fino a 5000 risultati richiesti per relay.

Le letture SRD hanno 6 permessi per account, separati dalle pubblicazioni, condivisione per URL e rilascio in finally. Massimo 12 fonti iniziali per evitare occupazione illimitata e fino a tre outbox aggiuntive. Lettura entro 9 s, ricerca esatta entro 12 s, globale entro 15 s. Pagine di compatibilità per venditore con budget separato di 25 s. Nuova ricerca dopo 450 ms. Fino a 80 eventi per pagina globale, 2 Mi caratteri per socket temporaneo prima della decodifica JSON. Il limite opera dopo la ricezione del frame. Backoff 30 s. Metadati NIP-11 limitati a 128 KiB e validi un'ora. Cache per account di 192 associazioni, 24 h per autore/evento e 6 h per il mercato. Nessuna ricerca periodica. Su proxy con DNS remoto si rinuncia a nuove connessioni SRD non verificabili e si possono riusare le letture già connesse.

Test WebSocket pubblico separato, 29 dicembre. Scruple /ws ha risposto ad autore (2), coordinata (1), ricerca Nvidia RTX 3090 (1) e richiesta limitata (9). Challenge ignorata, EOSE ricevuto. Anche Barattolo, Plebeian e Conduit hanno restituito eventi 30402. Non costituisce prova su Android. Riferimenti tecnici NIP 01, 11, 19, 42, 50, 65, 99 su https://github.com/nostr-protocol/nips .
