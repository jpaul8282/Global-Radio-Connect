# World Radio Translator (Android)

[![SSF Security Hardened](https://img.shields.io/badge/SSF-Hardened-00E5FF?style=for-the-badge)](./SECURITY.md)
[![TLS 1.3 Enforced](https://img.shields.io/badge/Transport-TLS_1.3_Only-4ADE80?style=for-the-badge)](./app/src/main/res/xml/network_security_config.xml)
[![Firebase App Check](https://img.shields.io/badge/App_Check-Attested-FFB300?style=for-the-badge)](./app/src/main/java/com/example/security/AppCheckConfig.kt)
[![Foldable Ready](https://img.shields.io/badge/Adaptive-Foldable_Postures-00E5FF?style=for-the-badge)](./app/src/main/java/com/example/ui/components/RadioComponents.kt)

A Material Design 3 Jetpack Compose Android application for streaming live global radio stations with real-time AI translation, an interactive station chatbox, foldable device posture optimization, and secure Google Sign-In user profiles.

## Features

- **Global Channels & Media3 Streaming**: Curated HTTPS-verified world radio stations merged with live Radio Browser API discovery (`de1`/`nl1`/`at1` mirrors), played via a `MediaSessionService` foreground service with live ICY stream metadata extraction, last-station restore, stream quality ordering (`HIGH` / `DATA SAVER`), sleep timer (`15m`/`30m`/`60m`), and Android 13+ notification prompt.
- **Real-Time AI Translator**: Powered by **Firebase AI Logic** (`gemini-3.8-flash`), supporting streaming broadcast translation, optional `autoTranslate` on live ICY metadata changes, structured cultural context & pronunciation notes, searchable/filterable saved translation history, optional runtime `RECORD_AUDIO` speech capture, and `TextToSpeech` voice readout.
- **Interactive Station Chatbox**: Dual-mode live listener lounge (Cloud Firestore real-time chat with channel switcher, own-message editing/deletion, and inline Gemini message translation) and an AI Radio Host cultural guide.
- **User Profile, Account Settings & Avatars**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`), customizable studio avatars, zero-permission Android Photo Picker (`PickVisualMedia`), preferred target language, auto-translate, and stream quality controls.
- **Foldable & Large Screen Optimization**: Built with `NavigationSuiteScaffold`, `WindowInfoTracker` (`FoldingFeature`), and `currentWindowAdaptiveInfo()`:
  - **Tabletop Posture** (horizontal half-open hinge): splits the tuner & live translation display above the fold and playback/mic controls below the fold.
  - **Book Posture & Expanded Tablets** (vertical hinge / wide screens): side-by-side two-pane List-Detail and dual-panel studio layouts.
  - **Compact / Medium**: responsive `NavigationBar` / `NavigationRail`.
- **Production Hardening & Automated Tests**: `MissingGoogleServicesStrategy.ERROR`, release R8 minification & resource shrinking, release-only signing credential checks, `MODERN_TLS`-only OkHttp with configurable SPKI certificate pinning helper, Firestore emulator rules tests (`firestore.test.js`), and unit + Robolectric JVM test suites.

## Architecture

- **UI**: Jetpack Compose + Material 3 (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`)
- **State Management**: MVVM (`WorldRadioViewModel` + `StateFlow` + `collectAsStateWithLifecycle`)
- **Audio Engine**: Jetpack Media3 `ExoPlayer` + `MediaSessionService`
- **Networking**: Retrofit + Moshi + OkHttp (`ConnectionSpec.MODERN_TLS`, configurable `CertificatePinner`, HTTPS-only validator)
- **Backend & AI**: Firebase Auth, Cloud Firestore (Enterprise DB), Firebase AI Logic, Firebase App Check, Jetpack DataStore

