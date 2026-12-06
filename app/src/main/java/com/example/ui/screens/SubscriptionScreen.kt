package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.billing.BillingUiState
import com.example.billing.SubscriptionCatalog
import com.example.i18n.AppStrings
import com.example.ui.components.ErrorBanner
import com.example.ui.theme.AlexIndigo
import com.example.ui.theme.AlexIndigoDeep
import com.example.ui.theme.AlexTealDeep

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    strings: AppStrings,
    billingState: BillingUiState,
    onBack: () -> Unit,
    onPurchaseProduct: (Activity?, String) -> Unit,
    onRestorePurchases: () -> Unit,
    onDismissStatus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context.findActivity()

    val currentPlanText = when {
        SubscriptionCatalog.PRODUCT_EDUCATOR_MONTHLY in billingState.activeProductIds -> strings.planEducatorTitle
        SubscriptionCatalog.PRODUCT_PRO_ANNUAL in billingState.activeProductIds -> strings.planAnnualTitle
        SubscriptionCatalog.PRODUCT_PRO_MONTHLY in billingState.activeProductIds -> strings.planMonthlyTitle
        else -> strings.planFreeTitle
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.proScreenTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("subscription_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
                }
            },
            windowInsets = WindowInsets(0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Hero Card
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(AlexIndigo, AlexIndigoDeep, AlexTealDeep),
                                ),
                            ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.16f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = null,
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.padding(8.dp),
                                    )
                                }
                                Text(
                                    text = strings.proHeroHeadline,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                )
                            }
                            Text(
                                text = strings.proHeroSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = "${strings.currentPlanLabel}: $currentPlanText",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // Connection / Play Billing feedback banner
                if (!billingState.billingUnavailableReason.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = "${strings.billingUnavailableNote}\n(${billingState.billingUnavailableReason})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else if (billingState.isConnected) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = strings.billingConnectedNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                if (!billingState.statusMessage.isNullOrBlank()) {
                    ErrorBanner(
                        title = strings.genericErrorTitle,
                        message = billingState.statusMessage,
                        onDismiss = onDismissStatus,
                    )
                }

                // Free Starter Tier Card
                PlanTierCard(
                    title = strings.planFreeTitle,
                    price = strings.planFreePrice,
                    features = strings.planFreeFeatures,
                    isActive = !billingState.hasActivePro,
                    highlighted = false,
                    strings = strings,
                    actionButton = null,
                )

                // Pro Monthly Card
                val monthlyPrice = billingState.storePricesByProductId[SubscriptionCatalog.PRODUCT_PRO_MONTHLY]
                    ?: strings.planMonthlyFallbackPrice
                val monthlyActive = SubscriptionCatalog.PRODUCT_PRO_MONTHLY in billingState.activeProductIds
                PlanTierCard(
                    title = strings.planMonthlyTitle,
                    price = monthlyPrice,
                    features = strings.proFeaturesList,
                    isActive = monthlyActive,
                    highlighted = false,
                    strings = strings,
                    actionButton = {
                        Button(
                            onClick = {
                                onPurchaseProduct(activity, SubscriptionCatalog.PRODUCT_PRO_MONTHLY)
                            },
                            enabled = !billingState.isPurchasing && !monthlyActive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("subscribe_${SubscriptionCatalog.PRODUCT_PRO_MONTHLY}"),
                        ) {
                            Text(if (monthlyActive) strings.activePlanBadge else strings.subscribeNowButton)
                        }
                    },
                )

                // Pro Annual Card (Highlighted Best Value)
                val annualPrice = billingState.storePricesByProductId[SubscriptionCatalog.PRODUCT_PRO_ANNUAL]
                    ?: strings.planAnnualFallbackPrice
                val annualActive = SubscriptionCatalog.PRODUCT_PRO_ANNUAL in billingState.activeProductIds
                PlanTierCard(
                    title = strings.planAnnualTitle,
                    price = annualPrice,
                    features = strings.proFeaturesList,
                    isActive = annualActive,
                    highlighted = true,
                    strings = strings,
                    actionButton = {
                        Button(
                            onClick = {
                                onPurchaseProduct(activity, SubscriptionCatalog.PRODUCT_PRO_ANNUAL)
                            },
                            enabled = !billingState.isPurchasing && !annualActive,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("subscribe_${SubscriptionCatalog.PRODUCT_PRO_ANNUAL}"),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (annualActive) strings.activePlanBadge else strings.subscribeNowButton)
                        }
                    },
                )

                // Educator / Family Card
                val educatorPrice = billingState.storePricesByProductId[SubscriptionCatalog.PRODUCT_EDUCATOR_MONTHLY]
                    ?: strings.planEducatorFallbackPrice
                val educatorActive = SubscriptionCatalog.PRODUCT_EDUCATOR_MONTHLY in billingState.activeProductIds
                PlanTierCard(
                    title = strings.planEducatorTitle,
                    price = educatorPrice,
                    features = strings.educatorFeaturesList,
                    isActive = educatorActive,
                    highlighted = false,
                    strings = strings,
                    actionButton = {
                        Button(
                            onClick = {
                                onPurchaseProduct(activity, SubscriptionCatalog.PRODUCT_EDUCATOR_MONTHLY)
                            },
                            enabled = !billingState.isPurchasing && !educatorActive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("subscribe_${SubscriptionCatalog.PRODUCT_EDUCATOR_MONTHLY}"),
                        ) {
                            Text(if (educatorActive) strings.activePlanBadge else strings.subscribeNowButton)
                        }
                    },
                )

                // Restore Purchases & Manage in Google Play
                OutlinedButton(
                    onClick = onRestorePurchases,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restore_purchases_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.restorePurchasesButton)
                }

                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/account/subscriptions?package=${context.packageName}"),
                        )
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("manage_play_subscriptions_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.manageInPlayButton)
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun PlanTierCard(
    title: String,
    price: String,
    features: String,
    isActive: Boolean,
    highlighted: Boolean,
    strings: AppStrings,
    actionButton: (@Composable () -> Unit)?,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = strings.activePlanBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Text(
                text = price,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            Text(
                text = features,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (actionButton != null) {
                Spacer(modifier = Modifier.height(4.dp))
                actionButton()
            }
        }
    }
}
