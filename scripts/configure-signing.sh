#!/usr/bin/env bash
# Run from the owner's Mac. Only the encrypted GitHub Actions secret store receives these values.
set -euo pipefail
set +x
repo=kaori050/x-player-for-phone
dir="${XX_SIGNING_DIR:-$HOME/claude/.xx-player-signing}"
test -s "$dir/xx-player.p12"
test -s "$dir/password"
export LC_ALL=C
expected=80ED16DB63DBC0F7C5DC0261F808D37C59771542FA225DAEF291FB3F8F2A8BC9
actual="$(keytool -exportcert -alias xx-player -keystore "$dir/xx-player.p12" -storepass:file "$dir/password" | openssl dgst -sha256 -binary | od -An -tx1 | tr -d ' \n' | tr 'a-f' 'A-F')"
test "$expected" = "$actual"
test "$(gh api user --jq .login)" = kaori050
base64 < "$dir/xx-player.p12" | tr -d '\n' | gh secret set XX_KEYSTORE_BASE64 --repo "$repo"
tr -d '\r\n' < "$dir/password" | gh secret set XX_KEYSTORE_PASSWORD --repo "$repo"
gh secret list --repo "$repo"
