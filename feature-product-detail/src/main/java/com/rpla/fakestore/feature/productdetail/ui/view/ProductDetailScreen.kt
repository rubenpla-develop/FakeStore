package com.rpla.fakestore.feature.productdetail.ui.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rpla.fakestore.core.ui.model.ProductDetailUi
import com.rpla.fakestore.core.ui.theme.FakeStoreTheme
import com.rpla.fakestore.core.ui.view.LoadingItem
import com.rpla.fakestore.core.ui.view.ProductImage
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_CATEGORY
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_DESCRIPTION
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_FAVORITE_ICON
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_IMAGE
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_PRICE
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_TITLE
import com.rpla.fakestore.feature.productdetail.R
import com.rpla.fakestore.feature.productdetail.ui.viewmodel.ProductDetailIntent
import com.rpla.fakestore.feature.productdetail.ui.viewmodel.ProductDetailState
import com.rpla.fakestore.feature.productdetail.ui.viewmodel.ProductDetailUiEvent
import com.rpla.fakestore.feature.productdetail.ui.viewmodel.ProductDetailViewModel

@Composable
fun ProductDetailRoute(
    productId: Int,
    onBack: () -> Unit,
    paddingValues: PaddingValues,
    viewModel: ProductDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val favoriteToggleErrorMessage = stringResource(R.string.favorite_toggle_error)

    LaunchedEffect(productId) {
        viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(productId))
    }

    LaunchedEffect(viewModel, favoriteToggleErrorMessage) {
        viewModel.events.collect { event ->
            when (event) {
                ProductDetailUiEvent.ShowFavoriteToggleError -> snackbarHostState.showSnackbar(favoriteToggleErrorMessage)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ProductDetailScreen(
            state = state,
            paddingValues = paddingValues,
            onBack = onBack,
            onRetry = { viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(productId)) },
            onToggleFavorite = { viewModel.dispatchIntent(ProductDetailIntent.ToggleFavorite) },
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(paddingValues),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    state: ProductDetailState,
    paddingValues: PaddingValues,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(paddingValues),
    ) {
        TopAppBar(
            title = { Text(text = stringResource(R.string.product_detail_title)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )

        when (state) {
            ProductDetailState.InitialState,
            ProductDetailState.LoadingState,
            -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingItem()
                }
            }

            is ProductDetailState.ErrorState -> ProductDetailError(message = state.message, onRetry = onRetry)

            is ProductDetailState.ProductDetailData -> ProductDetailContent(ui = state.ui, onToggleFavorite = onToggleFavorite)
        }
    }
}

@Composable
private fun ProductDetailContent(
    ui: ProductDetailUi,
    onToggleFavorite: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag(PRODUCT_DETAIL),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            ProductImage(
                imageUrl = ui.imageUrl,
                contentDescription = stringResource(R.string.content_description_product_image),
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .testTag(PRODUCT_DETAIL_IMAGE),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = ui.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier =
                    Modifier
                        .weight(1f)
                        .testTag(PRODUCT_DETAIL_TITLE),
            )

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag(PRODUCT_DETAIL_FAVORITE_ICON),
            ) {
                Icon(
                    imageVector = if (ui.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.content_description_product_favorite),
                    tint = if (ui.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = ui.price,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag(PRODUCT_DETAIL_PRICE),
            )

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = ui.category,
                    style = MaterialTheme.typography.labelLarge,
                    modifier =
                        Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag(PRODUCT_DETAIL_CATEGORY),
                )
            }
        }

        Text(
            text = stringResource(R.string.product_detail_description_label),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        Text(
            text = ui.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(PRODUCT_DETAIL_DESCRIPTION),
        )
    }
}

@Composable
private fun ProductDetailError(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.product_detail_error),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

private val previewUi =
    ProductDetailUi(
        id = 1,
        title = "Fjallraven - Foldsack No. 1 Backpack, Fits 15 Laptops",
        price = "109.95 €",
        category = "men's clothing",
        description =
            "Your perfect pack for everyday use and walks in the forest. Stash your laptop" +
                " in the padded sleeve, plus plenty of room for essentials.",
        imageUrl = "https://fakestoreapi.com/img/81fPKd-2AYL._AC_SL1500_.jpg",
        isFavorite = false,
    )

@Preview(showBackground = true)
@Composable
private fun Preview_ProductDetail_Loading() {
    FakeStoreTheme {
        ProductDetailScreen(
            state = ProductDetailState.LoadingState,
            paddingValues = PaddingValues(0.dp),
            onBack = {},
            onRetry = {},
            onToggleFavorite = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun Preview_ProductDetail_Content() {
    FakeStoreTheme {
        ProductDetailScreen(
            state = ProductDetailState.ProductDetailData(ui = previewUi),
            paddingValues = PaddingValues(0.dp),
            onBack = {},
            onRetry = {},
            onToggleFavorite = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun Preview_ProductDetail_Error() {
    FakeStoreTheme {
        ProductDetailScreen(
            state = ProductDetailState.ErrorState(message = "NetworkError"),
            paddingValues = PaddingValues(0.dp),
            onBack = {},
            onRetry = {},
            onToggleFavorite = {},
        )
    }
}
