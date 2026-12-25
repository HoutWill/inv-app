# Architecture Overview

Inventory & POS is a **local-first Android application** (Kotlin + Jetpack Compose + Material 3 + Room v15) organized into **feature-based packages** with clean **MVVM** ViewModels, paired with an optional **FastAPI + SQLite** sync backend in [`backend/`](backend/).

---

## Folder Structure

```text
Inventoryapp/
├── app/src/main/java/com/example/inventoryapp/
│   ├── InventoryApplication.kt      # Memory-capped Coil ImageLoader (low-RAM safe)
│   ├── MainActivity.kt              # Entry point, start destination resolution, DI wiring
│   ├── core/                        # Shared UI infrastructure & utilities
│   │   ├── components/              # PortalComponents, CatalogItemsScreenComponent,
│   │   │                            #   SharedProductFormSheet, ProofPhotoGallery,
│   │   │                            #   SegmentedFilter, StatusBadge
│   │   ├── navigation/              # AppNavHost (intro -> login/signup -> home / supplier_orders)
│   │   ├── theme/                   # Color, Theme (dynamic system bars), Type, ModalBottomSheetGuards
│   │   └── util/                    # BarcodeGenerator, CurrencyHelper, PasswordHasher,
│   │                                #   ProductImageHelper, StockNotificationHelper
│   ├── data/                        # Persistence, prefs, remote clients, repositories
│   │   ├── local/
│   │   │   ├── AppDatabase.kt       # Room v15 singleton (migrations 6->15, no demo seed)
│   │   │   ├── dao/                 # Room DAOs
│   │   │   └── entity/              # 10 Room entities + enums
│   │   ├── prefs/                   # SessionStore (DataStore Preferences)
│   │   ├── remote/                  # BarcodeLookupService, LocalBackendClient (zero-dep HTTP)
│   │   └── repository/              # Auth, Inventory, Order, Supplier, PartnerConnection, SupplierIssue
│   └── feature/                     # Feature-sliced screens & MVVM ViewModels
│       ├── auth/                    # Splash, Onboarding, Login, SignUp, Reset, Terms, AuthViewModel
│       ├── dashboard/               # InventoryDashboardScreen, Top/Bottom/Drawer, settings sheets,
│       │                            #   InventoryViewModel (legacy coordinator/facade)
│       ├── inventory/               # InventoryCatalogViewModel (+ Factory/UiState), product/stock sheets,
│       │                            #   InventorySummaryScreen, StatisticsScreen
│       ├── orders/                  # OrdersViewModel (+ Factory/UiState), MiddlemanTracking,
│       │                            #   MovementList/Detail, StockInDetail, OrderTrackingComponents
│       ├── partner/                 # PartnerViewModel (+ Factory/UiState), Connect & Requests sheets
│       ├── pos/                     # PosViewModel (+ Factory/UiState), Register, Checkout, Hold,
│       │                            #   OrdersManagement, Refund/Receipt, UnpaidTabs
│       ├── scanner/                 # BarcodeScannerView (CameraX + ML Kit)
│       └── supplier/                # SupplierViewModel (+ Factory/UiState), Supplier* portal screens,
│                                    #   SuppliersRestockSection, issue/PO/dispatch sheets
├── backend/                         # Optional local FastAPI + SQLAlchemy + SQLite backend
│   ├── app/
│   │   ├── main.py                  # FastAPI lifespan (create_all), CORS, optional CRUD JWT guard
│   │   ├── core/                    # config.py (debug=False default, pinned backend/inventory.db),
│   │   │                            #   database.py (PRAGMA foreign_keys=ON), security.py (PBKDF2 + JWT)
│   │   ├── models/models.py         # SQLAlchemy 2 ORM models mirroring Room v15
│   │   ├── schemas/schemas.py       # Pydantic v2 schemas (Field(ge=0), strict UserUpdate)
│   │   └── routers/                 # auth (+ /me), users, suppliers, products, purchase_orders
│   │                                #   (atomic confirm/reject/dispatch/receive/cancel),
│   │                                #   purchase_order_items (auto PO total recalc),
│   │                                #   stock_transactions, partner_connections, sales_orders,
│   │                                #   parked_carts, supplier_issues (IntegrityError -> HTTP 409)
│   └── requirements.txt
├── ARCHITECTURE.md                  # This file
├── PROJECT.md                       # Source of truth for scope, schema, WIP, and changelog
└── README.md                        # Setup and quick-start guide
```

---

## MVVM Data Flow

```mermaid
flowchart TD
    UI["Compose Feature Screens\n(feature/*/Screen & BottomSheets)"]
    VM["Feature ViewModels\n(InventoryCatalogVM, OrdersVM, PosVM,\nPartnerVM, SupplierVM, AuthVM,\nlegacy InventoryVM facade)"]
    State["Immutable *UiState\n(StateFlow / derivedStateOf)"]
    Repo["Repositories\n(Inventory, Order, Supplier,\nPartnerConnection, SupplierIssue, Auth)"]
    DB["Room v15 SQLite\n(AppDatabase singleton + DAOs)"]
    Prefs["SessionStore (DataStore)\n& SharedPrefs (Payment QR / URL)"]
    Sync["LocalBackendClient\n(zero-dep HttpURLConnection)"]
    API["FastAPI Backend\n(/api/v1/*, PBKDF2 + JWT)"]
    SQL["backend/inventory.db\n(SQLite / Postgres-ready)"]

    UI -->|"User actions"| VM
    VM -->|"Exposes"| State
    State -->|"Collected via collectAsState"| UI
    VM -->|"Calls"| Repo
    VM -->|"Reads/writes"| Prefs
    Repo -->|"Transactions / Flows"| DB
    UI -.->|"Manual 'Sync Now' (optional)"| Sync
    Sync -->|"FK-ordered PATCH / POST on 404\n+ Bearer JWT"| API
    API -->|"SQLAlchemy 2"| SQL
```

### MVVM Conventions
- All 5 focused feature ViewModels (`InventoryCatalogViewModel`, `OrdersViewModel`, `PosViewModel`, `PartnerViewModel`, `SupplierViewModel`) are **actively wired in production** via `core/navigation/AppNavHost.kt` (`*ViewModelFactory(application)` backed by singleton `AppDatabase.getDatabase(application)`):
  - `Routes.HOME` (`InventoryDashboardScreen`) receives `inventoryCatalogViewModel`, `ordersViewModel`, `posViewModel`, and `partnerViewModel`.
  - `Routes.SUPPLIER_ORDERS` (`SupplierOrdersScreen`) receives `supplierViewModel` (with `ordersViewModel`/`inventoryCatalogViewModel` backing frame-0 fallbacks and PO edit/delete callbacks).
- Each ViewModel exposes an immutable `*UiState` snapshot via `StateFlow` and accepts repositories / DAO interfaces directly so it remains **JVM-unit-testable** without Android instrumentation.
- `InventoryViewModel` remains as a lightweight fallback/shared coordinator (handling `supplierIssues`, `reportSupplierIssue`, `updateUserProfile`, `clearAllData`, and legacy `setPaywayConfig`) with zero breaking changes.

---

## Local-First Room ↔ FastAPI Relationship

- **Source of truth on device:** Room v15 (`inventory_database`). The app runs 100% offline with zero demo seed data.
- **Optional one-way push sync:** Settings → **Local Backend (SQLite)** invokes `LocalBackendClient.pushLocalData(...)`, pushing all 10 tables in strict FK order:
  1. `suppliers`
  2. `users` (no placeholder `"local-sync"` hash)
  3. `partner_connections`
  4. `products` (incl. `image_uri` & `expiration_date`)
  5. `purchase_orders` (incl. lifecycle timestamps)
  6. `purchase_order_items`
  7. `stock_transactions`
  8. `supplier_issues`
  9. `sales_orders`
  10. `parked_carts`
- **Idempotent upsert:** `PATCH` first; `POST` only on `404`. Attaches `Authorization: Bearer <token>` when saved and reports exact `syncedCount` / `failedCount` / `skippedCount`.
- **Auth parity:** Backend `verify_password()` strictly enforces PBKDF2-SHA256 (accepting both `pbkdf2$` and Android's `pbkdf2_sha256$` format) with no plaintext fallback. CRUD routes stay open in local dev (`REQUIRE_AUTH=false` by default) and enforce Bearer JWT immediately when `REQUIRE_AUTH=true`.
- **Concurrency safety:** Purchase order lifecycle endpoints (`/confirm`, `/reject`, `/dispatch`, `/receive`, `/cancel`) use atomic conditional SQL `UPDATE` statements to prevent double-receive races, and `/receive` performs weighted average cost recalculation, SKU fallback, and auto-creation matching `OrderRepository.receiveOrder`.
