# Security Policy & Hardening Documentation (SSF)

## Security Safeguards Implemented

1. **Transport, TLS & SSRF Protection (`network_security_config.xml`, `RadioBrowserApi.kt`, `UrlValidator.kt`)**
   - `cleartextTrafficPermitted="false"` enforces TLS across all API calls and audio streams.
   - `OkHttpClient` enforces `ConnectionSpec.MODERN_TLS` only (legacy `COMPATIBLE_TLS` removed) and gates `HttpLoggingInterceptor` (`Level.BASIC`) strictly behind `BuildConfig.DEBUG`.
   - `UrlValidator.isSafeHttpsUrl` validates `https://` scheme and rejects private, loopback, and link-local hosts.
   - **Certificate Pinning & Rotation Strategy**: `RadioApiFactory.buildCertificatePinner(...)` supports SPKI (`sha256/...`) pinning for static controlled backends. Community Radio Browser mirrors (`de1`/`nl1`/`at1.api.radio-browser.info`) are intentionally unpinned by default because they rotate short-lived certificates independently; when adding a dedicated backend host, always pin **at least two** SPKI hashes (active certificate/intermediate + offline backup key) and monitor expiry/rotation to avoid client lockouts.
2. **Firebase App Check Attestation (`AppCheckConfig.kt`)**
   - `configureAppCheck(this, intent)` initializes `FirebaseAppCheck` before Compose UI or ViewModels in `MainActivity.onCreate()`.
   - Release builds use `RecaptchaAppCheckProviderFactory`; debug builds persist `FIREBASE_APPCHECK_DEBUG_TOKEN` synchronously with `.commit()`.
3. **Zero-Trust Cloud Firestore Security Rules (`firestore.rules`)**
   - Global default-deny catch-all (`allow read, write: if false`).
   - Owner-isolated PII under `/users/{userId}` (`request.auth.uid == userId`).
   - Strict `isValid*` schema validation, `keys().hasAll()` / `hasOnly()`, immutable `createdAt`, `<= request.time` server timestamp bounds, owner-only chat message edits (`text`, `translatedText`, `targetLanguage`), and channel-scoped `allow list` queries verified against the Firestore emulator via `firestore.test.js`.
4. **Build & Release Hardening (`app/build.gradle.kts`, `app/proguard-rules.pro`)**
   - `googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.ERROR }` fails builds immediately if `app/google-services.json` is missing.
   - Release builds enable R8 minification (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`), stripping verbose/debug `android.util.Log` calls while preserving `@Keep` Firestore models, Moshi adapters, Retrofit interfaces, security helpers, Media3, and Credential Manager classes.
   - A release-only `gradle.taskGraph.whenReady` check verifies `KEYSTORE_PATH` (existing file), `STORE_PASSWORD`, and `KEY_PASSWORD` before running release packaging tasks (`assembleRelease`, `bundleRelease`, `packageRelease`, `signReleaseBundle`) without blocking local/CI debug builds. Never commit `.jks` or `.keystore` files to source control.
5. **Google Play Privacy Minimization (`AndroidManifest.xml`)**
   - Uses zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) rather than `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES`.
   - Live broadcast subtitles use an in-app floating bar and standard Android Picture-in-Picture (`supportsPictureInPicture="true"`); `SYSTEM_ALERT_WINDOW` is **never** declared.
   - Android Auto (`MediaLibraryService` + `automotive_app_desc.xml`) exposes only driver-safe audio browsing and enforces `UrlValidator.isSafeHttpsUrl` in `onAddMediaItems`.
   - `RECORD_AUDIO` is requested at runtime only when the user explicitly taps Listen, and Android 13+ `POST_NOTIFICATIONS` is requested gracefully when starting playback.
   - `android:allowBackup="false"` and backup exclusion rules (`backup_rules.xml`, `data_extraction_rules.xml`) keep app-private preference stores off cloud backups.
6. **AI Failover & Stream Probing (`TranslationAiRepository.kt`, `StreamHealthChecker.kt`)**
   - AI translation uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with transient-only failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`); HTTP 400/401/403 and App Check errors never silently fail over.
   - Stream health checks run bounded `MODERN_TLS` OkHttp HEAD / 1-byte Range GET probes strictly gated by `UrlValidator.isSafeHttpsUrl`.
7. **CI/CD Secret Handling (`.github/workflows/`)**
   - Pull request CI verifies auth hygiene, manifest permission minimization, unit/Robolectric tests, Firestore rules emulator tests, and debug build.
   - Signed release AAB builds decode `KEYSTORE_BASE64` and `GOOGLE_SERVICES_JSON_BASE64` ephemerally into `${RUNNER_TEMP}` / `app/google-services.json` and always delete them in an `if: always()` cleanup step.
8. **Architecture Clarification (No Stripe / Room)**
   - This app does **not** use Stripe payments/payouts or a Room SQLite database. All durable user records (profiles, favorites, translation history, chat messages) are stored in Cloud Firestore behind Google Sign-In, while non-sensitive UI preferences, offline station caches, and widget snapshots live in Jetpack DataStore.

