# KeeBoard Pro 1.1.0

Offline Android keyboard developed by Jonathan Jackson. KeeBoard Pro is KeeBoard 1.0.0 plus a private clipboard, burn timers and an optional PIN/fingerprint lock. Package: com.jonjackson.keeboardpro; versionCode: 10; Android 10+. It is a separate app from KeeBoard (different package and signing key), so both can be installed.

Read docs/KeeBoardPro_Install_and_Recovery_Guide.md for installation, features, privacy, practical limits and rebuilding. Exact checks are in docs/VALIDATION_SUMMARY.md and the test reports beside it. Changes are in docs/CHANGELOG.md.

## Build offline

From the extracted PRIVATE recovery folder on Linux x86_64 (or WSL2 on Windows) with Python 3 available, run:

    python3 build.py

The private archive includes the KeeBoard Pro signing key, JDK, Android SDK platform android-37.2, build-tools 37.0.0, data/model/assets and dependency AARs. No Android Studio, Gradle, Maven downloads or pip packages are needed.

The SOURCE-only ZIP excludes the signing key and toolchain. Never build a release without the original KeeBoard Pro key in signing/: build.py refuses to make a new key when signing/password.txt exists, but if both are missing it creates a brand-new identity that cannot update installed copies. Increase versionCode for every update.

## Signing

signing/KeeBoardPro_Release.p12, signing/password.txt, alias keeboardpro-release. This is NOT the KeeBoard key. Keep the private archive private. Public certificate evidence is under docs/.

## Tests

    javac -d out src/com/jonjackson/keeboardpro/BurnClock.java tests/BurnClockTests.java && java -cp out BurnClockTests
    javac -d out2 src/com/jonjackson/keeboardpro/LanguageEngine.java tests/EngineTests.java && java -cp out2 com.jonjackson.keeboardpro.EngineTests .
    javac -d out2 src/com/jonjackson/keeboardpro/WordLearner.java src/com/jonjackson/keeboardpro/EmojiWords.java tests/WordTests.java && java -cp out2 com.jonjackson.keeboardpro.WordTests .
    python3 scripts/audit_release.py
    python3 scripts/build_android_tests.py   (on-phone checks: RuntimeChecks, NativeChecks, NavigationChecks, LifecycleChecks, AuditChecks)

## Privacy and authorship

No INTERNET permission. No accounts, ads, tracking, telemetry, cloud backup or translation. Nothing is learned from typing unless Learned words is turned on; then only single words are counted, encrypted on the phone. Permissions: microphone (deliberate offline dictation), vibration (haptics), RECEIVE_BOOT_COMPLETED (burn timers carry on after a restart, and the optional burn on restart) and USE_BIOMETRIC (optional fingerprint unlock). No exact-alarm permission. The receiving app still receives what you type. Bundled dictionary, Unicode/font and voice components retain required notices in About → Licences. See COPYRIGHT.md and docs/THIRD_PARTY_COMPONENTS.md.
