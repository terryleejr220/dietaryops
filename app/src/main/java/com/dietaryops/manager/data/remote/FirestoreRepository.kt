package com.dietaryops.manager.data.remote

import com.dietaryops.manager.data.model.CatalogItem
import com.dietaryops.manager.data.model.CompanyProfile
import com.dietaryops.manager.data.model.ScanRecord
import com.dietaryops.manager.data.model.StaffRole
import com.dietaryops.manager.data.model.StaffUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val lazyFirestore: Lazy<FirebaseFirestore?> = lazy {
        try {
            val instance = FirebaseFirestore.getInstance()
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder().build()
                )
                .build()
            instance.firestoreSettings = settings
            instance
        } catch (_: Exception) {
            null
        }
    },
    private val companyCodeProvider: () -> String = { "" }
) {
    val firestore: FirebaseFirestore?
        get() = lazyFirestore.value

    private fun resolveCompanyCode(companyCode: String? = null): String {
        val raw = if (!companyCode.isNullOrBlank()) companyCode else companyCodeProvider()
        return raw.trim().uppercase()
    }

    fun getCompanyDocument(companyCode: String): com.google.firebase.firestore.DocumentReference? {
        val cleanCode = companyCode.trim().uppercase()
        if (cleanCode.isBlank()) return null
        return firestore?.collection("companies")?.document(cleanCode)
    }

    private fun getCatalogCollection(companyCode: String? = null) =
        resolveCompanyCode(companyCode)
            .takeIf { it.isNotBlank() }
            ?.let { getCompanyDocument(it)?.collection("catalog") }

    private fun getScanLogsCollection(companyCode: String? = null) =
        resolveCompanyCode(companyCode)
            .takeIf { it.isNotBlank() }
            ?.let { getCompanyDocument(it)?.collection("scan_logs") }

    private fun requireCatalogCollection(companyCode: String? = null): Result<com.google.firebase.firestore.CollectionReference> {
        if (firestore == null) {
            return Result.failure(Exception("Firestore instance unavailable"))
        }
        val col = getCatalogCollection(companyCode)
            ?: return Result.failure(Exception("Facility companyCode is required for Firestore catalog access"))
        return Result.success(col)
    }

    private fun requireScanLogsCollection(companyCode: String? = null): Result<com.google.firebase.firestore.CollectionReference> {
        if (firestore == null) {
            return Result.failure(Exception("Firestore instance unavailable"))
        }
        val col = getScanLogsCollection(companyCode)
            ?: return Result.failure(Exception("Facility companyCode is required for Firestore scan log access"))
        return Result.success(col)
    }

    suspend fun saveCatalogItem(item: CatalogItem, companyCode: String? = null): Result<Unit> {
        val col = requireCatalogCollection(companyCode).getOrElse { return Result.failure(it) }
        return try {
            val docId = item.syscoUpc.ifBlank { item.name }
            val data = mapOf(
                "syscoUpc" to item.syscoUpc,
                "name" to item.name,
                "category" to item.category,
                "defaultShelfLifeDays" to item.defaultShelfLifeDays,
                "unit" to item.unit,
                "lastOnHandAmount" to item.lastOnHandAmount,
                "syscoItemNumber" to item.syscoItemNumber,
                "piazzaItemNumber" to item.piazzaItemNumber,
                "vendorItemNumber" to item.vendorItemNumber,
                "vendorSku" to item.vendorSku,
                "alternateBarcodes" to item.alternateBarcodes
            )
            col.document(docId).set(data, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addScanRecord(record: ScanRecord, companyCode: String? = null): Result<Unit> {
        val col = requireScanLogsCollection(companyCode).getOrElse { return Result.failure(it) }
        return try {
            val docId = record.id
            val data = mapOf(
                "id" to record.id,
                "syscoUpc" to record.syscoUpc,
                "itemName" to record.itemName,
                "deliveryDate" to record.deliveryDate,
                "useByDate" to record.useByDate,
                "category" to record.category,
                "shelfLifeDays" to record.shelfLifeDays,
                "unit" to record.unit,
                "onHandAmount" to record.onHandAmount,
                "scanTimestamp" to record.scanTimestamp,
                "printed" to record.printed,
                "syncedToSheets" to record.syncedToSheets,
                "isAudit" to record.isAudit
            )
            col.document(docId).set(data, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateScanRecordOnHandAmount(
        recordId: String,
        onHandAmount: Double,
        companyCode: String? = null
    ): Result<Unit> {
        val col = requireScanLogsCollection(companyCode).getOrElse { return Result.failure(it) }
        return try {
            col.document(recordId).update("onHandAmount", onHandAmount).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markRecordPrinted(recordId: String, companyCode: String? = null): Result<Unit> {
        val col = requireScanLogsCollection(companyCode).getOrElse { return Result.failure(it) }
        return try {
            col.document(recordId).update("printed", true).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteScanRecord(recordId: String, companyCode: String? = null): Result<Unit> {
        val col = requireScanLogsCollection(companyCode).getOrElse { return Result.failure(it) }
        return try {
            col.document(recordId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogItem(upc: String, companyCode: String? = null): Result<Unit> {
        val col = requireCatalogCollection(companyCode).getOrElse { return Result.failure(it) }
        return try {
            col.document(upc).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchCatalog(companyCode: String? = null): Result<List<CatalogItem>> {
        val col = requireCatalogCollection(companyCode).getOrElse { return Result.failure(it) }
        return try {
            val snapshot = col.get().await()
            val items = snapshot.documents.mapNotNull { doc ->
                val upc = doc.getString("syscoUpc") ?: doc.id
                val name = doc.getString("name") ?: return@mapNotNull null
                CatalogItem(
                    syscoUpc = upc,
                    name = name,
                    category = doc.getString("category") ?: "General",
                    defaultShelfLifeDays = (doc.getLong("defaultShelfLifeDays") ?: 7L).toInt(),
                    unit = doc.getString("unit") ?: "EA",
                    lastOnHandAmount = doc.getDouble("lastOnHandAmount") ?: 1.0,
                    syscoItemNumber = doc.getString("syscoItemNumber") ?: "",
                    piazzaItemNumber = doc.getString("piazzaItemNumber") ?: "",
                    vendorItemNumber = doc.getString("vendorItemNumber") ?: "",
                    vendorSku = doc.getString("vendorSku") ?: "",
                    alternateBarcodes = doc.getString("alternateBarcodes") ?: ""
                )
            }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchScanRecords(companyCode: String? = null): Result<List<ScanRecord>> {
        val col = requireScanLogsCollection(companyCode).getOrElse { return Result.failure(it) }
        return try {
            val snapshot = col.get().await()
            val records = snapshot.documents.mapNotNull { doc ->
                val id = doc.getString("id") ?: doc.id
                val upc = doc.getString("syscoUpc") ?: ""
                val name = doc.getString("itemName") ?: ""
                val deliveryDate = doc.getString("deliveryDate") ?: ""
                val useByDate = doc.getString("useByDate") ?: ""
                ScanRecord(
                    id = id,
                    syscoUpc = upc,
                    itemName = name,
                    deliveryDate = deliveryDate,
                    useByDate = useByDate,
                    category = doc.getString("category") ?: "General",
                    shelfLifeDays = (doc.getLong("shelfLifeDays") ?: 7L).toInt(),
                    unit = doc.getString("unit") ?: "EA",
                    onHandAmount = doc.getDouble("onHandAmount") ?: 1.0,
                    scanTimestamp = doc.getLong("scanTimestamp") ?: System.currentTimeMillis(),
                    printed = doc.getBoolean("printed") ?: false,
                    syncedToSheets = doc.getBoolean("syncedToSheets") ?: false,
                    isAudit = doc.getBoolean("isAudit") ?: false
                )
            }
            Result.success(records)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchCompanyProfile(companyCode: String): Result<CompanyProfile?> {
        val fs = firestore ?: return Result.failure(Exception("Firestore unavailable"))
        val cleanCode = companyCode.trim().uppercase()
        if (cleanCode.isBlank()) {
            return Result.failure(Exception("Facility companyCode is required"))
        }
        return try {
            val doc =
                fs.collection("companies").document(cleanCode).get().await()
            if (!doc.exists()) {
                return Result.success(null)
            }
            val profile = CompanyProfile(
                companyId = doc.getString("companyId") ?: doc.id,
                name = doc.getString("name") ?: "Company $cleanCode",
                code = doc.getString("code") ?: cleanCode,
                spreadsheetId = doc.getString("spreadsheetId") ?: "",
                webAppUrl = doc.getString("webAppUrl") ?: "",
                departments = (doc.get("departments") as? List<*>)?.mapNotNull { it?.toString() }
                    ?: listOf("Dietary"),
                departmentTabs = (doc.get("departmentTabs") as? Map<*, *>)?.entries?.associate {
                    it.key.toString() to it.value.toString()
                } ?: mapOf("Dietary" to "Delivery Scan Log"),
                active = doc.getBoolean("active") ?: true
            )
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchStaffUser(companyCode: String, employeeId: String): Result<StaffUser?> {
        val fs = firestore ?: return Result.failure(Exception("Firestore unavailable"))
        val cleanCode = companyCode.trim().uppercase()
        val cleanEmpId = employeeId.trim().uppercase()
        if (cleanCode.isBlank()) {
            return Result.failure(Exception("Facility companyCode is required"))
        }
        if (cleanEmpId.isBlank()) {
            return Result.failure(Exception("Employee ID is required"))
        }
        return try {
            val doc = fs.collection("companies")
                .document(cleanCode)
                .collection("users")
                .document(cleanEmpId)
                .get()
                .await()

            if (!doc.exists()) {
                return Result.success(null)
            }

            val user = StaffUser(
                employeeId = doc.getString("employeeId") ?: doc.id,
                displayName = doc.getString("displayName") ?: "Staff $cleanEmpId",
                companyCode = cleanCode,
                department = doc.getString("department") ?: "Dietary",
                role = StaffRole.fromString(doc.getString("role")),
                pin = doc.getString("pin") ?: "",
                badgeToken = doc.getString("badgeToken") ?: "",
                active = doc.getBoolean("active") ?: true
            )
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyBadgeLogin(
        companyCode: String,
        employeeId: String,
        badgeToken: String
    ): Result<StaffUser> {
        val userResult = fetchStaffUser(companyCode, employeeId)
        val user = userResult.getOrElse { return Result.failure(it) }
            ?: return Result.failure(Exception("Employee ID '$employeeId' not found for facility '$companyCode'"))

        if (!user.active) {
            return Result.failure(Exception("Employee profile is currently inactive"))
        }

        // Never allow a blank badgeToken to bypass verification when a server token is set
        if (user.badgeToken.isNotBlank() &&
            (badgeToken.isBlank() || user.badgeToken != badgeToken.trim())
        ) {
            return Result.failure(Exception("Invalid or revoked badge token"))
        }

        return Result.success(user)
    }

    suspend fun verifyPinLogin(
        companyCode: String,
        employeeId: String,
        pin: String
    ): Result<StaffUser> {
        val userResult = fetchStaffUser(companyCode, employeeId)
        val user = userResult.getOrElse { return Result.failure(it) }
            ?: return Result.failure(Exception("Employee ID '$employeeId' not found for facility '$companyCode'"))

        if (!user.active) {
            return Result.failure(Exception("Employee profile is currently inactive"))
        }

        // Fail closed when no server PIN is configured
        if (user.pin.isBlank()) {
            return Result.failure(Exception("PIN login is not configured for this employee"))
        }

        if (user.pin != pin.trim()) {
            return Result.failure(Exception("Incorrect PIN"))
        }

        return Result.success(user)
    }
}
