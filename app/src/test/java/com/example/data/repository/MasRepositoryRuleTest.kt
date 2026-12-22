package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.CatalogItem
import com.example.data.model.Category
import com.example.data.model.CompanySettings
import com.example.data.model.Customer
import com.example.data.model.DatedAmountEntry
import com.example.data.model.LineItemDraft
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class MasRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun fullBusinessWorkflow_customerItemQuotationConvertInvoiceAndPartialPayments_succeeds() = runBlocking {
        val uid = signInTestUser("owner_${UUID.randomUUID()}@mas.pk")
        val repo = MasRepository(firestore)

        withTimeout(TIMEOUT_MS) {
            repo.ensureWorkspaceInitialized(uid, "Asif Khan", "asif@masengineering.pk")

            val catId = repo.saveCategory(uid, Category(name = "CNC Machining", description = "Precision parts"))
            assertTrue(catId.isNotBlank())

            val itemId = repo.saveCatalogItem(
                uid,
                CatalogItem(
                    itemName = "SS-304 Flange",
                    description = "CNC machined flange 4 inch",
                    categoryId = catId,
                    categoryName = "CNC Machining",
                    unit = "pcs",
                    purchasePrice = 3000.0,
                    salePrice = 5000.0,
                    taxPercentage = 17.0,
                ),
                "asif@masengineering.pk",
                "Owner",
            )
            assertTrue(itemId.isNotBlank())

            val custId = repo.saveCustomer(
                uid,
                Customer(
                    customerName = "Tariq Mehmood",
                    companyName = "Lahore Steel Works",
                    mobileNumber = "+92 300 1112233",
                    whatsappNumber = "+92 300 1112233",
                    email = "tariq@lahoresteel.pk",
                    address = "Bund Road, Lahore",
                    previousBalance = 0.0,
                ),
                "asif@masengineering.pk",
                "Owner",
            )
            val customers = repo.observeCustomers(uid).first { it.any { c -> c.id == custId } }
            val customer = customers.first { it.id == custId }

            val quoId = repo.saveQuotationAtomic(
                userId = uid,
                existingQuotation = null,
                customer = customer,
                quotationDate = "2026-11-15",
                validUntil = "2026-11-30",
                items = listOf(
                    LineItemDraft(
                        localKey = "1",
                        catalogItemId = itemId,
                        itemName = "SS-304 Flange",
                        description = "CNC machined flange 4 inch",
                        unit = "pcs",
                        unitPrice = 5000.0,
                        quantity = 4.0,
                    )
                ),
                discount = 1000.0,
                taxAmount = 3230.0,
                status = "accepted",
                termsAndConditions = "50% advance",
                notes = "Urgent delivery",
                actorEmail = "asif@masengineering.pk",
                actorRole = "Owner",
            )

            val invId = repo.convertQuotationToInvoiceAtomic(uid, quoId, "asif@masengineering.pk", "Owner")
            val invoices = repo.observeInvoices(uid).first { it.any { inv -> inv.id == invId } }
            val createdInv = invoices.first { it.id == invId }
            assertEquals(22230.0, createdInv.totalAmount, 0.01)
            assertEquals("unpaid", createdInv.paymentStatus)

            // Record partial payment
            val rcpId = repo.recordPaymentAtomic(
                userId = uid,
                invoiceId = invId,
                amount = 10000.0,
                paymentMethod = "Bank Transfer",
                paymentDate = "2026-11-15",
                referenceNo = "TXN-8899",
                notes = "First installment",
                actorEmail = "asif@masengineering.pk",
                actorRole = "Owner",
            )
            assertTrue(rcpId.isNotBlank())

            val updatedInvoices = repo.observeInvoices(uid).first { list ->
                list.any { it.id == invId && it.paymentStatus == "partial" }
            }
            val updatedInv = updatedInvoices.first { it.id == invId }
            assertEquals(12230.0, updatedInv.remainingDue, 0.01)

            val receipts = repo.observeReceipts(uid).first { it.any { r -> r.id == rcpId } }
            assertEquals(10000.0, receipts.first { it.id == rcpId }.amountPaid, 0.01)
        }
    }

    @Test
    fun crossUserAccess_isDeniedWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser("alice_${UUID.randomUUID()}@mas.pk")
        val aliceRepo = MasRepository(firestore)
        val custId = withTimeout(TIMEOUT_MS) {
            aliceRepo.ensureWorkspaceInitialized(aliceUid, "Alice", "alice@mas.pk")
            aliceRepo.saveCustomer(
                aliceUid,
                Customer(customerName = "Alice Client", mobileNumber = "03001234567"),
                "alice@mas.pk",
                "Owner",
            )
        }
        assertTrue(custId.isNotBlank())

        signInTestUser("bob_${UUID.randomUUID()}@mas.pk")
        val bobRepo = MasRepository(firestore)

        var caught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                bobRepo.observeCustomers(aliceUid).first()
            }
        } catch (t: Throwable) {
            caught = t
        }
        val fsEx = checkNotNull(caught?.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $caught" }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx.code)
    }

    @Test
    fun unauthenticatedAccess_isDeniedWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = MasRepository(firestore)
        var caught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeInvoices("some_uid").first()
            }
        } catch (t: Throwable) {
            caught = t
        }
            val fsEx = checkNotNull(caught?.unwrapFirestoreException()) { "Expected FirebaseFirestoreException, got $caught" }
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx.code)
    }

    @Test
    fun datedAdvancesAndTitleCustomization_succeeds() = runBlocking {
        val uid = signInTestUser("owner_adv_${UUID.randomUUID()}@mas.pk")
        val repo = MasRepository(firestore)

        withTimeout(TIMEOUT_MS) {
            repo.ensureWorkspaceInitialized(uid, "Owner", "owner@mas.pk")

            repo.saveCompanySettings(
                uid,
                CompanySettings(
                    companyName = "MAS Engineering",
                    titleFontFamily = "Serif",
                    titleFontSize = 26.0,
                    titleFontWeight = "ExtraBold",
                    titleColorHex = "#1D4ED8",
                    invoiceLayoutStyle = "CREATIVE_DESIGNER",
                    invoicePrimaryColorHex = "#1E1B4B",
                    invoiceSecondaryColorHex = "#475569",
                    invoiceAccentColorHex = "#4F46E5",
                    invoiceBgTintHex = "#FAFAFF",
                    watermarkEnabled = false,
                ),
                "owner@mas.pk",
                "Owner",
            )
            val settings = repo.observeCompanySettings(uid).first { it.titleFontSize == 26.0 }
            assertEquals("Serif", settings.titleFontFamily)
            assertEquals("#1D4ED8", settings.titleColorHex)
            assertEquals("CREATIVE_DESIGNER", settings.invoiceLayoutStyle)
            assertEquals("#1E1B4B", settings.invoicePrimaryColorHex)
            assertEquals("#475569", settings.invoiceSecondaryColorHex)
            assertEquals("#4F46E5", settings.invoiceAccentColorHex)
            assertEquals("#FAFAFF", settings.invoiceBgTintHex)
            assertEquals(false, settings.watermarkEnabled)

            val custId = repo.saveCustomer(
                uid,
                Customer(customerName = "Dated Advance Buyer", mobileNumber = "03009998877"),
                "owner@mas.pk",
                "Owner",
            )
            val customer = repo.observeCustomers(uid).first { it.any { c -> c.id == custId } }.first { it.id == custId }

            val invId = repo.createInvoiceAtomic(
                userId = uid,
                customer = customer,
                issueDate = "2026-11-10",
                dueDate = "2026-11-25",
                items = listOf(
                    LineItemDraft(localKey = "1", itemName = "Valve Assembly", description = "Steel", unit = "pcs", unitPrice = 50000.0, quantity = 1.0)
                ),
                discount = 0.0,
                taxAmount = 0.0,
                advanceEntries = listOf(
                    DatedAmountEntry(amount = 10000.0, date = "2026-11-10", method = "Cash", note = "1st advance"),
                ),
                paymentMethod = "Cash",
                notes = "",
                actorEmail = "owner@mas.pk",
                actorRole = "Owner",
            )

            repo.recordAdvanceAtomic(
                userId = uid,
                invoiceId = invId,
                amount = 15000.0,
                advanceDate = "2026-11-14",
                method = "Bank Transfer",
                note = "2nd advance",
                actorEmail = "owner@mas.pk",
                actorRole = "Owner",
            )

            val updatedInv = repo.observeInvoices(uid).first { list ->
                list.any { it.id == invId && it.advanceEntries.size == 2 }
            }.first { it.id == invId }
            assertEquals(25000.0, updatedInv.advancePayment, 0.01)
            assertEquals(25000.0, updatedInv.remainingDue, 0.01)
            assertEquals("2026-11-10", updatedInv.advanceEntries[0].date)
            assertEquals("2026-11-14", updatedInv.advanceEntries[1].date)
        }
    }

    @Test
    fun cloudBackupConfigAndSnapshotLifecycle_succeeds() = runBlocking {
        val uid = signInTestUser("owner_bkp_${UUID.randomUUID()}@mas.pk")
        val repo = MasRepository(firestore)

        withTimeout(TIMEOUT_MS) {
            repo.ensureWorkspaceInitialized(uid, "Owner", "owner@mas.pk")

            repo.saveCompanySettings(
                uid,
                CompanySettings(
                    companyName = "MAS Engineering",
                    upiId = "mas@okaxis",
                    paymentQrEnabled = true,
                    autoDailyBackupEnabled = true,
                    backupFrequency = "Daily (Auto Sync)",
                    backupRetentionDays = 7L,
                ),
                "owner@mas.pk",
                "Owner",
            )
            val savedSettings = repo.observeCompanySettings(uid).first { it.upiId == "mas@okaxis" }
            assertEquals(true, savedSettings.paymentQrEnabled)
            assertEquals(true, savedSettings.autoDailyBackupEnabled)
            assertEquals(7L, savedSettings.backupRetentionDays)

            val backupId = repo.createCloudBackupSnapshot(
                userId = uid,
                backupType = "auto_daily",
                actorEmail = "owner@mas.pk",
                actorRole = "Owner",
                retentionDays = 7L,
            )
            assertTrue(backupId.startsWith("auto_"))

            val snapshots = repo.observeCloudBackups(uid).first { list -> list.any { it.id == backupId } }
            assertTrue(snapshots.first { it.id == backupId }.payloadJson.contains("company_settings"))

            // Repeated auto_daily call on same day must be idempotent and never fail update rules
            val repeatId = repo.createCloudBackupSnapshot(
                userId = uid,
                backupType = "auto_daily",
                actorEmail = "owner@mas.pk",
                actorRole = "Owner",
                retentionDays = 7L,
            )
            assertEquals(backupId, repeatId)

            repo.deleteCloudBackup(uid, backupId, "owner@mas.pk", "Owner")
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}
