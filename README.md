<p align="center">
  <img src="docs/assets/voyage-icon.svg" alt="Voyage Logo" width="88" height="88" />
</p>

<h1 align="center">Voyage — AI Travel Itinerary &amp; Expense Organizer</h1>

<p align="center">
  An offline-first Kotlin &amp; Jetpack Compose Android application that turns boarding passes, transit tickets, hotel confirmations, and foreign receipts into chronological travel timelines and claim-ready expense reports.
</p>

<p align="center">
  <a href="docs/index.html"><strong>View GitHub Pages Showcase (<code>/docs</code>)</strong></a>
  &nbsp;&bull;&nbsp;
  <a href="#screenshots"><strong>Screenshots</strong></a>
  &nbsp;&bull;&nbsp;
  <a href="#github-pages-publishing"><strong>Publish to GitHub Pages</strong></a>
  &nbsp;&bull;&nbsp;
  <a href="#build--testing"><strong>Build &amp; Testing</strong></a>
</p>

---

## Features

- **Multi-Modal Travel Timeline**: Organizes **Flights**, **Trains**, **Buses**, **Taxis**, **Hotels**, and custom **Plans** chronologically using the actual departure/arrival and check-in/check-out dates parsed from documents.
- **Hotel Check-in / Check-out &amp; History Workflow**: Displays hotel check-in and check-out schedules clearly, and lets you mark completed journeys or checked-out stays to move them from **Upcoming** into **History**.
- **AI Document &amp; Receipt Scanner**: Powered by Gemini via **Firebase AI Logic** and **Firebase App Check**. Scan photos, PDFs, or pasted confirmation emails—with a toggle to keep uploaded tickets/confirmations stored locally for offline reference.
- **Smart Expense Receipt Capture**: Uploading or photographing a receipt inside **Log Expense** automatically extracts the **Provider**, **Total Amount**, **Currency**, and a **Recommended Description / Reason** (without noisy itemized clutter).
- **Automatic Local Currency Conversion**: Converts foreign receipts across 50+ currencies into your chosen local currency (defaulting to device locale), showing both original amounts and converted totals.
- **Personal &amp; Business Trips + Claim Summaries**:
  - Edit trips anytime and switch between **Personal** and **Business** trip types.
  - Record a **Company Assigned Code / Reference** on Business trips.
  - Enforce mandatory receipt attachments for business-related expenses on Business trips.
  - Generate, copy, or export/share itemized **Expense &amp; Claim Summaries** bundled with attached receipts.
- **Complete Trip Archiving**: Archive finished trips while preserving all itineraries, hotel stays, expenses, receipts, and reference documents for offline inspection, archive bundle export, or restoration.

---

## Screenshots

| Upcoming Timeline &amp; Stays | Expenses &amp; Local Currency | AI Document &amp; Receipt Scanner | Business Claim Summary |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01_timeline_upcoming.png" alt="Upcoming Timeline" width="210"/> | <img src="docs/screenshots/02_expenses_dashboard.png" alt="Expenses Dashboard" width="210"/> | <img src="docs/screenshots/03_ai_scanner.png" alt="AI Scanner" width="210"/> | <img src="docs/screenshots/04_claim_summary.png" alt="Business Claim Summary" width="210"/> |

---

## Tech Stack

- **Language &amp; UI**: Kotlin, Jetpack Compose, Material Design 3, Edge-to-Edge, Adaptive Window Size layout (`BoxWithConstraints` + `NavigationBar` / `NavigationRail`)
- **AI Engine**: Firebase AI Logic (`com.google.firebase:firebase-ai`) + Firebase App Check (Play Integrity in release, Debug provider in debug builds)
- **Persistence**: AndroidX Room (`AppDatabase` v5 with non-destructive migrations) + internal file storage (`FileProvider`)
- **Testing &amp; Visual Verification**: JUnit 4, Robolectric, and Roborazzi screenshot recording

---

## Project Structure

```text
.
├── app/
│   ├── src/main/java/com/example/
│   │   ├── api/            # GeminiManager & Firebase AI Logic schemas
│   │   ├── data/           # Room entities, DAO, Database migrations, Repository
│   │   ├── ui/             # Compose tabs, dialogs, ViewModel, Material 3 theme
│   │   └── util/           # CurrencyConverter, TravelDateUtils, ReceiptStorage
│   └── src/test/java/com/example/
│       ├── ExampleUnitTest.kt
│       ├── ExampleRobolectricTest.kt
│       └── VoyageScreenshotsTest.kt
├── docs/                   # Ready-to-publish GitHub Pages site
│   ├── .nojekyll
│   ├── index.html
│   ├── styles.css
│   ├── assets/voyage-icon.svg
│   └── screenshots/        # Generated directly from Compose UI via Roborazzi
└── README.md
```

---

## GitHub Pages Publishing

This repository includes a pre-built static showcase site inside `/docs` so you can publish GitHub Pages with zero build pipeline required:

1. Push the repository (including `README.md` and `docs/`) to GitHub.
2. In your GitHub repository, navigate to **Settings &rarr; Pages**.
3. Under **Build and deployment &rarr; Source**, select **Deploy from a branch**.
4. Choose **`main`** as the branch and **`/docs`** as the folder, then click **Save**.
5. After deployment completes (typically 30–60 seconds), your site will be live at:
   `https://<your-github-username>.github.io/<your-repository-name>/`

---

## Build &amp; Testing

### Prerequisites
- Android Studio / JDK 11+ &amp; Android SDK 36
- Firebase project configured with `app/google-services.json` and **Firebase AI Logic** + **App Check** enabled

### Useful Commands

```bash
# Build debug APK
gradle :app:assembleDebug

# Run local unit & Robolectric tests
gradle :app:testDebugUnitTest

# Re-record Compose UI screenshots into docs/screenshots/
gradle :app:recordRoborazziDebug --tests "com.example.VoyageScreenshotsTest"

# Build signed Android App Bundle for Google Play Store
gradle :app:bundleRelease
```

### Physical Phone Debug Note
When running a debug build directly on a physical Android device, open **Settings &rarr; Device App Check Debug Token** inside Voyage, tap **Copy**, and register the token under **Firebase Console &rarr; App Check &rarr; Apps &rarr; Manage debug tokens**.
