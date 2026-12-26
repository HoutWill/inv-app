package com.example.inventoryapp.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.inventoryapp.data.local.dao.ParkedCartDao
import com.example.inventoryapp.data.local.dao.PartnerConnectionDao
import com.example.inventoryapp.data.local.dao.ProductDao
import com.example.inventoryapp.data.local.dao.PurchaseOrderDao
import com.example.inventoryapp.data.local.dao.SalesOrderDao
import com.example.inventoryapp.data.local.dao.StockTransactionDao
import com.example.inventoryapp.data.local.dao.SupplierDao
import com.example.inventoryapp.data.local.dao.SupplierIssueDao
import com.example.inventoryapp.data.local.dao.UserDao
import com.example.inventoryapp.data.local.entity.ParkedCartEntity
import com.example.inventoryapp.data.local.entity.PartnerConnectionEntity
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderItemEntity
import com.example.inventoryapp.data.local.entity.SalesOrderEntity
import com.example.inventoryapp.data.local.entity.StockTransactionEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.data.local.entity.UserEntity

@Database(
    entities = [
        ProductEntity::class,
        StockTransactionEntity::class,
        UserEntity::class,
        SupplierEntity::class,
        PurchaseOrderEntity::class,
        PurchaseOrderItemEntity::class,
        PartnerConnectionEntity::class,
        SalesOrderEntity::class,
        ParkedCartEntity::class,
        SupplierIssueEntity::class
    ],
    version = 17,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun stockTransactionDao(): StockTransactionDao
    abstract fun userDao(): UserDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseOrderDao(): PurchaseOrderDao
    abstract fun partnerConnectionDao(): PartnerConnectionDao
    abstract fun salesOrderDao(): SalesOrderDao
    abstract fun parkedCartDao(): ParkedCartDao
    abstract fun supplierIssueDao(): SupplierIssueDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `users` (
                        `id` TEXT NOT NULL,
                        `full_name` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `password_hash` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `supplier_id` TEXT,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_users_email` ON `users` (`email`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `supplierId` TEXT")
                db.execSQL("ALTER TABLE `products` ADD COLUMN `reorderQty` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `stock_transactions` ADD COLUMN `orderId` TEXT")
                db.execSQL("ALTER TABLE `stock_transactions` ADD COLUMN `unitCost` REAL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `suppliers` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `contactName` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_orders` (
                        `id` TEXT NOT NULL,
                        `orderNumber` TEXT NOT NULL,
                        `supplierId` TEXT NOT NULL,
                        `supplierName` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `totalQuantity` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `movementType` TEXT NOT NULL,
                        `picSender` TEXT NOT NULL,
                        `trackingNumber` TEXT NOT NULL,
                        `ownerNote` TEXT NOT NULL,
                        `supplierNote` TEXT NOT NULL,
                        `estArrival` TEXT NOT NULL,
                        `totalWeight` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `confirmedAt` INTEGER,
                        `deliveredAt` INTEGER,
                        `receivedAt` INTEGER,
                        `cancelledAt` INTEGER,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_order_items` (
                        `id` TEXT NOT NULL,
                        `orderId` TEXT NOT NULL,
                        `productId` TEXT,
                        `sku` TEXT NOT NULL,
                        `productName` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `unitCost` REAL NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_order_items_orderId` ON `purchase_order_items` (`orderId`)")
            }
        }

        val MIGRATION_6_8 = object : Migration(6, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_6_7.migrate(db)
                MIGRATION_7_8.migrate(db)
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `users` ADD COLUMN `phone_number` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `unique_code` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_phone_number` ON `users` (`phone_number`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_unique_code` ON `users` (`unique_code`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `partner_connections` (
                        `id` TEXT NOT NULL,
                        `requester_id` TEXT NOT NULL,
                        `receiver_id` TEXT NOT NULL,
                        `requester_role` TEXT NOT NULL,
                        `receiver_role` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `request_note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_partner_connections_requester_id` ON `partner_connections` (`requester_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_partner_connections_receiver_id` ON `partner_connections` (`receiver_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_partner_connections_status` ON `partner_connections` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_partner_connections_requester_id_receiver_id` ON `partner_connections` (`requester_id`, `receiver_id`)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_orders` (
                        `id` TEXT NOT NULL,
                        `invoiceNumber` TEXT NOT NULL,
                        `customerName` TEXT NOT NULL,
                        `customerPhone` TEXT NOT NULL DEFAULT '',
                        `totalAmountUsd` REAL NOT NULL,
                        `totalAmountKhr` INTEGER NOT NULL,
                        `paidAmountUsd` REAL NOT NULL DEFAULT 0.0,
                        `remainingAmountUsd` REAL NOT NULL,
                        `paymentStatus` TEXT NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `dueDate` INTEGER,
                        `note` TEXT NOT NULL DEFAULT '',
                        `itemsSummary` TEXT NOT NULL DEFAULT '',
                        `itemCount` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        `settledAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_orders_paymentStatus` ON `sales_orders` (`paymentStatus`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_orders_createdAt` ON `sales_orders` (`createdAt`)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `itemsJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `subtotalUsd` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `discountType` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `discountValue` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `discountAmountUsd` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `taxRate` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `taxAmountUsd` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `splitDetails` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `cancelReason` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `cancelledAt` INTEGER")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `parked_carts` (
                        `id` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `note` TEXT NOT NULL DEFAULT '',
                        `itemsJson` TEXT NOT NULL,
                        `totalAmountUsd` REAL NOT NULL,
                        `itemCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `refundedAmountUsd` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `refundIssueType` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `refundConditionAnswer` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `refundReason` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `refundRestockAction` TEXT NOT NULL DEFAULT 'RESTOCK'")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `refundMethod` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `refundProofImageUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `returnedItemsJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `refundedAt` INTEGER")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `supplier_issues` (
                        `id` TEXT NOT NULL,
                        `issue_code` TEXT NOT NULL,
                        `order_id` TEXT,
                        `order_number` TEXT NOT NULL DEFAULT '',
                        `supplier_id` TEXT NOT NULL,
                        `supplier_name` TEXT NOT NULL,
                        `middleman_id` TEXT NOT NULL DEFAULT 'user_middleman',
                        `middleman_name` TEXT NOT NULL,
                        `middleman_code` TEXT NOT NULL DEFAULT 'MID-1001',
                        `issue_type` TEXT NOT NULL,
                        `severity` TEXT NOT NULL DEFAULT 'HIGH',
                        `affected_item_name` TEXT NOT NULL DEFAULT '',
                        `affected_quantity` INTEGER NOT NULL DEFAULT 0,
                        `description` TEXT NOT NULL,
                        `proof_image_uri` TEXT NOT NULL DEFAULT '',
                        `status` TEXT NOT NULL DEFAULT 'OPEN',
                        `supplier_response` TEXT NOT NULL DEFAULT '',
                        `created_at` INTEGER NOT NULL,
                        `resolved_at` INTEGER,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_issues_supplier_id` ON `supplier_issues` (`supplier_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_issues_middleman_id` ON `supplier_issues` (`middleman_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_issues_order_id` ON `supplier_issues` (`order_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_issues_status` ON `supplier_issues` (`status`)")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `paymentMethod` TEXT NOT NULL DEFAULT 'COD'")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `paymentStatus` TEXT NOT NULL DEFAULT 'UNPAID'")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `paidAt` INTEGER")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `middlemanId` TEXT")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `supplierUserId` TEXT")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `carrierName` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `ownerId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_ownerId` ON `products` (`ownerId`)")
                db.execSQL("ALTER TABLE `stock_transactions` ADD COLUMN `ownerId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_ownerId` ON `stock_transactions` (`ownerId`)")
                db.execSQL("ALTER TABLE `sales_orders` ADD COLUMN `ownerId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_orders_ownerId` ON `sales_orders` (`ownerId`)")
                db.execSQL("ALTER TABLE `parked_carts` ADD COLUMN `ownerId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_parked_carts_ownerId` ON `parked_carts` (`ownerId`)")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `suppliers` ADD COLUMN `ownerId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_ownerId` ON `suppliers` (`ownerId`)")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = try {
                    Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "inventory_database"
                    )
                        .addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_6_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17)
                        .fallbackToDestructiveMigration(true)
                        .build()
                } catch (e: Exception) {
                    Log.e("AppDatabase", "Error building database, falling back to in-memory", e)
                    Room.inMemoryDatabaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java
                    )
                        .fallbackToDestructiveMigration(true)
                        .build()
                }
                INSTANCE = instance
                instance
            }
        }
    }
}
