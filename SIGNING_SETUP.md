# Stable APK signing

Android only lets an APK update an installed app when both APKs are signed with the same key. The workflow therefore
signs every build with one persistent key and never generates a throw-away key per run.

## The key lives in repository secrets

Because the repository is **public**, the key must never be kept in a release or in the source tree. Add these four
secrets once (Settings → Secrets and variables → Actions → New repository secret):

- `ANDROID_KEYSTORE_BASE64` – the keystore file, Base64 on one line
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The workflow reads them, signs the APK and prints the certificate SHA-256 in the log (never the passwords). If the
secrets are missing and the repository is public, the "Prepare stable signing key" step fails on purpose instead of
creating a key that anyone could download.

Only for a **private** repository there is a convenience fallback: the first run creates a random key and keeps it in a
release named `signing-key-private`; later runs restore it. Do not use that fallback for a public repository.

Keep the same key for the life of the app: a different key changes the signature and Android then refuses to update an
installed copy (a one-time uninstall is needed). Never commit the keystore, its Base64 text or the passwords. `*.jks` and
`*.keystore` are git-ignored.
