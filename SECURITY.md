# Security Policy & Hardening Documentation (SSF)

## Security Safeguards Implemented

1. **Transport & SSRF Protection (`network_security_config.xml` & `UrlValidator.kt`)**
   - `cleartextTrafficPermitted="false"` enforces TLS across all API calls and audio streams.
   - `UrlValidator.isSafeHttpsUrl` validates `https://` scheme and rejects private, loopback, and link-local hosts.
2. **Firebase App Check Attestation (`AppCheckConfig.kt`)**
   - `configureAppCheck(this, intent)` initializes `FirebaseAppCheck` before Compose UI or ViewModels in `MainActivity.onCreate()`.
   - Release builds use `RecaptchaAppCheckProviderFactory`; debug builds persist `FIREBASE_APPCHECK_DEBUG_TOKEN` synchronously with `.commit()`.
3. **Zero-Trust Cloud Firestore Security Rules (`firestore.rules`)**
   - Global default-deny catch-all (`allow read, write: if false`).
   - Owner-isolated PII under `/users/{userId}` (`request.auth.uid == userId`).
   - Strict `isValid*` schema validation, `keys().hasAll()` / `hasOnly()`, immutable `createdAt`, `<= request.time` server timestamp bounds, and channel-scoped `allow list` queries verified against the Firestore emulator via `firestore.test.js`.
4. **R8 / ProGuard Hardening (`app/proguard-rules.pro`)**
   - Strips debug/verbose `android.util.Log` calls in release builds while preserving `@Keep` Firestore models, Moshi generated adapters, Media3, and Credential Manager classes.
5. **Google Play Privacy Minimization (`AndroidManifest.xml`)**
   - Uses zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) rather than `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES`.
   - `RECORD_AUDIO` is requested at runtime only when the user explicitly taps the Listen button.
   - Sensitive app-private preference stores are excluded from Android cloud backup (`backup_rules.xml`, `data_extraction_rules.xml`).
