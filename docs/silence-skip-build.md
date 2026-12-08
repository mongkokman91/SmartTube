# SmartTube Silence Skip builds

This fork builds the separate Fire OS app with package ID
`org.smarttube.silenceskip`. Stable and beta SmartTube can remain installed.
The Android APK does not install on Vega OS.

## One-time workflow setup

1. Enable GitHub Actions on the fork. Use the **SmartTube Silence Skip**
   workflow, not the inherited upstream CI, for the custom APK.
2. Make a dedicated PKCS#12 keystore with an RSA signing key and the alias
   `silence-skip`. Keep an encrypted backup outside GitHub. Never commit the
   keystore or its password. For example, run the following locally; it prompts
   for a password instead of recording it in shell history:

   ```bash
   keytool -genkeypair -storetype PKCS12 -keystore silence-skip.p12 \
     -alias silence-skip -keyalg RSA -keysize 3072 -validity 10000 \
     -dname 'CN=SmartTube Silence Skip'
   ```
3. Add Actions repository secrets `SILENCE_SKIP_KEYSTORE_B64` (the PKCS#12 file
   encoded as standard base64) and `SILENCE_SKIP_KEYSTORE_PASSWORD`.
   Set Actions repository variable `SILENCE_SKIP_SIGNER_SHA256` to the
   certificate SHA-256 shown by `keytool -list -v -storetype PKCS12
   -keystore silence-skip.p12 -alias silence-skip`. Colons in the fingerprint
   are accepted. Restrict write access to the fork's default branch.
4. Run **SmartTube Silence Skip** on the default branch. It runs Android lint,
   a deterministic silence-skipping test, the app unit-test task, and the
   release build. A separate job signs and
   verifies only the universal APK with the isolated package ID. Download
   **SmartTube-Silence-Skip** from a successful run; do not install the
   intermediate unsigned artifact. The download includes an APK checksum.

The workflow runs again when the fork is updated. Its weekly upstream check
detects changes and previews merge conflicts without running upstream build code
or touching the signing key. Review and merge upstream updates before making
signed APKs available. If the GitHub fork disables scheduled Actions, enable
the schedule in the fork's Actions settings. No upstream changes are merged
or installed automatically.

## Fire TV

After enabling ADB debugging and approving the development computer once,
install the APK from a computer on the same home network as the TV. Verify
`sha256sum -c SHA256SUMS` before installing. If more than one ADB device is
connected, specify this exact Fire TV with `adb -s <device-id>`. Subsequent
updates use `adb -s <device-id> install -r <apk>` and the same signing key.
Keep ADB on the local network; do not expose it to GitHub-hosted runners or
port-forward it on your router.

For the first device check, compare toggle off/on with a clip containing true
silence, confirm normal speech stays in sync, change playback speed, and restart
the app to confirm the preference survives. The build job does not replace that
device test. Audio passthrough or tunneling can bypass PCM processing.
