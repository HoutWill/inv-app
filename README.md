# Inventory & POS App

Local-first **Inventory Management + Point of Sale (POS)** Android app with dual **Middleman (Owner)** and **Supplier** portals, paired with a lightweight **FastAPI + SQLite** backend in [`backend/`](backend/).

---

## Features

### 1. Core Inventory & Stock Management
- **SKU & Barcode Management**: CameraX + ML Kit barcode scanning, real **ZXing** `EAN-13` / `CODE 128` / `QR CODE` generation, one-tap **Generate** (valid internal EAN-13), duplicate-SKU checks, **Share Label** PNG export, and full-resolution **Camera / Gallery** product photos.
- **Real-Time Stock Tracking**: Stock In / Stock Out / adjustments, immutable `stock_transactions` ledger, low-stock alerts, and live notification badges.
- **Categories & Brands**: Hierarchical `category`, `subcategory`, and `brand` organization with quick filtering.

### 2. Middleman ↔ Supplier Workflow
- **Partner Connections**: Connect Middleman (`MID-XXXX`) and Supplier (`SUP-XXXX`) accounts with Accept / Decline / Disconnect.
- **Purchase Order Lifecycle**:
  1. **Middleman** requests a PO (`PENDING`).
  2. **Supplier** taps **Accept** (`CONFIRMED`) or **Reject** (`REJECTED`).
  3. **Supplier** taps **Dispatch** with carrier, tracking #, ETA, and weight (`DELIVERED` / *Transit*).
  4. **Middleman** taps **Receive** (`RECEIVED`) — atomically increments stock, recalculates weighted average cost, logs `PO_RECEIVED`, and settles COD.
- **Supplier Portal**: Minimal Purple Material 3 design with Home (`TOTAL ORDER VALUE` hero card), Items, Report (issues with proof photos), Middlemen directory, Tracking timeline, Analytics, and Notifications.

### 3. Point of Sale (POS) & Post-Sale
- **Fast Register**: Category filters, barcode scanning, cart dock, and hold/resume **Parked Carts**.
- **Tax & Discount Engine**: Single `DISCOUNT` card with **`Whole Bill` | `Per Item`** toggle (`%` or flat `$`), plus optional 10% VAT.
- **Simple Payments**: Cash (with change calculation), Card, **upload-your-own QR / KHQR** in Settings (no API verification needed), Alipay, WeChat, Pay Later / Unpaid Tabs, COD, and Split payments.
- **Receipts & Returns**: Invoice IDs, native **Print / Save PDF** (`PrintManager`), **Share** via Android Sharesheet, and partial/full **Returns & Refunds** with restock option and photo proof.

---

## Tech Stack

- **Android**: Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room **v15** (local SQLite), DataStore Preferences, Coil, CameraX + ML Kit Barcode Scanning, ZXing Core `3.5.3`.
- **Backend (`backend/`)**: Python 3.13, FastAPI, SQLAlchemy 2, SQLite (default `inventory.db`, auto-created on startup — PostgreSQL-ready via `DATABASE_URL`), PBKDF2-SHA256 + JWT.

---

## Project Structure

```text
Inventoryapp/
├── app/                     # Android app (Middleman + Supplier + POS)
│   └── src/main/java/com/example/inventoryapp/
│       ├── core/            # navigation/, theme/, components/, util/
│       ├── data/            # Room v15 entities/DAOs, prefs, repositories, LocalBackendClient
│       └── feature/         # auth/, dashboard/, inventory/, orders/, partner/, pos/, scanner/, supplier/
├── backend/                 # Optional local FastAPI + SQLite backend
│   ├── app/                 # main.py, core/, models/, schemas/, routers/
│   ├── requirements.txt
│   └── .env
├── ARCHITECTURE.md          # Folder structure, MVVM data flow, Room ↔ backend diagram
├── PROJECT.md               # Agent handoff & detailed changelog
└── README.md
```

---

## Quick Start

### 1. Run the Android App
- Open this folder in **Android Studio** (JDK 17, `compileSdk 37`, `minSdk 24`).
- Click **Run** on an emulator or connected phone.
- Or build via PowerShell:
  ```powershell
  .\gradlew.bat :app:assembleDebug
  .\gradlew.bat :app:testDebugUnitTest
  ```
- The app starts with an **empty database** (no demo seed data). Sign up as a Middleman (`OWNER`) or Supplier (`SUPPLIER`) to start using it.

### 2. Run the Local Backend (Optional Sync)
Open the **Terminal** tab inside Android Studio (no second IDE window needed):

**First time only:**
```powershell
cd backend
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

**Every time after that:**
```powershell
backend\.venv\Scripts\uvicorn.exe app.main:app --app-dir backend --reload --host 0.0.0.0 --port 8000
```

Then open:
- **API Docs (Swagger):** `http://localhost:8000/docs`
- **Health Check:** `http://localhost:8000/health`

`inventory.db` is created automatically on first run — no database install needed.

### 3. Connect Android App to Local Backend
In the app, go to **Settings → Local Backend (SQLite)**:
- **Android Emulator:** keep `http://10.0.2.2:8000`
- **Physical Phone (same Wi-Fi):** run `ipconfig` on your PC and enter `http://<YOUR_PC_IP>:8000` (allow port `8000` in Windows Firewall)
- Tap **Test** → **Sync Now** to push local data (all 10 tables in FK order: suppliers, user, partner connections, products, purchase orders & items, stock transactions, supplier issues, sales orders, parked carts) to `inventory.db`.

The app stays **fully usable offline** if the backend is stopped.

---

## Payment QR Setup (POS)
1. Go to **Settings → Payment QR → Upload**.
2. Pick your bank / KHQR image from the gallery (saved locally as sharp PNG) and optionally set your shop **Display Name**.
3. At POS checkout, selecting **KHQR / QR** shows your QR and total amount with a single **Confirm Paid** button.

---

## Documentation
- Architecture & MVVM diagram: [`ARCHITECTURE.md`](ARCHITECTURE.md)
- Backend details & PostgreSQL switch guide: [`backend/README.md`](backend/README.md)
- Project status, Room schema, & changelog: [`PROJECT.md`](PROJECT.md)
