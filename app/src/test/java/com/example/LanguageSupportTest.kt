package com.example

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BusinessType
import com.example.data.repository.DataStoreBusinessProfileStore
import com.example.data.repository.LocalSeedRepository
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import com.example.util.MessageLocalizer
import com.example.util.PkrFormatter
import com.example.viewmodel.DukaanViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LanguageSupportTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `english and urdu resources resolve correctly with expected script and layout direction`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()

        val enContext = LocaleHelper.createLocalizedContext(baseContext, AppLanguage.ENGLISH)
        val urContext = LocaleHelper.createLocalizedContext(baseContext, AppLanguage.URDU)

        assertEquals("Dashboard", enContext.getString(R.string.nav_dashboard))
        assertEquals("ڈیش بورڈ", urContext.getString(R.string.nav_dashboard))

        assertEquals("New Sale", enContext.getString(R.string.action_quick_sale))
        assertEquals("نئی فروخت", urContext.getString(R.string.action_quick_sale))

        assertEquals("Credit (Udhaar)", enContext.getString(R.string.method_khata))
        assertEquals("ادھار", urContext.getString(R.string.method_khata))

        assertEquals(View.LAYOUT_DIRECTION_LTR, enContext.resources.configuration.layoutDirection)
        assertEquals(View.LAYOUT_DIRECTION_RTL, urContext.resources.configuration.layoutDirection)

        // Dashboard & chart titles, legends, weekdays, weeks, and empty states
        assertEquals("Cashflow Overview", enContext.getString(R.string.dashboard_cashflow_title))
        assertEquals("آمدنی اور اخراجات کا جائزہ", urContext.getString(R.string.dashboard_cashflow_title))

        assertEquals("Sales (PKR)", enContext.getString(R.string.dashboard_chart_sales, "PKR"))
        assertEquals("فروخت (PKR)", urContext.getString(R.string.dashboard_chart_sales, "PKR"))

        assertEquals("Expenses (PKR)", enContext.getString(R.string.dashboard_chart_expenses, "PKR"))
        assertEquals("اخراجات (PKR)", urContext.getString(R.string.dashboard_chart_expenses, "PKR"))

        assertEquals("Mon", enContext.getString(R.string.chart_day_mon))
        assertEquals("پیر", urContext.getString(R.string.chart_day_mon))
        assertEquals("W1", enContext.getString(R.string.chart_week_label, "1"))
        assertEquals("ہفتہ 1", urContext.getString(R.string.chart_week_label, "1"))

        assertEquals("No transactions recorded in this period yet.", enContext.getString(R.string.empty_chart))
        assertEquals("اس مدت میں ابھی تک کوئی لین دین درج نہیں ہوا۔", urContext.getString(R.string.empty_chart))
        assertEquals("Cash & Wallets", enContext.getString(R.string.dashboard_wallets_title))
        assertEquals("نقد اور موبائل اکاؤنٹس", urContext.getString(R.string.dashboard_wallets_title))
        assertEquals("Walk-in (no account)", enContext.getString(R.string.walk_in_customer))
        assertEquals("عام گاہک (بغیر کھاتہ)", urContext.getString(R.string.walk_in_customer))
    }

    @Test
    fun `message localizer translates validation and toast messages in english and urdu`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = LocaleHelper.createLocalizedContext(baseContext, AppLanguage.ENGLISH)
        val urContext = LocaleHelper.createLocalizedContext(baseContext, AppLanguage.URDU)

        assertEquals(
            "Product name is required.",
            MessageLocalizer.localize(enContext, "Product name is required.")
        )
        assertEquals(
            urContext.getString(R.string.msg_product_name_required),
            MessageLocalizer.localize(urContext, "Product name is required.")
        )

        val urSaleSaved = MessageLocalizer.localize(urContext, "Sale INV-1001 saved.")
        assertTrue(urSaleSaved.contains("\u2066INV-1001\u2069"))
        assertTrue(urSaleSaved != "Sale INV-1001 saved.")

        val urStock = MessageLocalizer.localize(urContext, "Only 3 pcs left in stock.")
        assertTrue(urStock.contains("\u20663\u2069"))
        assertTrue(urStock.contains("pcs"))
        assertTrue(urStock != "Only 3 pcs left in stock.")

        val enItemAdded = MessageLocalizer.localize(enContext, "Sugar added.")
        assertEquals("Sugar added.", enItemAdded)
        val urItemAdded = MessageLocalizer.localize(urContext, "Sugar added.")
        assertEquals(urContext.getString(R.string.msg_item_added, "Sugar"), urItemAdded)
    }

    @Test
    fun `pkr formatter wraps numbers and percentages in unicode ltr isolates`() {
        val formatted = PkrFormatter.format(145000.0, currencyCode = "PKR")
        assertTrue(formatted.startsWith("\u2066"))
        assertTrue(formatted.endsWith("\u2069"))
        assertTrue(formatted.contains("Rs. 145,000"))

        val compact = PkrFormatter.formatCompact(1250000.0, currencyCode = "PKR")
        assertTrue(compact.startsWith("\u2066"))
        assertTrue(compact.endsWith("\u2069"))
        assertTrue(compact.contains("Rs. 1.25M"))

        val pct = PkrFormatter.formatPercent(11.8)
        assertTrue(pct.startsWith("\u2066"))
        assertTrue(pct.endsWith("\u2069"))
        assertTrue(pct.contains("+11.8%"))
    }

    @Test
    fun `selected urdu language persists in datastore and restores after simulated restart`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = DataStoreBusinessProfileStore(context)

        // Reset to default English first
        store.setLanguage(AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, store.profile.first().language)

        // First app session switches to Urdu and immediately saves business profile
        val firstViewModel = DukaanViewModel(
            repository = LocalSeedRepository(),
            profileStore = store
        )
        firstViewModel.selectLanguage(AppLanguage.URDU)
        firstViewModel.saveBusinessProfile(
            ownerName = "Ahmed Khan",
            businessName = "Khan Traders",
            businessType = BusinessType.GENERAL_STORE,
            phoneNumber = "+92 300 1234567",
            address = "Main Bazaar",
            currencyCode = "PKR"
        )

        // Wait for DataStore IO write to commit
        val savedProfile = withTimeout(5_000) {
            store.profile.first { it.isSetupCompleted && it.language == AppLanguage.URDU }
        }
        assertEquals(AppLanguage.URDU.code, savedProfile.languageCode)
        assertEquals("Ahmed Khan", savedProfile.ownerName)
        assertEquals("Khan Traders", savedProfile.businessName)

        // Simulate app restart with a fresh ViewModel and DataStore wrapper instance
        val restartedStore = DataStoreBusinessProfileStore(context)
        val restartedViewModel = DukaanViewModel(
            repository = LocalSeedRepository(),
            profileStore = restartedStore
        )

        val restoredState = withTimeout(5_000) {
            restartedViewModel.uiState.first { it.isProfileLoaded }
        }
        assertEquals(AppLanguage.URDU, restoredState.businessProfile.language)
        assertTrue(restoredState.businessProfile.isSetupCompleted)
        // User-entered names must never be auto-translated
        assertEquals("Ahmed Khan", restoredState.businessProfile.ownerName)
        assertEquals("Khan Traders", restoredState.businessProfile.businessName)

        // Reset back to English so tests remain clean
        store.setLanguage(AppLanguage.ENGLISH)
    }
}
