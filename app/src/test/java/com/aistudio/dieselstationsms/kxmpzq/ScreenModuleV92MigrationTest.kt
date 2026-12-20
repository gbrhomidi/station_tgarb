package com.aistudio.dieselstationsms.kxmpzq

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScreenModuleV92MigrationTest {
    private lateinit var context: Context
    private lateinit var helper: DatabaseHelper

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        DatabaseHelper.closeInstance(context)
        context.deleteDatabase("diesel_station.db")
        helper = DatabaseHelper.getInstance(context)
    }

    @After fun tearDown() {
        DatabaseHelper.closeInstance(context)
        context.deleteDatabase("diesel_station.db")
    }

    @Test fun freshSchemaHasArabicColumnAndSeventeenModules() {
        assertEquals(0, helper.getScreens().length())
        assertEquals(17, helper.getModules().length())
        val columns = helper.readableDatabase.rawQuery("PRAGMA table_info(screens)", null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
        }
        assertTrue(columns.contains("screen_name_ar"))
    }

    @Test fun allCanonicalModulesHaveArabicNames() {
        val rows = helper.getModules()
        val expected = setOf("security","admin","parties","vehicles","products","tanks","inventory",
            "sales","finance","hr","assets","notifications","reports","system","sync","printing","ai")
        val actual = buildSet { for (i in 0 until rows.length()) add(rows.getJSONObject(i).getString("module_key")) }
        assertEquals(expected, actual)
        for (i in 0 until rows.length()) assertTrue(rows.getJSONObject(i).getString("module_name_ar").isNotBlank())
    }

    @Test fun legacyAddAndUpdateSignaturesPersistArabicName() {
        val id = helper.addScreen(JSONObject().put("screen_name","v92_test")
            .put("screen_name_ar","شاشة اختبار").put("module","security").put("description","وصف مستقل"))
        assertTrue(id > 0)
        assertEquals("شاشة اختبار", helper.getScreens().getJSONObject(0).getString("screen_name_ar"))
        assertEquals(1, helper.updateScreen(id, JSONObject().put("screen_name_ar","اسم محدث")))
        val updated = helper.getScreens().getJSONObject(0)
        assertEquals("اسم محدث", updated.getString("screen_name_ar"))
        assertEquals("وصف مستقل", updated.getString("description"))
    }

    @Test fun oldVersionRowsSurviveUpgradeAndArabicNameDefaultsToNull() {
        DatabaseHelper.closeInstance(context)
        context.deleteDatabase("diesel_station.db")
        val path = context.getDatabasePath("diesel_station.db")
        path.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(path, null).use { oldDb ->
            oldDb.execSQL("""CREATE TABLE screens (
                id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT UNIQUE NOT NULL,
                screen_name TEXT UNIQUE NOT NULL, module TEXT, description TEXT,
                is_active INTEGER DEFAULT 1, archived INTEGER DEFAULT 0,
                created_at DATETIME DEFAULT CURRENT_TIMESTAMP)""")
            oldDb.execSQL("INSERT INTO screens(uuid,screen_name,module,description) VALUES('old-uuid','old_screen','security','old description')")
            oldDb.version = 91
        }
        helper = DatabaseHelper.getInstance(context)
        val row = helper.getScreens().getJSONObject(0)
        assertEquals("old_screen", row.getString("screen_name"))
        assertEquals("old description", row.getString("description"))
        assertTrue(row.isNull("screen_name_ar"))
        assertEquals(17, helper.getModules().length())
    }

    @Test fun migrationCanBeReappliedAndScreenCountsIncludeZero() {
        val migration = helper.javaClass.getDeclaredMethod("migrateV91ToV92", SQLiteDatabase::class.java)
        migration.isAccessible = true
        repeat(2) { migration.invoke(helper, helper.writableDatabase) }
        helper.addScreen(JSONObject().put("screen_name","count_test").put("module","security"))
        val rows = helper.getModules()
        assertEquals(17, rows.length())
        val byKey = (0 until rows.length()).associateBy { rows.getJSONObject(it).getString("module_key") }
        assertEquals(1, rows.getJSONObject(byKey.getValue("security")).getInt("screen_count"))
        assertEquals(0, rows.getJSONObject(byKey.getValue("ai")).getInt("screen_count"))
    }

    @Test fun uiDisplayHelpersAndSeparatedSelectorsArePresent() {
        val html = File("src/main/assets/screens/screens.html").readText()
        assertTrue(html.contains("function getScreenDisplayName(screen)"))
        assertTrue(html.contains("function getModuleDisplayName(module)"))
        assertTrue(html.contains("function populateModuleSelects(target = 'both', selectedValue)"))
        assertFalse(html.contains("getScreenArabicDisplayName"))
        assertFalse(html.contains("Prefer that existing Arabic label"))
        assertTrue(html.contains("populateModuleSelects('edit', screen.module || '')"))
        assertTrue(html.contains("populateModuleSelects('both')"))
        assertTrue(html.contains("id=\"modalScreenNameAr\""))
    }
}
