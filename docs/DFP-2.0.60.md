# Postilla Android · Preview 2.0.60 (263) · 29 dicembre 2026

Mandato di Carlo Isolabella del 29 dicembre, §§ 1–7. Sola staging, ramo staging/postilla-v2.0.60-20261229.
[PR #89](https://github.com/isolabellart/Postilla/pull/89) · base e backup/postilla-2.0.59-b262-20261229 uguali a 5d922260cda6f9624e3e17bb3edb30eac350a841.
Archivio privato DFP R1, commit 9c02b979816d774438f7ecbfa825c2e2c7edf56a. Verifica remota di tutti i 21 file, inclusi gli originali 222860–63, SHA256SUMS, specifiche, sorgenti e grafica. Nessuno screenshot nel ramo pubblico.

|Requisito e riferimento|Sorgente e verifica pre-build|Riscontro richiesto|
|---|---|---|
|P · 222860/61/62/63|FormaHeader, StartupPigment. L’allineamento BottomEnd del vecchio componente agiva sul contenitore intero. Ancoraggio assoluto in alto a destra nell’area sicura, 116 → 145 dp massimi con rapporto originale 124/70. Barra ordinaria invariata.|Realme, temi chiaro e scuro, orizzontale, gesti, tre tasti e caratteri grandi.|
|P1 · Accesso e avvio|SplashScreen, AuthScreen e LoadingScreen, anche cambio account. Splash nativo Android invariato.|Verificare che stato, Tor, ritorno e tastiera restino accessibili.|
|P2 · Configurazione|OnboardingScreen, OnboardingSuggestionsScreen, OnboardingTopicsScreen, OnboardingFirstPostScreen usano SetupColumn. Flusso per nuovo account distinto da quello di rientro.|Profilo, suggerimenti, interessi e primo post senza pubblicazione di prova.|
|A · 222860|ExistingUserOnboardingScreen. Un tempo Compose per pennellate 0–350, titolo 250–550, marchio originale 450–950, testo 850–1100 ms. Avanzamento e inizializzazione indipendenti.|Preview263Test, filmato, tocco immediato e animazioni disattivate.|
|F · 222862|QuickFollowStep, QuickFollow, ContactRepository. Sostituita la simulazione. Autori attivi e creatori del sistema di suggerimenti, metadati dai relay personali. Esclusi sé, seguiti e bloccati. Pressione lunga e conferma con npub. Solo aggiunta alla lista firmata sincronizzata. Nessuna creazione se manca una revisione verificabile. Esito positivo dopo OK di un relay di scrittura.|Preview263Test, offline, annullamento, cambio account, gesto ripetuto, Amber. Solo con consenso verificare un follow reale e la conservazione della lista.|
|R · 222861/63|ExistingUserOnboardingScreen con decorazione unica per benvenuto, rete, follow, Zap, attesa. Asset e altri flussi della 262 invariati.|Smoke test delle correzioni 262, senza pagamenti.|

Test automatici, CodeQL, APK, firma, audit DEX, provenienza e mapping cifrato da riscontrare in Actions sulla PR. Gate grafico aperto fino a confronto e accettazione sul Realme GT 7. Nessun merge, release o Zapstore.

## Impronte Git dei sorgenti e degli asset

- `app/build.gradle.kts` · `8ad895c0caa290eea1b0e6ac9faa6f689dbe0c2f`
- `app/src/main/kotlin/com/darkwisp/app/repo/ContactRepository.kt` · `8587bd73fcb73508c84a596b7e164b5a2c1c9bc4`
- `app/src/main/kotlin/com/darkwisp/app/ui/component/FormaHeader.kt` · `6208c8e9da3b2fc8f32fa45c62a24cc312455d66`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/AuthScreen.kt` · `cc3fe47901ac5435d28b7a855396bc412cb8b6d6`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/ExistingUserOnboardingScreen.kt` · `8562e30c53c70b7239162d5d23a49521d1f01ba1`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/LoadingScreen.kt` · `b9a969823cae998501decd8f964d72b917b73f43`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/OnboardingFirstPostScreen.kt` · `e92525b6cba891764ec7f48a013425f652fe31b6`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/OnboardingScreen.kt` · `d70d632009558ea05186f6c7a87ef61c8ee60aef`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/OnboardingSuggestionsScreen.kt` · `f42bb6e0e66d89e86328b5102b0a7019eb5c0a07`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/OnboardingTopicsScreen.kt` · `4666586e909dbad8044bc25d1b38926ee8162278`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/QuickFollowStep.kt` · `92dd3b7f5e8674c4d1a1359d97ca283ae45adc5d`
- `app/src/main/kotlin/com/darkwisp/app/ui/screen/SplashScreen.kt` · `18d77980d4081c3d32f032e55a9cfce1bf321b27`
- `app/src/main/kotlin/com/darkwisp/app/viewmodel/QuickFollow.kt` · `80d4be75e9201c2b02427973060e04d842fa59f3`
- `app/src/main/res/drawable-nodpi/forma_pigment_dark.webp` · `8c0d1462821f75fa00ab87a005153fd2b73001cd`
- `app/src/main/res/drawable-nodpi/forma_pigment_light.webp` · `04d03e53c29b10fbb37ceb43902fe2371223aeab`
- `app/src/main/res/drawable/postilla_mark.xml` · `c07012308eb45639de47636a2ea472da20f9f4b8`
- `app/src/main/res/drawable/postilla_wordmark_dark.xml` · `2b482bbceff623cc994a7aa76f3d3d5e3065d7bd`
- `app/src/main/res/drawable/postilla_wordmark_light.xml` · `5e192b853b7842b3bbdd142b671f93779794463a`
- `app/src/main/res/values-de/quick_follow.xml` · `3edf30342274bc20ac8639c227ed3df3e5ef8d1c`
- `app/src/main/res/values-es/quick_follow.xml` · `4c36a9c79cb0b8df934dead12e6404c70d413dc5`
- `app/src/main/res/values-fr/quick_follow.xml` · `b92b17a9fa7b4a5ea7fcf2b7a14426e42b2908bb`
- `app/src/main/res/values-it/quick_follow.xml` · `0a698bbdcf6bbc665fa4c05339865eed724a033f`
- `app/src/main/res/values-ja/quick_follow.xml` · `d109392492cce21f4b2e40fe43953d72d65dd55a`
- `app/src/main/res/values-ko/quick_follow.xml` · `556ccfc5b6c7fd66ec2e62fef3518e22dd7d6651`
- `app/src/main/res/values-nl/quick_follow.xml` · `7a64dc0e3af419e2d743c19de08879a47f1f9b49`
- `app/src/main/res/values-pt/quick_follow.xml` · `a69ddd44c6d4bc1828cab36a764ca392d7339666`
- `app/src/main/res/values-ru/quick_follow.xml` · `41ab94f65cd63fe00a14f917d46fa53199ac0cbe`
- `app/src/main/res/values-zh/quick_follow.xml` · `5d32aa56a13a38fcc3b6c2d6a558d28b13ed1d88`
- `app/src/main/res/values/quick_follow.xml` · `26d4de366e2e095bbde9d01b5047c5cffa1e8c6b`
- `app/src/test/kotlin/com/darkwisp/app/Preview263Test.kt` · `e6bbfd8f18c47efa9b11a4b6432e8abb8456731a`
