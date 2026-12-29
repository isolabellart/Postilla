# Preview 2.0.52 / 255 — 22 dicembre 2026

Base ef416efe4725c0f43cff6492933193fac01e02ff, backup/2.0.51-before-252-dm-bancarella-20261222 verificato. Nessuna release. #75 resta KO, #76 separata.
Ripresa dalla testa della PR staging/2.0.52-dm-bancarella. Verificare Actions, test CatalogAndInboxTest, firma/package/hash e runtime Google-free prima di distribuire.

- Amber: serializzare lista/chat, conservare fino a 512 buste temporaneamente indecifrabili in RAM per account, riprova entrando in Chat. Invalid resta scartato. Dopo riavvio serve nuova consegna relay. Non provata la causa del singolo DM.
- Profilo kind 0, estensione pubblica bancarella HTTPS, Custom Tabs e fallback browser, campo vuoto NIP-99. Altri client possono cancellare il campo. Nessun aggiornamento grafico.

Collaudo Realme + Amber da eseguire senza registrare messaggi o credenziali.

- [ ] Confrontare lo storico con Amethyst, verificare ricezione live, app chiusa, badge e notifica singola.
- [ ] Amber temporaneamente indisponibile, riaprire Chat con Amber operativo, una sola copia. Ripetere dopo cambio account A/B/A.
- [ ] NIP-04 separato, nessun downgrade.
- [ ] Salvare URL pubblico, controllare menu e altro account, navigazione, zoom e ritorno. Nessun pagamento.
- [ ] Rimuovere URL, verificare NIP-99 e persistenza al riavvio.
