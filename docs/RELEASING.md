# Releasing the launcher (signed updates)

The launcher checks `https://api.github.com/repos/frenchfries777mc/FF777-Launcher/releases/latest` for a newer version.
It installs an update by itself **only** when the release carries a valid Ed25519 signature made with the project's
signing key. Without a public key built into the launcher, it only tells the user that a new version exists and links
to the release page.

## One-time setup

```bash
./gradlew :launcher-app:generateUpdateKey
```

* The **private key** is written to `~/.ff777/update-signing.key` (or the path in `FF777_UPDATE_KEY`). Keep it outside
  the repository and back it up somewhere safe. Anyone who has it can publish updates that launchers will install.
  `.gitignore` ignores `*.key` and `update-signing*` as a safety net.
* The **public key** is written to `launcher-core/src/main/resources/dev/ff777/launcher/update-key.pub`. Commit it.
  Launchers built from then on can verify signed releases.
* The task refuses to overwrite an existing key. If the private key is ever lost or leaked, make a new key, commit the
  new public key and publish a release that users update to manually.

## Each release

1. Raise `version` in `gradle.properties` (semantic versions, e.g. `0.2.0`).
2. Build and sign:

   ```bash
   ./gradlew build :launcher-app:signDistZip
   ```

   This produces `launcher-app/build/distributions/ff777-launcher-<version>.zip` and `ff777-launcher-<version>.zip.sig`.
   The task checks the signature against the committed public key before writing it.
3. Create a GitHub Release with the tag `v<version>` and upload **both** files with exactly these names.
   Installers for new players can be built at the same time, locally or with the Installers workflow; see
   [INSTALLERS.md](INSTALLERS.md). Attach them to the release as extra files. The updater only uses the zip and its
   `.sig`.
4. Publishing a release is public: double-check the version, notes and files before you press publish.

## How the update is applied

* The zip (at most 256 MiB) is downloaded, and its signature is checked **before** anything is unpacked.
* Only `lib/*.jar` from the zip is unpacked, into `<data folder>/app/<version>/`.
* On the next start the launcher hands over to the newest verified version. A version that exits with an error within
  a few seconds is marked `failed`, and the next one (or the installed launcher itself) is used instead.
