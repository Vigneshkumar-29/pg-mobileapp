# NestPG

**NestPG** is an offline-first Paying Guest (PG) and hostel management Android application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, and **Room**. It delivers a dual-role experience—an **Owner Management Portal** and a strictly scoped **Resident (Customer) Portal**—with zero dangerous runtime permissions and full JSON backup/restore.

> **Package / Application ID:** `com.aistudio.nestpg.k7m2qx` · **Namespace:** `com.example` · **Version:** `1.0` (`versionCode = 1`) · **Currency:** `₹` (INR)

---

## Table of Contents

- [Key Highlights](#key-highlights)
- [Feature Matrix](#feature-matrix)
- [Architecture & Navigation](#architecture--navigation)
  - [Layered MVVM Architecture](#layered-mvvm-architecture)
  - [Dual-Role Navigation Map](#dual-role-navigation-map)
- [Room Database Schema (v7)](#room-database-schema-v7)
  - [Persisted Entities](#persisted-entities)
  - [UI Read Models & Domain Enums](#ui-read-models--domain-enums)
  - [Migration & Schema Notes](#migration--schema-notes)
- [Tech Stack, Libraries & Versions](#tech-stack-libraries--versions)
  - [Build Toolchain & SDK Targets](#build-toolchain--sdk-targets)
  - [Active Runtime & Test Dependencies](#active-runtime--test-dependencies)
  - [Pre-Wired Optional Dependencies (Commented Out)](#pre-wired-optional-dependencies-commented-out)
- [UI Design System & Tokens](#ui-design-system--tokens)
  - [Color Tokens (Light & Dark)](#color-tokens-light--dark)
  - [Editorial & Semantic Status Tokens](#editorial--semantic-status-tokens)
  - [Typography & Shapes](#typography--shapes)
  - [Reusable Editorial Components & UX Laws](#reusable-editorial-components--ux-laws)
- [Project Folder Structure](#project-folder-structure)
- [Demo Credentials & Sample Data Guide](#demo-credentials--sample-data-guide)
  - [Quick Sign-In](#quick-sign-in)
  - [Seeded Property & Rooms](#seeded-property--rooms)
  - [Seeded Residents & Showcase States](#seeded-residents--showcase-states)
  - [Seeded Maintenance Issues](#seeded-maintenance-issues)
- [Setup, Build & Testing](#setup-build--testing)
  - [Prerequisites](#prerequisites)
  - [Build Commands](#build-commands)
  - [Running Tests](#running-tests)
  - [Signing & Environment Configuration](#signing--environment-configuration)
  - [Permissions & Privacy Posture](#permissions--privacy-posture)
- [Offline Backup JSON Format](#offline-backup-json-format)
  - [Sample Payload Schema](#sample-payload-schema)
  - [Restore Behavior & Security Notes](#restore-behavior--security-notes)
- [Future Cloud Roadmap](#future-cloud-roadmap)
- [License](#license)

---

## Key Highlights

- **Offline-first by design:** All property, room, resident, billing, move-out notice, and maintenance records live locally in SQLite via Room (`nestpg_database.db`).
- **Dual-role portals:** Single APK serving both **PG Owners** (4-digit PIN set on first launch, stored as a salted PBKDF2-HMAC-SHA256 hash) and **Residents** (registered phone number lookup using last-10-digit matching, plus a debug-only isolated **Try Demo Customer** sandbox).
- **Verified payment trust loop:** Residents submit UPI/Bank/Cash payment proof (with UTR/reference), moving invoices to `VERIFYING` so Owners confirm receipt before marking `PAID`.
- **Offline QR code generation:** Uses ZXing Core (`3.5.3`) to generate scannable UPI payment QR posters and resident QR passes entirely on device.
- **Adaptive layouts:** Switches seamlessly between a floating dark-ink pill bottom bar (`< 600.dp`) and a Material 3 `NavigationRail` (`>= 600.dp`) with centered content capped at `840.dp`.
- **Zero runtime permissions:** Declares no dangerous Android permissions (`CAMERA`, `INTERNET`, or broad media storage). Shares generated QR posters strictly via `FileProvider` from `cache/qr_posters/`.

---

## Feature Matrix

| Area | Owner Portal | Resident (Customer) Portal |
| :--- | :--- | :--- |
| **Authentication** | Mandatory first-launch 4-digit PIN setup (no default PIN; stored as salted hash) | Registered phone number lookup; debug-only **Try Demo Customer** in isolated in-memory DB |
| **Dashboard / Home** | Split KPIs, collection trend sparkline, overdue/verification alerts, vacancy notices, quick actions | Room/bed summary, current rent status, deposit held, move-out notice status |
| **Rooms & Beds** | Create/edit/delete rooms, floor & vacant-only filters, duplicate checks, occupancy sheets, quick check-in | Read-only view of assigned room, floor, bed label, and amenities |
| **Residents** | Check in, edit, reassign room/bed (syncs unpaid bills & active notices), search, active/vacated toggle, vacate or delete with confirmations | View own profile, edit safe personal fields (emergency contact & notes only) |
| **Rent & Payments** | Monthly due generation, base/electricity/adjustment editing, flat or per-day late fees & waivers, approve/reject `VERIFYING` claims, quick mark paid, record partial payments | View itemized rent breakdown & history, pay via UPI details/QR, submit payment proof & UTR for owner verification |
| **Move-Out & Deposit** | Review requests, approve 30-day notices, itemized pending rent & other deductions, net refund calculation, settle & vacate | Submit move-out notice with planned vacate date & reason, estimate refund, cancel active request |
| **Maintenance Issues** | Create/filter/delete issues (`Active`, `Open`, `In Progress`, `Resolved`), advance status (`OPEN` -> `IN_PROGRESS` -> `RESOLVED`), priority sorting | Raise complaints for assigned room, track status & history |
| **Settings & Data** | Property profile, UPI ID, due day, late fee rules, PIN change, theme mode (`System` / `Light` / `Dark`), JSON backup & restore, Reset Demo Data | Theme mode toggle (`System` / `Light` / `Dark`), sign out |

---

## Architecture & Navigation

### Layered MVVM Architecture

NestPG uses unidirectional data flow with Kotlin `StateFlow`/`Flow`, constructor injection, and Room reactive queries.

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                         Jetpack Compose UI                              │
│  LoginScreen · OwnerPortalShell (5 tabs) · CustomerPortalShell (4 tabs) │
│  EditorialComponents · Detail Sheets · Trust & Confirmation Dialogs     │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ collects StateFlow<PgUiState>
                                    │ collects SharedFlow<String> (snackbars)
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                              PgViewModel                                │
│  Combines repository Flows + filter StateFlows (month, floor, vacant,   │
│  search, rentFilter, issueFilter, authError) into derived PgUiState     │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ suspend mutations / reactive Flows
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                              PgRepository                               │
│  Auth/PIN · Duplicate-safe CRUD · Verified payment loop · Late fees ·   │
│  Move-out settlement · Sample data seeder & reset · Backup/Restore      │
└──────────────────┬───────────────────────────────────┬──────────────────┘
                   │                                   │
                   ▼                                   ▼
┌──────────────────────────────────┐ ┌────────────────────────────────────┐
│        PgDatabase (Room v7)      │ │       Local Utility Helpers        │
│  PgDao (@Transaction atomic      │ │  PgBackupManager (org.json v1)     │
│  replaceAllData, Flow queries)   │ │  UpiQrUtil (ZXing Core 3.5.3)      │
│  SQLite: nestpg_database.db      │ │  ShareQrPosterUtil / ShareReceipt  │
└──────────────────────────────────┘ │  BillingMonthUtil (overdue & fees) │
                                     └────────────────────────────────────┘
```

### Dual-Role Navigation Map

Navigation is driven by persisted `user_session` state (`UserRole`) and Compose `Crossfade` (210ms) inside `NestPgApp`, with `BackHandler` returning secondary tabs and overlays cleanly to Home/`Overview`.

```text
                           ┌───────────────────┐
                           │    MainActivity   │
                           │    (NestPgApp)    │
                           └─────────┬─────────┘
                                     │ observes session.userRole
                ┌────────────────────┼────────────────────┐
                ▼                    ▼                    ▼
        [UserRole.NONE]      [UserRole.OWNER]     [UserRole.CUSTOMER]
        ┌────────────┐      ┌────────────────┐    ┌──────────────────┐
        │LoginScreen │      │OwnerPortalShell│    │CustomerPortalShl │
        │ • PIN      │      └────────┬───────┘    └────────┬─────────┘
        │ • Phone    │               │                     │
        │ • Try Demo │   Compact: FloatingInkPillNavBar    │
        └────────────┘   Wide (>=600dp): NavigationRail    │
                                     │                     │
          ┌──────────┬──────────┬────┴────┬──────────┐     ├─────────┬──────────┬───────────┐
          ▼          ▼          ▼         ▼          ▼     ▼         ▼          ▼           ▼
       Overview    Rooms     Tenants    Rent      Issues  Stay     Rent    Complaints   Profile
       (Home)     (+FAB)     (+FAB)  (filters)   (+FAB)  (Home)  (Pay QR)   (+FAB)     (Theme/
          │          │          │         │               │                             Info)
          │          ▼          ▼         ▼               ├─► Pay Rent Dialog
          │     RoomDetail TenantDet  Payment /           ├─► Move-Out Dialog
          │       Sheet     Sheet     Edit / Reject       └─► Complaint Dialog
          │                           Late Fee Dialogs
          ▼
     OwnerProfileSettingsScreen (full-screen overlay, BackHandler)
      • Property & UPI • Late Fee Rules • Change PIN
      • Theme Mode • Export/Restore JSON • Reset Demo Data
```

---

## Room Database Schema (v7)

Database file: **`nestpg_database.db`** · Class: `PgDatabase` · Version: **`7`**

### Persisted Entities

| Table Name | Kotlin Class | Primary Key | Key Columns & Defaults |
| :--- | :--- | :--- | :--- |
| `user_session` | `UserSessionEntity` | `id: Int = 1` | `role` (`NONE`/`OWNER`/`CUSTOMER`, default `NONE`), `loggedInTenantId: Long? = null` |
| `pg_profile` | `PgProfileEntity` | `id: Int = 1` | `propertyName` (`"My PG Residence"`), `address`, `managerName`, `managerPhone`, `currencySymbol` (locked to `"₹"`), `rentDueDay` (`5`), `ownerPin` (empty until first-launch setup; stored as `pbkdf2_sha256$<iter>$<salt>$<hash>`), `upiId`, `lateFeeEnabled` (`false`), `lateFeeGraceDays` (`3`), `lateFeeType` (`FLAT`/`PER_DAY`), `lateFeeAmount` (`100`), `themeMode` (`SYSTEM`/`LIGHT`/`DARK`) |
| `rooms` | `RoomEntity` | `id: Long` (auto) | `roomNumber`, `floor`, `totalBeds`, `rentPerBed`, `securityDeposit`, `hasAc` (`false`), `hasAttachedBath` (`true`), `notes`, `createdAt` |
| `tenants` | `TenantEntity` | `id: Long` (auto) | `roomId`, `bedLabel`, `fullName`, `phone`, `emergencyContact`, `idProofType` (`Aadhaar` default), `idProofNumber`, `monthlyRent`, `securityDeposit`, `checkInDateMillis`, `checkOutDateMillis?`, `isActive` (`true`), `notes` |
| `rent_records` | `RentRecordEntity` | `id: Long` (auto) | `tenantId`, `roomId`, `billingMonth` (`"YYYY-MM"`), `baseRent`, `electricityCharge`, `extraAdjustment` (+/-), `lateFeeApplied`, `amountDue`, `amountPaid` (calculated from `payments`), `status` (`PENDING`/`PARTIAL`/`VERIFYING`/`PAID`), `paymentMode`, `paidDateMillis?`, `note`, `submittedAmount`, `submittedMode`, `submittedRef`, `submittedAtMillis?` |
| `payments` | `PaymentEntity` | `id: Long` (auto) | `rentRecordId` (indexed), `tenantId` (indexed), `amount`, `paymentMode` (incl. `"Deposit Deduction"` on move-out), `paidAtMillis`, `referenceNote` |
| `move_out_notices` | `MoveOutNoticeEntity` | `id: Long` (auto) | `tenantId`, `roomId`, `tenantName`, `roomNumberLabel`, `noticeDateMillis`, `plannedVacateDateMillis`, `reason`, `status` (`REQUESTED`/`APPROVED`/`SETTLED`/`CANCELLED`), `depositHeld`, `pendingRentDeducted`, `otherDeductions`, `deductionNote`, `netRefundAmount`, `settledAtMillis?` |
| `maintenance_issues` | `MaintenanceIssueEntity` | `id: Long` (auto) | `roomId?`, `roomNumberLabel` (`"Common Area"`), `title`, `category` (`Plumbing` default), `priority` (`URGENT`/`MEDIUM`/`LOW`), `status` (`OPEN`/`IN_PROGRESS`/`RESOLVED`), `description`, `raisedByTenantId?`, `raisedByName`, `createdAtMillis`, `resolvedAtMillis?` |

> **Entity relationships:** Foreign keys are enforced at the repository layer rather than SQLite `FOREIGN KEY` constraints. Deleting a tenant cascades rent records and move-out notices and unlinks `raisedByTenantId` on maintenance issues (`unlinkIssuesForTenant`). Reassigning a tenant's room/bed automatically updates unpaid rent records and active move-out notices.

### UI Read Models & Domain Enums

- **Read Models (`PgEntities.kt`):**
  - `RoomWithOccupancy` — room entity + active tenants, computed `occupiedBeds`, `vacantBeds`, `isFull`, `occupancyFraction`
  - `TenantWithDetails` — tenant + `roomNumber`, `floor`, `currentMonthRent`, `activeMoveOutNotice`
  - `RentRecordWithDetails` — record + tenant/room metadata, `balanceDue`, `overdueDays`, `isOverdue`, `suggestedLateFee`, `pendingLateFeeDelta`
  - `DashboardSummary` — aggregated counts/totals plus `occupancyPercent` and `collectionPercent`
  - `CustomerPortalState` — strictly tenant-scoped slice containing only the signed-in resident's room, rent history, issues, and move-out notice
- **Filter & Domain Enums:**
  - `UserRole`: `NONE`, `OWNER`, `CUSTOMER`
  - `ThemeMode`: `SYSTEM`, `LIGHT`, `DARK`
  - `LateFeeType`: `FLAT`, `PER_DAY`
  - `RentStatus`: `PENDING` ("Due"), `PARTIAL` ("Partial"), `VERIFYING` ("Verifying"), `PAID` ("Paid")
  - `MoveOutStatus`: `REQUESTED` ("Notice Sent"), `APPROVED` ("Approved"), `SETTLED` ("Settled"), `CANCELLED` ("Cancelled")
  - `PaymentMode`: `UPI`, `CASH`, `BANK_TRANSFER`, `CARD`
  - `IssuePriority`: `URGENT`, `MEDIUM`, `LOW`
  - `IssueStatus`: `OPEN`, `IN_PROGRESS`, `RESOLVED`
  - `IssueCategory`: `PLUMBING`, `ELECTRICAL`, `WIFI`, `APPLIANCE`, `HOUSEKEEPING`, `FOOD`, `OTHER`
  - `IdProofType`: `AADHAAR`, `PAN`, `PASSPORT`, `DRIVING_LICENSE`, `STUDENT_ID`
  - `RentFilter` (`PgViewModel`): `ALL`, `OVERDUE`, `VERIFYING`, `PENDING`, `PARTIAL`, `PAID`
  - `IssueFilter` (`PgViewModel`): `ACTIVE`, `OPEN`, `IN_PROGRESS`, `RESOLVED`, `ALL`

### Migration & Schema Notes

- `PgDatabase` exports versioned schema snapshots (`exportSchema = true`) via KSP (`room.schemaLocation` → `app/schemas/com.example.data.local.PgDatabase/7.json`, `8.json`).
- Destructive fallback is **disabled**. `PgMigrations.ALL_MIGRATIONS` registers explicit, non-destructive `Migration` definitions (`MIGRATION_1_7`..`MIGRATION_6_7` and `MIGRATION_7_8`) that add missing tables and columns and migrate existing `rent_records.amountPaid > 0` values into `payments` without dropping existing data.
- For future schema changes (`version = 8+`), keep the newly exported JSON snapshot committed under `app/schemas/` and add an explicit `MIGRATION_7_8` (etc.) in `PgMigrations`.

---

## Tech Stack, Libraries & Versions

All versions are centralized in `gradle/libs.versions.toml` and applied via `app/build.gradle.kts`.

### Build Toolchain & SDK Targets

| Setting / Plugin | Value / Version | Notes |
| :--- | :--- | :--- |
| Android Gradle Plugin (AGP) | `9.1.1` | `com.android.application` |
| Kotlin Compose Plugin | `2.4.21` | `org.jetbrains.kotlin.plugin.compose` |
| KSP | `2.3.14` | `com.google.devtools.ksp` (Room compiler) |
| Secrets Gradle Plugin | `2.0.1` | Configured to read `.env` / `.env.example` |
| Google Services Plugin | `4.5.0` | `MissingGoogleServicesStrategy.WARN` |
| `compileSdk` | `36` (minor API level `1`) | Android 16 |
| `targetSdk` | `36` | Android 16 |
| `minSdk` | `24` | Android 7.0+ |
| Java Compatibility | `JavaVersion.VERSION_11` | Source & target compatibility |
| Build Features | `compose = true`, `buildConfig = true` | `isMinifyEnabled = false`, `isCrunchPngs = false` |

### Active Runtime & Test Dependencies

| Library | Version | Scope | Purpose |
| :--- | :--- | :--- | :--- |
| `androidx.compose:compose-bom` | `2024.09.00` | `implementation` / `androidTest` | Manages Compose UI, Graphics, Material 3, Icons (Core & Extended), Preview, Tooling |
| `androidx.core:core-ktx` | `1.18.0` | `implementation` | Kotlin extensions & `FileProvider` |
| `androidx.activity:activity-compose` | `1.10.1` | `implementation` | `ComponentActivity`, `BackHandler`, Document SAF launchers |
| `androidx.lifecycle:lifecycle-runtime-ktx` | `2.8.7` | `implementation` | Lifecycle coroutines support |
| `androidx.lifecycle:lifecycle-runtime-compose` | `2.8.7` | `implementation` | `collectAsStateWithLifecycle` |
| `androidx.lifecycle:lifecycle-viewmodel-compose` | `2.8.7` | `implementation` | Compose ViewModel integration |
| `androidx.room:room-runtime` & `room-ktx` | `2.7.0` | `implementation` | Local SQLite ORM with Coroutines & Flow |
| `androidx.room:room-compiler` | `2.7.0` | `ksp` | Annotation processor for DAO/Database codegen |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` / `android` | `1.10.2` | `implementation` | Async Flows, state combination, IO dispatching |
| `com.google.zxing:core` | `3.5.3` | `implementation` | Offline QR bitmap generation for UPI & Resident passes |
| `junit:junit` | `4.13.2` | `testImplementation` | Unit test runner |
| `org.robolectric:robolectric` | `4.16.1` | `testImplementation` | Local JVM Android context tests (`isIncludeAndroidResources = true`) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.10.2` | `testImplementation` | Coroutine testing utilities |
| `androidx.test:core` / `runner` / `ext:junit` | `1.6.1` / `1.6.2` / `1.3.0` | `test` / `androidTest` | Android test runners & assertions |
| `androidx.test.espresso:espresso-core` | `3.7.0` | `androidTestImplementation` | Pre-configured template test dependency |
| `compose-ui-test-junit4` / `ui-test-manifest` / `ui-tooling` | via BOM | `test` / `androidTest` / `debug` | Compose testing & inspection |

### Pre-Wired Optional Dependencies (Commented Out)

These libraries exist in `gradle/libs.versions.toml` and are commented out in `app/build.gradle.kts` to keep APK size small while making future expansion straightforward:

| Library Group | Version | Intended Future Use |
| :--- | :--- | :--- |
| `firebase-bom` (`firebase-ai`, `firebase-firestore`, `firebase-auth`, `firebase-appcheck-*`) | `35.1.0` | Cloud sync, auth, App Check, optional AI features |
| `androidx.credentials` & `credentials-play-services-auth` | `1.5.0` | Jetpack Credential Manager for Google Sign-In |
| `com.google.android.libraries.identity.googleid:googleid` | `1.1.1` | Google Sign-In identity option |
| `androidx.navigation:navigation-compose` | `2.8.9` | Type-safe multi-route navigation if expanded |
| `androidx.datastore:datastore-preferences` | `1.1.7` | Lightweight preferences storage |
| `io.coil-kt:coil-compose` | `2.7.0` | Remote/local image loading |
| `retrofit` / `converter-moshi` / `okhttp` / `logging-interceptor` | `2.12.0` / `4.10.0` | REST networking stack |
| `moshi-kotlin` / `moshi-kotlin-codegen` | `1.15.2` | JSON codegen / serialization |
| `camera-core` / `camera-camera2` / `camera-lifecycle` / `camera-view` | `1.5.0` | In-app camera / QR scanning |
| `com.google.accompanist:accompanist-permissions` | `0.37.3` | Compose permission helpers |
| `com.google.android.gms:play-services-location` | `21.3.0` | Optional location services |

---

## UI Design System & Tokens

NestPG uses a **Honey-Gold, Cream & Ink-Black** editorial palette in Light mode paired with an **Obsidian Ink & Honey-Gold** Dark mode (lifted card surfaces stay strictly lighter than the `#111214` background per Material 3 elevation guidelines).

### Color Tokens (Light & Dark)

| Material 3 Role | Light Token | Light Hex | Dark Token | Dark Hex |
| :--- | :--- | :--- | :--- | :--- |
| `primary` | `InkPrimaryLight` | `#141517` | `HoneyPrimaryDark` | `#F7C95B` |
| `onPrimary` | `OnInkPrimaryLight` | `#FFFFFF` | `OnHoneyPrimaryDark` | `#141517` |
| `primaryContainer` | `HoneyContainerLight` | `#FFF0C2` | `HoneyContainerDark` | `#3A3013` |
| `onPrimaryContainer` | `OnHoneyContainerLight` | `#1A1506` | `OnHoneyContainerDark` | `#FFE396` |
| `secondary` | `HoneySecondaryLight` | `#8C5D00` | `CreamSecondaryDark` | `#ECE7DB` |
| `secondaryContainer` | `HoneySoftContainerLight` | `#FDE6A2` | `CharcoalContainerDark` | `#2A2D32` |
| `tertiary` | `SlateTertiaryLight` | `#3E444C` | `AmberTertiaryDark` | `#F4B942` |
| `tertiaryContainer` | `SlateContainerLight` | `#E8EAEE` | `AmberContainerDark` | `#44340C` |
| `background` / `surface` | `CreamBackgroundLight` | `#F6F3EC` | `ObsidianBackgroundDark` | `#111214` |
| `onBackground` / `onSurface` | `InkOnBackgroundLight` | `#141517` | `CreamOnBackgroundDark` | `#F4F1EA` |
| `surfaceContainerLowest` | `SurfaceContainerLowestLight` | `#FFFFFF` | `SurfaceContainerLowestDark` | `#1A1C1F` |
| `surfaceContainerLow` | `SurfaceContainerLowLight` | `#F0ECE1` | `SurfaceContainerLowDark` | `#202327` |
| `surfaceContainer` | `SurfaceContainerLight` | `#EAE4D6` | `SurfaceContainerDark` | `#262A2F` |
| `surfaceContainerHigh` | `SurfaceContainerHighLight` | `#E0D9C8` | `SurfaceContainerHighDark` | `#2F343B` |
| `onSurfaceVariant` | `OnSurfaceVariantLight` | `#5D5952` | `OnSurfaceVariantDark` | `#B4B0A6` |
| `outline` | `OutlineLight` | `#8A8376` | `OutlineDark` | `#7D7B74` |
| `outlineVariant` | `OutlineVariantLight` | `#E6E0D2` | `OutlineVariantDark` | `#30353C` |
| `error` | `ErrorLight` | `#B42318` | `ErrorDark` | `#FFACA2` |
| `errorContainer` | `ErrorContainerLight` | `#FFE1DD` | `ErrorContainerDark` | `#561813` |

### Editorial & Semantic Status Tokens

| Group | Token | Hex | Usage |
| :--- | :--- | :--- | :--- |
| **Editorial Ink** | `EditorialInk` / `EditorialInkElevated` / `EditorialInkMuted` | `#141517` / `#23262A` / `#2E3136` | Floating nav pill, dark highlight tiles, primary CTAs |
| **Editorial Honey** | `EditorialHoney` / `EditorialHoneySoft` / `EditorialHoneyChip` | `#F7C95B` / `#FFF4D6` / `#FBE197` | Active indicators, tray backdrops, badges |
| **Honey Borders & Dark** | `EditorialHoneyBorder` / `EditorialHoneyDeep` / `EditorialHoneyTrayDark` / `EditorialHoneyTrayBorderDark` | `#E6B948` / `#7A5100` / `#241F13` / `#4E3F19` | Hairlines, high-contrast amber labels, dark-mode folder tray |
| **Status: Paid** | `StatusPaidGreen` / `StatusPaidContentDark` / Containers | `#146B3D` / `#81E6AD` (`#DDF5E7` / `#123924`) | Verified paid invoices |
| **Status: Partial / Verifying** | `StatusPartialAmber` / `StatusPartialContentDark` / Containers | `#8A5400` / `#FFD07B` (`#FFEFC7` / `#422C04`) | Partial payments & pending verification |
| **Status: Due / Overdue** | `StatusDueRed` / `StatusDueContentDark` / Containers | `#B42318` / `#FFA096` (`#FFE1DD` / `#4D1612`) | Overdue & urgent alerts |
| **Status: In Progress** | `StatusInProgressBlue` / `StatusInProgressContentDark` / Containers | `#1B5387` / `#90CCFF` (`#DCEEFF` / `#102E4B`) | Active maintenance progress |

### Typography & Shapes

- **Display / Body / Labels:** Bundled `Plus Jakarta Sans` (`res/font/plus_jakarta_sans.ttf`) — `displayLarge` `36sp` down to `bodySmall`/`labelMedium` `12sp`.
- **Tabular Figures / Codes:** Bundled `DM Mono` (`res/font/dm_mono.ttf`) with `fontFeatureSettings = "tnum"` on `labelSmall` (`11sp`) and used for monetary amounts, room/bed codes, phone numbers, and UTR references.
- **Shapes (`NestPgShapes`):** `small = 10.dp`, `medium = 14.dp`, `large = 22.dp`, `extraLarge = 28.dp`.

### Reusable Editorial Components & UX Laws

Core components in `EditorialComponents.kt`:
- `GreetingHeaderRow` & `HeaderCircleIconButton` — personalized top header with quick-action circular buttons
- `SplitMetricCard` — paired side-by-side KPI block
- `AmberCapPillButton` — high-contrast primary action pill with honey-gold cap
- `FloatingInkPillNavBar` — floating dark ink bottom pill with white active circle indicator and badge counts
- `FolderTabbedTray` — folder-tabbed filter container used for Rent and Issues views
- `CollectionTrendSparklineCard` — smooth collection trend sparkline chart
- `EditorialDarkHighlightTile` — obsidian ink contrast bento tile

**UX principles applied:**
- **Hick's Law:** Focused filter sets and single clear primary actions per card/screen.
- **Fitts's Law:** Minimum `48.dp` interactive touch targets and thumb-reachable bottom pill navigation.
- **Miller's Law:** Scannable KPI chunks, bento groupings, and consistent hairline-bordered flat tonal cards with generous breathing room.

---

## Project Folder Structure

```text
NestPG/
├── build.gradle.kts                      # Root Gradle plugin declarations
├── settings.gradle.kts                   # rootProject.name = "NestPG", includes :app
├── gradle/libs.versions.toml             # Centralized version catalog
└── app/
    ├── build.gradle.kts                  # Android SDK, signing, Room/KSP, dependencies
    ├── schemas/                          # Exported Room JSON schema snapshots (v7)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml       # Zero dangerous perms + FileProvider config
        │   ├── java/com/example/
        │   │   ├── MainActivity.kt       # App entry point, edge-to-edge, ViewModel wiring
        │   │   ├── data/
        │   │   │   ├── backup/
        │   │   │   │   └── PgBackupManager.kt    # JSON v1 serialize / parse / validate
        │   │   │   ├── local/
        │   │   │   │   ├── PgDao.kt              # Flow queries & atomic replaceAllData
        │   │   │   │   ├── PgDatabase.kt         # Room v7 singleton (exportSchema = true)
        │   │   │   │   └── PgMigrations.kt       # Explicit non-destructive v1–v6 → v7 migrations
        │   │   │   ├── model/
        │   │   │   │   └── PgEntities.kt         # 7 entities, enums, UI read models
        │   │   │   ├── repository/
        │   │   │   │   └── PgRepository.kt       # Business logic & sample data seeder
        │   │   │   └── security/
        │   │   │       └── OwnerPinHasher.kt     # Salted PBKDF2-HMAC-SHA256 PIN hashing
        │   │   └── ui/
        │   │       ├── NestPgApp.kt              # Role switch + OwnerPortalShell
        │   │       ├── CustomerPortalShell.kt    # Resident 4-tab shell & dialogs
        │   │       ├── components/
        │   │       │   ├── EditorialComponents.kt # Nav pill, sparkline, folder tray, KPIs
        │   │       │   ├── PgComponents.kt        # Shared cards, chips, badges, loading UI
        │   │       │   ├── PgDetailSheets.kt      # Room & Tenant modal bottom sheets
        │   │       │   ├── PgDialogs.kt           # Room, Tenant, Issue & Payment dialogs
        │   │       │   └── PgTrustDialogs.kt      # Pay QR, Reject, Move-Out, Restore dialogs
        │   │       ├── screens/
        │   │       │   ├── LoginScreen.kt
        │   │       │   ├── OverviewScreen.kt
        │   │       │   ├── RoomsScreen.kt
        │   │       │   ├── TenantsScreen.kt
        │   │       │   ├── RentScreen.kt
        │   │       │   ├── IssuesScreen.kt
        │   │       │   ├── OwnerProfileSettingsScreen.kt
        │   │       │   ├── CustomerScreens.kt    # Stay, Rent & Complaints tabs
        │   │       │   └── CustomerProfileScreen.kt
        │   │       ├── theme/
        │   │       │   ├── Color.kt              # Light/Dark, Editorial & Status hex tokens
        │   │       │   ├── Theme.kt              # NestPgTheme & NestPgShapes
        │   │       │   └── Type.kt               # Plus Jakarta Sans + DM Mono scale
        │   │       ├── util/
        │   │       │   ├── BillingMonthUtil.kt   # Month keys, overdue & late-fee math
        │   │       │   ├── ShareQrPosterUtil.kt  # Renders & shares QR poster via FileProvider
        │   │       │   ├── ShareReceiptUtil.kt   # Formats & shares rent receipts
        │   │       │   └── UpiQrUtil.kt          # ZXing UPI & resident QR bitmaps
        │   │       └── viewmodel/
        │   │           └── PgViewModel.kt        # PgUiState, filters, actions, snackbars
        │   └── res/
        │       ├── font/                         # plus_jakarta_sans.ttf, dm_mono.ttf
        │       ├── drawable/                     # Hero image, launcher artwork & vectors
        │       ├── mipmap-*/                     # Adaptive launcher icons
        │       ├── values/                       # strings.xml, colors.xml, themes.xml
        │       └── xml/                          # backup_rules, data_extraction_rules, file_paths
        └── test/java/com/example/
            ├── ExampleUnitTest.kt
            └── ExampleRobolectricTest.kt         # Context test checking app_name == "NestPG"
```

---

## Demo Credentials & Sample Data Guide

Sample data can be loaded anytime by the Owner from the Overview empty state or reset via **Owner Profile & Settings → Reset Demo Data**. In **debug builds only** (`BuildConfig.DEBUG`), tapping **Try Demo Customer** launches a completely isolated **in-memory** Room database so demo browsing and edits never read or modify real data.

### Quick Sign-In

- **Owner Portal PIN:** There is **no default PIN**. On first launch, NestPG requires the owner to create and confirm a 4-digit PIN, stored as a salted PBKDF2-HMAC-SHA256 hash (`OwnerPinHasher`). Changing the PIN in Owner Profile & Settings persists even across Reset Demo Data; theme mode is also preserved.
- **Demo Customer (debug builds only):** Hidden in release builds. In debug builds, tapping **Try Demo Customer** seeds an ephemeral in-memory sandbox database and signs in as **Arjun Nair** with a `DEMO SANDBOX` banner. Real data in `nestpg_database.db` is never read or changed.
- **Specific Resident Sign-In:** Enter any seeded resident's phone number below (matching compares digits and accepts full international format or the last 10 digits).

### Seeded Property & Rooms

- **Property:** `Veranda Living PG` · `14th Cross, Indiranagar, Bengaluru`
- **Manager:** `Raghav Menon` (`+91 98450 22190`) · **UPI ID:** `verandaliving@okaxis`
- **Billing Rules:** Rent due day **`5`** · Late fees **enabled** (`PER_DAY`, **₹50/day** after **3** grace days)
- **Capacity:** **4 rooms · 8 beds total · 6 occupied · 2 vacant**

| Room | Floor | Sharing | Beds | Rent / Bed | Deposit | AC | Notes |
| :--- | :---: | :--- | :---: | :---: | :---: | :---: | :--- |
| `101` | 1 | 2-Sharing | 2 (2 occupied) | ₹11,500 | ₹20,000 | Yes | East-facing balcony room |
| `102` | 1 | 3-Sharing | 3 (2 occupied, 1 vacant) | ₹8,500 | ₹15,000 | No | Corner room with study desks |
| `201` | 2 | Single | 1 (1 occupied) | ₹16,500 | ₹30,000 | Yes | Private studio with wardrobe |
| `202` | 2 | 2-Sharing | 2 (1 occupied, 1 vacant) | ₹11,000 | ₹20,000 | Yes | Near terrace lounge |

### Seeded Residents & Showcase States

| Resident | Room · Bed | Phone (Sign-In) | ID Proof | Rent / Deposit | Seeded State Highlights |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Arjun Nair** | Room 101 · Bed A | `+91 98801 44512` | Aadhaar (`XXXX-4821`) | ₹11,500 / ₹20,000 | Default Demo Customer; prev month `PAID` (₹12,150), current month `PENDING` (₹12,220 incl. ₹720 elec) |
| **Karthik Rao** | Room 101 · Bed B | `+91 97402 88319` | PAN (`ABCPR1924K`) | ₹11,500 / ₹20,000 | Current month `VERIFYING` (₹12,220, UPI ref **`UTR4192840192`**) for testing Owner Approve/Reject |
| **Meera Deshmukh** | Room 102 · Bed A | `+91 96112 73004` | Aadhaar (`XXXX-9104`) | ₹8,500 / ₹15,000 | Current month `PAID` (IMPS); raised the **Urgent** bathroom geyser issue |
| **Sneha Kulkarni** | Room 102 · Bed B | `+91 99004 51288` | College/Work ID (`BMS-2026-118`) | ₹8,500 / ₹15,000 | Guaranteed **overdue previous-month bill** (₹8,900 incl. ₹400 elec) + current month `PENDING` (₹8,500) |
| **Rohan Malhotra** | Room 201 · Bed A | `+91 98114 90233` | Passport (`Z4918204`) | ₹16,500 / ₹30,000 | Current month `PAID` (₹17,450 incl. ₹950 elec); **approved 30-day move-out notice** (`+22` days, ₹30,000 deposit) |
| **Divya Krishnan** | Room 202 · Bed A | `+91 94440 67218` | Aadhaar (`XXXX-3319`) | ₹11,000 / ₹20,000 | Current month `PENDING` (₹11,500 incl. ₹500 elec) |

### Seeded Maintenance Issues

| Room | Title | Category | Priority | Status | Raised By |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Room 102 | Bathroom geyser not heating | AC / Appliance | `URGENT` | `OPEN` | Meera Deshmukh |
| Room 101 | AC remote display dim & filter cleaning | AC / Appliance | `MEDIUM` | `IN_PROGRESS` | Arjun Nair |
| Room 101 | Balcony door latch oiled & tightened | Other | `LOW` | `RESOLVED` | Arjun Nair |

---

## Setup, Build & Testing

### Prerequisites

- **Android Studio** (compatible with AGP `9.1.1`)
- **JDK 11+** (project compiles with `JavaVersion.VERSION_11`)
- **Android SDK 36** (with build tools matching AGP `9.1.1`)

### Build Commands

Run commands from the repository root using the Gradle wrapper:

```bash
# Assemble debug APK
./gradlew :app:assembleDebug

# Assemble release APK (requires release signing env vars)
./gradlew :app:assembleRelease

# Build Android App Bundle (AAB) for Play distribution
./gradlew :app:bundleRelease
```

### Running Tests

```bash
# Run all local JVM unit & Robolectric tests
./gradlew :app:testDebugUnitTest
```

`ExampleRobolectricTest` uses `@Config(sdk = [36])` with `isIncludeAndroidResources = true` and verifies Android context resources (`R.string.app_name == "NestPG"`).

### Signing & Environment Configuration

- **Debug builds** use the `debugConfig` signing configuration (`debug.keystore`, alias `androiddebugkey`).
- **Release builds** read keystore settings from environment variables:
  - `KEYSTORE_PATH` (defaults to `${rootDir}/my-upload-key.jks`)
  - `STORE_PASSWORD`
  - `KEY_PASSWORD`
  - Key alias is `upload`.
- **Secrets / future API keys:** The Secrets Gradle Plugin is wired to `.env` and `.env.example`. Do **not** commit real secrets or store API keys in `local.properties`.

### Permissions & Privacy Posture

- `AndroidManifest.xml` declares **zero dangerous runtime permissions** (no `CAMERA`, `INTERNET`, `READ_MEDIA_*`, or storage permissions).
- `android:allowBackup="true"` is configured with `@xml/backup_rules` and `@xml/data_extraction_rules`.
- Sharing QR posters uses `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`) restricted to `<cache-path name="qr_posters" path="qr_posters/" />`.

---

## Offline Backup JSON Format

Export and restore are handled via Android's Storage Access Framework (`CreateDocument` / `OpenDocument`) and `PgBackupManager` (`app/src/main/java/com/example/data/backup/PgBackupManager.kt`). Default export filename format is `nestpg_backup_yyyyMMdd_HHmm.json`.

### Sample Payload Schema

```json
{
  "app": "NestPG",
  "schemaVersion": 2,
  "exportedAtMillis": 1797960000000,
  "profile": {
    "propertyName": "Veranda Living PG",
    "address": "14th Cross, Indiranagar, Bengaluru",
    "managerName": "Raghav Menon",
    "managerPhone": "+91 98450 22190",
    "currencySymbol": "₹",
    "rentDueDay": 5,
    "ownerPin": "pbkdf2_sha256$100000$<saltHex>$<hashHex>",
    "upiId": "verandaliving@okaxis",
    "lateFeeEnabled": true,
    "lateFeeGraceDays": 3,
    "lateFeeType": "PER_DAY",
    "lateFeeAmount": 50,
    "themeMode": "SYSTEM"
  },
  "rooms": [
    {
      "id": 1,
      "roomNumber": "101",
      "floor": 1,
      "totalBeds": 2,
      "rentPerBed": 11500,
      "securityDeposit": 20000,
      "hasAc": true,
      "hasAttachedBath": true,
      "notes": "East-facing balcony room",
      "createdAt": 1797960000000
    }
  ],
  "tenants": [
    {
      "id": 1,
      "roomId": 1,
      "bedLabel": "Bed A",
      "fullName": "Arjun Nair",
      "phone": "+91 98801 44512",
      "emergencyContact": "+91 94471 11092",
      "idProofType": "Aadhaar",
      "idProofNumber": "XXXX-4821",
      "monthlyRent": 11500,
      "securityDeposit": 20000,
      "checkInDateMillis": 1787592000000,
      "checkOutDateMillis": null,
      "isActive": true,
      "notes": "Software engineer, prefers morning tiffin"
    }
  ],
  "rentRecords": [
    {
      "id": 1,
      "tenantId": 1,
      "roomId": 1,
      "billingMonth": "2026-12",
      "baseRent": 11500,
      "electricityCharge": 720,
      "extraAdjustment": 0,
      "lateFeeApplied": 0,
      "amountDue": 12220,
      "amountPaid": 0,
      "status": "PENDING",
      "paymentMode": "",
      "paidDateMillis": null,
      "note": "",
      "submittedAmount": 0,
      "submittedMode": "",
      "submittedRef": "",
      "submittedAtMillis": null
    }
  ],
  "moveOutNotices": [
    {
      "id": 1,
      "tenantId": 5,
      "roomId": 3,
      "tenantName": "Rohan Malhotra",
      "roomNumberLabel": "Room 201 · Bed A",
      "noticeDateMillis": 1797268800000,
      "plannedVacateDateMillis": 1799860800000,
      "reason": "Relocating to Pune office",
      "status": "APPROVED",
      "depositHeld": 30000,
      "pendingRentDeducted": 0,
      "otherDeductions": 0,
      "deductionNote": "",
      "netRefundAmount": 30000,
      "settledAtMillis": null
    }
  ],
  "issues": [
    {
      "id": 1,
      "roomId": 2,
      "roomNumberLabel": "Room 102",
      "title": "Bathroom geyser not heating",
      "category": "AC / Appliance",
      "priority": "URGENT",
      "status": "OPEN",
      "description": "Indicator turns on but water remains cold since morning.",
      "raisedByTenantId": 3,
      "raisedByName": "Meera Deshmukh",
      "createdAtMillis": 1797873600000,
      "resolvedAtMillis": null
    }
  ]
}
```

### Restore Behavior & Security Notes

- **Validation:** `PgBackupManager.parse()` verifies `app == "NestPG"` and `1 <= schemaVersion <= 2` (legacy v1 backups without a `payments` array synthesize rows from `rentRecords` where `amountPaid > 0`), clamps numeric fields (`rentDueDay` to `1..28`, `lateFeeGraceDays` to `0..30`, `totalBeds >= 1`, amounts `>= 0`), and normalizes `currencySymbol` to `"₹"`.
- **Atomic replacement:** Confirming restore executes `dao.replaceAllData(...)` inside a single Room `@Transaction`, replacing all rooms, tenants, rent records, move-out notices, issues, and the PG profile together.

> [!NOTE]
> **PIN & backup protection:** `ownerPin` is stored as a salted PBKDF2-HMAC-SHA256 hash (never plaintext) in both Room (`pg_profile`) and exported backup JSON files. Legacy 4-digit plaintext PINs found in older backups or databases are automatically hashed on import/login. For stronger protection against offline brute-forcing of a 4-digit PIN, consider passphrase-based AES-GCM backup encryption in future releases.

---

## Future Cloud Roadmap

NestPG ships with optional Firebase, Credential Manager, and networking libraries pre-registered (commented out) in `gradle/libs.versions.toml` and `app/build.gradle.kts` to enable a clean path from local-only to multi-device sync:

1. **Authentication & Access Control:** Enable Firebase Auth + Jetpack Credential Manager (`firebase-auth`, `androidx-credentials`, `credentials-play-services-auth`, `googleid`) for Google Sign-In and multi-property ownership.
2. **Cloud Sync & Per-Property Security Rules:** Sync `PgRepository` against Cloud Firestore (`firebase-firestore`) with strict Owner/Resident document rules so residents can sign in from their own phones rather than sharing one local database.
3. **Schema Evolution Discipline:** For every future Room version bump (`v8+`), commit the exported JSON snapshot under `app/schemas/` and add a matching explicit `Migration` + Robolectric migration test.
4. **Encrypted Backups:** Add optional passphrase-based AES-GCM encryption for exported JSON backups and consider longer passcodes or biometric unlock on supported devices.
5. **Attachments & Notifications:** Support payment screenshot/receipt attachments and complaint photos (using zero-permission Android Photo Picker) plus automated due-date and payment-verification reminders.
6. **Optional Release Hardening:** Configure ProGuard/R8 shrinking (`isMinifyEnabled = true`) once cloud SDK rules are in place, and expand Robolectric/unit test coverage across `BillingMonthUtil`, `PgBackupManager`, and `PgRepository`.

---

## License

License: **To Be Determined (TBD)** — repository maintainers should add a `LICENSE` file and update this section before public distribution.
