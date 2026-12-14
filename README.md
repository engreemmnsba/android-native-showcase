# Native Android (Java) Apps

**Two native Android apps I built in Java before moving to Flutter: an offline family and aid registry, and the first version of Nour Network, a network-card distribution app for a client.**

> العربية: [README.ar.md](README.ar.md)

> This repository is a showcase. The full source code is private and available on request. It holds a write-up and a few code samples taken from the real projects.

## At a glance

| | Family & aid registry | Nour Network, card distribution (first version) |
|---|---|---|
| **What it does** | Registers households and their members, plans aid distributions, tracks who received aid and who paid fees, sends bulk SMS | Manages distributors, card batches, payments, card stock, field tasks and staff roles for one network owner |
| **Data** | All records in a local Room (SQLite) database on the device; Firebase only for the licence check | Cloud Firestore |
| **Key Android parts** | Room (entities, views, DAOs, a written migration), WorkManager, LiveData, Apache POI | Firebase Auth, Firestore, FCM, MVVM (repositories + ViewModels), Navigation |
| **SDK** | minSdk 26 · targetSdk 35 · Java 17 | minSdk 24 · targetSdk 36 · Java 11 |
| **Status** | Used in two versions: one for a school used as a shelter, one for a displacement camp | Used by one client, then rebuilt in Flutter; that rebuild became [Shabakti](https://github.com/engreemmnsba/shabakti-showcase) |

---

## 1. Offline family & aid registry

### The problem

A shelter or camp team has to know who lives there, what each household needs, and who already got which aid. On paper or in loose spreadsheets this goes wrong fast: the same family is counted twice, people are missed in a distribution, and nobody can quickly answer "which households have a member over 60 with a chronic condition?". Internet is not reliable, so the tool has to work on a phone without a connection.

All household and aid data lives in a local Room database on the device. The app uses Firebase (anonymous sign-in + Firestore) only to check its licence on activation.

### What the app does

- **Households and members.** Each household has a head and members. Household details include housing, work and accommodation status, and special needs (health conditions, disabilities, injuries) stored as coded types.
- **Search and filters.** One screen filters households by household fields and by member fields (gender, relation, age range, special-needs codes, notes) at the same time.
- **Aid distributions.** Staff define aid types (with or without a fee), then tick each household as received and/or paid for a given distribution day. The app shows who has not received it yet and the total of unpaid fees.
- **Excel import.** Imports households and members from `.xlsx`. It detects the layout (one row per household, or one row per person), checks ID numbers and birth dates, skips duplicate IDs (a replace policy also exists in code), saves everything in one Room transaction, and can save the rejected rows with their reasons as an Excel error report. A separate import reads contact lists for SMS: it finds the phone column on its own, normalises Arabic-Indic digits, and removes duplicates.
- **Excel export.** Households (one row per household or per person) and aid records.
- **Bulk SMS.** Sends a message to a list of numbers from the phone's own SIM, with progress and a file of the numbers that failed.
- **Backups.** A daily automatic backup writes the whole database to a dated Excel file and keeps the last 7.

### Architecture

```mermaid
flowchart LR
  UI[Activities / Fragments] --> VM[ViewModels + LiveData]
  VM --> DAO[Room DAOs]
  DAO --> DB[("Room / SQLite<br/>11 tables · 2 views")]
  WM[WorkManager] --> BW["BackupWorker<br/>every 24 h"] --> DB
  BW --> X[("Downloads/<br/>backup_yyyy_MM_dd.xlsx")]
  WM --> SW[SmsWorker] --> SIM[SmsManager]
  SW --> CSV[("failed numbers CSV")]
  XI[Excel import<br/>households + people] --> DAO
  XL[Excel contacts<br/>Apache POI] --> SW
  ACT[Activation] -. licence check only .-> FB[(Firebase)]
```

### Engineering highlights

#### 1. A relational model in Room, with filtering done in SQL
- **Problem:** Staff need to combine many conditions on a household *and* on its members, and a phone can't load every person into memory to filter in Java.
- **Decision:** 11 Room entities (households, people, aid types, aid records, and special-needs types linked to people through join tables) and 2 database views. The `PersonWithAge` view computes age in SQL. The main filter is one DAO query with optional parameters (`:param IS NULL OR ...`) and `EXISTS` sub-queries over members and their special-needs codes, returned as `LiveData`.
- **Result:** The list updates on its own when data changes, and every filter combination runs as a single SQL query on the device.

#### 2. A migration written to keep existing records
- **Problem:** The database changed many times (it is at schema version 13) while it already held real records on devices in the field.
- **Decision:** A hand-written Room migration. The 11 → 12 migration normalises date strings, deletes rows with broken foreign keys, rebuilds a table in a temporary copy with cascading foreign keys, swaps it in, and recreates the exact indexes that Room expects.
- **Result:** The migration moves existing records into the new structure (new constraints, new unique indexes) instead of dropping them. To be clear, it is not switched on yet in the shipped builds: they still use Room's destructive fallback, and the daily Excel backup is the safety net. Registering this migration is the next step.

#### 3. Safe "mark as received / paid"
- **Problem:** A household might have no aid record yet for a distribution day. Two separate writes (create, then update) could leave half-done data.
- **Decision:** One row per (aid type, date, household). `INSERT OR IGNORE` creates the row when missing, and the update runs in the same Room `@Transaction`. A unique index on that triple blocks duplicates.
- **Result:** Ticking a household always gives exactly one correct row, and "not received yet" queries also include households with no row at all.

#### 4. Long jobs that survive the screen
- **Problem:** Sending hundreds of SMS or exporting the whole database takes time. If the user leaves the screen, the work must not stop halfway without telling anyone.
- **Decision:** Both run as WorkManager workers. The backup is a unique `PeriodicWorkRequest` every 24 hours. `SmsWorker` runs in the foreground with a progress notification, checks the `SEND_SMS` permission first, splits long messages into parts, waits between messages, stops cleanly if cancelled, and saves failed numbers to a CSV in Downloads (MediaStore on Android 10+). `BackupWorker` writes the Excel backup, deletes all but the last 7, and notifies the result.
- **Result:** Staff can start a send or a backup and keep working. They always get a final count, and a file of what to retry.

---

## 2. Nour Network: card distribution app (first version)

### The problem

A local internet network owner sells prepaid access cards through distributors in several areas. They need to know which batch went to which distributor, what was paid, what is still owed, how much stock each person holds, and who changed what. Different staff must see different things: an area worker should not see the totals of other areas.

### What the app does

- **Distributors and card batches.** Assign batches to distributors, record payments, and confirm or reject batches (admin). Areas can turn on auto-confirmation.
- **Card stock.** Track each user's stock per card type, and handle stock requests.
- **Areas.** Users work inside one area, or across all areas with a special permission.
- **Tasks, expenses, discounts, summaries** per area and per distributor.
- **Roles and permissions.** Admins build custom roles from a catalog of 75 permission keys in 16 groups.
- **Activity log** for every successful action, and push notifications with FCM.

### Architecture

```mermaid
flowchart LR
  UI[Fragments<br/>Navigation + ViewBinding] --> VM[ViewModels<br/>BaseViewModel / LiveData]
  VM --> RP[RepoProvider]
  RP --> R[17 repositories<br/>BaseRepository]
  R --> FS[(Cloud Firestore)]
  R --> AL[AuditLogger] --> FS
  A[Firebase Auth] --> S[SessionManager<br/>uid · role · area]
  S --> R
  FS -. checked by .-> RULES{{firestore.rules<br/>user → role → permission}}
  FCM[Firebase Cloud Messaging] --> UI
```

### Engineering highlights

#### 1. Clear MVVM layers
- **Problem:** Firebase calls spread across screens become hard to change and impossible to audit.
- **Decision:** Screens talk only to ViewModels. Every ViewModel extends `BaseViewModel`, which exposes loading, error, success and warning as `LiveData`. ViewModels get repositories from `RepoProvider` (17 repositories, created lazily and reset on logout). Every repository extends `BaseRepository`, which gives one callback style and one audit logger.
- **Result:** Each feature follows the same path, from screen to ViewModel to repository to Firestore, and logging is built into the base class instead of being repeated in every screen.

#### 2. Permissions checked by the database, not just hidden in the UI
- **Problem:** Hiding a button is not security. A modified client could still read or write anything.
- **Decision:** Permissions are keys like `CARD_BATCH_CONFIRM` defined once in `AppPermissions`. Roles store a list of keys in Firestore. `firestore.rules` reads the user's document, then their role, and checks the key (`hasPerm`). Where a role should change only part of a document, the rule limits the changed fields with `affectedKeys().hasOnly([...])`. Area workers can only read confirmed batches in their own area. A batch can be created as "confirmed" only by a confirmer or in an auto-confirm area.
- **Result:** The same permission keys drive what the app shows and what the database allows.

#### 3. An activity log that can't be rewritten
- **Problem:** When money and stock are involved, the owner needs to know who did what, and nobody should be able to edit that history.
- **Decision:** `AuditLogger` writes one `activity_logs` document per successful repository action, stamped with the user's id, role and area from the session. The rules allow `create` for any signed-in user, `read` only with `LOGS_VIEW`, and `update: if false`.
- **Result:** Log entries can be added but never edited.

#### 4. Correct counters and controlled read costs
- **Problem:** Two people changing the same stock at once can corrupt totals, and unbounded queries get expensive on Firestore.
- **Decision:** Stock changes run in Firestore transactions (read current total and remaining, then write the new values). List queries use fixed limits from one place (`FirestoreLimits`), and `whereIn` lookups are split into chunks of 10.
- **Result:** Stock numbers stay consistent under concurrent edits, and reads stay predictable.

### What came next

I later rebuilt Nour Network in Flutter (the version now on [Google Play](https://play.google.com/store/apps/details?id=dev.rovira.mynour)), and that rebuild became **Shabakti**, a multi-tenant SaaS product with tenant isolation, a larger permission model, Cloud Functions and an AI assistant. See [shabakti-showcase](https://github.com/engreemmnsba/shabakti-showcase).

---

## Tech stack

**Registry app:** Java 17 (with core library desugaring) · Android SDK (minSdk 26, targetSdk 35) · Room 2.6.1 · WorkManager 2.9.0 · Firebase Auth + Firestore (licence check only) · Lifecycle LiveData / ViewModel 2.6.2 · Apache POI 5.2.2 · RecyclerView, Material, Flexbox, ViewBinding

**Card distribution app:** Java 11 · Android SDK (minSdk 24, targetSdk 36) · Firebase Auth · Cloud Firestore · Firestore Security Rules · Firebase Cloud Messaging · Credential Manager + Google ID · Navigation component · Lottie · Material, ViewBinding

## Code samples

Each file in [`samples/`](samples) is taken from the real projects and trimmed to stay readable. A short header explains each one. Package names are neutral, and some comments are translated to English.

| File | Shows |
|---|---|
| [`01-registry-room/AppDataBase_Migrations.java`](samples/01-registry-room/AppDataBase_Migrations.java) | Room database (11 entities, 2 views) and a table-rebuilding migration (written, not yet switched on) |
| [`01-registry-room/AidDistributionDao.java`](samples/01-registry-room/AidDistributionDao.java) | Aggregates, `NOT EXISTS` queries and `@Transaction` "ensure row, then mark" |
| [`02-registry-workers/BackupWorker.java`](samples/02-registry-workers/BackupWorker.java) | Daily WorkManager backup to Excel, keeping the last 7 |
| [`02-registry-workers/SmsWorker.java`](samples/02-registry-workers/SmsWorker.java) | Foreground bulk-SMS worker with progress, cancel and a failed-numbers file |
| [`03-cards-firebase/AppPermissions.java`](samples/03-cards-firebase/AppPermissions.java) | The permission catalog used by roles and rules |
| [`03-cards-firebase/BaseRepository.java`](samples/03-cards-firebase/BaseRepository.java) | Base repository and the audit logger |
| [`03-cards-firebase/RepoProvider_BaseViewModel.java`](samples/03-cards-firebase/RepoProvider_BaseViewModel.java) | MVVM wiring: repository provider and base ViewModel |
| [`03-cards-firebase/firestore.rules`](samples/03-cards-firebase/firestore.rules) | Role-based rules, field-limited updates, append-only log |

## My role

I built both apps on my own: requirements, data model, Android code, Firestore security rules, and delivery.

**Reem Mansour**, Full-Stack Software Engineer

[rovira.dev](https://rovira.dev) · [GitHub](https://github.com/engreemmnsba) · [LinkedIn](https://www.linkedin.com/in/reem-mansour-a76938247) · reem.mns.ba@gmail.com
