# Pank

An Android client for [Spliit](https://spliit.app), the free and open-source
[Splitwise](https://www.splitwise.com) alternative — written in Kotlin with Jetpack Compose, in
Material 3 Expressive.

There are no accounts, no analytics and no backend of its own. A group lives on the Spliit instance
its link points at, and the app is one more member of that group: it reads and writes the same data
through that instance's API. Point it at `https://spliit.app`, or at a Spliit server you run
yourself.

## Screens

| | |
|:---:|:---:|
| <img src="docs/images/groups.png" width="260" alt="The groups list"> | <img src="docs/images/expenses.png" width="260" alt="A group's expense list"> |
| **Groups** — every group, what you owe across all of them, and the ones you starred first | **Expenses** — a group's spending by day, who paid, and what each row means for you |
| <img src="docs/images/balances.png" width="260" alt="The balances tab"> | <img src="docs/images/totals.png" width="260" alt="The totals tab"> |
| **Balances** — what everyone is owed or owes, and the fewest payments that settle it | **Totals** — what the group spent, your own part of it, and the breakdown by participant |

## Features

### Groups

- [x] Create a group — name, currency (with a custom symbol if you need one), participants
- [x] Join an existing group by its link, or paste one from a shared message
- [x] Star a group to keep it at the top of the list
- [x] Archive a group and bring it back
- [x] Search your groups
- [x] Share the group link, or copy it
- [x] Edit the group's name and currency, and delete it
- [x] Import and export expenses as CSV in Splitwise's format

### Expenses

- [x] Add an expense — description, amount, date, payer, category and subcategory
- [x] A bill paid by several people: add the payers on the page, and the app says what is still to
      allocate
- [x] Split four ways: **Evenly**, **By amount**, **By shares**, **By percentage**
- [x] Select all or none of the participants at once, and save a split as the default
- [x] Mark an expense as a reimbursement
- [x] Notes on an expense
- [x] Attach photos of a receipt, taken with the camera or picked from storage
- [x] Edit and delete an expense, with an undo bar for a deletion
- [x] Search a group's expenses, and filter the list by who paid

### Who owes whom

- [x] Balances for every participant — who is owed, who owes, and how much
- [x] Suggested payments that settle a group in the fewest transfers
- [x] Mark a settlement as paid, and see your own settlements
- [x] Pick your name, so the group knows which balance is yours

### Totals

- [x] Group spending and earnings, your own spending and earnings, and your balance
- [x] A breakdown by category and by participant, adding up to the group totals

### Activity

- [x] A log of what changed in the group, and who changed it

### Without a network

- [x] Every group page is read from a saved copy when the instance cannot be reached
- [x] Edits made offline are kept and sent when a connection comes back
- [x] Queued expenses appear in the list, the totals and search, marked **Waiting to send**

### The app itself

- [x] Material 3 Expressive throughout — springs for motion, tonal surfaces, and the large corner
      shapes — with skeletons rather than spinners while a page loads
- [x] Light, dark, or follow the system
- [x] Material You colours from the wallpaper on Android 12+, or one of four palettes — Iris,
      Lagoon, Ember, Meadow — or Spliit's own emerald palette
- [x] Amounts are written the way your region writes numbers, as you type
- [x] Adaptive launcher icon

### Not in this app

| Feature | Why |
| --- | --- |
| **AI receipt scanning** (fill an expense from a photo) | Spliit's `ENABLE_RECEIPT_EXTRACT` needs an OpenAI key from whoever runs the instance. The app never asks for a key and never ships a model call. Attaching a photo of a receipt works; reading the numbers off it does not. |
| **Accounts, sign-in, sync between devices** | Spliit has no accounts. A group link *is* the access, and the instance is the only copy of the data. |
| **Translations** | English only for now. |
| **Splitwise import** | The CSV export Splitwise produces is imported, but there is no connected Splitwise account to sign into. |

## What the app needs from the server

Any Spliit instance, including `https://spliit.app` and a self-hosted one. Some features depend on
how that instance is configured:

| On the instance | In the app |
| --- | --- |
| Nothing in particular | Groups, expenses, balances, settling, activity, CSV |
| A recent version (the statistics procedures) | The Totals tab — an older instance answers "No totals on this server" |
| `ENABLE_EXPENSE_DOCUMENTS` with `S3_UPLOAD_*` | Attaching receipt photos. Without it the app says the server doesn't accept them, rather than blaming the network |

## Compatibility

- `minSdk = 26` — Android 8.0 and newer
- `targetSdk`/`compileSdk` 36
- The release APK is about 2.3 MB

## Install

1. **F-Droid** — the repository is prepared for it; the listing is not open yet.
2. **The APK** — download it from [Releases](https://github.com/emilshain/pank/releases) and tap it
   on the phone. Allow "install unknown apps" for your file manager when asked; Play Protect may
   offer to scan the file first, which is normal for a sideloaded app.

A group's link is its only credential, so automatic backup is off and the app asks for no
permission beyond network access.

## Building from source

You need a JDK 21 and an Android SDK with platform 36.

```sh
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # the JVM suite
```

The debug build can reach a plain-`http://` Spliit instance; the release build talks HTTPS only.

## Contributing

Issues and pull requests are welcome. [`AGENTS.md`](AGENTS.md) describes how the code is organised:
the UI conventions, motion, colour roles, offline queue and tests.

## Related projects

- [spliit-app/spliit](https://github.com/spliit-app/spliit) — the Spliit web app and the API this
  client talks to
- [sharneng/spliit2go](https://github.com/sharneng/spliit2go) — an independent Flutter client

## Licence

MIT — see [`LICENSE`](LICENSE). This client is © 2026 Emil Shain. Spliit itself is MIT-licensed,
© 2023 Sebastien Castiel; the app is an independent client for it, not affiliated with or endorsed
by the Spliit project.
