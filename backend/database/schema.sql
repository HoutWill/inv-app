-- Nawano Inventory App - MySQL schema
-- Source of truth: DATABASE_SCHEMA_MYSQL.md
-- Target: MySQL 8.x (InnoDB, utf8mb4)

CREATE DATABASE IF NOT EXISTS nawano_inventory
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE nawano_inventory;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------------
-- 1) suppliers
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS suppliers;
CREATE TABLE suppliers (
  id           CHAR(36)     NOT NULL,
  name         VARCHAR(255) NOT NULL,
  contact_name VARCHAR(255) NOT NULL DEFAULT '',
  phone        VARCHAR(30)  NOT NULL DEFAULT '',
  email        VARCHAR(255) NOT NULL DEFAULT '',
  address      TEXT         NULL,
  note         TEXT         NULL,
  is_active    TINYINT(1)   NOT NULL DEFAULT 1,
  created_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_suppliers_name (name),
  KEY idx_suppliers_is_active (is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 2) users
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS users;
CREATE TABLE users (
  id            CHAR(36)     NOT NULL,
  full_name     VARCHAR(255) NOT NULL,
  email         VARCHAR(255) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role          ENUM('OWNER', 'SUPPLIER') NOT NULL,
  phone_number  VARCHAR(30)  NOT NULL DEFAULT '',
  unique_code   VARCHAR(50)  NOT NULL DEFAULT '',
  supplier_id   CHAR(36)     NULL,
  created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_users_email (email),
  KEY idx_users_phone_number (phone_number),
  KEY idx_users_unique_code (unique_code),
  KEY idx_users_supplier_id (supplier_id),
  CONSTRAINT fk_users_supplier
    FOREIGN KEY (supplier_id) REFERENCES suppliers (id)
    ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 3) products
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS products;
CREATE TABLE products (
  id              CHAR(36)      NOT NULL,
  sku             VARCHAR(100)  NOT NULL DEFAULT '',
  name            VARCHAR(255)  NOT NULL,
  category        VARCHAR(100)  NOT NULL DEFAULT '',
  subcategory     VARCHAR(100)  NOT NULL DEFAULT '',
  brand           VARCHAR(100)  NOT NULL DEFAULT '',
  cost_price      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  selling_price   DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  quantity        INT           NOT NULL DEFAULT 0,
  unit            VARCHAR(30)   NOT NULL DEFAULT 'Pcs',
  reorder_level   INT           NOT NULL DEFAULT 5,
  location        VARCHAR(100)  NOT NULL DEFAULT 'Warehouse A',
  image_uri       TEXT          NULL,
  expiration_date DATETIME(3)   NULL,
  supplier_id     CHAR(36)      NULL,
  reorder_qty     INT           NOT NULL DEFAULT 0,
  updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_products_sku (sku),
  KEY idx_products_supplier_id (supplier_id),
  KEY idx_products_category (category),
  CONSTRAINT fk_products_supplier
    FOREIGN KEY (supplier_id) REFERENCES suppliers (id)
    ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 4) purchase_orders
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS purchase_orders;
CREATE TABLE purchase_orders (
  id              CHAR(36)      NOT NULL,
  order_number    VARCHAR(50)   NOT NULL,
  supplier_id     CHAR(36)      NOT NULL,
  supplier_name   VARCHAR(255)  NOT NULL DEFAULT '',
  status          ENUM('PENDING','CONFIRMED','REJECTED','DELIVERED','RECEIVED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  total_amount    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  total_quantity  INT           NOT NULL DEFAULT 0,
  title           VARCHAR(255)  NOT NULL DEFAULT '',
  movement_type   VARCHAR(50)   NOT NULL DEFAULT 'Goods Inbound',
  pic_sender      VARCHAR(255)  NOT NULL DEFAULT '',
  tracking_number VARCHAR(100)  NOT NULL DEFAULT '',
  owner_note      TEXT          NULL,
  supplier_note   TEXT          NULL,
  est_arrival     VARCHAR(100)  NOT NULL DEFAULT '',
  total_weight    VARCHAR(50)   NOT NULL DEFAULT '',
  payment_method  ENUM('COD','ABA_KHQR','CASH','NET_TERMS') NOT NULL DEFAULT 'COD',
  payment_status  ENUM('UNPAID','PAID') NOT NULL DEFAULT 'UNPAID',
  paid_at         DATETIME(3)   NULL,
  created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  confirmed_at    DATETIME(3)   NULL,
  delivered_at    DATETIME(3)   NULL,
  received_at     DATETIME(3)   NULL,
  cancelled_at    DATETIME(3)   NULL,
  updated_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_purchase_orders_order_number (order_number),
  KEY idx_purchase_orders_supplier_id (supplier_id),
  KEY idx_purchase_orders_status (status),
  KEY idx_purchase_orders_created_at (created_at),
  CONSTRAINT fk_purchase_orders_supplier
    FOREIGN KEY (supplier_id) REFERENCES suppliers (id)
    ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 5) purchase_order_items
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS purchase_order_items;
CREATE TABLE purchase_order_items (
  id           CHAR(36)      NOT NULL,
  order_id     CHAR(36)      NOT NULL,
  product_id   CHAR(36)      NULL,
  sku          VARCHAR(100)  NOT NULL DEFAULT '',
  product_name VARCHAR(255)  NOT NULL DEFAULT '',
  quantity     INT           NOT NULL DEFAULT 0,
  unit_cost    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  PRIMARY KEY (id),
  KEY idx_purchase_order_items_order_id (order_id),
  KEY idx_purchase_order_items_product_id (product_id),
  CONSTRAINT fk_purchase_order_items_order
    FOREIGN KEY (order_id) REFERENCES purchase_orders (id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT fk_purchase_order_items_product
    FOREIGN KEY (product_id) REFERENCES products (id)
    ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 6) stock_transactions
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS stock_transactions;
CREATE TABLE stock_transactions (
  id                CHAR(36)      NOT NULL,
  product_id        CHAR(36)      NOT NULL,
  sku               VARCHAR(100)  NOT NULL DEFAULT '',
  product_name      VARCHAR(255)  NOT NULL DEFAULT '',
  transaction_type  VARCHAR(50)   NOT NULL,
  quantity_delta    INT           NOT NULL,
  previous_quantity INT           NOT NULL,
  new_quantity      INT           NOT NULL,
  timestamp         DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  note              TEXT          NULL,
  order_id          CHAR(36)      NULL,
  unit_cost         DECIMAL(12,2) NULL,
  PRIMARY KEY (id),
  KEY idx_stock_transactions_product_id (product_id),
  KEY idx_stock_transactions_timestamp (timestamp),
  KEY idx_stock_transactions_order_id (order_id),
  CONSTRAINT fk_stock_transactions_product
    FOREIGN KEY (product_id) REFERENCES products (id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_stock_transactions_order
    FOREIGN KEY (order_id) REFERENCES purchase_orders (id)
    ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 7) partner_connections
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS partner_connections;
CREATE TABLE partner_connections (
  id             CHAR(36) NOT NULL,
  requester_id   CHAR(36) NOT NULL,
  receiver_id    CHAR(36) NOT NULL,
  requester_role ENUM('OWNER','SUPPLIER') NOT NULL,
  receiver_role  ENUM('OWNER','SUPPLIER') NOT NULL,
  status         ENUM('PENDING','ACCEPTED','REJECTED','DISCONNECTED') NOT NULL DEFAULT 'PENDING',
  request_note   TEXT     NULL,
  created_at     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_partner_connections_requester_id (requester_id),
  KEY idx_partner_connections_receiver_id (receiver_id),
  KEY idx_partner_connections_status (status),
  KEY idx_partner_connections_requester_receiver (requester_id, receiver_id),
  CONSTRAINT fk_partner_connections_requester
    FOREIGN KEY (requester_id) REFERENCES users (id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT fk_partner_connections_receiver
    FOREIGN KEY (receiver_id) REFERENCES users (id)
    ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 8) sales_orders
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS sales_orders;
CREATE TABLE sales_orders (
  id                     CHAR(36)      NOT NULL,
  invoice_number         VARCHAR(50)   NOT NULL DEFAULT '',
  customer_name          VARCHAR(255)  NOT NULL DEFAULT '',
  customer_phone         VARCHAR(30)   NOT NULL DEFAULT '',
  total_amount_usd       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  total_amount_khr       BIGINT        NOT NULL DEFAULT 0,
  paid_amount_usd        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  remaining_amount_usd   DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  payment_status         ENUM('PAID','PARTIAL','UNPAID','CANCELLED','PARTIALLY_REFUNDED','REFUNDED') NOT NULL DEFAULT 'UNPAID',
  payment_method         ENUM('ABA_KHQR','CASH','CARD','PAY_LATER','COD','ALIPAY','WECHAT','SPLIT') NOT NULL DEFAULT 'CASH',
  due_date               DATETIME(3)   NULL,
  note                   TEXT          NULL,
  items_summary          TEXT          NULL,
  items_json             JSON          NULL,
  item_count             INT           NOT NULL DEFAULT 0,
  subtotal_usd           DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  discount_type          VARCHAR(20)   NOT NULL DEFAULT 'NONE',
  discount_value         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  discount_amount_usd    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  tax_rate               DECIMAL(5,4)  NOT NULL DEFAULT 0.0000,
  tax_amount_usd         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  split_details          JSON          NULL,
  cancel_reason          TEXT          NULL,
  cancelled_at           DATETIME(3)   NULL,
  refunded_amount_usd    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  refund_issue_type      VARCHAR(100)  NOT NULL DEFAULT '',
  refund_condition_answer TEXT         NULL,
  refund_reason          TEXT          NULL,
  refund_restock_action  VARCHAR(30)   NOT NULL DEFAULT '',
  refund_method          VARCHAR(50)   NOT NULL DEFAULT '',
  refund_proof_image_uri TEXT          NULL,
  returned_items_json    JSON          NULL,
  refunded_at            DATETIME(3)   NULL,
  created_at             DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  settled_at             DATETIME(3)   NULL,
  PRIMARY KEY (id),
  KEY idx_sales_orders_payment_status (payment_status),
  KEY idx_sales_orders_created_at (created_at),
  KEY idx_sales_orders_invoice_number (invoice_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 9) parked_carts
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS parked_carts;
CREATE TABLE parked_carts (
  id               CHAR(36)      NOT NULL,
  label            VARCHAR(255)  NOT NULL DEFAULT '',
  note             TEXT          NULL,
  items_json       JSON          NULL,
  total_amount_usd DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  item_count       INT           NOT NULL DEFAULT 0,
  created_at       DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_parked_carts_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------------
-- 10) supplier_issues
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS supplier_issues;
CREATE TABLE supplier_issues (
  id                     CHAR(36)     NOT NULL,
  issue_code             VARCHAR(50)  NOT NULL DEFAULT '',
  order_id               CHAR(36)     NULL,
  order_number           VARCHAR(50)  NOT NULL DEFAULT '',
  supplier_id            CHAR(36)     NOT NULL,
  supplier_name          VARCHAR(255) NOT NULL DEFAULT '',
  middleman_id           VARCHAR(64)  NOT NULL DEFAULT '',
  middleman_name         VARCHAR(255) NOT NULL DEFAULT '',
  middleman_code         VARCHAR(50)  NOT NULL DEFAULT '',
  issue_type             VARCHAR(100) NOT NULL DEFAULT '',
  severity               ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
  affected_item_name     VARCHAR(255) NOT NULL DEFAULT '',
  affected_quantity      INT          NOT NULL DEFAULT 0,
  description            TEXT         NULL,
  proof_image_uri        TEXT         NULL,
  status                 ENUM('OPEN','ACKNOWLEDGED','REPLACEMENT_SENT','RESOLVED','DISMISSED') NOT NULL DEFAULT 'OPEN',
  supplier_response      TEXT         NULL,
  created_at             DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  resolved_at            DATETIME(3)  NULL,
  updated_at             DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_supplier_issues_supplier_id (supplier_id),
  KEY idx_supplier_issues_middleman_id (middleman_id),
  KEY idx_supplier_issues_order_id (order_id),
  KEY idx_supplier_issues_status (status),
  CONSTRAINT fk_supplier_issues_supplier
    FOREIGN KEY (supplier_id) REFERENCES suppliers (id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_supplier_issues_order
    FOREIGN KEY (order_id) REFERENCES purchase_orders (id)
    ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------------
-- Notes:
-- - Timestamps use DATETIME(3). The Android app stores epoch milliseconds
--   (BIGINT); convert at the API layer or change these columns to BIGINT.
-- - JSON columns (sales_orders.items_json / returned_items_json / split_details,
--   parked_carts.items_json) match the app's current serialized payloads.
-- - For reporting-heavy backends, consider normalizing JSON into child tables
--   (sales_order_items, sales_order_payments, parked_cart_items, etc.).
-- ---------------------------------------------------------------------------
