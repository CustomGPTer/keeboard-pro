# KeeBoard Pro security

A keyboard sees everything you type, so it has to be trustworthy. This page explains how KeeBoard Pro handles your data, in plain terms, with pointers to the code so anyone can check it.

## What KeeBoard Pro protects against

- **Your typing leaving the phone.** KeeBoard Pro has no internet permission. It cannot send what you type anywhere. Suggestions, corrections and voice typing all run on the phone.
- **Someone reading your saved clipboard.** Saved clipboard items and other private data are encrypted, and the clipboard panel can be locked with a PIN and fingerprint.
- **Old data being recovered.** Burn timers destroy chosen data on a schedule, and burning throws away the encryption key, so old copies left on the phone's storage can never be read again.
- **Backups leaking data.** Android backup is switched off for the app. KeeBoard Pro's own backups are encrypted with a password you choose.

It does not protect against a phone that is already compromised, or the app you are typing into: that app still receives what you type, as with any keyboard.

## How your data is protected

1. **Encrypted store.** Private data (saved clipboard items, your dictionary, learned words, settings marked private) is encrypted with AES-256-GCM using a key held in Android Keystore, which cannot be exported (`SecureStore.java`).
2. **Burning rotates the key.** When data burns, what is left is re-encrypted under a brand-new key and the old key is destroyed, so anything written under the old key becomes unreadable (`SecureStore.java`, `BurnManager.java`).
3. **Sensitive copies stay in memory.** Copies from password fields and Incognito copies are never written to storage. They are held in memory for 2 minutes, masked (`ClipboardVault.java`).
4. **PIN lock.** The optional PIN is stored only as a PBKDF2-HMAC-SHA256 hash (120,000 rounds, random salt). Five wrong tries in a row either burn your data (if you turn that on) or make you wait 30 seconds, doubling each time. The PIN is typed on KeeBoard Pro's own pad, so the app you are in never sees it (`LockManager.java`).
5. **Encrypted backups.** Backups are encrypted with AES-256-GCM using a key derived from your backup password with PBKDF2-HMAC-SHA256 (210,000 rounds) (`SettingsActivity.java`).
6. **Learned aim is numbers only.** Learn my aim is on until you turn it off. For each letter key it keeps a count and two averages of where taps land, in `aim.xml` in the app's private storage. It holds no text, is never exported or backed up, learns nothing in password, private, email or web boxes or in Incognito, and is cleared by its switch, Forget my aim, Reset all private data or a burn of Personal words (`AimLearner.java`).
7. **Words are learned only if you ask.** Learned words is off until you turn it on. When on, KeeBoard Pro counts single words the dictionary doesn't know, never sentences, and learns one after 3 uses. Nothing is counted in password, private, email or web boxes, or in Incognito. Counts and words sit in the encrypted store, burn with Personal words, and counts are dropped after 60 days or when you turn it off (`WordLearner.java`, `SecureStore.java`).

## Permissions

Microphone (only for voice typing you start), vibration (key feedback), start at boot (so burn timers carry on after a restart) and fingerprint (optional). No internet, no contacts, no storage access, no adverts, no trackers and no analytics.

## Check the APK matches this code

Every release is checked automatically: the **Verify release** workflow builds KeeBoard Pro from this source and compares every file inside the published APK with its own build. The only files allowed to differ are the signature files, which only the original signing key can make. You can run the same check yourself with `.github/verify_apk.py`.

## Reporting a problem

If you find a security problem, please email **hello@torusapps.com** with "KeeBoard Pro security" in the subject, rather than opening a public issue. Reports are read by the developer, and confirmed issues are fixed and credited (with your permission) on torusapps.com.
