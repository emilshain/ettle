# F-Droid

What F-Droid needs, what this repository already does, and the rules that must hold in every change
so a listing keeps working once it is opened.

## Current state

- **Not published yet.** The listing is being prepared; do not create releases or tags for it
  until the user asks.
- The old `v1.0.2` GitHub release has been removed so the next release is a clean, single one.
- The history before it shipped as `io.github.emilshain.spliit` (1.0.0) and `app.spliit`, which
  named a domain this client does not own. Those are earlier identities, not this listing:
  `io.github.emilshain.ettle` is the stable id from here on.

## Rules for every change

These are the things F-Droid reads statically from the repository — it does not run Gradle to ask:

1. **Static version numbers.** `versionCode` and `versionName` in `app/build.gradle.kts` stay plain
   literals. Never compute them from git, a date, a file or an environment variable: a dynamic value
   makes F-Droid's auto-update either miss a release or refuse the build.
2. **`versionCode` only goes up.** Every published version needs a higher `versionCode` than the
   last, and its own `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.
3. **A stable application id.** `applicationId = "io.github.emilshain.ettle"`. Changing it means a
   new listing: the previous one cannot be upgraded over.
4. **FOSS only.** Every dependency is Apache-2.0 or MIT — Compose, AndroidX, OkHttp, Coil,
   kotlinx-serialization, material-kolor. No Play Services, no Firebase, no Crashlytics, no ads, no
   analytics, no self-update. A proprietary SDK would block the listing outright. The update check
   reads GitHub's public release page and opens it in a browser; it never downloads or installs an
   APK, so F-Droid stays the installer.
5. **An open-source licence**, already in [`LICENSE`](../LICENSE) (MIT).
6. **A public repository and a git tag per version.** F-Droid builds from the tag, not from a
   branch head. Tag the commit that is being released.
7. **No user-facing permissions beyond network access.** `INTERNET` and `ACCESS_NETWORK_STATE`
   only; the third entry in the built manifest is the signature-level
   `…DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` AndroidX adds for its own receivers and needs no
   explanation.
8. **A clean clone builds.** Only `JAVA_HOME` and `local.properties` are local settings; no JDK
   path, keystore or password is committed. `./gradlew :app:assembleRelease` without
   `keystore.properties` still produces `app-release-unsigned.apk`, which is what F-Droid's builder
   builds.

## Store metadata

`fastlane/metadata/android/en-US/` is already in place and is what F-Droid reads:

| File | What it is |
| --- | --- |
| `title.txt` | The app's name |
| `short_description.txt` | One line, under 80 characters |
| `full_description.txt` | The long description |
| `changelogs/<versionCode>.txt` | What changed in that version |
| `images/icon.png` | 512 px store icon |
| `images/phoneScreenshots/1–4.png` | Groups, expenses, balances, totals |

`images/icon.png` is rendered from `docs/art/ettle.svg` at 512 px: the plate filled with `#0C0A09`,
the mark in white. The in-app mark is the transparent `docs/art/ettle_alpha.svg`, and it is never used as an
icon — the icon always carries its plate.

Keep the screenshots in step with the app: they are taken on the `spliit_api34` emulator at
1080×2340 and scaled to 540 px wide, and the same four files are what `docs/images/` shows in the
README.

## When the listing is opened

1. Bump `versionCode` (above the last one) and `versionName`.
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.
3. Commit, then **tag the commit** — `git tag v<versionName>` — and push the tag.
4. Create the GitHub release from that tag, with the signed APK attached.
5. Add the repository to F-Droid (`fdroiddata` merge request) — a fresh listing, since the app id
   is new to it.
