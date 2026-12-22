package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ActivityLog
import com.example.data.model.CatalogItem
import com.example.data.model.Category
import com.example.data.model.CloudBackupRecord
import com.example.data.model.CompanySettings
import com.example.data.model.Customer
import com.example.data.model.CustomerLedgerEntry
import com.example.data.model.DatedAmountEntry
import com.example.data.model.DocumentSequence
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.LineItemDraft
import com.example.data.model.Payment
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentReminderLog
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import com.example.data.model.TeamRole
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class MasRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun userDoc(userId: String) = db.collection("users").document(userId)
    private fun rolesCol(userId: String) = userDoc(userId).collection("roles")
    private fun settingsCol(userId: String) = userDoc(userId).collection("company_settings")
    private fun customersCol(userId: String) = userDoc(userId).collection("customers")
    private fun categoriesCol(userId: String) = userDoc(userId).collection("categories")
    private fun itemsCol(userId: String) = userDoc(userId).collection("items")
    private fun invoicesCol(userId: String) = userDoc(userId).collection("invoices")
    private fun invoiceItemsCol(userId: String) = userDoc(userId).collection("invoice_items")
    private fun quotationsCol(userId: String) = userDoc(userId).collection("quotations")
    private fun quotationItemsCol(userId: String) = userDoc(userId).collection("quotation_items")
    private fun paymentsCol(userId: String) = userDoc(userId).collection("payments")
    private fun receiptsCol(userId: String) = userDoc(userId).collection("payment_receipts")
    private fun ledgerCol(userId: String) = userDoc(userId).collection("customer_ledger")
    private fun sequencesCol(userId: String) = userDoc(userId).collection("document_sequences")
    private fun logsCol(userId: String) = userDoc(userId).collection("activity_logs")
    private fun cloudBackupsCol(userId: String) = userDoc(userId).collection("cloud_backups")
    private fun remindersCol(userId: String) = userDoc(userId).collection("payment_reminders")

    private fun <T> Query.observeList(
        path: String,
        clazz: Class<T>,
    ): Flow<List<T>> = snapshots()
        .map { snap -> snap.toObjects(clazz, ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
            throw (firestoreError ?: error)
        }

    // --- BOOTSTRAP & PROFILE ---

    suspend fun ensureWorkspaceInitialized(
        userId: String,
        displayName: String,
        email: String,
    ) {
        val profileRef = userDoc(userId)
        try {
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                val safeName = displayName.ifBlank { "MAS Admin" }.take(120)
                val safeEmail = email.ifBlank { "owner@masengineering.pk" }.take(200)
                profileRef.set(
                    mapOf(
                        "userId" to userId,
                        "displayName" to safeName,
                        "email" to safeEmail,
                        "phone" to "",
                        "preferredLanguage" to "en",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val settingsRef = settingsCol(userId).document("default")
            if (!settingsRef.get().await().exists()) {
                val defaults = CompanySettings(userId = userId)
                settingsRef.set(companySettingsCreateMap(userId, defaults)).await()
            }

            val seqDefaults = listOf(
                Triple("invoice", "INV", 1L),
                Triple("quotation", "QUO", 1L),
                Triple("receipt", "RCP", 1L),
                Triple("customer", "CUST", 1L),
                Triple("item", "ITM", 1L),
            )
            for ((docType, prefix, nextNum) in seqDefaults) {
                val seqRef = sequencesCol(userId).document(docType)
                if (!seqRef.get().await().exists()) {
                    seqRef.set(
                        mapOf(
                            "userId" to userId,
                            "docType" to docType,
                            "prefix" to prefix,
                            "nextNumber" to nextNum,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            val ownerRoleRef = rolesCol(userId).document("owner_default")
            if (!ownerRoleRef.get().await().exists()) {
                ownerRoleRef.set(
                    mapOf(
                        "userId" to userId,
                        "memberName" to displayName.ifBlank { "Owner" }.take(120),
                        "email" to email.take(200),
                        "mobileNumber" to "",
                        "roleName" to "Owner",
                        "canManageInvoices" to true,
                        "canManageQuotations" to true,
                        "canManagePayments" to true,
                        "canManageCustomers" to true,
                        "canManageItems" to true,
                        "canViewReports" to true,
                        "canManageSettings" to true,
                        "isActive" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profileRef.path)
            throw e
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        userDoc(userId).snapshots()
            .map { snap -> snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$userId")
                throw (fsErr ?: error)
            }

    suspend fun updatePreferredLanguage(userId: String, langCode: String) {
        val ref = userDoc(userId)
        try {
            ref.update(
                mapOf(
                    "preferredLanguage" to langCode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    // --- COMPANY SETTINGS ---

    fun observeCompanySettings(userId: String): Flow<CompanySettings> =
        settingsCol(userId).document("default").snapshots()
            .map { snap ->
                snap.toObject(CompanySettings::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: CompanySettings(id = "default", userId = userId)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$userId/company_settings/default")
                throw (fsErr ?: error)
            }

    suspend fun saveCompanySettings(
        userId: String,
        settings: CompanySettings,
        actorEmail: String,
        actorRole: String,
    ) {
        val ref = settingsCol(userId).document("default")
        try {
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "companyName" to settings.companyName.trim().ifBlank { "MAS Engineering" },
                        "officeAddress" to settings.officeAddress.trim(),
                        "email" to settings.email.trim(),
                        "phone" to settings.phone.trim(),
                        "ntn" to settings.ntn.trim(),
                        "bankName" to settings.bankName.trim(),
                        "branchName" to settings.branchName.trim(),
                        "accountTitle" to settings.accountTitle.trim(),
                        "accountNumber" to settings.accountNumber.trim(),
                        "iban" to settings.iban.trim(),
                        "upiId" to settings.upiId.trim(),
                        "paymentQrEnabled" to settings.paymentQrEnabled,
                        "customQrCodes" to mapCustomQrCodes(settings.customQrCodes),
                        "defaultQrId" to settings.defaultQrId.trim().ifBlank { "meezan_builtin" },
                        "paymentInstructions" to settings.paymentInstructions.trim(),
                        "authorizedPerson" to settings.authorizedPerson.trim(),
                        "termsAndConditions" to settings.termsAndConditions.trim(),
                        "agreementStatement" to settings.agreementStatement.trim(),
                        "logoBase64" to settings.logoBase64,
                        "signatureBase64" to settings.signatureBase64,
                        "stampBase64" to settings.stampBase64,
                        "autoAttachStamp" to settings.autoAttachStamp,
                        "titleFontFamily" to settings.titleFontFamily,
                        "titleFontSize" to settings.titleFontSize.coerceIn(14.0, 40.0),
                        "titleFontWeight" to settings.titleFontWeight,
                        "titleColorHex" to settings.titleColorHex,
                        "titleBannerBase64" to settings.titleBannerBase64,
                        "invoiceLayoutStyle" to settings.invoiceLayoutStyle,
                        "invoicePrimaryColorHex" to settings.invoicePrimaryColorHex,
                        "invoiceSecondaryColorHex" to settings.invoiceSecondaryColorHex,
                        "invoiceAccentColorHex" to settings.invoiceAccentColorHex,
                        "invoiceBgTintHex" to settings.invoiceBgTintHex,
                        "watermarkEnabled" to settings.watermarkEnabled,
                        "autoDailyBackupEnabled" to settings.autoDailyBackupEnabled,
                        "backupFrequency" to settings.backupFrequency,
                        "backupRetentionDays" to settings.backupRetentionDays,
                        "lastAutoBackupDate" to settings.lastAutoBackupDate,
                        "lastBackupAt" to settings.lastBackupAt,
                        "remindersEnabled" to settings.remindersEnabled,
                        "reminderDaysBefore" to settings.reminderDaysBefore.coerceIn(0L, 60L),
                        "reminderDaysAfter" to settings.reminderDaysAfter.coerceIn(0L, 90L),
                        "reminderEmailEnabled" to settings.reminderEmailEnabled,
                        "reminderWhatsappEnabled" to settings.reminderWhatsappEnabled,
                        "reminderEmailTemplate" to settings.reminderEmailTemplate.trim(),
                        "reminderWhatsappTemplate" to settings.reminderWhatsappTemplate.trim(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(companySettingsCreateMap(userId, settings)).await()
            }
            appendActivityLog(userId, actorEmail, actorRole, "UPDATE_SETTINGS", "company_settings", "default", "Updated ${settings.companyName.ifBlank { "MAS Engineering" }} settings")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    private fun mapCustomQrCodes(entries: List<com.example.data.model.PaymentQrEntry>): List<Map<String, Any>> =
        entries
            .filter { it.providerName.isNotBlank() && it.qrImageBase64.isNotBlank() }
            .take(10)
            .map { e ->
                mapOf(
                    "id" to e.id.trim().ifBlank { "qr_${System.currentTimeMillis()}" },
                    "providerName" to e.providerName.trim(),
                    "accountTitle" to e.accountTitle.trim(),
                    "accountNumber" to e.accountNumber.trim(),
                    "qrImageBase64" to e.qrImageBase64,
                    "isActive" to e.isActive,
                )
            }

    private fun companySettingsCreateMap(userId: String, s: CompanySettings): Map<String, Any> = mapOf(
        "userId" to userId,
        "companyName" to s.companyName.trim().ifBlank { "MAS Engineering" },
        "officeAddress" to s.officeAddress.trim(),
        "email" to s.email.trim(),
        "phone" to s.phone.trim(),
        "ntn" to s.ntn.trim(),
        "bankName" to s.bankName.trim(),
        "branchName" to s.branchName.trim(),
        "accountTitle" to s.accountTitle.trim(),
        "accountNumber" to s.accountNumber.trim(),
        "iban" to s.iban.trim(),
        "upiId" to s.upiId.trim(),
        "paymentQrEnabled" to s.paymentQrEnabled,
        "customQrCodes" to mapCustomQrCodes(s.customQrCodes),
        "defaultQrId" to s.defaultQrId.trim().ifBlank { "meezan_builtin" },
        "paymentInstructions" to s.paymentInstructions.trim(),
        "authorizedPerson" to s.authorizedPerson.trim(),
        "termsAndConditions" to s.termsAndConditions.trim(),
        "agreementStatement" to s.agreementStatement.trim(),
        "logoBase64" to s.logoBase64,
        "signatureBase64" to s.signatureBase64,
        "stampBase64" to s.stampBase64,
        "autoAttachStamp" to s.autoAttachStamp,
        "titleFontFamily" to s.titleFontFamily,
        "titleFontSize" to s.titleFontSize.coerceIn(14.0, 40.0),
        "titleFontWeight" to s.titleFontWeight,
        "titleColorHex" to s.titleColorHex,
        "titleBannerBase64" to s.titleBannerBase64,
        "invoiceLayoutStyle" to s.invoiceLayoutStyle,
        "invoicePrimaryColorHex" to s.invoicePrimaryColorHex,
        "invoiceSecondaryColorHex" to s.invoiceSecondaryColorHex,
        "invoiceAccentColorHex" to s.invoiceAccentColorHex,
        "invoiceBgTintHex" to s.invoiceBgTintHex,
        "watermarkEnabled" to s.watermarkEnabled,
        "autoDailyBackupEnabled" to s.autoDailyBackupEnabled,
        "backupFrequency" to s.backupFrequency,
        "backupRetentionDays" to s.backupRetentionDays,
        "lastAutoBackupDate" to s.lastAutoBackupDate,
        "lastBackupAt" to s.lastBackupAt,
        "remindersEnabled" to s.remindersEnabled,
        "reminderDaysBefore" to s.reminderDaysBefore.coerceIn(0L, 60L),
        "reminderDaysAfter" to s.reminderDaysAfter.coerceIn(0L, 90L),
        "reminderEmailEnabled" to s.reminderEmailEnabled,
        "reminderWhatsappEnabled" to s.reminderWhatsappEnabled,
        "reminderEmailTemplate" to s.reminderEmailTemplate.trim(),
        "reminderWhatsappTemplate" to s.reminderWhatsappTemplate.trim(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    // --- CUSTOMERS ---

    fun observeCustomers(userId: String): Flow<List<Customer>> =
        customersCol(userId).observeList("users/$userId/customers", Customer::class.java)

    suspend fun saveCustomer(
        userId: String,
        customer: Customer,
        actorEmail: String,
        actorRole: String,
    ): String {
        val isNew = customer.id.isBlank()
        val ref = if (isNew) customersCol(userId).document() else customersCol(userId).document(customer.id)
        try {
            if (isNew) {
                val seqRef = sequencesCol(userId).document("customer")
                val code = db.runTransaction { tx ->
                    val seqSnap = tx.get(seqRef)
                    val nextNum = (seqSnap.getLong("nextNumber") ?: 1L)
                    val prefix = seqSnap.getString("prefix") ?: "CUST"
                    val formatted = customer.customerCode.ifBlank { "$prefix-${nextNum.toString().padStart(4, '0')}" }
                    if (seqSnap.exists()) {
                        tx.update(seqRef, mapOf("nextNumber" to nextNum + 1L, "updatedAt" to FieldValue.serverTimestamp()))
                    } else {
                        tx.set(seqRef, mapOf("userId" to userId, "docType" to "customer", "prefix" to "CUST", "nextNumber" to nextNum + 1L, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    tx.set(
                        ref,
                        mapOf(
                            "userId" to userId,
                            "customerCode" to formatted,
                            "customerName" to customer.customerName.trim(),
                            "companyName" to customer.companyName.trim(),
                            "contactPerson" to customer.contactPerson.trim(),
                            "mobileNumber" to customer.mobileNumber.trim(),
                            "whatsappNumber" to customer.whatsappNumber.trim().ifBlank { customer.mobileNumber.trim() },
                            "email" to customer.email.trim(),
                            "address" to customer.address.trim(),
                            "ntn" to customer.ntn.trim(),
                            "recurring" to customer.recurring,
                            "previousBalance" to CurrencyFormatter.round2(customer.previousBalance),
                            "totalInvoices" to 0L,
                            "totalPayments" to 0.0,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    if (customer.previousBalance != 0.0) {
                        val ledgerRef = ledgerCol(userId).document()
                        tx.set(
                            ledgerRef,
                            mapOf(
                                "userId" to userId,
                                "customerId" to ref.id,
                                "customerName" to customer.customerName.trim(),
                                "entryType" to "opening_balance",
                                "referenceId" to ref.id,
                                "referenceNumber" to formatted,
                                "description" to "Opening balance",
                                "debitAmount" to CurrencyFormatter.round2(customer.previousBalance.coerceAtLeast(0.0)),
                                "creditAmount" to CurrencyFormatter.round2((-customer.previousBalance).coerceAtLeast(0.0)),
                                "runningBalance" to CurrencyFormatter.round2(customer.previousBalance),
                                "entryDate" to PakistanTime.todayIso(),
                                "createdAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                    formatted
                }.await()
                appendActivityLog(userId, actorEmail, actorRole, "CREATE_CUSTOMER", "customer", ref.id, "Added customer ${customer.customerName} ($code)")
            } else {
                ref.update(
                    mapOf(
                        "customerName" to customer.customerName.trim(),
                        "companyName" to customer.companyName.trim(),
                        "contactPerson" to customer.contactPerson.trim(),
                        "mobileNumber" to customer.mobileNumber.trim(),
                        "whatsappNumber" to customer.whatsappNumber.trim(),
                        "email" to customer.email.trim(),
                        "address" to customer.address.trim(),
                        "ntn" to customer.ntn.trim(),
                        "recurring" to customer.recurring,
                        "previousBalance" to CurrencyFormatter.round2(customer.previousBalance),
                        "totalInvoices" to customer.totalInvoices,
                        "totalPayments" to CurrencyFormatter.round2(customer.totalPayments),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                appendActivityLog(userId, actorEmail, actorRole, "UPDATE_CUSTOMER", "customer", ref.id, "Updated customer ${customer.customerName}")
            }
            return ref.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    suspend fun deleteCustomer(userId: String, customerId: String, customerName: String, actorEmail: String, actorRole: String) {
        val ref = customersCol(userId).document(customerId)
        try {
            ref.delete().await()
            appendActivityLog(userId, actorEmail, actorRole, "DELETE_CUSTOMER", "customer", customerId, "Deleted customer $customerName")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    // --- CATEGORIES & ITEMS ---

    fun observeCategories(userId: String): Flow<List<Category>> =
        categoriesCol(userId).observeList("users/$userId/categories", Category::class.java)

    suspend fun saveCategory(userId: String, category: Category): String {
        val isNew = category.id.isBlank()
        val ref = if (isNew) categoriesCol(userId).document() else categoriesCol(userId).document(category.id)
        try {
            if (isNew) {
                ref.set(
                    mapOf(
                        "userId" to userId,
                        "name" to category.name.trim(),
                        "description" to category.description.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to category.name.trim(),
                        "description" to category.description.trim(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            return ref.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    suspend fun deleteCategory(userId: String, categoryId: String) {
        val ref = categoriesCol(userId).document(categoryId)
        try {
            ref.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    fun observeItems(userId: String): Flow<List<CatalogItem>> =
        itemsCol(userId).observeList("users/$userId/items", CatalogItem::class.java)

    suspend fun saveCatalogItem(
        userId: String,
        item: CatalogItem,
        actorEmail: String,
        actorRole: String,
    ): String {
        val isNew = item.id.isBlank()
        val ref = if (isNew) itemsCol(userId).document() else itemsCol(userId).document(item.id)
        try {
            if (isNew) {
                val seqRef = sequencesCol(userId).document("item")
                db.runTransaction { tx ->
                    val seqSnap = tx.get(seqRef)
                    val nextNum = seqSnap.getLong("nextNumber") ?: 1L
                    val prefix = seqSnap.getString("prefix") ?: "ITM"
                    val code = item.itemCode.ifBlank { "$prefix-${nextNum.toString().padStart(4, '0')}" }
                    if (seqSnap.exists()) {
                        tx.update(seqRef, mapOf("nextNumber" to nextNum + 1L, "updatedAt" to FieldValue.serverTimestamp()))
                    } else {
                        tx.set(seqRef, mapOf("userId" to userId, "docType" to "item", "prefix" to "ITM", "nextNumber" to nextNum + 1L, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    tx.set(
                        ref,
                        mapOf(
                            "userId" to userId,
                            "itemCode" to code,
                            "itemName" to item.itemName.trim(),
                            "description" to item.description.trim(),
                            "categoryId" to item.categoryId,
                            "categoryName" to item.categoryName.trim(),
                            "unit" to item.unit.trim().ifBlank { "pcs" },
                            "purchasePrice" to CurrencyFormatter.round2(item.purchasePrice.coerceAtLeast(0.0)),
                            "salePrice" to CurrencyFormatter.round2(item.salePrice.coerceAtLeast(0.0)),
                            "taxPercentage" to CurrencyFormatter.round2(item.taxPercentage.coerceIn(0.0, 100.0)),
                            "isActive" to item.isActive,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }.await()
                appendActivityLog(userId, actorEmail, actorRole, "CREATE_ITEM", "item", ref.id, "Added item ${item.itemName}")
            } else {
                ref.update(
                    mapOf(
                        "itemCode" to item.itemCode.trim(),
                        "itemName" to item.itemName.trim(),
                        "description" to item.description.trim(),
                        "categoryId" to item.categoryId,
                        "categoryName" to item.categoryName.trim(),
                        "unit" to item.unit.trim().ifBlank { "pcs" },
                        "purchasePrice" to CurrencyFormatter.round2(item.purchasePrice.coerceAtLeast(0.0)),
                        "salePrice" to CurrencyFormatter.round2(item.salePrice.coerceAtLeast(0.0)),
                        "taxPercentage" to CurrencyFormatter.round2(item.taxPercentage.coerceIn(0.0, 100.0)),
                        "isActive" to item.isActive,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                appendActivityLog(userId, actorEmail, actorRole, "UPDATE_ITEM", "item", ref.id, "Updated item ${item.itemName}")
            }
            return ref.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    suspend fun deleteCatalogItem(userId: String, itemId: String, itemName: String, actorEmail: String, actorRole: String) {
        val ref = itemsCol(userId).document(itemId)
        try {
            ref.delete().await()
            appendActivityLog(userId, actorEmail, actorRole, "DELETE_ITEM", "item", itemId, "Deleted item $itemName")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    // --- INVOICES ---

    fun observeInvoices(userId: String): Flow<List<Invoice>> =
        invoicesCol(userId).observeList("users/$userId/invoices", Invoice::class.java)

    fun observeAllInvoiceItems(userId: String): Flow<List<InvoiceItem>> =
        invoiceItemsCol(userId).observeList("users/$userId/invoice_items", InvoiceItem::class.java)

    suspend fun createInvoiceAtomic(
        userId: String,
        customer: Customer,
        issueDate: String,
        dueDate: String,
        items: List<LineItemDraft>,
        discount: Double,
        taxAmount: Double,
        advanceEntries: List<DatedAmountEntry>,
        paymentMethod: String,
        notes: String,
        signatureBase64: String = "",
        signedBy: String = "",
        signedAt: String = "",
        stampBase64: String = "",
        paymentProofBase64: String = "",
        transactionId: String = "",
        paymentProofProvider: String = "",
        actorEmail: String,
        actorRole: String,
    ): String {
        require(items.isNotEmpty()) { "At least one line item is required." }
        val invRef = invoicesCol(userId).document()
        val seqRef = sequencesCol(userId).document("invoice")
        val custRef = customersCol(userId).document(customer.id)
        val year = PakistanTime.extractYearKey(issueDate)
        val monthKey = PakistanTime.extractMonthKey(issueDate)

        try {
            val createdInvNo = db.runTransaction { tx ->
                val seqSnap = tx.get(seqRef)
                val custSnap = tx.get(custRef)
                val nextNum = seqSnap.getLong("nextNumber") ?: 1L
                val prefix = seqSnap.getString("prefix") ?: "INV"
                val invNumber = "$prefix-$year-${nextNum.toString().padStart(4, '0')}"

                val prevBal = custSnap.getDouble("previousBalance") ?: customer.previousBalance
                val prevTotalInv = custSnap.getLong("totalInvoices") ?: customer.totalInvoices
                val prevTotalPay = custSnap.getDouble("totalPayments") ?: customer.totalPayments

                val subtotal = CurrencyFormatter.round2(items.sumOf { it.lineAmount })
                val safeDiscount = CurrencyFormatter.round2(discount.coerceAtLeast(0.0))
                val safeTax = CurrencyFormatter.round2(taxAmount.coerceAtLeast(0.0))
                val netAmount = CurrencyFormatter.round2((subtotal - safeDiscount + safeTax).coerceAtLeast(0.0))
                val totalAmount = CurrencyFormatter.round2(netAmount + prevBal)
                val safeEntries = advanceEntries.filter { it.amount > 0.0 }.map { entry ->
                    mapOf(
                        "amount" to CurrencyFormatter.round2(entry.amount),
                        "date" to entry.date.ifBlank { issueDate },
                        "method" to entry.method.ifBlank { paymentMethod },
                        "note" to entry.note.trim(),
                    )
                }
                val safeAdvance = CurrencyFormatter.round2(safeEntries.sumOf { (it["amount"] as Double) })
                val remainingDue = CurrencyFormatter.round2((totalAmount - safeAdvance).coerceAtLeast(0.0))

                val status = when {
                    remainingDue <= 0.01 -> "paid"
                    safeAdvance > 0.0 -> "partial"
                    dueDate < PakistanTime.todayIso() -> "overdue"
                    else -> "unpaid"
                }

                if (seqSnap.exists()) {
                    tx.update(seqRef, mapOf("nextNumber" to nextNum + 1L, "updatedAt" to FieldValue.serverTimestamp()))
                } else {
                    tx.set(seqRef, mapOf("userId" to userId, "docType" to "invoice", "prefix" to "INV", "nextNumber" to nextNum + 1L, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()))
                }

                tx.set(
                    invRef,
                    mapOf(
                        "userId" to userId,
                        "invoiceNumber" to invNumber,
                        "customerId" to customer.id,
                        "customerName" to customer.customerName,
                        "customerCompany" to customer.companyName,
                        "customerAddress" to customer.address,
                        "customerPhone" to customer.mobileNumber,
                        "customerEmail" to customer.email,
                        "customerNtn" to customer.ntn,
                        "issueDate" to issueDate,
                        "dueDate" to dueDate,
                        "subtotal" to subtotal,
                        "discount" to safeDiscount,
                        "taxAmount" to safeTax,
                        "netAmount" to netAmount,
                        "totalAmount" to totalAmount,
                        "advancePayment" to safeAdvance,
                        "advanceEntries" to safeEntries,
                        "previousBalance" to CurrencyFormatter.round2(prevBal),
                        "amountPaid" to safeAdvance,
                        "remainingDue" to remainingDue,
                        "paymentMethod" to paymentMethod,
                        "paymentStatus" to status,
                        "notes" to notes.trim(),
                        "sourceQuotationId" to "",
                        "signatureBase64" to signatureBase64,
                        "signedBy" to signedBy.trim(),
                        "signedAt" to signedAt.trim(),
                        "stampBase64" to stampBase64,
                        "paymentProofBase64" to paymentProofBase64,
                        "transactionId" to transactionId.trim(),
                        "paymentProofProvider" to paymentProofProvider.trim(),
                        "monthKey" to monthKey,
                        "yearKey" to year,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                items.forEachIndexed { idx, draft ->
                    val lineRef = invoiceItemsCol(userId).document()
                    tx.set(
                        lineRef,
                        mapOf(
                            "userId" to userId,
                            "invoiceId" to invRef.id,
                            "catalogItemId" to draft.catalogItemId,
                            "itemName" to draft.itemName.trim(),
                            "description" to draft.description.trim(),
                            "unit" to draft.unit.ifBlank { "pcs" },
                            "unitPrice" to CurrencyFormatter.round2(draft.unitPrice.coerceAtLeast(0.0)),
                            "quantity" to draft.quantity.coerceAtLeast(0.01),
                            "lineAmount" to CurrencyFormatter.round2(draft.lineAmount),
                            "sortOrder" to idx.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                val newCustomerBal = CurrencyFormatter.round2(prevBal + netAmount - safeAdvance)
                tx.update(
                    custRef,
                    mapOf(
                        "totalInvoices" to prevTotalInv + 1L,
                        "totalPayments" to CurrencyFormatter.round2(prevTotalPay + safeAdvance),
                        "previousBalance" to newCustomerBal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val ledgerRef = ledgerCol(userId).document()
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to userId,
                        "customerId" to customer.id,
                        "customerName" to customer.customerName,
                        "entryType" to "invoice",
                        "referenceId" to invRef.id,
                        "referenceNumber" to invNumber,
                        "description" to "Invoice $invNumber (Net ${CurrencyFormatter.pkr(netAmount)})",
                        "debitAmount" to netAmount,
                        "creditAmount" to safeAdvance,
                        "runningBalance" to newCustomerBal,
                        "entryDate" to issueDate,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                invNumber
            }.await()

            appendActivityLog(userId, actorEmail, actorRole, "CREATE_INVOICE", "invoice", invRef.id, "Created invoice $createdInvNo for ${customer.customerName}")
            return invRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, invRef.path)
            throw e
        }
    }

    suspend fun deleteInvoice(userId: String, invoice: Invoice, actorEmail: String, actorRole: String) {
        val invRef = invoicesCol(userId).document(invoice.id)
        try {
            val lineSnaps = invoiceItemsCol(userId).whereEqualTo("invoiceId", invoice.id).get().await()
            val batch = db.batch()
            lineSnaps.documents.forEach { batch.delete(it.reference) }
            batch.delete(invRef)
            batch.commit().await()
            appendActivityLog(userId, actorEmail, actorRole, "DELETE_INVOICE", "invoice", invoice.id, "Deleted invoice ${invoice.invoiceNumber}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, invRef.path)
            throw e
        }
    }

    suspend fun updateInvoiceSignature(
        userId: String,
        invoiceId: String,
        signatureBase64: String,
        signedBy: String,
        signedAt: String,
        actorEmail: String,
        actorRole: String,
    ) {
        val ref = invoicesCol(userId).document(invoiceId)
        try {
            ref.update(
                mapOf(
                    "signatureBase64" to signatureBase64,
                    "signedBy" to signedBy.trim(),
                    "signedAt" to signedAt.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendActivityLog(userId, actorEmail, actorRole, "SIGN_INVOICE", "invoice", invoiceId, "Signed invoice digitally as ${signedBy.ifBlank { "Authorized Signatory" }}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    suspend fun updateInvoiceStamp(
        userId: String,
        invoiceId: String,
        stampBase64: String,
        actorEmail: String,
        actorRole: String,
    ) {
        val ref = invoicesCol(userId).document(invoiceId)
        try {
            ref.update(
                mapOf(
                    "stampBase64" to stampBase64,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val msg = if (stampBase64.isNotBlank()) "Attached official stamp to invoice" else "Removed stamp from invoice"
            appendActivityLog(userId, actorEmail, actorRole, "STAMP_INVOICE", "invoice", invoiceId, msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    suspend fun updateInvoicePaymentProof(
        userId: String,
        invoiceId: String,
        paymentProofBase64: String,
        transactionId: String,
        paymentProofProvider: String,
        actorEmail: String,
        actorRole: String,
    ) {
        val ref = invoicesCol(userId).document(invoiceId)
        try {
            ref.update(
                mapOf(
                    "paymentProofBase64" to paymentProofBase64,
                    "transactionId" to transactionId.trim(),
                    "paymentProofProvider" to paymentProofProvider.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val summary = buildString {
                append("Updated payment proof")
                if (paymentProofProvider.isNotBlank()) append(" ($paymentProofProvider)")
                if (transactionId.isNotBlank()) append(" TID: ${transactionId.trim()}")
            }
            appendActivityLog(userId, actorEmail, actorRole, "UPDATE_PAYMENT_PROOF", "invoice", invoiceId, summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    // --- QUOTATIONS ---

    fun observeQuotations(userId: String): Flow<List<Quotation>> =
        quotationsCol(userId).observeList("users/$userId/quotations", Quotation::class.java)

    fun observeAllQuotationItems(userId: String): Flow<List<QuotationItem>> =
        quotationItemsCol(userId).observeList("users/$userId/quotation_items", QuotationItem::class.java)

    suspend fun saveQuotationAtomic(
        userId: String,
        existingQuotation: Quotation?,
        customer: Customer,
        quotationDate: String,
        validUntil: String,
        items: List<LineItemDraft>,
        discount: Double,
        taxAmount: Double,
        status: String,
        termsAndConditions: String,
        notes: String,
        actorEmail: String,
        actorRole: String,
    ): String {
        require(items.isNotEmpty()) { "At least one line item is required." }
        val isNew = existingQuotation == null
        val quoRef = if (isNew) quotationsCol(userId).document() else quotationsCol(userId).document(existingQuotation!!.id)
        val seqRef = sequencesCol(userId).document("quotation")
        val year = PakistanTime.extractYearKey(quotationDate)
        val monthKey = PakistanTime.extractMonthKey(quotationDate)

        val subtotal = CurrencyFormatter.round2(items.sumOf { it.lineAmount })
        val safeDiscount = CurrencyFormatter.round2(discount.coerceAtLeast(0.0))
        val safeTax = CurrencyFormatter.round2(taxAmount.coerceAtLeast(0.0))
        val grandTotal = CurrencyFormatter.round2((subtotal - safeDiscount + safeTax).coerceAtLeast(0.0))

        try {
            val existingLines = if (!isNew) {
                quotationItemsCol(userId).whereEqualTo("quotationId", quoRef.id).get().await().documents
            } else {
                emptyList()
            }

            val quoNum = db.runTransaction { tx ->
                val num = if (isNew) {
                    val seqSnap = tx.get(seqRef)
                    val nextNum = seqSnap.getLong("nextNumber") ?: 1L
                    val prefix = seqSnap.getString("prefix") ?: "QUO"
                    val formatted = "$prefix-$year-${nextNum.toString().padStart(4, '0')}"
                    if (seqSnap.exists()) {
                        tx.update(seqRef, mapOf("nextNumber" to nextNum + 1L, "updatedAt" to FieldValue.serverTimestamp()))
                    } else {
                        tx.set(seqRef, mapOf("userId" to userId, "docType" to "quotation", "prefix" to "QUO", "nextNumber" to nextNum + 1L, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    tx.set(
                        quoRef,
                        mapOf(
                            "userId" to userId,
                            "quotationNumber" to formatted,
                            "customerId" to customer.id,
                            "customerName" to customer.customerName,
                            "customerCompany" to customer.companyName,
                            "customerAddress" to customer.address,
                            "customerPhone" to customer.mobileNumber,
                            "customerEmail" to customer.email,
                            "customerNtn" to customer.ntn,
                            "quotationDate" to quotationDate,
                            "validUntil" to validUntil,
                            "subtotal" to subtotal,
                            "discount" to safeDiscount,
                            "taxAmount" to safeTax,
                            "grandTotal" to grandTotal,
                            "status" to status,
                            "termsAndConditions" to termsAndConditions.trim(),
                            "notes" to notes.trim(),
                            "convertedInvoiceId" to "",
                            "monthKey" to monthKey,
                            "yearKey" to year,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    formatted
                } else {
                    tx.update(
                        quoRef,
                        mapOf(
                            "customerId" to customer.id,
                            "customerName" to customer.customerName,
                            "customerCompany" to customer.companyName,
                            "customerAddress" to customer.address,
                            "customerPhone" to customer.mobileNumber,
                            "customerEmail" to customer.email,
                            "customerNtn" to customer.ntn,
                            "quotationDate" to quotationDate,
                            "validUntil" to validUntil,
                            "subtotal" to subtotal,
                            "discount" to safeDiscount,
                            "taxAmount" to safeTax,
                            "grandTotal" to grandTotal,
                            "status" to status,
                            "termsAndConditions" to termsAndConditions.trim(),
                            "notes" to notes.trim(),
                            "monthKey" to monthKey,
                            "yearKey" to year,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    existingLines.forEach { tx.delete(it.reference) }
                    existingQuotation!!.quotationNumber
                }

                items.forEachIndexed { idx, draft ->
                    val lineRef = quotationItemsCol(userId).document()
                    tx.set(
                        lineRef,
                        mapOf(
                            "userId" to userId,
                            "quotationId" to quoRef.id,
                            "catalogItemId" to draft.catalogItemId,
                            "itemName" to draft.itemName.trim(),
                            "description" to draft.description.trim(),
                            "unit" to draft.unit.ifBlank { "pcs" },
                            "unitPrice" to CurrencyFormatter.round2(draft.unitPrice.coerceAtLeast(0.0)),
                            "quantity" to draft.quantity.coerceAtLeast(0.01),
                            "lineAmount" to CurrencyFormatter.round2(draft.lineAmount),
                            "sortOrder" to idx.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                num
            }.await()

            appendActivityLog(
                userId,
                actorEmail,
                actorRole,
                if (isNew) "CREATE_QUOTATION" else "UPDATE_QUOTATION",
                "quotation",
                quoRef.id,
                "${if (isNew) "Created" else "Updated"} quotation $quoNum for ${customer.customerName}",
            )
            return quoRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, quoRef.path)
            throw e
        }
    }

    suspend fun updateQuotationStatus(
        userId: String,
        quotation: Quotation,
        newStatus: String,
        actorEmail: String,
        actorRole: String,
    ) {
        val ref = quotationsCol(userId).document(quotation.id)
        try {
            ref.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendActivityLog(userId, actorEmail, actorRole, "QUOTATION_STATUS", "quotation", quotation.id, "Marked ${quotation.quotationNumber} as $newStatus")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            throw e
        }
    }

    suspend fun deleteQuotation(userId: String, quotation: Quotation, actorEmail: String, actorRole: String) {
        val ref = quotationsCol(userId).document(quotation.id)
        try {
            val lineSnaps = quotationItemsCol(userId).whereEqualTo("quotationId", quotation.id).get().await()
            val batch = db.batch()
            lineSnaps.documents.forEach { batch.delete(it.reference) }
            batch.delete(ref)
            batch.commit().await()
            appendActivityLog(userId, actorEmail, actorRole, "DELETE_QUOTATION", "quotation", quotation.id, "Deleted quotation ${quotation.quotationNumber}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    suspend fun convertQuotationToInvoiceAtomic(
        userId: String,
        quotationId: String,
        actorEmail: String,
        actorRole: String,
    ): String {
        val quoRef = quotationsCol(userId).document(quotationId)
        val invRef = invoicesCol(userId).document()
        val seqRef = sequencesCol(userId).document("invoice")
        val today = PakistanTime.todayIso()
        val due = PakistanTime.addDaysIso(15)
        val year = PakistanTime.extractYearKey(today)
        val monthKey = PakistanTime.extractMonthKey(today)

        try {
            val quoteItems = quotationItemsCol(userId)
                .whereEqualTo("quotationId", quotationId)
                .get()
                .await()
                .toObjects(QuotationItem::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.sortOrder }

            val resultInvNum = db.runTransaction { tx ->
                val quoSnap = tx.get(quoRef)
                val quote = quoSnap.toObject(Quotation::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Quotation not found")
                if (quote.status == "converted") {
                    throw IllegalStateException("Quotation already converted to invoice")
                }

                val custRef = customersCol(userId).document(quote.customerId)
                val custSnap = tx.get(custRef)
                val seqSnap = tx.get(seqRef)

                val nextNum = seqSnap.getLong("nextNumber") ?: 1L
                val prefix = seqSnap.getString("prefix") ?: "INV"
                val invNumber = "$prefix-$year-${nextNum.toString().padStart(4, '0')}"

                val prevBal = custSnap.getDouble("previousBalance") ?: 0.0
                val prevTotalInv = custSnap.getLong("totalInvoices") ?: 0L
                val netAmount = CurrencyFormatter.round2(quote.grandTotal)
                val totalAmount = CurrencyFormatter.round2(netAmount + prevBal)

                if (seqSnap.exists()) {
                    tx.update(seqRef, mapOf("nextNumber" to nextNum + 1L, "updatedAt" to FieldValue.serverTimestamp()))
                } else {
                    tx.set(seqRef, mapOf("userId" to userId, "docType" to "invoice", "prefix" to "INV", "nextNumber" to nextNum + 1L, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()))
                }

                tx.set(
                    invRef,
                    mapOf(
                        "userId" to userId,
                        "invoiceNumber" to invNumber,
                        "customerId" to quote.customerId,
                        "customerName" to quote.customerName,
                        "customerCompany" to quote.customerCompany,
                        "customerAddress" to quote.customerAddress,
                        "customerPhone" to quote.customerPhone,
                        "customerEmail" to quote.customerEmail,
                        "customerNtn" to quote.customerNtn,
                        "issueDate" to today,
                        "dueDate" to due,
                        "subtotal" to CurrencyFormatter.round2(quote.subtotal),
                        "discount" to CurrencyFormatter.round2(quote.discount),
                        "taxAmount" to CurrencyFormatter.round2(quote.taxAmount),
                        "netAmount" to netAmount,
                        "totalAmount" to totalAmount,
                        "advancePayment" to 0.0,
                        "advanceEntries" to emptyList<Map<String, Any>>(),
                        "previousBalance" to CurrencyFormatter.round2(prevBal),
                        "amountPaid" to 0.0,
                        "remainingDue" to totalAmount,
                        "paymentMethod" to "Bank Transfer",
                        "paymentStatus" to if (totalAmount <= 0.01) "paid" else "unpaid",
                        "notes" to quote.notes,
                        "sourceQuotationId" to quote.id,
                        "monthKey" to monthKey,
                        "yearKey" to year,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                quoteItems.forEachIndexed { idx, qItem ->
                    val invItemRef = invoiceItemsCol(userId).document()
                    tx.set(
                        invItemRef,
                        mapOf(
                            "userId" to userId,
                            "invoiceId" to invRef.id,
                            "catalogItemId" to qItem.catalogItemId,
                            "itemName" to qItem.itemName,
                            "description" to qItem.description,
                            "unit" to qItem.unit,
                            "unitPrice" to qItem.unitPrice,
                            "quantity" to qItem.quantity,
                            "lineAmount" to qItem.lineAmount,
                            "sortOrder" to idx.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                val newCustomerBal = CurrencyFormatter.round2(prevBal + netAmount)
                if (custSnap.exists()) {
                    tx.update(
                        custRef,
                        mapOf(
                            "totalInvoices" to prevTotalInv + 1L,
                            "previousBalance" to newCustomerBal,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                tx.update(
                    quoRef,
                    mapOf(
                        "status" to "converted",
                        "convertedInvoiceId" to invRef.id,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val ledgerRef = ledgerCol(userId).document()
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to userId,
                        "customerId" to quote.customerId,
                        "customerName" to quote.customerName,
                        "entryType" to "invoice",
                        "referenceId" to invRef.id,
                        "referenceNumber" to invNumber,
                        "description" to "Converted from ${quote.quotationNumber} -> $invNumber",
                        "debitAmount" to netAmount,
                        "creditAmount" to 0.0,
                        "runningBalance" to newCustomerBal,
                        "entryDate" to today,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                invNumber
            }.await()

            appendActivityLog(userId, actorEmail, actorRole, "CONVERT_QUOTATION", "invoice", invRef.id, "Converted quotation $quotationId to invoice $resultInvNum")
            return invRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, quoRef.path)
            throw e
        }
    }

    // --- PAYMENTS, RECEIPTS & LEDGER ---

    fun observePayments(userId: String): Flow<List<Payment>> =
        paymentsCol(userId).observeList("users/$userId/payments", Payment::class.java)

    fun observeReceipts(userId: String): Flow<List<PaymentReceipt>> =
        receiptsCol(userId).observeList("users/$userId/payment_receipts", PaymentReceipt::class.java)

    fun observeCustomerLedger(userId: String): Flow<List<CustomerLedgerEntry>> =
        ledgerCol(userId).observeList("users/$userId/customer_ledger", CustomerLedgerEntry::class.java)

    suspend fun recordPaymentAtomic(
        userId: String,
        invoiceId: String,
        amount: Double,
        paymentMethod: String,
        paymentDate: String,
        referenceNo: String,
        notes: String,
        actorEmail: String,
        actorRole: String,
    ): String {
        val safeAmount = CurrencyFormatter.round2(amount)
        require(safeAmount > 0.0) { "Payment amount must be greater than zero." }

        val invRef = invoicesCol(userId).document(invoiceId)
        val payRef = paymentsCol(userId).document()
        val rcpRef = receiptsCol(userId).document()
        val seqRef = sequencesCol(userId).document("receipt")
        val year = PakistanTime.extractYearKey(paymentDate)

        try {
            val rcpNumber = db.runTransaction { tx ->
                val invSnap = tx.get(invRef)
                val invoice = invSnap.toObject(Invoice::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Invoice not found")
                val custRef = customersCol(userId).document(invoice.customerId)
                val custSnap = tx.get(custRef)
                val seqSnap = tx.get(seqRef)

                val nextNum = seqSnap.getLong("nextNumber") ?: 1L
                val prefix = seqSnap.getString("prefix") ?: "RCP"
                val receiptNumber = "$prefix-$year-${nextNum.toString().padStart(4, '0')}"

                val newPaid = CurrencyFormatter.round2(invoice.amountPaid + safeAmount)
                val newRemaining = CurrencyFormatter.round2((invoice.totalAmount - newPaid).coerceAtLeast(0.0))
                val newStatus = when {
                    newRemaining <= 0.01 -> "paid"
                    newPaid > 0.0 -> "partial"
                    else -> invoice.paymentStatus
                }

                val prevCustPay = custSnap.getDouble("totalPayments") ?: 0.0
                val prevCustBal = custSnap.getDouble("previousBalance") ?: 0.0
                val newCustBal = CurrencyFormatter.round2(prevCustBal - safeAmount)

                if (seqSnap.exists()) {
                    tx.update(seqRef, mapOf("nextNumber" to nextNum + 1L, "updatedAt" to FieldValue.serverTimestamp()))
                } else {
                    tx.set(seqRef, mapOf("userId" to userId, "docType" to "receipt", "prefix" to "RCP", "nextNumber" to nextNum + 1L, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()))
                }

                tx.update(
                    invRef,
                    mapOf(
                        "amountPaid" to newPaid,
                        "remainingDue" to newRemaining,
                        "paymentStatus" to newStatus,
                        "paymentMethod" to paymentMethod,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                if (custSnap.exists()) {
                    tx.update(
                        custRef,
                        mapOf(
                            "totalPayments" to CurrencyFormatter.round2(prevCustPay + safeAmount),
                            "previousBalance" to newCustBal,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                tx.set(
                    payRef,
                    mapOf(
                        "userId" to userId,
                        "invoiceId" to invoice.id,
                        "invoiceNumber" to invoice.invoiceNumber,
                        "customerId" to invoice.customerId,
                        "customerName" to invoice.customerName,
                        "amount" to safeAmount,
                        "paymentMethod" to paymentMethod,
                        "paymentDate" to paymentDate,
                        "referenceNo" to referenceNo.trim(),
                        "notes" to notes.trim(),
                        "receiptId" to rcpRef.id,
                        "receiptNumber" to receiptNumber,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                tx.set(
                    rcpRef,
                    mapOf(
                        "userId" to userId,
                        "receiptNumber" to receiptNumber,
                        "paymentId" to payRef.id,
                        "invoiceId" to invoice.id,
                        "invoiceNumber" to invoice.invoiceNumber,
                        "customerId" to invoice.customerId,
                        "customerName" to invoice.customerName,
                        "amountPaid" to safeAmount,
                        "remainingBalance" to newRemaining,
                        "paymentMethod" to paymentMethod,
                        "paymentDate" to paymentDate,
                        "referenceNo" to referenceNo.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                val ledgerRef = ledgerCol(userId).document()
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to userId,
                        "customerId" to invoice.customerId,
                        "customerName" to invoice.customerName,
                        "entryType" to "payment",
                        "referenceId" to payRef.id,
                        "referenceNumber" to receiptNumber,
                        "description" to "Payment for ${invoice.invoiceNumber} via $paymentMethod",
                        "debitAmount" to 0.0,
                        "creditAmount" to safeAmount,
                        "runningBalance" to newCustBal,
                        "entryDate" to paymentDate,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                receiptNumber
            }.await()

            appendActivityLog(userId, actorEmail, actorRole, "RECORD_PAYMENT", "payment", payRef.id, "Recorded ${CurrencyFormatter.pkr(safeAmount)} ($rcpNumber)")
            return rcpRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, payRef.path)
            throw e
        }
    }

    suspend fun recordAdvanceAtomic(
        userId: String,
        invoiceId: String,
        amount: Double,
        advanceDate: String,
        method: String,
        note: String,
        actorEmail: String,
        actorRole: String,
    ) {
        val safeAmount = CurrencyFormatter.round2(amount)
        require(safeAmount > 0.0) { "Advance amount must be greater than zero." }
        val invRef = invoicesCol(userId).document(invoiceId)

        try {
            val invNumber = db.runTransaction { tx ->
                val invSnap = tx.get(invRef)
                val invoice = invSnap.toObject(Invoice::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Invoice not found")
                val custRef = customersCol(userId).document(invoice.customerId)
                val custSnap = tx.get(custRef)

                val existingEntries = invoice.advanceEntries.toMutableList()
                if (existingEntries.isEmpty() && invoice.advancePayment > 0.001) {
                    existingEntries.add(
                        DatedAmountEntry(
                            amount = CurrencyFormatter.round2(invoice.advancePayment),
                            date = invoice.issueDate,
                            method = invoice.paymentMethod,
                            note = "Initial advance",
                        )
                    )
                }
                existingEntries.add(
                    DatedAmountEntry(
                        amount = safeAmount,
                        date = advanceDate.ifBlank { PakistanTime.todayIso() },
                        method = method.ifBlank { "Cash" },
                        note = note.trim(),
                    )
                )

                val newAdvanceTotal = CurrencyFormatter.round2(existingEntries.sumOf { it.amount })
                val newPaid = CurrencyFormatter.round2(invoice.amountPaid + safeAmount)
                val newRemaining = CurrencyFormatter.round2((invoice.totalAmount - newPaid).coerceAtLeast(0.0))
                val newStatus = when {
                    newRemaining <= 0.01 -> "paid"
                    newPaid > 0.0 -> "partial"
                    else -> invoice.paymentStatus
                }

                val prevCustPay = custSnap.getDouble("totalPayments") ?: 0.0
                val prevCustBal = custSnap.getDouble("previousBalance") ?: 0.0
                val newCustBal = CurrencyFormatter.round2(prevCustBal - safeAmount)

                tx.update(
                    invRef,
                    mapOf(
                        "advancePayment" to newAdvanceTotal,
                        "advanceEntries" to existingEntries.map { entry ->
                            mapOf(
                                "amount" to CurrencyFormatter.round2(entry.amount),
                                "date" to entry.date,
                                "method" to entry.method,
                                "note" to entry.note,
                            )
                        },
                        "amountPaid" to newPaid,
                        "remainingDue" to newRemaining,
                        "paymentStatus" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                if (custSnap.exists()) {
                    tx.update(
                        custRef,
                        mapOf(
                            "totalPayments" to CurrencyFormatter.round2(prevCustPay + safeAmount),
                            "previousBalance" to newCustBal,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                val ledgerRef = ledgerCol(userId).document()
                tx.set(
                    ledgerRef,
                    mapOf(
                        "userId" to userId,
                        "customerId" to invoice.customerId,
                        "customerName" to invoice.customerName,
                        "entryType" to "payment",
                        "referenceId" to invoice.id,
                        "referenceNumber" to invoice.invoiceNumber,
                        "description" to "Advance for ${invoice.invoiceNumber} (${advanceDate.ifBlank { PakistanTime.todayIso() }})",
                        "debitAmount" to 0.0,
                        "creditAmount" to safeAmount,
                        "runningBalance" to newCustBal,
                        "entryDate" to advanceDate.ifBlank { PakistanTime.todayIso() },
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                invoice.invoiceNumber
            }.await()

            appendActivityLog(userId, actorEmail, actorRole, "RECORD_ADVANCE", "invoice", invoiceId, "Recorded advance ${CurrencyFormatter.pkr(safeAmount)} on $invNumber ($advanceDate)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, invRef.path)
            throw e
        }
    }

    // --- ROLES & LOGS ---

    fun observeRoles(userId: String): Flow<List<TeamRole>> =
        rolesCol(userId).observeList("users/$userId/roles", TeamRole::class.java)

    suspend fun saveRole(userId: String, role: TeamRole, actorEmail: String, actorRole: String) {
        val isNew = role.id.isBlank()
        val ref = if (isNew) rolesCol(userId).document() else rolesCol(userId).document(role.id)
        try {
            if (isNew) {
                ref.set(
                    mapOf(
                        "userId" to userId,
                        "memberName" to role.memberName.trim(),
                        "email" to role.email.trim(),
                        "mobileNumber" to role.mobileNumber.trim(),
                        "roleName" to role.roleName,
                        "canManageInvoices" to role.canManageInvoices,
                        "canManageQuotations" to role.canManageQuotations,
                        "canManagePayments" to role.canManagePayments,
                        "canManageCustomers" to role.canManageCustomers,
                        "canManageItems" to role.canManageItems,
                        "canViewReports" to role.canViewReports,
                        "canManageSettings" to role.canManageSettings,
                        "isActive" to role.isActive,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "memberName" to role.memberName.trim(),
                        "email" to role.email.trim(),
                        "mobileNumber" to role.mobileNumber.trim(),
                        "roleName" to role.roleName,
                        "canManageInvoices" to role.canManageInvoices,
                        "canManageQuotations" to role.canManageQuotations,
                        "canManagePayments" to role.canManagePayments,
                        "canManageCustomers" to role.canManageCustomers,
                        "canManageItems" to role.canManageItems,
                        "canViewReports" to role.canViewReports,
                        "canManageSettings" to role.canManageSettings,
                        "isActive" to role.isActive,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            appendActivityLog(userId, actorEmail, actorRole, "SAVE_ROLE", "role", ref.id, "Updated role for ${role.memberName} (${role.roleName})")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    suspend fun deleteRole(userId: String, roleId: String, memberName: String, actorEmail: String, actorRole: String) {
        val ref = rolesCol(userId).document(roleId)
        try {
            ref.delete().await()
            appendActivityLog(userId, actorEmail, actorRole, "DELETE_ROLE", "role", roleId, "Removed team member $memberName")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    fun observeActivityLogs(userId: String): Flow<List<ActivityLog>> =
        logsCol(userId).observeList("users/$userId/activity_logs", ActivityLog::class.java)

    suspend fun appendActivityLog(
        userId: String,
        actorEmail: String,
        actorRole: String,
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
    ) {
        val ref = logsCol(userId).document()
        try {
            ref.set(
                mapOf(
                    "userId" to userId,
                    "actorEmail" to actorEmail.ifBlank { "owner@masengineering.pk" },
                    "actorRole" to actorRole.ifBlank { "Owner" },
                    "action" to action,
                    "entityType" to entityType,
                    "entityId" to entityId,
                    "summary" to summary.take(500),
                    "timestampStr" to PakistanTime.nowReadable(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
        }
    }

    // --- BACKUP & RESTORE + CLOUD BACKUPS ---

    fun observeCloudBackups(userId: String): Flow<List<CloudBackupRecord>> =
        cloudBackupsCol(userId).observeList("users/$userId/cloud_backups", CloudBackupRecord::class.java)

    suspend fun createCloudBackupSnapshot(
        userId: String,
        backupType: String,
        actorEmail: String,
        actorRole: String,
        retentionDays: Long = 30L,
    ): String {
        val today = PakistanTime.todayIso()
        val timeLabel = PakistanTime.nowReadable()
        val backupId = if (backupType == "auto_daily") {
            "auto_${today}"
        } else {
            "manual_${System.currentTimeMillis()}"
        }
        val ref = cloudBackupsCol(userId).document(backupId)
        try {
            if (backupType == "auto_daily") {
                val existingSnap = ref.get().await()
                if (existingSnap.exists()) {
                    settingsCol(userId).document("default").update(
                        mapOf("lastAutoBackupDate" to today, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                    return backupId
                }
            }
            val root = JSONObject()
            root.put("version", 1)
            root.put("exportedAt", timeLabel)
            var recordCount = 0L
            var invoiceCount = 0L
            var quotationCount = 0L
            var customerCount = 0L

            val collections = listOf(
                "company_settings" to settingsCol(userId),
                "customers" to customersCol(userId),
                "categories" to categoriesCol(userId),
                "items" to itemsCol(userId),
                "invoices" to invoicesCol(userId),
                "invoice_items" to invoiceItemsCol(userId),
                "quotations" to quotationsCol(userId),
                "quotation_items" to quotationItemsCol(userId),
                "payments" to paymentsCol(userId),
                "roles" to rolesCol(userId),
                "document_sequences" to sequencesCol(userId),
            )
            for ((name, col) in collections) {
                val snap = col.get().await()
                val arr = JSONArray()
                for (doc in snap.documents) {
                    val obj = JSONObject()
                    obj.put("_docId", doc.id)
                    doc.data?.forEach { (k, v) ->
                        if (v !is Timestamp) {
                            // Keep cloud backup doc compact by stripping large binary base64 blobs
                            val isLargeImage = (k == "logoBase64" || k == "signatureBase64" || k == "titleBannerBase64") &&
                                (v as? String).orEmpty().length > 30_000
                            if (!isLargeImage) {
                                obj.put(k, if (v is List<*>) JSONArray(v) else v)
                            }
                        }
                    }
                    arr.put(obj)
                    recordCount++
                }
                if (name == "invoices") invoiceCount = snap.size().toLong()
                if (name == "quotations") quotationCount = snap.size().toLong()
                if (name == "customers") customerCount = snap.size().toLong()
                root.put(name, arr)
            }

            val payloadJson = root.toString().take(840_000)
            ref.set(
                mapOf(
                    "userId" to userId,
                    "backupDate" to today,
                    "backupTimeLabel" to timeLabel,
                    "backupType" to backupType,
                    "recordCount" to recordCount,
                    "invoiceCount" to invoiceCount,
                    "quotationCount" to quotationCount,
                    "customerCount" to customerCount,
                    "payloadJson" to payloadJson,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val settingsRef = settingsCol(userId).document("default")
            val settingsUpdates = mutableMapOf<String, Any>(
                "lastBackupAt" to timeLabel,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (backupType == "auto_daily") {
                settingsUpdates["lastAutoBackupDate"] = today
            }
            settingsRef.update(settingsUpdates).await()

            // Enforce retention limit on old backups if > 0
            if (retentionDays > 0L) {
                val allSnapshots = cloudBackupsCol(userId).get().await().documents
                val maxToKeep = retentionDays.toInt().coerceAtLeast(3)
                if (allSnapshots.size > maxToKeep) {
                    val sortedOldestFirst = allSnapshots.sortedBy { it.getTimestamp("createdAt")?.seconds ?: 0L }
                    val excessCount = allSnapshots.size - maxToKeep
                    for (oldDoc in sortedOldestFirst.take(excessCount)) {
                        if (oldDoc.id != backupId) {
                            oldDoc.reference.delete().await()
                        }
                    }
                }
            }

            appendActivityLog(
                userId,
                actorEmail,
                actorRole,
                if (backupType == "auto_daily") "AUTO_DAILY_BACKUP" else "CLOUD_BACKUP",
                "cloud_backup",
                backupId,
                "Saved Firestore cloud backup snapshot ($recordCount records, $invoiceCount invoices)",
            )
            return backupId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            throw e
        }
    }

    suspend fun deleteCloudBackup(userId: String, backupId: String, actorEmail: String, actorRole: String) {
        val ref = cloudBackupsCol(userId).document(backupId)
        try {
            ref.delete().await()
            appendActivityLog(userId, actorEmail, actorRole, "DELETE_BACKUP", "cloud_backup", backupId, "Deleted cloud backup snapshot $backupId")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }

    suspend fun exportBackupJson(userId: String): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", PakistanTime.nowReadable())

        val collections = listOf(
            "company_settings" to settingsCol(userId),
            "customers" to customersCol(userId),
            "categories" to categoriesCol(userId),
            "items" to itemsCol(userId),
            "invoices" to invoicesCol(userId),
            "invoice_items" to invoiceItemsCol(userId),
            "quotations" to quotationsCol(userId),
            "quotation_items" to quotationItemsCol(userId),
            "payments" to paymentsCol(userId),
            "roles" to rolesCol(userId),
            "document_sequences" to sequencesCol(userId),
        )
        for ((name, col) in collections) {
            val snap = col.get().await()
            val arr = JSONArray()
            for (doc in snap.documents) {
                val obj = JSONObject()
                obj.put("_docId", doc.id)
                doc.data?.forEach { (k, v) ->
                    if (v !is Timestamp) {
                        obj.put(k, if (v is List<*>) JSONArray(v) else v)
                    }
                }
                arr.put(obj)
            }
            root.put(name, arr)
        }
        settingsCol(userId).document("default").update(
            mapOf("lastBackupAt" to PakistanTime.nowReadable(), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        return root.toString(2)
    }

    private fun jsonArrayToList(arr: JSONArray): List<Any> {
        val list = mutableListOf<Any>()
        for (i in 0 until arr.length()) {
            val item = arr.get(i)
            when (item) {
                is JSONObject -> {
                    val m = mutableMapOf<String, Any>()
                    val keys = item.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = item.get(k)
                        if (v != JSONObject.NULL) m[k] = v
                    }
                    list.add(m)
                }
                is JSONArray -> list.add(jsonArrayToList(item))
                else -> if (item != JSONObject.NULL) list.add(item)
            }
        }
        return list
    }

    suspend fun restoreBackupJson(
        userId: String,
        jsonStr: String,
        actorEmail: String,
        actorRole: String,
    ): Int {
        val root = JSONObject(jsonStr)
        var count = 0
        val colMap = mapOf(
            "company_settings" to settingsCol(userId),
            "customers" to customersCol(userId),
            "categories" to categoriesCol(userId),
            "items" to itemsCol(userId),
            "invoices" to invoicesCol(userId),
            "invoice_items" to invoiceItemsCol(userId),
            "quotations" to quotationsCol(userId),
            "quotation_items" to quotationItemsCol(userId),
            "payments" to paymentsCol(userId),
            "roles" to rolesCol(userId),
            "document_sequences" to sequencesCol(userId),
        )
        val batch = db.batch()
        for ((name, col) in colMap) {
            val arr = root.optJSONArray(name) ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val docId = obj.optString("_docId").takeIf { it.isNotBlank() } ?: continue
                val existingSnap = col.document(docId).get().await()
                val payload = mutableMapOf<String, Any>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "_docId" || key == "createdAt" || key == "updatedAt") continue
                    val value = obj.get(key)
                    if (value != JSONObject.NULL) {
                        payload[key] = if (value is JSONArray) jsonArrayToList(value) else value
                    }
                }
                payload["userId"] = userId
                payload["createdAt"] = existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
                payload["updatedAt"] = FieldValue.serverTimestamp()
                batch.set(col.document(docId), payload)
                count++
            }
        }
        batch.commit().await()
        appendActivityLog(userId, actorEmail, actorRole, "RESTORE_BACKUP", "backup", "restore", "Restored $count records from backup")
        return count
    }

    // --- PAYMENT REMINDERS ---

    fun observePaymentReminders(userId: String): Flow<List<PaymentReminderLog>> =
        remindersCol(userId).observeList("users/$userId/payment_reminders", PaymentReminderLog::class.java)

    suspend fun recordPaymentReminder(
        userId: String,
        log: PaymentReminderLog,
        actorEmail: String,
        actorRole: String,
    ): String {
        val ref = remindersCol(userId).document()
        try {
            ref.set(
                mapOf(
                    "userId" to userId,
                    "invoiceId" to log.invoiceId,
                    "invoiceNumber" to log.invoiceNumber,
                    "customerId" to log.customerId,
                    "customerName" to log.customerName.trim().ifBlank { "Client" },
                    "channel" to log.channel,
                    "triggerStage" to log.triggerStage,
                    "daysOffset" to log.daysOffset,
                    "recipient" to log.recipient.trim(),
                    "messagePreview" to log.messagePreview.take(980),
                    "status" to log.status,
                    "reminderDate" to log.reminderDate.ifBlank { PakistanTime.todayIso() },
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendActivityLog(
                userId,
                actorEmail,
                actorRole,
                "PAYMENT_REMINDER_${log.channel.uppercase()}",
                "payment_reminder",
                ref.id,
                "Reminder (${log.channel}) ${log.status} for ${log.invoiceNumber} (${log.triggerStage})",
            )
            return ref.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            throw e
        }
    }

    suspend fun deletePaymentReminder(userId: String, reminderId: String) {
        val ref = remindersCol(userId).document(reminderId)
        try {
            ref.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            throw e
        }
    }
}
