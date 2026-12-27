package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DukaanDatabase
import com.example.data.model.AccountTransactionType
import com.example.data.model.BusinessProfile
import com.example.data.model.BusinessType
import com.example.data.model.Customer
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.PurchaseOrder
import com.example.data.model.SaleRecord
import com.example.data.model.ShopSnapshot
import com.example.data.model.Supplier
import com.example.data.model.TimeRange
import com.example.data.repository.BusinessProfileStore
import com.example.data.repository.DataStoreBusinessProfileStore
import com.example.data.repository.DukaanRepository
import com.example.data.repository.InMemoryBusinessProfileStore
import com.example.data.repository.LocalSeedRepository
import com.example.data.repository.RoomDukaanRepository
import com.example.ui.navigation.DukaanDestination
import com.example.util.AppLanguage
import com.example.util.CashflowCalculator
import com.example.util.HisaabPeriod
import com.example.util.YearlyHisaabCalculator
import com.example.util.YearlyHisaabReport
import java.util.Calendar
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ActiveModalForm {
    NONE,
    NEW_SALE,
    LOG_EXPENSE,
    ADD_PRODUCT,
    EDIT_PRODUCT,
    ADD_CUSTOMER,
    EDIT_CUSTOMER,
    RECORD_CUSTOMER_PAYMENT,
    ADD_SUPPLIER,
    EDIT_SUPPLIER,
    RECORD_PURCHASE,
    RECEIVE_PURCHASE,
    RECORD_SUPPLIER_PAYMENT,
    RECORD_SALES_RETURN,
    RECORD_OTHER_INCOME,
    RECORD_ACCOUNT_TX
}

sealed interface DeleteTarget {
    data class ProductTarget(val id: String, val name: String) : DeleteTarget
    data class CustomerTarget(val id: String, val name: String) : DeleteTarget
    data class SupplierTarget(val id: String, val name: String) : DeleteTarget
}

data class DashboardMetrics(
    val revenuePkr: Double = 0.0,
    val expensesPkr: Double = 0.0,
    val netProfitPkr: Double = 0.0,
    val totalCashBalancePkr: Double = 0.0,
    val khataReceivablePkr: Double = 0.0,
    val supplierPayablePkr: Double = 0.0,
    val inventoryValuePkr: Double = 0.0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val ordersCount: Int = 0
)

data class DukaanUiState(
    val currentDestination: DukaanDestination = DukaanDestination.DASHBOARD,
    val selectedTimeRange: TimeRange = TimeRange.WEEK,
    val searchQuery: String = "",
    val activeFilter: String = "All",
    val activeForm: ActiveModalForm = ActiveModalForm.NONE,
    val editingProduct: Product? = null,
    val editingCustomer: Customer? = null,
    val payingCustomer: Customer? = null,
    val editingSupplier: Supplier? = null,
    val payingSupplier: Supplier? = null,
    val returningSale: SaleRecord? = null,
    val receivingPurchase: PurchaseOrder? = null,
    val pendingDelete: DeleteTarget? = null,
    val formError: String? = null,
    val businessProfile: BusinessProfile = BusinessProfile(),
    val isProfileLoaded: Boolean = false,
    val isSavingProfile: Boolean = false,
    val profileError: String? = null,
    val snapshot: ShopSnapshot = ShopSnapshot.empty(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val hisaabPeriod: HisaabPeriod = HisaabPeriod.Year(Calendar.getInstance().get(Calendar.YEAR)),
    val hisaabReport: YearlyHisaabReport = YearlyHisaabCalculator.buildReport(
        ShopSnapshot.empty(),
        HisaabPeriod.Year(Calendar.getInstance().get(Calendar.YEAR))
    )
) {
    val isDarkMode: Boolean
        get() = businessProfile.isDarkMode
}

private data class ProfileMetaState(
    val isLoaded: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null
)

private data class ModalState(
    val activeForm: ActiveModalForm = ActiveModalForm.NONE,
    val editingProduct: Product? = null,
    val editingCustomer: Customer? = null,
    val payingCustomer: Customer? = null,
    val editingSupplier: Supplier? = null,
    val payingSupplier: Supplier? = null,
    val returningSale: SaleRecord? = null,
    val receivingPurchase: PurchaseOrder? = null,
    val pendingDelete: DeleteTarget? = null,
    val formError: String? = null
)

class DukaanViewModel(
    private val repository: DukaanRepository = LocalSeedRepository(),
    private val profileStore: BusinessProfileStore = InMemoryBusinessProfileStore()
) : ViewModel() {

    private val currentDestination = MutableStateFlow(DukaanDestination.DASHBOARD)
    private val selectedTimeRange = MutableStateFlow(TimeRange.WEEK)
    private val searchQuery = MutableStateFlow("")
    private val activeFilter = MutableStateFlow("All")
    private val modalState = MutableStateFlow(ModalState())
    private val profileState = MutableStateFlow(BusinessProfile())
    private val profileMeta = MutableStateFlow(ProfileMetaState())
    private val hisaabPeriod = MutableStateFlow<HisaabPeriod>(
        HisaabPeriod.Year(Calendar.getInstance().get(Calendar.YEAR))
    )
    private var pendingLanguage: AppLanguage? = null

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            profileStore.profile.collect { stored ->
                val effective = if (pendingLanguage != null && stored.language != pendingLanguage) {
                    stored.copy(languageCode = pendingLanguage!!.code)
                } else {
                    pendingLanguage = null
                    stored
                }
                profileState.value = effective
                profileMeta.value = profileMeta.value.copy(isLoaded = true)
            }
        }
    }

    val uiState: StateFlow<DukaanUiState> = combine(
        currentDestination,
        selectedTimeRange,
        searchQuery,
        activeFilter,
        modalState,
        profileState,
        profileMeta,
        repository.snapshot,
        hisaabPeriod
    ) { values ->
        val destination = values[0] as DukaanDestination
        val range = values[1] as TimeRange
        val query = values[2] as String
        val filter = values[3] as String
        val modal = values[4] as ModalState
        val profile = values[5] as BusinessProfile
        val meta = values[6] as ProfileMetaState
        val snap = values[7] as ShopSnapshot
        val period = values[8] as HisaabPeriod

        DukaanUiState(
            currentDestination = destination,
            selectedTimeRange = range,
            searchQuery = query,
            activeFilter = filter,
            activeForm = modal.activeForm,
            editingProduct = modal.editingProduct,
            editingCustomer = modal.editingCustomer,
            payingCustomer = modal.payingCustomer,
            editingSupplier = modal.editingSupplier,
            payingSupplier = modal.payingSupplier,
            returningSale = modal.returningSale,
            receivingPurchase = modal.receivingPurchase,
            pendingDelete = modal.pendingDelete,
            formError = modal.formError,
            businessProfile = profile,
            isProfileLoaded = meta.isLoaded,
            isSavingProfile = meta.isSaving,
            profileError = meta.error,
            snapshot = snap,
            metrics = computeMetrics(snap, range),
            hisaabPeriod = period,
            hisaabReport = YearlyHisaabCalculator.buildReport(snap, period)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DukaanUiState()
    )

    fun navigateTo(destination: DukaanDestination) {
        currentDestination.value = destination
        searchQuery.value = ""
        activeFilter.value = "All"
        profileMeta.value = profileMeta.value.copy(error = null)
    }

    fun selectTimeRange(range: TimeRange) {
        selectedTimeRange.value = range
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectFilter(filter: String) {
        activeFilter.value = filter
    }

    fun openForm(form: ActiveModalForm) {
        modalState.value = ModalState(activeForm = form)
    }

    fun openEditProduct(product: Product) {
        modalState.value = ModalState(
            activeForm = ActiveModalForm.EDIT_PRODUCT,
            editingProduct = product
        )
    }

    fun openEditCustomer(customer: Customer) {
        modalState.value = ModalState(
            activeForm = ActiveModalForm.EDIT_CUSTOMER,
            editingCustomer = customer
        )
    }

    fun openRecordPayment(customer: Customer) {
        modalState.value = ModalState(
            activeForm = ActiveModalForm.RECORD_CUSTOMER_PAYMENT,
            payingCustomer = customer
        )
    }

    fun openEditSupplier(supplier: Supplier) {
        modalState.value = ModalState(
            activeForm = ActiveModalForm.EDIT_SUPPLIER,
            editingSupplier = supplier
        )
    }

    fun openRecordSupplierPayment(supplier: Supplier) {
        modalState.value = ModalState(
            activeForm = ActiveModalForm.RECORD_SUPPLIER_PAYMENT,
            payingSupplier = supplier
        )
    }

    fun openRecordSalesReturn(sale: SaleRecord) {
        modalState.value = ModalState(
            activeForm = ActiveModalForm.RECORD_SALES_RETURN,
            returningSale = sale
        )
    }

    fun openReceivePurchase(purchase: PurchaseOrder) {
        modalState.value = ModalState(
            activeForm = ActiveModalForm.RECEIVE_PURCHASE,
            receivingPurchase = purchase
        )
    }

    fun selectHisaabPeriod(period: HisaabPeriod) {
        hisaabPeriod.value = period
    }

    fun notifyMessage(message: String) {
        emitToast(message)
    }

    fun requestDelete(target: DeleteTarget) {
        modalState.value = modalState.value.copy(pendingDelete = target)
    }

    fun dismissDelete() {
        modalState.value = modalState.value.copy(pendingDelete = null)
    }

    fun confirmDelete() {
        val target = modalState.value.pendingDelete ?: return
        modalState.value = modalState.value.copy(pendingDelete = null)
        viewModelScope.launch {
            val result = when (target) {
                is DeleteTarget.ProductTarget -> repository.deleteProduct(target.id)
                is DeleteTarget.CustomerTarget -> repository.deleteCustomer(target.id)
                is DeleteTarget.SupplierTarget -> repository.deleteSupplier(target.id)
            }
            result.fold(
                onSuccess = { emitToast(it) },
                onFailure = { emitToast(it.message ?: "Unable to delete record.") }
            )
        }
    }

    fun clearFormError() {
        if (modalState.value.formError != null) {
            modalState.value = modalState.value.copy(formError = null)
        }
    }

    fun dismissForm() {
        modalState.value = ModalState()
    }

    fun selectLanguage(language: AppLanguage) {
        pendingLanguage = language
        profileState.value = profileState.value.copy(languageCode = language.code)
        viewModelScope.launch {
            profileStore.setLanguage(language)
        }
    }

    fun toggleDarkMode() {
        val next = !profileState.value.isDarkMode
        viewModelScope.launch {
            profileStore.setDarkMode(next)
        }
    }

    fun saveBusinessProfile(
        ownerName: String,
        businessName: String,
        businessType: BusinessType,
        phoneNumber: String,
        address: String,
        currencyCode: String
    ) {
        val langCode = pendingLanguage?.code ?: profileState.value.languageCode
        viewModelScope.launch {
            profileMeta.value = profileMeta.value.copy(isSaving = true, error = null)
            val result = profileStore.saveProfile(
                ownerName = ownerName,
                businessName = businessName,
                businessType = businessType,
                phoneNumber = phoneNumber,
                address = address,
                currencyCode = currencyCode,
                languageCode = langCode
            )
            result.fold(
                onSuccess = { msg ->
                    profileMeta.value = profileMeta.value.copy(isSaving = false, error = null)
                    emitToast(msg)
                },
                onFailure = { err ->
                    profileMeta.value = profileMeta.value.copy(
                        isSaving = false,
                        error = err.message ?: "Unable to save business profile."
                    )
                }
            )
        }
    }

    fun submitQuickSale(
        productId: String,
        quantity: Int,
        customerId: String?,
        paymentMethod: PaymentMethod,
        discountPkr: Double = 0.0
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.recordQuickSale(productId, quantity, customerId, paymentMethod, discountPkr),
                fallbackError = "Unable to save sale."
            )
        }
    }

    fun submitExpense(
        category: String,
        description: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        isOperating: Boolean = true,
        dateMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.recordExpense(category, description, amountPkr, paymentMethod, isOperating, dateMillis),
                fallbackError = "Unable to log expense."
            )
        }
    }

    fun submitProduct(
        id: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPricePkr: Double,
        salePricePkr: Double,
        stockQty: Int,
        reorderLevel: Int
    ) {
        viewModelScope.launch {
            val result = if (id.isNullOrBlank()) {
                repository.addProduct(
                    name, sku, category, unit, costPricePkr, salePricePkr, stockQty, reorderLevel
                )
            } else {
                repository.updateProduct(
                    id, name, sku, category, unit, costPricePkr, salePricePkr, stockQty, reorderLevel
                )
            }
            handleWriteResult(result, fallbackError = "Unable to save product.")
        }
    }

    fun submitCustomer(
        id: String?,
        name: String,
        phone: String,
        city: String,
        balancePkr: Double
    ) {
        viewModelScope.launch {
            val result = if (id.isNullOrBlank()) {
                repository.addCustomer(name, phone, city, balancePkr)
            } else {
                repository.updateCustomer(id, name, phone, city, balancePkr)
            }
            handleWriteResult(result, fallbackError = "Unable to save customer.")
        }
    }

    fun submitCustomerPayment(
        customerId: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        paymentDateMillis: Long,
        note: String
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.recordCustomerPayment(
                    customerId = customerId,
                    amountPkr = amountPkr,
                    paymentMethod = paymentMethod,
                    paymentDateMillis = paymentDateMillis,
                    note = note
                ),
                fallbackError = "Unable to record payment. No balances were changed."
            )
        }
    }

    fun submitSupplier(
        id: String?,
        name: String,
        category: String,
        phone: String,
        city: String,
        payablePkr: Double
    ) {
        viewModelScope.launch {
            val result = if (id.isNullOrBlank()) {
                repository.addSupplier(name, category, phone, city, payablePkr)
            } else {
                repository.updateSupplier(id, name, category, phone, city, payablePkr)
            }
            handleWriteResult(result, fallbackError = "Unable to save supplier.")
        }
    }

    fun submitStockPurchase(
        productId: String,
        quantity: Int,
        unitCostPricePkr: Double,
        supplierId: String?,
        paymentMethod: PaymentMethod,
        purchaseDateMillis: Long,
        receivedAtMillis: Long?
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.recordStockPurchase(
                    productId = productId,
                    quantity = quantity,
                    unitCostPricePkr = unitCostPricePkr,
                    supplierId = supplierId,
                    paymentMethod = paymentMethod,
                    purchaseDateMillis = purchaseDateMillis,
                    receivedAtMillis = receivedAtMillis
                ),
                fallbackError = "Unable to record purchase. No balances or stock were changed."
            )
        }
    }

    fun submitReceivePurchase(
        purchaseId: String,
        productId: String,
        quantity: Int,
        unitCostPricePkr: Double,
        receivedAtMillis: Long
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.receivePendingPurchase(
                    purchaseId = purchaseId,
                    productId = productId,
                    quantity = quantity,
                    unitCostPricePkr = unitCostPricePkr,
                    receivedAtMillis = receivedAtMillis
                ),
                fallbackError = "Unable to receive purchase. No stock was changed."
            )
        }
    }

    fun submitSupplierPayment(
        supplierId: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        paymentDateMillis: Long,
        note: String
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.recordSupplierPayment(
                    supplierId = supplierId,
                    amountPkr = amountPkr,
                    paymentMethod = paymentMethod,
                    paymentDateMillis = paymentDateMillis,
                    note = note
                ),
                fallbackError = "Unable to record supplier payment. No balances were changed."
            )
        }
    }

    fun submitSalesReturn(
        saleId: String,
        quantity: Int,
        refundAmountPkr: Double,
        refundMethod: PaymentMethod,
        restockInventory: Boolean,
        reason: String,
        returnDateMillis: Long
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.recordSalesReturn(
                    saleId = saleId,
                    quantity = quantity,
                    refundAmountPkr = refundAmountPkr,
                    refundMethod = refundMethod,
                    restockInventory = restockInventory,
                    reason = reason,
                    returnDateMillis = returnDateMillis
                ),
                fallbackError = "Unable to record sales return. No balances or stock were changed."
            )
        }
    }

    fun submitOtherIncome(
        category: String,
        description: String,
        amountPkr: Double,
        paymentMethod: PaymentMethod,
        dateMillis: Long
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.recordOtherIncome(
                    category = category,
                    description = description,
                    amountPkr = amountPkr,
                    paymentMethod = paymentMethod,
                    dateMillis = dateMillis
                ),
                fallbackError = "Unable to save income. No balances were changed."
            )
        }
    }

    fun submitAccountTransaction(
        entryType: AccountTransactionType,
        amountPkr: Double,
        fromAccountId: String?,
        toAccountId: String?,
        description: String,
        note: String,
        dateMillis: Long
    ) {
        viewModelScope.launch {
            handleWriteResult(
                repository.recordAccountTransaction(
                    entryType = entryType,
                    amountPkr = amountPkr,
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    description = description,
                    note = note,
                    dateMillis = dateMillis
                ),
                fallbackError = "Unable to save account entry. No balances were changed."
            )
        }
    }

    private fun handleWriteResult(result: Result<String>, fallbackError: String) {
        result.fold(
            onSuccess = { msg ->
                modalState.value = ModalState()
                emitToast(msg)
            },
            onFailure = { err ->
                modalState.value = modalState.value.copy(
                    formError = err.message ?: fallbackError
                )
            }
        )
    }

    private fun emitToast(message: String) {
        viewModelScope.launch {
            _toastMessage.emit(message)
        }
    }

    private fun computeMetrics(snap: ShopSnapshot, range: TimeRange): DashboardMetrics {
        val filteredSales = snap.sales.filter { CashflowCalculator.isInRange(it.timestampMillis, range) }
        val filteredExpenses = snap.expenses.filter { CashflowCalculator.isInRange(it.timestampMillis, range) }
        val revenue = filteredSales.sumOf { it.totalPkr }
        val expenses = filteredExpenses.sumOf { it.amountPkr }
        return DashboardMetrics(
            revenuePkr = revenue,
            expensesPkr = expenses,
            netProfitPkr = revenue - expenses,
            totalCashBalancePkr = snap.accounts.sumOf { it.balancePkr },
            khataReceivablePkr = snap.customers.sumOf { it.khataBalancePkr },
            supplierPayablePkr = snap.suppliers.sumOf { it.payablePkr },
            inventoryValuePkr = snap.products.sumOf { it.inventoryValuePkr },
            lowStockCount = snap.products.count { it.stockStatus == PaymentStatus.LOW_STOCK },
            outOfStockCount = snap.products.count { it.stockStatus == PaymentStatus.OUT_OF_STOCK },
            ordersCount = filteredSales.size
        )
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val database = DukaanDatabase.getInstance(appContext)
                    return DukaanViewModel(
                        repository = RoomDukaanRepository(database),
                        profileStore = DataStoreBusinessProfileStore(appContext)
                    ) as T
                }
            }
        }
    }
}
