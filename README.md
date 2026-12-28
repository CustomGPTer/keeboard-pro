<p align="center"><img src="screens/keeboard-pro-icon.svg" width="96" height="96" alt="KeeBoard Pro icon"></p>

<h1 align="center">KeeBoard Pro</h1>

<p align="center"><b>A private keyboard with a private clipboard and burn timers.</b><br>A free Android app. No adverts, no tracking, no internet access.</p>

<p align="center"><a href="https://torusapps.com/keeboard-pro/"><b>Download KeeBoard Pro APK</b></a> &nbsp;·&nbsp; <a href="https://torusapps.com/apps/">All Torus apps</a> &nbsp;·&nbsp; <a href="https://torusapps.com/keeboard-pro/privacy/">Privacy policy</a></p>

<p align="center"><img src="screens/keeboard-pro-1.webp" width="220" alt="KeeBoard Pro screen 1"> <img src="screens/keeboard-pro-2.webp" width="220" alt="KeeBoard Pro screen 2"> <img src="screens/keeboard-pro-3.webp" width="220" alt="KeeBoard Pro screen 3"></p>

## Open source

KeeBoard Pro is free and open source under the [GNU GPL version 3](LICENSE), with the additional terms in [NOTICE](NOTICE). Anyone can read the code, check what it does and build it themselves.

- **Source code:** the [`KeeBoardPro/`](KeeBoardPro/) folder.
- **How it is secured:** [SECURITY.md](SECURITY.md) explains the encryption and what it protects against.
- **Every release is checked:** the [Verify release](../../actions/workflows/verify.yml) workflow builds KeeBoard Pro from this code and confirms the published APK matches it file for file (apart from its signature).
- **Forks are welcome,** but they must keep the credit "Based on KeeBoard Pro by Jonathan Jackson – torusapps.com" in their About screen, use their own name and icon, and stay under GPL-3.0.
- **Questions and ideas:** [Torus Apps community](https://github.com/CustomGPTer/torus-community/discussions).

### Build it yourself

Linux or WSL, Python 3, JDK 21, Android SDK Platform 37.2 and Build Tools 37.0.0. Link them into a `toolchain` folder, then build:

```
cd KeeBoardPro
mkdir -p toolchain/sdk/build-tools toolchain/sdk/platforms
ln -s $ANDROID_HOME/build-tools/37.0.0 toolchain/sdk/build-tools/37.0.0
ln -s $ANDROID_HOME/platforms/android-37.2 toolchain/sdk/platforms/android-37.2
ln -s /usr/lib/jvm/java-21-openjdk-amd64 toolchain/jdk
python3 build.py
python3 ../.github/verify_apk.py KeeBoardPro.apk KeeBoardPro_*.apk
```

Without the original key, build.py signs your copy with a new key of its own, so it installs as a separate copy. The last line compares your build with an APK downloaded from torusapps.com or the Releases page.

## About KeeBoard Pro

KeeBoard Pro is everything in KeeBoard, plus three things for people who want their typing to leave no trail: a private clipboard that other apps can't read, burn timers that destroy your data when you choose, and an optional PIN and fingerprint lock. Like KeeBoard, it has no internet permission.

### Private clipboard

- **Copies only the keyboard can see:** what you copy is kept encrypted inside the keyboard and Android's clipboard is emptied, so other apps can't read it.
- **Paste from the keyboard:** tap an item in the clipboard panel, or use Tools › Paste for the newest one. It works in password fields too.
- **Grace time if you want it:** leave a copy on Android's clipboard for a few seconds so an app's own Paste still works. Off until you turn it on.
- **Passwords in memory only:** copies marked sensitive are kept for 2 minutes and never written to storage.

### Burn timers

- **You choose what burns:** clipboard, personal words, shortcuts, emoji history, imported pictures, and even settings and theme.
- **Timers:** clipboard items expire after a set time, a burn after the keyboard hasn't been used for a while, and a daily or repeating burn. From 5 minutes to 365 days.
- **Extra ways to burn:** a panic button on the toolbar (hold for 2 seconds), on phone restart, on switching keyboard, or after 5 wrong PINs. All off until you turn them on.
- **Gone for good:** a burn destroys the key the data was locked with.

### Lock

- **PIN and fingerprint:** protects the clipboard and the privacy, burn and backup settings. Typing never asks for it.
- **The PIN stays in the keyboard:** it is typed on KeeBoard Pro's own pad, so the app you're in never sees it.

### Typing extras

- **Learns your aim:** the edges between letters move to where your thumbs land. It keeps averages for each key on the phone, never what you type, and has a switch.
- **Tidy spaces:** a space typed before a full stop or comma is taken out, and so is a second space after one.
- **Learned words:** optional, and off until you turn it on. A word the dictionary doesn't know is learned after you type it 3 times. It stays encrypted on the phone, and you can remove it or burn it.
- **Emoji suggestions:** type pizza or happy birthday and the emoji shows in the suggestion bar.
- **Colour picker:** pick your own keyboard colours with a live preview, and a warning if the letters would be hard to read.

### Everything from KeeBoard

- **UK and US English** with predictive text ranked by how common each word is and the word before, next-word suggestions, strict auto-correction, glide typing, gestures, and voice typing worked out on the phone.
- **3,963 emojis,** offline GIFs and stickers, text shortcuts and an editing panel.
- **One-handed, split and floating layouts,** your own colours and background, and an encrypted backup. KeeBoard backups restore into KeeBoard Pro.

## Download the KeeBoard Pro APK

- **Official download:** [torusapps.com/keeboard-pro](https://torusapps.com/keeboard-pro/), with the app's screens, release notes and privacy X-ray.
- **From GitHub:** the APK is attached to each release on the [Releases page](https://github.com/CustomGPTer/keeboard-pro/releases).
- **Needs:** Android 10 or later. **Works on:** phones, tablets, foldables.
- **Installs beside KeeBoard:** it is a separate app, so you can keep both.
- **Updates:** the free [Torus Apps](https://torusapps.com/torusapps/) app installs every Torus app and keeps them up to date.

## Privacy

| Adverts | Trackers | Internet access |
| :---: | :---: | :---: |
| None | None | No |

Full details: [privacy policy](https://torusapps.com/keeboard-pro/privacy/) and [terms of use](https://torusapps.com/keeboard-pro/terms/).

---

KeeBoard Pro is developed by Jonathan Jackson, is open source under GPL-3.0, and is one of the free Android apps at [Torus Apps](https://torusapps.com/), all with no adverts and no tracking. Questions: [hello@torusapps.com](mailto:hello@torusapps.com).

If it's useful to you, you can [buy me a coffee](https://torusapps.com/coffee?from=github). Even one helps, and nothing is ever locked.
