# Inventory & POS — Project Status (for AI agents)

> **Read this first.** This is the source of truth for what the app currently is and how to continue work safely.
> Update this file in the same change whenever you modify behavior, routes, schema, build setup, or known gaps.

- **Last updated:** 2026-12-25
- **Branch:** `pos-old-build`
- **App:** Inventory & POS (Android, local-first)
- **Package:** `com.example.inventoryapp`
- **Version:** `1.1.0` (`versionCode` 2) â€” `app/build.gradle.kts`
- **Status:** Active development / prototype-MVP. Core middleman + supplier flows exist locally; data is local-only Room storage (no production backend sync, no demo seed).

## Current WIP (uncommitted working tree)

The repo is **not clean**. These changes exist locally and should be treated as the current baseline when continuing work:

- Modified: `app/src/main/java/com/example/inventoryapp/ui/dashboard/AddProductDialog.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/dashboard/EditProfileBottomSheet.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/dashboard/InventoryDashboardScreen.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/dashboard/InventoryDrawer.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/dashboard/InventoryTopBar.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/dashboard/MiddlemanTrackingScreen.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/dashboard/ProductDetailsBottomSheet.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/dashboard/StockNotificationsDialog.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/partner/ConnectPartnerBottomSheet.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/partner/PartnerRequestsBottomSheet.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/supplier/ReportSupplierIssueBottomSheet.kt`
- Modified: `app/src/main/java/com/example/inventoryapp/ui/supplier/SuppliersManagementScreen.kt`
- Untracked: `app/src/main/java/com/example/inventoryapp/ui/dashboard/AvailableStockBottomSheet.kt`
- Untracked: `app/src/main/java/com/example/inventoryapp/ui/supplier/SubmittedReportsBottomSheet.kt`

**WIP intent (from diff):** dashboard/partner/supplier UI restyle + component refactors (new card tokens like `#1C1C1E`/`#38383A`, overview/stock-status filter simplification, product details/notifications/middleman tracking sheet rework, supplier report sheet updates) and two new bottom sheets (Available Stock, Submitted Reports). Verify behavior on device before building on top.

## What this app is

A role-based inventory + POS app for a middleman/owner workflow and a connected supplier portal.

- **Middleman / Owner (`UserRole.OWNER`)**: manages inventory, scans barcodes, runs POS checkout, tracks stock movement/orders, manages supplier connections, and views stats.
- **Supplier (`UserRole.SUPPLIER`)**: sees/manages purchase orders, catalog, shipments, middlemen, issue reports, and analytics.
- **Local-first:** Room database (no seeded demo data). Session is stored in DataStore.

## Tech stack

- Kotlin + Jetpack Compose (Material 3), single module `:app`
- Navigation: `androidx.navigation.compose` (`ui/navigation/AppNavHost.kt`)
- Persistence: Room v14 (`data/local/AppDatabase.kt`) + KSP; DataStore Preferences for session
- Images: Coil
- Camera/scanning: CameraX + ML Kit Barcode Scanning
- Architecture style: Compose UI + `ViewModel` + Repository + DAO (no DI framework; manual wiring in `MainActivity` / factories)
- Build: AGP/Kotlin/Compose plugin via version catalog (`gradle/libs.versions.toml`), JDK 17, minSdk 24, targetSdk 34, compileSdk 37

## Build / test commands (Windows)

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest   # requires a valid connected device/emulator
```

## Run / test device rules (mandatory)

- Test on **Medium Phone API** (`Medium_Phone_API_36.1`, preferring `emulator-5556`) or a connected **Xiaomi** device.
- Fallback (per user instruction 2026-12-25): if neither is connected, use whichever Android device/emulator is available (passing `-s <serial>` explicitly).
- See `AGENTS.md` / `GEMINI.md` (keep them identical).

## Navigation & entry flow

- `MainActivity.kt`: determines start destination from DataStore + DB user; provides `InventoryViewModel` and `AuthViewModel`.
- Routes (`AppNavHost.kt`): `intro` -> `login` / `sign_up` / `reset_password` -> `home` (OWNER) or `supplier_orders` (SUPPLIER).
- Demo role switch actions exist in nav (quick middleman <-> supplier login for seeded accounts).

## Feature map (where things live)

### Auth / session
- `ui/auth/*`: splash, onboarding, login, sign up, reset password, terms sheet, `AuthViewModel`.
- `data/repository/AuthRepository.kt`, `data/prefs/SessionStore.kt`, `util/PasswordHasher.kt` (PBKDF2).

### Middleman / Owner workspace (`home`)
- Main screen: `ui/dashboard/InventoryDashboardScreen.kt` (large; owns dashboard tabs/overlays/navigation state).
- ViewModel/state hub: `ui/dashboard/InventoryViewModel.kt` (inventory, POS, orders, partners, issues, settings).
- Top bar / drawer / bottom bar: `InventoryTopBar.kt`, `InventoryDrawer.kt`, `InventoryBottomBar.kt`.
- Inventory catalog: search, category/subcategory filters, sort, scan-to-find/add, product cards/rows; add/edit product (`AddProductDialog.kt`), product details (`ProductDetailsBottomSheet.kt`).
- Stock: adjust/movement flows, `StockInDetailBottomSheet.kt`, `StockHistoryBottomSheet.kt`, `StockTransactionHistoryDialog.kt`, `MovementListScreen.kt`, `MovementDetailScreen.kt`, `LowStockBottomSheet.kt`, `AvailableStockBottomSheet.kt` (WIP), `UpcomingItemsBottomSheet.kt`, `StockNotificationsDialog.kt`.
- POS: `PosRegisterScreen.kt`, checkout (`PosCheckoutBottomSheet.kt`), hold/park cart (`PosHoldCartBottomSheet.kt`), unpaid tabs (`PosUnpaidTabsBottomSheet.kt`), orders/refunds/receipts (`PosOrdersManagementBottomSheet.kt`, `PosRefundAndReceiptSheets.kt`), sales persisted as `SalesOrderEntity`.
- Suppliers/partners (middleman side): `SuppliersRestockSection.kt`, `SuppliersManagementScreen.kt`, `MiddlemanTrackingScreen.kt`, partner connect/requests (`ui/partner/*`).
- Stats/settings: `StatisticsScreen.kt`, `InventorySummaryScreen.kt`, `EditExchangeRateBottomSheet.kt`, `EditPayWaySettingsBottomSheet.kt`, `EditProfileBottomSheet.kt`.
- Scanner: `ui/scanner/BarcodeScannerView.kt`; lookup: `data/remote/BarcodeLookupService.kt`.

### Supplier portal (`supplier_orders`)
- Main: `ui/supplier/SupplierOrdersScreen.kt` + `Supplier*` screens/components (orders, catalog, shipments, middlemen, issues, analytics, settings, drawer/top/bottom bar, notifications).
- Order ops: confirm/reject/mark delivered/delete/update/create (`OrderRepository`), dispatch dialog, order detail/card/sheets.
- Issues: report issue sheet (`ReportSupplierIssueBottomSheet.kt`), issues screen, submitted reports sheet (`SubmittedReportsBottomSheet.kt`, WIP).
- Catalog: `SupplierCatalogTab.kt`, `SupplierCatalogItemDialog.kt`.

### Shared/domain utilities
- `util/CurrencyHelper.kt` (USD/KHR formatting + exchange), `util/StockNotificationHelper.kt`, `util/ProductImageHelper.kt`.
- `data/remote/payway/AbaPaywayService.kt` (ABA PayWay integration/scaffold).
- Theme: `ui/theme/Color.kt`, `Theme.kt`, `Type.kt`, `ModalBottomSheetGuards.kt`.

## Data model (Room)

**DB:** `inventory_database`, version **15**, `AppDatabase.kt` (migrations `6->15`, incl. `MIGRATION_14_15`; no demo/seed data; `fallbackToDestructiveMigration(true)` is enabled).

| Entity / table | Purpose (high level) |
|---|---|
| `ProductEntity` (`products`) | Catalog item: SKU/barcode, category/subcategory, pricing, qty, supplier link, reorder fields, image |
| `StockTransactionEntity` (`stock_transactions`) | Stock in/out/adjust history, optional order linkage/unit cost |
| `UserEntity` (`users`) | Local account (`OWNER`/`SUPPLIER`), hashed password, profile/contact/unique code |
| `SupplierEntity` (`suppliers`) | Supplier master record/contact info |
| `PurchaseOrderEntity` (`purchase_orders`) | Supplier PO/inbound order, status, totals, tracking, payment method/status, `middlemanId`, `supplierUserId`, `carrierName` (v15) |
| `PurchaseOrderItemEntity` (`purchase_order_items`) | PO line items |
| `PartnerConnectionEntity` (`partner_connections`) | Middleman-supplier connection requests/status |
| `SalesOrderEntity` (`sales_orders`) | POS sale/invoice, payment/discount/tax/refund/cancel state, line-item JSON |
| `ParkedCartEntity` (`parked_carts`) | Held POS carts |
| `SupplierIssueEntity` (`supplier_issues`) | Middleman-reported supplier/order issue + resolution state |

Key enums: `UserRole`, `PurchaseOrderStatus`, `SupplierPaymentMethod/Status`, `PosPaymentMethod/Status`, `ConnectionStatus`, `SupplierIssueStatus`, `IssueSeverity`.

## Architecture notes

- UI is Compose-first; screens collect `StateFlow` from ViewModels.
- `InventoryViewModel` is the main state owner for dashboard/POS/supplier-shared data; `AuthViewModel` owns auth/session actions.
- Repositories (`InventoryRepository`, `OrderRepository`, `SupplierRepository`, `PartnerConnectionRepository`, `SupplierIssueRepository`, `AuthRepository`) wrap DAOs / business operations.
- Room DAOs live in `data/local/dao`; entities in `data/local/entity`.
- No demo/bootstrap seed data. The database starts empty; users/suppliers/products/orders are created through real app flows. Keep IDs stable only where persisted data/contracts require it.
- Supplier↔middleman PO lifecycle (v15): middleman `OWNER` creates PO (`PENDING`, `middlemanId` set) → supplier `SUPPLIER` confirms (`CONFIRMED`) or rejects (`REJECTED`) → supplier dispatches (`DELIVERED`, writes `carrierName` without overwriting `picSender`) → middleman receives (`RECEIVED`, atomic stock increment + `PO_RECEIVED` ledger + automatic COD settlement). `OrderRepository.receiveOrder` only accepts `CONFIRMED`/`DELIVERED`. Supplier portal scopes orders via `getOrdersForSupplierUser` and issues via `observeIssuesForSupplier`; middleman dashboard shows all orders/issues and drives card actions strictly from persisted status (no optimistic local state). `InventoryViewModel.init` no longer clears data on launch.

## UI / product conventions

- **Modal standard (mandatory):** use Material 3 swipe-up `ModalBottomSheet` for forms/editors/workflows; do **not** use centered `AlertDialog`/centered dialog cards for these flows. Use `rememberModalBottomSheetState(skipPartiallyExpanded = true)`, drag handle, rounded top corners, `navigationBarsPadding().imePadding()`, app theme styling.
- **Theme:** Purple `App*` tokens in `ui/theme/Color.kt` (e.g. primary `#7871F8` / `AppPrimary`, secondary violet `#7C3AED`, dark surfaces `AppDark*`, light surfaces white/`#F8FAFC`). Blue accent hexes were migrated to purple.
- Keep changes consistent with existing screen patterns and role-based navigation.

## Known gaps / tech debt (be aware)

- `InventoryDashboardScreen.kt` and `InventoryViewModel.kt` are very large (high merge/conflict risk); prefer focused changes.
- `data/InventoryItem.kt` appears legacy/unused alongside Room `ProductEntity` â€” confirm before removing.
- Local-only app: no real remote backend sync. No seeded demo accounts/data; create accounts via normal sign-up/login flows.
- `fallbackToDestructiveMigration(true)` is enabled; schema/migration changes can wipe local data on upgrade paths during dev.
- There are generated/build artifacts in the workspace (`build/`, `.gradle/`, etc.) and legacy report files (`Inventory_POS_Audit_Report.html`, `*.pdf`) â€” not source of truth.
- Some files contain Windows CRLF / occasional mojibake in old strings; preserve file behavior and avoid noisy formatting churn.

## Update checklist (required for future agents)

When you make a change, do all of the following in the same task:

1. Update this `PROJECT.md` section(s) affected (features, architecture, data model, commands, gaps).
2. Add a changelog entry below (newest first): `- YYYY-MM-DD â€” what changed (key files). DB: <none or migration/version>.`
3. If DB schema changed: bump Room version, add migration, register it in `AppDatabase`, update seed/DAOs/entities/docs.
4. If navigation/routes/screens changed: update the feature map and route notes.
5. If project rules changed: update `AGENTS.md` and keep `GEMINI.md` identical.
6. Refresh **Last updated** at the top.

## Changelog

- 2026-12-25 — Cleanup & commit prep: pinned `backend/app/core/config.py` SQLite default path to `backend/inventory.db` (and removed hardcoded relative `DATABASE_URL` from `backend/.env`), removed stray root `inventory.db`, deleted unused `SupplierShipmentsScreen.kt`, and added `*.db` / `backend/.venv/` / `backend/.env` / `__pycache__/` to root `.gitignore`. (key files: `backend/app/core/config.py`, `backend/.env`, `.gitignore`). DB: none.

- 2026-12-25 — Added root `README.md` (full overview, features, tech stack, Android + local FastAPI/SQLite setup, Payment QR setup, and LAN/emulator URLs) and updated `backend/README.md` with `/auth` and atomic PO action endpoints. (key files: `README.md`, `backend/README.md`). DB: none.

- 2026-12-25 — Completed local FastAPI + SQLite backend setup and lightweight Android wiring: added `backend/app/core/security.py` (PBKDF2-SHA256 + JWT), `backend/app/routers/auth.py` (`/auth/register`, `/auth/login`), atomic PO action endpoints (`/confirm`, `/reject`, `/dispatch`, `/receive`), `res/xml/network_security_config.xml` (local HTTP dev), zero-dependency `data/remote/LocalBackendClient.kt`, and a **Local Backend (SQLite)** card in Settings (`Test` + `Sync Now` push to `inventory.db`). Verified live FastAPI server on port `8000` (27 routes, register/login smoke test passed). (key files: `backend/app/core/security.py`, `backend/app/routers/auth.py`, `backend/app/routers/purchase_orders.py`, `backend/app/main.py`, `network_security_config.xml`, `AndroidManifest.xml`, `LocalBackendClient.kt`, `InventoryDashboardScreen.kt`). DB: none (Android Room unchanged).

- 2026-12-25 — Extracted `inv-backend.zip` (excluding `.venv/` and original `.env`) into `backend/` and converted to portable SQLAlchemy defaulting to **SQLite** (`sqlite:///./inventory.db`, auto-created on startup, Postgres-ready via `DATABASE_URL`). Added missing Room v15 columns (`middleman_id`, `supplier_user_id`, `carrier_name`) and query filters to `purchase_orders`, fixed SQLite foreign keys (`PRAGMA foreign_keys=ON`), replaced MySQL-only `CURRENT_TIMESTAMP(3)` defaults with UTC Python defaults, and fixed CORS wildcard config. (key files: `backend/app/core/config.py`, `backend/app/core/database.py`, `backend/app/main.py`, `backend/app/models/models.py`, `backend/app/schemas/schemas.py`, `backend/app/routers/purchase_orders.py`, `backend/README.md`). DB: none (Android Room unchanged).

- 2026-12-25 — Fixed UI lag on budget 4GB RAM Xiaomi devices (REDMI A7 Pro / `ums9230`): offloaded `InventoryViewModel` `baseDashboardFlow` and `uiState` `combine` filtering/sorting/totals to `Dispatchers.Default` with `distinctUntilChanged()`; exposed `allProducts` and removed duplicate unused flow collections in `AppNavHost.kt` (`Routes.SUPPLIER_ORDERS`); eliminated scroll-triggered `Scaffold`/`Column` full-screen relayouts by pinning `InventoryTopBar` & `SupplierTopBar` and deferring bottom bar / FAB / POS cart-dock scroll transitions to Draw-phase `graphicsLayer`; replaced dual-screen `AnimatedContent` tab transitions with instant `when (activeTab)` switching; downsampled `PosProductCard` images to `256x256` RGB_565 hardware bitmaps; cached `ThreadLocal<NumberFormat>` in `CurrencyFormatter` and `ThreadLocal<SimpleDateFormat>` / pre-compiled `Regex`es across dashboard, drawer, history, POS orders, and supplier issue lists; added `LazyColumn`/`LazyVerticalGrid` `contentType`s, `O(1)` product lookup maps, `drawWithCache` logo paths, and flattened list card shadows to `0.dp`. (key files: `InventoryViewModel.kt`, `CurrencyHelper.kt`, `AppNavHost.kt`, `InventoryDashboardScreen.kt`, `PosRegisterScreen.kt`, `SupplierOrdersScreen.kt`, `CatalogItemsScreenComponent.kt`, `InventoryDrawer.kt`, `InventoryTopBar.kt`, `InventoryBottomBar.kt`, `StockHistoryBottomSheet.kt`, `PosOrdersManagementBottomSheet.kt`, `SupplierIssuesScreen.kt`, `SubmittedReportsBottomSheet.kt`). DB: none.

- 2026-12-25 — Unified POS Checkout discount UI into a single **`DISCOUNT`** card with a **`Whole Bill` | `Per Item`** toggle (no double/duplicate discount controls visible at once): `Whole Bill` shows bill-level presets and hides item pills; `Per Item` clears bill discount and shows inline `Add discount` pills on cart rows. (key files: `PosCheckoutBottomSheet.kt`). DB: none.

- 2026-12-25 — Added **per-item discounts** (`%` or flat `$` with `5%`/`10%`/`20%` presets and `Clear`) to POS Checkout (`PosCheckoutBottomSheet.kt`): each cart item shows a compact `Discount` pill that expands an inline editor, strikes through original line total, applies bill-level discounts on the post-item-discount subtotal, and feeds the combined discount into tax, totals, every payment method, and receipts with no DB schema change. (key files: `PosCheckoutBottomSheet.kt`). DB: none.

- 2026-12-25 — Simplified POS QR payments to **upload-your-own QR in Settings with no API verification**: replaced `EditPayWaySettingsBottomSheet.kt` (no Merchant ID, API key, sandbox toggle, or test call) with a clean **Payment QR** image uploader + optional display name persisted locally (`filesDir/payment_qr/`, `InventoryViewModel.paymentQrUri` / `paymentQrLabel`). Updated Settings card in `InventoryDashboardScreen.kt` (thumbnail preview + `Upload`/`Change` pill) and simplified `AbaKhqrPaymentView` in `PosCheckoutBottomSheet.kt` (removed countdown, ref, sandbox badge, ABA deeplink, polling, and `Check` button — shows uploaded QR + total + single `Confirm Paid` pill). (key files: `InventoryViewModel.kt`, `EditPayWaySettingsBottomSheet.kt`, `InventoryDashboardScreen.kt`, `PosCheckoutBottomSheet.kt`). DB: none.

- 2026-12-25 — Replaced mock `QrCode2` payment QR icons in `PosCheckoutBottomSheet.kt` (**ABA KHQR**, **Alipay**, **WeChat Pay**) with real scannable ZXing QR codes (`ErrorCorrectionLevel.H` with white quiet-zone surfaces and centered payment badge) and fixed `AbaPaywayService.kt` offline EMVCo KHQR payload to use exact TLV length prefixes and a real CRC-16/CCITT-FALSE checksum. (key files: `BarcodeGenerator.kt`, `AbaPaywayService.kt`, `PosCheckoutBottomSheet.kt`). DB: none.

- 2026-12-25 — Replaced mock barcode and QR graphics with real scannable ZXing codes: added `com.google.zxing:core:3.5.3` (`libs.versions.toml`, `app/build.gradle.kts`) and shared `util/BarcodeGenerator.kt` (`EAN-13`/`CODE 128` auto-selection, `QR CODE`, `generateInternalEan13`, `shareLabelPng` via `FileProvider`, and `GeneratedCodeImage` composable on white quiet-zone surfaces). Updated `ProductDetailsBottomSheet.kt` (real Barcode ↔ QR toggle + **Share Label** PNG), `MovementDetailScreen.kt` (replaced `MockQrCode` with scannable PO QR), `SharedProductFormSheet.kt` (**Generate** pill button), and `AddProductDialog.kt` / `SupplierCatalogItemDialog.kt` (unique internal EAN-13 fallback). (key files: `libs.versions.toml`, `app/build.gradle.kts`, `BarcodeGenerator.kt`, `ProductDetailsBottomSheet.kt`, `MovementDetailScreen.kt`, `SharedProductFormSheet.kt`, `AddProductDialog.kt`, `SupplierCatalogItemDialog.kt`). DB: none.

- 2026-12-25 — Removed **Create Order** / **Issue Restock Order** from the Supplier portal so only Middlemen initiate purchase order requests: removed `onCreateOrder` wiring from `AppNavHost.kt`, `Create Order` empty-state button, `CreateOrderBottomSheet` modal, `CREATE_ORDER_SKU_SCAN`, and `Issue Restock Order` quick action from `SupplierOrdersScreen.kt`, and `Create Order` row from `PartnerDetailBottomSheet` in `SupplierMiddlemenScreen.kt`. Deleted unused `CreateOrderBottomSheet.kt`. (key files: `AppNavHost.kt`, `SupplierOrdersScreen.kt`, `SupplierMiddlemenScreen.kt`). DB: none.

- 2026-12-25 — Added full-resolution **Camera** capture (`TakePicture` + `FileProvider` via `res/xml/file_paths.xml`) and **Import** from gallery in shared `SharedProductFormSheet.kt` (used by both Middleman `AddProductDialog.kt` and Supplier `SupplierCatalogItemDialog.kt`): async downsampled JPEG persistence (max 1024px) under `filesDir/product_images/`, photo preview with remove button, draft preservation across barcode scan, duplicate-SKU validation, Brand & Subcategory fields under `+ More Details`, dark-mode field colors, and Purple M3 pill CTA (replaced black button on Middleman Add Product). (key files: `file_paths.xml`, `AndroidManifest.xml`, `SharedProductFormSheet.kt`, `AddProductDialog.kt`, `SupplierCatalogItemDialog.kt`, `InventoryDashboardScreen.kt`). DB: none.

- 2026-12-25 — Removed empty `Call` and `Message` icon buttons (and unused `Intent`/`Uri` imports) from `IssueDetailBottomSheet` in `SupplierIssuesScreen.kt`. (key files: `SupplierIssuesScreen.kt`). DB: none.

- 2026-12-25 — Removed top `PortalSummaryStrip` card from `SupplierTrackingScreen.kt` (matching `SupplierIssuesScreen.kt` and `CatalogItemsScreenComponent.kt`): opens directly with search bar + status dropdown with inline counts (`All`, `Transit`, `Ready`, `Pending`, `Received`) and also matches `carrierName` in search. (key files: `SupplierTrackingScreen.kt`). DB: none.

- 2026-12-25 — Removed `Call` and `Message` actions from `PartnerDetailBottomSheet` in `SupplierMiddlemenScreen.kt`, keeping a clean single full-width `Copy ID` tonal button. (key files: `SupplierMiddlemenScreen.kt`). DB: none.

- 2026-12-25 — Redesigned `SupplierNotificationsSheet.kt` to match Middleman `StockNotificationsDialog.kt` (header with `X issues · Y orders` subtitle and `40.dp` close button, dropdown filter pill `All (N)` / `Issues` / `Pending` / `Transit` / `Completed`, `Today`/`Recent` + `X updates` subheader, flat `0.dp` rows with pastel initials avatar, overlay status badge, inline `Title — Details`, purple relative timestamp · category, unread dot, and working `···` menu) and wired `onOpenOrder` from `SupplierOrdersScreen.kt`. (key files: `SupplierNotificationsSheet.kt`, `SupplierOrdersScreen.kt`). DB: none.

- 2026-12-25 — Renamed `Nawano*` symbols/files/XML resources to standard `App*`/component names (`AppPrimary`, `SegmentedFilter.kt`, `StatusBadge.kt`, `ic_app_logo.xml`, `app_primary`, etc.; preserved `nawano_settings` prefs key, `nawano_stock_alerts` notification channel ID, and length-prefixed EMVCo QR tag for compatibility) and migrated all blue accent tokens/hexes (`M3SecondaryBlue`, `M3TonalBlueSurface*`, `M3StatusTransit*`, `#2563EB`, `#3B82F6`, `#1D4ED8`, `#93C5FD`, `#1E3A8A`) to purple/violet equivalents. (key files: `Color.kt`, `Theme.kt`, `colors.xml`, `themes.xml`, `SegmentedFilter.kt`, `StatusBadge.kt`, `ic_app_logo.xml`, 60+ UI/util/test files). DB: none.

- 2026-12-25 — Moved `PortalSearchBar` below the display-only `TOTAL ORDER VALUE` hero card on Supplier Home (`SupplierOrdersScreen.kt`). (key files: `SupplierOrdersScreen.kt`). DB: none.
- 2026-12-25 — Replaced Supplier Home swipe cards (`SupplierOrdersScreen.kt`) with a single display-only (non-clickable) purple info card matching Middleman Home (`TOTAL ORDER VALUE`, `$X.XX` in `tnum`, and `N pending · N transit · N buyers`). (key files: `SupplierOrdersScreen.kt`). DB: none.
- 2026-12-25 — Removed top Stock Health summary strip from `CatalogItemsScreenComponent.kt` (matching `SupplierIssuesScreen.kt`): opens directly with search bar + `Status` (with counts) / `Category` dropdowns + `Products (N)` / `Sort`. (key files: `CatalogItemsScreenComponent.kt`). DB: none.
- 2026-12-25 — Removed top 3 KPI display cards from `SupplierIssuesScreen.kt` for a cleaner, simpler layout (search bar + status/buyer/sort filters with counts inside the status dropdown directly above the list). (key files: `SupplierIssuesScreen.kt`). DB: none.
- 2026-12-25 — Rebuilt `SupplierIssuesScreen.kt` from scratch to match the 3-screen mockup (Filtered Empty, Active Issues, Issue Detail Sheet): 3 individual KPI cards (`Open`, `Progress`, `Resolved`), `PortalSearchBar`, `Status: All` dropdown + removable Buyer chip + `Recent`/`Oldest` toggle, `Clear filters` link, single unified hairline-divided issue list card with `#PO` badge & relative time, green-check filtered empty state, and `IssueDetailBottomSheet` with `#PO ↗` jump-to-PO pill, `Call`/`Message` buttons, proof photo gallery, `Resolution` dropdown, and `View PO` / `Mark Progress` / `Mark Resolved` pill buttons. (key files: `SupplierIssuesScreen.kt`, `SupplierOrdersScreen.kt`). DB: none.
- 2026-12-25 — Rebuilt `SupplierMiddlemenScreen.kt` from scratch to match the 2-screen mockup (Directory View + Partner Detail Sheet): inline `Connect` pill, `PENDING REQUEST (N)` with real Room `Decline`/`Accept` actions, `Buyers (N)` + `Status: All` dropdown pill, single grouped hairline-divided buyer list (`Linked`/`Unlinked` pill + `$volume >`), and Partner Detail `ModalBottomSheet` with `Orders|Volume` card, 3 tonal blue tiles (`Call`, `Message`, `Copy ID`), action rows (`View Orders`, `View Issues`, `Create Order`), and real `Disconnect Partner` action. (key files: `SupplierMiddlemenScreen.kt`, `SupplierOrdersScreen.kt`). DB: none.
- 2026-12-25 — Trimmed Supplier Home `PortalOverviewSwipeRow` (`SupplierOrdersScreen.kt`) to the 3 essential cards only: `Pending`, `Transit`, `Buyers` (dropped redundant `Catalog` and `Value`). (key files: `SupplierOrdersScreen.kt`). DB: none.
- 2026-12-25 — Matched Supplier Home `OVERVIEW  Swipe ->` cards to the Middleman Dashboard swipe card design via new shared `PortalOverviewSwipeRow` (`PortalComponents.kt`): horizontal 148dp white rounded cards (`Pending`, `Transit`, `Buyers`, `Catalog`, `Value`) with colored top label, bold tabular value, and right chevron. (key files: `PortalComponents.kt`, `SupplierOrdersScreen.kt`). DB: none.
- 2026-12-25 — Rebuilt `SupplierAnalyticsScreen.kt` from scratch to match the user's 3-screen Analytics mockup: clean `Analytics` title + Date Range & Filter pills, flat 2x2 KPI grid (`Revenue`, `Orders`, `Units`, `Fulfilled` with `tnum`), pure Compose `Weekly Activity` 7-bar chart (`#6C63FF` peak / `#EEF2FF` others), swipe-up `Filter` `ModalBottomSheet` (Reset, Period/Buyer/Status selects, Apply pill), and `Select Dates` month range calendar `ModalBottomSheet`. Fixed bug where date dropdown didn't actually filter orders. (key files: `SupplierAnalyticsScreen.kt`). DB: none.
- 2026-12-25 — Rebuilt Supplier portal from scratch onto a new shared minimalist component kit (`ui/components/PortalComponents.kt`: `PortalSearchBar`, `PortalDropdownPill`, `PortalSummaryStrip`, `PortalStatusPill`, `PortalEmptyState`, `PortalSectionHeader`), cutting ~500+ lines of duplicated UI boilerplate. Wired across `SupplierOrdersScreen.kt`, `SupplierTrackingScreen.kt` (rewritten cleanly), `SupplierIssuesScreen.kt`, `SupplierMiddlemenScreen.kt`, and shared `CatalogItemsScreenComponent.kt` (reusable by Middleman too). (key files: `PortalComponents.kt`, `SupplierOrdersScreen.kt`, `SupplierTrackingScreen.kt`, `SupplierIssuesScreen.kt`, `SupplierMiddlemenScreen.kt`, `CatalogItemsScreenComponent.kt`). DB: none.
- 2026-12-25 — Simplified Supplier Home (`SupplierOrdersScreen.kt`) to a minimal, fast B2B layout: replaced the tall 2x2 KPI grid with a slim 1-line clickable status bar (`Pending · Transit · Buyers · $Value`) so orders sit directly above the fold with fewer Compose nodes on 4GB RAM phones. (key files: `SupplierOrdersScreen.kt`). DB: none.
- 2026-12-25 — Aligned Middleman portal to the same Purple & Blue M3 design system: `InventoryTopBar.kt` (`M3*` tokens, `40.dp` min icon touch targets, fixed hardcoded fake notification badge `else 3` -> `lowStockCount`); `InventoryBottomBar.kt` (`M3PrimaryPurple -> M3SecondaryBlue` scan FAB, `M3CardBorder`, reduced elevation); `InventoryDashboardScreen.kt` (replaced remaining black chips/buttons/text with `M3PrimaryPurple` and `M3TextPrimary`); `InventoryDrawer.kt` (widened to `308.dp` matching `SupplierDrawer`); `SuppliersManagementScreen.kt` (`M3*` tokens & `M3StatusErrorBg` Reports pill). (key files: `InventoryTopBar.kt`, `InventoryBottomBar.kt`, `InventoryDashboardScreen.kt`, `InventoryDrawer.kt`, `SuppliersManagementScreen.kt`). DB: none.
- 2026-12-25 — Revamped all 4 primary Supplier tabs (`Home`, `Items`, `Report`, `Middlemen`): replaced cramped scrolling metric strip on Home (`SupplierOrdersScreen.kt`) with a clickable 2x2 flat KPI grid (`Pending`, `Transit`, `Buyers`, `Value`); added 3-column Stock Health summary strip with colored dots on Items (`CatalogItemsScreenComponent.kt`); revamped Issues (`SupplierIssuesScreen.kt`) with clean header + 3-column hairline summary strip (`Open`, `Progress`, `Resolved`); moved `+ Connect` into the top header row of Middlemen (`SupplierMiddlemenScreen.kt`) and removed the tall banner card. (key files: `SupplierOrdersScreen.kt`, `CatalogItemsScreenComponent.kt`, `SupplierIssuesScreen.kt`, `SupplierMiddlemenScreen.kt`). DB: none.
- 2026-12-25 — Redesigned Supplier UX/UI layouts per Gemini audit: `SupplierOrderDetailSheet.kt` (copyable PO header, 4-step horizontal mini stepper, unified 2x2 grouped metadata card, flat tabular-numeral SKU card, sticky bottom action bar); `SupplierMiddlemenScreen.kt` (decluttered buyer cards with single tonal blue `Orders` pill + `⋮` overflow menu for Issues/Copy ID); `SupplierSettingsScreen.kt` (Linear/iOS-style grouped `WAREHOUSE` and `PREFERENCES` cards with 54dp rows, leading icons, `#6C63FF` switches); `DispatchOutboundDialog.kt` (solid `#2563EB` full-pill `Confirm & Dispatch` CTA, removed gradient). (key files: `SupplierOrderDetailSheet.kt`, `SupplierMiddlemenScreen.kt`, `SupplierSettingsScreen.kt`, `DispatchOutboundDialog.kt`). DB: none.
- 2026-12-25 — Applied Google Gemini-reviewed Supplier M3 design improvements (clean flat cards, no AI-slop gradients, zero shadows, consistent dropdown filters): updated `SupplierAnalyticsScreen.kt` (flat white Wholesale Target card, `0.dp` shadow on hero/KPI/filter cards), `SupplierSettingsScreen.kt` (solid purple dynamic-initial avatar, `#6C63FF` Switch checked tracks, clean `M3StatusErrorBg`/`Fg` Logout pill), `SupplierMiddlemenScreen.kt` (compact `All/Connected/With Issues` dropdown pill + fixed `+ Connect Middleman` double-plus), and `SupplierShipmentsScreen.kt` (flat white Freight Dispatch card, `0.dp` shadow). (key files: `SupplierAnalyticsScreen.kt`, `SupplierSettingsScreen.kt`, `SupplierMiddlemenScreen.kt`, `SupplierShipmentsScreen.kt`). DB: none.
- 2026-12-25 — Updated shared tracking components (`OrderTrackingComponents.kt` + `SupplierTrackingScreen.kt`): replaced AI-slop gradient `TrackingSummaryBanner` with a clean white `M3CardBorder` summary card (`0.dp` shadow) and replaced clipped filter chips in `TrackingSearchAndFilters` with a compact dropdown select pill beside the search input. (key files: `OrderTrackingComponents.kt`, `SupplierTrackingScreen.kt`). DB: none.
- 2026-12-25 — Fixed Supplier UI polish from live screenshots: removed double/triple `+` prefixes on buttons (`SupplierCatalogTab.kt`, `CatalogItemsScreenComponent.kt`, `SupplierOrdersScreen.kt`, `EmptyZeroState`), removed duplicate overlapping Catalog FAB in `SupplierOrdersScreen.kt`, replaced rainbow/AI-slop red→purple gradient in `SupplierIssuesScreen.kt` with a clean white `M3CardBorder` summary card, replaced clipped scrolling filter chip rows with compact **dropdown select pills** across `CatalogItemsScreenComponent.kt`, `SupplierOrdersScreen.kt`, and `SupplierIssuesScreen.kt`, deduplicated `MiddlemanDirectoryEntry` by `uniqueCode` in `SupplierMiddlemenScreen.kt`, and streamlined `SupplierDrawer.kt` to minimal essential items (widened to `308.dp` to prevent name truncation). (key files: `SupplierCatalogTab.kt`, `CatalogItemsScreenComponent.kt`, `SupplierOrdersScreen.kt`, `SupplierIssuesScreen.kt`, `SupplierMiddlemenScreen.kt`, `SupplierDrawer.kt`). DB: none.
- 2026-12-25 — Upgraded Supplier UIs to Purple & Blue M3 design system & lower GPU overdraw: `SupplierTopBar.kt` (`M3*` tokens, `40.dp` min icon touch targets, outlined icons), `SupplierBottomBar.kt` (purple-to-blue gradient scan FAB, flattened shadows), `SupplierOrderCard.kt` (`M3Status*` pills, single-word labels, full-pill buttons, green `Done` badge, pre-compiled regexes, `0.dp` shadow), plus flattened list card shadows in `SupplierCatalogTab.kt`, `SupplierIssuesScreen.kt` (also memoized detail date format), and `SupplierMiddlemenScreen.kt`. (key files: `SupplierTopBar.kt`, `SupplierBottomBar.kt`, `SupplierOrderCard.kt`, `SupplierCatalogTab.kt`, `SupplierIssuesScreen.kt`, `SupplierMiddlemenScreen.kt`). DB: none.
- 2026-12-23 — Fixed end-to-end supplier↔middleman workflow (plan coordinated with Gemini): removed unconditional data wipe in `InventoryViewModel.init`; added Room v15 `MIGRATION_14_15` (`middlemanId`, `supplierUserId`, `carrierName`), DAO scoped order queries, `OrderRepository.createOrder` identity params, `markDelivered` carrier separation (stops overwriting `picSender`), `receiveOrder` status guard + automatic COD settlement; scoped supplier orders/issues by user; fixed supplier-created PO identity in `AppNavHost` (uses connected middleman + logged-in supplier ID); dashboard incoming card now status-driven with "Receive & Stock In" on `DELIVERED` (no optimistic Done / fake confirm); removed hardcoded mock PO codes/titles/stats and fake partner badge; wired `SuppliersManagementScreen` open order counts & submitted reports and issue `proofImageUri`; fixed `ReportSupplierIssueBottomSheet` submit validation; added supplier Reject button; cleaned `DispatchOutboundDialog` carrier/note defaults; updated unit tests for v15/lifecycle. (key files: `AppDatabase.kt`, `PurchaseOrderEntity.kt`, `PurchaseOrderDao.kt`, `OrderRepository.kt`, `InventoryViewModel.kt`, `AppNavHost.kt`, `InventoryDashboardScreen.kt`, `StockInDetailBottomSheet.kt`, `SuppliersManagementScreen.kt`, `ReportSupplierIssueBottomSheet.kt`, `SupplierOrdersScreen.kt`, `SupplierOrderCard.kt`, `DispatchOutboundDialog.kt`, `OrderRepositoryUnitTest.kt`, `SupplierIssueAndMiddlemanUnitTest.kt`, `PROJECT.md`). DB: migration 14→15 (3 new columns on `purchase_orders`).
- 2026-12-22 — Removed mock/demo data and demo-login flows: deleted AppDatabase.DatabaseSeederCallback and all seeded users/suppliers/products/orders/sales/connections/issues; removed AuthRepository.quickDemoLogin / AuthViewModel.quickDemoLogin and the Login screen quick-demo UI; removed nav demo role-switch actions and hardcoded demo fallbacks; replaced POS/supplier-analytics/dashboard mock placeholders with real-data behavior (no auto-seeded unpaid tabs, no preferred-SKU mock ordering, real weekly order counts from actual orders, no dummy order-detail fallback); cleaned supplier catalog add-item demo supplierId. (key files: AppDatabase.kt, AuthRepository.kt, AuthViewModel.kt, LoginScreen.kt, AppNavHost.kt, InventoryDashboardScreen.kt, InventoryViewModel.kt, PosRegisterScreen.kt, SupplierAnalyticsScreen.kt, SupplierCatalogItemDialog.kt, MovementListScreen.kt, data/remote/payway/AbaPaywayService.kt, data/local/entity/SalesOrderEntity.kt, PROJECT.md). DB: no schema change (seed removed).
- 2026-12-22 â€” Eliminated major 4GB RAM Xiaomi lag root causes: memoized 4 Room partner `Flow` observers with `remember(effectiveUser.id)` in `InventoryDashboardScreen.kt` (previously recreated on every recomposition); flattened list card `shadowElevation` to `0.dp` to cut GPU overdraw; enabled R8 optimization in `app/build.gradle.kts` (`release` with debug signing + `app/proguard-rules.pro` for safe Room/ML Kit/enum keeps). (key files: `InventoryDashboardScreen.kt`, `app/build.gradle.kts`, `app/proguard-rules.pro`). DB: none.
- 2026-12-22 â€” Redesigned `SupplierDrawer.kt` to match the new compact horizontal profile card + Purple & Blue M3 drawer system (rounded `28.dp` right corners, `M3PrimaryPurple` active pill & avatar, removed redundant Edit pill/chevron, `40.dp` close touch target, `CircleShape` count/status badges, outlined icons). (key files: `SupplierDrawer.kt`). DB: none.
- 2026-12-22 â€” Low-end device performance optimizations: added `InventoryApplication.kt` (registered in `AndroidManifest.xml`) with memory-capped Coil `ImageLoader` (`maxSizePercent(0.18)`, `allowRgb565(true)`, `crossfade(false)`, disk cache); pre-compiled all `Regex` instances and added 192px hardware-bitmap downsampling + `remember` memoization in `ProductImageHelper.kt`; hoisted `SimpleDateFormat` and switched SKU lookup to O(1) map in `InventoryDashboardScreen.kt`; cached `SimpleDateFormat` in `OrderTrackingComponents.kt` and `StockTransactionHistoryDialog.kt`. (key files: `InventoryApplication.kt`, `AndroidManifest.xml`, `ProductImageHelper.kt`, `InventoryDashboardScreen.kt`, `OrderTrackingComponents.kt`, `StockTransactionHistoryDialog.kt`). DB: none.
- 2026-12-22 â€” Applied Purple & Blue M3 design system (no black buttons): added `M3*` color/status tokens in `Color.kt`; switched `EditProfileBottomSheet.kt` and `InventoryDrawer.kt` accents/CTAs to `#6C63FF`; updated `MiddlemanTrackingScreen.kt` (single-word tabs `All/Pending/Confirmed/Transit/Delivered`, removed `Track` button, inline details, `More`/`Report`/`Confirm`/`Receive`/`Reorder`/green `Done` pills); updated `StockInDetailBottomSheet.kt` (removed `Pay COD`/`Pay KHQR` buttons, read-only payment terms, purple-to-blue gradient `Accept Order` button â†’ `onReceiveOrder`, `Accepted & stocked` badge, subtle `Report item issue` link). (key files: `Color.kt`, `EditProfileBottomSheet.kt`, `InventoryDrawer.kt`, `MiddlemanTrackingScreen.kt`, `StockInDetailBottomSheet.kt`). DB: none.
- 2026-12-22 â€” Redesigned `EditProfileBottomSheet.kt` (merged email/Verified/short role pills into header, single grouped card with borderless inline inputs, pill `Copy` button) and `InventoryDrawer.kt` (rounded drawer sheet, compact horizontal profile card without Edit pill/chevron, pill active nav row, circular count badges, outlined logistics/system icons). (key files: `EditProfileBottomSheet.kt`, `InventoryDrawer.kt`). DB: none.
- 2026-12-22 â€” Created `PROJECT.md` as the agent handoff/source-of-truth doc; documented current architecture, features, schema, and uncommitted WIP UI refactor. (key files: `PROJECT.md`, `AGENTS.md`, `GEMINI.md`). DB: none.
- 2026-12-22 â€” Prior working-tree state (uncommitted): dashboard/partner/supplier bottom-sheet UI restyle and refactors; added `AvailableStockBottomSheet.kt` and `SubmittedReportsBottomSheet.kt`. (key files: dashboard/partner/supplier UI files listed above). DB: none.
- 2026-12-22 â€” `6c49246` feat(v1.1.0): separate supplier COD payments, Nawano POS/notifications/partner UI, and safe bottom sheets.
- 2026-12-20 â€” `e60c132` feat(profile): interactive drawer profile card with `EditProfileBottomSheet` and Room sync.
- 2026-12-20 â€” `7b8faed` feat(pos): checkout bottom sheet redesign with ABA KHQR payment, bottom cart dock, unpaid tabs.
- 2026-12-20 â€” `2d4dcc5` feat(currency): dual USD/KHR currency engine with live exchange rate editor and unit tests.
- 2026-12-20 â€” `2e8a4a0`/`a596e5a`/`638b06f` POS cart/checkout UI iterations.
- 2026-12-20 â€” `07f8f73`/`0bced68` supplier/middleman stock filter + FAB adjustments.
- 2026-12-19 â€” `a62a374`/`6805663` docs: architecture gap analysis PDFs/scripts (legacy report artifacts at repo root).

