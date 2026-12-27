package com.example.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.util.MessageLocalizer
import com.example.ui.components.AccountTransactionDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CustomerFormDialog
import com.example.ui.components.DukaanSidebar
import com.example.ui.components.DukaanTopBar
import com.example.ui.components.LogExpenseFormDialog
import com.example.ui.components.NewSaleFormDialog
import com.example.ui.components.ProductFormDialog
import com.example.ui.components.ReceivePurchaseDialog
import com.example.ui.components.RecordCustomerPaymentDialog
import com.example.ui.components.RecordOtherIncomeDialog
import com.example.ui.components.RecordPurchaseDialog
import com.example.ui.components.RecordSalesReturnDialog
import com.example.ui.components.RecordSupplierPaymentDialog
import com.example.ui.components.SupplierFormDialog
import com.example.ui.screens.BusinessSetupScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ModuleFoundationScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.YearlyHisaabScreen
import com.example.viewmodel.ActiveModalForm
import com.example.viewmodel.DeleteTarget
import com.example.viewmodel.DukaanUiState
import com.example.viewmodel.DukaanViewModel
import kotlinx.coroutines.launch

@Composable
fun DukaanAppShell(
    uiState: DukaanUiState,
    viewModel: DukaanViewModel
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val localizedContext = LocalContext.current
    val currentContext by rememberUpdatedState(localizedContext)

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(MessageLocalizer.localize(currentContext, msg))
        }
    }

    // Wait for persisted BusinessProfile from DataStore to avoid launch flicker
    if (!uiState.isProfileLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    // Show Business Setup on first launch until owner & business details are saved
    if (!uiState.businessProfile.isSetupCompleted) {
        BusinessSetupScreen(
            initialProfile = uiState.businessProfile,
            selectedLanguage = uiState.businessProfile.language,
            isSaving = uiState.isSavingProfile,
            errorMessage = uiState.profileError?.let { MessageLocalizer.localize(localizedContext, it) },
            onLanguageSelected = viewModel::selectLanguage,
            onCompleteSetup = viewModel::saveBusinessProfile
        )
        return
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val alertCount = uiState.metrics.lowStockCount + uiState.metrics.outOfStockCount
    val profile = uiState.businessProfile

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 840.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    )
                },
                topBar = {
                    DukaanTopBar(
                        destination = uiState.currentDestination,
                        businessName = profile.businessName,
                        currencyCode = profile.currencyCode,
                        isCompact = isCompact,
                        isDarkMode = uiState.isDarkMode,
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onToggleTheme = viewModel::toggleDarkMode,
                        onOpenSettings = { viewModel.navigateTo(DukaanDestination.SETTINGS) },
                        onNewSaleClick = { viewModel.openForm(ActiveModalForm.NEW_SALE) }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    Crossfade(
                        targetState = uiState.currentDestination,
                        label = "module_transition"
                    ) { destination ->
                        when (destination) {
                            DukaanDestination.DASHBOARD -> DashboardScreen(
                                uiState = uiState,
                                onSelectTimeRange = viewModel::selectTimeRange,
                                onSearchChange = viewModel::updateSearchQuery,
                                onOpenForm = viewModel::openForm,
                                onNavigate = viewModel::navigateTo
                            )

                            DukaanDestination.SETTINGS -> SettingsScreen(
                                businessProfile = profile,
                                isSaving = uiState.isSavingProfile,
                                errorMessage = uiState.profileError?.let { MessageLocalizer.localize(localizedContext, it) },
                                onLanguageSelected = viewModel::selectLanguage,
                                onSaveProfile = viewModel::saveBusinessProfile,
                                onToggleDarkMode = viewModel::toggleDarkMode,
                                onBackToDashboard = { viewModel.navigateTo(DukaanDestination.DASHBOARD) }
                            )

                            DukaanDestination.REPORTS -> YearlyHisaabScreen(
                                uiState = uiState,
                                onSelectPeriod = viewModel::selectHisaabPeriod,
                                onNotify = viewModel::notifyMessage,
                                onBackToDashboard = { viewModel.navigateTo(DukaanDestination.DASHBOARD) }
                            )

                            else -> ModuleFoundationScreen(
                                destination = destination,
                                uiState = uiState,
                                onSearchChange = viewModel::updateSearchQuery,
                                onFilterSelect = viewModel::selectFilter,
                                onOpenForm = viewModel::openForm,
                                onEditProduct = viewModel::openEditProduct,
                                onEditCustomer = viewModel::openEditCustomer,
                                onRecordPayment = viewModel::openRecordPayment,
                                onEditSupplier = viewModel::openEditSupplier,
                                onPaySupplier = viewModel::openRecordSupplierPayment,
                                onReturnSale = viewModel::openRecordSalesReturn,
                                onReceivePurchase = viewModel::openReceivePurchase,
                                onRequestDelete = viewModel::requestDelete,
                                onBackToDashboard = { viewModel.navigateTo(DukaanDestination.DASHBOARD) }
                            )
                        }
                    }
                }
            }
        }

        if (isCompact) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    DukaanSidebar(
                        currentDestination = uiState.currentDestination,
                        businessProfile = profile,
                        lowStockBadgeCount = alertCount,
                        onSelectDestination = { destination ->
                            viewModel.navigateTo(destination)
                            scope.launch { drawerState.close() }
                        }
                    )
                }
            ) {
                mainContent()
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                DukaanSidebar(
                    currentDestination = uiState.currentDestination,
                    businessProfile = profile,
                    lowStockBadgeCount = alertCount,
                    onSelectDestination = viewModel::navigateTo,
                    modifier = Modifier.fillMaxHeight()
                )
                Column(modifier = Modifier.weight(1f)) {
                    mainContent()
                }
            }
        }
    }

    val localizedFormError = uiState.formError?.let { MessageLocalizer.localize(localizedContext, it) }

    when (uiState.activeForm) {
        ActiveModalForm.NEW_SALE -> {
            NewSaleFormDialog(
                products = uiState.snapshot.products,
                customers = uiState.snapshot.customers,
                currencyCode = profile.currencyCode,
                externalError = localizedFormError,
                onClearError = viewModel::clearFormError,
                onAddProductClick = { viewModel.openForm(ActiveModalForm.ADD_PRODUCT) },
                onDismiss = viewModel::dismissForm,
                onSubmit = viewModel::submitQuickSale
            )
        }
        ActiveModalForm.LOG_EXPENSE -> {
            LogExpenseFormDialog(
                currencyCode = profile.currencyCode,
                externalError = localizedFormError,
                onClearError = viewModel::clearFormError,
                onDismiss = viewModel::dismissForm,
                onSubmit = viewModel::submitExpense
            )
        }
        ActiveModalForm.ADD_PRODUCT, ActiveModalForm.EDIT_PRODUCT -> {
            ProductFormDialog(
                initialProduct = if (uiState.activeForm == ActiveModalForm.EDIT_PRODUCT) uiState.editingProduct else null,
                currencyCode = profile.currencyCode,
                businessType = profile.businessType,
                externalError = localizedFormError,
                onClearError = viewModel::clearFormError,
                onDismiss = viewModel::dismissForm,
                onSubmit = viewModel::submitProduct
            )
        }
        ActiveModalForm.ADD_CUSTOMER, ActiveModalForm.EDIT_CUSTOMER -> {
            CustomerFormDialog(
                initialCustomer = if (uiState.activeForm == ActiveModalForm.EDIT_CUSTOMER) uiState.editingCustomer else null,
                currencyCode = profile.currencyCode,
                externalError = localizedFormError,
                onClearError = viewModel::clearFormError,
                onDismiss = viewModel::dismissForm,
                onSubmit = viewModel::submitCustomer
            )
        }
        ActiveModalForm.RECORD_CUSTOMER_PAYMENT -> {
            val targetCustomer = uiState.payingCustomer
            if (targetCustomer != null) {
                RecordCustomerPaymentDialog(
                    customer = targetCustomer,
                    currencyCode = profile.currencyCode,
                    externalError = localizedFormError,
                    onClearError = viewModel::clearFormError,
                    onDismiss = viewModel::dismissForm,
                    onSubmit = viewModel::submitCustomerPayment
                )
            }
        }
        ActiveModalForm.ADD_SUPPLIER, ActiveModalForm.EDIT_SUPPLIER -> {
            SupplierFormDialog(
                initialSupplier = if (uiState.activeForm == ActiveModalForm.EDIT_SUPPLIER) uiState.editingSupplier else null,
                currencyCode = profile.currencyCode,
                businessType = profile.businessType,
                externalError = localizedFormError,
                onClearError = viewModel::clearFormError,
                onDismiss = viewModel::dismissForm,
                onSubmit = viewModel::submitSupplier
            )
        }
        ActiveModalForm.RECORD_PURCHASE -> {
            RecordPurchaseDialog(
                products = uiState.snapshot.products,
                suppliers = uiState.snapshot.suppliers,
                currencyCode = profile.currencyCode,
                externalError = localizedFormError,
                onClearError = viewModel::clearFormError,
                onDismiss = viewModel::dismissForm,
                onSubmit = viewModel::submitStockPurchase
            )
        }
        ActiveModalForm.RECEIVE_PURCHASE -> {
            val po = uiState.receivingPurchase
            if (po != null) {
                ReceivePurchaseDialog(
                    purchase = po,
                    products = uiState.snapshot.products,
                    currencyCode = profile.currencyCode,
                    externalError = localizedFormError,
                    onClearError = viewModel::clearFormError,
                    onDismiss = viewModel::dismissForm,
                    onSubmit = viewModel::submitReceivePurchase
                )
            }
        }
        ActiveModalForm.RECORD_SUPPLIER_PAYMENT -> {
            val supplier = uiState.payingSupplier
            if (supplier != null) {
                RecordSupplierPaymentDialog(
                    supplier = supplier,
                    currencyCode = profile.currencyCode,
                    externalError = localizedFormError,
                    onClearError = viewModel::clearFormError,
                    onDismiss = viewModel::dismissForm,
                    onSubmit = viewModel::submitSupplierPayment
                )
            }
        }
        ActiveModalForm.RECORD_SALES_RETURN -> {
            val sale = uiState.returningSale
            if (sale != null) {
                RecordSalesReturnDialog(
                    sale = sale,
                    currencyCode = profile.currencyCode,
                    externalError = localizedFormError,
                    onClearError = viewModel::clearFormError,
                    onDismiss = viewModel::dismissForm,
                    onSubmit = viewModel::submitSalesReturn
                )
            }
        }
        ActiveModalForm.RECORD_OTHER_INCOME -> {
            RecordOtherIncomeDialog(
                currencyCode = profile.currencyCode,
                externalError = localizedFormError,
                onClearError = viewModel::clearFormError,
                onDismiss = viewModel::dismissForm,
                onSubmit = viewModel::submitOtherIncome
            )
        }
        ActiveModalForm.RECORD_ACCOUNT_TX -> {
            AccountTransactionDialog(
                currencyCode = profile.currencyCode,
                externalError = localizedFormError,
                onClearError = viewModel::clearFormError,
                onDismiss = viewModel::dismissForm,
                onSubmit = viewModel::submitAccountTransaction
            )
        }
        ActiveModalForm.NONE -> Unit
    }

    val deleteTarget = uiState.pendingDelete
    if (deleteTarget != null) {
        val targetName = when (deleteTarget) {
            is DeleteTarget.ProductTarget -> deleteTarget.name
            is DeleteTarget.CustomerTarget -> deleteTarget.name
            is DeleteTarget.SupplierTarget -> deleteTarget.name
        }
        ConfirmDeleteDialog(
            itemName = targetName,
            onDismiss = viewModel::dismissDelete,
            onConfirm = viewModel::confirmDelete
        )
    }
}
