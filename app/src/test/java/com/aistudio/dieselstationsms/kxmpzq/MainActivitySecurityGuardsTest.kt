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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivitySecurityGuardsTest {
    private lateinit var context: Context
    private lateinit var helper: DatabaseHelper
    private lateinit var activity: MainActivity
    private lateinit var bridge: MainActivity.WebAppInterface
    private val prefsName = "security_guards_" + UUID.randomUUID()
    private var actorId = 0L
    private var token = ""

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        DatabaseHelper.closeInstance()
        context.deleteDatabase(DatabaseHelper.DATABASE_NAME)
        helper = DatabaseHelper.getInstance(context)
        actorId = insertUser(roleId("SUPER_ADMIN"), "security-admin", 1L)
        token = createSessionFor(actorId)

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
        activity.sharedPrefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        useActor(actorId)
        bridge = activity.WebAppInterface(context, activity)
        assertEquals("Security guard tests must use the current schema", 93, helper.writableDatabase.version)
    }

    @After
    fun tearDown() {
        DatabaseHelper.closeInstance()
        context.deleteDatabase(DatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun t_grant_user_permissions_batch_rejected_for_station_manager() {
        val manager = insertUser(roleId("STATION_MANAGER"), "security-manager-batch-grant", 1L)
        grantPermission(manager, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-target-batch-grant", 1L)
        val permission = permissionIdOtherThan("settings.update")
        useActor(manager)
        val before = scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=?", target, permission)

        val response = JSONObject(bridge.grantUserPermissionsBatch(
            JSONObject().put("user_id", target).put("permission_ids", JSONArray().put(permission)).toString()
        ))

        assertFalse("STATION_MANAGER must not batch-grant direct user permissions: $response", response.optBoolean("success"))
        assertEquals(before, scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=?", target, permission))
    }

    @Test
    fun t_grant_user_permissions_batch_allowed_for_super_admin() {
        grantPermission(actorId, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-target-admin-batch-grant", 1L)
        val permission = permissionIdOtherThan("settings.update")
        val before = scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=?", target, permission)

        val response = JSONObject(bridge.grantUserPermissionsBatch(
            JSONObject().put("user_id", target).put("permission_ids", JSONArray().put(permission)).toString()
        ))

        assertTrue("SUPER_ADMIN batch permission grant must succeed: $response", response.optBoolean("success"))
        assertEquals(before + 1, scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=? AND is_granted=1", target, permission))
    }

    @Test
    fun t_revoke_user_permission_rejected_for_station_manager() {
        val manager = insertUser(roleId("STATION_MANAGER"), "security-manager-single-revoke", 1L)
        grantPermission(manager, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-target-single-revoke", 1L)
        val permission = permissionIdOtherThan("settings.update")
        val grantId = helper.writableDatabase.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", target)
            put("permission_id", permission)
            put("station_id", 1L)
            put("is_granted", 1)
            put("reason", "security guard fixture")
            put("set_by", actorId)
            put("set_at", "2026-12-31 00:00:00")
        })
        useActor(manager)
        val before = scalar("SELECT COUNT(*) FROM user_permissions WHERE id=? AND is_granted=1", grantId)

        val response = JSONObject(bridge.revokeUserPermission(grantId))

        assertFalse("STATION_MANAGER must not revoke a direct user permission: $response", response.optBoolean("success"))
        assertEquals(before, scalar("SELECT COUNT(*) FROM user_permissions WHERE id=? AND is_granted=1", grantId))
    }

    @Test
    fun t_revoke_user_permission_allowed_for_super_admin() {
        grantPermission(actorId, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-target-admin-single-revoke", 1L)
        val permission = permissionIdOtherThan("settings.update")
        val grantId = helper.writableDatabase.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", target)
            put("permission_id", permission)
            put("station_id", 1L)
            put("is_granted", 1)
            put("reason", "security guard fixture")
            put("set_by", actorId)
            put("set_at", "2026-12-31 00:00:00")
        })

        val response = JSONObject(bridge.revokeUserPermission(grantId))

        assertTrue("SUPER_ADMIN single permission revoke must succeed: $response", response.optBoolean("success"))
        assertEquals(0, scalar("SELECT COUNT(*) FROM user_permissions WHERE id=? AND is_granted=1", grantId))
    }

    @Test
    fun t_grant_user_permission_rejected_for_station_manager() {
        val manager = insertUser(roleId("STATION_MANAGER"), "security-manager-grant", 1L)
        grantPermission(manager, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-target-grant", 1L)
        val permission = permissionIdOtherThan("settings.update")
        useActor(manager)
        val before = scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=?", target, permission)

        val response = JSONObject(bridge.grantUserPermission(
            JSONObject().put("user_id", target).put("permission_id", permission).put("is_granted", true).toString()
        ))

        assertFalse("STATION_MANAGER must not grant direct user permissions: $response", response.optBoolean("success"))
        assertEquals(before, scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=?", target, permission))
    }

    @Test
    fun t_grant_user_permission_allowed_for_super_admin() {
        grantPermission(actorId, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-target-admin-grant", 1L)
        val permission = permissionIdOtherThan("settings.update")
        val before = scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=?", target, permission)

        val response = JSONObject(bridge.grantUserPermission(
            JSONObject().put("user_id", target).put("permission_id", permission).put("is_granted", true).toString()
        ))

        assertTrue("SUPER_ADMIN direct permission grant must succeed: $response", response.optBoolean("success"))
        assertEquals(before + 1, scalar("SELECT COUNT(*) FROM user_permissions WHERE user_id=? AND permission_id=? AND is_granted=1", target, permission))
    }

    @Test
    fun t_revoke_user_permissions_batch_rejected_for_station_manager() {
        val manager = insertUser(roleId("STATION_MANAGER"), "security-manager-revoke", 1L)
        grantPermission(manager, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-target-revoke", 1L)
        val permission = permissionIdOtherThan("settings.update")
        val grantId = helper.writableDatabase.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", target)
            put("permission_id", permission)
            put("station_id", 1L)
            put("is_granted", 1)
            put("reason", "security guard fixture")
            put("set_by", actorId)
            put("set_at", "2026-12-31 00:00:00")
        })
        useActor(manager)
        val before = scalar("SELECT COUNT(*) FROM user_permissions WHERE id=? AND is_granted=1", grantId)

        val response = JSONObject(bridge.revokeUserPermissionsBatch(
            JSONObject().put("user_permission_ids", JSONArray().put(grantId)).toString()
        ))

        assertFalse("STATION_MANAGER must not revoke direct user permissions: $response", response.optBoolean("success"))
        assertEquals(before, scalar("SELECT COUNT(*) FROM user_permissions WHERE id=? AND is_granted=1", grantId))
    }

    @Test
    fun t_add_user_to_group_station_manager_same_station_allowed() {
        val manager = insertUser(roleId("STATION_MANAGER"), "security-manager-group-local", 1L)
        grantPermission(manager, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-group-local-target", 1L)
        val groupId = createGroup("security-local")
        useActor(manager)

        val response = JSONObject(bridge.addUserToGroup(target, groupId))

        assertTrue("STATION_MANAGER may add a user from its own station: $response", response.optBoolean("success"))
        assertEquals(1, scalar("SELECT COUNT(*) FROM user_groups WHERE user_id=? AND group_id=? AND is_active=1", target, groupId))
    }

    @Test
    fun t_add_user_to_group_station_manager_different_station_rejected() {
        val manager = insertUser(roleId("STATION_MANAGER"), "security-manager-group-cross", 1L)
        grantPermission(manager, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-group-cross-target", 2L)
        val groupId = createGroup("security-cross")
        useActor(manager)
        val before = scalar("SELECT COUNT(*) FROM user_groups WHERE user_id=? AND group_id=?", target, groupId)

        val response = JSONObject(bridge.addUserToGroup(target, groupId))

        assertFalse("STATION_MANAGER must not add a user from another station: $response", response.optBoolean("success"))
        assertEquals(before, scalar("SELECT COUNT(*) FROM user_groups WHERE user_id=? AND group_id=?", target, groupId))
    }

    @Test
    fun t_get_permission_audit_log_rejected_for_supervisor() {
        val supervisor = insertUser(roleId("SUPERVISOR"), "security-supervisor-audit", 1L)
        grantPermission(supervisor, "settings.read", 1L)
        useActor(supervisor)

        val response = JSONObject(bridge.getPermissionAuditLog("{}"))

        assertFalse("SUPERVISOR must not access permission audit log: $response", response.optBoolean("success"))
    }

    @Test
    fun t_get_permission_audit_log_allowed_for_super_admin() {
        grantPermission(actorId, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "security-audit-target", 1L)
        val permission = permissionIdOtherThan("settings.update")
        val grant = JSONObject(bridge.grantUserPermission(
            JSONObject().put("user_id", target).put("permission_id", permission).put("is_granted", true).toString()
        ))
        assertTrue("Audit fixture permission change must succeed: $grant", grant.optBoolean("success"))

        val response = JSONObject(bridge.getPermissionAuditLog("{}"))

        assertTrue("SUPER_ADMIN must access permission audit log: $response", response.optBoolean("success"))
        assertTrue("Audit log must include the fixture permission change",
            (response.optJSONArray("data") ?: JSONArray()).length() > 0)
    }

    private fun useActor(userId: Long) {
        val session = createSessionFor(userId)
        activity.sharedPrefs.edit().putString("auth_token", session).putLong("user_id", userId).commit()
    }

    private fun createSessionFor(userId: Long): String {
        val value = "security-guard-session-" + UUID.randomUUID()
        assertTrue(helper.createUserSession(userId, value, "2099-12-31 23:59:59") > 0L)
        return value
    }

    private fun roleId(code: String): Long =
        helper.readableDatabase.rawQuery(
            "SELECT id FROM roles WHERE upper(trim(role_code))=? AND is_active=1 AND is_deleted=0 ORDER BY id LIMIT 1",
            arrayOf(code)
        ).use { c -> assertTrue("Required seeded role $code must exist", c.moveToFirst()); c.getLong(0) }

    private fun insertUser(roleId: Long, prefix: String, stationId: Long): Long =
        helper.writableDatabase.insertOrThrow("users", null, ContentValues().apply {
            put("uuid", UUID.randomUUID().toString())
            put("username", prefix + "-" + UUID.randomUUID().toString().take(10))
            put("password_hash", "security-guard-test-only")
            put("password_salt", "security-guard-test-only")
            put("full_name", prefix)
            put("role_id", roleId)
            put("station_id", stationId)
            put("status", "active")
            put("is_deleted", 0)
        })

    private fun permissionId(code: String): Long =
        helper.readableDatabase.rawQuery(
            "SELECT id FROM permissions WHERE permission_code=? AND is_active=1 AND is_deleted=0 ORDER BY id LIMIT 1",
            arrayOf(code)
        ).use { c -> assertTrue("Active permission $code must exist", c.moveToFirst()); c.getLong(0) }

    private fun permissionIdOtherThan(excludedCode: String): Long =
        helper.readableDatabase.rawQuery(
            "SELECT id FROM permissions WHERE permission_code<>? AND is_active=1 AND is_deleted=0 ORDER BY id LIMIT 1",
            arrayOf(excludedCode)
        ).use { c -> assertTrue("An active permission other than $excludedCode must exist", c.moveToFirst()); c.getLong(0) }

    private fun grantPermission(userId: Long, code: String, stationId: Long) {
        helper.writableDatabase.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", userId)
            put("permission_id", permissionId(code))
            put("station_id", stationId)
            put("is_granted", 1)
            put("reason", "security guard fixture")
            put("set_by", actorId)
            put("set_at", "2026-12-31 00:00:00")
        })
    }

    private fun createGroup(prefix: String): Long =
        helper.writableDatabase.insertOrThrow("groups_table", null, ContentValues().apply {
            put("uuid", UUID.randomUUID().toString())
            put("group_name", prefix + "-" + UUID.randomUUID().toString().take(8))
            put("is_active", 1)
            put("archived", 0)
        })

    private fun scalar(sql: String, vararg args: Any): Int =
        helper.readableDatabase.rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { c ->
            assertTrue("Scalar query returned no row: $sql", c.moveToFirst())
            c.getInt(0)
        }
 
    @Test
    fun t_group_grant_allowed_for_station_manager_same_station() {
        val manager = insertUser(roleId("STATION_MANAGER"), "group-grant-local", 1L)
        grantPermission(manager, "settings.update", 1L)
        val group = createGroup("group-grant-local")
        useActor(manager)
        val response = JSONObject(bridge.grantGroupPermission(
            JSONObject().put("group_id", group).put("permission_id", permissionIdOtherThan("settings.update"))
                .put("station_id", 1L).toString()
        ))
        assertTrue("Same-station group grant must succeed: $response", response.optBoolean("success"))
    }

    @Test
    fun t_group_grant_rejected_for_station_manager_wrong_station() {
        val manager = insertUser(roleId("STATION_MANAGER"), "group-grant-cross", 1L)
        grantPermission(manager, "settings.update", 1L)
        val group = createGroup("group-grant-cross")
        val permission = permissionIdOtherThan("settings.update")
        useActor(manager)
        val before = scalar("SELECT COUNT(*) FROM group_permissions WHERE group_id=? AND permission_id=?", group, permission)
        val response = JSONObject(bridge.grantGroupPermission(
            JSONObject().put("group_id", group).put("permission_id", permission).put("station_id", 2L).toString()
        ))
        assertFalse("Cross-station group grant must fail: $response", response.optBoolean("success"))
        assertEquals(before, scalar("SELECT COUNT(*) FROM group_permissions WHERE group_id=? AND permission_id=?", group, permission))
    }

    @Test
    fun t_group_revoke_batch_rejected_for_station_manager() {
        val manager = insertUser(roleId("STATION_MANAGER"), "group-revoke-cross", 1L)
        grantPermission(manager, "settings.update", 1L)
        val group = createGroup("group-revoke-cross")
        val permission = permissionIdOtherThan("settings.update")
        val grantId = helper.grantGroupPermission(JSONObject().put("group_id", group)
            .put("permission_id", permission).put("station_id", 2L))
        useActor(manager)
        val response = JSONObject(bridge.revokeGroupPermissionsBatch(JSONObject()
            .put("ids", JSONArray().put(grantId)).toString()))
        assertFalse("Cross-station revoke batch must fail: $response", response.optBoolean("success"))
        assertEquals(1, scalar("SELECT COUNT(*) FROM group_permissions WHERE id=? AND is_granted=1", grantId))
    }

    @Test
    fun t_group_grant_batch_allowed_for_super_admin() {
        grantPermission(actorId, "settings.update", 1L)
        val group = createGroup("group-grant-batch-admin")
        val permission = permissionIdOtherThan("settings.update")
        val response = JSONObject(bridge.grantGroupPermissionsBatch(JSONObject()
            .put("group_id", group).put("permission_ids", JSONArray().put(permission))
            .put("station_id", 1L).toString()))
        assertTrue("SUPER_ADMIN batch group grant must succeed: $response", response.optBoolean("success"))
        assertEquals(1, scalar("SELECT COUNT(*) FROM group_permissions WHERE group_id=? AND permission_id=? AND station_id=? AND is_granted=1",
            group, permission, 1L))
    }

    @Test
    fun t_screen_flags_rejected_for_station_manager_wrong_station() {
        val manager = insertUser(roleId("STATION_MANAGER"), "screen-flags-cross", 1L)
        grantPermission(manager, "settings.update", 1L)
        useActor(manager)
        val screen = firstLinkedScreenId()
        val payload = screenFlagsPayload(screen)
        val before = scalar("SELECT COUNT(*) FROM screen_flags WHERE subject_type='role' AND subject_id=? AND screen_id=? AND station_id=2",
            roleId("CASHIER"), screen)
        val response = JSONObject(bridge.saveScreenFlagsBatch("role", roleId("CASHIER"), payload, 2L))
        assertFalse("Cross-station screen flags save must fail: $response", response.optBoolean("success"))
        assertEquals(before, scalar("SELECT COUNT(*) FROM screen_flags WHERE subject_type='role' AND subject_id=? AND screen_id=? AND station_id=2",
            roleId("CASHIER"), screen))
    }

    @Test
    fun t_screen_flags_allowed_for_station_manager_same_station() {
        val manager = insertUser(roleId("STATION_MANAGER"), "screen-flags-local", 1L)
        grantPermission(manager, "settings.update", 1L)
        useActor(manager)
        val screen = firstLinkedScreenId()
        val response = JSONObject(bridge.saveScreenFlagsBatch("role", roleId("CASHIER"), screenFlagsPayload(screen), 1L))
        assertTrue("Same-station screen flags save must succeed: $response", response.optBoolean("success"))
    }

    @Test
    fun t_remove_user_from_group_allowed_for_station_manager_same_station() {
        val manager = insertUser(roleId("STATION_MANAGER"), "remove-group-local", 1L)
        grantPermission(manager, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "remove-group-local-target", 1L)
        val group = createGroup("remove-group-local")
        helper.writableDatabase.insertOrThrow("user_groups", null, ContentValues().apply {
            put("user_id", target); put("group_id", group); put("is_active", 1); put("created_by", actorId)
        })
        useActor(manager)
        val response = JSONObject(bridge.removeUserFromGroup(target, group))
        assertTrue("Same-station group removal must succeed: $response", response.optBoolean("success"))
    }

    @Test
    fun t_remove_user_from_group_rejected_for_station_manager_wrong_station() {
        val manager = insertUser(roleId("STATION_MANAGER"), "remove-group-cross", 1L)
        grantPermission(manager, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "remove-group-cross-target", 2L)
        val group = createGroup("remove-group-cross")
        helper.writableDatabase.insertOrThrow("user_groups", null, ContentValues().apply {
            put("user_id", target); put("group_id", group); put("is_active", 1); put("created_by", actorId)
        })
        useActor(manager)
        val response = JSONObject(bridge.removeUserFromGroup(target, group))
        assertFalse("Cross-station group removal must fail: $response", response.optBoolean("success"))
        assertEquals(1, scalar("SELECT COUNT(*) FROM user_groups WHERE user_id=? AND group_id=?", target, group))
    }

    @Test
    fun t_get_user_groups_self_read_allowed() {
        val user = insertUser(roleId("CASHIER"), "self-groups-reader", 1L)
        grantPermission(user, "settings.read", 1L)
        val group = createGroup("self-groups")
        helper.writableDatabase.insertOrThrow("user_groups", null, ContentValues().apply {
            put("user_id", user); put("group_id", group); put("is_active", 1); put("created_by", actorId)
        })
        useActor(user)
        val response = JSONObject(bridge.getUserGroups(user))
        assertTrue("Self group membership read must be allowed: $response", response.optBoolean("success"))
        assertTrue((response.optJSONArray("data") ?: JSONArray()).length() > 0)
    }

    @Test
    fun t_get_group_members_station_manager_scoped() {
        val manager = insertUser(roleId("STATION_MANAGER"), "group-members-scope", 1L)
        grantPermission(manager, "settings.read", 1L)
        val local = insertUser(roleId("CASHIER"), "group-member-local", 1L)
        val remote = insertUser(roleId("CASHIER"), "group-member-remote", 2L)
        val group = createGroup("group-members-scope")
        listOf(local, remote).forEach { user ->
            helper.writableDatabase.insertOrThrow("user_groups", null, ContentValues().apply {
                put("user_id", user); put("group_id", group); put("is_active", 1); put("created_by", actorId)
            })
        }
        useActor(manager)
        val response = JSONObject(bridge.getGroupMembers(group))
        assertTrue("Manager group members query must succeed: $response", response.optBoolean("success"))
        val rows = response.optJSONArray("data") ?: JSONArray()
        assertEquals(1, rows.length())
        assertEquals(local, rows.getJSONObject(0).optLong("id"))
    }

    @Test
    fun t_revoke_user_permissions_batch_allowed_for_super_admin() {
        grantPermission(actorId, "settings.update", 1L)
        val target = insertUser(roleId("CASHIER"), "batch-revoke-admin-target", 1L)
        val permission = permissionIdOtherThan("settings.update")
        val grantId = helper.writableDatabase.insertOrThrow("user_permissions", null, ContentValues().apply {
            put("user_id", target); put("permission_id", permission); put("station_id", 1L)
            put("is_granted", 1); put("reason", "security guard test"); put("set_by", actorId)
            put("set_at", "2026-12-31 00:00:00")
        })
        val response = JSONObject(bridge.revokeUserPermissionsBatch(JSONObject()
            .put("user_permission_ids", JSONArray().put(grantId)).toString()))
        assertTrue("SUPER_ADMIN batch user permission revoke must succeed: $response", response.optBoolean("success"))
        assertEquals(0, scalar("SELECT COUNT(*) FROM user_permissions WHERE id=? AND is_granted=1", grantId))
    }


    @Test fun t_get_delegated_permissions_rejected_for_station_manager() { val u=insertUser(roleId("STATION_MANAGER"),"dg-r1",1L); grantPermission(u,"settings.read",1L); useActor(u); assertFalse(JSONObject(bridge.getDelegatedPermissions()).optBoolean("success")) }
    @Test fun t_get_delegated_permissions_allowed_for_super_admin() { grantPermission(actorId,"settings.read",1L); assertTrue(JSONObject(bridge.getDelegatedPermissions()).optBoolean("success")) }
    @Test fun t_grant_delegated_permission_rejected_for_station_manager() { val u=insertUser(roleId("STATION_MANAGER"),"dg-r2",1L); grantPermission(u,"settings.update",1L); useActor(u); val v=insertUser(roleId("CASHIER"),"dg-t2",1L); assertFalse(JSONObject(bridge.grantDelegatedPermission(JSONObject().put("delegate_id",v).put("permission_id",permissionIdOtherThan("settings.update")).put("expires_at","2099-12-31 23:59:59").toString())).optBoolean("success")) }
    @Test fun t_grant_delegated_permission_allowed_for_super_admin() { grantPermission(actorId,"settings.update",1L); val v=insertUser(roleId("CASHIER"),"dg-t3",1L); assertTrue(JSONObject(bridge.grantDelegatedPermission(JSONObject().put("delegate_id",v).put("permission_id",permissionIdOtherThan("settings.update")).put("expires_at","2099-12-31 23:59:59").toString())).optBoolean("success")) }
    @Test fun t_grant_delegated_permissions_batch_rejected_for_station_manager() { val u=insertUser(roleId("STATION_MANAGER"),"dg-r4",1L); grantPermission(u,"settings.update",1L); useActor(u); val v=insertUser(roleId("CASHIER"),"dg-t4",1L); assertFalse(JSONObject(bridge.grantDelegatedPermissionsBatch(JSONObject().put("delegate_id",v).put("permission_ids",JSONArray().put(permissionIdOtherThan("settings.update"))).put("expires_at","2099-12-31 23:59:59").toString())).optBoolean("success")) }
    @Test fun t_grant_delegated_permissions_batch_allowed_for_super_admin() { grantPermission(actorId,"settings.update",1L); val v=insertUser(roleId("CASHIER"),"dg-t5",1L); val ids=twoPermissionIds(); assertTrue(JSONObject(bridge.grantDelegatedPermissionsBatch(JSONObject().put("delegate_id",v).put("permission_ids",JSONArray().put(ids[0]).put(ids[1])).put("expires_at","2099-12-31 23:59:59").toString())).optBoolean("success")) }
    @Test fun t_revoke_delegated_permission_rejected_for_station_manager() { val u=insertUser(roleId("STATION_MANAGER"),"dg-r6",1L); grantPermission(u,"settings.update",1L); useActor(u); assertFalse(JSONObject(bridge.revokeDelegatedPermission(999999L)).optBoolean("success")) }
    @Test fun t_revoke_delegated_permission_allowed_for_super_admin() { grantPermission(actorId,"settings.update",1L); val v=insertUser(roleId("CASHIER"),"dg-t7",1L); val id=createDelegation(v,permissionIdOtherThan("settings.update")); assertTrue(JSONObject(bridge.revokeDelegatedPermission(id)).optBoolean("success")) }
    @Test fun t_revoke_delegated_permissions_batch_rejected_for_station_manager() { val u=insertUser(roleId("STATION_MANAGER"),"dg-r8",1L); grantPermission(u,"settings.update",1L); useActor(u); assertFalse(JSONObject(bridge.revokeDelegatedPermissionsBatch(JSONObject().put("delegation_ids",JSONArray().put(999999L)).toString())).optBoolean("success")) }
    @Test fun t_revoke_delegated_permissions_batch_allowed_for_super_admin() { grantPermission(actorId,"settings.update",1L); val v=insertUser(roleId("CASHIER"),"dg-t9",1L); val ids=twoPermissionIds(); val a=createDelegation(v,ids[0]); val b=createDelegation(v,ids[1]); assertTrue(JSONObject(bridge.revokeDelegatedPermissionsBatch(JSONObject().put("delegation_ids",JSONArray().put(a).put(b)).toString())).optBoolean("success")) }

    @Test fun t_revoke_group_permission_rejected_for_station_manager_wrong_station() { val u=insertUser(roleId("STATION_MANAGER"),"gr-r1",1L); grantPermission(u,"settings.update",1L); val id=helper.grantGroupPermission(JSONObject().put("group_id",createGroup("gr-r1")).put("permission_id",permissionIdOtherThan("settings.update")).put("station_id",2L)); useActor(u); assertFalse(JSONObject(bridge.revokeGroupPermission(id)).optBoolean("success")); assertEquals(1,scalar("SELECT COUNT(*) FROM group_permissions WHERE id=? AND is_granted=1",id)) }
    @Test fun t_revoke_group_permission_allowed_for_station_manager_same_station() { val u=insertUser(roleId("STATION_MANAGER"),"gr-r2",1L); grantPermission(u,"settings.update",1L); val id=helper.grantGroupPermission(JSONObject().put("group_id",createGroup("gr-r2")).put("permission_id",permissionIdOtherThan("settings.update")).put("station_id",1L)); useActor(u); assertTrue(JSONObject(bridge.revokeGroupPermission(id)).optBoolean("success")) }
    @Test fun t_get_group_permission_ids_rejected_for_supervisor() { val u=insertUser(roleId("SUPERVISOR"),"gr-r3",1L); grantPermission(u,"settings.update",1L); useActor(u); assertFalse(JSONObject(bridge.getGroupPermissionIds(createGroup("gr-r3"))).optBoolean("success")) }
    @Test fun t_get_group_permission_ids_scoped_for_station_manager() { val u=insertUser(roleId("STATION_MANAGER"),"gr-r4",1L); grantPermission(u,"settings.update",1L); val g=createGroup("gr-r4"); val ids=threePermissionIds(); helper.grantGroupPermission(JSONObject().put("group_id",g).put("permission_id",ids[0]).put("station_id",1L)); helper.grantGroupPermission(JSONObject().put("group_id",g).put("permission_id",ids[1]).put("station_id",2L)); insertGlobalGroupPermission(g,ids[2]); useActor(u); val r=JSONObject(bridge.getGroupPermissionIds(g)); assertTrue(r.optBoolean("success")); val a=r.optJSONArray("data")!!; assertEquals(setOf(ids[0],ids[2]),(0 until a.length()).map{a.getLong(it)}.toSet()) }
    @Test fun t_get_group_screen_permission_ids_rejected_for_supervisor() { val u=insertUser(roleId("SUPERVISOR"),"gr-r5",1L); grantPermission(u,"settings.update",1L); useActor(u); assertFalse(JSONObject(bridge.getGroupScreenPermissionIds(createGroup("gr-r5"),firstLinkedScreenId())).optBoolean("success")) }
    @Test fun t_get_group_screen_permission_ids_scoped_for_station_manager() { val u=insertUser(roleId("STATION_MANAGER"),"gr-r6",1L); grantPermission(u,"settings.update",1L); val g=createGroup("gr-r6"); val (s,ids)=firstScreenWithThreeLinkedPermissionIds(); helper.grantGroupPermission(JSONObject().put("group_id",g).put("permission_id",ids[0]).put("screen_id",s).put("station_id",1L)); helper.grantGroupPermission(JSONObject().put("group_id",g).put("permission_id",ids[1]).put("screen_id",s).put("station_id",2L)); insertGlobalGroupPermission(g,ids[2],s); useActor(u); val r=JSONObject(bridge.getGroupScreenPermissionIds(g,s)); assertTrue(r.optBoolean("success")); val a=r.optJSONArray("data")!!; assertEquals(setOf(ids[0],ids[2]),(0 until a.length()).map{a.getLong(it)}.toSet()) }
    @Test fun t_grant_group_permissions_batch_rejected_for_station_manager_wrong_station() { val u=insertUser(roleId("STATION_MANAGER"),"gr-r7",1L); grantPermission(u,"settings.update",1L); useActor(u); val r=JSONObject(bridge.grantGroupPermissionsBatch(JSONObject().put("group_id",createGroup("gr-r7")).put("permission_ids",JSONArray().put(permissionIdOtherThan("settings.update"))).put("station_id",2L).toString())); assertFalse(r.optBoolean("success")) }
    @Test fun t_grant_group_permissions_batch_allowed_for_station_manager_same_station() { val u=insertUser(roleId("STATION_MANAGER"),"gr-r8",1L); grantPermission(u,"settings.update",1L); useActor(u); val r=JSONObject(bridge.grantGroupPermissionsBatch(JSONObject().put("group_id",createGroup("gr-r8")).put("permission_ids",JSONArray().put(permissionIdOtherThan("settings.update"))).put("station_id",1L).toString())); assertTrue("Same-station batch grant: $r",r.optBoolean("success")) }

    @Test fun t_get_group_permissions_rejected_for_supervisor() { val u=insertUser(roleId("SUPERVISOR"),"gp-r1",1L); grantPermission(u,"settings.update",1L); useActor(u); assertFalse(JSONObject(bridge.getGroupPermissions()).optBoolean("success")) }
    @Test fun t_get_group_permissions_allowed_for_super_admin() { grantPermission(actorId,"settings.update",1L); assertTrue(JSONObject(bridge.getGroupPermissions()).optBoolean("success")) }
    @Test fun t_get_group_permissions_scoped_for_station_manager() { val u=insertUser(roleId("STATION_MANAGER"),"gp-r3",1L); grantPermission(u,"settings.update",1L); val g=createGroup("gp-r3"); val ids=threePermissionIds(); helper.grantGroupPermission(JSONObject().put("group_id",g).put("permission_id",ids[0]).put("station_id",1L)); helper.grantGroupPermission(JSONObject().put("group_id",g).put("permission_id",ids[1]).put("station_id",2L)); insertGlobalGroupPermission(g,ids[2]); useActor(u); val r=JSONObject(bridge.getGroupPermissions()); assertTrue("Scoped group permissions: $r",r.optBoolean("success")); val a=r.optJSONArray("data")!!; assertEquals(2,a.length()); val got=(0 until a.length()).map{a.getJSONObject(it).optString("permission_code")}.toSet(); assertEquals(setOf(permissionCode(ids[0]),permissionCode(ids[2])),got); assertTrue((0 until a.length()).all{a.getJSONObject(it).has("station_id")}) }

    private fun createDelegation(delegateId: Long, permissionId: Long): Long =
        helper.grantDelegatedPermission(JSONObject().put("delegator_id",actorId).put("delegate_id",delegateId).put("permission_id",permissionId).put("expires_at","2099-12-31 23:59:59"))
    private fun twoPermissionIds(): List<Long> = helper.readableDatabase.rawQuery("SELECT id FROM permissions WHERE permission_code<>? AND is_active=1 AND is_deleted=0 ORDER BY id LIMIT 2",arrayOf("settings.update")).use{c->val x=mutableListOf<Long>();while(c.moveToNext())x.add(c.getLong(0));assertEquals(2,x.size);x}
    private fun threePermissionIds(): List<Long> = helper.readableDatabase.rawQuery("SELECT id FROM permissions WHERE permission_code NOT IN ('settings.update','settings.read') AND is_active=1 AND is_deleted=0 ORDER BY id LIMIT 3",null).use{c->val x=mutableListOf<Long>();while(c.moveToNext())x.add(c.getLong(0));assertEquals(3,x.size);x}
    private fun permissionCode(id:Long):String=helper.readableDatabase.rawQuery("SELECT permission_code FROM permissions WHERE id=?",arrayOf(id.toString())).use{c->assertTrue(c.moveToFirst());c.getString(0)}
    private fun insertGlobalGroupPermission(groupId:Long,permissionId:Long,screenId:Long=0L){helper.writableDatabase.insertOrThrow("group_permissions",null,ContentValues().apply{put("group_id",groupId);put("permission_id",permissionId);putNull("station_id");if(screenId>0)put("screen_id",screenId)else putNull("screen_id");put("is_granted",1);put("created_at","2026-12-31 00:00:00")})}

    private fun firstScreenWithThreeLinkedPermissionIds(): Pair<Long, List<Long>> =
        helper.readableDatabase.rawQuery(
            """SELECT s.id, sp.permission_id
               FROM screens s
               JOIN screen_permissions sp ON sp.screen_id=s.id AND sp.is_granted=1
               JOIN permissions p ON p.id=sp.permission_id
               WHERE s.is_active=1 AND s.archived=0
                 AND p.is_active=1 AND p.is_deleted=0
               ORDER BY s.id, sp.permission_id""",
            null
        ).use { c ->
            val linkedByScreen = linkedMapOf<Long, MutableList<Long>>()
            while (c.moveToNext()) {
                val screenId = c.getLong(0)
                val permissionIds = linkedByScreen.getOrPut(screenId) { mutableListOf() }
                if (permissionIds.size < 3) permissionIds.add(c.getLong(1))
            }
            val selected = linkedByScreen.entries.firstOrNull { it.value.size >= 3 }
            val screenPermissions = checkNotNull(selected) {
                "An active screen with at least three linked permissions is required"
            }
            Pair(screenPermissions.key, screenPermissions.value.take(3))
        }

    private fun firstLinkedScreenId(): Long =
        helper.readableDatabase.rawQuery(
            """SELECT s.id FROM screens s JOIN screen_permissions sp
               ON sp.screen_id=s.id AND sp.is_granted=1
               JOIN permissions p ON p.id=sp.permission_id
               WHERE s.is_active=1 AND s.archived=0 AND p.is_active=1 AND p.is_deleted=0
               ORDER BY s.id LIMIT 1""", null
        ).use { c -> assertTrue("Active screen with linked permission required", c.moveToFirst()); c.getLong(0) }

    private fun screenFlagsPayload(screenId: Long): String =
        JSONObject().put("flags", JSONArray().put(JSONObject().apply {
            put("screen_id", screenId); put("is_granted", true); put("can_read", true)
            put("can_write", false); put("can_update", false); put("can_delete", false)
            put("can_search", false); put("can_print", false); put("can_export", false)
            put("can_import", false); put("can_approve", false)
        })).toString()

}
