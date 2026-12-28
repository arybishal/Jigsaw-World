package com.jigsawworld.app.data.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoinStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `starts at zero and each completion awards exactly ten`() {
        val store = CoinStore(folder.newFolder())
        assertEquals(0, store.balance())
        assertEquals(10, store.awardCompletion())
        // Replaying and completing again awards again.
        assertEquals(20, store.awardCompletion())
        assertEquals(20, store.balance())
    }

    @Test
    fun `balance persists across store instances`() {
        val dir = folder.newFolder()
        CoinStore(dir).awardCompletion()
        CoinStore(dir).awardCompletion()
        assertEquals(20, CoinStore(dir).balance())
    }

    @Test
    fun `hint costs fifty and repeat hints charge again`() {
        val store = CoinStore(folder.newFolder())
        repeat(12) { store.awardCompletion() } // 120
        assertEquals(70, store.spend(CoinStore.HINT_COST))
        assertEquals(20, store.spend(CoinStore.HINT_COST))
        assertEquals(20, store.balance())
    }

    @Test
    fun `insufficient balance blocks spend with no deduction`() {
        val store = CoinStore(folder.newFolder())
        repeat(4) { store.awardCompletion() } // 40 < 50
        assertNull(store.spend(CoinStore.HINT_COST))
        assertEquals(40, store.balance())
    }

    @Test
    fun `balance never goes negative`() {
        val store = CoinStore(folder.newFolder())
        assertNull(store.spend(CoinStore.HINT_COST))
        assertEquals(0, store.balance())
        repeat(5) { store.awardCompletion() } // exactly 50
        assertEquals(0, store.spend(CoinStore.HINT_COST))
        assertNull(store.spend(CoinStore.HINT_COST))
        assertEquals(0, store.balance())
    }

    @Test
    fun `magnet costs two hundred exactly once per spend`() {
        val dir = folder.newFolder()
        val store = CoinStore(dir)
        repeat(25) { store.awardCompletion() } // 250
        assertEquals(50, store.spend(CoinStore.MAGNET_COST))
        assertEquals(50, CoinStore(dir).balance())
        // Second magnet is unaffordable: blocked, no deduction, never negative.
        assertNull(store.spend(CoinStore.MAGNET_COST))
        assertEquals(50, store.balance())
    }

    @Test
    fun `monthly reward awards one thousand on top of daily coins`() {
        val store = CoinStore(folder.newFolder())
        assertEquals(10, store.awardCompletion())
        assertEquals(1010, store.awardCoins(1000))
    }
}
