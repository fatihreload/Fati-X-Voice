# APK Release bertanda tangan

1. Di komputer Anda: `./tools/make-keystore.sh` (butuh JDK). Skrip menampilkan nilai untuk Secrets.
2. GitHub repo > **Settings > Secrets and variables > Actions > New repository secret**, buat:
   `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. Tab **Actions > Build Release APK (signed) > Run workflow**.
4. Unduh APK dari Artifacts **FatiX-Voice-release-apk**.

Jangan commit file `.jks`. `.gitignore` sudah memblokirnya. Cadangkan keystore dan password Anda.
