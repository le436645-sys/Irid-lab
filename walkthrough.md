# Security Summary

**Reviewed Files**: 29
**Issues Resolved**: 3

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Error Message Redaction & Logging | `app/src/main/java/com/example/data/AiRepository.kt` | 288 | Fallback AI error text and release `Log.e`/`Log.w` calls could pass raw exception messages (and `FirestoreErrorHandler.kt` logged user `uid`) without secret redaction. | Low | Fixed | Passed extracted error messages through `redactSecrets()`, removed `uid` from Firestore error log payloads, and limited raw stack trace logging to debug builds (`BuildConfig.DEBUG`) across `AiRepository.kt`, `FirestoreErrorHandler.kt`, `AuthManager.kt`, and `AppCheckInit.kt`. |
| Unencrypted App Backup & Transfer | `app/src/main/AndroidManifest.xml` | 9 | `android:allowBackup="true"` with empty rules in `backup_rules.xml` and `data_extraction_rules.xml` permitted cached session tokens and local preferences to be included in cloud backups and device transfers. | Medium | Fixed | Set `android:allowBackup="false"` and configured explicit `<exclude>` rules for `sharedpref`, `database`, and `file` domains in both `backup_rules.xml` and `data_extraction_rules.xml`. |
| Unbounded File Reads | `app/src/main/java/com/example/ui/screens/AiAssistantScreen.kt` | 177 | Document pickers in AI Assistant, Spectroscopy, and Experimental Data screens read entire user-selected files into memory before slicing to 12,000–40,000 characters. | Low | Fixed | Added `readBoundedText()` in `CommonComponents.kt` and updated all three document pickers to stop reading from the stream once the character cap is reached. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Private Keys & Signing Secrets | `app/build.gradle.kts`, `.env.example`, `.gitignore` | No private Gemini API keys or keystore passwords are hardcoded; release keystore credentials load from environment variables, and `.env` / `debug.keystore` are git-ignored. |
| Firebase Client Configs | `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml` | Contains only standard public Android client identifiers (API key, OAuth client ID, reCAPTCHA site key, Firestore DB ID) enforced by package/SHA-1 binding, App Check, and Firestore rules. |
| Per-Account Data Isolation | `firestore.rules`, `app/src/main/java/com/example/data/LabRepository.kt` | Default-deny rules block all unauthenticated reads/writes; every user collection requires `request.auth.uid == userId`, valid document IDs, and strict field/type whitelists. |
| User Sign-In | `app/src/main/java/com/example/core/AuthManager.kt` | Uses Jetpack Credential Manager with Google Sign-In and Firebase Auth; anonymous authentication and password storage are absent. |
| External Network Calls | `app/src/main/java/com/example/data/PubChemApi.kt` | Connects strictly over HTTPS (`https://pubchem.ncbi.nlm.nih.gov/rest/pug/`) with URL-encoded compound names/formulas, digit-filtered CIDs, and no HTTP body/header log interceptors. |
| Diagnostics & App Check UI | `app/src/main/java/com/example/core/AppCheckInit.kt`, `app/src/main/java/com/example/data/GeminiDiagnostics.kt` | Diagnostics expose only boolean status flags and token expiry durations, never raw App Check tokens or debug secrets. |

## PoC Verification

### Unredacted Token in Error Banner
#### Summary
| Field | Value |
|---|---|
| Issue Type | Sensitive Token Reflection in Error Message |
| Impact | Low |
| Affected File | `app/src/main/java/com/example/data/AiRepository.kt:289` |
| Test Scenario | `RuntimeException("Upstream failed key=AIzaSyFakeKeyValueForUnitTest1234567890 Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signaturepart12345")` |

#### How It Was Fixed
`friendlyAiError()` now passes both `ServerException.message` and fallback `root.message` strings through `redactSecrets()` before truncating and returning them to the UI, and release log helpers omit raw `Throwable` stack traces.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Exception with embedded `key=` and `Bearer <JWT>` enters `friendlyAiError()` | Reaches `else` fallback branch |
| 2 | `root.message` is processed by `redactSecrets(it)` at `AiRepository.kt:300` | Matches `REDACT_API_KEY`, `REDACT_KEY_PARAM`, and `REDACT_JWT` patterns |
| 3 | Output contains `key=[REDACTED] Bearer [REDACTED_JWT]` | **Handled Safely** (verified by `AiAssistantTest.friendlyAiError_redactsSecretsInRawErrorDetails`) |

#### Conclusion
**Fix Verified** — Embedded keys, bearer headers, JWTs, and UUIDs inside upstream error messages are stripped before rendering in the UI or writing to device logs.

### Cloud Backup & Device Transfer Exclusion
#### Summary
| Field | Value |
|---|---|
| Issue Type | Unencrypted Backup of Auth / SDK State |
| Impact | Medium |
| Affected File | `app/src/main/AndroidManifest.xml:9` |
| Test Scenario | Android Auto Backup or Android 12+ Device-to-Device transfer inspecting app `shared_prefs/`, `databases/`, and `files/` directories |

#### How It Was Fixed
Disabled `android:allowBackup="false"` on `<application>` and populated `<exclude>` rules for `sharedpref`, `database`, and `file` domains in both `backup_rules.xml` and `data_extraction_rules.xml`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Backup manager evaluates `AndroidManifest.xml:9` | Sees `android:allowBackup="false"` and skips Auto Backup |
| 2 | Android 12+ transfer agent reads `data_extraction_rules.xml` | Matches `<exclude domain="sharedpref/database/file" path="."/>` under both `<cloud-backup>` and `<device-transfer>` |
| 3 | Cached auth/App Check stores and local preferences remain on-device only | **Handled Safely** |

#### Conclusion
**Fix Verified** — Cached authentication/App Check storage and local preferences are excluded from Android cloud backups and device transfers across all supported API levels.

### Bounded Document Reader on Large Files
#### Summary
| Field | Value |
|---|---|
| Issue Type | Unbounded File Read |
| Impact | Low |
| Affected File | `app/src/main/java/com/example/ui/components/CommonComponents.kt:332` |
| Test Scenario | Selecting a large text/CSV/spectrum document exceeding 40,000 characters via `ActivityResultContracts.OpenDocument` |

#### How It Was Fixed
Replaced full-stream `bufferedReader().readText()` calls with `readBoundedText(context, uri, maxChars)`, which reads chunks into a 4,096-char buffer and halts as soon as `maxChars` (`12,000` for AI attachments, `40,000` for spectra/CSV) is reached.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | User selects a large file URI and `readBoundedText()` opens the input stream | Allocates a `StringBuilder` capped at `minOf(maxChars, 4096)` initially |
| 2 | Loop at `CommonComponents.kt:337` reads at most `maxChars - sb.length` characters per iteration | Stops immediately once `sb.length == maxChars` |
| 3 | Memory usage stays bounded to the configured character limit | **Handled Safely** |

#### Conclusion
**Fix Verified** — Document imports never allocate more memory than the configured character cap regardless of source file size.
