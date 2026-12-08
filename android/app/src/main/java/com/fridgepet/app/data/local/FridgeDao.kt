package com.fridgepet.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FridgeDao {

    @Query("SELECT * FROM food_items WHERE status = 'ACTIVE' ORDER BY expiryEpochDay ASC, id ASC")
    fun observeActiveItems(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items WHERE status = 'ACTIVE' ORDER BY expiryEpochDay ASC, id ASC")
    suspend fun getActiveItemsOnce(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items")
    suspend fun getAllItemsOnce(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items WHERE name = :name AND addedAtEpochMs = :addedAtEpochMs LIMIT 1")
    suspend fun findItemByNameAndAddedTime(name: String, addedAtEpochMs: Long): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE syncId = :syncId AND syncId != '' LIMIT 1")
    suspend fun getItemBySyncId(syncId: String): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE name = :name AND status = 'ACTIVE' LIMIT 1")
    suspend fun findFirstActiveByName(name: String): FoodItemEntity?

    @Query("DELETE FROM food_items WHERE syncId = :syncId AND syncId != ''")
    suspend fun deleteItemBySyncId(syncId: String)

    @Query("SELECT * FROM food_items WHERE id = :id")
    suspend fun getItemById(id: Long): FoodItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<FoodItemEntity>)

    @Update
    suspend fun updateItem(item: FoodItemEntity)

    @Query("DELETE FROM food_items WHERE id = :id")
    suspend fun deleteItemById(id: Long)

    @Query("DELETE FROM food_items")
    suspend fun clearAllItems()

    @Query("SELECT * FROM pet_profile WHERE id = 1")
    fun observePetProfile(): Flow<PetProfileEntity?>

    @Query("SELECT * FROM pet_profile WHERE id = 1")
    suspend fun getPetProfileOnce(): PetProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPetProfile(profile: PetProfileEntity)

    @Query("UPDATE pet_profile SET ownerFirstName = :firstName, ownerLastName = :lastName WHERE id = 1")
    suspend fun updateOwnerName(firstName: String, lastName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWasteEvent(event: WasteEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWasteEvents(events: List<WasteEventEntity>)

    @Query("SELECT * FROM waste_events WHERE syncId = :syncId AND syncId != '' LIMIT 1")
    suspend fun getWasteEventBySyncId(syncId: String): WasteEventEntity?

    @Query("SELECT * FROM waste_events")
    suspend fun getAllWasteEventsOnce(): List<WasteEventEntity>

    @Query("DELETE FROM waste_events WHERE syncId = :syncId AND syncId != ''")
    suspend fun deleteWasteEventBySyncId(syncId: String)

    @Query("SELECT * FROM cached_recipes ORDER BY timesCooked DESC, createdAtEpochMs DESC")
    fun observeCachedRecipes(): Flow<List<CachedRecipeEntity>>

    @Query("SELECT * FROM cached_recipes")
    suspend fun getAllCachedRecipesOnce(): List<CachedRecipeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedRecipes(recipes: List<CachedRecipeEntity>)

    @Query("UPDATE cached_recipes SET timesCooked = timesCooked + 1 WHERE title = :title")
    suspend fun incrementRecipeCooked(title: String)

    @Query("UPDATE cached_recipes SET isFavorite = :favorite WHERE id = :id")
    suspend fun setRecipeFavorite(id: Long, favorite: Boolean)

    @Query("SELECT * FROM waste_events WHERE weekStartEpochDay = :weekStartEpochDay ORDER BY timestampEpochMs DESC")
    fun observeWeeklyEvents(weekStartEpochDay: Long): Flow<List<WasteEventEntity>>

    @Query("SELECT * FROM waste_events ORDER BY timestampEpochMs DESC")
    fun observeAllEvents(): Flow<List<WasteEventEntity>>
}
