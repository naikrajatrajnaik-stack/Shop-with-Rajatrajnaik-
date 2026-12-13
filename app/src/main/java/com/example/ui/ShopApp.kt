package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.firestore.ShopRepository
import com.example.data.firestore.authStateFlow
import com.example.data.firestore.signOut
import com.example.data.model.UiState
import com.example.ui.screens.AboutUsScreen
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AuthWelcomeScreen
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.ContactUsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LegalPolicyScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrderDetailAndPaymentScreen
import com.example.ui.screens.OrdersListScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ShoppingPolicyScreen
import com.example.ui.screens.WishlistScreen
import com.example.ui.screens.admin.AdminGateScreen
import com.example.ui.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object ShopRoutes {
    const val ROUTE_HOME = "home"
    const val ROUTE_CATALOG = "catalog"
    const val ROUTE_PRODUCT_DETAIL = "product/{productId}"
    const val ROUTE_CART = "cart"
    const val ROUTE_CHECKOUT = "checkout"
    const val ROUTE_ORDER_DETAIL = "order/{orderId}"
    const val ROUTE_ORDERS = "orders"
    const val ROUTE_ACCOUNT = "account"
    const val ROUTE_WISHLIST = "wishlist"
    const val ROUTE_NOTIFICATIONS = "notifications"
    const val ROUTE_SHOPPING_POLICY = "shopping_policy"
    const val ROUTE_ABOUT = "about"
    const val ROUTE_CONTACT = "contact"
    const val ROUTE_PRIVACY = "privacy"
    const val ROUTE_TERMS = "terms"
    const val ROUTE_ADMIN = "admin"

    fun productDetail(productId: String) = "product/$productId"
    fun orderDetail(orderId: String) = "order/$orderId"
}

private data class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_TABS = listOf(
    TopTab(ShopRoutes.ROUTE_HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopTab(ShopRoutes.ROUTE_CATALOG, "Shop", Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag),
    TopTab(ShopRoutes.ROUTE_CART, "Cart", Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart),
    TopTab(ShopRoutes.ROUTE_ORDERS, "Orders", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    TopTab(ShopRoutes.ROUTE_ACCOUNT, "Account", Icons.Filled.Person, Icons.Outlined.Person)
)

@Composable
fun ShopApp() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var forceAdminGateWhenSignedOut by remember { mutableStateOf(false) }

    val user = currentUser
    if (user == null) {
        if (forceAdminGateWhenSignedOut) {
            AdminGateScreen(
                currentUserId = null,
                currentUserEmail = null,
                isAdmin = false,
                onSwitchAccount = {},
                onBackToStore = { forceAdminGateWhenSignedOut = false }
            )
        } else {
            AuthWelcomeScreen(
                onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedShopShell(
                currentUserId = uid,
                currentUserEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedShopShell(
    currentUserId: String,
    currentUserEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val shopViewModel: ShopViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
                ShopViewModel(ShopRepository(db), currentUserId)
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    val isAdmin by shopViewModel.isAdmin.collectAsStateWithLifecycle()
    val settings by shopViewModel.storeSettings.collectAsStateWithLifecycle()
    val categoriesState by shopViewModel.categoriesState.collectAsStateWithLifecycle()
    val productsState by shopViewModel.productsState.collectAsStateWithLifecycle()
    val filteredProductsState by shopViewModel.filteredProductsState.collectAsStateWithLifecycle()
    val userProfileState by shopViewModel.userProfileState.collectAsStateWithLifecycle()
    val cartState by shopViewModel.cartState.collectAsStateWithLifecycle()
    val wishlistState by shopViewModel.wishlistState.collectAsStateWithLifecycle()
    val addressesState by shopViewModel.addressesState.collectAsStateWithLifecycle()
    val recentlyViewedState by shopViewModel.recentlyViewedState.collectAsStateWithLifecycle()
    val notificationsState by shopViewModel.notificationsState.collectAsStateWithLifecycle()
    val ordersState by shopViewModel.ordersState.collectAsStateWithLifecycle()
    val messagesState by shopViewModel.messagesState.collectAsStateWithLifecycle()
    val isBusy by shopViewModel.isBusy.collectAsStateWithLifecycle()
    val verificationFeedback by shopViewModel.paymentVerificationStatus.collectAsStateWithLifecycle()

    val searchQuery by shopViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategoryId by shopViewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val selectedCollectionTag by shopViewModel.selectedCollectionTag.collectAsStateWithLifecycle()
    val offersOnly by shopViewModel.offersOnly.collectAsStateWithLifecycle()
    val sortOption by shopViewModel.sortOption.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        shopViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val cartItems = (cartState as? UiState.Success)?.data.orEmpty()
    val cartCount = cartItems.sumOf { it.quantity }.toInt()
    val wishlistItems = (wishlistState as? UiState.Success)?.data.orEmpty()
    val wishlistIds = remember(wishlistItems) { wishlistItems.map { it.productId }.toSet() }
    val productsList = (productsState as? UiState.Success)?.data.orEmpty()
    val notificationsList = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadNotifCount = notificationsList.count { !it.read }
    val recentlyViewed = (recentlyViewedState as? UiState.Success)?.data.orEmpty()
    val ordersList = (ordersState as? UiState.Success)?.data.orEmpty()
    val userProfile = (userProfileState as? UiState.Success)?.data
    val savedAddresses = (addressesState as? UiState.Success)?.data.orEmpty()

    val showTopLevelChrome = currentRoute in TOP_TABS.map { it.route }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = showTopLevelChrome && maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                    TOP_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = {
                                if (tab.route == ShopRoutes.ROUTE_CART && cartCount > 0) {
                                    BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) {
                                        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                    }
                                } else {
                                    Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showTopLevelChrome && !useRail) {
                        NavigationBar {
                            TOP_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                    icon = {
                                        if (tab.route == ShopRoutes.ROUTE_CART && cartCount > 0) {
                                            BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) {
                                                Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ShopRoutes.ROUTE_HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(ShopRoutes.ROUTE_HOME) {
                        HomeScreen(
                            settings = settings,
                            categoriesState = categoriesState,
                            productsState = productsState,
                            recentlyViewed = recentlyViewed,
                            wishlistIds = wishlistIds,
                            cartCount = cartCount,
                            unreadNotificationsCount = unreadNotifCount,
                            isAdmin = isAdmin,
                            onSearchSubmit = { q ->
                                shopViewModel.setSearchQuery(q)
                                navigateTopTab(ShopRoutes.ROUTE_CATALOG)
                            },
                            onOpenCatalog = {
                                shopViewModel.clearCatalogFilters()
                                navigateTopTab(ShopRoutes.ROUTE_CATALOG)
                            },
                            onSelectCategory = { catId ->
                                shopViewModel.clearCatalogFilters()
                                shopViewModel.selectCategory(catId)
                                navigateTopTab(ShopRoutes.ROUTE_CATALOG)
                            },
                            onSelectCollection = { tag ->
                                shopViewModel.clearCatalogFilters()
                                shopViewModel.selectCollection(tag)
                                navigateTopTab(ShopRoutes.ROUTE_CATALOG)
                            },
                            onOpenOffers = {
                                shopViewModel.clearCatalogFilters()
                                shopViewModel.setOffersOnly(true)
                                navigateTopTab(ShopRoutes.ROUTE_CATALOG)
                            },
                            onOpenProduct = { product ->
                                navController.navigate(ShopRoutes.productDetail(product.id))
                            },
                            onAddToCart = { product -> shopViewModel.addToCart(product, 1L) },
                            onToggleWishlist = { product ->
                                shopViewModel.toggleWishlist(product, product.id in wishlistIds)
                            },
                            onOpenCart = { navigateTopTab(ShopRoutes.ROUTE_CART) },
                            onOpenAccount = { navigateTopTab(ShopRoutes.ROUTE_ACCOUNT) },
                            onOpenNotifications = { navController.navigate(ShopRoutes.ROUTE_NOTIFICATIONS) },
                            onOpenAbout = { navController.navigate(ShopRoutes.ROUTE_ABOUT) },
                            onOpenContact = { navController.navigate(ShopRoutes.ROUTE_CONTACT) },
                            onOpenShoppingPolicy = { navController.navigate(ShopRoutes.ROUTE_SHOPPING_POLICY) },
                            onOpenPrivacy = { navController.navigate(ShopRoutes.ROUTE_PRIVACY) },
                            onOpenTerms = { navController.navigate(ShopRoutes.ROUTE_TERMS) },
                            onOpenAdmin = { navController.navigate(ShopRoutes.ROUTE_ADMIN) }
                        )
                    }

                    composable(ShopRoutes.ROUTE_CATALOG) {
                        CatalogScreen(
                            searchQuery = searchQuery,
                            selectedCategoryId = selectedCategoryId,
                            selectedCollectionTag = selectedCollectionTag,
                            offersOnly = offersOnly,
                            sortOption = sortOption,
                            categoriesState = categoriesState,
                            filteredProductsState = filteredProductsState,
                            wishlistIds = wishlistIds,
                            onSearchChange = shopViewModel::setSearchQuery,
                            onSelectCategory = shopViewModel::selectCategory,
                            onSelectCollection = shopViewModel::selectCollection,
                            onToggleOffers = shopViewModel::setOffersOnly,
                            onSortChange = shopViewModel::setSortOption,
                            onClearFilters = shopViewModel::clearCatalogFilters,
                            onOpenProduct = { product ->
                                navController.navigate(ShopRoutes.productDetail(product.id))
                            },
                            onAddToCart = { product -> shopViewModel.addToCart(product, 1L) },
                            onToggleWishlist = { product ->
                                shopViewModel.toggleWishlist(product, product.id in wishlistIds)
                            }
                        )
                    }

                    composable(
                        route = ShopRoutes.ROUTE_PRODUCT_DETAIL,
                        arguments = listOf(navArgument("productId") { type = NavType.StringType })
                    ) { entry ->
                        val productId = entry.arguments?.getString("productId").orEmpty()
                        val product = productsList.firstOrNull { it.id == productId }
                        ProductDetailScreen(
                            product = product,
                            settings = settings,
                            isWishlisted = productId in wishlistIds,
                            onRecordViewed = shopViewModel::recordProductViewed,
                            onAddToCart = { p, qty -> shopViewModel.addToCart(p, qty) },
                            onToggleWishlist = { p -> shopViewModel.toggleWishlist(p, p.id in wishlistIds) },
                            onBuyNow = { p, qty ->
                                shopViewModel.addToCart(p, qty)
                                navController.navigate(ShopRoutes.ROUTE_CHECKOUT)
                            },
                            onOpenShoppingPolicy = { navController.navigate(ShopRoutes.ROUTE_SHOPPING_POLICY) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_CART) {
                        CartScreen(
                            cartState = cartState,
                            settings = settings,
                            onUpdateQuantity = shopViewModel::updateCartQuantity,
                            onRemoveItem = shopViewModel::removeFromCart,
                            onContinueShopping = { navigateTopTab(ShopRoutes.ROUTE_CATALOG) },
                            onProceedToCheckout = { navController.navigate(ShopRoutes.ROUTE_CHECKOUT) }
                        )
                    }

                    composable(ShopRoutes.ROUTE_CHECKOUT) {
                        CheckoutScreen(
                            cartItems = cartItems,
                            userProfile = userProfile,
                            savedAddresses = savedAddresses,
                            settings = settings,
                            isBusy = isBusy,
                            onPlaceOrder = { name, email, mobile, addr, city, state, pin ->
                                shopViewModel.placeOrder(
                                    customerName = name,
                                    customerEmail = email,
                                    mobileNumber = mobile,
                                    deliveryAddress = addr,
                                    city = city,
                                    state = state,
                                    pinCode = pin,
                                    cartItems = cartItems,
                                    settings = settings
                                ) { orderId ->
                                    navController.navigate(ShopRoutes.orderDetail(orderId)) {
                                        popUpTo(ShopRoutes.ROUTE_CART)
                                    }
                                }
                            },
                            onOpenShoppingPolicy = { navController.navigate(ShopRoutes.ROUTE_SHOPPING_POLICY) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = ShopRoutes.ROUTE_ORDER_DETAIL,
                        arguments = listOf(navArgument("orderId") { type = NavType.StringType })
                    ) { entry ->
                        val orderId = entry.arguments?.getString("orderId").orEmpty()
                        val order = ordersList.firstOrNull { it.id == orderId }
                        OrderDetailAndPaymentScreen(
                            order = order,
                            settings = settings,
                            isBusy = isBusy,
                            verificationFeedback = verificationFeedback,
                            onVerifyWithServer = { o -> shopViewModel.verifyOrderPaymentWithServer(o, settings) },
                            onCancelOrder = shopViewModel::cancelOrder,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_ORDERS) {
                        OrdersListScreen(
                            ordersState = ordersState,
                            onOpenOrder = { orderId -> navController.navigate(ShopRoutes.orderDetail(orderId)) },
                            onContinueShopping = { navigateTopTab(ShopRoutes.ROUTE_CATALOG) }
                        )
                    }

                    composable(ShopRoutes.ROUTE_ACCOUNT) {
                        AccountScreen(
                            userProfileState = userProfileState,
                            addressesState = addressesState,
                            ordersState = ordersState,
                            wishlistCount = wishlistItems.size,
                            unreadNotificationsCount = unreadNotifCount,
                            isAdmin = isAdmin,
                            isBusy = isBusy,
                            onSaveProfile = shopViewModel::updateProfile,
                            onSaveAddress = shopViewModel::saveAddress,
                            onDeleteAddress = shopViewModel::deleteAddress,
                            onOpenOrders = { navigateTopTab(ShopRoutes.ROUTE_ORDERS) },
                            onOpenWishlist = { navController.navigate(ShopRoutes.ROUTE_WISHLIST) },
                            onOpenNotifications = { navController.navigate(ShopRoutes.ROUTE_NOTIFICATIONS) },
                            onOpenAbout = { navController.navigate(ShopRoutes.ROUTE_ABOUT) },
                            onOpenContact = { navController.navigate(ShopRoutes.ROUTE_CONTACT) },
                            onOpenShoppingPolicy = { navController.navigate(ShopRoutes.ROUTE_SHOPPING_POLICY) },
                            onOpenAdminPortal = { navController.navigate(ShopRoutes.ROUTE_ADMIN) },
                            onSignOut = { signOut(credentialManager, scope) }
                        )
                    }

                    composable(ShopRoutes.ROUTE_WISHLIST) {
                        WishlistScreen(
                            wishlistState = wishlistState,
                            products = productsList,
                            onOpenProduct = { p -> navController.navigate(ShopRoutes.productDetail(p.id)) },
                            onAddToCart = { p -> shopViewModel.addToCart(p, 1L) },
                            onRemoveWishlist = { p -> shopViewModel.toggleWishlist(p, true) },
                            onContinueShopping = { navigateTopTab(ShopRoutes.ROUTE_CATALOG) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_NOTIFICATIONS) {
                        NotificationsScreen(
                            notificationsState = notificationsState,
                            onMarkRead = shopViewModel::markNotificationRead,
                            onOpenOrder = { orderId -> navController.navigate(ShopRoutes.orderDetail(orderId)) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_SHOPPING_POLICY) {
                        ShoppingPolicyScreen(
                            settings = settings,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_ABOUT) {
                        AboutUsScreen(
                            settings = settings,
                            onContactClick = { navController.navigate(ShopRoutes.ROUTE_CONTACT) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_CONTACT) {
                        ContactUsScreen(
                            settings = settings,
                            userProfile = userProfile,
                            customerMessagesState = messagesState,
                            isBusy = isBusy,
                            onSubmitMessage = shopViewModel::submitContactMessage,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_PRIVACY) {
                        LegalPolicyScreen(
                            title = "Privacy Policy",
                            body = settings.privacyPolicyText,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_TERMS) {
                        LegalPolicyScreen(
                            title = "Terms and Conditions",
                            body = settings.termsText,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ShopRoutes.ROUTE_ADMIN) {
                        AdminGateScreen(
                            currentUserId = currentUserId,
                            currentUserEmail = currentUserEmail,
                            isAdmin = isAdmin,
                            onSwitchAccount = { signOut(credentialManager, scope) },
                            onBackToStore = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
