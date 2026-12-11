package com.fridgepet.app

import com.fridgepet.app.data.local.PetProfileEntity
import com.fridgepet.app.domain.CurrencyFormatter
import com.fridgepet.app.domain.EvolutionStage
import com.fridgepet.app.domain.PetMoodEngine
import com.fridgepet.app.domain.PetSpecies
import com.fridgepet.app.domain.PetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PetMoodEngineTest {

    private val today = LocalDate.of(2026, 11, 11)
    private val noon = LocalTime.of(12, 0)
    private val lateNight = LocalTime.of(23, 30)

    @Test
    fun `returns HUNGRY when fewer than 3 items exist`() {
        val mood = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(today.plusDays(5).toEpochDay()),
            consecutiveGoodWeeks = 0,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = noon,
        )
        assertEquals(PetState.HUNGRY, mood.state)
        assertFalse(mood.hasCozyScarf)
    }

    @Test
    fun `unlocks Cozy Scarf after 1 low-waste week`() {
        val mood = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(
                today.plusDays(3).toEpochDay(),
                today.plusDays(4).toEpochDay(),
                today.plusDays(5).toEpochDay(),
            ),
            consecutiveGoodWeeks = 1,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = noon,
        )
        assertEquals(PetState.CONTENT, mood.state)
        assertTrue(mood.hasCozyScarf)
        assertEquals(EvolutionStage.STAGE_1, mood.evolutionStage)
    }

    @Test
    fun `returns ANXIOUS when item expires within 2 days`() {
        val mood = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(
                today.plusDays(1).toEpochDay(),
                today.plusDays(5).toEpochDay(),
                today.plusDays(6).toEpochDay(),
            ),
            consecutiveGoodWeeks = 0,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = noon,
        )
        assertEquals(PetState.ANXIOUS, mood.state)
        assertEquals(1, mood.expiringSoonCount)
    }

    @Test
    fun `returns SICK when expired item is sitting on shelf`() {
        val mood = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(
                today.minusDays(1).toEpochDay(),
                today.plusDays(5).toEpochDay(),
            ),
            consecutiveGoodWeeks = 1,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = lateNight,
        )
        assertEquals(PetState.SICK, mood.state)
        assertEquals(1, mood.expiredCount)
    }

    @Test
    fun `returns SLEEPY at night when no expired food`() {
        val mood = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(
                today.plusDays(4).toEpochDay(),
                today.plusDays(5).toEpochDay(),
                today.plusDays(6).toEpochDay(),
            ),
            consecutiveGoodWeeks = 2,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = lateNight,
        )
        assertEquals(PetState.SLEEPY, mood.state)
        assertEquals(EvolutionStage.STAGE_2, mood.evolutionStage)
    }

    @Test
    fun `verifies 10 PetSpecies entries exist with unique affinities`() {
        assertEquals(10, PetSpecies.entries.size)
        val species = PetSpecies.fromId("ZAATAR")
        assertEquals("Zaatar", species.displayName)
        assertEquals("Bakery & Flatbreads", species.foodAffinity)
    }

    @Test
    fun `verifies evolution progression up to Stage 3 Chef Hat`() {
        val stage1 = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(today.plusDays(4).toEpochDay(), today.plusDays(5).toEpochDay(), today.plusDays(6).toEpochDay()),
            consecutiveGoodWeeks = 0,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = noon,
        )
        assertEquals(EvolutionStage.STAGE_1, stage1.evolutionStage)
        assertFalse(stage1.hasCozyScarf)

        val scarf = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(today.plusDays(4).toEpochDay(), today.plusDays(5).toEpochDay(), today.plusDays(6).toEpochDay()),
            consecutiveGoodWeeks = 1,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = noon,
        )
        assertEquals(EvolutionStage.STAGE_1, scarf.evolutionStage)
        assertTrue(scarf.hasCozyScarf)

        val stage2 = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(today.plusDays(4).toEpochDay(), today.plusDays(5).toEpochDay(), today.plusDays(6).toEpochDay()),
            consecutiveGoodWeeks = 2,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = noon,
        )
        assertEquals(EvolutionStage.STAGE_2, stage2.evolutionStage)

        val stage3 = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(today.plusDays(4).toEpochDay(), today.plusDays(5).toEpochDay(), today.plusDays(6).toEpochDay()),
            consecutiveGoodWeeks = 4,
            celebratingUntilEpochMs = 0L,
            nowEpochMs = 1000L,
            today = today,
            localTime = noon,
        )
        assertEquals(EvolutionStage.STAGE_3, stage3.evolutionStage)
    }

    @Test
    fun `verifies celebrating state takes priority during active celebration window`() {
        val celebratingMood = PetMoodEngine.computeMood(
            expiryDatesEpochDay = listOf(today.plusDays(1).toEpochDay(), today.plusDays(4).toEpochDay(), today.plusDays(5).toEpochDay()),
            consecutiveGoodWeeks = 0,
            celebratingUntilEpochMs = 50_000L,
            nowEpochMs = 10_000L, // Active window
            today = today,
            localTime = noon,
        )
        assertEquals(PetState.CELEBRATING, celebratingMood.state)
    }

    @Test
    fun `verifies PetProfileEntity progressive trust defaults`() {
        val profile = PetProfileEntity()
        assertFalse(profile.isAccountLinked)
        assertEquals(0, profile.backupPromptCount)
        assertNull(profile.linkedAccountEmail)
        assertEquals("", profile.ownerFirstName)
        assertEquals("", profile.ownerLastName)
    }

    @Test
    fun `verifies CurrencyFormatter normalizes blank and formats amounts`() {
        assertEquals("AED", CurrencyFormatter.normalizedCode(""))
        assertEquals("USD", CurrencyFormatter.normalizedCode(" usd "))
        assertEquals("USD 12.50", CurrencyFormatter.format(12.5, "usd"))
        assertEquals("EUR 42", CurrencyFormatter.format(42.4, "EUR", decimals = 0))
    }
}
