# Database Schema Plan (MySQL) — Nawano Inventory App

This document is based on a scan of the current Room entities/DAOs in `app/src/main/java/com/example/inventoryapp/data/local/`.

## Summary

- **Total tables needed (current app data model): 10**
- **Total fields (columns) across all tables: 151**
- **Database engine target:** MySQL 8.x (InnoDB, `utf8mb4`)

> Note: The app currently stores some structured data as JSON strings (`itemsJson`, `returnedItemsJson`, `splitDetails`). For a MySQL backend you can keep them as `JSON` columns (simple, matches app) or normalize them into separate tables (recommended for reporting). See "MySQL recommendations" below.

---

## Tables and Fields

### 1) `users` (10 fields)
Source: `UserEntity.kt`

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` / `VARCHAR(36)` | PK (UUID) |
| 2 | `full_name` | `VARCHAR(255)` | |
| 3 | `email` | `VARCHAR(255)` | UNIQUE, stored lowercase |
| 4 | `password_hash` | `VARCHAR(255)` | PBKDF2 string (`pbkdf2_sha256$...`) |
| 5 | `role` | `ENUM('OWNER','SUPPLIER')` | or `VARCHAR(20)` |
| 6 | `phone_number` | `VARCHAR(30)` | default `''` |
| 7 | `unique_code` | `VARCHAR(50)` | indexed (e.g. MID-1001 / SUP-2001) |
| 8 | `supplier_id` | `CHAR(36)` NULL | FK -> `suppliers.id` (for supplier accounts) |
| 9 | `created_at` | `BIGINT` / `DATETIME(3)` | epoch ms in app; prefer `DATETIME` in MySQL |
| 10 | `updated_at` | `BIGINT` / `DATETIME(3)` | |

**Indexes:** unique(`email`), index(`phone_number`), index(`unique_code`).

---

### 2) `products` (17 fields)
Source: `ProductEntity.kt`

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `sku` | `VARCHAR(100)` | barcode/SKU (index recommended) |
| 3 | `name` | `VARCHAR(255)` | |
| 4 | `category` | `VARCHAR(100)` | |
| 5 | `subcategory` | `VARCHAR(100)` | default `''` |
| 6 | `brand` | `VARCHAR(100)` | default `''` |
| 7 | `cost_price` | `DECIMAL(12,2)` | |
| 8 | `selling_price` | `DECIMAL(12,2)` | |
| 9 | `quantity` | `INT` | current stock on hand |
| 10 | `unit` | `VARCHAR(30)` | e.g. Pcs, Box, Kg |
| 11 | `reorder_level` | `INT` | low-stock threshold (default 5) |
| 12 | `location` | `VARCHAR(100)` | default `Warehouse A` |
| 13 | `image_uri` | `TEXT` NULL | URL/path |
| 14 | `expiration_date` | `BIGINT` NULL | epoch ms (or `DATE`) |
| 15 | `supplier_id` | `CHAR(36)` NULL | FK -> `suppliers.id` (nullable = direct/own slot) |
| 16 | `reorder_qty` | `INT` | suggested reorder quantity |
| 17 | `updated_at` | `BIGINT` / `DATETIME(3)` | |

**Indexes:** index(`sku`), index(`supplier_id`), index(`category`).

---

### 3) `stock_transactions` (12 fields)
Source: `StockTransactionEntity.kt`

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `product_id` | `CHAR(36)` | FK -> `products.id` |
| 3 | `sku` | `VARCHAR(100)` | denormalized for history |
| 4 | `product_name` | `VARCHAR(255)` | denormalized |
| 5 | `transaction_type` | `VARCHAR(50)` | e.g. STOCK_IN/OUT/ADJUST/SALE/RECEIVE/REFUND |
| 6 | `quantity_delta` | `INT` | +in / -out |
| 7 | `previous_quantity` | `INT` | |
| 8 | `new_quantity` | `INT` | |
| 9 | `timestamp` | `BIGINT` / `DATETIME(3)` | |
| 10 | `note` | `TEXT` NULL | |
| 11 | `order_id` | `CHAR(36)` NULL | FK -> `purchase_orders.id` (or sales ref) |
| 12 | `unit_cost` | `DECIMAL(12,2)` NULL | |

**Indexes:** index(`product_id`), index(`timestamp`), index(`order_id`).

---

### 4) `suppliers` (10 fields)
Source: `SupplierEntity.kt`

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `name` | `VARCHAR(255)` | |
| 3 | `contact_name` | `VARCHAR(255)` | |
| 4 | `phone` | `VARCHAR(30)` | |
| 5 | `email` | `VARCHAR(255)` | |
| 6 | `address` | `TEXT` | |
| 7 | `note` | `TEXT` | |
| 8 | `is_active` | `TINYINT(1)` | boolean |
| 9 | `created_at` | `BIGINT` / `DATETIME(3)` | |
| 10 | `updated_at` | `BIGINT` / `DATETIME(3)` | |

**Indexes:** index(`name`), index(`is_active`).

---

### 5) `purchase_orders` (24 fields)
Source: `PurchaseOrderEntity.kt`

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `order_number` | `VARCHAR(50)` | human-readable (e.g. PO-2026-0842), unique |
| 3 | `supplier_id` | `CHAR(36)` | FK -> `suppliers.id` |
| 4 | `supplier_name` | `VARCHAR(255)` | denormalized snapshot |
| 5 | `status` | `ENUM('PENDING','CONFIRMED','REJECTED','DELIVERED','RECEIVED','CANCELLED')` | |
| 6 | `total_amount` | `DECIMAL(12,2)` | |
| 7 | `total_quantity` | `INT` | |
| 8 | `title` | `VARCHAR(255)` | |
| 9 | `movement_type` | `VARCHAR(50)` | default `Goods Inbound` |
| 10 | `pic_sender` | `VARCHAR(255)` | person-in-charge / sender |
| 11 | `tracking_number` | `VARCHAR(100)` | |
| 12 | `owner_note` | `TEXT` | |
| 13 | `supplier_note` | `TEXT` | |
| 14 | `est_arrival` | `VARCHAR(100)` | display text in app (consider `DATETIME` for backend) |
| 15 | `total_weight` | `VARCHAR(50)` | |
| 16 | `payment_method` | `ENUM('COD','ABA_KHQR','CASH','NET_TERMS')` | |
| 17 | `payment_status` | `ENUM('UNPAID','PAID')` | |
| 18 | `paid_at` | `BIGINT` / `DATETIME(3)` NULL | |
| 19 | `created_at` | `BIGINT` / `DATETIME(3)` | |
| 20 | `confirmed_at` | `BIGINT` / `DATETIME(3)` NULL | |
| 21 | `delivered_at` | `BIGINT` / `DATETIME(3)` NULL | |
| 22 | `received_at` | `BIGINT` / `DATETIME(3)` NULL | |
| 23 | `cancelled_at` | `BIGINT` / `DATETIME(3)` NULL | |
| 24 | `updated_at` | `BIGINT` / `DATETIME(3)` | |

**Indexes:** index(`supplier_id`), index(`status`), unique/index(`order_number`), index(`created_at`).

---

### 6) `purchase_order_items` (7 fields)
Source: `PurchaseOrderItemEntity.kt`

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `order_id` | `CHAR(36)` | FK -> `purchase_orders.id` (ON DELETE CASCADE) |
| 3 | `product_id` | `CHAR(36)` NULL | FK -> `products.id` |
| 4 | `sku` | `VARCHAR(100)` | |
| 5 | `product_name` | `VARCHAR(255)` | |
| 6 | `quantity` | `INT` | |
| 7 | `unit_cost` | `DECIMAL(12,2)` | |

**Indexes:** index(`order_id`), index(`product_id`).

---

### 7) `partner_connections` (9 fields)
Source: `PartnerConnectionEntity.kt`

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `requester_id` | `CHAR(36)` | FK -> `users.id` |
| 3 | `receiver_id` | `CHAR(36)` | FK -> `users.id` |
| 4 | `requester_role` | `ENUM('OWNER','SUPPLIER')` | |
| 5 | `receiver_role` | `ENUM('OWNER','SUPPLIER')` | |
| 6 | `status` | `ENUM('PENDING','ACCEPTED','REJECTED','DISCONNECTED')` | |
| 7 | `request_note` | `TEXT` | |
| 8 | `created_at` | `BIGINT` / `DATETIME(3)` | |
| 9 | `updated_at` | `BIGINT` / `DATETIME(3)` | |

**Indexes:** index(`requester_id`), index(`receiver_id`), index(`status`), composite(`requester_id`,`receiver_id`).

---

### 8) `sales_orders` (35 fields)
Source: `SalesOrderEntity.kt` (POS / customer sales, pay-later tabs, refunds)

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `invoice_number` | `VARCHAR(50)` | e.g. TAB-1122-001 |
| 3 | `customer_name` | `VARCHAR(255)` | |
| 4 | `customer_phone` | `VARCHAR(30)` | |
| 5 | `total_amount_usd` | `DECIMAL(12,2)` | |
| 6 | `total_amount_khr` | `BIGINT` | Khmer riel amount |
| 7 | `paid_amount_usd` | `DECIMAL(12,2)` | |
| 8 | `remaining_amount_usd` | `DECIMAL(12,2)` | |
| 9 | `payment_status` | `ENUM('PAID','PARTIAL','UNPAID','CANCELLED','PARTIALLY_REFUNDED','REFUNDED')` | |
| 10 | `payment_method` | `ENUM('ABA_KHQR','CASH','CARD','PAY_LATER','COD','ALIPAY','WECHAT','SPLIT')` | |
| 11 | `due_date` | `BIGINT` / `DATETIME(3)` NULL | for pay-later |
| 12 | `note` | `TEXT` | |
| 13 | `items_summary` | `TEXT` | denormalized summary (legacy/display) |
| 14 | `items_json` | `JSON` / `LONGTEXT` | line items JSON (see normalization note) |
| 15 | `item_count` | `INT` | |
| 16 | `subtotal_usd` | `DECIMAL(12,2)` | |
| 17 | `discount_type` | `ENUM('NONE','PERCENT','FIXED')` / `VARCHAR(20)` | |
| 18 | `discount_value` | `DECIMAL(12,2)` | |
| 19 | `discount_amount_usd` | `DECIMAL(12,2)` | |
| 20 | `tax_rate` | `DECIMAL(5,4)` | e.g. 0.1000 = 10% |
| 21 | `tax_amount_usd` | `DECIMAL(12,2)` | |
| 22 | `split_details` | `JSON` / `TEXT` | split-payment breakdown |
| 23 | `cancel_reason` | `TEXT` | |
| 24 | `cancelled_at` | `BIGINT` / `DATETIME(3)` NULL | |
| 25 | `refunded_amount_usd` | `DECIMAL(12,2)` | |
| 26 | `refund_issue_type` | `VARCHAR(100)` | |
| 27 | `refund_condition_answer` | `TEXT` | |
| 28 | `refund_reason` | `TEXT` | |
| 29 | `refund_restock_action` | `VARCHAR(30)` | e.g. `RESTOCK` / no-restock |
| 30 | `refund_method` | `VARCHAR(50)` | |
| 31 | `refund_proof_image_uri` | `TEXT` | |
| 32 | `returned_items_json` | `JSON` / `LONGTEXT` | returned line items JSON |
| 33 | `refunded_at` | `BIGINT` / `DATETIME(3)` NULL | |
| 34 | `created_at` | `BIGINT` / `DATETIME(3)` | |
| 35 | `settled_at` | `BIGINT` / `DATETIME(3)` NULL | |

**Indexes:** index(`payment_status`), index(`created_at`), index(`invoice_number`).

---

### 9) `parked_carts` (7 fields)
Source: `ParkedCartEntity.kt` (POS held/parked carts)

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `label` | `VARCHAR(255)` | |
| 3 | `note` | `TEXT` | |
| 4 | `items_json` | `JSON` / `LONGTEXT` | serialized cart items |
| 5 | `total_amount_usd` | `DECIMAL(12,2)` | |
| 6 | `item_count` | `INT` | |
| 7 | `created_at` | `BIGINT` / `DATETIME(3)` | |

**Indexes:** index(`created_at`).

---

### 10) `supplier_issues` (20 fields)
Source: `SupplierIssueEntity.kt` (middleman -> supplier issue/dispute reports)

| # | Column | Suggested MySQL Type | Notes |
|---|---|---|---|
| 1 | `id` | `CHAR(36)` | PK (UUID) |
| 2 | `issue_code` | `VARCHAR(50)` | human-readable (e.g. ISS-2026-041) |
| 3 | `order_id` | `CHAR(36)` NULL | FK -> `purchase_orders.id` |
| 4 | `order_number` | `VARCHAR(50)` | denormalized |
| 5 | `supplier_id` | `CHAR(36)` | FK -> `suppliers.id` |
| 6 | `supplier_name` | `VARCHAR(255)` | denormalized |
| 7 | `middleman_id` | `VARCHAR(64)` | reporter user id |
| 8 | `middleman_name` | `VARCHAR(255)` | |
| 9 | `middleman_code` | `VARCHAR(50)` | |
| 10 | `issue_type` | `VARCHAR(100)` | e.g. Damaged Goods, Missing / Short Quantity |
| 11 | `severity` | `ENUM('LOW','MEDIUM','HIGH','CRITICAL')` | |
| 12 | `affected_item_name` | `VARCHAR(255)` | |
| 13 | `affected_quantity` | `INT` | |
| 14 | `description` | `TEXT` | |
| 15 | `proof_image_uri` | `TEXT` | |
| 16 | `status` | `ENUM('OPEN','ACKNOWLEDGED','REPLACEMENT_SENT','RESOLVED','DISMISSED')` | |
| 17 | `supplier_response` | `TEXT` | |
| 18 | `created_at` | `BIGINT` / `DATETIME(3)` | |
| 19 | `resolved_at` | `BIGINT` / `DATETIME(3)` NULL | |
| 20 | `updated_at` | `BIGINT` / `DATETIME(3)` | |

**Indexes:** index(`supplier_id`), index(`middleman_id`), index(`order_id`), index(`status`).

---

## Field Count Totals (quick reference)

| Table | Fields |
|---|---:|
| `users` | 10 |
| `products` | 17 |
| `stock_transactions` | 12 |
| `suppliers` | 10 |
| `purchase_orders` | 24 |
| `purchase_order_items` | 7 |
| `partner_connections` | 9 |
| `sales_orders` | 35 |
| `parked_carts` | 7 |
| `supplier_issues` | 20 |
| **TOTAL** | **151** |

---

## MySQL Recommendations (for backend)

1. **Primary keys:** keep UUIDs as `CHAR(36)` (or `BINARY(16)` for compact storage). The app already generates UUID strings.
2. **Timestamps:** app uses epoch milliseconds (`BIGINT`). For MySQL backend, prefer `DATETIME(3)` or `TIMESTAMP(3)` and convert at the API layer (or store both during migration).
3. **Money:** use `DECIMAL(12,2)` (not `FLOAT/DOUBLE`) to avoid rounding issues. `total_amount_khr` can stay `BIGINT`.
4. **Enums:** MySQL `ENUM` works, but `VARCHAR` + CHECK/app validation is easier to evolve. Either is fine.
5. **JSON columns:** `sales_orders.items_json`, `sales_orders.returned_items_json`, `sales_orders.split_details`, `parked_carts.items_json` are JSON in practice. In MySQL use `JSON` type.
6. **Normalization (optional but recommended for backend):**
   - `sales_orders.items_json` -> new `sales_order_items` table (order_id, product_id, sku, name, quantity, unit_price_usd, line_total_usd).
   - `sales_orders.returned_items_json` -> `sales_order_returns` / `sales_order_return_items`.
   - `sales_orders.split_details` -> `sales_order_payments` (method, amount, reference).
   - `parked_carts.items_json` -> `parked_cart_items`.
   This would add ~3-4 tables but makes reporting/queries much easier.
7. **Foreign keys (suggested):**
   - `products.supplier_id` -> `suppliers.id`
   - `purchase_orders.supplier_id` -> `suppliers.id`
   - `purchase_order_items.order_id` -> `purchase_orders.id` (CASCADE)
   - `purchase_order_items.product_id` -> `products.id`
   - `stock_transactions.product_id` -> `products.id`
   - `stock_transactions.order_id` -> `purchase_orders.id` (nullable)
   - `partner_connections.requester_id/receiver_id` -> `users.id`
   - `supplier_issues.supplier_id` -> `suppliers.id`
   - `supplier_issues.order_id` -> `purchase_orders.id` (nullable)
   - `users.supplier_id` -> `suppliers.id` (nullable)
8. **Naming:** app uses camelCase in Room; map to snake_case in MySQL for backend consistency (as shown above).
9. **Not a DB table (DTOs only):** `InventoryItem` (legacy model), `PartnerConnectionWithUser` (join projection), `SalesOrderLineItem` (parsed from JSON).

## Entity Relationship (high level)

- `suppliers` 1---* `products`
- `suppliers` 1---* `purchase_orders`
- `purchase_orders` 1---* `purchase_order_items`
- `products` 1---* `stock_transactions`
- `purchase_orders` 1---* `stock_transactions` (optional link)
- `users` (owner/supplier) *---* via `partner_connections`
- `suppliers` 1---* `supplier_issues`
- `purchase_orders` 1---* `supplier_issues` (optional)
- `sales_orders` stores POS line items as JSON (or normalized `sales_order_items`)
- `parked_carts` stores held POS cart items as JSON
