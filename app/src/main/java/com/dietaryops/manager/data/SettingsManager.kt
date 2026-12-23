package com.dietaryops.manager.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.widget.Toast
import androidx.core.content.edit
import java.net.URI

/**
 * Facility configuration for DietaryOps.
 *
 * Universal phase 1: a fresh install is UNCONFIGURED. Every facility value
 * (company, sheet, script and dashboard URLs, staff identity) defaults to
 * blank, so a new facility can never silently read or write another
 * facility's sheet. Century Villa values live only in the CVILLA_* preset
 * constants and are applied solely through the explicit opt-in
 * [loadCenturyVillaPreset] or the one-time [migrateLegacyInstall] upgrade
 * path for devices that were already running the app.
 */
class SettingsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    init {
        migrateLegacyInstall()
    }

    var webAppUrl: String
        get() = prefs.getString(KEY_WEB_APP_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_WEB_APP_URL, value.trim()).apply()

    var sheetId: String
        get() = prefs.getString(KEY_SHEET_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SHEET_ID, value.trim()).apply()

    var publishedWebUrl: String
        get() = prefs.getString(KEY_PUBLISHED_WEB_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PUBLISHED_WEB_URL, value.trim()).apply()

    var liveDashboardUrl: String
        get() = prefs.getString(KEY_LIVE_DASHBOARD_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LIVE_DASHBOARD_URL, value.trim()).apply()

    var kitchenDashboardUrl: String
        get() = prefs.getString(KEY_KITCHEN_DASHBOARD_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_KITCHEN_DASHBOARD_URL, value.trim()).apply()

    /**
     * True only after a facility has been set up (setup QR, manual entry,
     * opt-in preset, or legacy migration) AND the sheet/script pair needed
     * for sync is present. The getter re-checks the pair so clearing either
     * value in Settings immediately returns the device to unconfigured,
     * local-only behavior.
     */
    var isFacilityConfigured: Boolean
        get() = prefs.getBoolean(KEY_FACILITY_CONFIGURED, false) &&
                sheetId.isNotBlank() && webAppUrl.isNotBlank()
        set(value) = prefs.edit().putBoolean(KEY_FACILITY_CONFIGURED, value).apply()

    var autoPrint: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PRINT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_PRINT, value).apply()

    fun isEvsDepartment(): Boolean {
        return department.equals("Environmental Services", ignoreCase = true) ||
                department.equals("EVS", ignoreCase = true)
    }

    val defaultTabForCurrentDepartment: String
        get() = if (isEvsDepartment()) "EVS Scan Log" else "Delivery Scan Log"

    val categories: List<String>
        get() = if (isEvsDepartment()) EVS_CATEGORIES else DEFAULT_CATEGORIES

    var preferredPrinterAddress: String?
        get() = prefs.getString(KEY_PREFERRED_PRINTER_ADDRESS, null)
        set(value) = prefs.edit().putString(KEY_PREFERRED_PRINTER_ADDRESS, value).apply()

    var isAuditMode: Boolean
        get() = prefs.getBoolean(KEY_AUDIT_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUDIT_MODE, value).apply()

    var defaultLabelQuantity: Int
        get() = prefs.getInt(KEY_DEFAULT_LABEL_QUANTITY, 1)
        set(value) = prefs.edit().putInt(KEY_DEFAULT_LABEL_QUANTITY, value.coerceAtLeast(1)).apply()

    // Operational shift staff profile. Blank on a fresh install: each
    // facility enters its own operator (profile dialog or badge login).
    var staffName: String
        get() = prefs.getString(KEY_STAFF_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STAFF_NAME, value.trim()).apply()

    var staffInitials: String
        get() = prefs.getString(KEY_STAFF_INITIALS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STAFF_INITIALS, value.trim()).apply()

    var employeeId: String
        get() = prefs.getString(KEY_EMPLOYEE_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_EMPLOYEE_ID, value.trim().uppercase()).apply()

    var staffRole: String
        get() = prefs.getString(KEY_STAFF_ROLE, "RECEIVER") ?: "RECEIVER"
        set(value) = prefs.edit().putString(KEY_STAFF_ROLE, value.trim().uppercase()).apply()

    // Facility identity & sheet routing. Blank until setup.
    var companyCode: String
        get() = prefs.getString(KEY_COMPANY_CODE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_COMPANY_CODE, value.trim().uppercase()).apply()

    var companyName: String
        get() = prefs.getString(KEY_COMPANY_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_COMPANY_NAME, value.trim()).apply()

    var department: String
        get() = prefs.getString(KEY_DEPARTMENT, "Dietary") ?: "Dietary"
        set(value) {
            val clean = value.trim()
            val tab =
                if (clean.equals("Environmental Services", ignoreCase = true) || clean.equals(
                        "EVS",
                        ignoreCase = true
                    )
                ) {
                    "EVS Scan Log"
                } else {
                    "Delivery Scan Log"
                }
            // Automatically switch sheet tab when department toggles to maintain total isolation
            prefs.edit {
                putString(KEY_DEPARTMENT, clean)
                putString(KEY_DEPARTMENT_SHEET_TAB, tab)
            }
        }

    var departmentSheetTab: String
        get() = prefs.getString(KEY_DEPARTMENT_SHEET_TAB, "")
            ?.ifBlank { defaultTabForCurrentDepartment } ?: defaultTabForCurrentDepartment
        set(value) = prefs.edit().putString(KEY_DEPARTMENT_SHEET_TAB, value.trim()).apply()

    var currentStaffUser: com.dietaryops.manager.data.model.StaffUser
        get() = com.dietaryops.manager.data.model.StaffUser(
            employeeId = employeeId,
            displayName = staffName,
            companyCode = companyCode,
            department = department,
            role = com.dietaryops.manager.data.model.StaffRole.fromString(staffRole)
        )
        set(value) {
            val cleanDept = value.department.trim()
            val tab =
                if (cleanDept.equals("Environmental Services", ignoreCase = true) ||
                    cleanDept.equals("EVS", ignoreCase = true)
                ) {
                    "EVS Scan Log"
                } else {
                    "Delivery Scan Log"
                }
            prefs.edit {
                putString(KEY_EMPLOYEE_ID, value.employeeId.trim().uppercase())
                putString(KEY_STAFF_NAME, value.displayName.trim())
                putString(KEY_STAFF_INITIALS, value.initials.trim())
                putString(KEY_COMPANY_CODE, value.companyCode.trim().uppercase())
                putString(KEY_DEPARTMENT, cleanDept)
                putString(KEY_DEPARTMENT_SHEET_TAB, tab)
                putString(KEY_STAFF_ROLE, value.role.name.trim().uppercase())
            }
        }

    /**
     * One-time upgrade path. Devices that ran the app before universal
     * phase 1 may never have saved the sheet/script values, because the old
     * getters supplied Century Villa defaults. Blanking those defaults
     * without migration would break a live install on update, so:
     *
     * - Truly empty prefs = fresh install. Stay unconfigured and record the
     *   migration as done, so later pref writes (printer, auto-print) can
     *   never be mistaken for a legacy install.
     * - Non-empty prefs with no custom facility values = legacy Century
     *   Villa install. Persist the Century Villa values explicitly, seed
     *   the legacy operator identity if none was saved, mark configured.
     * - Non-empty prefs with custom facility values = a facility that was
     *   already configured by hand. Keep every saved value untouched and
     *   mark configured only if the sheet/script pair is complete.
     */
    fun migrateLegacyInstall() {
        if (prefs.getBoolean(KEY_LEGACY_MIGRATION_DONE, false)) return

        val action = legacyMigrationAction(
            hasAnyPrefs = !prefs.all.isNullOrEmpty(),
            migrationDone = false,
            hasCustomFacilityValues = hasCustomFacilityValues()
        )
        when (action) {
            LegacyMigrationAction.FRESH_INSTALL -> {
                prefs.edit()
                    .putBoolean(KEY_FACILITY_CONFIGURED, false)
                    .putBoolean(KEY_LEGACY_MIGRATION_DONE, true)
                    .apply()
            }

            LegacyMigrationAction.SEED_CENTURY_VILLA -> {
                prefs.edit {
                    if (companyCode.isBlank()) putString(KEY_COMPANY_CODE, CVILLA_COMPANY_CODE)
                    if (companyName.isBlank()) putString(KEY_COMPANY_NAME, CVILLA_COMPANY_NAME)
                    if (sheetId.isBlank()) putString(KEY_SHEET_ID, CVILLA_SHEET_ID)
                    if (webAppUrl.isBlank()) putString(KEY_WEB_APP_URL, CVILLA_WEB_APP_URL)
                    if (publishedWebUrl.isBlank()) {
                        putString(KEY_PUBLISHED_WEB_URL, CVILLA_PUBLISHED_WEB_URL)
                    }
                    if (liveDashboardUrl.isBlank()) {
                        putString(KEY_LIVE_DASHBOARD_URL, CVILLA_LIVE_DASHBOARD_URL)
                    }
                    if (kitchenDashboardUrl.isBlank()) {
                        putString(KEY_KITCHEN_DASHBOARD_URL, CVILLA_KITCHEN_DASHBOARD_URL)
                    }
                    if (staffName.isBlank()) putString(KEY_STAFF_NAME, LEGACY_STAFF_NAME)
                    if (staffInitials.isBlank()) {
                        putString(KEY_STAFF_INITIALS, LEGACY_STAFF_INITIALS)
                    }
                    if (employeeId.isBlank()) putString(KEY_EMPLOYEE_ID, LEGACY_EMPLOYEE_ID)
                    putString(KEY_DEPARTMENT_SHEET_TAB, defaultTabForCurrentDepartment)
                    putBoolean(KEY_FACILITY_CONFIGURED, true)
                    putBoolean(KEY_LEGACY_MIGRATION_DONE, true)
                }
            }

            LegacyMigrationAction.KEEP_CUSTOM_FACILITY -> {
                prefs.edit()
                    .putBoolean(
                        KEY_FACILITY_CONFIGURED,
                        sheetId.isNotBlank() && webAppUrl.isNotBlank()
                    )
                    .putBoolean(KEY_LEGACY_MIGRATION_DONE, true)
                    .apply()
            }
        }
    }

    /** True when saved facility values point somewhere other than Century Villa. */
    private fun hasCustomFacilityValues(): Boolean {
        return (companyCode.isNotBlank() &&
                !companyCode.equals(CVILLA_COMPANY_CODE, ignoreCase = true)) ||
                (sheetId.isNotBlank() && sheetId != CVILLA_SHEET_ID) ||
                (webAppUrl.isNotBlank() && webAppUrl != CVILLA_WEB_APP_URL)
    }

    /**
     * Explicit opt-in for the existing Century Villa facility only. Sets
     * every facility URL, including both dashboards. New facilities must
     * use the setup QR or manual entry instead.
     */
    fun loadCenturyVillaPreset() {
        prefs.edit {
            putString(KEY_COMPANY_CODE, CVILLA_COMPANY_CODE)
            putString(KEY_COMPANY_NAME, CVILLA_COMPANY_NAME)
            putString(KEY_SHEET_ID, CVILLA_SHEET_ID)
            putString(KEY_WEB_APP_URL, CVILLA_WEB_APP_URL)
            putString(KEY_PUBLISHED_WEB_URL, CVILLA_PUBLISHED_WEB_URL)
            putString(KEY_LIVE_DASHBOARD_URL, CVILLA_LIVE_DASHBOARD_URL)
            putString(KEY_KITCHEN_DASHBOARD_URL, CVILLA_KITCHEN_DASHBOARD_URL)
            putString(KEY_DEPARTMENT_SHEET_TAB, defaultTabForCurrentDepartment)
            putBoolean(KEY_FACILITY_CONFIGURED, true)
        }
    }

    /**
     * Disconnect this device from its facility. Clears company identity and
     * every sheet/script/dashboard URL so scans stay local and unsynced
     * until a facility is set up again. Staff profile and department are
     * kept; they belong to the operator, not the facility routing.
     */
    fun clearFacilityConfig() {
        prefs.edit {
            putString(KEY_COMPANY_CODE, "")
            putString(KEY_COMPANY_NAME, "")
            putString(KEY_SHEET_ID, "")
            putString(KEY_WEB_APP_URL, "")
            putString(KEY_PUBLISHED_WEB_URL, "")
            putString(KEY_LIVE_DASHBOARD_URL, "")
            putString(KEY_KITCHEN_DASHBOARD_URL, "")
            putBoolean(KEY_FACILITY_CONFIGURED, false)
        }
    }

    /**
     * Manual facility setup. All four identity/routing values are required;
     * dashboard URLs are optional and default to blank so a previous
     * facility's dashboards can never leak into the new setup.
     */
    fun configureFacility(
        code: String,
        name: String,
        sheetIdValue: String,
        webAppUrlValue: String,
        publishedWebUrlValue: String = "",
        liveDashboardUrlValue: String = "",
        kitchenDashboardUrlValue: String = ""
    ): Boolean {
        val cleanCode = code.trim().uppercase()
        val cleanName = name.trim()
        val cleanSheetId = sheetIdValue.trim()
        val cleanWebAppUrl = webAppUrlValue.trim()
        if (cleanCode.isBlank() || cleanName.isBlank() ||
            cleanSheetId.isBlank() || !isValidHttpsUrl(cleanWebAppUrl)
        ) {
            return false
        }
        prefs.edit {
            putString(KEY_COMPANY_CODE, cleanCode)
            putString(KEY_COMPANY_NAME, cleanName)
            putString(KEY_SHEET_ID, cleanSheetId)
            putString(KEY_WEB_APP_URL, cleanWebAppUrl)
            putString(KEY_PUBLISHED_WEB_URL, publishedWebUrlValue.trim())
            putString(KEY_LIVE_DASHBOARD_URL, liveDashboardUrlValue.trim())
            putString(KEY_KITCHEN_DASHBOARD_URL, kitchenDashboardUrlValue.trim())
            putString(KEY_DEPARTMENT_SHEET_TAB, defaultTabForCurrentDepartment)
            putBoolean(KEY_FACILITY_CONFIGURED, true)
        }
        return true
    }

    fun applyFacilitySetupQr(rawQrPayload: String): Boolean {
        val setup = parseFacilitySetupQr(rawQrPayload) ?: return false
        return configureFacility(
            code = setup.companyCode,
            name = setup.companyName,
            sheetIdValue = setup.sheetId,
            webAppUrlValue = setup.webAppUrl
        )
    }

    fun openUrl(context: Context, url: String) {
        try {
            val cleanUrl = url.ifBlank {
                if (sheetId.isBlank()) {
                    Toast.makeText(
                        context,
                        "No facility sheet configured yet. Finish facility setup first.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return
                }
                "https://docs.google.com/spreadsheets/d/$sheetId"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open link: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    /** Parsed DOPS-SETUP QR payload. Pure data so parsing is unit-testable. */
    data class FacilitySetup(
        val companyCode: String,
        val companyName: String,
        val sheetId: String,
        val webAppUrl: String
    )

    enum class LegacyMigrationAction {
        FRESH_INSTALL,
        SEED_CENTURY_VILLA,
        KEEP_CUSTOM_FACILITY
    }

    companion object {
        private const val KEY_COMPANY_CODE = "company_code"
        private const val KEY_COMPANY_NAME = "company_name"
        private const val KEY_DEPARTMENT = "department"
        private const val KEY_EMPLOYEE_ID = "employee_id"
        private const val KEY_STAFF_ROLE = "staff_role"
        private const val KEY_DEPARTMENT_SHEET_TAB = "department_sheet_tab"
        private const val KEY_WEB_APP_URL = "web_app_url"
        private const val KEY_SHEET_ID = "sheet_id"
        private const val KEY_PUBLISHED_WEB_URL = "published_web_url"
        private const val KEY_AUTO_PRINT = "auto_print"
        private const val KEY_PREFERRED_PRINTER_ADDRESS = "preferred_printer_address"
        private const val KEY_AUDIT_MODE = "is_audit_mode"
        private const val KEY_DEFAULT_LABEL_QUANTITY = "default_label_quantity"
        private const val KEY_STAFF_NAME = "staff_name"
        private const val KEY_STAFF_INITIALS = "staff_initials"
        private const val KEY_LIVE_DASHBOARD_URL = "live_dashboard_url"
        private const val KEY_KITCHEN_DASHBOARD_URL = "kitchen_dashboard_url"
        private const val KEY_FACILITY_CONFIGURED = "facility_configured"
        private const val KEY_LEGACY_MIGRATION_DONE = "legacy_migration_done"

        // Generic defaults are blank by design: unconfigured until setup.
        const val DEFAULT_COMPANY_CODE = ""
        const val DEFAULT_COMPANY_NAME = ""
        const val DEFAULT_WEB_APP_URL = ""
        const val DEFAULT_SHEET_ID = ""
        const val DEFAULT_PUBLISHED_WEB_URL = ""
        const val DEFAULT_LIVE_DASHBOARD_URL = ""
        const val DEFAULT_KITCHEN_DASHBOARD_URL = ""

        // Existing Century Villa facility preset (explicit opt-in only).
        // Before any public sale these constants should leave the shipped
        // app entirely and Century Villa should onboard by setup QR.
        const val CVILLA_COMPANY_CODE = "CVILLA"
        const val CVILLA_COMPANY_NAME = "Century Villa Healthcare"
        const val CVILLA_SHEET_ID = "16dLMDsfBFH_qAcLk_ex9WVxW86LE5Uggsczn5arTgBY"
        const val CVILLA_WEB_APP_URL =
            "https://script.google.com/macros/s/AKfycbzNylRogZt0FpU-pMrapoCk8V7c9gtNb195Bl1a1gEFQpbCoQ2hC64I2IWseLwAoikDuA/exec"
        const val CVILLA_PUBLISHED_WEB_URL =
            "https://docs.google.com/spreadsheets/d/e/2PACX-1vShGiN4lxHStYAK_WegMQz_h4vyr602p0cSPY541GxaHbvMMbLyDx70G2sNlhK3_Ab9cjGB9LGoKJh_/pubhtml?gid=1819479005"
        const val CVILLA_LIVE_DASHBOARD_URL =
            "https://docs.google.com/spreadsheets/d/e/2PACX-1vShGiN4lxHStYAK_WegMQz_h4vyr602p0cSPY541GxaHbvMMbLyDx70G2sNlhK3_Ab9cjGB9LGoKJh_/pubhtml?gid=999999"
        const val CVILLA_KITCHEN_DASHBOARD_URL =
            "https://docs.google.com/spreadsheets/d/e/2PACX-1vShGiN4lxHStYAK_WegMQz_h4vyr602p0cSPY541GxaHbvMMbLyDx70G2sNlhK3_Ab9cjGB9LGoKJh_/pubhtml?gid=777002"

        // Legacy operator identity, seeded only by migrateLegacyInstall()
        // for devices that already ran the app. Never a fresh-install default.
        const val LEGACY_STAFF_NAME = "Terry Little Jr."
        const val LEGACY_STAFF_INITIALS = "TL"
        const val LEGACY_EMPLOYEE_ID = "TL01"

        const val ADMIN_EMPLOYEE_ID = "AD99"
        const val ADMIN_NAME = "System Administrator"

        /**
         * Pure migration decision, unit-tested without Android prefs.
         * [migrationDone] is handled by the caller; it is accepted here so
         * the full decision table lives in one place.
         */
        fun legacyMigrationAction(
            hasAnyPrefs: Boolean,
            migrationDone: Boolean,
            hasCustomFacilityValues: Boolean
        ): LegacyMigrationAction {
            return when {
                migrationDone -> LegacyMigrationAction.KEEP_CUSTOM_FACILITY
                !hasAnyPrefs -> LegacyMigrationAction.FRESH_INSTALL
                hasCustomFacilityValues -> LegacyMigrationAction.KEEP_CUSTOM_FACILITY
                else -> LegacyMigrationAction.SEED_CENTURY_VILLA
            }
        }

        /**
         * Returns true only for absolute `https://` URLs with a non-blank host.
         * Uses [URI] so validation also runs in pure JVM unit tests.
         */
        fun isValidHttpsUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return false
            return try {
                val uri = URI(trimmed)
                uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Parse `DOPS-SETUP:<CODE>:<NAME>:<SHEET_ID>:<WEB_APP_URL>`.
         * The URL itself contains colons, so everything after the sheet ID
         * is rejoined. Returns null for anything malformed or incomplete.
         */
        fun parseFacilitySetupQr(rawQrPayload: String): FacilitySetup? {
            val trimmed = rawQrPayload.trim()
            if (!trimmed.startsWith("DOPS-SETUP:", ignoreCase = true)) return null
            val parts = trimmed.substring("DOPS-SETUP:".length).split(":")
            if (parts.size < 4) return null
            val setup = FacilitySetup(
                companyCode = parts[0].trim().uppercase(),
                companyName = parts[1].trim(),
                sheetId = parts[2].trim(),
                webAppUrl = parts.subList(3, parts.size).joinToString(":").trim()
            )
            return if (setup.companyCode.isBlank() || setup.companyName.isBlank() ||
                setup.sheetId.isBlank() || !isValidHttpsUrl(setup.webAppUrl)
            ) {
                null
            } else {
                setup
            }
        }

        // Standard Operational Default Shelf Life Guidelines
        const val SHELF_LIFE_DAIRY_FRESH =
            7                 // Cooler / TCS / Fresh (dairy, sliced meats, fresh produce)
        const val SHELF_LIFE_PROTEINS_FROZEN =
            14            // Freezer / Frozen raw or prepared proteins
        const val SHELF_LIFE_COMMERCIAL_SHELF_STABLE =
            365   // Commercial Shelf-Stable / Unopened (canned goods, dry storage, condiments, misc dry, supplement, general)

        val DEFAULT_CATEGORIES = listOf(
            "Canned Goods",
            "Dry Storage",
            "Condiments & Sauces",
            "Misc Dry & Cereal",
            "Dairy & Fresh",
            "Proteins & Frozen",
            "Supplement",
            "General"
        )

        val EVS_CATEGORIES = listOf(
            "Gloves & PPE",
            "Incontinence (Depends)",
            "Chemicals & Cleaners",
            "Paper Goods",
            "Liners & Trash Bags",
            "Equipment",
            "General"
        )
    }
}
