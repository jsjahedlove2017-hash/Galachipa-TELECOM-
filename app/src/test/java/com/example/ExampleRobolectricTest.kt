package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.Customer
import com.example.data.LocalShopStore
import com.example.data.Memo
import com.example.data.PinHasher
import com.example.data.PrintSize
import com.example.ui.CloudSyncState
import com.example.ui.ShopSnapshot
import com.example.ui.friendlyGoogleAuthError
import com.example.ui.isPlaceholderClientId
import com.example.util.BrandedMemoRenderer
import androidx.credentials.exceptions.GetCredentialCancellationException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `first launch offline store seeds catalog and pin 3247`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storeFile = File(context.filesDir, "galachipa_store_v1.json")
        storeFile.delete()

        val store = LocalShopStore(context)
        val data = store.load()
        assertTrue("Expected seeded categories", data.categories.isNotEmpty())
        assertTrue("Expected seeded products", data.products.isNotEmpty())
        assertTrue("Expected PIN 3247 valid", PinHasher.verify("3247", data.settings.pinHash, data.settings.pinSalt))
        assertFalse("Expected wrong PIN rejected", PinHasher.verify("0000", data.settings.pinHash, data.settings.pinSalt))
        assertTrue("Expected local store file created", storeFile.exists())
        store.flushAndClose()
    }

    @Test
    fun `corrupted local store json recovers safely with defaults`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storeFile = File(context.filesDir, "galachipa_store_v1.json")
        storeFile.writeText("{invalid-json")

        val store = LocalShopStore(context)
        val data = store.load()
        assertTrue("Expected fallback categories", data.categories.isNotEmpty())
        assertTrue("Expected fallback products", data.products.isNotEmpty())
        assertTrue("Expected PIN 3247 preserved", PinHasher.verify("3247", data.settings.pinHash, data.settings.pinSalt))
        store.flushAndClose()
    }

    @Test
    fun `offline route grouping and customer hub totals work with empty and populated data`() {
        val emptySnapshot = ShopSnapshot()
        assertEquals(0.0, emptySnapshot.totalDue, 0.001)
        assertEquals(0.0, emptySnapshot.totalStockValueCost, 0.001)
        assertTrue(emptySnapshot.allRouteGroups.isEmpty())

        val snapshot = ShopSnapshot(
            routeGroups = listOf("কলেজপাড়া", "সদর রোড"),
            customers = listOf(
                Customer(id = "c1", name = "রহিম", phone = "01711111111", routeGroup = "কলেজপাড়া", totalDue = 500.0),
                Customer(id = "c2", name = "করিম", phone = "01722222222", routeGroup = "বাজার রোড", totalDue = 250.0)
            )
        )
        assertEquals(750.0, snapshot.totalDue, 0.001)
        assertEquals(listOf("কলেজপাড়া", "বাজার রোড", "সদর রোড"), snapshot.allRouteGroups)
    }

    @Test
    fun `branded memo png renders offline for empty and populated memos`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val emptyMemo = Memo(
            id = "m_empty",
            memoNumber = "GM-0001",
            dateStr = "2027-01-01",
            customerName = "টেস্ট গ্রাহক"
        )
        val emptyBmp = BrandedMemoRenderer.render(context, emptyMemo, PrintSize.A4, highRes = false)
        assertTrue(emptyBmp.width > 0 && emptyBmp.height > 0)
        emptyBmp.recycle()

        val memo = Memo(
            id = "m_full",
            memoNumber = "GM-0002",
            dateStr = "2027-01-01",
            customerName = "মোঃ জাবেদ",
            customerPhone = "01791699610",
            customerRoute = "কলেজপাড়া",
            items = listOf(
                mapOf(
                    "productId" to "p1",
                    "name" to "Type-C Fast Cable",
                    "unit" to "পিস",
                    "qty" to 2.0,
                    "price" to 150.0,
                    "purchasePrice" to 110.0,
                    "lineTotal" to 300.0,
                    "manual" to false
                )
            ),
            subtotal = 300.0,
            totalAmount = 300.0,
            paidAmount = 200.0,
            dueAmount = 100.0,
            delivered = false
        )
        val result = BrandedMemoRenderer.exportPngToCache(context, memo, PrintSize.A4)
        assertTrue("Expected offline PNG export to succeed: ${result.exceptionOrNull()}", result.isSuccess)
        val exported = File(File(context.cacheDir, "memos"), BrandedMemoRenderer.fileNameFor(memo, "png"))
        assertTrue("Expected exported PNG file to exist and be non-empty", exported.exists() && exported.length() > 0L)
    }

    @Test
    fun `lastSyncedAt persists locally and auth error mapper classifies failures clearly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storeFile = File(context.filesDir, "galachipa_store_v1.json")
        storeFile.delete()

        val store = LocalShopStore(context)
        val initial = store.load()
        val stamped = initial.copy(lastSyncedUid = "uid_123", lastSyncedAt = "01 Jan 2027, 02:10 AM")
        store.save(stamped)
        val reloaded = store.load()
        assertEquals("uid_123", reloaded.lastSyncedUid)
        assertEquals("01 Jan 2027, 02:10 AM", reloaded.lastSyncedAt)
        store.flushAndClose()

        val snap = ShopSnapshot(
            isCloudSignedIn = true,
            signedInEmail = "admin@example.com",
            cloudSyncState = CloudSyncState.SYNCED,
            lastSyncedAt = reloaded.lastSyncedAt
        )
        assertEquals(CloudSyncState.SYNCED, snap.cloudSyncState)
        assertTrue(isPlaceholderClientId("000000000000-placeholder.apps.googleusercontent.com"))
        assertFalse(isPlaceholderClientId("496528329760-real.apps.googleusercontent.com"))

        val cancelMsg = friendlyGoogleAuthError(GetCredentialCancellationException("User cancelled"))
        assertTrue(cancelMsg.contains("বাতিল"))
        assertTrue(cancelMsg.contains("3247"))

        val netMsg = friendlyGoogleAuthError(IOException("Unable to resolve host"))
        assertTrue(netMsg.contains("নেটওয়ার্ক"))

        val shaMsg = friendlyGoogleAuthError(IllegalStateException("DEVELOPER_ERROR: 10 SHA-1 mismatch"))
        assertTrue(shaMsg.contains("SHA-1"))
    }
}
