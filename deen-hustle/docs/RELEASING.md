# Releasing Deen Hustle (Play closed testing)

## 1. Create the upload key (once, on your own computer — never in the repo)

```bash
keytool -genkeypair -v -keystore deen-hustle-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Keep `deen-hustle-upload.jks` and its passwords in a password manager. Enrol in **Play App Signing**
(Play holds the app signing key; this file is only the upload key, and Play can reset it if lost).

## 2. Signing comes only from environment variables

`app/build.gradle.kts` reads:

| Variable | Meaning |
|---|---|
| `DH_KEYSTORE_PATH` | path to the `.jks` file |
| `DH_KEYSTORE_PASSWORD` | keystore password |
| `DH_KEY_ALIAS` | key alias (e.g. `upload`) |
| `DH_KEY_PASSWORD` | key password |
| `DH_VERSION_CODE` | optional; must increase with every upload (default 1) |
| `DH_VERSION_NAME` | optional; e.g. `0.9.0` (default `0.9.0`) |

Without `DH_KEYSTORE_PATH` the release build is produced **unsigned** (CI and local checks still work).
`.gitignore` excludes `*.jks`, `*.keystore`, `keystore.properties`, `.env*` and `local.properties`.

Local signed bundle:

```bash
DH_KEYSTORE_PATH=~/keys/deen-hustle-upload.jks DH_KEYSTORE_PASSWORD=… DH_KEY_ALIAS=upload DH_KEY_PASSWORD=… DH_VERSION_CODE=1 DH_VERSION_NAME=0.9.0 ./gradlew :app:bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab` (R8 minified, resources shrunk).

## 3. Or build it in GitHub Actions

Add repository secrets `DH_KEYSTORE_BASE64` (`base64 -w0 deen-hustle-upload.jks`), `DH_KEYSTORE_PASSWORD`,
`DH_KEY_ALIAS`, `DH_KEY_PASSWORD`, then run **Actions → Deen Hustle release bundle → Run workflow** with a
version code and name. It runs tests + lint first, decodes the key to the runner's temp folder, builds,
deletes the key, and uploads the `.aab` as an artifact.

## 4. Play Console checklist (closed testing)

1. Create the app: name per `docs/store-listing.md` (≤ 30 characters), default language English (UK or US), add Malay (ms).
2. App content: privacy policy URL (host `docs/privacy-policy.md`), Data safety (`docs/play-data-safety.md`), ads = No, target audience 13+ (or as you decide), content rating questionnaire.
3. Permissions declarations: `docs/play-declarations.md` (exact alarms, foreground service type, full-screen intent).
4. Store listing EN + MS from `docs/store-listing.md`; upload screenshots listed there.
5. Testing → Closed testing → create track → upload the `.aab` → add testers (email list or Google Group, up to your 50) → roll out.
6. Install from the opt-in link on the three test phones (gate).
