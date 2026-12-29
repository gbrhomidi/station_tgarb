package com.aistudio.dieselstationsms.kxmpzq

import android.content.ContentValues
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class DatabaseHelperRbacStationScopeTest {
    @Test
    @Config(sdk = [26])
    fun userGroupAndDelegatedGrantsRespectStationScopeAndLegacyNullRemainsGlobal() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DatabaseHelper.closeInstance()
        context.deleteDatabase(DatabaseHelper.DATABASE_NAME)
        try {
            val helper = DatabaseHelper.getInstance(context)
            val db = helper.writableDatabase
            println("DB_IDENTITY_AT_OPEN = ${System.identityHashCode(db)}")
            println("DB_PATH_TEST = ${db.path}")
            println("DB_PATH_CTX  = ${context.getDatabasePath(DatabaseHelper.DATABASE_NAME).absolutePath}")
            println("DB_VERSION   = ${db.version}")
            println("HELPER_OPEN  = ${db.isOpen}")
            println("HELPER_SAME  = ${helper === DatabaseHelper.getInstance(context)}")

            listOf("user_permissions", "group_permissions", "delegated_permissions").forEach { table ->
                println("DB_IDENTITY_NOW = ${System.identityHashCode(db)}")
                println("DB_IS_OPEN = ${db.isOpen}")
                println("DB_READONLY = ${db.isReadOnly}")
                val t1 = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table))
                println("SQLITE_MASTER_HAS_USER_PERMISSIONS = ${t1.moveToFirst()}")
                t1.close()
                val t2 = db.rawQuery("SELECT name FROM pragma_table_info(?)", arrayOf(table))
                val altCols = mutableListOf<String>()
                while (t2.moveToNext()) altCols.add(t2.getString(0))
                t2.close()
                println("ALT_PRAGMA_COLUMNS = $altCols")
                try {
                    val t3 = db.rawQuery("SELECT COUNT(*) FROM $table", null)
                    t3.moveToFirst()
                    println("SELECT_FROM_USER_PERMISSIONS_OK = ${t3.getInt(0)}")
                    t3.close()
                } catch (e: Exception) {
                    println("SELECT_FROM_USER_PERMISSIONS_FAILED = ${e.message}")
                }
                val cursor = db.rawQuery("PRAGMA table_info($table)", null)
                val cols = mutableListOf<String>()
                while (cursor.moveToNext()) cols.add(cursor.getString(1))
                cursor.close()
                println("ACTUAL_${table.uppercase()}_COLUMNS = $cols")
                assertTrue("$table must have additive station_id scope", "station_id" in cols)
            }

            val roleId = db.rawQuery(
                """SELECT id FROM roles
                   WHERE is_active=1 AND is_deleted=0
                     AND upper(trim(role_code)) NOT IN ('SUPER_ADMIN','ADMIN','STATION_MANAGER')
                   ORDER BY id LIMIT 1""",
                null
            ).use { c ->
                assertTrue("A non-privileged role fixture must exist", c.moveToFirst())
                c.getLong(0)
            }
            val permission = db.rawQuery(
                """
                SELECT p.id, p.permission_code
                FROM permissions p
                WHERE p.is_active=1 AND p.is_deleted=0
                  AND NOT EXISTS (
                    SELECT 1 FROM role_permissions rp
                    WHERE rp.role_id=? AND rp.permission_id=p.id AND rp.is_deleted=0
                      AND CASE p.action
                        WHEN 'read' THEN rp.can_read
                        WHEN 'search' THEN rp.can_search
                        WHEN 'import' THEN rp.can_import
                        WHEN 'create' THEN rp.can_create
                        WHEN 'update' THEN rp.can_update
                        WHEN 'delete' THEN rp.can_delete
                        WHEN 'export' THEN rp.can_export
                        WHEN 'print' THEN rp.can_print
                        WHEN 'approve' THEN rp.can_approve
                        ELSE 0 END=1
                  )
                ORDER BY p.id LIMIT 1
                """.trimIndent(),
                arrayOf(roleId.toString())
            ).use { c ->
                assertTrue("An active permission without an inherited role grant must exist", c.moveToFirst())
                c.getLong(0) to c.getString(1)
            }
            val userId = db.insertOrThrow("users", null, ContentValues().apply {
                put("uuid", UUID.randomUUID().toString())
                put("username", "rbac-station-${UUID.randomUUID().toString().take(12)}")
                put("password_hash", "test-only")
                put("password_salt", "test-only")
                put("full_name", "RBAC station scope test")
                put("role_id", roleId)
                put("station_id", 1)
                put("status", "active")
                put("is_deleted", 0)
            })

            db.insertOrThrow("user_permissions", null, ContentValues().apply {
                put("user_id", userId)
                put("permission_id", permission.first)
                put("is_granted", 1)
                put("station_id", 2)
            })
            assertFalse("A station-2 grant must not authorize station 1", helper.hasPermission(userId, permission.second, 1))
            assertTrue("A station-2 grant must authorize station 2", helper.hasPermission(userId, permission.second, 2))

            db.delete("user_permissions", "user_id=? AND permission_id=?", arrayOf(userId.toString(), permission.first.toString()))
            db.insertOrThrow("user_permissions", null, ContentValues().apply {
                put("user_id", userId)
                put("permission_id", permission.first)
                put("is_granted", 1)
                putNull("station_id")
            })
            assertTrue("Legacy NULL-scoped grant remains global for station 1", helper.hasPermission(userId, permission.second, 1))
            assertTrue("Legacy NULL-scoped grant remains global for station 2", helper.hasPermission(userId, permission.second, 2))

            db.insertOrThrow("user_permissions", null, ContentValues().apply {
                put("user_id", userId)
                put("permission_id", permission.first)
                put("is_granted", 0)
                put("station_id", 2)
            })
            assertTrue("Station-2 DENY must not suppress the station-1 global grant", helper.hasPermission(userId, permission.second, 1))
            assertFalse("Station-2 DENY must override grants in station 2", helper.hasPermission(userId, permission.second, 2))

            // Exercise the public native helper, not only direct SQL inserts:
            // it must derive and persist the target user's station.
            val helperGrantUserId = db.insertOrThrow("users", null, ContentValues().apply {
                put("uuid", UUID.randomUUID().toString())
                put("username", "rbac-helper-grant-" + UUID.randomUUID().toString().take(12))
                put("password_hash", "test-only")
                put("password_salt", "test-only")
                put("full_name", "RBAC helper grant test")
                put("role_id", roleId)
                put("station_id", 2)
                put("status", "active")
                put("is_deleted", 0)
            })
            val helperGrantId = helper.grantUserPermission(
                org.json.JSONObject()
                    .put("user_id", helperGrantUserId)
                    .put("permission_id", permission.first)
                    .put("reason", "station-scope regression")
            )
            assertTrue("Native helper should create a user grant", helperGrantId > 0L)
            val helperGrantStation = db.rawQuery(
                "SELECT station_id FROM user_permissions WHERE id=?",
                arrayOf(helperGrantId.toString())
            ).use { c -> assertTrue(c.moveToFirst()); c.getLong(0) }
            assertEquals("Native helper must persist the user's station", 2L, helperGrantStation)
            assertFalse("Native helper grant must not leak into station 1", helper.hasPermission(helperGrantUserId, permission.second, 1))
            assertTrue("Native helper grant must authorize its own station", helper.hasPermission(helperGrantUserId, permission.second, 2))

            // Isolate group-grant assertions from the earlier direct GRANT/DENY fixtures.
            db.delete("user_permissions", "user_id=?", arrayOf(userId.toString()))

            val groupId = db.insertOrThrow("groups_table", null, ContentValues().apply {
                put("uuid", UUID.randomUUID().toString())
                put("group_name", "rbac-station-group-" + UUID.randomUUID().toString().take(8))
                put("is_active", 1)
                put("archived", 0)
            })
            db.insertOrThrow("user_groups", null, ContentValues().apply {
                put("user_id", userId)
                put("group_id", groupId)
                put("is_active", 1)
            })
            val groupGrantId = helper.grantGroupPermission(
                org.json.JSONObject()
                    .put("group_id", groupId)
                    .put("permission_id", permission.first)
                    .put("station_id", 2L)
            )
            assertTrue("A station-scoped group grant must be persisted", groupGrantId > 0L)
            assertFalse("A station-2 group grant must not authorize station 1", helper.hasPermission(userId, permission.second, 1))
            assertTrue("A station-2 group grant must authorize station 2", helper.hasPermission(userId, permission.second, 2))
            db.delete("user_permissions", "user_id=? AND permission_id=?", arrayOf(userId.toString(), permission.first.toString()))
            db.delete("group_permissions", "group_id=? AND permission_id=?", arrayOf(groupId.toString(), permission.first.toString()))

            val delegateId = db.insertOrThrow("users", null, ContentValues().apply {
                put("uuid", UUID.randomUUID().toString())
                put("username", "rbac-delegate-${UUID.randomUUID().toString().take(12)}")
                put("password_hash", "test-only")
                put("password_salt", "test-only")
                put("full_name", "RBAC delegate test")
                put("role_id", roleId)
                put("station_id", 1)
                put("status", "active")
                put("is_deleted", 0)
            })
            val delegationId = helper.grantDelegatedPermission(
                org.json.JSONObject()
                    .put("delegator_id", userId)
                    .put("delegate_id", delegateId)
                    .put("permission_id", permission.first)
                    .put("expires_at", "2099-12-31 23:59:59")
            )
            assertTrue("A same-station delegation must be persisted", delegationId > 0L)
            val delegationStation = db.rawQuery(
                "SELECT station_id FROM delegated_permissions WHERE id=?",
                arrayOf(delegationId.toString())
            ).use { c -> assertTrue(c.moveToFirst()); c.getLong(0) }
            assertEquals("Delegation must carry the station scope", 1L, delegationStation)
            assertTrue("An active delegation must authorize its delegate in the scoped station", helper.hasPermission(delegateId, permission.second, 1))
            assertFalse("A station-1 delegation must not authorize its delegate in station 2", helper.hasPermission(delegateId, permission.second, 2))

            val otherStationDelegateId = db.insertOrThrow("users", null, ContentValues().apply {
                put("uuid", UUID.randomUUID().toString())
                put("username", "rbac-cross-station-${UUID.randomUUID().toString().take(12)}")
                put("password_hash", "test-only")
                put("password_salt", "test-only")
                put("full_name", "RBAC cross-station delegate test")
                put("role_id", roleId)
                put("station_id", 2)
                put("status", "active")
                put("is_deleted", 0)
            })
            var crossStationRejected = false
            try {
                helper.grantDelegatedPermission(
                    org.json.JSONObject()
                        .put("delegator_id", userId)
                        .put("delegate_id", otherStationDelegateId)
                        .put("permission_id", permission.first)
                        .put("expires_at", "2099-12-31 23:59:59")
                )
            } catch (_: IllegalArgumentException) {
                crossStationRejected = true
            }
            assertTrue("Cross-station delegation must be rejected", crossStationRejected)

            // Screen navigation must be resolved by hasPermission, including station scope and DENY.
            val screenPermissionId = db.insertOrThrow("permissions", null, ContentValues().apply {
                put("uuid", UUID.randomUUID().toString())
                put("permission_code", "rbac.scope.test.read." + UUID.randomUUID().toString())
                put("permission_name", "RBAC scope test read")
                put("permission_name_ar", "قراءة اختبار نطاق RBAC")
                put("module", "rbac_scope_test")
                put("action", "read")
                put("requires_station", 1)
                put("is_active", 1)
                put("is_deleted", 0)
            })
            val screenId = db.insertOrThrow("screens", null, ContentValues().apply {
                put("uuid", UUID.randomUUID().toString())
                put("screen_name", "rbac-scope-screen-" + UUID.randomUUID().toString().take(10))
                put("module", "rbac_scope_test")
                put("is_active", 1)
                put("archived", 0)
            })
            db.insertOrThrow("screen_permissions", null, ContentValues().apply {
                put("screen_id", screenId)
                put("permission_id", screenPermissionId)
                put("is_granted", 1)
            })
            db.insertOrThrow("user_permissions", null, ContentValues().apply {
                put("user_id", userId)
                put("permission_id", screenPermissionId)
                put("station_id", 1)
                put("is_granted", 1)
            })
            fun visibleScreen(): Boolean {
                val visible = helper.getUserScreens(userId)
                return (0 until visible.length()).any { visible.optJSONObject(it)?.optLong("id") == screenId }
            }
            assertTrue("A station-1 read grant must expose its linked screen", visibleScreen())
            db.insertOrThrow("user_permissions", null, ContentValues().apply {
                put("user_id", userId)
                put("permission_id", screenPermissionId)
                put("station_id", 1)
                put("is_granted", 0)
            })
            assertFalse("An explicit station-1 DENY must hide its linked screen", visibleScreen())

            assertEquals("SQLite integrity", "ok", db.rawQuery("PRAGMA integrity_check", null).use { c -> c.moveToFirst(); c.getString(0) })
        } finally {
            DatabaseHelper.closeInstance()
            context.deleteDatabase(DatabaseHelper.DATABASE_NAME)
        }
    }
}
