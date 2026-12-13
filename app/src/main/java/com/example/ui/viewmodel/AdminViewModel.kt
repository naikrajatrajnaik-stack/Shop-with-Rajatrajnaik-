package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.ShopRepository
import com.example.data.model.Category
import com.example.data.model.ContactMessage
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.Product
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.safeOrderStatus
import com.example.data.model.safePaymentStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class AdminSalesAnalytics(
    val totalOrders: Int = 0,
    val totalSalesInr: Long = 0L,
    val dailySalesInr: Long = 0L,
    val weeklySalesInr: Long = 0L,
    val monthlySalesInr: Long = 0L,
    val totalCustomers: Int = 0,
    val totalProducts: Int = 0,
    val pendingOrders: Int = 0,
    val processingOrders: Int = 0,
    val deliveredOrders: Int = 0,
    val cancelledOrders: Int = 0,
    val confirmedPayments: Int = 0,
    val pendingPayments: Int = 0,
    val failedPayments: Int = 0,
    val topProducts: List<Pair<String, Long>> = emptyList()
)

class AdminViewModel(
    private val repository: ShopRepository,
    val adminUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(fallbackMessage: String): StateFlow<UiState<T>> = this
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.localizedMessage ?: fallbackMessage))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allProductsState: StateFlow<UiState<List<Product>>> =
        repository.observeAllProducts().toUiStateFlow("Failed to load products")

    val allCategoriesState: StateFlow<UiState<List<Category>>> =
        repository.observeAllCategories().toUiStateFlow("Failed to load categories")

    val allOrdersState: StateFlow<UiState<List<Order>>> =
        repository.observeAllOrders().toUiStateFlow("Failed to load orders")

    val allCustomersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeAllCustomers().toUiStateFlow("Failed to load customers")

    val allPaymentsState: StateFlow<UiState<List<PaymentTransaction>>> =
        repository.observeAllPayments().toUiStateFlow("Failed to load payments")

    val allMessagesState: StateFlow<UiState<List<ContactMessage>>> =
        repository.observeAllMessages().toUiStateFlow("Failed to load messages")

    val storeSettingsState: StateFlow<StoreSettings> = repository.observeStoreSettings()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(StoreSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StoreSettings())

    val analyticsState: StateFlow<AdminSalesAnalytics> = combine(
        allOrdersState,
        allCustomersState,
        allProductsState,
        allPaymentsState
    ) { ordersUi, customersUi, productsUi, paymentsUi ->
        val orders = (ordersUi as? UiState.Success)?.data.orEmpty()
        val customers = (customersUi as? UiState.Success)?.data.orEmpty()
        val products = (productsUi as? UiState.Success)?.data.orEmpty()
        val payments = (paymentsUi as? UiState.Success)?.data.orEmpty()

        val nowMs = System.currentTimeMillis()
        val dayCutoff = nowMs - TimeUnit.DAYS.toMillis(1)
        val weekCutoff = nowMs - TimeUnit.DAYS.toMillis(7)
        val monthCutoff = nowMs - TimeUnit.DAYS.toMillis(30)

        val revenueOrders = orders.filter {
            safeOrderStatus(it.orderStatus) != OrderStatus.CANCELLED &&
                safePaymentStatus(it.paymentStatus) == PaymentStatus.CONFIRMED
        }

        val productSales = mutableMapOf<String, Long>()
        orders.filter { safeOrderStatus(it.orderStatus) != OrderStatus.CANCELLED }.forEach { order ->
            order.items.forEach { item ->
                productSales[item.productName] = (productSales[item.productName] ?: 0L) + item.quantity
            }
        }

        AdminSalesAnalytics(
            totalOrders = orders.size,
            totalSalesInr = revenueOrders.sumOf { it.totalAmountInr },
            dailySalesInr = revenueOrders.filter { (it.createdAt?.toDate()?.time ?: 0L) >= dayCutoff }
                .sumOf { it.totalAmountInr },
            weeklySalesInr = revenueOrders.filter { (it.createdAt?.toDate()?.time ?: 0L) >= weekCutoff }
                .sumOf { it.totalAmountInr },
            monthlySalesInr = revenueOrders.filter { (it.createdAt?.toDate()?.time ?: 0L) >= monthCutoff }
                .sumOf { it.totalAmountInr },
            totalCustomers = customers.size,
            totalProducts = products.size,
            pendingOrders = orders.count { safeOrderStatus(it.orderStatus) == OrderStatus.ORDER_PLACED },
            processingOrders = orders.count {
                safeOrderStatus(it.orderStatus) in listOf(
                    OrderStatus.PAYMENT_CONFIRMED,
                    OrderStatus.PROCESSING,
                    OrderStatus.PACKED,
                    OrderStatus.SHIPPED,
                    OrderStatus.OUT_FOR_DELIVERY
                )
            },
            deliveredOrders = orders.count { safeOrderStatus(it.orderStatus) == OrderStatus.DELIVERED },
            cancelledOrders = orders.count { safeOrderStatus(it.orderStatus) == OrderStatus.CANCELLED },
            confirmedPayments = payments.count { safePaymentStatus(it.status) == PaymentStatus.CONFIRMED },
            pendingPayments = payments.count { safePaymentStatus(it.status) == PaymentStatus.PENDING_VERIFICATION },
            failedPayments = payments.count { safePaymentStatus(it.status) == PaymentStatus.FAILED },
            topProducts = productSales.entries.sortedByDescending { it.value }.take(8).map { it.key to it.value }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminSalesAnalytics())

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun saveCategory(category: Category, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveCategory(category).onSuccess {
                _events.emit("Category saved")
                onDone()
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to save category")
            }
            _isSaving.value = false
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId).onSuccess {
                _events.emit("Category deleted")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to delete category")
            }
        }
    }

    fun saveProduct(product: Product, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveProduct(product).onSuccess {
                _events.emit("Product saved")
                onDone()
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to save product")
            }
            _isSaving.value = false
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(productId).onSuccess {
                _events.emit("Product deleted")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to delete product")
            }
        }
    }

    fun updateOrder(
        order: Order,
        newOrderStatus: OrderStatus,
        newPaymentStatus: PaymentStatus,
        trackingCarrier: String,
        trackingId: String,
        trackingNotes: String,
        gatewayReferenceId: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.updateOrderByAdmin(
                order = order,
                newOrderStatus = newOrderStatus,
                newPaymentStatus = newPaymentStatus,
                trackingCarrier = trackingCarrier,
                trackingId = trackingId,
                trackingNotes = trackingNotes,
                gatewayReferenceId = gatewayReferenceId
            ).onSuccess {
                _events.emit("Order updated & customer notified")
                onDone()
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to update order")
            }
            _isSaving.value = false
        }
    }

    fun saveStoreSettings(settings: StoreSettings) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveStoreSettings(settings).onSuccess {
                _events.emit("Store settings saved")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to save store settings")
            }
            _isSaving.value = false
        }
    }

    fun updateMessageStatus(messageId: String, status: String) {
        viewModelScope.launch {
            repository.updateMessageStatus(messageId, status).onSuccess {
                _events.emit("Message marked $status")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to update message status")
            }
        }
    }
}
