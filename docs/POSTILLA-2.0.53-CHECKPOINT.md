# Postilla 2.0.53 / 256 — 22 dicembre 2026

Base 2.0.52 / 255 ac295abc642a9e9eb45997a56951a59e9ea54010, backup verificato backup/2.0.52-before-253-nip07-20261222. Prova circoscritta a Postilla. Bancarella d1173cd983dbdf435c614acc851f84a8351ac5cd e Debian invariati.
Obiettivo: WebView con profilo per account e origine HTTPS, consenso prima di comunicare identità, NIP-07 limitato al login kind 27235 con challenge e domain richiesti dal server. Nessun accesso a chiavi, DM o wallet. Conservare apertura browser senza firma. Campo bancarella proprietario, nessuna scrittura in website.
Ripresa: verificare testa PR, build firmata, runtime, test e CodeQL. Non pubblicare. #75 KO grafico, #77 collaudo DM pendente.

- [ ] Primo ingresso da menu e profilo altrui. Verificare dominio e identità, rifiuto, annullamento Amber, apertura senza firma.
- [ ] Accesso Amber, sessione riconosciuta dal negozio, riapertura, zoom e ritorno.
- [ ] Cambio A/B/A, logout, sessione scaduta, dispositivo senza supporto multi-profilo.
- [ ] Nessuna firma fuori origine o per altre operazioni. Nessun pagamento.
- [ ] Campo vuoto NIP-99, DM NIP-17, notifiche e assenza duplicati.
