package com.rezeptbibliothek.app.integration

import com.rezeptbibliothek.app.domain.ShoppingListTransfer
import com.rezeptbibliothek.app.domain.model.TransferItem
import com.rezeptbibliothek.app.domain.model.TransferResult
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Unit tests for the ShoppingListTransfer integration logic.
 *
 * Since BringTransferImpl and ShareFallbackTransfer depend on Android Context,
 * these tests use testable fake implementations to verify the interface contract,
 * delegation logic, and the runtime fallback behavior used in IntegrationModule.
 */
@DisplayName("ShoppingListTransfer integration")
class ShoppingListTransferIntegrationTest {

    @Test
    @DisplayName("Bring transfer reports unavailable when app is not installed")
    fun `bring transfer unavailable when not installed`() {
        val transfer = FakeBringTransfer(installed = false)

        assertFalse(transfer.isAvailable())
    }

    @Test
    @DisplayName("Bring transfer reports available when app is installed")
    fun `bring transfer available when installed`() {
        val transfer = FakeBringTransfer(installed = true)

        assertTrue(transfer.isAvailable())
    }

    @Test
    @DisplayName("Bring transfer returns Unavailable result when app not installed")
    fun `bring transfer returns Unavailable when not installed`() = runTest {
        val transfer = FakeBringTransfer(installed = false)

        val result = transfer.transfer(listOf(TransferItem("Mehl", 500.0, "g")))

        assertEquals(TransferResult.Unavailable, result)
    }

    @Test
    @DisplayName("Bring transfer returns Success when app is installed")
    fun `bring transfer returns Success when installed`() = runTest {
        val transfer = FakeBringTransfer(installed = true)

        val result = transfer.transfer(listOf(TransferItem("Mehl", 500.0, "g")))

        assertEquals(TransferResult.Success, result)
    }

    @Test
    @DisplayName("Bring transfer returns Error when transfer fails")
    fun `bring transfer returns Error on failure`() = runTest {
        val transfer = FakeBringTransfer(installed = true, shouldFail = true)

        val result = transfer.transfer(listOf(TransferItem("Mehl", 500.0, "g")))

        assertTrue(result is TransferResult.Error)
    }

    @Test
    @DisplayName("Share fallback is always available")
    fun `share fallback always available`() {
        val transfer = FakeShareFallback()

        assertTrue(transfer.isAvailable())
    }

    @Test
    @DisplayName("Share fallback returns Success on transfer")
    fun `share fallback returns Success`() = runTest {
        val transfer = FakeShareFallback()

        val result = transfer.transfer(listOf(TransferItem("Mehl", 500.0, "g")))

        assertEquals(TransferResult.Success, result)
    }

    @Test
    @DisplayName("Share fallback returns Error when no target available")
    fun `share fallback returns Error when no target`() = runTest {
        val transfer = FakeShareFallback(shouldFail = true)

        val result = transfer.transfer(listOf(TransferItem("Mehl", 500.0, "g")))

        assertTrue(result is TransferResult.Error)
    }

    @Test
    @DisplayName("Delegating transfer uses Bring when available")
    fun `delegating transfer uses Bring when available`() = runTest {
        val bringTransfer = FakeBringTransfer(installed = true)
        val shareFallback = FakeShareFallback()
        val delegating = createDelegatingTransfer(bringTransfer, shareFallback)

        val result = delegating.transfer(listOf(TransferItem("Eier", 3.0, "Stück")))

        assertEquals(TransferResult.Success, result)
        assertEquals(1, bringTransfer.transferCount)
        assertEquals(0, shareFallback.transferCount)
    }

    @Test
    @DisplayName("Delegating transfer falls back to share when Bring unavailable")
    fun `delegating transfer falls back to share when Bring unavailable`() = runTest {
        val bringTransfer = FakeBringTransfer(installed = false)
        val shareFallback = FakeShareFallback()
        val delegating = createDelegatingTransfer(bringTransfer, shareFallback)

        val result = delegating.transfer(listOf(TransferItem("Eier", 3.0, "Stück")))

        assertEquals(TransferResult.Success, result)
        assertEquals(0, bringTransfer.transferCount)
        assertEquals(1, shareFallback.transferCount)
    }

    @Test
    @DisplayName("Delegating transfer falls back to share when Bring returns Unavailable")
    fun `delegating transfer falls back when Bring returns Unavailable at transfer time`() = runTest {
        // Simulate case where isAvailable() returns true but transfer() returns Unavailable
        // (e.g., app was uninstalled between check and transfer)
        val bringTransfer = FakeBringTransfer(installed = true, returnsUnavailable = true)
        val shareFallback = FakeShareFallback()
        val delegating = createDelegatingTransfer(bringTransfer, shareFallback)

        val result = delegating.transfer(listOf(TransferItem("Eier", 3.0, "Stück")))

        assertEquals(TransferResult.Success, result)
        assertEquals(1, shareFallback.transferCount)
    }

    @Test
    @DisplayName("Transfer items preserve scaled amounts")
    fun `transfer items preserve portion-scaled amounts`() = runTest {
        val bringTransfer = FakeBringTransfer(installed = true)
        val shareFallback = FakeShareFallback()
        val delegating = createDelegatingTransfer(bringTransfer, shareFallback)

        // Amounts already scaled: original 500g * (3 portions / 2 original) = 750g
        val items = listOf(
            TransferItem("Mehl", 750.0, "g"),
            TransferItem("Milch", 0.75, "l"),
            TransferItem("Salz", 1.5, null)
        )
        val result = delegating.transfer(items)

        assertEquals(TransferResult.Success, result)
        assertEquals(items, bringTransfer.lastTransferredItems)
    }

    @Test
    @DisplayName("Empty item list results in Success without any transfer attempt")
    fun `empty list returns Success`() = runTest {
        val bringTransfer = FakeBringTransfer(installed = true)
        val shareFallback = FakeShareFallback()
        val delegating = createDelegatingTransfer(bringTransfer, shareFallback)

        val result = delegating.transfer(emptyList())

        assertEquals(TransferResult.Success, result)
    }

    /**
     * Creates a delegating ShoppingListTransfer that mirrors the IntegrationModule logic:
     * runtime check for Bring! availability, with fallback to share.
     */
    private fun createDelegatingTransfer(
        bring: ShoppingListTransfer,
        fallback: ShoppingListTransfer
    ): ShoppingListTransfer {
        return object : ShoppingListTransfer {
            override fun isAvailable(): Boolean = bring.isAvailable()

            override suspend fun transfer(items: List<TransferItem>): TransferResult {
                return if (bring.isAvailable()) {
                    val result = bring.transfer(items)
                    if (result is TransferResult.Unavailable) {
                        fallback.transfer(items)
                    } else {
                        result
                    }
                } else {
                    fallback.transfer(items)
                }
            }
        }
    }
}

/**
 * Fake Bring! transfer for testing.
 */
private class FakeBringTransfer(
    private val installed: Boolean,
    private val shouldFail: Boolean = false,
    private val returnsUnavailable: Boolean = false
) : ShoppingListTransfer {
    var transferCount = 0
    var lastTransferredItems: List<TransferItem> = emptyList()

    override fun isAvailable(): Boolean = installed

    override suspend fun transfer(items: List<TransferItem>): TransferResult {
        if (!installed) return TransferResult.Unavailable
        if (returnsUnavailable) return TransferResult.Unavailable
        if (items.isEmpty()) return TransferResult.Success
        transferCount++
        lastTransferredItems = items
        return if (shouldFail) {
            TransferResult.Error("Transfer failed")
        } else {
            TransferResult.Success
        }
    }
}

/**
 * Fake share fallback for testing.
 */
private class FakeShareFallback(
    private val shouldFail: Boolean = false
) : ShoppingListTransfer {
    var transferCount = 0

    override fun isAvailable(): Boolean = true

    override suspend fun transfer(items: List<TransferItem>): TransferResult {
        if (items.isEmpty()) return TransferResult.Success
        transferCount++
        return if (shouldFail) {
            TransferResult.Error("No share target available")
        } else {
            TransferResult.Success
        }
    }
}
