# Offline Card Vault

A completely offline, privacy-focused native Android application for securely managing personal debit card reference information using **Kotlin**, **Jetpack Compose**, **Room + SQLCipher**, **Android Keystore**, **AES-256-GCM**, **Argon2id**, and **AndroidX BiometricPrompt**.

> **Important:** Independently test this application with synthetic demo data before entering any real payment-card information. CVV/CVC codes, ATM PINs, and magnetic-stripe track equivalents are intentionally never collected or stored.

---

## Key Capabilities & Security Architecture

### Offline & Privacy Posture
- **Zero network access:** `INTERNET` and `ACCESS_NETWORK_STATE` permissions are explicitly stripped via `tools:node="remove"` in [AndroidManifest.xml](app/src/main/AndroidManifest.xml).
- **No backups or device transfer:** `android:allowBackup="false"`, `android:fullBackupContent="false"`, and [data_extraction_rules.xml](app/src/main/res/xml/data_extraction_rules.xml) exclude all app data, databases, files, and preferences from Android Auto Backup and device-to-device transfers.
- **Screen capture protection:** `WindowManager.LayoutParams.FLAG_SECURE` is enabled in [MainActivity.kt](app/src/main/java/com/example/offlinecardvault/MainActivity.kt) to block screenshots and recent-apps task switcher thumbnails.
- **No clipboard leaks:** Sensitive card numbers have no clipboard copy action.
- **Memory & session hygiene:** [VaultSessionManager.kt](app/src/main/java/com/example/offlinecardvault/security/VaultSessionManager.kt) wipes the active 256-bit database key from memory, closes the SQLCipher database, and clears decrypted UI `StateFlow` state immediately upon manual lock, screen-off (`ACTION_SCREEN_OFF`), or configured background timeout.

### Encryption & Key Hierarchy
1. **Card Payload Encryption ([CryptoManager.kt](app/src/main/java/com/example/offlinecardvault/security/CryptoManager.kt), [CardPayloadSerializer.kt](app/src/main/java/com/example/offlinecardvault/security/CardPayloadSerializer.kt)):**
   - Complete card payloads are serialized in a strict versioned format (`schemaVersion = 1`) before persistence.
   - Each card record is encrypted with **AES-256-GCM** using a non-exportable Android Keystore key (`offline_card_vault_aes_key`), a **unique random 12-byte IV** per encryption, a **128-bit GCM authentication tag**, and **Authenticated Associated Data (AAD)** binding schema version and `createdAtEpochMillis`.
   - [CardEntity.kt](app/src/main/java/com/example/offlinecardvault/data/CardEntity.kt) stores only ciphertext (`encryptedPayload`), `iv`, `id`, and `createdAtEpochMillis`.
2. **Full Database-at-Rest Encryption ([VaultDatabase.kt](app/src/main/java/com/example/offlinecardvault/data/VaultDatabase.kt)):**
   - Room is backed by **SQLCipher** (`net.zetetic:sqlcipher-android`) keyed with a randomly generated 256-bit database key (`vaultDbKey`).
3. **Authentication & Key Gating ([VaultAuthManager.kt](app/src/main/java/com/example/offlinecardvault/security/VaultAuthManager.kt), [PinKdf.kt](app/src/main/java/com/example/offlinecardvault/security/PinKdf.kt)):**
   - **PIN Enrolment & Fallback:** Never stores plaintext PINs. Derives a 32-byte KEK + 32-byte verifier using salted, memory-hard **Argon2id** (`8 MiB`, `2` iterations, `1` lane, 16-byte random salt via BouncyCastle). The wrapped `vaultDbKey` is additionally hardware-bound via a non-exportable Android Keystore key (`offline_card_vault_pin_wrap_key`). Enforces exponential lockout after 5 failed attempts (`30s`, `60s`, `120s`, `300s`).
   - **Biometric Cryptographic Gating:** Uses `BiometricPrompt.CryptoObject` with `BIOMETRIC_STRONG` and an Android Keystore AES-256-GCM key (`offline_card_vault_biometric_gate_key`) configured with `setUserAuthenticationRequired(true)` and `setInvalidatedByBiometricEnrollment(true)`.
   - **Key Invalidation & Recovery:** If device biometrics change (`KeyPermanentlyInvalidatedException`), the stale biometric key is deleted and the user safely falls back to their PIN to unlock and optionally re-enroll biometrics. Forgot-PIN recovery provides an explicit **Reset & Wipe Vault** action that deletes the database, preferences, and all Keystore keys.

### UI & Navigation Screens
- **Authentication Screen ([AuthScreen.kt](app/src/main/java/com/example/offlinecardvault/ui/auth/AuthScreen.kt)):** PIN enrolment/confirmation, optional biometric binding, PIN unlock keypad, biometric prompt trigger, lockout timer, invalidation warning, and vault reset dialog.
- **Main Card-Stack Screen ([CardStackScreen.kt](app/src/main/java/com/example/offlinecardvault/ui/stack/CardStackScreen.kt)):** Samsung Wallet-inspired centered vertical overlapping card stack with smooth vertical swipe gestures (`up/down`), tap-to-bring-front peeking cards, and windowed rendering of nearby cards only. Stacked/moving cards remain uncluttered (network brand + cardholder name only), while the settled front card displays brand, bank name, masked last 4 digits, and expiry. Returning from details restores the previous stack position.
- **Card Details Screen ([CardDetailsScreen.kt](app/src/main/java/com/example/offlinecardvault/ui/details/CardDetailsScreen.kt)):** Interactive card face with horizontal paging across cards, showing brand, bank name, masked card number (default `••••`, with reveal toggle), expiry date, cardholder name, category, key features, rewards, edit, and delete actions.
- **Add/Edit Card Screen ([AddEditCardScreen.kt](app/src/main/java/com/example/offlinecardvault/ui/editor/AddEditCardScreen.kt)):** Validated card creation and editing with offline IIN network suggestion and no CVV/CVC field.
- **Settings Screen ([SettingsScreen.kt](app/src/main/java/com/example/offlinecardvault/ui/settings/SettingsScreen.kt)):** Security posture checklist, biometric toggle, Change PIN flow, background auto-lock timeout (`Immediate`, `30s`, `1m`, `5m`), lock-on-screen-off toggle, synthetic demo card loader, Lock Now, and Wipe & Reset Vault.

---

## Prerequisites

- **JDK 17**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)
- **Android Studio** (Ladybug or newer) or Gradle Wrapper (`./gradlew` / `.\gradlew.bat`)

Configure `local.properties` with your local Android SDK path (if not using Android Studio):

```properties
sdk.dir=C:\\Users\\<user>\\AppData\\Local\\Android\\Sdk
```

---

## Build, Test & Install

### Run JVM Unit Tests
```powershell
.\gradlew.bat testDebugUnitTest
```
Includes unit and Robolectric tests for:
- `CardValidatorTest` (masking, formatting, validation, IIN suggestion)
- `CardPayloadSerializerTest` (versioned serialization, unknown/CVV field rejection)
- `VaultAuthManagerTest` (Argon2id PIN enrolment, exponential lockout, PIN change, biometric invalidation recovery, vault wipe)
- `VaultSessionManagerTest` (key zeroization, background timeout, screen-off locking)
- `EncryptedCardRepositoryTest` (ciphertext-only Room storage, unique random IVs, GCM AAD tamper rejection, lock state clearing)

### Build & Run Instrumentation Tests (Requires Connected Device or Emulator)
```powershell
.\gradlew.bat assembleDebugAndroidTest
.\gradlew.bat connectedDebugAndroidTest
```
Instrumentation tests verify on-device `AndroidKeyStore` AES-256-GCM encryption/AAD checks, `SQLCipher` wrong-passphrase rejection, manifest permission absence (`INTERNET`), `allowBackup=false`, and Compose UI masking/stack behavior.

### Build & Install Debug APK
```powershell
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

---

## Signed Release APK & Reproducible Build Instructions

1. **Generate a PKCS12 release keystore** (keep the keystore and passwords private and out of version control):
   ```powershell
   mkdir keystore
   keytool -genkeypair -v `
     -keystore keystore\release.jks `
     -storetype PKCS12 `
     -keyalg RSA -keysize 4096 -validity 10000 `
     -alias offline_card_vault_release
   ```

2. **Configure signing credentials** via `keystore.properties` (see [keystore.properties.example](keystore.properties.example)):
   ```properties
   storeFile=keystore/release.jks
   storePassword=<YOUR_STORE_PASSWORD>
   keyAlias=offline_card_vault_release
   keyPassword=<YOUR_KEY_PASSWORD>
   ```
   Alternatively, provide environment variables `OCV_KEYSTORE_PATH`, `OCV_KEYSTORE_PASSWORD`, `OCV_KEY_ALIAS`, and `OCV_KEY_PASSWORD`.

3. **Build the R8-minified, resource-shrunk, signed release APK:**
   ```powershell
   .\gradlew.bat clean assembleRelease
   ```
   Output APK:
   `app/build/outputs/apk/release/app-release.apk`

4. **Verify APK signature and offline-only permissions:**
   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs app\build\outputs\apk\release\app-release.apk
   & "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\aapt2.exe" dump permissions app\build\outputs\apk\release\app-release.apk
   ```
   Confirm `uses-permission: name='android.permission.INTERNET'` does **not** appear in the output.

5. **Install the signed release APK on a device:**
   ```powershell
   adb install -r app\build\outputs\apk\release\app-release.apk
   ```
