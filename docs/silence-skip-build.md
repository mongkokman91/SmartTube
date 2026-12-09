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

The workflow runs again when the fork is updated. Its daily upstream check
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

## In-app updates

The first APK had version code 2483. For in-place updates, recover the original
signing key before enabling release publication. Its certificate SHA-256 is
`A142DBAF7BD5F2654C0F96373AE6715E86BF9EBF04E67EAB3DF0587886FA7EBD`.
A newly generated key is not a replacement for that installation.

The daily upstream check previews the latest stable tag. Review and merge it
before Actions builds the resulting push. The update channel is published only
by selecting **Publish the reviewed, signed build to the in-app update channel**
when manually dispatching the workflow; the default remains artifact only.
The update channel requires the original signer and an increasing version code.

Install the first build containing the updater manually over the existing app
using the original signer. The app will then check for stable fork releases
and use Android's installer only after you choose to install an update. Stable
and beta SmartTube keep their existing updater.
