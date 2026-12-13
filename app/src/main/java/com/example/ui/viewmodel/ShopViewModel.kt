package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.ShopRepository
import com.example.data.model.CartItem
import com.example.data.model.Category
import com.example.data.model.ContactMessage
import com.example.data.model.CustomerNotification
import com.example.data.model.Order
import com.example.data.model.PaymentTransaction
import com.example.data.model.Product
import com.example.data.model.ProductSortOption
import com.example.data.model.RecentlyViewed
import com.example.data.model.SavedAddress
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WishlistItem
import com.example.data.payment.GatewayVerificationResult
import com.example.data.payment.UpiPaymentGateway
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

class ShopViewModel(
    private val repository: ShopRepository,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(
        fallbackMessage: String
    ): StateFlow<UiState<T>> = this
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.localizedMessage ?: fallbackMessage))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists()
        }
    }

    val isAdmin: StateFlow<Boolean> = repository.observeIsAdmin(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            emit(false)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val storeSettings: StateFlow<StoreSettings> = repository.observeStoreSettings()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(StoreSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StoreSettings())

    val categoriesState: StateFlow<UiState<List<Category>>> =
        repository.observeActiveCategories().toUiStateFlow("Failed to load categories")

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeAvailableProducts().toUiStateFlow("Failed to load products")

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("Failed to load profile")

    val cartState: StateFlow<UiState<List<CartItem>>> =
        repository.observeCart(currentUserId).toUiStateFlow("Failed to load cart")

    val wishlistState: StateFlow<UiState<List<WishlistItem>>> =
        repository.observeWishlist(currentUserId).toUiStateFlow("Failed to load wishlist")

    val addressesState: StateFlow<UiState<List<SavedAddress>>> =
        repository.observeSavedAddresses(currentUserId).toUiStateFlow("Failed to load addresses")

    val recentlyViewedState: StateFlow<UiState<List<RecentlyViewed>>> =
        repository.observeRecentlyViewed(currentUserId).toUiStateFlow("Failed to load recently viewed")

    val notificationsState: StateFlow<UiState<List<CustomerNotification>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow("Failed to load notifications")

    val ordersState: StateFlow<UiState<List<Order>>> =
        repository.observeCustomerOrders(currentUserId).toUiStateFlow("Failed to load orders")

    val paymentsState: StateFlow<UiState<List<PaymentTransaction>>> =
        repository.observeCustomerPayments(currentUserId).toUiStateFlow("Failed to load payments")

    val messagesState: StateFlow<UiState<List<ContactMessage>>> =
        repository.observeCustomerMessages(currentUserId).toUiStateFlow("Failed to load messages")

    // Catalog Search, Filter, and Sort
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _selectedCollectionTag = MutableStateFlow<String?>(null)
    val selectedCollectionTag: StateFlow<String?> = _selectedCollectionTag.asStateFlow()

    private val _offersOnly = MutableStateFlow(false)
    val offersOnly: StateFlow<Boolean> = _offersOnly.asStateFlow()

    private val _sortOption = MutableStateFlow(ProductSortOption.FEATURED)
    val sortOption: StateFlow<ProductSortOption> = _sortOption.asStateFlow()

    val filteredProductsState: StateFlow<UiState<List<Product>>> = combine(
        productsState,
        searchQuery,
        selectedCategoryId,
        selectedCollectionTag,
        offersOnly,
        sortOption
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val state = values[0] as UiState<List<Product>>
        val query = (values[1] as String).trim().lowercase()
        val catId = values[2] as String?
        val collectionTag = values[3] as String?
        val offers = values[4] as Boolean
        val sort = values[5] as ProductSortOption

        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                var list = state.data
                if (query.isNotEmpty()) {
                    list = list.filter {
                        it.name.lowercase().contains(query) ||
                            it.description.lowercase().contains(query) ||
                            it.categoryName.lowercase().contains(query) ||
                            it.collectionTag.lowercase().contains(query)
                    }
                }
                if (!catId.isNullOrBlank()) {
                    list = list.filter { it.categoryId == catId }
                }
                if (!collectionTag.isNullOrBlank()) {
                    list = list.filter { it.collectionTag.equals(collectionTag, ignoreCase = true) }
                }
                if (offers) {
                    list = list.filter { it.hasDiscount || it.offerBadge.isNotBlank() }
                }
                list = when (sort) {
                    ProductSortOption.FEATURED -> list.sortedWith(
                        compareByDescending<Product> { it.featured }.thenByDescending { it.salesCount }
                    )
                    ProductSortOption.PRICE_LOW_TO_HIGH -> list.sortedBy { it.effectivePriceInr }
                    ProductSortOption.PRICE_HIGH_TO_LOW -> list.sortedByDescending { it.effectivePriceInr }
                    ProductSortOption.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                UiState.Success(list)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _paymentVerificationStatus = MutableStateFlow<String?>(null)
    val paymentVerificationStatus: StateFlow<String?> = _paymentVerificationStatus.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(categoryId: String?) {
        _selectedCategoryId.value = categoryId
    }

    fun selectCollection(tag: String?) {
        _selectedCollectionTag.value = tag
    }

    fun setOffersOnly(enabled: Boolean) {
        _offersOnly.value = enabled
    }

    fun setSortOption(option: ProductSortOption) {
        _sortOption.value = option
    }

    fun clearCatalogFilters() {
        _searchQuery.value = ""
        _selectedCategoryId.value = null
        _selectedCollectionTag.value = null
        _offersOnly.value = false
        _sortOption.value = ProductSortOption.FEATURED
    }

    fun addToCart(product: Product, quantity: Long = 1L) {
        viewModelScope.launch {
            val res = repository.addToCart(product, quantity)
            res.onSuccess {
                _events.emit("Added ${product.name} to cart")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Unable to add to cart")
            }
        }
    }

    fun updateCartQuantity(productId: String, quantity: Long) {
        viewModelScope.launch {
            repository.updateCartQuantity(productId, quantity).onFailure {
                _events.emit(it.localizedMessage ?: "Failed to update cart")
            }
        }
    }

    fun removeFromCart(productId: String) {
        viewModelScope.launch {
            repository.removeFromCart(productId).onSuccess {
                _events.emit("Removed item from cart")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to remove item")
            }
        }
    }

    fun toggleWishlist(product: Product, currentlyWishlisted: Boolean) {
        viewModelScope.launch {
            repository.toggleWishlist(product, currentlyWishlisted).onSuccess {
                _events.emit(if (currentlyWishlisted) "Removed from wishlist" else "Saved to wishlist")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Unable to update wishlist")
            }
        }
    }

    fun recordProductViewed(productId: String) {
        viewModelScope.launch {
            repository.recordRecentlyViewed(productId)
        }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateUserProfile(profile).onSuccess {
                _events.emit("Profile saved successfully")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to save profile")
            }
            _isBusy.value = false
        }
    }

    fun saveAddress(address: SavedAddress, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveAddress(address).onSuccess {
                _events.emit("Delivery address saved")
                onSuccess()
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to save address")
            }
            _isBusy.value = false
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            repository.deleteAddress(addressId).onSuccess {
                _events.emit("Address deleted")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to delete address")
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun placeOrder(
        customerName: String,
        customerEmail: String,
        mobileNumber: String,
        deliveryAddress: String,
        city: String,
        state: String,
        pinCode: String,
        cartItems: List<CartItem>,
        settings: StoreSettings,
        onOrderCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _paymentVerificationStatus.value = null
            val result = repository.placeOrder(
                customerName = customerName,
                customerEmail = customerEmail,
                mobileNumber = mobileNumber,
                deliveryAddress = deliveryAddress,
                city = city,
                state = state,
                pinCode = pinCode,
                cartItems = cartItems,
                storeSettings = settings
            )
            _isBusy.value = false
            result.onSuccess { orderId ->
                onOrderCreated(orderId)
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Could not place order")
            }
        }
    }

    fun verifyOrderPaymentWithServer(order: Order, settings: StoreSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = UpiPaymentGateway.verifyWithServerEndpoint(
                endpointUrl = settings.upiVerificationEndpointUrl,
                orderId = order.id,
                userId = currentUserId,
                amountInr = order.totalAmountInr,
                merchantId = settings.upiGatewayMerchantId,
                gatewayProvider = settings.upiGatewayProvider
            )
            _isBusy.value = false
            _paymentVerificationStatus.value = when (result) {
                is GatewayVerificationResult.Verified ->
                    "Gateway confirmed payment (Ref: ${result.referenceId.ifBlank { "Verified" }}). Status syncs via webhook."
                is GatewayVerificationResult.Pending ->
                    result.message
                is GatewayVerificationResult.Failed ->
                    "Verification failed: ${result.message}"
                is GatewayVerificationResult.EndpointUnconfigured ->
                    result.message
            }
        }
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.cancelOrderByCustomer(orderId).onSuccess {
                _events.emit("Order cancelled")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Unable to cancel order")
            }
            _isBusy.value = false
        }
    }

    fun submitContactMessage(
        name: String,
        email: String,
        mobile: String,
        message: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitContactMessage(name, email, mobile, message).onSuccess {
                _events.emit("Thank you! Your message has been sent to Shop with Rajathraj Naik.")
                onSuccess()
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to submit message")
            }
            _isBusy.value = false
        }
    }
}
