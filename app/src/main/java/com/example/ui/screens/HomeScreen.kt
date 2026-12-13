package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Category
import com.example.data.model.Product
import com.example.data.model.RecentlyViewed
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductCard
import com.example.ui.components.ShopLogoBadge
import com.example.ui.components.StoreFooter

@Composable
fun HomeScreen(
    settings: StoreSettings,
    categoriesState: UiState<List<Category>>,
    productsState: UiState<List<Product>>,
    recentlyViewed: List<RecentlyViewed>,
    wishlistIds: Set<String>,
    cartCount: Int,
    unreadNotificationsCount: Int,
    isAdmin: Boolean,
    onSearchSubmit: (String) -> Unit,
    onOpenCatalog: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectCollection: (String) -> Unit,
    onOpenOffers: () -> Unit,
    onOpenProduct: (Product) -> Unit,
    onAddToCart: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit,
    onOpenCart: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenContact: () -> Unit,
    onOpenShoppingPolicy: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var localSearch by remember { mutableStateOf("") }

    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()

    val featuredProducts = remember(products) { products.filter { it.featured } }
    val trendingProducts = remember(products) { products.filter { it.trending } }
    val newArrivals = remember(products) { products.filter { it.newArrival } }
    val bestSellers = remember(products) { products.filter { it.bestSeller } }
    val offerProducts = remember(products) { products.filter { it.hasDiscount || it.offerBadge.isNotBlank() } }
    val collections = remember(products) {
        products.mapNotNull { it.collectionTag.trim().takeIf { tag -> tag.isNotEmpty() } }.distinct()
    }
    val recentProducts = remember(products, recentlyViewed) {
        val byId = products.associateBy { it.id }
        recentlyViewed.mapNotNull { byId[it.productId] }
    }
    val recommendedProducts = remember(products, recentProducts) {
        val recentCats = recentProducts.map { it.categoryId }.toSet()
        if (recentCats.isNotEmpty()) {
            products.filter { it.categoryId in recentCats }.take(8).ifEmpty { products.take(8) }
        } else {
            products.sortedByDescending { it.salesCount }.take(8)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Promo Strip
        if (settings.promoText.isNotBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = settings.promoText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // 2. Top Brand Header + Actions
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShopLogoBadge(
                        shopName = settings.shopName,
                        logoUrl = settings.logoUrl,
                        size = 42.dp,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_btn")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationsCount > 0) {
                                        Badge { Text(unreadNotificationsCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                            }
                        }
                        IconButton(
                            onClick = onOpenCart,
                            modifier = Modifier.testTag("home_cart_btn")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (cartCount > 0) {
                                        Badge { Text(cartCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.ShoppingCart, contentDescription = "Shopping Cart")
                            }
                        }
                        IconButton(
                            onClick = onOpenAccount,
                            modifier = Modifier.testTag("home_account_btn")
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = "Customer Account")
                        }
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = localSearch,
                    onValueChange = { localSearch = it },
                    placeholder = { Text("Search products in ${settings.shopName}...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (localSearch.isNotBlank()) {
                            TextButton(onClick = { onSearchSubmit(localSearch) }) {
                                Text("Go")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )
            }
        }

        // 3. Hero Promotional Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(210.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenCatalog)
            ) {
                if (settings.heroBannerImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = settings.heroBannerImageUrl,
                        contentDescription = settings.heroBannerTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_banner_1797175934325),
                        contentDescription = settings.heroBannerTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE61B2336),
                                    Color(0x991B2336),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(0.75f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = settings.heroBannerTitle.ifBlank { "Curated Quality, Delivered Across India" },
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = settings.heroBannerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onOpenCatalog,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("hero_explore_btn")
                    ) {
                        Text("Explore Store")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // 4. Shop by Category
        if (categories.isNotEmpty()) {
            item {
                SectionHeader(title = "Shop by Category", actionLabel = "All", onAction = onOpenCatalog)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(categories, key = { it.id }) { cat ->
                        CategoryCard(category = cat, onClick = { onSelectCategory(cat.id) })
                    }
                }
            }
        }

        // 5. Loading / Error / Empty Storefront State
        when (productsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = productsState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (products.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Storefront Ready for Products",
                            subtitle = if (isAdmin) {
                                "No products are live yet. Open your Owner Admin Dashboard to add categories, upload product photos, and configure UPI settings."
                            } else {
                                "Our store team is curating new products for ${settings.shopName}. Please check back shortly!"
                            },
                            actionLabel = if (isAdmin) "Open Admin Dashboard" else "Contact Store",
                            onActionClick = if (isAdmin) onOpenAdmin else onOpenContact,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    // Featured Products
                    if (settings.showFeaturedSection && featuredProducts.isNotEmpty()) {
                        item {
                            HorizontalProductSection(
                                title = "Featured Products",
                                products = featuredProducts,
                                wishlistIds = wishlistIds,
                                onViewAll = onOpenCatalog,
                                onOpenProduct = onOpenProduct,
                                onAddToCart = onAddToCart,
                                onToggleWishlist = onToggleWishlist
                            )
                        }
                    }

                    // Special Offers & Discounts
                    if (offerProducts.isNotEmpty()) {
                        item {
                            HorizontalProductSection(
                                title = "Special Offers & Discounts",
                                products = offerProducts,
                                wishlistIds = wishlistIds,
                                onViewAll = onOpenOffers,
                                onOpenProduct = onOpenProduct,
                                onAddToCart = onAddToCart,
                                onToggleWishlist = onToggleWishlist
                            )
                        }
                    }

                    // Trending Now
                    if (settings.showTrendingSection && trendingProducts.isNotEmpty()) {
                        item {
                            HorizontalProductSection(
                                title = "Trending Products",
                                products = trendingProducts,
                                wishlistIds = wishlistIds,
                                onViewAll = onOpenCatalog,
                                onOpenProduct = onOpenProduct,
                                onAddToCart = onAddToCart,
                                onToggleWishlist = onToggleWishlist
                            )
                        }
                    }

                    // New Arrivals
                    if (settings.showNewArrivalsSection && newArrivals.isNotEmpty()) {
                        item {
                            HorizontalProductSection(
                                title = "New Arrivals",
                                products = newArrivals,
                                wishlistIds = wishlistIds,
                                onViewAll = onOpenCatalog,
                                onOpenProduct = onOpenProduct,
                                onAddToCart = onAddToCart,
                                onToggleWishlist = onToggleWishlist
                            )
                        }
                    }

                    // Best-Selling Products
                    if (settings.showBestSellersSection && bestSellers.isNotEmpty()) {
                        item {
                            HorizontalProductSection(
                                title = "Best-Selling Products",
                                products = bestSellers,
                                wishlistIds = wishlistIds,
                                onViewAll = onOpenCatalog,
                                onOpenProduct = onOpenProduct,
                                onAddToCart = onAddToCart,
                                onToggleWishlist = onToggleWishlist
                            )
                        }
                    }

                    // Product Collections
                    if (collections.isNotEmpty()) {
                        item {
                            SectionHeader(title = "Product Collections", actionLabel = "Browse All", onAction = onOpenCatalog)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(collections) { tag ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onSelectCollection(tag) },
                                        label = { Text(tag) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Recently Viewed
                    if (recentProducts.isNotEmpty()) {
                        item {
                            HorizontalProductSection(
                                title = "Recently Viewed",
                                products = recentProducts,
                                wishlistIds = wishlistIds,
                                onViewAll = onOpenCatalog,
                                onOpenProduct = onOpenProduct,
                                onAddToCart = onAddToCart,
                                onToggleWishlist = onToggleWishlist
                            )
                        }
                    }

                    // Recommended Products
                    if (recommendedProducts.isNotEmpty()) {
                        item {
                            HorizontalProductSection(
                                title = "Recommended for You",
                                products = recommendedProducts,
                                wishlistIds = wishlistIds,
                                onViewAll = onOpenCatalog,
                                onOpenProduct = onOpenProduct,
                                onAddToCart = onAddToCart,
                                onToggleWishlist = onToggleWishlist
                            )
                        }
                    }
                }
            }
        }

        // 6. Store Footer
        item {
            StoreFooter(
                settings = settings,
                onNavigateAbout = onOpenAbout,
                onNavigateContact = onOpenContact,
                onNavigateShoppingPolicy = onOpenShoppingPolicy,
                onNavigatePrivacy = onOpenPrivacy,
                onNavigateTerms = onOpenTerms,
                onNavigateAdmin = onOpenAdmin
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun CategoryCard(
    category: Category,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(116.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (category.imageUri.isNotBlank()) {
                    AsyncImage(
                        model = category.imageUri,
                        contentDescription = category.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Category,
                        contentDescription = category.name,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = category.name,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HorizontalProductSection(
    title: String,
    products: List<Product>,
    wishlistIds: Set<String>,
    onViewAll: () -> Unit,
    onOpenProduct: (Product) -> Unit,
    onAddToCart: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title = title, actionLabel = "See All", onAction = onViewAll)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(products, key = { it.id }) { product ->
                ProductCard(
                    product = product,
                    isWishlisted = product.id in wishlistIds,
                    onProductClick = { onOpenProduct(product) },
                    onAddToCart = { onAddToCart(product) },
                    onToggleWishlist = { onToggleWishlist(product) },
                    modifier = Modifier.width(184.dp)
                )
            }
        }
    }
}
