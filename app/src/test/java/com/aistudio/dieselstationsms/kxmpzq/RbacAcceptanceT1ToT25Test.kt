package com.aistudio.dieselstationsms.kxmpzq

import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/**
 * RBAC 3.1 acceptance coverage added without changing production behavior.
 *
 * Existing coverage is intentionally reused:
 * T-1/T-25: DatabaseHelperRbacV87MigrationTest.v87CreatesTwelvePermissionsFourScreensAndIdempotentBindingsWithoutRoleGrants
 * T-3/T-4/T-20/T-21/T-23: DatabaseHelperRbacStationScopeTest.userGroupAndDelegatedGrantsRespectStationScopeAndLegacyNullRemainsGlobal
 * T-19: MainActivityContractsPermissionTest.t_c_5...t_c_16 (real bridge operations, denial and audit)
 *
 * T-15 deviation (documented, not implemented):
 * delegated_permissions has 0 flag columns; T-15 deferred per RBAC 3.1 doc line 190; deviation documented.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RbacAcceptanceT1ToT25Test {
    private lateinit var context: Context
    private lateinit var helper: DatabaseHelper
    private lateinit var activity: MainActivity
    private lateinit var bridge: MainActivity.WebAppInterface
    private var stationId = 1L
    private var actorId = 0L
    private var viewerId = 0L
    private var cashierRoleId = 0L
    private lateinit var prefsName: String
    private lateinit var token: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        DatabaseHelper.closeInstance()
        context.deleteDatabase(DatabaseHelper.DATABASE_NAME)
        helper = DatabaseHelper.getInstance(context)
        val db = helper.writableDatabase
        cashierRoleId = roleId("CASHIER")
        val superAdminRoleId = roleId("SUPER_ADMIN")
        actorId = insertUser(superAdminRoleId, "rbac-accept-admin")
        viewerId = insertUser(cashierRoleId, "rbac-accept-viewer")
        token = "rbac-accept-session-" + UUID.randomUUID()
        assertTrue(helper.createUserSession(actorId, token, "2099-12-31 23:59:59") > 0L)

        activity = MainActivity()
        ContextWrapper::class.java.getDeclaredField("mBase").apply {
            isAccessible = true
            set(activity, context)
        }
        MainActivity::class.java.getDeclaredField("dbHelper").apply {
            isAccessible = true
            set(activity, helper)
        }
        MainActivity::class.java.getDeclaredField("geminiHelper").apply {
            isAccessible = true
            set(activity, GeminiAIHelper(context))
        }
        prefsName = "rbac_acceptance_" + UUID.randomUUID()
        activity.sharedPrefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        activity.sharedPrefs.edit().clear()
            .putString("auth_token", token)
            .putLong("user_id", actorId)
            .commit()
        bridge = activity.WebAppInterface(context, activity)
        assertEquals(93, db.version)
    }

    @After
    fun tearDown() {
        DatabaseHelper.closeInstance()
        context.deleteDatabase(DatabaseHelper.DATABASE_NAME)
        if (::prefsName.isInitialized) {
            context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test
    fun t02_superAdminHasPrivilegedPermissionAndStillHonorsExplicitDeny() {
        val code = activePermissionCode()
        assertTrue("SUPER_ADMIN privileged permission baseline", helper.hasPermission(actorId, code, stationId))
        val permissionId = permissionId(code)
        helper.writableDatabase.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", actorId)
            put("permission_id", permissionId)
            put("station_id", stationId)
            put("is_granted", 0)
        })
        assertFalse("Explicit DENY must override SUPER_ADMIN bypass", helper.hasPermission(actorId, code, stationId))
    }

    @Test
    fun t05_t22_delegationExpiresAtBoundary() {
        // Pick a permission not already granted to CASHIER; otherwise an independent
        // role grant would keep hasPermission=true after the delegated grant expires.
        val code = permissionNotGrantedToRole(cashierRoleId)
        val permissionId = permissionId(code)
        val delegateId = insertUser(cashierRoleId, "rbac-expiry-delegate")
        val db = helper.writableDatabase
        val grantId = db.insertOrThrow("delegated_permissions", null, ContentValues().apply {
            put("uuid", UUID.randomUUID().toString())
            put("delegator_id", actorId)
            put("delegate_id", delegateId)
            put("permission_id", permissionId)
            put("station_id", stationId)
            put("expires_at", "2099-12-31 23:59:59")
            put("is_active", 1)
        })
        assertTrue("T-5/T-22: delegation before expires_at", helper.hasPermission(delegateId, code, stationId))
        db.update("delegated_permissions", ContentValues().apply {
            put("expires_at", "2000-01-01 00:00:00")
        }, "id=?", arrayOf(grantId.toString()))
        assertFalse("T-5/T-22: delegation after expires_at", helper.hasPermission(delegateId, code, stationId))
    }

    @Test
    fun t06_t08_t13_screenFlagsBridgeRoundTripsPersistedValue() {
        val db = helper.writableDatabase
        val target = db.rawQuery(
            """SELECT s.id FROM screens s
               JOIN screen_permissions sp ON sp.screen_id=s.id AND sp.is_granted=1
               JOIN permissions p ON p.id=sp.permission_id
               WHERE s.is_active=1 AND s.archived=0 AND p.is_active=1 AND p.is_deleted=0
               ORDER BY s.id LIMIT 1""", null
        ).use { c -> assertTrue("Active screen with linked permission required", c.moveToFirst()); c.getLong(0) }
        val flag = JSONObject().apply {
            put("screen_id", target)
            put("is_granted", true)
            put("can_read", true)
            put("can_write", false)
            put("can_update", false)
            put("can_delete", false)
            put("can_search", false)
            put("can_print", false)
            put("can_export", false)
            put("can_import", false)
            put("can_approve", false)
        }
        val payload = JSONObject().put("flags", JSONArray().put(flag)).toString()
        val saved = JSONObject(bridge.saveScreenFlagsBatch("role", cashierRoleId, payload, stationId))
        assertTrue("T-8 save must succeed: $saved", saved.optBoolean("success"))
        val reloaded = JSONObject(bridge.getScreenFlagsMatrix("role", cashierRoleId, stationId))
        assertTrue("T-6 matrix response must be valid JSON success: $reloaded", reloaded.optBoolean("success"))
        val rows = reloaded.optJSONArray("data") ?: JSONArray()
        val persisted = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
            .firstOrNull { it.optLong("screen_id") == target }
        assertTrue("T-13 saved screen row must be returned after reload", persisted != null)
        assertTrue("T-13 actual can_read value must survive reload", persisted!!.optBoolean("can_read"))
        assertFalse("T-13 actual can_write value must survive reload", persisted.optBoolean("can_write"))
    }

    @Test
    fun t07_t09_t17_unauthorizedBridgeCallsAreRejectedWithoutWrites() {
        val db = helper.writableDatabase
        val groupId = db.insertOrThrow("groups_table", null, ContentValues().apply {
            put("uuid", UUID.randomUUID().toString())
            put("group_name", "rbac-accept-unauthorized-" + UUID.randomUUID().toString().take(8))
            put("is_active", 1)
            put("archived", 0)
        })
        val permission = permissionId(activePermissionCode())
        val flags = JSONObject().put("flags", JSONArray().put(JSONObject().apply {
            put("screen_id", firstActiveScreenId())
            put("is_granted", true)
            put("can_read", true)
        })).toString()
        val before = scalar("SELECT COUNT(*) FROM group_permissions WHERE group_id=?", groupId)
        activity.sharedPrefs.edit().putString("auth_token", createSessionFor(viewerId)).putLong("user_id", viewerId).commit()
        val save = JSONObject(bridge.saveScreenFlagsBatch("role", cashierRoleId, flags, stationId))
        assertFalse("T-7/T-17 unauthorized matrix save must fail: $save", save.optBoolean("success"))
        val batch = JSONObject(bridge.grantGroupPermissionsBatch(
            JSONObject().put("group_id", groupId).put("station_id", stationId)
                .put("permission_ids", JSONArray().put(permission)).toString()
        ))
        assertFalse("T-9/T-17 unauthorized group grant must fail: $batch", batch.optBoolean("success"))
        assertEquals("Unauthorized bridge calls must not persist group permissions", before,
            scalar("SELECT COUNT(*) FROM group_permissions WHERE group_id=?", groupId))
    }

    @Test
    fun t18_grantGroupPermissionsBatchPersistsAndVerifiesRows() {
        val db = helper.writableDatabase
        val groupId = db.insertOrThrow("groups_table", null, ContentValues().apply {
            put("uuid", UUID.randomUUID().toString())
            put("group_name", "rbac-accept-batch-" + UUID.randomUUID().toString().take(8))
            put("is_active", 1)
            put("archived", 0)
        })
        val permission = permissionId(activePermissionCode())
        val result = helper.grantGroupPermissionsBatch(JSONObject()
            .put("group_id", groupId)
            .put("station_id", stationId)
            .put("permission_ids", JSONArray().put(permission)))
        assertEquals("T-18 exactly one permission granted", 1, result.optInt("granted_count"))
        assertEquals("T-18 persisted row is verified", 1,
            scalar("SELECT COUNT(*) FROM group_permissions WHERE group_id=? AND permission_id=? AND station_id=? AND is_granted=1",
                groupId, permission, stationId))
    }

    @Test
    fun t24_viewerFilteredScreensBridgeReturnsOnlySelfScopedResponse() {
        val viewerToken = createSessionFor(viewerId)
        activity.sharedPrefs.edit().putString("auth_token", viewerToken).putLong("user_id", viewerId).commit()
        val response = JSONObject(bridge.getUserScreensFiltered(viewerId))
        assertTrue("T-24 Viewer self request returns a valid response: $response", response.optBoolean("success"))
        assertTrue("T-24 filtered screens payload must be an array", response.optJSONArray("data") != null)
        val otherUser = JSONObject(bridge.getUserScreensFiltered(actorId))
        assertFalse("T-24 Viewer cannot request another user's screens", otherUser.optBoolean("success"))
    }


    @Test
    fun t01_unauthorizedGrantUserPermissionBridgeRejectsWithoutWriting() {
        val target = insertUser(cashierRoleId, "rbac-grant-target")
        val permission = permissionId(activePermissionCode())
        val before = scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=?", target, permission)
        activity.sharedPrefs.edit().putString("auth_token", createSessionFor(viewerId)).putLong("user_id", viewerId).commit()

        val response = JSONObject(bridge.grantUserPermission(
            JSONObject().put("user_id", target).put("permission_id", permission)
                .put("is_granted", true).toString()
        ))

        assertFalse("T-1: unauthorized direct grant bridge must reject: $response", response.optBoolean("success"))
        assertEquals("T-1: unauthorized bridge must not write user_permissions", before,
            scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=?", target, permission))
    }

    @Test
    fun t02_t03_superAdminHasEveryActiveActionAndCashierCanReadPos() {
        val actionCodes = listOf("read", "create", "update", "delete", "search", "print", "export", "import", "approve")
        val codes = helper.readableDatabase.rawQuery(
            "SELECT permission_code, action FROM permissions WHERE is_active=1 AND is_deleted=0", null
        ).use { c ->
            val rows = mutableListOf<Pair<String, String>>()
            while (c.moveToNext()) rows += c.getString(0) to c.getString(1)
            rows
        }
        actionCodes.forEach { action ->
            val code = codes.firstOrNull { it.second.equals(action, true) }?.first
            if (code != null) assertTrue("T-2: SUPER_ADMIN must resolve active $action permission $code",
                helper.hasPermission(actorId, code, stationId))
        }
        // Own the complete T-3 fixture: create/activate the permission and grant CASHIER read access.
        val db = helper.writableDatabase
        val posPermissionId = db.rawQuery(
            "SELECT id FROM permissions WHERE lower(permission_code)='pos.can_read' LIMIT 1", null
        ).use { c ->
            if (c.moveToFirst()) {
                c.getLong(0).also { id ->
                    db.update("permissions", ContentValues().apply {
                        put("permission_name", "Read POS")
                        put("permission_name_ar", "قراءة نقاط البيع")
                        put("module", "pos")
                        put("module_name_ar", "نقاط البيع")
                        put("action", "read")
                        put("requires_station", 1)
                        put("is_active", 1)
                        put("is_deleted", 0)
                    }, "id=?", arrayOf(id.toString()))
                }
            } else {
                db.insertOrThrow("permissions", null, ContentValues().apply {
                    put("uuid", "RBAC-ACCEPT-POS-READ-" + UUID.randomUUID())
                    put("permission_code", "pos.can_read")
                    put("permission_name", "Read POS")
                    put("permission_name_ar", "قراءة نقاط البيع")
                    put("module", "pos")
                    put("module_name_ar", "نقاط البيع")
                    put("action", "read")
                    put("requires_station", 1)
                    put("is_active", 1)
                    put("is_deleted", 0)
                })
            }
        }
        db.insertWithOnConflict("role_permissions", null, ContentValues().apply {
            put("uuid", "RBAC-ACCEPT-CASHIER-POS-READ-" + UUID.randomUUID())
            put("role_id", cashierRoleId)
            put("permission_id", posPermissionId)
            put("station_id", stationId)
            put("can_read", 1)
            put("is_deleted", 0)
        }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        assertTrue("T-3 CASHIER fixture must grant pos.can_read", helper.hasPermission(viewerId, "pos.can_read", stationId))
    }

    @Test
    fun t23_everyStationRequiredPermissionRejectsWrongStationAndAcceptsMatchingStation() {
        val db = helper.writableDatabase
        val user = insertUser(cashierRoleId, "rbac-station-all")
        val permissions = mutableListOf<Pair<Long, String>>()
        db.rawQuery(
            "SELECT id, permission_code FROM permissions WHERE requires_station=1 AND is_active=1 AND is_deleted=0 ORDER BY id", null
        ).use { c -> while (c.moveToNext()) permissions += c.getLong(0) to c.getString(1) }
        assertTrue("T-23 requires_station permission catalog must not be empty", permissions.isNotEmpty())
        permissions.forEach { (id, code) ->
            db.insertOrThrow("user_permissions", null, ContentValues().apply {
                put("user_id", user); put("permission_id", id); put("station_id", 2L); put("is_granted", 1)
            })
            assertFalse("T-23 $code must not cross from station 2 to station 1",
                helper.hasPermission(user, code, 1L))
            assertTrue("T-23 $code must authorize its matching station 2",
                helper.hasPermission(user, code, 2L))
        }
    }


    @Test
    fun t33_stationManagerGlobalPermissionUsesPrivilegedPathWithoutGrant() {
        val managerRoleId = roleId("STATION_MANAGER")
        val manager = insertUser(managerRoleId, "rbac-manager-global")
        val code = helper.readableDatabase.rawQuery(
            """SELECT p.permission_code FROM permissions p
               WHERE COALESCE(p.requires_station, 0)=0 AND p.is_active=1 AND p.is_deleted=0
                 AND NOT EXISTS (
                     SELECT 1 FROM role_permissions rp
                     WHERE rp.role_id=? AND rp.permission_id=p.id AND rp.is_deleted=0
                 )
               ORDER BY p.id LIMIT 1""",
            arrayOf(managerRoleId.toString())
        ).use { c ->
            assertTrue("An active global permission without a manager grant is required", c.moveToFirst())
            c.getString(0)
        }
        assertTrue("STATION_MANAGER must resolve global permission $code without a grant",
            helper.hasPermission(manager, code, 0L))
        assertTrue("STATION_MANAGER global permission must remain available with station context",
            helper.hasPermission(manager, code, stationId))
    }

    @Test
    fun t34_stationManagerStationPermissionWithoutGrantIsDenied() {
        val managerRoleId = roleId("STATION_MANAGER")
        val manager = insertUser(managerRoleId, "rbac-manager-no-grant")
        val code = stationScopedPermissionNotGrantedToRole(managerRoleId)
        assertFalse("Station-scoped permission without matching grant must be denied",
            helper.hasPermission(manager, code, stationId))
    }

    @Test
    fun t35_stationManagerNullStationGrantRemainsGlobal() {
        val managerRoleId = roleId("STATION_MANAGER")
        val manager = insertUser(managerRoleId, "rbac-manager-null-grant")
        val code = stationScopedPermissionNotGrantedToRole(managerRoleId)
        val db = helper.writableDatabase
        db.insertOrThrow("role_permissions", null, ContentValues().apply {
            put("uuid", "RBAC-ACCEPT-ROLE-NULL-" + UUID.randomUUID())
            put("role_id", managerRoleId)
            put("permission_id", permissionId(code))
            putNull("station_id")
            val action = db.rawQuery(
                "SELECT action FROM permissions WHERE permission_code=?",
                arrayOf(code)
            ).use { c -> assertTrue(c.moveToFirst()); c.getString(0).lowercase() }
            put(when (action) {
                "read" -> "can_read"; "search" -> "can_search"; "import" -> "can_import"
                "create" -> "can_create"; "update" -> "can_update"; "delete" -> "can_delete"
                "export" -> "can_export"; "print" -> "can_print"; "approve" -> "can_approve"
                else -> throw AssertionError("Unsupported action $action")
            }, 1)
            put("is_deleted", 0)
        })
        assertTrue("Legacy NULL station grant remains global for STATION_MANAGER",
            helper.hasPermission(manager, code, 2L))
    }

    @Test
    fun t26_stationManagerRoleGrantIsRestrictedToItsStation() {
        val managerRoleId = roleId("STATION_MANAGER")
        val manager = insertUser(managerRoleId, "rbac-station-manager-scope")
        val code = stationScopedPermissionNotGrantedToRole(managerRoleId)
        grantRoleRead(managerRoleId, code, stationId)
        assertFalse("STATION_MANAGER must not use a station grant in another station",
            helper.hasPermission(manager, code, 2L))
        assertTrue("STATION_MANAGER must use its matching station grant",
            helper.hasPermission(manager, code, stationId))
    }

    @Test
    fun t27_superAdminIsGlobalWithoutStationContextForStationRequiredPermission() {
        val code = stationScopedPermissionNotGrantedToRole(roleId("SUPER_ADMIN"))
        assertTrue("SUPER_ADMIN remains global when stationId=0", helper.hasPermission(actorId, code, 0L))
    }

    @Test
    fun t28_superAdminIsGlobalAcrossStationsForStationRequiredPermission() {
        val code = stationScopedPermissionNotGrantedToRole(roleId("SUPER_ADMIN"))
        assertTrue("SUPER_ADMIN remains global for any station", helper.hasPermission(actorId, code, 2L))
    }

    @Test
    fun t29_adminIsGlobalWithoutStationContextForStationRequiredPermission() {
        val adminRoleId = roleId("ADMIN")
        val adminId = insertUser(adminRoleId, "rbac-global-admin")
        val code = stationScopedPermissionNotGrantedToRole(adminRoleId)
        assertTrue("ADMIN remains global when stationId=0", helper.hasPermission(adminId, code, 0L))
    }

    @Test
    fun t30_globalDenyOverridesSuperAdminAcrossAllStations() {
        val code = stationScopedPermissionNotGrantedToRole(roleId("SUPER_ADMIN"))
        val permission = permissionId(code)
        helper.writableDatabase.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", actorId)
            put("permission_id", permission)
            putNull("station_id")
            put("is_granted", 0)
        })
        assertFalse("Global DENY must override SUPER_ADMIN for every station", helper.hasPermission(actorId, code, 0L))
        assertFalse("Global DENY must override SUPER_ADMIN in a selected station", helper.hasPermission(actorId, code, 2L))
    }

    @Test
    fun t31_inactiveRoleCannotAuthorizeRolePermission() {
        val code = permissionNotGrantedToRole(cashierRoleId)
        val user = insertUser(cashierRoleId, "rbac-inactive-role")
        grantRoleRead(cashierRoleId, code, stationId)
        helper.writableDatabase.update("roles", ContentValues().apply { put("is_active", 0) },
            "id=?", arrayOf(cashierRoleId.toString()))
        assertFalse("role_permissions from an inactive role must not authorize", helper.hasPermission(user, code, stationId))
    }

    @Test
    fun t32_deletedRoleCannotAuthorizeRolePermission() {
        val code = permissionNotGrantedToRole(cashierRoleId)
        val user = insertUser(cashierRoleId, "rbac-deleted-role")
        grantRoleRead(cashierRoleId, code, stationId)
        helper.writableDatabase.update("roles", ContentValues().apply { put("is_deleted", 1) },
            "id=?", arrayOf(cashierRoleId.toString()))
        assertFalse("role_permissions from a logically deleted role must not authorize", helper.hasPermission(user, code, stationId))
    }

    @Test
    fun t24_filteredScreensContainsOnlyActiveUniqueScreenIds() {
        activity.sharedPrefs.edit().putString("auth_token", createSessionFor(viewerId)).putLong("user_id", viewerId).commit()
        val response = JSONObject(bridge.getUserScreensFiltered(viewerId))
        assertTrue("T-24 filtered response must succeed: $response", response.optBoolean("success"))
        val rows = response.optJSONArray("data") ?: throw AssertionError("T-24 data array missing")
        val ids = (0 until rows.length()).map { index ->
            rows.optJSONObject(index)?.optLong("id", -1L) ?: -1L
        }
        assertTrue("T-24 screen ids must be positive", ids.all { it > 0L })
        assertEquals("T-24 duplicate screen ids are forbidden", ids.size, ids.toSet().size)
        ids.forEach { id ->
            assertEquals("T-24 returned screen $id must be active and not archived", 1,
                scalar("SELECT COUNT(*) FROM screens WHERE id=? AND is_active=1 AND archived=0", id))
        }
    }

    @Test
    fun t_orphanGrantDoesNotAuthorizeInactiveUser() {
        val db = helper.writableDatabase
        val target = insertUser(cashierRoleId, "rbac-orphan")
        val code = permissionNotGrantedToRole(cashierRoleId)
        val permission = permissionId(code)
        db.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", target); put("permission_id", permission); put("station_id", stationId); put("is_granted", 1)
        })
        assertTrue("Orphan fixture grant must initially authorize", helper.hasPermission(target, code, stationId))
        db.update("users", ContentValues().apply { put("status", "inactive") }, "id=?", arrayOf(target.toString()))
        assertFalse("Inactive user grant must not authorize", helper.hasPermission(target, code, stationId))
    }

    private fun roleId(code: String): Long =
        helper.readableDatabase.rawQuery(
            "SELECT id FROM roles WHERE upper(trim(role_code))=? AND is_active=1 AND is_deleted=0 ORDER BY id LIMIT 1",
            arrayOf(code)
        ).use { c -> assertTrue("Required role $code must exist", c.moveToFirst()); c.getLong(0) }

    private fun insertUser(roleId: Long, prefix: String): Long =
        helper.writableDatabase.insertOrThrow("users", null, ContentValues().apply {
            put("uuid", UUID.randomUUID().toString())
            put("username", prefix + "-" + UUID.randomUUID().toString().take(10))
            put("password_hash", "acceptance-test-only")
            put("password_salt", "acceptance-test-only")
            put("full_name", prefix)
            put("role_id", roleId)
            put("station_id", stationId)
            put("status", "active")
            put("is_deleted", 0)
        })

    private fun createSessionFor(userId: Long): String {
        val value = "rbac-accept-session-" + UUID.randomUUID()
        assertTrue(helper.createUserSession(userId, value, "2099-12-31 23:59:59") > 0L)
        return value
    }

    private fun activePermissionCode(): String =
        helper.readableDatabase.rawQuery(
            "SELECT permission_code FROM permissions WHERE is_active=1 AND is_deleted=0 ORDER BY id LIMIT 1", null
        ).use { c -> assertTrue("Active permission required", c.moveToFirst()); c.getString(0) }

    private fun permissionNotGrantedToRole(roleId: Long): String =
        helper.readableDatabase.rawQuery(
            """SELECT p.permission_code FROM permissions p
               WHERE p.is_active=1 AND p.is_deleted=0
                 AND NOT EXISTS (
                     SELECT 1 FROM role_permissions rp
                     WHERE rp.role_id=? AND rp.permission_id=p.id AND rp.is_deleted=0
                       AND (rp.station_id IS NULL OR rp.station_id=?)
                 )
               ORDER BY p.id LIMIT 1""".trimIndent(),
            arrayOf(roleId.toString(), stationId.toString())
        ).use { c -> assertTrue("Permission without an existing CASHIER role grant required", c.moveToFirst()); c.getString(0) }


    private fun stationScopedPermissionNotGrantedToRole(roleId: Long): String =
        helper.readableDatabase.rawQuery(
            """SELECT p.permission_code FROM permissions p
               WHERE p.requires_station=1 AND p.is_active=1 AND p.is_deleted=0
                 AND NOT EXISTS (
                     SELECT 1 FROM role_permissions rp
                     WHERE rp.role_id=? AND rp.permission_id=p.id AND rp.is_deleted=0
                 )
               ORDER BY p.id LIMIT 1""",
            arrayOf(roleId.toString())
        ).use { c ->
            assertTrue("Active requires_station permission without a role grant required for role $roleId", c.moveToFirst())
            c.getString(0)
        }

    private fun grantRoleRead(roleId: Long, code: String, grantStationId: Long) {
        val db = helper.writableDatabase
        val action = db.rawQuery(
            "SELECT action FROM permissions WHERE permission_code=? AND is_active=1 AND is_deleted=0 LIMIT 1",
            arrayOf(code)
        ).use { c ->
            assertTrue("Permission $code must exist for role grant fixture", c.moveToFirst())
            c.getString(0).lowercase()
        }
        val actionFlag = when (action) {
            "read" -> "can_read"
            "search" -> "can_search"
            "import" -> "can_import"
            "create" -> "can_create"
            "update" -> "can_update"
            "delete" -> "can_delete"
            "export" -> "can_export"
            "print" -> "can_print"
            "approve" -> "can_approve"
            else -> throw AssertionError("Unsupported permission action in fixture: $action for $code")
        }
        db.insertOrThrow("role_permissions", null, ContentValues().apply {
            put("uuid", "RBAC-ACCEPT-ROLE-" + UUID.randomUUID())
            put("role_id", roleId)
            put("permission_id", permissionId(code))
            put("station_id", grantStationId)
            put(actionFlag, 1)
            put("is_deleted", 0)
        })
    }

    private fun permissionId(code: String): Long =
        helper.readableDatabase.rawQuery(
            "SELECT id FROM permissions WHERE permission_code=? AND is_active=1 AND is_deleted=0 LIMIT 1",
            arrayOf(code)
        ).use { c -> assertTrue("Permission $code required", c.moveToFirst()); c.getLong(0) }

    private fun firstActiveScreenId(): Long =
        helper.readableDatabase.rawQuery(
            "SELECT id FROM screens WHERE is_active=1 AND archived=0 ORDER BY id LIMIT 1", null
        ).use { c -> assertTrue("Active screen required", c.moveToFirst()); c.getLong(0) }

    private fun scalar(sql: String, vararg args: Any): Int =
        helper.readableDatabase.rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { c ->
            assertTrue("Scalar query returned no row: $sql", c.moveToFirst())
            c.getInt(0)
        }
    @Test
    fun delegationBridgeRejectsNonAdminRolesWithoutAnyWrites() {
        val db = helper.writableDatabase
        val target = insertUser(cashierRoleId, "delegation-target")
        val permission = permissionId(activePermissionCode())
        val roles = listOf("STATION_MANAGER", "CASHIER", "VIEWER")
        roles.forEach { code ->
            val role = roleId(code)
            grantRoleRead(role, "settings.read", stationId)
            grantRoleRead(role, "settings.update", stationId)
            val user = insertUser(role, "delegation-denied-$code")
            val session = createSessionFor(user)
            activity.sharedPrefs.edit().putString("auth_token", session).putLong("user_id", user).commit()
            val before = scalar("SELECT COUNT(*) FROM delegated_permissions")
            val responses = listOf(
                bridge.getDelegatedPermissions(),
                bridge.grantDelegatedPermission(JSONObject().put("delegate_id", target).put("permission_id", permission).put("expires_at", "2099-12-31 23:59:59").toString()),
                bridge.grantDelegatedPermissionsBatch(JSONObject().put("delegate_id", target).put("permission_ids", JSONArray().put(permission)).put("expires_at", "2099-12-31 23:59:59").toString()),
                bridge.revokeDelegatedPermission(-987654L),
                bridge.revokeDelegatedPermissionsBatch(JSONObject().put("delegation_ids", JSONArray().put(-987654L)).toString())
            )
            responses.forEachIndexed { index, raw ->
                val response = JSONObject(raw)
                assertFalse("$code delegation operation #$index must be rejected: $raw", response.optBoolean("success"))
                assertEquals("صلاحية التفويض المتقدم محصورة بـ SUPER_ADMIN/ADMIN", response.optString("error"))
            }
            assertEquals("$code must not create, update, or revoke delegation rows", before,
                scalar("SELECT COUNT(*) FROM delegated_permissions"))
        }
    }

    @Test
    fun delegationBridgeAllowsSuperAdminAndAdminForAllFiveOperations() {
        val permission = permissionId(activePermissionCode())
        val delegate = insertUser(cashierRoleId, "delegation-allowed-target")
        listOf("SUPER_ADMIN", "ADMIN").forEach { code ->
            val actor = insertUser(roleId(code), "delegation-allowed-$code")
            val session = createSessionFor(actor)
            activity.sharedPrefs.edit().putString("auth_token", session).putLong("user_id", actor).commit()
            val expires = "2099-12-31 23:59:59"
            val singleGrant = JSONObject().put("delegate_id", delegate).put("permission_id", permission)
                .put("expires_at", expires).put("reason", "bridge guard acceptance")
            val grantResponse = JSONObject(bridge.grantDelegatedPermission(singleGrant.toString()))
            assertTrue("$code single grant must succeed: $grantResponse", grantResponse.optBoolean("success"))
            val batchPermission = helper.readableDatabase.rawQuery(
                "SELECT id FROM permissions WHERE is_active=1 AND is_deleted=0 AND id<>? ORDER BY id LIMIT 1",
                arrayOf(permission.toString())
            ).use { c -> assertTrue("A second active permission is required for batch grant", c.moveToFirst()); c.getLong(0) }
            val batchGrant = JSONObject(bridge.grantDelegatedPermissionsBatch(
                JSONObject().put("delegate_id", delegate).put("permission_ids", JSONArray().put(batchPermission))
                    .put("expires_at", expires).put("reason", "bridge batch acceptance").toString()
            ))
            assertTrue("$code batch grant must succeed: $batchGrant", batchGrant.optBoolean("success"))
            val listResponse = JSONObject(bridge.getDelegatedPermissions())
            assertTrue("$code delegated list must succeed: $listResponse", listResponse.optBoolean("success"))
            val rows = helper.readableDatabase.rawQuery(
                "SELECT id FROM delegated_permissions WHERE delegator_id=? AND delegate_id=? AND is_active=1 ORDER BY id",
                arrayOf(actor.toString(), delegate.toString())
            ).use { c -> val ids=mutableListOf<Long>(); while(c.moveToNext()) ids += c.getLong(0); ids }
            assertEquals("$code should have two active fixture delegations", 2, rows.size)
            val revokeOne = JSONObject(bridge.revokeDelegatedPermission(rows[0]))
            assertTrue("$code single revoke must succeed: $revokeOne", revokeOne.optBoolean("success"))
            val revokeBatch = JSONObject(bridge.revokeDelegatedPermissionsBatch(
                JSONObject().put("delegation_ids", JSONArray().put(rows[1])).toString()
            ))
            assertTrue("$code batch revoke must succeed: $revokeBatch", revokeBatch.optBoolean("success"))
        }
    }

    @Test
    fun superAdminStillRequiresExistingSettingsUpdatePermission() {
        val actor = insertUser(roleId("SUPER_ADMIN"), "delegation-superadmin-denied")
        val session = createSessionFor(actor)
        activity.sharedPrefs.edit().putString("auth_token", session).putLong("user_id", actor).commit()
        val settingsUpdateId = permissionId("settings.update")
        helper.writableDatabase.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", actor)
            put("permission_id", settingsUpdateId)
            putNull("station_id")
            put("is_granted", 0)
        })
        assertFalse("Explicit global DENY must override SUPER_ADMIN for settings.update",
            helper.hasPermission(actor, "settings.update"))
        val response = JSONObject(bridge.grantDelegatedPermission("{}"))
        assertFalse("Existing settings.update authorization must run before the admin-role guard", response.optBoolean("success"))
        assertEquals("غير مصرح أو انتهت الجلسة", response.optString("error"))
    }

}
