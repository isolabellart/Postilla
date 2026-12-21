# RECOVERY-01 — Inventario delle prove e degli asset (21-12-2026)
Stato: **PARZIALE; NON equivale ad archivio completo degli Studio**. Originali, descrizioni e screenshot di release hanno categorie differenti; non sostituirli.

## Gerarchia probatoria
1. Ultime correzioni esplicite del proprietario: [#75 e commenti](https://github.com/isolabellart/Postilla/issues/75).
2. Prototipo visivo originale con approvazione individuabile e revisione identificata (non ancora integralmente recuperati).
3. Mandato rev2.0 (snapshot integrale nel corpo issue #75; copia in questo branch identificata come **snapshot**, NON byte-originale verificato).
4. Checkpoint F0, F1, F2 e F2.6, **prove della cronologia di lavoro, non autorizzazioni grafiche**.
5. Release 2.0.42 come riferimento storico selettivo (non sostituisce gli Studio).

## Originali identificati durante F0
| Rif. | Tipo e ruolo | Fonte Library | SHA-256 della F0 | Esito del recupero attuale |
|---|---|---|---|---|
| O-01 | Pennellate header Dark/Light 872×149, originale dichiarato | [Library](https://chatgpt.com/library?file_id=libfile_799a70f344c881919f8df561f69ee96a&account_id=personal) | d2f7739b99c4e543601295afa01d251c9a5caa040c0561f6a5728d0e0714a768 | Visibile, **esportazione bytes negata**; hash storico NON ricalcolato oggi |
| O-02 | Living Mark organico 1109×776 | [Library](https://chatgpt.com/library?file_id=libfile_90f54848d46881918ab6e816d4b95996&account_id=personal) | 89e1e115148b0576f948236041904b2bb3815716edbbc91fa1d61c3c4aea255a | Visibile, esportazione bytes negata; hash storico |
| O-03 | Marchio/linguetta 1025×1025, 10943(1).png | [Copia privata RECOVERY-01](https://chatgpt.com/library?file_id=libfile_34ebec20e6ec8191b72d43ff1aa9d7c6&account_id=personal) | 90a9f9cf930b3fe7d996cbae72f8bb6ef64c9f6a346f6266e8631d1cab0cec96 | **File originale recuperato**, dimensioni e SHA-256 ricalcolati e corrispondenti. Copia privata creata. Bytes non caricati nel repository GitHub |
| O-04 | Wishlist precedente 1080×1098 | [Library](https://chatgpt.com/library?file_id=libfile_157f0091677c819185a0fdc9edce2223&account_id=personal) | ecf6ad79184a063647b170784bc241c1506496a008ce7419c45475dd8e5ed58f | Visibile, esportazione bytes negata; hash storico; verifica che sia mockup **approvato** non disponibile |

## Screenshot storici identificati da F0 (NON automaticamente mockup approvati)
| ID | Stato | Collegamento Library |
|---|---|---|
| H-01 | Drawer precedente; identificato e visualizzabile, senza sorgente Studio | [Library](https://chatgpt.com/library?file_id=libfile_82ec0df2b08481918dd5a2141b88c9ba&account_id=personal) |
| H-02 | Menù nota propria, esempio storico | [Library](https://chatgpt.com/library?file_id=libfile_444602ff769881918ecb1a1c7286ba49&account_id=personal) |
| H-03 | Menù nota altrui, esempio storico | [Library](https://chatgpt.com/library?file_id=libfile_46622b7ce35c81919cdd085e93f12269&account_id=personal) |
| H-04 | Grafo sociale precedente, esempio storico | [Library](https://chatgpt.com/library?file_id=libfile_18ab7e30c9d48191947d14e6ef0948ce&account_id=personal) |
| H-05 | Impostazioni precedenti, esempio storico | [Library](https://chatgpt.com/library?file_id=libfile_a86df9e9f90c8191b94308d8bf522b42&account_id=personal) |

## Screenshot critici reali 2.0.51 recuperati e conservati in Library privata
Non esporre nel repository pubblico: immagini con profilo/account, saldo e contenuti di terzi. **Prove di difformità, NON design approvati.**

| ID | Prova | SHA-256 verificato sui bytes del file allegato | Copia privata Library |
|---|---|---|---|
| E-51-01 | Drawer, trasparenza e menù, 18:23:50 | 5c0fe1cb8b7a373c507725dd9e04ad380c0237a66cbec48c5ee08b273b9b9ce6 | [Copia](https://chatgpt.com/library?file_id=libfile_52e0e2aea26481918d379a5a68db6d2c&account_id=personal) |
| E-51-02 | Drawer, profilo e voci, 18:23:44 | de2ae88aedb73ce9a0c724c1e46e0a9fb59ea175ecaf4612992e1b3c3a58f7ab | [Copia](https://chatgpt.com/library?file_id=libfile_00fddf030e948191a995aef207d23a7c&account_id=personal) |
| E-51-03 | Menu filtri senza icone, 18:24:50 | 960d3001c6139507f05e35b84b3372f7be032cd601d4023457f626601574c228 | [Copia](https://chatgpt.com/library?file_id=libfile_0c6982cdc9b48191b1d41a358439f3a1&account_id=personal) |
| E-51-04 | Safe area, bottone pubblicazione, 12225.jpg | 026e930ab1a3899c5267a999dca5cb45be2b934a4cc504f224f71894f87d57fe | [Copia](https://chatgpt.com/library?file_id=libfile_c631a621bf6c819183e7782d59638620&account_id=personal) |

Questi SHA sono dei file allegati originali; la copia è stata accettata dalla Library, ma la ricalcolazione dei bytes *della copia* non è stata ancora ottenuta. Il file PNG O-03 è verificato dal byte originale; SHA-256 della copia Library resta da ricontrollare in caso di export.

## Reference release 2.0.42 — riferimenti di repository
SHA commit release: e2515ff92a01e16f83d0cbecf57a8e71ec31dac0.
Immagini storiche in `docs/screenshots/readme/`: home.jpg blob 87d3c935e84306b64d6e9b45dcd93750a410a55e; marketplace.jpg 135eb3fa63d2ab0c3e1619c67869e1dc66e0d8ad; chat.jpg 78b147cb505046aecab841f38c068957fe5b0c94; notifiche.jpg 5713bc67e72796900c15041c731fe891a6d3d362; profile-dark.jpg 500b055a0f0be094c5fa6c5ec01967050111dbf9; settings-dark.jpg 3c9c3c29e3ab41cea597f1b2a4329ab89dbffc09; wallet.jpg 95dadaf4dae18a17ba279b84aeee26e8119c4a97; translation-dark.jpg 75b8065e2b61e99b59508858811a0b6c3661195a. 
[Apri screenshot release 2.0.42 nel repo](https://github.com/isolabellart/Postilla/tree/e2515ff92a01e16f83d0cbecf57a8e71ec31dac0/docs/screenshots/readme). Le stesse SHA blob esistono nella tree 2.0.51: **sono screenshot storici immutati, non catture nuove del runtime 2.0.51**; non usare per dichiarare conformità della build.

## Asset già nel codice 2.0.51 — origine e conformità NON verificate
[Logo ufficiale in docs/brand](https://github.com/isolabellart/Postilla/tree/ef416efe4725c0f43cff6492933193fac01e02ff/docs/brand), [brush dark](https://github.com/isolabellart/Postilla/blob/ef416efe4725c0f43cff6492933193fac01e02ff/app/src/main/res/drawable-nodpi/forma_pigment_dark.webp) blob Git 8c0d1462821f75fa00ab87a005153fd2b73001cd, [brush light](https://github.com/isolabellart/Postilla/blob/ef416efe4725c0f43cff6492933193fac01e02ff/app/src/main/res/drawable-nodpi/forma_pigment_light.webp) blob 04d03e53c29b10fbb37ceb43902fe2371223aeab. Sono asset **implementati**, NON le fonti originali Studio. I loro blob SHA non sono SHA-256 dei pixel.

## Mancanze che bloccano il gate
- Sorgenti interattivi di Studio 1–38.2 e di ogni revisione approvata; non sono stati recuperati come archivi originali.
- Screenshot approvati per **ogni** sezione/stato/tema, collegati all'esatta approvazione e alla revisione; citazioni testuali soltanto insufficienti.
- Conferma delle approvazioni puntuali su geometrie, menu, azioni e componenti da sorgente primaria; il mandato è sintesi, non originale eseguibile.
- Screenshot reali completi 2.0.42 e 2.0.51 confrontabili su stesso device/stato per tutte le aree (gli 8 file README sono storici).
- Esportazione byte-originale in questo ambiente di O-01/O-02/O-04 e H-01–H-05.
- Hash / attestazione di integrità delle copie Library dei 4 screenshot rispetto alla sorgente dopo upload (fonte verificata, upload confermato).
- Archiviazione dei file immagine in GitHub non completata: repository pubblico non è deposito appropriato per screenshot con contenuti account; serve percorso privato o asset sanificati *solo su approvazione*.

Stato finale: **RECOVERY-01 incompleto, Design Fidelity Gate BLOCCATO**.
