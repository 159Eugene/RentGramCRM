package com.bestrent.crm

import android.os.Bundle
import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// ==================== СТРУКТУРЫ ДАННЫХ ====================
data class Client(
    val id: Int,
    val name: String,
    val phone: String,
    val passportSeries: String = "",
    val passportNumber: String = "",
    val address: String = "",
    val notes: String = "",
    val rawEntity: ClientEntity? = null
)

data class Deal(
    val id: Int,
    val itemName: String,
    val price: Double,
    val days: Int,
    val startDate: String,
    val returnDate: String,
    val clientName: String,
    val itemColor: Long,
    val status: Int,
    val rawEntity: DealEntity? = null
)

data class SubItem(val name: String, val price: Double, val qty: Int)

enum class StockFilter { ALL, FREE, BOOKED, RENTED, WRITTEN_OFF }

enum class AvailabilityKind { FREE, BOOKED, RENTED, WRITTEN_OFF }

fun dealTotal(price: Double, days: Int): Double = price * days.coerceAtLeast(1)

fun lstr(context: Context, lang: String, @StringRes resId: Int): String {
    val locale = Locale(lang)
    val config = Configuration(context.resources.configuration)
    config.setLocale(locale)
    val localizedContext = context.createConfigurationContext(config)
    return localizedContext.getString(resId)
}

fun List<SubItem>.toDbString() = this.joinToString(";") { "${it.name}|${it.price}|${it.qty}" }

fun String.toSubItems(): List<SubItem> {
    if (this.isBlank()) return emptyList()
    return try {
        this.split(";").mapNotNull {
            val parts = it.split("|")
            if (parts.size == 3) {
                SubItem(parts[0], parts[1].toDoubleOrNull() ?: 0.0, parts[2].toIntOrNull() ?: 1)
            } else null
        }
    } catch (e: Exception) {
        emptyList()
    }
}

fun parseDateFlexible(value: String, primary: DateTimeFormatter): LocalDate? {
    return try {
        LocalDate.parse(value, primary)
    } catch (_: Exception) {
        try {
            LocalDate.parse(value)
        } catch (_: Exception) {
            null
        }
    }
}

// ==================== ЛОКАЛИЗАЦИЯ ====================
fun String.t(lang: String): String {
    val dict = mapOf(
        "en" to mapOf(
            "Склад" to "Stock", "Клиенты" to "Clients", "Календарь" to "Calendar", "Финансы" to "Finances",
            "Динамика" to "Analytics", "Расходы" to "Expenses", "Настройки" to "Settings", "Сохранить" to "Save",
            "Отмена" to "Cancel", "Удалить все" to "Delete All", "Тема" to "Theme", "Язык" to "Language",
            "Темная" to "Dark", "Серая" to "Gray", "Светлая" to "Light", "Фамилия" to "Last Name",
            "Имя" to "First Name", "Отчество" to "Patronymic", "Телефон" to "Phone", "Выручка" to "Revenue",
            "День" to "Day", "Неделя" to "Week", "Месяц" to "Month", "Год" to "Year", "Да" to "Yes",
            "Нет" to "No", "Товар" to "Item", "Название" to "Name", "Цена покупки" to "Purchase Price",
            "Доп. товары" to "Add-ons", "Подтовар" to "Sub-item", "Кол-во" to "Qty", "Выдать" to "Rent out",
            "Цена аренды" to "Rent Price", "Серия" to "Series", "Номер" to "Number", "Клиент" to "Client",
            "Цена" to "Price", "Сделок" to "Deals", "Динамика спроса" to "Demand Dynamics",
            "Окупаемость" to "ROI", "Выберите даты" to "Select Dates", "Выдача" to "Handover",
            "Завершить" to "Complete", "Отменить" to "Cancel", "Удалить" to "Delete", "Цвет товара" to "Color",
            "Выбрать клиента" to "Select Client", "Категория" to "Category", "Сумма" to "Amount",
            "Удалить сделку?" to "Delete Deal?", "Отменить сделку?" to "Cancel Deal?",
            "Завершить сделку?" to "Finish Deal?", "Вы уверены?" to "Are you sure?",
            "Сумма расходов" to "Total Expenses", "Название компании" to "Company Name",
            "Нет данных для анализа" to "No data for analysis", "Компания" to "Company",
            "Удалить клиента?" to "Delete client?", "Удалить товар?" to "Delete item?",
            "Удалить расход?" to "Delete expense?", "Удалить категорию?" to "Delete category?",
            "Редактировать расход" to "Edit expense", "Добавить расход" to "Add expense",
            "Категории расходов" to "Expense categories", "Редактировать категорию" to "Edit category",
            "Редактировать заметку" to "Edit note", "Удалить заметку?" to "Delete note?",
            "Закрыть" to "Close", "Пока нет оплат" to "No payments yet",
            "Все данные этой компании будут удалены." to "All company data will be deleted.",
            "ОК" to "OK", "Добавить оплату (₽)" to "Add payment (₽)",
            "Комментарий (необязательно)" to "Comment (optional)"
        ),
        "es" to mapOf(
            "Склад" to "Almacén", "Клиенты" to "Clientes", "Календарь" to "Calendario", "Финансы" to "Finanzas",
            "Динамика" to "Dinámica", "Расходы" to "Gastos", "Сохранить" to "Guardar", "Отмена" to "Cancelar",
            "Товар" to "Artículo", "Название" to "Nombre", "Цена покупки" to "Precio de compra",
            "Выдать" to "Entregar", "Цена аренды" to "Precio de renta", "Клиент" to "Cliente",
            "Сделок" to "Tratos", "Завершить" to "Completar", "Отменить" to "Cancelar", "Удалить" to "Eliminar",
            "Серия" to "Serie", "Номер" to "Número", "Цена" to "Precio", "Выбрать клиента" to "Seleccionar cliente",
            "Категория" to "Categoría", "Сумма" to "Monto", "Удалить сделку?" to "¿Eliminar trato?",
            "Вы уверены?" to "¿Estás seguro?", "Сумма расходов" to "Total de gastos",
            "Название компании" to "Nombre de la empresa", "Нет данных для анализа" to "Sin datos para analizar",
            "Компания" to "Empresa", "Удалить клиента?" to "¿Eliminar cliente?",
            "Удалить товар?" to "¿Eliminar artículo?", "Удалить расход?" to "¿Eliminar gasto?",
            "Удалить категорию?" to "¿Eliminar categoría?", "Редактировать расход" to "Editar gasto",
            "Добавить расход" to "Agregar gasto", "Категории расходов" to "Categorías de gastos",
            "Редактировать категорию" to "Editar categoría", "Редактировать заметку" to "Editar nota",
            "Удалить заметку?" to "¿Eliminar nota?", "Закрыть" to "Cerrar",
            "Пока нет оплат" to "Aún no hay pagos",
            "Все данные этой компании будут удалены." to "Se eliminarán todos los datos de esta empresa.",
            "ОК" to "OK", "Добавить оплату (₽)" to "Agregar pago (₽)",
            "Комментарий (необязательно)" to "Comentario (opcional)"
        )
    )
    return if (lang == "ru") this else dict[lang]?.get(this) ?: this
}

// ==================== ТРАНСФОРМАЦИЯ ТЕЛЕФОНА ====================
class PhoneVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        var out = "+7"
        if (digits.isNotEmpty()) out += "-" + digits.take(3)
        if (digits.length > 3) out += "-" + digits.substring(3, minOf(6, digits.length))
        if (digits.length > 6) out += "-" + digits.substring(6, minOf(8, digits.length))
        if (digits.length > 8) out += "-" + digits.substring(8, minOf(10, digits.length))

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset == 0) return 2
                if (offset <= 3) return offset + 3
                if (offset <= 6) return offset + 4
                if (offset <= 8) return offset + 5
                return offset + 6
            }

            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 2) return 0
                if (offset <= 6) return offset - 3
                if (offset <= 10) return offset - 4
                if (offset <= 13) return offset - 5
                return offset - 6
            }
        }
        return TransformedText(AnnotatedString(out), offsetMapping)
    }
}

// ==================== MAIN ACTIVITY ====================
class MainActivity : FragmentActivity() {
    private val db by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "rent_db"
        )
            // Важно: без destructive migration, чтобы не терять данные при обновлении схемы
            .addMigrations(
                AppDatabase.MIGRATION_8_9,
                AppDatabase.MIGRATION_9_10,
                AppDatabase.MIGRATION_10_11,
                AppDatabase.MIGRATION_11_12
            )
            // Если у пользователя очень старая версия БД (до v8), лучше сбросить её, чем падать при старте.
            // Для v8 данные сохраняются за счёт MIGRATION_8_9.
            .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5, 6, 7)
            .build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showBiometricPrompt()
    }

    private fun showBiometricPrompt() {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                startApp()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                finish()
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.auth_title))
                .setSubtitle(getString(R.string.auth_subtitle))
                .setNegativeButtonText(getString(R.string.auth_cancel))
                .build()
        )
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun startApp() {
        setContent {
            val context = LocalContext.current
            val prefs = remember {
                context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            }
            val scope = rememberCoroutineScope()
            var currentLang by remember { mutableStateOf(prefs.getString("language", "ru") ?: "ru") }
            var currentTheme by remember { mutableIntStateOf(prefs.getInt("theme", 0)) }

            LaunchedEffect(currentLang) {
                prefs.edit().putString("language", currentLang).apply()
            }
            LaunchedEffect(currentTheme) {
                prefs.edit().putInt("theme", currentTheme).apply()
            }

            var companyToDelete by remember { mutableStateOf<CompanyEntity?>(null) }
            var showAddCompanyDialog by remember { mutableStateOf(false) }
            var showCompanyMenu by remember { mutableStateOf(false) }

            val colorScheme = when (currentTheme) {
                1 -> darkColorScheme(primary = Color(0xFF2481CC), background = Color(0xFF2A2A2A), surface = Color(0xFF333333))
                2 -> lightColorScheme(primary = Color(0xFF2481CC), background = Color(0xFFF5F5F5), surface = Color.White)
                else -> darkColorScheme(primary = Color(0xFF2481CC), background = Color(0xFF121212), surface = Color(0xFF1E1E1E))
            }

            MaterialTheme(colorScheme = colorScheme) {
                val companies by db.rentDao().getAllCompanies().collectAsState(initial = emptyList())
                var currentCompanyId by remember { mutableStateOf<Int?>(null) }
                var showSettings by remember { mutableStateOf(false) }
                val companyTitle = lstr(context, currentLang, R.string.company)
                val tabTitles = listOf(
                    lstr(context, currentLang, R.string.tab_stock),
                    lstr(context, currentLang, R.string.tab_clients),
                    lstr(context, currentLang, R.string.tab_calendar),
                    lstr(context, currentLang, R.string.tab_finances),
                    lstr(context, currentLang, R.string.tab_expenses),
                    lstr(context, currentLang, R.string.tab_analytics)
                )

                if (companies.isEmpty()) {
                    RegistrationScreen(
                        lang = currentLang,
                        isDark = currentTheme != 2,
                        onToggleTheme = { currentTheme = if (currentTheme == 2) 0 else 2 },
                        onSave = { name ->
                            scope.launch { db.rentDao().insertCompany(CompanyEntity(name = name)) }
                        }
                    )
                } else {
                    if (currentCompanyId == null || companies.none { it.id == currentCompanyId }) {
                        currentCompanyId = companies.first().id
                    }
                    val currentCompany = companies.find { it.id == currentCompanyId }

                    val clientsRaw by db.rentDao().getClients(currentCompanyId!!).collectAsState(initial = emptyList())
                    val dealsRaw by db.rentDao().getOpenDeals(currentCompanyId!!).collectAsState(initial = emptyList())
                    val equipRaw by db.rentDao().getEquipment(currentCompanyId!!).collectAsState(initial = emptyList())
                    val finishedRaw by db.rentDao().getFinishedDeals(currentCompanyId!!).collectAsState(initial = emptyList())
                    val allDealsRaw by db.rentDao().getAllDeals(currentCompanyId!!).collectAsState(initial = emptyList())
                    val expensesRaw by db.rentDao().getExpenses(currentCompanyId!!).collectAsState(initial = emptyList())
                    val paymentsRaw by db.rentDao().getPayments(currentCompanyId!!).collectAsState(initial = emptyList())

                    val clients = clientsRaw.map {
                        Client(it.id, it.name, it.phone, it.passportSeries, it.passportNumber, it.address, it.notes, it)
                    }
                    val deals = dealsRaw.map {
                        Deal(it.id, it.itemName, it.price, it.days, it.startDate, it.returnDate, it.clientName, it.itemColor, it.status, it)
                    }

                    var selectedTab by remember { mutableIntStateOf(0) }

                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { showCompanyMenu = true }
                                    ) {
                                        Text(currentCompany?.name ?: companyTitle, fontWeight = FontWeight.Bold)
                                        Icon(Icons.Default.ArrowDropDown, null)
                                    }
                                    DropdownMenu(expanded = showCompanyMenu, onDismissRequest = { showCompanyMenu = false }) {
                                        companies.forEach { comp ->
                                            DropdownMenuItem(
                                                text = {
                                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                                        Text(comp.name, Modifier.weight(1f))
                                                        IconButton(onClick = {
                                                            companyToDelete = comp
                                                            showCompanyMenu = false
                                                        }) {
                                                            Icon(Icons.Default.Delete, null, tint = Color.Red, modifier = Modifier.size(20.dp))
                                                        }
                                                    }
                                                },
                                                onClick = { currentCompanyId = comp.id; showCompanyMenu = false }
                                            )
                                        }
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(lstr(context, currentLang, R.string.add_company_menu), color = Color(0xFF2481CC)) },
                                            onClick = { showAddCompanyDialog = true; showCompanyMenu = false }
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(onClick = { showSettings = true }) {
                                        Icon(Icons.Default.Settings, null)
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            NavigationBar {
                                val icons = listOf(Icons.Default.List, Icons.Default.Person, Icons.Default.DateRange, Icons.Default.AccountBalanceWallet, Icons.Default.ShoppingCart, Icons.Default.Timeline)
                                tabTitles.forEachIndexed { i, t ->
                                    NavigationBarItem(
                                        selected = selectedTab == i,
                                        onClick = { selectedTab = i },
                                        icon = { Icon(icons[i], null) },
                                        label = { Text(t) }
                                    )
                                }
                            }
                        }
                    ) { p ->
                        Box(modifier = Modifier.padding(p)) {
                            when (selectedTab) {
                                0 -> EquipmentScreen(
                                    companyId = currentCompanyId!!,
                                    clients = clients,
                                    deals = deals,
                                    equipment = equipRaw,
                                    finished = finishedRaw,
                                    lang = currentLang,
                                    dao = db.rentDao(),
                                    onAddDeal = { d, equipmentId ->
                                        scope.launch {
                                            val dealId = db.rentDao().insertDeal(d).toInt()
                                            db.rentDao().insertDealItem(
                                                DealItemEntity(
                                                    companyId = currentCompanyId!!,
                                                    dealId = dealId,
                                                    equipmentId = equipmentId
                                                )
                                            )
                                        }
                                    },
                                    onSaveEquip = { e ->
                                        scope.launch {
                                            if (e.id == 0) db.rentDao().insertEquipment(e)
                                            else db.rentDao().updateEquipment(e)
                                        }
                                    },
                                    onDeleteEquip = { e -> scope.launch { db.rentDao().deleteEquipment(e) } }
                                )
                                1 -> ClientsScreen(
                                    companyId = currentCompanyId!!,
                                    clients = clients,
                                    allDeals = allDealsRaw,
                                    lang = currentLang,
                                    onSave = { client ->
                                        scope.launch {
                                            val entity = client.rawEntity?.copy(
                                                name = client.name, phone = client.phone,
                                                passportSeries = client.passportSeries, passportNumber = client.passportNumber,
                                                address = client.address, notes = client.notes
                                            ) ?: ClientEntity(
                                                companyId = currentCompanyId!!,
                                                name = client.name, phone = client.phone,
                                                passportSeries = client.passportSeries, passportNumber = client.passportNumber,
                                                address = client.address, notes = client.notes
                                            )
                                            if (client.id == 0) db.rentDao().insertClient(entity)
                                            else db.rentDao().updateClient(entity)
                                        }
                                    },
                                    onDelete = { c -> scope.launch { c.rawEntity?.let { db.rentDao().deleteClient(it) } } }
                                )
                                2 -> CalendarScreen(
                                    deals, currentLang,
                                    companyId = currentCompanyId!!,
                                    dao = db.rentDao(),
                                    onFinishDeal = { dealId ->
                                        scope.launch {
                                            val ent = db.rentDao().getDealById(dealId)
                                            db.rentDao().finishDeal(dealId)
                                            if (ent != null) {
                                                val equipmentId = db.rentDao().getEquipmentIdForDeal(ent.id)
                                                if (equipmentId != null) {
                                                    db.rentDao().insertInventoryEvent(
                                                        InventoryEventEntity(
                                                            companyId = ent.companyId,
                                                            equipmentId = equipmentId,
                                                            type = "RETURN",
                                                            at = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                                                            note = lstr(context, currentLang, R.string.return_note),
                                                            dealId = ent.id
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onDeleteDeal = { dealEntity -> scope.launch { db.rentDao().deleteDeal(dealEntity) } }
                                )
                                3 -> FinancesScreen(finishedRaw, expensesRaw, paymentsRaw, currentLang)
                                4 -> ExpensesScreen(
                                    currentCompanyId!!, expensesRaw, currentLang,
                                    categories = db.rentDao().getExpenseCategories(currentCompanyId!!).collectAsState(initial = emptyList()).value,
                                    onSave = { ex ->
                                        scope.launch {
                                            if (ex.id == 0) db.rentDao().insertExpense(ex) else db.rentDao().updateExpense(ex)
                                        }
                                    },
                                    onDelete = { ex -> scope.launch { db.rentDao().deleteExpense(ex) } },
                                    onAddCategory = { cat -> scope.launch { db.rentDao().insertExpenseCategory(cat) } },
                                    onUpdateCategory = { cat -> scope.launch { db.rentDao().updateExpenseCategory(cat) } },
                                    onDeleteCategory = { cat -> scope.launch { db.rentDao().deleteExpenseCategory(cat) } }
                                )
                                5 -> DynamicsScreen(
                                    deals = allDealsRaw, expenses = expensesRaw,
                                    lang = currentLang, isDark = currentTheme != 2
                                )
                            }
                        }
                    }
                }

                // --- Диалоги компаний, настроек ---
                if (showAddCompanyDialog) {
                    var newCompName by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { showAddCompanyDialog = false },
                        title = { Text(lstr(context, currentLang, R.string.dialog_new_company)) },
                        text = { OutlinedTextField(value = newCompName, onValueChange = { newCompName = it }, label = { Text(lstr(context, currentLang, R.string.name)) }) },
                        confirmButton = {
                            Button(onClick = {
                                if (newCompName.isNotBlank()) {
                                    scope.launch { db.rentDao().insertCompany(CompanyEntity(name = newCompName)) }
                                    showAddCompanyDialog = false
                                }
                            }) { Text(lstr(context, currentLang, R.string.add)) }
                        },
                        dismissButton = { TextButton(onClick = { showAddCompanyDialog = false }) { Text(lstr(context, currentLang, R.string.cancel)) } }
                    )
                }

                if (companyToDelete != null) {
                    AlertDialog(
                        onDismissRequest = { companyToDelete = null },
                        title = { Text(lstr(context, currentLang, R.string.dialog_delete_company)) },
                        text = { Text(lstr(context, currentLang, R.string.dialog_delete_company_data)) },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val toDel = companyToDelete!!
                                    scope.launch {
                                        db.rentDao().deleteCompany(toDel)
                                        if (currentCompanyId == toDel.id) currentCompanyId = null
                                    }
                                    companyToDelete = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                            ) { Text(lstr(context, currentLang, R.string.delete)) }
                        },
                        dismissButton = { TextButton(onClick = { companyToDelete = null }) { Text(lstr(context, currentLang, R.string.cancel)) } }
                    )
                }

                if (showSettings) {
                    var showDeleteConfirm by remember { mutableStateOf(false) }
                    AlertDialog(
                        onDismissRequest = { showSettings = false },
                        confirmButton = { Button(onClick = { showSettings = false }) { Text(lstr(context, currentLang, R.string.ok)) } },
                        title = { Text(lstr(context, currentLang, R.string.settings)) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(lstr(context, currentLang, R.string.theme), fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = currentTheme == 0, onClick = { currentTheme = 0 }, label = { Text(lstr(context, currentLang, R.string.theme_dark)) })
                                    FilterChip(selected = currentTheme == 1, onClick = { currentTheme = 1 }, label = { Text(lstr(context, currentLang, R.string.theme_gray)) })
                                    FilterChip(selected = currentTheme == 2, onClick = { currentTheme = 2 }, label = { Text(lstr(context, currentLang, R.string.theme_light)) })
                                }
                                Text(lstr(context, currentLang, R.string.language), fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val langs = listOf("ru" to "Рус", "en" to "Eng", "es" to "Esp")
                                    langs.forEach { l ->
                                        FilterChip(selected = currentLang == l.first, onClick = { currentLang = l.first }, label = { Text(l.second) })
                                    }
                                }
                                Button(
                                    onClick = { showDeleteConfirm = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                                ) { Text(lstr(context, currentLang, R.string.delete_all)) }
                            }
                        }
                    )
                    if (showDeleteConfirm) {
                        AlertDialog(
                            onDismissRequest = { showDeleteConfirm = false },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        scope.launch(Dispatchers.IO) { db.clearAllTables() }
                                        showDeleteConfirm = false
                                        showSettings = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                                ) { Text(lstr(context, currentLang, R.string.yes)) }
                            },
                            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(lstr(context, currentLang, R.string.no)) } },
                            title = { Text(lstr(context, currentLang, R.string.delete_all)) },
                            text = { Text(lstr(context, currentLang, R.string.are_you_sure)) }
                        )
                    }
                }
            }
        }
    }
}
// ==================== СКЛАД ====================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipmentScreen(
    companyId: Int,
    clients: List<Client>,
    deals: List<Deal>,
    equipment: List<EquipmentEntity>,
    finished: List<DealEntity>,
    lang: String,
    dao: RentDao,
    onAddDeal: (DealEntity, Int) -> Unit,
    onSaveEquip: (EquipmentEntity) -> Unit,
    onDeleteEquip: (EquipmentEntity) -> Unit
) {
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onBackground
    var editingEquip by remember { mutableStateOf<EquipmentEntity?>(null) }
    var rentItem by remember { mutableStateOf<EquipmentEntity?>(null) }
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    var colorPickingEquip by remember { mutableStateOf<EquipmentEntity?>(null) }
    val focusManager = LocalFocusManager.current
    val today = LocalDate.now()
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var historyEquip by remember { mutableStateOf<EquipmentEntity?>(null) }
    var equipmentToDelete by remember { mutableStateOf<EquipmentEntity?>(null) }

    var stockFilter by remember { mutableStateOf(StockFilter.ALL) }
    val openDealEquipment by dao.getOpenDealEquipment(companyId).collectAsState(initial = emptyList())

    data class ItemAvailability(
        val kind: AvailabilityKind,
        val label: String,
        val color: Color,
        val nextDateText: String? = null,
        val dealId: Int? = null,
        val dealSubtitle: String? = null
    )

    fun availabilityFor(equipmentId: Int): ItemAvailability {
        val openForItem = openDealEquipment.filter { it.equipmentId == equipmentId && it.status in listOf(0, 1) }

        val activeNow = openForItem
            .filter { it.status == 1 }
            .mapNotNull { row ->
                try {
                    val s = LocalDate.parse(row.startDate, fmt)
                    val e = LocalDate.parse(row.returnDate, fmt)
                    if (!today.isBefore(s) && !today.isAfter(e)) Triple(row, s, e) else null
                } catch (_: Exception) {
                    null
                }
            }
            .minByOrNull { it.third }

        if (activeNow != null) {
            return ItemAvailability(
                kind = AvailabilityKind.RENTED,
                label = lstr(context, lang, R.string.in_rent),
                color = Color(0xFF43A047),
                nextDateText = "${lstr(context, lang, R.string.until)} ${activeNow.third.format(fmt)}",
                dealId = activeNow.first.dealId,
                dealSubtitle = "${activeNow.first.clientName} • ${activeNow.second.format(fmt)} — ${activeNow.third.format(fmt)}"
            )
        }

        val nextBookedOrActive = openForItem
            .mapNotNull { row ->
                try {
                    val s = LocalDate.parse(row.startDate, fmt)
                    val e = LocalDate.parse(row.returnDate, fmt)
                    Triple(row, s, e)
                } catch (_: Exception) {
                    null
                }
            }
            .filter { (_, _, e) -> !e.isBefore(today) } // актуальные (сегодня и дальше)
            .minByOrNull { (_, s, _) -> s }

        if (nextBookedOrActive != null && nextBookedOrActive.first.status == 0) {
            return ItemAvailability(
                kind = AvailabilityKind.BOOKED,
                label = lstr(context, lang, R.string.booking),
                color = Color(0xFFFFB300),
                nextDateText = "${nextBookedOrActive.second.format(fmt)} — ${nextBookedOrActive.third.format(fmt)}",
                dealId = nextBookedOrActive.first.dealId,
                dealSubtitle = "${nextBookedOrActive.first.clientName} • ${nextBookedOrActive.second.format(fmt)} — ${nextBookedOrActive.third.format(fmt)}"
            )
        }

        return ItemAvailability(
            kind = AvailabilityKind.FREE,
            label = lstr(context, lang, R.string.free),
            color = Color(0xFF1976D2)
        )
    }

    Column(Modifier
        .fillMaxSize()
        .padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(lstr(context, lang, R.string.stock), style = MaterialTheme.typography.headlineSmall, color = textColor)
            IconButton(onClick = {
                editingEquip = EquipmentEntity(
                    companyId = companyId,
                    name = "",
                    purchasePrice = 0.0
                )
            }) { Icon(Icons.Default.AddCircle, null) }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) },
            label = { Text(lstr(context, lang, R.string.search)) }
        )

        val allInvEvents by dao.getInventoryEventsForCompany(companyId).collectAsState(initial = emptyList())
        val writtenOffIds = remember(allInvEvents) {
            // если последнее "терминальное" событие по товару = WRITE_OFF/LOSS, считаем товар списанным
            val terminal = setOf("WRITE_OFF", "LOSS")
            val lastByEq = allInvEvents
                .asSequence()
                .filter { it.type in terminal }
                .groupBy { it.equipmentId }
                .mapValues { (_, evs) -> evs.maxByOrNull { it.id } }
            lastByEq.filterValues { it != null }.keys
        }

        val availabilityCache = remember(openDealEquipment, equipment, lang, writtenOffIds) {
            equipment.associate { eq ->
                if (writtenOffIds.contains(eq.id)) {
                    eq.id to ItemAvailability(
                        kind = AvailabilityKind.WRITTEN_OFF,
                        label = lstr(context, lang, R.string.written_off),
                        color = Color(0xFF9E9E9E)
                    )
                } else {
                    eq.id to availabilityFor(eq.id)
                }
            }
        }
        val counts = remember(availabilityCache) {
            val vals = availabilityCache.values
            val free = vals.count { it.kind == AvailabilityKind.FREE }
            val booked = vals.count { it.kind == AvailabilityKind.BOOKED }
            val rented = vals.count { it.kind == AvailabilityKind.RENTED }
            val writtenOff = vals.count { it.kind == AvailabilityKind.WRITTEN_OFF }
            intArrayOf(free, booked, rented, writtenOff)
        }
        val cntFree = counts[0]
        val cntBooked = counts[1]
        val cntRented = counts[2]
        val cntWrittenOff = counts[3]

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = stockFilter == StockFilter.ALL,
                onClick = { stockFilter = StockFilter.ALL },
                label = { Text(lstr(context, lang, R.string.all)) }
            )
            FilterChip(
                selected = stockFilter == StockFilter.FREE,
                onClick = { stockFilter = StockFilter.FREE },
                label = { Text("${lstr(context, lang, R.string.free)} ($cntFree)") }
            )
            FilterChip(
                selected = stockFilter == StockFilter.BOOKED,
                onClick = { stockFilter = StockFilter.BOOKED },
                label = { Text("${lstr(context, lang, R.string.booking)} ($cntBooked)") }
            )
            FilterChip(
                selected = stockFilter == StockFilter.RENTED,
                onClick = { stockFilter = StockFilter.RENTED },
                label = { Text("${lstr(context, lang, R.string.in_rent)} ($cntRented)") }
            )
            FilterChip(
                selected = stockFilter == StockFilter.WRITTEN_OFF,
                onClick = { stockFilter = StockFilter.WRITTEN_OFF },
                label = { Text("${lstr(context, lang, R.string.written_off)} ($cntWrittenOff)") }
            )
        }

        val filteredEquipment = remember(equipment, availabilityCache, searchQuery, stockFilter, lang) {
            equipment
                .asSequence()
                .filter { it.name.contains(searchQuery, ignoreCase = true) }
                .filter { eq ->
                    val a = availabilityCache[eq.id] ?: return@filter true
                    when (stockFilter) {
                        StockFilter.ALL -> true
                        StockFilter.FREE -> a.kind == AvailabilityKind.FREE
                        StockFilter.BOOKED -> a.kind == AvailabilityKind.BOOKED
                        StockFilter.RENTED -> a.kind == AvailabilityKind.RENTED
                        StockFilter.WRITTEN_OFF -> a.kind == AvailabilityKind.WRITTEN_OFF
                    }
                }
                .toList()
        }

        LazyColumn {
            items(filteredEquipment) { item ->
                val income = (
                    deals.filter { it.itemName == item.name }.sumOf { dealTotal(it.price, it.days) } +
                        finished.filter { it.itemName == item.name }.sumOf { dealTotal(it.price, it.days) }
                    )
                val subItemsList = item.subItems.toSubItems()
                val totalCost = item.purchasePrice + subItemsList.sumOf { it.price * it.qty }
                val availability = availabilityCache[item.id] ?: availabilityFor(item.id)

                val isWrittenOff = availability.kind == AvailabilityKind.WRITTEN_OFF
                Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable(enabled = !isWrittenOff) { rentItem = item }
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (item.color == 0L) Color.Gray else Color(item.color))
                                .clickable { colorPickingEquip = item }
                                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.Bold)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    availability.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = availability.color
                                )
                                availability.nextDateText?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f))
                                }
                            }
                            availability.dealSubtitle?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f))
                            }
                            Text(
                                "Окупаемость".t(lang) + ": ${income.toInt()}/${totalCost.toInt()} ₽",
                                style = MaterialTheme.typography.bodySmall
                            )
                            LinearProgressIndicator(
                                progress = {
                                    if (totalCost > 0) (income / totalCost).toFloat()
                                        .coerceIn(0f, 1f) else 0f
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .clip(CircleShape),
                                color = if (item.color == 0L) MaterialTheme.colorScheme.primary else Color(
                                    item.color
                                )
                            )
                        }
                        IconButton(onClick = { editingEquip = item }) {
                            Icon(Icons.Default.Edit, null)
                        }
                        IconButton(onClick = { historyEquip = item }) {
                            Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        if (availability.dealId != null) {
                            when (availability.kind) {
                                AvailabilityKind.BOOKED -> {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                val d = dao.getDealById(availability.dealId)
                                                dao.setDealStatus(availability.dealId, 1)
                                                if (d != null) {
                                                    val equipmentId = dao.getEquipmentIdForDeal(d.id)
                                                    if (equipmentId != null) {
                                                        dao.insertInventoryEvent(
                                                            InventoryEventEntity(
                                                                companyId = d.companyId,
                                                                equipmentId = equipmentId,
                                                                type = "ISSUE",
                                                                at = LocalDate.now().format(fmt),
                                                                note = "Выдано по брони".t(lang),
                                                                dealId = d.id
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF43A047))
                                    }
                                }
                                AvailabilityKind.RENTED -> {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                val d = dao.getDealById(availability.dealId)
                                                dao.finishDeal(availability.dealId)
                                                if (d != null) {
                                                    val equipmentId = dao.getEquipmentIdForDeal(d.id)
                                                    if (equipmentId != null) {
                                                        dao.insertInventoryEvent(
                                                            InventoryEventEntity(
                                                                companyId = d.companyId,
                                                                equipmentId = equipmentId,
                                                                type = "RETURN",
                                                                at = LocalDate.now().format(fmt),
                                                                note = "Возврат".t(lang),
                                                                dealId = d.id
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF43A047))
                                    }
                                }
                                AvailabilityKind.FREE, AvailabilityKind.WRITTEN_OFF -> Unit
                            }
                        }
                        IconButton(onClick = { equipmentToDelete = item }) {
                            Icon(Icons.Default.Delete, null, tint = Color.Red)
                        }
                    }
                }
            }
        }
    }

    if (historyEquip != null) {
        val eq = historyEquip!!
        val events by dao.getInventoryEvents(companyId = companyId, equipmentId = eq.id)
            .collectAsState(initial = emptyList())
        var noteText by remember { mutableStateOf("") }
        var noteToEdit by remember { mutableStateOf<InventoryEventEntity?>(null) }
        var noteToDelete by remember { mutableStateOf<InventoryEventEntity?>(null) }

        AlertDialog(
            onDismissRequest = { historyEquip = null },
            title = { Text("История".t(lang) + ": ${eq.name}") },
            confirmButton = {
                TextButton(onClick = { historyEquip = null }) { Text("Закрыть".t(lang)) }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    dao.insertInventoryEvent(
                                        InventoryEventEntity(
                                            companyId = companyId,
                                            equipmentId = eq.id,
                                            type = "REPAIR_START",
                                            at = LocalDate.now().format(fmt),
                                            note = "Ремонт начат".t(lang)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("В ремонт".t(lang)) }
                        Button(
                            onClick = {
                                scope.launch {
                                    dao.insertInventoryEvent(
                                        InventoryEventEntity(
                                            companyId = companyId,
                                            equipmentId = eq.id,
                                            type = "REPAIR_END",
                                            at = LocalDate.now().format(fmt),
                                            note = "Ремонт завершен".t(lang)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Из ремонта".t(lang)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    dao.insertInventoryEvent(
                                        InventoryEventEntity(
                                            companyId = companyId,
                                            equipmentId = eq.id,
                                            type = "WRITE_OFF",
                                            at = LocalDate.now().format(fmt),
                                            note = "Списание".t(lang)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9E9E9E))
                        ) { Text("Списать".t(lang)) }
                        Button(
                            onClick = {
                                scope.launch {
                                    dao.insertInventoryEvent(
                                        InventoryEventEntity(
                                            companyId = companyId,
                                            equipmentId = eq.id,
                                            type = "LOSS",
                                            at = LocalDate.now().format(fmt),
                                            note = "Утеря".t(lang)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF757575))
                        ) { Text("Утеряно".t(lang)) }
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Заметка".t(lang)) }
                    )
                    Button(
                        onClick = {
                            val t = noteText.trim()
                            if (t.isNotEmpty()) {
                                scope.launch {
                                    dao.insertInventoryEvent(
                                        InventoryEventEntity(
                                            companyId = companyId,
                                            equipmentId = eq.id,
                                            type = "NOTE",
                                            at = LocalDate.now().format(fmt),
                                            note = t
                                        )
                                    )
                                }
                                noteText = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Добавить".t(lang)) }

                    HorizontalDivider()
                    if (events.isEmpty()) {
                        Text("Пока нет событий".t(lang), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Column(Modifier.heightIn(max = 260.dp)) {
                            LazyColumn {
                                items(events) { ev ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${ev.at} • ${ev.type}", fontWeight = FontWeight.Bold)
                                            if (ev.note.isNotBlank()) {
                                                Text(ev.note, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        if (ev.type == "NOTE") {
                                            Row {
                                                IconButton(onClick = { noteToEdit = ev }) {
                                                    Icon(Icons.Default.Edit, null, tint = Color.Gray)
                                                }
                                                IconButton(onClick = { noteToDelete = ev }) {
                                                    Icon(Icons.Default.Delete, null, tint = Color.Red.copy(alpha = 0.7f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )

        if (noteToEdit != null) {
            var editText by remember(noteToEdit?.id) { mutableStateOf(noteToEdit?.note.orEmpty()) }
            AlertDialog(
                onDismissRequest = { noteToEdit = null },
                title = { Text("Редактировать заметку".t(lang)) },
                confirmButton = {
                    Button(onClick = {
                        val target = noteToEdit
                        val updated = editText.trim()
                        if (target != null && updated.isNotBlank()) {
                            scope.launch { dao.updateInventoryEvent(target.copy(note = updated)) }
                        }
                        noteToEdit = null
                    }) { Text("Сохранить".t(lang)) }
                },
                dismissButton = { TextButton(onClick = { noteToEdit = null }) { Text("Отмена".t(lang)) } },
                text = {
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            )
        }

        if (noteToDelete != null) {
            AlertDialog(
                onDismissRequest = { noteToDelete = null },
                title = { Text("Удалить заметку?".t(lang)) },
                text = { Text("Вы уверены?".t(lang)) },
                confirmButton = {
                    Button(
                        onClick = {
                            noteToDelete?.let { target -> scope.launch { dao.deleteInventoryEvent(target) } }
                            noteToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                    ) { Text("Удалить".t(lang)) }
                },
                dismissButton = { TextButton(onClick = { noteToDelete = null }) { Text("Отмена".t(lang)) } }
            )
        }
    }

    if (equipmentToDelete != null) {
        AlertDialog(
            onDismissRequest = { equipmentToDelete = null },
            title = { Text("Удалить товар?".t(lang)) },
            text = { Text("Вы уверены?".t(lang)) },
            confirmButton = {
                Button(
                    onClick = {
                        equipmentToDelete?.let(onDeleteEquip)
                        equipmentToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) { Text("Удалить".t(lang)) }
            },
            dismissButton = { TextButton(onClick = { equipmentToDelete = null }) { Text("Отмена".t(lang)) } }
        )
    }

    if (colorPickingEquip != null) {
        AlertDialog(
            onDismissRequest = { colorPickingEquip = null },
            title = { Text("Цвет товара".t(lang)) },
            text = {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                    listOf(
                        0xFF2481CC,
                        0xFFE53935,
                        0xFF43A047,
                        0xFFFFB300,
                        0xFF8E24AA,
                        0L
                    ).forEach { col ->
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (col == 0L) Color.Gray else Color(col))
                                .clickable {
                                    onSaveEquip(colorPickingEquip!!.copy(color = col))
                                    colorPickingEquip = null
                                }
                        )
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (editingEquip != null) {
        var n by remember { mutableStateOf(editingEquip!!.name) }
        var p by remember {
            mutableStateOf(
                if (editingEquip!!.purchasePrice == 0.0) "" else editingEquip!!.purchasePrice.toString()
            )
        }
        var c by remember { mutableLongStateOf(editingEquip!!.color) }
        val subs = remember {
            mutableStateListOf<SubItem>().apply { addAll(editingEquip!!.subItems.toSubItems()) }
        }
        var showSubDialog by remember { mutableStateOf(false) }
        var editingSubIndex by remember { mutableIntStateOf(-1) }

        AlertDialog(
            onDismissRequest = { editingEquip = null },
            confirmButton = {
                Button(onClick = {
                    onSaveEquip(
                        editingEquip!!.copy(
                            name = n,
                            purchasePrice = p.toDoubleOrNull() ?: 0.0,
                            subItems = subs.toList().toDbString(),
                            color = c
                        )
                    )
                    editingEquip = null
                }) { Text("Сохранить".t(lang)) }
            },
            dismissButton = { TextButton(onClick = { editingEquip = null }) { Text("Отмена".t(lang)) } },
            title = { Text("Товар".t(lang)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = n,
                        onValueChange = { n = it },
                        label = { Text("Название".t(lang)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                    )
                    OutlinedTextField(
                        value = p,
                        onValueChange = { p = it },
                        label = { Text("Цена покупки".t(lang)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        Arrangement.SpaceBetween,
                        Alignment.CenterVertically
                    ) {
                        Text("Доп. товары".t(lang), fontWeight = FontWeight.Bold)
                        IconButton(onClick = {
                            editingSubIndex = -1
                            showSubDialog = true
                        }) { Icon(Icons.Default.Add, null) }
                    }
                    LazyColumn(Modifier.heightIn(max = 150.dp)) {
                        itemsIndexed(subs) { index, sub ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "• ${sub.name}",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                IconButton(
                                    onClick = { editingSubIndex = index; showSubDialog = true },
                                    Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { subs.removeAt(index) },
                                    Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        null,
                                        Modifier.size(16.dp),
                                        tint = Color.Red
                                    )
                                }
                            }
                        }
                    }
                }
            }
        )

        if (showSubDialog) {
            var sN by remember {
                mutableStateOf(
                    if (editingSubIndex != -1) subs[editingSubIndex].name else ""
                )
            }
            var sP by remember {
                mutableStateOf(
                    if (editingSubIndex != -1) subs[editingSubIndex].price.toInt().toString() else ""
                )
            }
            var sQ by remember {
                mutableStateOf(
                    if (editingSubIndex != -1) subs[editingSubIndex].qty.toString() else "1"
                )
            }

            AlertDialog(
                onDismissRequest = { showSubDialog = false },
                confirmButton = {
                    Button(onClick = {
                        val price = sP.toDoubleOrNull() ?: 0.0
                        val qty = sQ.toIntOrNull() ?: 1
                        if (sN.isNotBlank() && price > 0) {
                            val newSubItem = SubItem(sN, price, qty)
                            if (editingSubIndex != -1) {
                                subs[editingSubIndex] = newSubItem
                            } else {
                                subs.add(newSubItem)
                            }
                        }
                        showSubDialog = false
                    }) { Text("Сохранить".t(lang)) }
                },
                dismissButton = {
                    TextButton(onClick = { showSubDialog = false }) {
                        Text("Отмена".t(lang))
                    }
                },
                title = { Text("Подтовар".t(lang)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sN,
                            onValueChange = { sN = it },
                            label = { Text("Название".t(lang)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = {
                                focusManager.moveFocus(FocusDirection.Next)
                            })
                        )
                        OutlinedTextField(
                            value = sP,
                            onValueChange = { sP = it.filter { it.isDigit() } },
                            label = { Text("Цена".t(lang)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(onNext = {
                                focusManager.moveFocus(FocusDirection.Next)
                            })
                        )
                        OutlinedTextField(
                            value = sQ,
                            onValueChange = { sQ = it.filter { it.isDigit() } },
                            label = { Text("Кол-во".t(lang)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                        )
                    }
                }
            )
        }
    }

    if (rentItem != null) {
        var price by remember { mutableStateOf("") }
        var client by remember { mutableStateOf(clients.firstOrNull()) }
        var startD by remember { mutableStateOf(LocalDate.now()) }
        var endD by remember { mutableStateOf(LocalDate.now().plusDays(1)) }
        var showP by remember { mutableStateOf(false) }
        var asBooking by remember { mutableStateOf(false) }
        var conflictText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { rentItem = null },
            title = {
                Text((if (asBooking) "Забронировать" else "Выдать").t(lang) + ": ${rentItem!!.name}")
            },
            confirmButton = {
                Button(onClick = {
                    val currentItem = rentItem ?: return@Button
                    // Проверка конфликта по датам среди открытых сделок (бронь/активные) по этому itemName
                    conflictText = null
                    val newStart = startD
                    val newEnd = endD
                    val hasConflict = openDealEquipment.any { ex ->
                        if (ex.equipmentId != currentItem.id) return@any false
                        if (ex.status !in listOf(0, 1)) return@any false
                        try {
                            val s = LocalDate.parse(ex.startDate, fmt)
                            val e = LocalDate.parse(ex.returnDate, fmt)
                            // пересечение интервалов
                            !(newEnd.isBefore(s) || newStart.isAfter(e))
                        } catch (_: Exception) {
                            false
                        }
                    }
                    if (hasConflict) {
                        conflictText = "Конфликт: товар уже занят на выбранные даты".t(lang)
                        return@Button
                    }

                    onAddDeal(
                        DealEntity(
                            companyId = companyId,
                            itemName = currentItem.name,
                            price = price.toDoubleOrNull() ?: 0.0,
                            startDate = startD.format(fmt),
                            returnDate = endD.format(fmt),
                            days = ChronoUnit.DAYS.between(startD, endD).toInt().coerceAtLeast(1),
                            clientName = client?.name ?: "???",
                            itemColor = currentItem.color,
                            isFinished = 0,
                            status = if (asBooking) 0 else 1
                        ),
                        currentItem.id
                    )
                    // История склада (пока что по связи через equipment.name)
                    scope.launch {
                        dao.insertInventoryEvent(
                            InventoryEventEntity(
                                companyId = companyId,
                                equipmentId = currentItem.id,
                                type = if (asBooking) "BOOK" else "ISSUE",
                                at = startD.format(fmt),
                                note = if (asBooking) "Создана бронь".t(lang) else "Выдано".t(lang)
                            )
                        )
                    }
                    rentItem = null
                }) { Text("ОК".t(lang)) }
            },
            dismissButton = { TextButton(onClick = { rentItem = null }) { Text("Отмена".t(lang)) } },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !asBooking,
                            onClick = { asBooking = false },
                            label = { Text("Выдать".t(lang)) }
                        )
                        FilterChip(
                            selected = asBooking,
                            onClick = { asBooking = true },
                            label = { Text("Бронь".t(lang)) }
                        )
                    }
                    conflictText?.let {
                        Text(it, color = Color(0xFFEF5350), fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Цена аренды".t(lang)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                    )
                    Text("Клиент".t(lang), fontWeight = FontWeight.Bold)
                    Box {
                        var expanded by remember { mutableStateOf(false) }
                        OutlinedButton(onClick = { expanded = true }, Modifier.fillMaxWidth()) {
                            Text(client?.name ?: "Выбрать клиента".t(lang))
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            clients.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = { client = c; expanded = false }
                                )
                            }
                        }
                    }
                    OutlinedButton(onClick = { showP = true }, Modifier.fillMaxWidth()) {
                        Text("${startD.format(fmt)} — ${endD.format(fmt)}")
                    }
                }
            }
        )

        if (showP) {
            val datePickerState = rememberDateRangePickerState()
            DatePickerDialog(
                onDismissRequest = { showP = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedStartDateMillis?.let {
                            startD = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                        }
                        datePickerState.selectedEndDateMillis?.let {
                            endD = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                        }
                        showP = false
                    }) { Text("ОК".t(lang)) }
                }
            ) {
                DateRangePicker(state = datePickerState, modifier = Modifier.height(400.dp))
            }
        }
    }
}

// ==================== КЛИЕНТЫ ====================
@Composable
fun ClientsScreen(
    companyId: Int,
    clients: List<Client>,
    allDeals: List<DealEntity>,
    lang: String,
    onSave: (Client) -> Unit,
    onDelete: (Client) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedClientForHistory by remember { mutableStateOf<Client?>(null) }

    val filteredClients = clients.filter {
        it.name.contains(searchQuery, ignoreCase = true) || it.phone.contains(searchQuery)
    }

    var edit by remember { mutableStateOf<Client?>(null) }
    var clientToDelete by remember { mutableStateOf<Client?>(null) }
    val focusManager = LocalFocusManager.current

    Column(Modifier
        .fillMaxSize()
        .padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(lstr(context, lang, R.string.clients), style = MaterialTheme.typography.headlineSmall)
            IconButton(onClick = { edit = Client(0, "", "") }) {
                Icon(Icons.Default.AddCircle, null)
            }
        }
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(lstr(context, lang, R.string.search)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(filteredClients) { client ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { selectedClientForHistory = client }
                ) {
                    ListItem(
                        headlineContent = { Text(client.name) },
                        supportingContent = {
                            val formattedPhone = if (client.phone.isNotEmpty()) {
                                PhoneVisualTransformation().filter(AnnotatedString(client.phone)).text.text
                            } else {
                                client.phone
                            }
                            Text(formattedPhone)
                        },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { edit = client }) {
                                    Icon(Icons.Default.Edit, null, tint = Color.Gray)
                                }
                                IconButton(onClick = { clientToDelete = client }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        null,
                                        tint = Color.Red.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    if (clientToDelete != null) {
        AlertDialog(
            onDismissRequest = { clientToDelete = null },
            title = { Text(lstr(context, lang, R.string.delete_client)) },
            text = { Text(lstr(context, lang, R.string.are_you_sure)) },
            confirmButton = {
                Button(
                    onClick = {
                        clientToDelete?.let(onDelete)
                        clientToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) { Text(lstr(context, lang, R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { clientToDelete = null }) { Text(lstr(context, lang, R.string.cancel)) } }
        )
    }

    if (edit != null) {
        val nameParts = edit!!.name.split(" ")
        var lName by remember { mutableStateOf(nameParts.getOrElse(0) { "" }) }
        var fName by remember { mutableStateOf(nameParts.getOrElse(1) { "" }) }
        var mName by remember { mutableStateOf(nameParts.getOrElse(2) { "" }) }
        var ph by remember { mutableStateOf(edit!!.phone) }
        var s by remember { mutableStateOf(edit!!.passportSeries) }
        var num by remember { mutableStateOf(edit!!.passportNumber) }

        AlertDialog(
            onDismissRequest = { edit = null },
            confirmButton = {
                Button(onClick = {
                    val fullName = listOf(lName, fName, mName).filter { it.isNotBlank() }.joinToString(" ")
                    val clientId = edit?.id ?: 0
                    val entity = ClientEntity(
                        id = clientId,
                        companyId = companyId,
                        name = fullName,
                        phone = ph,
                        passportSeries = s,
                        passportNumber = num,
                        address = edit?.address ?: "",
                        notes = edit?.notes ?: ""
                    )
                    onSave(
                        Client(
                            id = clientId,
                            name = fullName,
                            phone = ph,
                            passportSeries = s,
                            passportNumber = num,
                            address = edit?.address ?: "",
                            notes = edit?.notes ?: "",
                            rawEntity = entity
                        )
                    )
                    edit = null
                }) { Text(lstr(context, lang, R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { edit = null }) { Text(lstr(context, lang, R.string.cancel)) }
            },
            title = { Text(lstr(context, lang, R.string.clients)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lName,
                        onValueChange = { lName = it },
                        label = { Text(lstr(context, lang, R.string.last_name)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                    )
                    OutlinedTextField(
                        value = fName,
                        onValueChange = { fName = it },
                        label = { Text(lstr(context, lang, R.string.first_name)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                    )
                    OutlinedTextField(
                        value = mName,
                        onValueChange = { mName = it },
                        label = { Text(lstr(context, lang, R.string.middle_name)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                    )
                    OutlinedTextField(
                        value = ph,
                        onValueChange = { input -> ph = input.filter { it.isDigit() }.take(10) },
                        label = { Text(lstr(context, lang, R.string.phone)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PhoneVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = s,
                            onValueChange = { input -> if (input.length <= 4) s = input },
                            label = { Text(lstr(context, lang, R.string.series)) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                        )
                        OutlinedTextField(
                            value = num,
                            onValueChange = { input -> if (input.length <= 6) num = input },
                            label = { Text(lstr(context, lang, R.string.number)) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                        )
                    }
                }
            }
        )
    }

    if (selectedClientForHistory != null) {
        val history = allDeals.filter { it.clientName == selectedClientForHistory!!.name }
        AlertDialog(
            onDismissRequest = { selectedClientForHistory = null },
            title = { Text(lstr(context, lang, R.string.history) + ": ${selectedClientForHistory?.name}") },
            confirmButton = {
                TextButton(onClick = { selectedClientForHistory = null }) { Text(lstr(context, lang, R.string.close)) }
            },
            text = {
                Column(Modifier.heightIn(max = 300.dp)) {
                    Text(
                        lstr(context, lang, R.string.deal_history),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    if (history.isEmpty()) {
                        Text(lstr(context, lang, R.string.no_deals))
                    } else {
                        LazyColumn {
                            items(history) { deal ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(deal.itemName, Modifier.weight(1f))
                                    Text("${dealTotal(deal.price, deal.days).toInt()} ₽", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        )
    }
}

// ==================== КАЛЕНДАРЬ ====================
@Composable
fun CalendarScreen(
    deals: List<Deal>,
    lang: String,
    companyId: Int,
    dao: RentDao,
    onFinishDeal: (Int) -> Unit,
    onDeleteDeal: (DealEntity) -> Unit
) {
    val context = LocalContext.current
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    val monthFmt = DateTimeFormatter.ofPattern("LLLL yyyy", Locale(if (lang == "ru") "ru" else "en"))
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selDate by remember { mutableStateOf(LocalDate.now()) }
    val textColor = MaterialTheme.colorScheme.onBackground

    var actionDeal by remember { mutableStateOf<Pair<String, Deal>?>(null) }
    var detailsDeal by remember { mutableStateOf<Deal?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier
        .fillMaxSize()
        .padding(16.dp)) {
        Text(
            lstr(context, lang, R.string.calendar),
            style = MaterialTheme.typography.headlineSmall,
            color = textColor
        )

        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                Icon(Icons.Default.ArrowBack, null)
            }
            Text(
                currentMonth.format(monthFmt).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleLarge
            )
            IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                Icon(Icons.Default.ArrowForward, null)
            }
        }

        val itemsOnRent = deals.count { it.status == 1 }
        val bookedCount = deals.count { it.status == 0 }
        val overDueCount = deals.filter {
            if (it.status != 1) return@filter false
            try {
                LocalDate.parse(it.returnDate, fmt).isBefore(LocalDate.now())
            } catch (e: Exception) {
                false
            }
        }.size

        if (itemsOnRent > 0 || bookedCount > 0) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (overDueCount > 0) Color(0xFFEF5350) else Color(0xFF1976D2)
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        lstr(context, lang, R.string.now_on_rent).format(itemsOnRent),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    if (bookedCount > 0) {
                        Text(lstr(context, lang, R.string.bookings_count).format(bookedCount), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    if (overDueCount > 0) {
                        Text(lstr(context, lang, R.string.overdue_deals).format(overDueCount), color = Color.White)
                    }
                }
            }
        }

        // Календарная сетка
        val daysInMonth = currentMonth.lengthOfMonth()
        val firstDay = currentMonth.atDay(1)
        val offset = firstDay.dayOfWeek.value - 1
        val totalCells = daysInMonth + offset

        Column {
            Row(Modifier.fillMaxWidth()) {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { day ->
                    Text(
                        day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.height(280.dp)
            ) {
                items(totalCells) { index ->
                    val dayNumber = index - offset + 1
                    if (index < offset || dayNumber > daysInMonth) {
                        Box(modifier = Modifier.size(40.dp))
                    } else {
                        val date = currentMonth.atDay(dayNumber)
                        val hasDeal = deals.any {
                            try {
                                val s = LocalDate.parse(it.startDate, fmt)
                                val e = LocalDate.parse(it.returnDate, fmt)
                                !date.isBefore(s) && !date.isAfter(e)
                            } catch (e: Exception) {
                                false
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (date == selDate) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { selDate = date },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    dayNumber.toString(),
                                    color = if (date == selDate) Color.White else textColor
                                )
                                if (hasDeal) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF43A047))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            lstr(context, lang, R.string.deals_on_date).format(selDate.format(fmt)),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 16.dp)
        )
        LazyColumn(Modifier.weight(1f)) {
            val daily = deals.filter {
                try {
                    val s = LocalDate.parse(it.startDate, fmt)
                    val e = LocalDate.parse(it.returnDate, fmt)
                    !selDate.isBefore(s) && !selDate.isAfter(e)
                } catch (e: Exception) {
                    false
                }
            }
            items(daily) { d ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { detailsDeal = d }
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        Arrangement.SpaceBetween,
                        Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(d.itemName, fontWeight = FontWeight.Bold)
                            Text(
                                (if (d.status == 0) lstr(context, lang, R.string.booking_prefix) else "") + d.clientName,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (d.status == 0) Color(0xFFFFB300) else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Row {
                            if (d.status == 0) {
                                IconButton(
                                    onClick = {
                                        d.rawEntity?.id?.let { id ->
                                            scope.launch {
                                                val ent = dao.getDealById(id)
                                                dao.setDealStatus(id, 1)
                                                if (ent != null) {
                                                    val equipmentId = dao.getEquipmentIdForDeal(ent.id)
                                                    if (equipmentId != null) {
                                                        dao.insertInventoryEvent(
                                                            InventoryEventEntity(
                                                                companyId = ent.companyId,
                                                                equipmentId = equipmentId,
                                                                type = "ISSUE",
                                                                at = LocalDate.now().format(fmt),
                                                                note = lstr(context, lang, R.string.issued_from_booking_note),
                                                                dealId = ent.id
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF43A047))
                                }
                            } else {
                                IconButton(onClick = { actionDeal = "finish" to d }) {
                                    Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF43A047))
                                }
                            }
                            IconButton(onClick = { actionDeal = "cancel" to d }) {
                                Icon(Icons.Default.Close, null, tint = Color.Gray)
                            }
                            IconButton(onClick = { actionDeal = "delete" to d }) {
                                Icon(Icons.Default.Delete, null, tint = Color.Red)
                            }
                        }
                    }
                }
            }
        }
    }

    if (actionDeal != null) {
        val (action, deal) = actionDeal!!
        val titleText = when (action) {
            "finish" -> if (deal.status == 0) lstr(context, lang, R.string.action_issue_from_booking) else lstr(context, lang, R.string.action_finish_deal)
            "cancel" -> lstr(context, lang, R.string.action_cancel_deal)
            else -> lstr(context, lang, R.string.action_delete_deal)
        }
        AlertDialog(
            onDismissRequest = { actionDeal = null },
            title = { Text(titleText) },
            text = { Text(lstr(context, lang, R.string.are_you_sure)) },
            confirmButton = {
                Button(
                    onClick = {
                        when (action) {
                            "finish" -> {
                                if (deal.status == 0) {
                                    scope.launch {
                                        val ent = dao.getDealById(deal.id)
                                        dao.setDealStatus(deal.id, 1)
                                        if (ent != null) {
                                            val equipmentId = dao.getEquipmentIdForDeal(ent.id)
                                            if (equipmentId != null) {
                                                dao.insertInventoryEvent(
                                                    InventoryEventEntity(
                                                        companyId = ent.companyId,
                                                        equipmentId = equipmentId,
                                                        type = "ISSUE",
                                                        at = LocalDate.now().format(fmt),
                                                        note = lstr(context, lang, R.string.issued_from_booking_note),
                                                        dealId = ent.id
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    onFinishDeal(deal.id)
                                }
                            }
                            "cancel", "delete" -> deal.rawEntity?.let { onDeleteDeal(it) }
                        }
                        actionDeal = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (action == "delete") Color.Red else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(lstr(context, lang, R.string.yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { actionDeal = null }) { Text(lstr(context, lang, R.string.no)) }
            }
        )
    }

    if (detailsDeal != null) {
        val deal = detailsDeal!!
        val dealId = deal.rawEntity?.id

        // Если сделка по какой-то причине без rawEntity, просто закрываем подробности.
        if (dealId == null) {
            detailsDeal = null
        } else {
            val paidSum by dao.getPaidSumForDeal(companyId = companyId, dealId = dealId)
                .collectAsState(initial = 0.0)
            val payments by dao.getPaymentsForDeal(companyId = companyId, dealId = dealId)
                .collectAsState(initial = emptyList())

            var paymentAmount by remember { mutableStateOf("") }
            var paymentNote by remember { mutableStateOf("") }
            var paymentMethod by remember { mutableStateOf("cash") }
            var isSavingPayment by remember { mutableStateOf(false) }

            val dealTotalAmount = dealTotal(deal.price, deal.days)
            val debt = dealTotalAmount - paidSum

            AlertDialog(
                onDismissRequest = { detailsDeal = null },
                title = { Text(deal.itemName) },
                confirmButton = {
                    TextButton(onClick = { detailsDeal = null }) { Text(lstr(context, lang, R.string.close)) }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(deal.clientName, style = MaterialTheme.typography.bodySmall)
                        if (deal.status == 0) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val ent = dao.getDealById(dealId)
                                        dao.setDealStatus(dealId, 1)
                                        if (ent != null) {
                                            val equipmentId = dao.getEquipmentIdForDeal(ent.id)
                                            if (equipmentId != null) {
                                                dao.insertInventoryEvent(
                                                    InventoryEventEntity(
                                                        companyId = ent.companyId,
                                                        equipmentId = equipmentId,
                                                        type = "ISSUE",
                                                        at = LocalDate.now().format(fmt),
                                                        note = lstr(context, lang, R.string.issued_from_booking_note),
                                                        dealId = ent.id
                                                    )
                                                )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(lstr(context, lang, R.string.issue))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(lstr(context, lang, R.string.total_label), fontWeight = FontWeight.Bold)
                            Text("${dealTotalAmount.toInt()} ₽", fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(lstr(context, lang, R.string.paid_label), fontWeight = FontWeight.Bold)
                            Text("${paidSum.toInt()} ₽", fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(lstr(context, lang, R.string.debt_label), fontWeight = FontWeight.Bold, color = if (debt > 0) Color(0xFFEF5350) else MaterialTheme.colorScheme.onBackground)
                            Text("${debt.toInt()} ₽", fontWeight = FontWeight.Bold, color = if (debt > 0) Color(0xFFEF5350) else MaterialTheme.colorScheme.onBackground)
                        }

                        HorizontalDivider()

                        Text(lstr(context, lang, R.string.payments), fontWeight = FontWeight.Bold)
                        if (payments.isEmpty()) {
                            Text(lstr(context, lang, R.string.no_payments_yet), style = MaterialTheme.typography.bodySmall)
                        } else {
                            Column(Modifier.heightIn(max = 180.dp)) {
                                LazyColumn {
                                    items(payments) { p ->
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text("${p.amount.toInt()} ₽", fontWeight = FontWeight.Bold)
                                                val methodTitle = when (p.method) {
                                                    "card" -> lstr(context, lang, R.string.payment_method_card)
                                                    "transfer" -> lstr(context, lang, R.string.payment_method_transfer)
                                                    else -> lstr(context, lang, R.string.payment_method_cash)
                                                }
                                                Text(
                                                    p.paidAt + " • " + methodTitle + (if (p.note.isNotBlank()) " • ${p.note}" else ""),
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            IconButton(
                                                onClick = { scope.launch { dao.deletePayment(p) } }
                                            ) {
                                                Icon(Icons.Default.Delete, null, tint = Color.Red)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        OutlinedTextField(
                            value = paymentAmount,
                            onValueChange = { paymentAmount = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                            label = { Text(lstr(context, lang, R.string.add_payment)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = paymentNote,
                            onValueChange = { paymentNote = it },
                            label = { Text(lstr(context, lang, R.string.optional_comment)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = paymentMethod == "cash",
                                onClick = { paymentMethod = "cash" },
                                label = { Text(lstr(context, lang, R.string.payment_chip_cash)) }
                            )
                            FilterChip(
                                selected = paymentMethod == "card",
                                onClick = { paymentMethod = "card" },
                                label = { Text(lstr(context, lang, R.string.payment_method_card)) }
                            )
                            FilterChip(
                                selected = paymentMethod == "transfer",
                                onClick = { paymentMethod = "transfer" },
                                label = { Text(lstr(context, lang, R.string.payment_method_transfer)) }
                            )
                        }
                        Button(
                            enabled = !isSavingPayment,
                            onClick = {
                                val amt = if (paymentAmount.isBlank()) {
                                    dealTotalAmount
                                } else {
                                    paymentAmount.replace(',', '.').toDoubleOrNull() ?: 0.0
                                }
                                if (amt > 0) {
                                    isSavingPayment = true
                                    scope.launch {
                                        try {
                                            dao.insertPayment(
                                                PaymentEntity(
                                                    companyId = companyId,
                                                    dealId = dealId,
                                                    amount = amt,
                                                    method = paymentMethod,
                                                    paidAt = LocalDate.now().format(fmt),
                                                    note = paymentNote.trim()
                                                )
                                            )
                                            paymentAmount = ""
                                            paymentNote = ""
                                        } finally {
                                            isSavingPayment = false
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(lstr(context, lang, R.string.save))
                        }
                    }
                }
            )
        }
    }
}

// ==================== ФИНАНСЫ ====================
@Composable
fun FinancesScreen(
    finished: List<DealEntity>,
    expenses: List<ExpenseEntity>,
    payments: List<PaymentEntity>,
    lang: String
) {
    val context = LocalContext.current
    var periodType by remember { mutableIntStateOf(2) }
    var periodOffset by remember { mutableIntStateOf(0) }

    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    val today = LocalDate.now()
    var startDate by remember(periodType, periodOffset) { mutableStateOf(today) }
    var endDate by remember(periodType, periodOffset) { mutableStateOf(today) }
    var periodLabel by remember(periodType, periodOffset) { mutableStateOf("") }

    LaunchedEffect(periodType, periodOffset) {
        when (periodType) {
            0 -> {
                startDate = today.plusDays(periodOffset.toLong())
                endDate = startDate
                periodLabel = startDate.format(fmt)
            }
            1 -> {
                startDate = today.minusDays(today.dayOfWeek.value.toLong() - 1).plusWeeks(periodOffset.toLong())
                endDate = startDate.plusDays(6)
                periodLabel = "${startDate.format(DateTimeFormatter.ofPattern("dd.MM"))} - ${endDate.format(fmt)}"
            }
            2 -> {
                startDate = today.withDayOfMonth(1).plusMonths(periodOffset.toLong())
                endDate = startDate.withDayOfMonth(startDate.lengthOfMonth())
                periodLabel = startDate.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale(lang)))
                    .replaceFirstChar { it.uppercase() }
            }
            3 -> {
                startDate = today.withDayOfYear(1).plusYears(periodOffset.toLong())
                endDate = startDate.withDayOfYear(startDate.lengthOfYear())
                periodLabel = lstr(context, lang, R.string.year_with_number).format(startDate.year)
            }
        }
    }

    val filteredDeals = finished.filter {
        try {
            val dealDate = LocalDate.parse(it.returnDate, fmt)
            !dealDate.isBefore(startDate) && !dealDate.isAfter(endDate)
        } catch (e: Exception) {
            false
        }
    }

    val filteredExpenses = expenses.filter {
        try {
            val expDate = parseDateFlexible(it.date, fmt) ?: return@filter false
            !expDate.isBefore(startDate) && !expDate.isAfter(endDate)
        } catch (e: Exception) {
            false
        }
    }

    val filteredPayments = payments.filter {
        try {
            val paidDate = LocalDate.parse(it.paidAt, fmt)
            !paidDate.isBefore(startDate) && !paidDate.isAfter(endDate)
        } catch (e: Exception) {
            false
        }
    }

    Column(Modifier
        .fillMaxSize()
        .padding(16.dp)) {
        Text(
            lstr(context, lang, R.string.finances),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        ScrollableTabRow(
            selectedTabIndex = periodType,
            modifier = Modifier.padding(top = 16.dp),
            edgePadding = 0.dp,
            containerColor = Color.Transparent
        ) {
            val tabs = listOf(
                lstr(context, lang, R.string.period_day),
                lstr(context, lang, R.string.period_week),
                lstr(context, lang, R.string.period_month),
                lstr(context, lang, R.string.period_year)
            )
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = periodType == index,
                    onClick = { periodType = index; periodOffset = 0 },
                    text = { Text(title) }
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically
        ) {
            IconButton(onClick = { periodOffset-- }) { Icon(Icons.Default.ArrowBack, null) }
            Text(periodLabel, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = { periodOffset++ }) { Icon(Icons.Default.ArrowForward, null) }
        }

        val periodAccrued = filteredDeals.sumOf { dealTotal(it.price, it.days) }
        val periodRevenue = filteredPayments.sumOf { it.amount } // реальные поступления денег за период
        val totalExpenses = filteredExpenses.sumOf { it.amount }
        val netProfit = periodRevenue - totalExpenses
        val periodDebt = (periodAccrued - periodRevenue).coerceAtLeast(0.0)

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF43A047))
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = lstr(context, lang, R.string.income_for_period),
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "${periodRevenue.toInt()} ₽",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = lstr(context, lang, R.string.accrued_for_period).format(periodAccrued.toInt()),
                    color = Color.White.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = lstr(context, lang, R.string.expenses_for_period).format(totalExpenses.toInt()),
                    color = Color.White.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = lstr(context, lang, R.string.debt_for_period).format(periodDebt.toInt()),
                    color = if (periodDebt > 0) Color(0xFFFFF59D) else Color.White.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = lstr(context, lang, R.string.net_profit_for_period).format(netProfit.toInt()),
                    color = if (netProfit >= 0) Color.White else Color(0xFFFFEB3B),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = lstr(context, lang, R.string.deals_count).format(filteredDeals.size),
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = lstr(context, lang, R.string.payments_count).format(filteredPayments.size),
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Text(
            lstr(context, lang, R.string.operations_history),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (filteredPayments.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    lstr(context, lang, R.string.no_data_for_period),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(filteredPayments) { payment ->
                    Card(Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)) {
                        ListItem(
                            headlineContent = { Text(lstr(context, lang, R.string.payment)) },
                            supportingContent = {
                                Text(
                                    buildString {
                                        append(payment.paidAt)
                                        if (payment.note.isNotBlank()) {
                                            append(" • ")
                                            append(payment.note)
                                        }
                                    }
                                )
                            },
                            trailingContent = {
                                Text(
                                    "${payment.amount.toInt()} ₽",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF43A047)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

// ==================== ДИНАМИКА ====================
@Composable
fun DynamicsScreen(
    deals: List<DealEntity>,
    expenses: List<ExpenseEntity>,
    lang: String,
    isDark: Boolean
) {
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onBackground

    val stats = deals.groupBy { it.itemName }
        .mapValues { entry ->
            val count = entry.value.size
            val revenue = entry.value.sumOf { dealTotal(it.price, it.days) }
            count to revenue
        }
        .toList()
        .sortedByDescending { it.second.second }

    Column(Modifier
        .fillMaxSize()
        .padding(16.dp)) {
        Text(
            text = lstr(context, lang, R.string.dynamics_demand),
            style = MaterialTheme.typography.headlineSmall,
            color = textColor
        )

        Spacer(Modifier.height(16.dp))

        if (deals.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(lstr(context, lang, R.string.no_data_analysis), color = textColor.copy(alpha = 0.5f))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(stats) { (name, data) ->
                    val (count, revenue) = data
                    val maxCount = stats.maxOfOrNull { it.second.first }?.toFloat() ?: 1f

                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text(name, fontWeight = FontWeight.Bold, color = textColor)
                            Text(
                                "${revenue.toInt()} ₽",
                                color = Color(0xFF43A047),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { count.toFloat() / maxCount },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .padding(vertical = 4.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Text(
                            text = lstr(context, lang, R.string.deals_count).format(count),
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }
    }
}

// ==================== РЕГИСТРАЦИЯ ====================
@Composable
fun RegistrationScreen(
    lang: String,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onSave: (String) -> Unit
) {
    val context = LocalContext.current
    var n by remember { mutableStateOf("") }
    val textColor = MaterialTheme.colorScheme.onBackground

    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        Arrangement.Center,
        Alignment.CenterHorizontally
    ) {
        IconButton(onClick = onToggleTheme, Modifier.align(Alignment.End)) {
            Icon(
                if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            lstr(context, lang, R.string.company_name),
            style = MaterialTheme.typography.headlineMedium,
            color = textColor
        )
        OutlinedTextField(
            value = n,
            onValueChange = { n = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            label = { Text(lstr(context, lang, R.string.name)) },
            placeholder = { Text(lstr(context, lang, R.string.company_name)) },
            textStyle = androidx.compose.ui.text.TextStyle(color = textColor),
            singleLine = true
        )
        Button(onClick = { if (n.isNotBlank()) onSave(n) }, Modifier.padding(top = 16.dp)) {
            Text(lstr(context, lang, R.string.save))
        }
    }
}

// ==================== РАСХОДЫ ====================
@Composable
fun ExpensesScreen(
    companyId: Int,
    expenses: List<ExpenseEntity>,
    categories: List<ExpenseCategoryEntity>,
    lang: String,
    onSave: (ExpenseEntity) -> Unit,
    onDelete: (ExpenseEntity) -> Unit,
    onAddCategory: (ExpenseCategoryEntity) -> Unit,
    onUpdateCategory: (ExpenseCategoryEntity) -> Unit,
    onDeleteCategory: (ExpenseCategoryEntity) -> Unit
) {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }
    var expenseToEdit by remember { mutableStateOf<ExpenseEntity?>(null) }
    var expenseToDelete by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }
    var categoryToDelete by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }

    Column(Modifier
        .fillMaxSize()
        .padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(lstr(context, lang, R.string.expenses), style = MaterialTheme.typography.headlineSmall)
            Row {
                IconButton(onClick = { showCategoryDialog = true }) { Icon(Icons.Default.Category, null) }
                IconButton(onClick = { showDialog = true }) { Icon(Icons.Default.AddCircle, null) }
            }
        }

        val total = expenses.sumOf { it.amount }
        Text(
            lstr(context, lang, R.string.total_expenses).format(total.toInt()),
            fontWeight = FontWeight.Bold,
            color = Color.Red,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        LazyColumn {
            items(expenses) { ex ->
                Card(Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)) {
                    ListItem(
                        headlineContent = { Text(ex.name) },
                        supportingContent = { Text(ex.category) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { expenseToEdit = ex }) {
                                    Icon(Icons.Default.Edit, null, tint = Color.Gray)
                                }
                                IconButton(onClick = { expenseToDelete = ex }) {
                                    Icon(Icons.Default.Delete, null, tint = Color.Red.copy(alpha = 0.6f))
                                }
                            }
                        },
                        overlineContent = { Text("${ex.amount.toInt()} ₽", fontWeight = FontWeight.Bold) }
                    )
                }
            }
        }
    }

    if (showDialog || expenseToEdit != null) {
        val editing = expenseToEdit
        var n by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
        var cat by remember(editing?.id) { mutableStateOf(editing?.category.orEmpty()) }
        var amt by remember(editing?.id) {
            mutableStateOf(
                if (editing == null || editing.amount == 0.0) "" else editing.amount.toString()
            )
        }
        var categoriesExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showDialog = false
                expenseToEdit = null
            },
            title = { Text(if (editing == null) lstr(context, lang, R.string.add_expense) else lstr(context, lang, R.string.edit_expense)) },
            confirmButton = {
                Button(onClick = {
                    val amountDouble = amt.replace(',', '.').toDoubleOrNull() ?: 0.0
                    if (n.isNotBlank() && amountDouble > 0) {
                        onSave(
                            ExpenseEntity(
                                id = editing?.id ?: 0,
                                companyId = companyId,
                                name = n,
                                category = cat.ifBlank { lstr(context, lang, R.string.other) },
                                amount = amountDouble,
                                date = editing?.date ?: LocalDate.now().toString()
                            )
                        )
                        showDialog = false
                        expenseToEdit = null
                    }
                }) { Text(lstr(context, lang, R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDialog = false
                    expenseToEdit = null
                }) { Text(lstr(context, lang, R.string.cancel)) }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = n,
                        onValueChange = { n = it },
                        label = { Text(lstr(context, lang, R.string.name)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    ExposedDropdownMenuBox(
                        expanded = categoriesExpanded,
                        onExpandedChange = { categoriesExpanded = !categoriesExpanded }
                    ) {
                        OutlinedTextField(
                            value = cat,
                            onValueChange = { cat = it },
                            label = { Text(lstr(context, lang, R.string.category)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            singleLine = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoriesExpanded) }
                        )
                        ExposedDropdownMenu(
                            expanded = categoriesExpanded,
                            onDismissRequest = { categoriesExpanded = false }
                        ) {
                            categories.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = {
                                        cat = c.name
                                        categoriesExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = amt,
                        onValueChange = { amt = it },
                        label = { Text(lstr(context, lang, R.string.amount)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
        )
    }

    if (expenseToDelete != null) {
        AlertDialog(
            onDismissRequest = { expenseToDelete = null },
            title = { Text(lstr(context, lang, R.string.delete_expense)) },
            text = { Text(lstr(context, lang, R.string.are_you_sure)) },
            confirmButton = {
                Button(
                    onClick = {
                        expenseToDelete?.let(onDelete)
                        expenseToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) { Text(lstr(context, lang, R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { expenseToDelete = null }) { Text(lstr(context, lang, R.string.cancel)) } }
        )
    }

    if (showCategoryDialog) {
        var newCategory by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text(lstr(context, lang, R.string.expense_categories)) },
            confirmButton = {
                Button(onClick = {
                    val name = newCategory.trim()
                    if (name.isNotBlank()) {
                        onAddCategory(ExpenseCategoryEntity(companyId = companyId, name = name))
                        newCategory = ""
                    }
                }) { Text(lstr(context, lang, R.string.add)) }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryDialog = false }) { Text(lstr(context, lang, R.string.close)) }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text(lstr(context, lang, R.string.category)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Column(Modifier.heightIn(max = 220.dp)) {
                        LazyColumn {
                            items(categories) { c ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(c.name, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { categoryToEdit = c }) {
                                        Icon(Icons.Default.Edit, null, tint = Color.Gray)
                                    }
                                    IconButton(onClick = { categoryToDelete = c }) {
                                        Icon(Icons.Default.Delete, null, tint = Color.Red.copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )
    }

    if (categoryToEdit != null) {
        var categoryName by remember(categoryToEdit?.id) { mutableStateOf(categoryToEdit?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { categoryToEdit = null },
            title = { Text(lstr(context, lang, R.string.edit_category)) },
            confirmButton = {
                Button(onClick = {
                    val target = categoryToEdit
                    val updated = categoryName.trim()
                    if (target != null && updated.isNotBlank()) {
                        onUpdateCategory(target.copy(name = updated))
                    }
                    categoryToEdit = null
                }) { Text(lstr(context, lang, R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { categoryToEdit = null }) { Text(lstr(context, lang, R.string.cancel)) } },
            text = {
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        )
    }

    if (categoryToDelete != null) {
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = { Text(lstr(context, lang, R.string.delete_category)) },
            text = { Text(lstr(context, lang, R.string.are_you_sure)) },
            confirmButton = {
                Button(
                    onClick = {
                        categoryToDelete?.let(onDeleteCategory)
                        categoryToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) { Text(lstr(context, lang, R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { categoryToDelete = null }) { Text(lstr(context, lang, R.string.cancel)) } }
        )
    }
}