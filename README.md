# Ettle

An Android client for [Spliit](https://spliit.app) — shared expenses for trips, households and
anything else people pay for together — written in Kotlin with Jetpack Compose, in Material 3
Expressive.

There are no accounts, no analytics and no backend of its own. A group lives on the Spliit instance
its link points at, and the app is one more member of that group: it reads and writes the same data
through that instance's API. Point it at `https://spliit.app`, or at a Spliit server you run
yourself.

## One group, every screen

A group is not a copy inside this app. It is the group on the Spliit instance, so the same group
opens in the Spliit web app in a browser, on another Android phone, and on any device someone else
is using — same expenses, same balances, same activity. Add an expense here and it is already there
when the others open the group; they add one and it is here on the next refresh, or straight from
the saved copy if the network is down.

That also means nothing to set up twice: no account to create, no data to export between devices,
and no second version of the ledger to reconcile. The group link is the whole of the setup, and it
is the whole of the access — which is why the app never uploads it anywhere and turns Auto Backup
off.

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
- [x] Import and export expenses as CSV — the file Splitwise exports can be imported straight in,
      and the file written here opens in any spreadsheet

### Expenses

- [x] Add an expense — description, amount, date, payer, category and subcategory
- [x] **Several payers on one bill**: add each person who paid and how much, and the page keeps
      saying what is still left to allocate
- [x] Split four ways: **Evenly**, **By amount**, **By shares**, **By percentage**
- [x] Select all or none of the participants at once, and save a split as the default
- [x] Mark an expense as a reimbursement
- [x] Notes on an expense
- [x] Attach photos of a receipt, taken with the camera or picked from storage — on a
      self-hosted instance that has document storage turned on. The row is not shown for
      `https://spliit.app`; see the server table below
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

### Travel and poor connectivity

A shared group is often most useful away from home — on a trip, in a foreign city, on a train or a
plane, camping, at a festival — and that is often where the signal is weakest. Ettle keeps working
there, and the same offline queue helps at home when the connection drops.

- [x] **Groups are cached on the phone**: the group list, and every group page — expenses,
      balances, totals, activity, and opened expense details — open from the saved copy when the
      instance cannot be reached
- [x] **New expenses wait offline**: add a normal expense with no signal, including several
      payers, any split mode, amount, category, date and notes; the complete expense is saved in a
      durable queue on the phone
- [x] **Edits and deletes wait too**: changing or removing an expense offline queues the change
      in the same order, and a queued delete keeps enough of the old row to keep totals correct
- [x] **Waiting changes show at once**: they appear in the list, balances, suggested payments,
      totals, category breakdown, the home total outstanding and search marked **Waiting to send**;
      a waiting edit also shows in the opened expense
- [x] **The queue survives closing the app**: waiting changes are kept in phone storage, grouped by
      group, and leave the queue only after the instance accepts them
- [x] **Weak networks are retried**: a timeout, dropped connection or server error keeps the
      change and retries with growing waits; slow links get longer timeouts, and one change is
      sent at a time so order is kept
- [x] **Collisions do not lose or double expenses**: a retry after a timeout checks whether the
      row was already created; a taken ID gets a fresh one; an edit or delete saved while a create
      is in flight is applied after the create lands; a delete of a row another person already
      removed is treated as done
- [x] **Search works both ways**: offline search finds cached expenses and waiting creates;
      online search also shows waiting creates whose words match

Receipt photos are the exception: a picked photo uploads at once, so the rest of an expense can
wait offline but a new receipt photo needs a reachable instance for now.

### The app itself

- [x] Material 3 Expressive throughout — springs for motion, tonal surfaces, and the large corner
      shapes — with skeletons rather than spinners while a page loads
- [x] Light, dark, or follow the system
- [x] Your phone's own colours (Material You) by default on Android 12 and newer, so the app sits
      in the phone's palette; older phones and anyone who turns that off get a template:
      **Default** — Spliit's green accent and its money green and red, on grey, white and black,
      the way a Google app is laid out — or Spliit's hand-made palette, Iris, Lagoon, Ember,
      Meadow, Rose, Gold, Ocean or Clay
- [x] Amounts are written the way your region writes numbers, as you type
- [x] Adaptive launcher icon
- [x] About 2.5 MB, and nothing running in the background

### Not in this app

| Feature | Why |
| --- | --- |
| **AI receipt scanning** (fill an expense from a photo) | Spliit's `ENABLE_RECEIPT_EXTRACT` needs an AI key from whoever runs the instance. The app never asks for a key and never ships a model call. Attaching a photo of a receipt works; reading the numbers off it does not. |
| **Accounts and sign-in** | Spliit has no accounts. A group link *is* the access, and the instance is the only copy of the data. |
| **Translations** | English only for now. |
| **A connected Splitwise account** | None to sign into: the app reads and writes Spliit groups, and only Splitwise's CSV export is imported from it. |

## What the app needs from the server

Any Spliit instance, including `https://spliit.app` and one you host yourself. Some features depend
on how that instance is configured:

| On the instance | In the app |
| --- | --- |
| Nothing in particular | Groups, expenses, balances, settling, activity, CSV |
| A recent version (the statistics procedures) | The Totals tab — an older instance answers "No totals on this server" |
| `ENABLE_EXPENSE_DOCUMENTS` and `S3_UPLOAD_*` set | Adding receipt photos on your own instance. The app uploads the picture to that instance, not to anyone else. On a server without them the app says the server doesn't accept photos, rather than blaming the network. The app does not offer the row for `https://spliit.app` |

## Compatibility

- `minSdk = 26` — Android 8.0 and newer
- `targetSdk`/`compileSdk` 36
- The release APK is about 2.5 MB

## Install

Ettle is not in a store yet. The first beta, `1.0.0-beta1`, is on the
[releases page](https://github.com/emilshain/ettle/releases) as a signed APK for Android 8.0 and
newer; the F-Droid listing comes with the first stable release. A debug build installs on any
Android 8.0+ phone, and can also reach a plain-`http://` Spliit instance.

## Building from source

You need a JDK 21 and an Android SDK with platform 36.

```sh
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # the JVM suite
```

The release build talks HTTPS only.

## Contributing

Issues and pull requests are welcome. [`AGENTS.md`](AGENTS.md) describes how the code is organised:
the UI conventions, motion, colour roles, offline queue and tests.

## Related projects

- [spliit-app/spliit](https://github.com/spliit-app/spliit) — the Spliit web app and the API this
  client talks to

## Licence

MIT — see [`LICENSE`](LICENSE). This client is © 2026 Emil Shain. Spliit itself is MIT-licensed,
© 2023 Sebastien Castiel; the app is an independent client for it, not affiliated with or endorsed
by the Spliit project.
