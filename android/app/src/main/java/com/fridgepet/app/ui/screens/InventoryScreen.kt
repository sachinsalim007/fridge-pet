package com.fridgepet.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fridgepet.app.R
import com.fridgepet.app.data.local.FoodItemEntity
import com.fridgepet.app.domain.CurrencyFormatter
import com.fridgepet.app.domain.PetMoodEngine
import com.fridgepet.app.domain.PetState
import com.fridgepet.app.domain.ShelfType
import com.fridgepet.app.ui.components.ExpiryChip
import com.fridgepet.app.ui.components.FoodSafetyBanner
import com.fridgepet.app.ui.components.FridgePetAvatar
import com.fridgepet.app.ui.viewmodel.FridgeUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InventoryScreen(
    state: FridgeUiState,
    onMarkUsed: (FoodItemEntity) -> Unit,
    onMoveToFreezer: (FoodItemEntity) -> Unit,
    onMarkWasted: (FoodItemEntity) -> Unit,
    onUpdateItem: (FoodItemEntity) -> Unit = {},
    onClearAllItems: () -> Unit = {},
    onNavigateToScan: () -> Unit = {},
    onSeedDemoGroceries: () -> Unit = {},
    onPamperPet: () -> Unit = {},
) {
    var selectedShelf by remember { mutableStateOf<ShelfType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var itemToEdit by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showClearAllConfirmDialog by remember { mutableStateOf(false) }
    val currencyCode = CurrencyFormatter.normalizedCode(state.petProfile.primaryCurrency)

    val grouped = remember(state.activeItems, selectedShelf, searchQuery) {
        val query = searchQuery.trim().lowercase()
        val filtered = state.activeItems.filter { item ->
            val shelfMatch = selectedShelf == null || item.shelf == selectedShelf
            val queryMatch = query.isBlank() ||
                item.name.lowercase().contains(query) ||
                item.rawLabel.lowercase().contains(query)
            shelfMatch && queryMatch
        }
        ShelfType.entries.mapNotNull { shelf ->
            val items = filtered.filter { it.shelf == shelf }
            if (items.isEmpty()) null else shelf to items
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Pinned Top Header: Inventory Title, Action, and Shelf Filter Chips
        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Inventory",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (state.activeItems.isNotEmpty()) {
                        TextButton(
                            onClick = { showClearAllConfirmDialog = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear All")
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedShelf == null,
                            onClick = { selectedShelf = null },
                            label = { Text("All (${state.activeItems.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                    items(ShelfType.entries) { shelf ->
                        val count = state.activeItems.count { it.shelf == shelf }
                        FilterChip(
                            selected = selectedShelf == shelf,
                            onClick = { selectedShelf = shelf },
                            label = { Text("${shelf.displayName} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
                if (state.activeItems.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search milk, chicken, spinach...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {

        if (grouped.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (state.activeItems.isEmpty()) {
                            // Total Empty State: Refrigerator illustration + Pet + Ambient Sparkles
                            Box(
                                modifier = Modifier
                                    .size(230.dp)
                                    .padding(top = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                // Refrigerator illustration base
                                Image(
                                    painter = painterResource(id = R.drawable.illustration_empty_fridge),
                                    contentDescription = "Empty refrigerator with open doors",
                                    modifier = Modifier
                                        .size(205.dp)
                                        .clip(RoundedCornerShape(20.dp)),
                                    contentScale = ContentScale.Fit,
                                )

                                // Subtle ambient breathing lamp glow & drifting sparkles
                                EmptyFridgeSparklesOverlay(
                                    modifier = Modifier
                                        .size(205.dp)
                                        .clip(RoundedCornerShape(20.dp)),
                                )

                                // Companion pet sitting curiously on the bottom shelf / edge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 10.dp, y = 12.dp)
                                ) {
                                    FridgePetAvatar(
                                        petState = PetState.HUNGRY,
                                        evolutionStage = state.mood.evolutionStage,
                                        species = state.species,
                                        size = 96.dp,
                                        interactive = true,
                                        showBackdrop = false,
                                        onPetTapped = onPamperPet,
                                        onPetPampered = onPamperPet,
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Nothing stocked yet!",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "Scan a grocery receipt or snap a photo of your shelves to track expiry dates and keep ${state.petProfile.name} well-fed.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onNavigateToScan,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Scan Receipt or Fridge")
                                }

                                OutlinedButton(
                                    onClick = onSeedDemoGroceries,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Load Sample Groceries")
                                }

                                // Receipt Scan Tip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Eco,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Tip: UAE receipts from Carrefour, Lulu, Viva, and Spinneys are supported in English and Arabic.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else if (searchQuery.isNotBlank()) {
                            // Search empty state
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "No matching ingredients",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Nothing matched \"${searchQuery.trim()}\". Try another name or clear filters.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedShelf = null
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Clear Search & Filters")
                                }
                            }
                        } else {
                            // Filtered shelf empty state
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "No items in ${selectedShelf?.displayName ?: "this shelf"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "You have ${state.activeItems.size} items in your other shelves.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = { selectedShelf = null },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("View All Shelves")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            grouped.forEach { (shelf, shelfItems) ->
                item(key = "header_${shelf.name}") {
                    Text(
                        text = "${shelf.displayName} (${shelfItems.size})",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .semantics { heading() },
                    )
                }
                items(shelfItems, key = { it.id }) { item ->
                    InventoryItemCard(
                        item = item,
                        currencyCode = currencyCode,
                        onMarkUsed = { onMarkUsed(item) },
                        onMoveToFreezer = { onMoveToFreezer(item) },
                        onMarkWasted = { onMarkWasted(item) },
                        onEdit = { itemToEdit = item },
                    )
                }
            }
        }

        item {
            FoodSafetyBanner()
        }
    }
    }

    if (showClearAllConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirmDialog = false },
            title = {
                Text(
                    text = "Clear All Groceries?",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
            },
            text = {
                Text("This will remove all ${state.activeItems.size} items from your active pantry. You can always reload sample groceries or scan new receipts.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllItems()
                        showClearAllConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirmDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    itemToEdit?.let { item ->
        EditFoodItemDialog(
            item = item,
            currencyCode = currencyCode,
            onDismiss = { itemToEdit = null },
            onSave = { updated ->
                onUpdateItem(updated)
                itemToEdit = null
            },
        )
    }
}

@Composable
private fun InventoryItemCard(
    item: FoodItemEntity,
    currencyCode: String,
    onMarkUsed: () -> Unit,
    onMoveToFreezer: () -> Unit,
    onMarkWasted: () -> Unit,
    onEdit: () -> Unit,
) {
    val days = PetMoodEngine.daysUntilExpiry(item.expiryEpochDay)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${item.quantityLabel} · ${CurrencyFormatter.format(item.priceAed, currencyCode)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.rawLabel.isNotBlank() && !item.rawLabel.equals(item.name, ignoreCase = true)) {
                        Text(
                            text = item.rawLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit expiry & item details",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    ExpiryChip(daysUntilExpiry = days)
                }
            }

            if (item.storageTip.isNotBlank()) {
                Text(
                    text = item.storageTip,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onMarkUsed,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Used")
                }

                if (item.shelf != ShelfType.FREEZER) {
                    OutlinedButton(
                        onClick = onMoveToFreezer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Freeze")
                    }
                }

                IconButton(onClick = onMarkWasted) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Mark tossed/wasted",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditFoodItemDialog(
    item: FoodItemEntity,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (FoodItemEntity) -> Unit,
) {
    val today = remember { LocalDate.now().toEpochDay() }
    var name by remember { mutableStateOf(item.name) }
    var quantity by remember { mutableStateOf(item.quantityLabel) }
    var priceText by remember { mutableStateOf(if (item.priceAed == 0.0) "" else item.priceAed.toString()) }
    var shelf by remember { mutableStateOf(item.shelf) }
    var daysUntilExpiry by remember {
        mutableStateOf(PetMoodEngine.daysUntilExpiry(item.expiryEpochDay).coerceAtLeast(0))
    }
    var storageTip by remember { mutableStateOf(item.storageTip) }

    val expiryDate = remember(daysUntilExpiry) {
        val targetDate = LocalDate.ofEpochDay(today + daysUntilExpiry)
        targetDate.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit Item Details",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Food Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Shelf selection
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Storage Shelf",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShelfType.entries.forEach { s ->
                            FilterChip(
                                selected = shelf == s,
                                onClick = { shelf = s },
                                label = { Text(s.displayName) },
                            )
                        }
                    }
                }

                // Expiry Date Section
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Expiry: $expiryDate",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        Text(
                            text = if (daysUntilExpiry == 0) "Expires today" else "Expires in $daysUntilExpiry day(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )

                        // Stepper buttons to adjust days easily
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { daysUntilExpiry = (daysUntilExpiry - 1).coerceAtLeast(0) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("-1d")
                            }
                            OutlinedButton(
                                onClick = { daysUntilExpiry = (daysUntilExpiry + 1).coerceAtMost(365) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("+1d")
                            }
                            OutlinedButton(
                                onClick = { daysUntilExpiry = (daysUntilExpiry + 7).coerceAtMost(365) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("+7d")
                            }
                            OutlinedButton(
                                onClick = { daysUntilExpiry = (daysUntilExpiry + 30).coerceAtMost(365) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("+30d")
                            }
                        }
                    }
                }

                // Quantity and Price
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = { Text("Quantity") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Price ($currencyCode)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = storageTip,
                    onValueChange = { storageTip = it },
                    label = { Text("Storage Tip") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedPrice = priceText.toDoubleOrNull() ?: item.priceAed
                    val newEpochDay = today + daysUntilExpiry
                    val updated = item.copy(
                        name = name.trim().ifBlank { item.name },
                        quantityLabel = quantity.trim().ifBlank { item.quantityLabel },
                        priceAed = parsedPrice.coerceAtLeast(0.0),
                        shelf = shelf,
                        expiryEpochDay = newEpochDay,
                        storageTip = storageTip.trim(),
                    )
                    onSave(updated)
                },
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

/**
 * Ambient animated sparkles and gentle lamp glow overlay for the empty refrigerator.
 */
@Composable
private fun EmptyFridgeSparklesOverlay(
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "fridge_sparkles")

    // Overhead lamp warm breathing light cone pulse
    val lampGlow by infiniteTransition.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "lamp_glow",
    )

    // Continuous phase for drifting dust motes & twinkling stars
    val driftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dust_drift",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Lamp Light Beam Glow (around the top lamp at 50% width, 24% height)
        val lampCenter = Offset(w * 0.50f, h * 0.24f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFEF08A).copy(alpha = 0.50f * lampGlow),
                    Color(0xFFFDE68A).copy(alpha = 0.18f * lampGlow),
                    Color.Transparent,
                ),
                center = lampCenter,
                radius = w * 0.36f,
            ),
            center = lampCenter,
            radius = w * 0.36f,
        )

        // 2. Floating dust motes inside the light cone
        val motes = listOf(
            Triple(0.48f, 0.30f, 2.2f),
            Triple(0.53f, 0.34f, 2.8f),
            Triple(0.44f, 0.38f, 1.8f),
            Triple(0.56f, 0.42f, 2.5f),
            Triple(0.49f, 0.46f, 2.0f),
        )

        motes.forEachIndexed { i, (relX, relY, r) ->
            val localPhase = driftPhase + i * (2f * PI.toFloat() / motes.size)
            val dy = sin(localPhase) * 6f
            val dx = cos(localPhase) * 3f
            val alpha = ((sin(localPhase) + 1f) / 2f * 0.7f + 0.3f) * lampGlow
            drawCircle(
                color = Color(0xFFFFFBEB).copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = r,
                center = Offset(w * relX + dx, h * relY + dy),
            )
        }

        // 3. Twinkling 4-Point Stars (matching illustration sparkles)
        val star1Center = Offset(w * 0.16f, h * 0.14f) // top left
        val star2Center = Offset(w * 0.88f, h * 0.35f) // right edge
        val star3Center = Offset(w * 0.12f, h * 0.58f) // left lower

        drawSparkleStar(
            center = star1Center,
            size = 12f * (0.7f + 0.3f * sin(driftPhase)),
            color = Color(0xFFFBBF24).copy(alpha = (0.45f + 0.45f * sin(driftPhase)).coerceIn(0f, 1f)),
        )
        drawSparkleStar(
            center = star2Center,
            size = 10f * (0.7f + 0.3f * sin(driftPhase + 2f)),
            color = Color(0xFFFBBF24).copy(alpha = (0.45f + 0.45f * sin(driftPhase + 2f)).coerceIn(0f, 1f)),
        )
        drawSparkleStar(
            center = star3Center,
            size = 9f * (0.7f + 0.3f * sin(driftPhase + 4f)),
            color = Color(0xFFFBBF24).copy(alpha = (0.45f + 0.45f * sin(driftPhase + 4f)).coerceIn(0f, 1f)),
        )
    }
}

private fun DrawScope.drawSparkleStar(
    center: Offset,
    size: Float,
    color: Color,
) {
    val path = Path().apply {
        moveTo(center.x, center.y - size)
        quadraticTo(center.x, center.y, center.x + size, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + size)
        quadraticTo(center.x, center.y, center.x - size, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - size)
        close()
    }
    drawPath(path, color)
}
