package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.model.CartItem
import com.example.data.model.Category
import com.example.data.model.ContactMessage
import com.example.data.model.CustomerNotification
import com.example.data.model.OWNER_ADMIN_EMAIL
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.Product
import com.example.data.model.RecentlyViewed
import com.example.data.model.SavedAddress
import com.example.data.model.StoreSettings
import com.example.data.model.UserProfile
import com.example.data.model.WishlistItem
import com.example.data.model.isValidIndianMobile
import com.example.data.model.isValidIndianPinCode
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    private fun <T> Flow<T>.logAndRethrowFirestoreErrors(uid: String, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, OperationType.LIST, path)
            }
            throw error
        }

    // --- Admin Role Check ---

    fun observeIsAdmin(userId: String): Flow<Boolean> = flow {
        val current = auth.currentUser
        if (current != null &&
            current.uid == userId &&
            current.email?.equals(OWNER_ADMIN_EMAIL, ignoreCase = true) == true &&
            current.isEmailVerified
        ) {
            emit(true)
            return@flow
        }
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { snapshot -> snapshot.exists() }
                .catch { error ->
                    if (error is CancellationException) {
                        val fsErr = generateSequence<Throwable>(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null) throw error
                    }
                    emit(false)
                }
        )
    }

    // --- Store Settings ---

    fun observeStoreSettings(): Flow<StoreSettings> = flow {
        val uid = requireUserId()
        val path = "store_settings/config"
        emitAll(
            db.collection("store_settings").document("config")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StoreSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: StoreSettings()
                    } else {
                        StoreSettings()
                    }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun saveStoreSettings(settings: StoreSettings): Result<Unit> {
        val path = "store_settings/config"
        return try {
            requireUserId()
            require(settings.shopName.trim().length in 2..80) { "Shop name must be 2 to 80 characters." }
            require(settings.contactEmail.trim().length in 3..120) { "Contact email is required." }
            require(settings.deliveryChargeInr in 0..10000) { "Delivery charge must be between ₹0 and ₹10,000." }
            require(settings.estimatedDeliveryWindow.trim().length in 2..80) { "Estimated delivery window is required." }

            val payload = mapOf(
                "shopName" to settings.shopName.trim(),
                "tagline" to settings.tagline.trim().take(160),
                "logoUrl" to settings.logoUrl.trim(),
                "heroBannerTitle" to settings.heroBannerTitle.trim().take(120),
                "heroBannerSubtitle" to settings.heroBannerSubtitle.trim().take(250),
                "heroBannerImageUrl" to settings.heroBannerImageUrl.trim(),
                "promoText" to settings.promoText.trim().take(200),
                "contactEmail" to settings.contactEmail.trim().take(120),
                "contactPhone" to settings.contactPhone.trim().take(30),
                "storeAddress" to settings.storeAddress.trim().take(300),
                "aboutDescription" to settings.aboutDescription.trim().take(4000),
                "shoppingPolicyText" to settings.shoppingPolicyText.trim().take(6000),
                "privacyPolicyText" to settings.privacyPolicyText.trim().take(6000),
                "termsText" to settings.termsText.trim().take(6000),
                "deliveryChargeInr" to settings.deliveryChargeInr,
                "freeDeliveryThresholdInr" to settings.freeDeliveryThresholdInr.coerceIn(0L, 500000L),
                "estimatedDeliveryWindow" to settings.estimatedDeliveryWindow.trim().take(80),
                "upiVpa" to settings.upiVpa.trim().take(120),
                "upiMerchantName" to settings.upiMerchantName.trim().take(120),
                "upiGatewayProvider" to settings.upiGatewayProvider.trim().take(80),
                "upiGatewayMerchantId" to settings.upiGatewayMerchantId.trim().take(120),
                "upiVerificationEndpointUrl" to settings.upiVerificationEndpointUrl.trim().take(500),
                "showTrendingSection" to settings.showTrendingSection,
                "showNewArrivalsSection" to settings.showNewArrivalsSection,
                "showFeaturedSection" to settings.showFeaturedSection,
                "showBestSellersSection" to settings.showBestSellersSection,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("store_settings").document("config").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Categories ---

    fun observeActiveCategories(): Flow<List<Category>> = flow {
        val uid = requireUserId()
        val path = "categories"
        emitAll(
            db.collection("categories")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayOrder }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    fun observeAllCategories(): Flow<List<Category>> = flow {
        val uid = requireUserId()
        val path = "categories"
        emitAll(
            db.collection("categories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayOrder }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun saveCategory(category: Category): Result<String> {
        val isCreate = category.id.isBlank()
        val docRef = if (isCreate) {
            db.collection("categories").document()
        } else {
            db.collection("categories").document(category.id)
        }
        return try {
            requireUserId()
            val name = category.name.trim()
            require(name.isNotEmpty() && name.length <= 80) { "Category name must be 1 to 80 characters." }

            if (isCreate) {
                val payload = mapOf(
                    "name" to name,
                    "description" to category.description.trim().take(400),
                    "imageUri" to category.imageUri.trim(),
                    "displayOrder" to category.displayOrder.coerceIn(0L, 10000L),
                    "active" to category.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "name" to name,
                    "description" to category.description.trim().take(400),
                    "imageUri" to category.imageUri.trim(),
                    "displayOrder" to category.displayOrder.coerceIn(0L, 10000L),
                    "active" to category.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val path = "categories/$categoryId"
        return try {
            requireUserId()
            require(categoryId.isNotBlank()) { "Category ID required." }
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Products ---

    fun observeAvailableProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection("products")
                .whereEqualTo("available", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    fun observeAllProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection("products")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun saveProduct(product: Product): Result<String> {
        val isCreate = product.id.isBlank()
        val docRef = if (isCreate) {
            db.collection("products").document()
        } else {
            db.collection("products").document(product.id)
        }
        return try {
            requireUserId()
            val name = product.name.trim()
            require(name.isNotEmpty() && name.length <= 140) { "Product name must be 1 to 140 characters." }
            require(product.categoryId.isNotBlank()) { "Please select a category." }
            require(product.priceInr in 1..10000000) { "Price must be at least ₹1." }
            require(product.discountPriceInr in 0..product.priceInr) { "Discount price cannot exceed MRP." }
            require(product.stockQuantity in 0..1000000) { "Stock quantity must be 0 or more." }

            val cleanImages = product.imageUrls.map { it.trim() }.filter { it.isNotEmpty() }.take(6)

            if (isCreate) {
                val payload = mapOf(
                    "name" to name,
                    "description" to product.description.trim().take(4000),
                    "categoryId" to product.categoryId.trim(),
                    "categoryName" to product.categoryName.trim().take(80),
                    "priceInr" to product.priceInr,
                    "discountPriceInr" to product.discountPriceInr,
                    "offerBadge" to product.offerBadge.trim().take(50),
                    "stockQuantity" to product.stockQuantity,
                    "available" to product.available,
                    "featured" to product.featured,
                    "trending" to product.trending,
                    "newArrival" to product.newArrival,
                    "bestSeller" to product.bestSeller,
                    "collectionTag" to product.collectionTag.trim().take(60),
                    "imageUrls" to cleanImages,
                    "salesCount" to product.salesCount.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "name" to name,
                    "description" to product.description.trim().take(4000),
                    "categoryId" to product.categoryId.trim(),
                    "categoryName" to product.categoryName.trim().take(80),
                    "priceInr" to product.priceInr,
                    "discountPriceInr" to product.discountPriceInr,
                    "offerBadge" to product.offerBadge.trim().take(50),
                    "stockQuantity" to product.stockQuantity,
                    "available" to product.available,
                    "featured" to product.featured,
                    "trending" to product.trending,
                    "newArrival" to product.newArrival,
                    "bestSeller" to product.bestSeller,
                    "collectionTag" to product.collectionTag.trim().take(60),
                    "imageUrls" to cleanImages,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank()) { "Product ID required." }
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Customer Profile & Addresses ---

    suspend fun ensureUserProfileExists(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(user.uid)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Valued Shopper"
                val email = user.email?.takeIf { it.isNotBlank() } ?: "customer@shop.in"
                val payload = mapOf(
                    "userId" to user.uid,
                    "name" to displayName.take(100),
                    "email" to email.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    fun observeAllCustomers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun updateUserProfile(profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            require(profile.name.trim().isNotEmpty() && profile.name.trim().length <= 100) { "Name is required (max 100 chars)." }
            require(profile.email.trim().length in 3..120) { "Valid email is required." }
            if (profile.mobileNumber.isNotBlank()) {
                require(isValidIndianMobile(profile.mobileNumber)) { "Mobile number must be 10 digits." }
            }
            if (profile.pinCode.isNotBlank()) {
                require(isValidIndianPinCode(profile.pinCode)) { "PIN code must be a valid 6-digit Indian PIN code." }
            }
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to profile.name.trim(),
                    "email" to profile.email.trim(),
                    "mobileNumber" to profile.mobileNumber.trim(),
                    "deliveryAddress" to profile.deliveryAddress.trim().take(400),
                    "city" to profile.city.trim().take(80),
                    "state" to profile.state.trim().take(80),
                    "pinCode" to profile.pinCode.trim(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != "" }
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "name" to profile.name.trim(),
                    "email" to profile.email.trim(),
                    "mobileNumber" to profile.mobileNumber.trim(),
                    "deliveryAddress" to profile.deliveryAddress.trim().take(400),
                    "city" to profile.city.trim().take(80),
                    "state" to profile.state.trim().take(80),
                    "pinCode" to profile.pinCode.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeSavedAddresses(userId: String): Flow<List<SavedAddress>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/addresses"
        emitAll(
            db.collection("users").document(userId).collection("addresses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedAddress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.defaultAddress }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun saveAddress(address: SavedAddress): Result<Unit> {
        val uid = requireUserId()
        val isCreate = address.id.isBlank()
        val docRef = if (isCreate) {
            db.collection("users").document(uid).collection("addresses").document()
        } else {
            db.collection("users").document(uid).collection("addresses").document(address.id)
        }
        return try {
            require(address.label.trim().isNotEmpty()) { "Address label (e.g. Home/Work) is required." }
            require(address.fullName.trim().isNotEmpty()) { "Full name is required." }
            require(isValidIndianMobile(address.mobileNumber)) { "Enter a valid 10-digit Indian mobile number." }
            require(address.addressLine.trim().length >= 3) { "Enter complete street/house address." }
            require(address.city.trim().isNotEmpty()) { "City is required." }
            require(address.state.trim().isNotEmpty()) { "State is required." }
            require(isValidIndianPinCode(address.pinCode)) { "Enter a valid 6-digit Indian PIN code." }

            if (isCreate) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "label" to address.label.trim().take(40),
                        "fullName" to address.fullName.trim().take(100),
                        "mobileNumber" to address.mobileNumber.trim(),
                        "addressLine" to address.addressLine.trim().take(300),
                        "city" to address.city.trim().take(80),
                        "state" to address.state.trim().take(80),
                        "pinCode" to address.pinCode.trim(),
                        "defaultAddress" to address.defaultAddress,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "label" to address.label.trim().take(40),
                        "fullName" to address.fullName.trim().take(100),
                        "mobileNumber" to address.mobileNumber.trim(),
                        "addressLine" to address.addressLine.trim().take(300),
                        "city" to address.city.trim().take(80),
                        "state" to address.state.trim().take(80),
                        "pinCode" to address.pinCode.trim(),
                        "defaultAddress" to address.defaultAddress,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("addresses").document(addressId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Cart & Wishlist & Recently Viewed & Notifications ---

    fun observeCart(userId: String): Flow<List<CartItem>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/cart"
        emitAll(
            db.collection("users").document(userId).collection("cart")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun addToCart(product: Product, quantityToAdd: Long = 1L): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("cart").document(product.id)
        return try {
            require(product.available && product.stockQuantity > 0) { "This product is currently out of stock." }
            require(quantityToAdd in 1..99) { "Quantity must be between 1 and 99." }
            val existingSnap = docRef.get().await()
            val imageUrl = product.imageUrls.firstOrNull().orEmpty()
            if (existingSnap.exists()) {
                val currentQty = existingSnap.getLong("quantity") ?: 1L
                val newQty = (currentQty + quantityToAdd).coerceAtMost(minOf(99L, product.stockQuantity))
                docRef.update(
                    mapOf(
                        "productName" to product.name.take(140),
                        "productImageUrl" to imageUrl,
                        "unitPriceInr" to product.effectivePriceInr,
                        "mrpInr" to product.priceInr,
                        "quantity" to newQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val clampedQty = quantityToAdd.coerceAtMost(minOf(99L, product.stockQuantity))
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "productId" to product.id,
                        "productName" to product.name.take(140),
                        "productImageUrl" to imageUrl,
                        "unitPriceInr" to product.effectivePriceInr,
                        "mrpInr" to product.priceInr,
                        "quantity" to clampedQty,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(productId: String, quantity: Long): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("cart").document(productId)
        return try {
            if (quantity <= 0L) {
                docRef.delete().await()
            } else {
                docRef.update(
                    mapOf(
                        "quantity" to quantity.coerceIn(1L, 99L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun removeFromCart(productId: String): Result<Unit> = updateCartQuantity(productId, 0L)

    fun observeWishlist(userId: String): Flow<List<WishlistItem>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/wishlist"
        emitAll(
            db.collection("users").document(userId).collection("wishlist")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WishlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun toggleWishlist(product: Product, currentlyWishlisted: Boolean): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("wishlist").document(product.id)
        return try {
            if (currentlyWishlisted) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "productId" to product.id,
                        "productName" to product.name.take(140),
                        "productImageUrl" to product.imageUrls.firstOrNull().orEmpty(),
                        "priceInr" to product.priceInr,
                        "discountPriceInr" to product.discountPriceInr,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeRecentlyViewed(userId: String): Flow<List<RecentlyViewed>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/recently_viewed"
        emitAll(
            db.collection("users").document(userId).collection("recently_viewed")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RecentlyViewed::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.viewedAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun recordRecentlyViewed(productId: String): Result<Unit> {
        val uid = requireUserId()
        if (productId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("recently_viewed").document(productId)
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "productId" to productId,
                    "viewedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeNotifications(userId: String): Flow<List<CustomerNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CustomerNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("notifications").document(notificationId)
        return try {
            docRef.update(mapOf("read" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Orders & UPI Payments ---

    fun observeCustomerOrders(userId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection("orders")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    fun observeAllOrders(): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection("orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    fun observeCustomerPayments(userId: String): Flow<List<PaymentTransaction>> = flow {
        val uid = requireUserId()
        val path = "payments"
        emitAll(
            db.collection("payments")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    fun observeAllPayments(): Flow<List<PaymentTransaction>> = flow {
        val uid = requireUserId()
        val path = "payments"
        emitAll(
            db.collection("payments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    /**
     * Places a new order in INR with UPI_ONLY method and PENDING_VERIFICATION payment status.
     * Also records a PaymentTransaction and CustomerNotification, and clears the cart.
     */
    suspend fun placeOrder(
        customerName: String,
        customerEmail: String,
        mobileNumber: String,
        deliveryAddress: String,
        city: String,
        state: String,
        pinCode: String,
        cartItems: List<CartItem>,
        storeSettings: StoreSettings
    ): Result<String> {
        val uid = requireUserId()
        val orderRef = db.collection("orders").document()
        val paymentRef = db.collection("payments").document()
        val notifRef = db.collection("users").document(uid).collection("notifications").document()

        return try {
            require(cartItems.isNotEmpty()) { "Your shopping cart is empty." }
            require(customerName.trim().length >= 2) { "Please enter your full name." }
            require(isValidIndianMobile(mobileNumber)) { "Please enter a valid 10-digit Indian mobile number." }
            require(deliveryAddress.trim().length >= 5) { "Please enter your complete delivery address." }
            require(city.trim().isNotEmpty()) { "Please enter your city." }
            require(state.trim().isNotEmpty()) { "Please enter your state." }
            require(isValidIndianPinCode(pinCode)) { "Please enter a valid 6-digit Indian PIN code." }
            require(storeSettings.upiVpa.isNotBlank()) {
                "Store UPI merchant ID has not been configured yet by the shop owner. Please check back soon or contact ${storeSettings.contactEmail}."
            }

            val orderItemsMaps = cartItems.map { item ->
                val lineTotal = item.unitPriceInr * item.quantity
                mapOf(
                    "productId" to item.productId,
                    "productName" to item.productName,
                    "imageUrl" to item.productImageUrl,
                    "quantity" to item.quantity,
                    "unitPriceInr" to item.unitPriceInr,
                    "lineTotalInr" to lineTotal
                )
            }
            val subtotal = cartItems.sumOf { it.unitPriceInr * it.quantity }
            val deliveryCharge = if (
                storeSettings.freeDeliveryThresholdInr > 0 &&
                subtotal >= storeSettings.freeDeliveryThresholdInr
            ) 0L else storeSettings.deliveryChargeInr
            val totalAmount = subtotal + deliveryCharge

            val orderPayload = mapOf(
                "userId" to uid,
                "customerName" to customerName.trim().take(100),
                "customerEmail" to customerEmail.trim().take(120),
                "mobileNumber" to mobileNumber.trim(),
                "deliveryAddress" to deliveryAddress.trim().take(400),
                "city" to city.trim().take(80),
                "state" to state.trim().take(80),
                "pinCode" to pinCode.trim(),
                "items" to orderItemsMaps,
                "subtotalInr" to subtotal,
                "deliveryChargeInr" to deliveryCharge,
                "totalAmountInr" to totalAmount,
                "currency" to "INR",
                "paymentMethod" to "UPI_ONLY",
                "paymentStatus" to PaymentStatus.PENDING_VERIFICATION.name,
                "orderStatus" to OrderStatus.ORDER_PLACED.name,
                "estimatedDeliveryWindow" to storeSettings.estimatedDeliveryWindow.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            orderRef.set(orderPayload).await()

            val paymentPayload = mapOf(
                "orderId" to orderRef.id,
                "userId" to uid,
                "customerName" to customerName.trim().take(100),
                "amountInr" to totalAmount,
                "upiVpa" to storeSettings.upiVpa.trim(),
                "gatewayProvider" to storeSettings.upiGatewayProvider.ifBlank { "UPI Payment Gateway" },
                "status" to PaymentStatus.PENDING_VERIFICATION.name,
                "verificationSource" to "UPI_INTENT_AWAITING_GATEWAY",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            paymentRef.set(paymentPayload).await()

            notifRef.set(
                mapOf(
                    "userId" to uid,
                    "orderId" to orderRef.id,
                    "title" to "Order Placed (#${orderRef.id.takeLast(6).uppercase()})",
                    "message" to "Order placed for ₹$totalAmount. Complete UPI payment and await server gateway verification.",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Clear cart items after successful order creation
            val batch = db.batch()
            cartItems.forEach { item ->
                batch.delete(db.collection("users").document(uid).collection("cart").document(item.productId))
            }
            batch.commit().await()

            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, orderRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrderByCustomer(orderId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("orders").document(orderId)
        return try {
            docRef.update(
                mapOf(
                    "orderStatus" to OrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("users").document(uid).collection("notifications").document().set(
                mapOf(
                    "userId" to uid,
                    "orderId" to orderId,
                    "title" to "Order Cancelled",
                    "message" to "Your order #${orderId.takeLast(6).uppercase()} has been cancelled.",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderByAdmin(
        order: Order,
        newOrderStatus: OrderStatus,
        newPaymentStatus: PaymentStatus,
        trackingCarrier: String,
        trackingId: String,
        trackingNotes: String,
        gatewayReferenceId: String = ""
    ): Result<Unit> {
        val docRef = db.collection("orders").document(order.id)
        return try {
            requireUserId()
            val updateMap = mapOf(
                "orderStatus" to newOrderStatus.name,
                "paymentStatus" to newPaymentStatus.name,
                "trackingCarrier" to trackingCarrier.trim().take(80),
                "trackingId" to trackingId.trim().take(120),
                "trackingNotes" to trackingNotes.trim().take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updateMap).await()

            // Sync matching payment transaction record(s)
            val paymentSnaps = db.collection("payments")
                .whereEqualTo("orderId", order.id)
                .get()
                .await()
            val txStatus = when (newPaymentStatus) {
                PaymentStatus.CONFIRMED -> PaymentStatus.CONFIRMED.name
                PaymentStatus.FAILED, PaymentStatus.REFUNDED -> PaymentStatus.FAILED.name
                PaymentStatus.PENDING_VERIFICATION -> PaymentStatus.PENDING_VERIFICATION.name
            }
            for (pDoc in paymentSnaps.documents) {
                val pUpdate = mutableMapOf<String, Any>(
                    "status" to txStatus,
                    "verificationSource" to "ADMIN_GATEWAY_RECONCILIATION",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (gatewayReferenceId.isNotBlank()) {
                    pUpdate["gatewayReferenceId"] = gatewayReferenceId.trim().take(140)
                }
                pDoc.reference.update(pUpdate).await()
            }

            // Notify customer
            if (order.userId.isNotBlank()) {
                val trackingSuffix = if (trackingId.isNotBlank()) " Tracking: $trackingId" else ""
                db.collection("users").document(order.userId).collection("notifications").document().set(
                    mapOf(
                        "userId" to order.userId,
                        "orderId" to order.id,
                        "title" to "Order #${order.id.takeLast(6).uppercase()}: ${newOrderStatus.label}",
                        "message" to "Payment: ${newPaymentStatus.label}. Status updated to ${newOrderStatus.label}.$trackingSuffix",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Contact Messages ---

    fun observeCustomerMessages(userId: String): Flow<List<ContactMessage>> = flow {
        val uid = requireUserId()
        val path = "contact_messages"
        emitAll(
            db.collection("contact_messages")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ContactMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    fun observeAllMessages(): Flow<List<ContactMessage>> = flow {
        val uid = requireUserId()
        val path = "contact_messages"
        emitAll(
            db.collection("contact_messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ContactMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreErrors(uid, path)
        )
    }

    suspend fun submitContactMessage(
        customerName: String,
        email: String,
        mobileNumber: String,
        message: String
    ): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("contact_messages").document()
        return try {
            require(customerName.trim().length >= 2) { "Please enter your name (at least 2 characters)." }
            require(email.trim().length >= 3) { "Please enter a valid email address." }
            require(isValidIndianMobile(mobileNumber)) { "Please enter a valid 10-digit Indian mobile number." }
            require(message.trim().length >= 5) { "Please enter a message (at least 5 characters)." }

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "customerName" to customerName.trim().take(100),
                    "email" to email.trim().take(120),
                    "mobileNumber" to mobileNumber.trim(),
                    "message" to message.trim().take(2000),
                    "status" to "NEW",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageStatus(messageId: String, status: String): Result<Unit> {
        val docRef = db.collection("contact_messages").document(messageId)
        return try {
            requireUserId()
            require(status in listOf("NEW", "REPLIED", "RESOLVED")) { "Invalid status." }
            docRef.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }
}
