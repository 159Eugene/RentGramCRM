package com.bestrent.crm

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "companies")
data class CompanyEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String
)

@Entity(
    tableName = "equipment",
    foreignKeys = [ForeignKey(
        entity = CompanyEntity::class,
        parentColumns = ["id"],
        childColumns = ["companyId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class EquipmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val companyId: Int,
    val name: String,
    val purchasePrice: Double,
    val subItems: String = "",
    val color: Long = 0xFF2481CC,
    val isAvailable: Boolean = true   // ← должно быть здесь
)

@Entity(
    tableName = "clients",
    foreignKeys = [ForeignKey(
        entity = CompanyEntity::class,
        parentColumns = ["id"],
        childColumns = ["companyId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ClientEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val companyId: Int,
    val name: String,
    val phone: String,
    val passportSeries: String = "",
    val passportNumber: String = "",
    val address: String = "",
    val notes: String = "",
    val photoPaths: String? = null
)

@Entity(
    tableName = "deals",
    foreignKeys = [ForeignKey(
        entity = CompanyEntity::class,
        parentColumns = ["id"],
        childColumns = ["companyId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class DealEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val companyId: Int,
    val itemName: String,
    val price: Double,
    val startDate: String,
    val returnDate: String,
    val days: Int,
    val clientName: String,
    val isFinished: Int = 0,            // ← Int, а не Boolean
    val status: Int = 1,                // 0=BOOKED, 1=ACTIVE, 3=CLOSED (см. миграцию)
    val itemColor: Long = 0xFF2481CC
)

@Entity(
    tableName = "deal_items",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["companyId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = DealEntity::class,
            parentColumns = ["id"],
            childColumns = ["dealId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = EquipmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["equipmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["companyId"]),
        Index(value = ["dealId"]),
        Index(value = ["equipmentId"])
    ]
)
data class DealItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val companyId: Int,
    val dealId: Int,
    val equipmentId: Int
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["companyId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = DealEntity::class,
            parentColumns = ["id"],
            childColumns = ["dealId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["companyId"]),
        Index(value = ["dealId"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val companyId: Int,
    val dealId: Int,
    val amount: Double,
    val method: String = "cash",
    val paidAt: String,
    val note: String = ""
)

@Entity(
    tableName = "inventory_events",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["companyId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = EquipmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["equipmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["companyId"]),
        Index(value = ["equipmentId"])
    ]
)
data class InventoryEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val companyId: Int,
    val equipmentId: Int,
    val type: String,          // ISSUE, RETURN, BOOK, REPAIR_START, REPAIR_END, WRITE_OFF, LOSS, NOTE
    val at: String,            // dd.MM.yyyy (как и в сделках)
    val note: String = "",
    val dealId: Int? = null
)

data class OpenDealEquipmentRow(
    val dealId: Int,
    val status: Int,
    val startDate: String,
    val returnDate: String,
    val clientName: String,
    val equipmentId: Int
)

@Entity(
    tableName = "expenses",
    foreignKeys = [ForeignKey(
        entity = CompanyEntity::class,
        parentColumns = ["id"],
        childColumns = ["companyId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val companyId: Int,
    val name: String,
    val category: String,
    val amount: Double,
    val date: String
)

@Entity(
    tableName = "expense_categories",
    foreignKeys = [ForeignKey(
        entity = CompanyEntity::class,
        parentColumns = ["id"],
        childColumns = ["companyId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["companyId"])]
)
data class ExpenseCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val companyId: Int,
    val name: String
)

@Dao
interface RentDao {
    @Query("SELECT * FROM companies")
    fun getAllCompanies(): Flow<List<CompanyEntity>>

    @Insert
    suspend fun insertCompany(company: CompanyEntity): Long

    @Delete
    suspend fun deleteCompany(company: CompanyEntity)

    @Query("SELECT * FROM clients WHERE companyId = :companyId")
    fun getClients(companyId: Int): Flow<List<ClientEntity>>

    @Insert
    suspend fun insertClient(client: ClientEntity)

    @Update
    suspend fun updateClient(client: ClientEntity)

    @Delete
    suspend fun deleteClient(client: ClientEntity)

    @Query("SELECT * FROM equipment WHERE companyId = :companyId")
    fun getEquipment(companyId: Int): Flow<List<EquipmentEntity>>

    @Query("SELECT id FROM equipment WHERE companyId = :companyId AND name = :name LIMIT 1")
    suspend fun getEquipmentIdByName(companyId: Int, name: String): Int?

    @Insert
    suspend fun insertEquipment(equipment: EquipmentEntity)

    @Update
    suspend fun updateEquipment(equipment: EquipmentEntity)

    @Delete
    suspend fun deleteEquipment(equipment: EquipmentEntity)

    // Открытые сделки: бронь (0) и активная (1)
    @Query("SELECT * FROM deals WHERE companyId = :companyId AND isFinished = 0 AND status IN (0, 1)")
    fun getOpenDeals(companyId: Int): Flow<List<DealEntity>>

    @Query(
        """
        SELECT d.id AS dealId, d.status AS status, d.startDate AS startDate, d.returnDate AS returnDate,
               d.clientName AS clientName, di.equipmentId AS equipmentId
        FROM deals d
        INNER JOIN deal_items di ON di.dealId = d.id
        WHERE d.companyId = :companyId AND d.isFinished = 0 AND d.status IN (0, 1)
        """
    )
    fun getOpenDealEquipment(companyId: Int): Flow<List<OpenDealEquipmentRow>>

    @Query("SELECT * FROM deals WHERE companyId = :companyId AND isFinished = 0 AND status = 1")
    fun getActiveDeals(companyId: Int): Flow<List<DealEntity>>

    @Query("SELECT * FROM deals WHERE companyId = :companyId AND isFinished = 1")
    fun getFinishedDeals(companyId: Int): Flow<List<DealEntity>>

    @Query("SELECT * FROM deals WHERE companyId = :companyId")
    fun getAllDeals(companyId: Int): Flow<List<DealEntity>>

    @Query("SELECT * FROM deals WHERE id = :dealId LIMIT 1")
    suspend fun getDealById(dealId: Int): DealEntity?

    @Insert
    suspend fun insertDeal(deal: DealEntity): Long

    @Insert
    suspend fun insertDealItem(item: DealItemEntity): Long

    @Query("SELECT equipmentId FROM deal_items WHERE dealId = :dealId LIMIT 1")
    suspend fun getEquipmentIdForDeal(dealId: Int): Int?

    @Delete
    suspend fun deleteDeal(deal: DealEntity)

    @Query("UPDATE deals SET isFinished = 1, status = 3 WHERE id = :dealId")
    suspend fun finishDeal(dealId: Int)

    @Query("UPDATE deals SET status = :status WHERE id = :dealId")
    suspend fun setDealStatus(dealId: Int, status: Int)

    @Query("SELECT * FROM payments WHERE companyId = :companyId AND dealId = :dealId ORDER BY paidAt DESC, id DESC")
    fun getPaymentsForDeal(companyId: Int, dealId: Int): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE companyId = :companyId ORDER BY paidAt DESC, id DESC")
    fun getPayments(companyId: Int): Flow<List<PaymentEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM payments WHERE companyId = :companyId AND dealId = :dealId")
    fun getPaidSumForDeal(companyId: Int, dealId: Int): Flow<Double>

    @Insert
    suspend fun insertPayment(payment: PaymentEntity)

    @Delete
    suspend fun deletePayment(payment: PaymentEntity)

    @Query("SELECT * FROM inventory_events WHERE companyId = :companyId AND equipmentId = :equipmentId ORDER BY id DESC")
    fun getInventoryEvents(companyId: Int, equipmentId: Int): Flow<List<InventoryEventEntity>>

    @Query("SELECT * FROM inventory_events WHERE companyId = :companyId ORDER BY id DESC")
    fun getInventoryEventsForCompany(companyId: Int): Flow<List<InventoryEventEntity>>

    @Insert
    suspend fun insertInventoryEvent(event: InventoryEventEntity)

    @Query("SELECT * FROM expenses WHERE companyId = :companyId")
    fun getExpenses(companyId: Int): Flow<List<ExpenseEntity>>

    @Insert
    suspend fun insertExpense(expense: ExpenseEntity)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("SELECT * FROM expense_categories WHERE companyId = :companyId ORDER BY name ASC")
    fun getExpenseCategories(companyId: Int): Flow<List<ExpenseCategoryEntity>>

    @Insert
    suspend fun insertExpenseCategory(category: ExpenseCategoryEntity)

    @Update
    suspend fun updateExpenseCategory(category: ExpenseCategoryEntity)

    @Delete
    suspend fun deleteExpenseCategory(category: ExpenseCategoryEntity)

    @Update
    suspend fun updateInventoryEvent(event: InventoryEventEntity)

    @Delete
    suspend fun deleteInventoryEvent(event: InventoryEventEntity)
}

@Database(
    entities = [
        CompanyEntity::class,
        ClientEntity::class,
        EquipmentEntity::class,
        DealEntity::class,
        DealItemEntity::class,
        PaymentEntity::class,
        InventoryEventEntity::class,
        ExpenseEntity::class,
        ExpenseCategoryEntity::class
    ],
    version = 12,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rentDao(): RentDao

    companion object {
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Добавляем status в deals (для существующих строк проставим ACTIVE/CLOSED по isFinished)
                db.execSQL("ALTER TABLE deals ADD COLUMN status INTEGER NOT NULL DEFAULT 1")
                db.execSQL("UPDATE deals SET status = CASE WHEN isFinished = 1 THEN 3 ELSE 1 END")

                // Таблица платежей
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS payments (
                      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      companyId INTEGER NOT NULL,
                      dealId INTEGER NOT NULL,
                      amount REAL NOT NULL,
                      method TEXT NOT NULL,
                      paidAt TEXT NOT NULL,
                      note TEXT NOT NULL,
                      FOREIGN KEY(companyId) REFERENCES companies(id) ON DELETE CASCADE,
                      FOREIGN KEY(dealId) REFERENCES deals(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_companyId ON payments(companyId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_dealId ON payments(dealId)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS inventory_events (
                      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      companyId INTEGER NOT NULL,
                      equipmentId INTEGER NOT NULL,
                      type TEXT NOT NULL,
                      at TEXT NOT NULL,
                      note TEXT NOT NULL,
                      dealId INTEGER,
                      FOREIGN KEY(companyId) REFERENCES companies(id) ON DELETE CASCADE,
                      FOREIGN KEY(equipmentId) REFERENCES equipment(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_inventory_events_companyId ON inventory_events(companyId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_inventory_events_equipmentId ON inventory_events(equipmentId)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS deal_items (
                      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      companyId INTEGER NOT NULL,
                      dealId INTEGER NOT NULL,
                      equipmentId INTEGER NOT NULL,
                      FOREIGN KEY(companyId) REFERENCES companies(id) ON DELETE CASCADE,
                      FOREIGN KEY(dealId) REFERENCES deals(id) ON DELETE CASCADE,
                      FOREIGN KEY(equipmentId) REFERENCES equipment(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_deal_items_companyId ON deal_items(companyId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_deal_items_dealId ON deal_items(dealId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_deal_items_equipmentId ON deal_items(equipmentId)")

                // Backfill: привяжем старые сделки к оборудованию по (companyId, itemName) → equipment.id
                db.execSQL(
                    """
                    INSERT INTO deal_items (companyId, dealId, equipmentId)
                    SELECT d.companyId, d.id,
                           (SELECT e.id FROM equipment e WHERE e.companyId = d.companyId AND e.name = d.itemName LIMIT 1)
                    FROM deals d
                    WHERE (SELECT e.id FROM equipment e WHERE e.companyId = d.companyId AND e.name = d.itemName LIMIT 1) IS NOT NULL
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expense_categories (
                      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      companyId INTEGER NOT NULL,
                      name TEXT NOT NULL,
                      FOREIGN KEY(companyId) REFERENCES companies(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expense_categories_companyId ON expense_categories(companyId)")
            }
        }
    }
}