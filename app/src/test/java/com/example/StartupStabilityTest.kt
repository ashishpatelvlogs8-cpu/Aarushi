package com.example

import android.content.Context
import android.provider.Settings
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthFailure
import com.example.auth.AuthFailureKind
import com.example.auth.SessionVerificationResult
import com.example.auth.attemptAutoSignIn
import com.example.auth.getFirebaseAuthOrNull
import com.example.auth.onGoogleSignInClicked
import com.example.auth.verifyPersistedSession
import com.example.data.local.ArushiDatabase
import com.example.data.local.ArushiLocalRepository
import com.example.device.AndroidAppLauncher
import com.example.device.DailyReminderScheduler
import com.example.device.DeviceCommandEngine
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupStabilityTest {

    @Test
    fun `cold launch MainActivity does not crash without Firebase configured`() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                assertNotNull(activity)
                assertFalse(activity.isFinishing)
            }
        } finally {
            scenario.close()
        }
    }

    @Test
    fun `getFirebaseAuthOrNull returns safely when FirebaseApp is cleared`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val existingApps = FirebaseApp.getApps(context).toList()
        if (existingApps.isEmpty()) {
            assertNull(getFirebaseAuthOrNull(context))
        } else {
            assertNotNull(getFirebaseAuthOrNull(context))
        }
    }

    @Test
    fun `auth flows handle null CredentialManager gracefully without crashing`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var unauthenticatedCalled = false
        attemptAutoSignIn(
            activity = null,
            context = context,
            credentialManager = null,
            onAuthSuccess = { error("Should not succeed without credentials") },
            onUnauthenticated = { unauthenticatedCalled = true },
            scope = this,
        )
        assertTrue(unauthenticatedCalled)

        var capturedFailure: AuthFailure? = null
        onGoogleSignInClicked(
            activity = null,
            context = context,
            credentialManager = null,
            isHindi = true,
            onAuthSuccess = { error("Should not succeed without CredentialManager") },
            onAuthError = { capturedFailure = it },
            scope = this,
        )
        assertNotNull(capturedFailure)
        assertTrue(
            capturedFailure?.kind == AuthFailureKind.UNSUPPORTED ||
                capturedFailure?.kind == AuthFailureKind.PROVIDER_CONFIGURATION,
        )

        val sessionResult = verifyPersistedSession(isHindi = true, context = context)
        assertTrue(sessionResult is SessionVerificationResult.Invalidated)
    }

    @Test
    fun `migration 7 to 8 drops update_announcements table and preserves existing tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_7_8.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `chat_messages` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `role` TEXT NOT NULL,
                                `text` TEXT NOT NULL,
                                `source` TEXT NOT NULL,
                                `actionTag` TEXT,
                                `timestampMs` INTEGER NOT NULL,
                                `responseTimeMs` INTEGER
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("INSERT INTO `chat_messages` (`role`, `text`, `source`, `timestampMs`) VALUES ('USER', 'Hello', 'VOICE', 1000)")
                        db.execSQL(
                            """
                            CREATE TABLE `update_announcements` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `title` TEXT NOT NULL
                            )
                            """.trimIndent(),
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        try {
            val supportDb = helper.writableDatabase
            ArushiDatabase.MIGRATION_7_8.migrate(supportDb)

            supportDb.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='update_announcements'",
            ).use { cursor ->
                assertEquals(0, cursor.count)
            }
            supportDb.query("SELECT text FROM `chat_messages`").use { cursor ->
                assertEquals(1, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals("Hello", cursor.getString(0))
            }
        } finally {
            helper.close()
            dbFile.delete()
        }
    }

    @Test
    fun `readTelemetry and ensureChannel complete without throwing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ArushiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ArushiLocalRepository(
                chatMessageDao = db.chatMessageDao(),
                memoryNoteDao = db.memoryNoteDao(),
                quickShortcutDao = db.quickShortcutDao(),
                voiceRoutineDao = db.voiceRoutineDao(),
                dailyReminderDao = db.dailyReminderDao(),
            )
            val engine = DeviceCommandEngine(context, repo)
            val telemetry = engine.readTelemetry()
            assertTrue(telemetry.batteryPercent in 0..100)
            assertTrue(telemetry.mediaVolumePercent in 0..100)
            DailyReminderScheduler.ensureChannel(context)
        } finally {
            db.close()
        }
    }

    @Test
    fun `isVivoFamilyDevice matches Vivo and iQOO devices accurately`() {
        assertTrue(AndroidAppLauncher.isVivoFamilyDevice(manufacturer = "vivo", brand = "vivo"))
        assertTrue(AndroidAppLauncher.isVivoFamilyDevice(manufacturer = "Vivo", brand = "V2140"))
        assertTrue(AndroidAppLauncher.isVivoFamilyDevice(manufacturer = "BBK", brand = "iQOO"))
        assertFalse(AndroidAppLauncher.isVivoFamilyDevice(manufacturer = "samsung", brand = "samsung"))
    }

    @Test
    fun `buildOemBackgroundSettingsIntents prioritizes Vivo Funtouch managers and always includes fallbacks`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vivoIntents = AndroidAppLauncher.buildOemBackgroundSettingsIntents(context, isVivo = true)
        assertEquals("com.vivo.permissionmanager", vivoIntents.first().component?.packageName)
        assertTrue(vivoIntents.any { it.action == Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS })
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, vivoIntents.last().action)

        val genericIntents = AndroidAppLauncher.buildOemBackgroundSettingsIntents(context, isVivo = false)
        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, genericIntents.first().action)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, genericIntents.last().action)
    }
}
