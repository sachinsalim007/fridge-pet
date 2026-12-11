package com.fridgepet.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fridgepet.app.data.repository.EditableScannedItem
import com.fridgepet.app.domain.CurrencyFormatter
import com.fridgepet.app.domain.ShelfType
import com.fridgepet.app.ui.components.FoodSafetyBanner
import com.fridgepet.app.ui.viewmodel.FridgeUiState

@Composable
fun ReviewScreen(
    state: FridgeUiState,
    onUpdateItem: (String, (EditableScannedItem) -> EditableScannedItem) -> Unit,
    onAddBlankItem: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onSaveItems: () -> Unit,
    onBackToScan: () -> Unit,
    onClearAll: () -> Unit = {},
    onSelectAll: (Boolean) -> Unit = {},
) {
    val selectedCount = state.editableScannedItems.count { it.selected && it.cleanName.isNotBlank() }
    val currencyCode = CurrencyFormatter.normalizedCode(state.petProfile.primaryCurrency)

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Review Extracted Items",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    if (state.scanMerchant.isNotBlank()) {
                        Text(
                            text = "Source: ${state.scanMerchant}" +
                                if (state.scanIsDemoFallback) " · Offline Demo" else " · Gemini Vision",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FoodSafetyBanner(text = state.scanSafetyNote)

                    if (state.editableScannedItems.isNotEmpty()) {
                        val allSelected = state.editableScannedItems.all { it.selected }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = { onSelectAll(!allSelected) },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = if (allSelected) Icons.Rounded.Deselect else Icons.Rounded.SelectAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (allSelected) "Deselect All" else "Select All")
                            }

                            TextButton(
                                onClick = onClearAll,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete All")
                            }
                        }
                    }
                }
            }

            if (state.editableScannedItems.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "No items in review list",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Tap Add Missing Item below to enter groceries manually, or Rescan to capture a receipt.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(state.editableScannedItems, key = { it.localId }) { item ->
                    EditableScannedItemCard(
                        item = item,
                        currencyCode = currencyCode,
                        onUpdate = { transform -> onUpdateItem(item.localId, transform) },
                        onRemove = { onRemoveItem(item.localId) },
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = onAddBlankItem,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Add Missing Item")
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    enabled = !state.isSavingItems,
                    onClick = onBackToScan,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(50.dp),
                ) {
                    Text("Rescan")
                }
                Button(
                    enabled = selectedCount > 0 && !state.isSavingItems,
                    onClick = onSaveItems,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    if (state.isSavingItems) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving...")
                    } else {
                        Text("Save Items")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableScannedItemCard(
    item: EditableScannedItem,
    currencyCode: String,
    onUpdate: ((EditableScannedItem) -> EditableScannedItem) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = item.selected,
                    onCheckedChange = { checked ->
                        onUpdate { current ->
                            current.copy(
                                selected = checked,
                                // If the user explicitly checks an unselected non-food item, promote it to food!
                                isFood = if (checked && !current.isFood) true else current.isFood,
                            )
                        }
                    },
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (item.rawLabel.isNotBlank()) {
                        Text(
                            text = "Receipt: ${item.rawLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Single-line Food / Non-food status pill with tap-to-change toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (!item.isFood) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                Color(0xFFDCFCE7)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (!item.isFood) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
                                } else {
                                    Color(0xFFA7F3D0)
                                },
                            ),
                            modifier = Modifier.clickable {
                                val nextIsFood = !item.isFood
                                onUpdate { current ->
                                    current.copy(
                                        isFood = nextIsFood,
                                        selected = nextIsFood,
                                    )
                                }
                            },
                        ) {
                            Text(
                                text = if (!item.isFood) {
                                    if (item.selected) "Non-food" else "Non-food (unselected)"
                                } else {
                                    "Food item"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (!item.isFood) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    Color(0xFF166534)
                                },
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }

                        // Explicit button to switch to opposite
                        Text(
                            text = if (!item.isFood) "Change to Food" else "Change to Non-food",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clickable {
                                    val nextIsFood = !item.isFood
                                    onUpdate { current ->
                                        current.copy(
                                            isFood = nextIsFood,
                                            selected = nextIsFood,
                                        )
                                    }
                                }
                                .padding(vertical = 2.dp, horizontal = 2.dp),
                        )
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove item",
                    )
                }
            }

            OutlinedTextField(
                value = item.cleanName,
                onValueChange = { value -> onUpdate { it.copy(cleanName = value) } },
                label = { Text("Clean food name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = item.quantityLabel,
                    onValueChange = { value -> onUpdate { it.copy(quantityLabel = value) } },
                    label = { Text("Qty") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = if (item.priceAed == 0.0) "" else item.priceAed.toString(),
                    onValueChange = { raw ->
                        val parsed = raw.toDoubleOrNull() ?: 0.0
                        onUpdate { it.copy(priceAed = parsed) }
                    },
                    label = { Text("Price ($currencyCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShelfType.entries.forEach { shelf ->
                    FilterChip(
                        selected = item.shelf == shelf,
                        onClick = {
                            onUpdate { current ->
                                if (shelf == ShelfType.FREEZER && current.shelf != ShelfType.FREEZER) {
                                    current.copy(
                                        shelf = shelf,
                                        shelfLifeDays = 90,
                                        storageTip = "Frozen in time (+3 months)! Thaw in fridge before cooking.",
                                    )
                                } else if (shelf != ShelfType.FREEZER && current.shelf == ShelfType.FREEZER) {
                                    current.copy(
                                        shelf = shelf,
                                        shelfLifeDays = 5,
                                        storageTip = "Keep in a cool, dry spot or crisper drawer.",
                                    )
                                } else {
                                    current.copy(shelf = shelf)
                                }
                            }
                        },
                        label = {
                            Text(
                                if (shelf == ShelfType.FREEZER) "Freezer (+90d)" else shelf.displayName
                            )
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (item.shelf == ShelfType.FREEZER) {
                        "Estimated shelf life: ${item.shelfLifeDays} day(s) ❄️ (+3 mo)"
                    } else {
                        "Estimated shelf life: ${item.shelfLifeDays} day(s)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            onUpdate { it.copy(shelfLifeDays = (it.shelfLifeDays - 1).coerceAtLeast(1)) }
                        },
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease days")
                    }
                    IconButton(
                        onClick = {
                            onUpdate { it.copy(shelfLifeDays = (it.shelfLifeDays + 1).coerceAtMost(365)) }
                        },
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase days")
                    }
                }
            }

            if (item.storageTip.isNotBlank()) {
                Text(
                    text = "Tip: ${item.storageTip}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
