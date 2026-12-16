# Release signing

Every BrainWise release is signed with one permanent key. Android only installs an update
over an existing install (keeping its data) when the new APK is signed with the same key,
so this key must never change or be lost.

| | |
|---|---|
| Keystore type | PKCS12 (`brainwise-release.p12`) |
| Key | RSA 4096, alias `brainwise-release` |
| Valid until | 3 Dec 2076 |
| Certificate SHA-256 | `7C:8F:5E:CB:DD:B0:75:FC:85:80:56:A8:49:C2:9C:31:1A:75:DB:DE:2A:36:76:2F:C6:9B:57:83:B0:EF:AD:93` |

The keystore and its password are **not** in this repository and must never be committed
(`.gitignore` blocks `*.p12`, `*.jks`, `*.keystore`). Only the public certificate
fingerprint is stored here, in `release-cert-sha256.txt`.

## GitHub Actions secrets

Settings > Secrets and variables > Actions > New repository secret:

| Secret | Value |
|---|---|
| `BW_KEYSTORE_BASE64` | The keystore file as one line of base64 |
| `BW_STORE_PASS` | Keystore password |
| `BW_KEY_PASS` | Key password (same as the keystore password for PKCS12) |
| `BW_KEY_ALIAS` | `brainwise-release` |

To make the base64 line from the keystore file:
- Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("brainwise-release.p12")) | Set-Clipboard`
- macOS / Linux: `base64 -w0 brainwise-release.p12` (macOS: `base64 -i brainwise-release.p12`)

Without these secrets, CI builds only the debug APK. With them, it builds the signed
release APK and AAB and **fails** if either one's certificate differs from
`release-cert-sha256.txt`.

## Backup (do this once, now)

Keep at least two copies that do not depend on each other, for example:
1. A password manager entry (Bitwarden, 1Password, KeePass) with the `.p12` file attached and
   the password in the entry.
2. An offline copy: an encrypted USB drive, or an encrypted archive (7-Zip, AES-256) in your
   own cloud storage, with its password kept somewhere other than next to the archive.

Then delete any loose copies (downloads folder, chat attachments) so the key exists only
in the places you chose.

## Recovery

- **New computer or lost CI secrets:** restore the `.p12` and password from a backup and set
  the four secrets again. Builds pick up the same key; nothing else changes.
- **Password leaked:** the key itself is still valid. Re-encrypt the keystore with a new password
  (`keytool -storepasswd -keystore brainwise-release.p12 -storetype PKCS12`), back it up, and
  update `BW_STORE_PASS` / `BW_KEY_PASS`.
- **Keystore lost with no backup:** this cannot be recovered. Installs from GitHub would need an
  uninstall (data loss) to move to a new key. On Google Play with Play App Signing, only the
  upload key can be reset (via Play support), not the app signing key.

## Google Play

Upload `BrainWise-vX.Y.Z.aab` from the GitHub release. When enrolling in Play App Signing,
choose to **use this existing key as the app signing key** (Play Console offers the PEPK tool to
export it). Then the APKs Play delivers carry the same certificate as the GitHub APKs, so people
can move between the two without reinstalling. If Play generates its own app signing key
instead, Play-installed and GitHub-installed copies cannot update each other.
