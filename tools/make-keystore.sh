#!/usr/bin/env bash
# Membuat keystore rilis + menampilkan nilai untuk GitHub Secrets.
# Jalankan di komputer Anda (butuh JDK/keytool). JANGAN commit file .jks.
set -e
ALIAS="${1:-fatix}"
read -r -s -p "Buat password keystore (min 6 karakter): " PASS; echo
keytool -genkeypair -v -keystore fatix-release.jks -alias "$ALIAS" \
  -keyalg RSA -keysize 2048 -validity 10000 -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=Fati-X Voice, O=Fati-X, C=ID"
echo
echo "== Isi GitHub Secrets (Settings > Secrets and variables > Actions) =="
echo "KEYSTORE_PASSWORD = (password yang tadi Anda ketik)"
echo "KEY_PASSWORD      = (password yang sama)"
echo "KEY_ALIAS         = $ALIAS"
echo "KEYSTORE_BASE64   = (teks panjang di bawah)"
base64 -w0 fatix-release.jks 2>/dev/null || base64 fatix-release.jks | tr -d '\n'
echo
echo "PENTING: simpan fatix-release.jks dan password di tempat aman. Jika hilang, update aplikasi tidak bisa ditandatangani ulang."
