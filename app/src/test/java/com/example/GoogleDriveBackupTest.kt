package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupFrequency
import com.example.data.backup.CloudBackupPrefs
import com.example.data.backup.CloudBackupManager
import com.example.data.backup.DeviceLoggedOutException
import com.example.data.backup.DriveApiException
import com.example.data.backup.DriveAuthOutcome
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.backup.GoogleAccountInfo
import com.example.data.local.AgentProfileEntity
import com.example.data.backup.GoogleDriveClient
import com.example.data.local.CustomerEntity
import com.example.data.local.WeeklyCollectDatabase
import com.example.data.repository.WeeklyCollectRepository
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.net.URLDecoder

/**
 * Google Drive backup: the Drive REST client runs against an in-process fake of the Drive
 * `appDataFolder` API, so upload → list → download → restore is exercised end to end.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleDriveBackupTest {

    private lateinit var context: Context
    private lateinit var server: HttpServer
    private lateinit var fakeDrive: FakeDrive
    private lateinit var baseUrl: String

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        context.getSharedPreferences(CloudBackupPrefs.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("weekly_collect_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        fakeDrive = FakeDrive()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { fakeDrive.handle(it) }
            start()
        }
        baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun client(token: String = FakeDrive.VALID_TOKEN) =
        GoogleDriveClient(token, apiBase = "$baseUrl/drive/v3", uploadBase = "$baseUrl/upload/drive/v3")

    @Test
    fun uploadKeepsNewestFiveBackupsAndDownloadsLatest() {
        val drive = client()
        assertNull(drive.latestBackup())

        val uploads = (1..6).map { drive.uploadBackup("""{"app":"WeeklyCollect","n":$it}""") }
        val first = uploads.first()
        val second = uploads.last()

        val backups = drive.listBackups()
        assertEquals("older backups kept as a safety net", uploads.drop(1).reversed().map { it.id }, backups.map { it.id })
        assertFalse(fakeDrive.files.containsKey(first.id))
        assertEquals(second.id, drive.latestBackup()!!.id)
        assertTrue(second.sizeBytes > 0)
        assertEquals("""{"app":"WeeklyCollect","n":6}""", drive.downloadBackup(second.id))
        assertEquals("appDataFolder", fakeDrive.lastUploadParents)
        assertEquals(GoogleAccountInfo("agent@example.com", "Venkata Krishna"), drive.accountInfo())
    }

    @Test
    fun rejectedTokenSurfacesAs401() {
        try {
            client(token = "expired").listBackups()
            fail("expected 401")
        } catch (e: DriveApiException) {
            assertEquals(401, e.code)
        }
    }

    @Test
    fun backupFromOnePhoneRestoresOnAnother() = runTest {
        val phoneA = Room.inMemoryDatabaseBuilder(context, WeeklyCollectDatabase::class.java)
            .allowMainThreadQueries().build()
        val repoA = WeeklyCollectRepository(phoneA.weeklyCollectDao(), context)
        repoA.saveCustomer(
            CustomerEntity(firstName = "Lakshmi", lastName = "Devi", phoneNumber = "9000000001",
                aadhaarNumber = "123412341234", placeArea = "Gollapudi", customerCode = "201")
        )
        client().uploadBackup(repoA.createBackupJson())
        phoneA.close()

        val phoneB = Room.inMemoryDatabaseBuilder(context, WeeklyCollectDatabase::class.java)
            .allowMainThreadQueries().build()
        val repoB = WeeklyCollectRepository(phoneB.weeklyCollectDao(), context)
        val drive = client()
        val json = drive.downloadBackup(drive.latestBackup()!!.id)
        assertTrue(repoB.restoreBackupJson(json))
        val restored = repoB.customers.first()
        assertEquals(listOf("201"), restored.map { it.customerCode })
        phoneB.close()
    }

    @Test
    fun firstLaunchUntilUserChoosesStartFreshOrRestore() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, WeeklyCollectDatabase::class.java)
            .allowMainThreadQueries().build()
        val repo = WeeklyCollectRepository(db.weeklyCollectDao(), context)
        assertTrue("fresh install shows the welcome screen", repo.isFirstLaunch())

        repo.startEmpty()
        assertFalse(repo.isFirstLaunch())
        assertTrue("start fresh adds no demo customers", repo.customers.first().isEmpty())

        // Restoring on a fresh install also completes first launch
        context.getSharedPreferences("weekly_collect_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        assertTrue(repo.isFirstLaunch())
        val backup = JSONObject(repo.createBackupJson()).put(
            "customers",
            JSONArray().put(JSONObject().put("id", 1).put("firstName", "Lakshmi").put("lastName", "Devi")
                .put("phoneNumber", "9000000001").put("aadhaarNumber", "123412341234")
                .put("placeArea", "Gollapudi").put("customerCode", "201"))
        ).toString()
        assertTrue(repo.restoreBackupJson(backup))
        assertFalse(repo.isFirstLaunch())
        db.close()
    }

    @Test
    fun googleNameFillsAgentNameOnlyWhenNotTypedByAgent() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, WeeklyCollectDatabase::class.java)
            .allowMainThreadQueries().build()
        val dao = db.weeklyCollectDao()
        val repo = WeeklyCollectRepository(dao, context)

        // No profile yet / demo placeholder → takes the Google name
        assertTrue(repo.applyAgentNameIfUnset("Venkata Krishna"))
        assertEquals("Venkata Krishna", dao.getAgentProfileOnce()!!.agentName)

        // Agent's own name is never overwritten
        dao.upsertAgentProfile(dao.getAgentProfileOnce()!!.copy(agentName = "Krishna G"))
        assertFalse(repo.applyAgentNameIfUnset("Venkata Krishna"))
        assertEquals("Krishna G", dao.getAgentProfileOnce()!!.agentName)

        // Placeholder again (e.g. demo profile) → replaced; other profile fields kept
        dao.upsertAgentProfile(AgentProfileEntity(agentCode = "AGT-7"))
        assertTrue(repo.applyAgentNameIfUnset("  Venkata Krishna "))
        assertEquals("Venkata Krishna", dao.getAgentProfileOnce()!!.agentName)
        assertEquals("AGT-7", dao.getAgentProfileOnce()!!.agentCode)

        assertFalse("no Google name → no change", repo.applyAgentNameIfUnset(null))
        db.close()
    }

    /** A "phone": its own database, settings file and device id, talking to the shared fake Drive. */
    private inner class Phone(name: String) {
        /** false = no internet: every Drive call fails to connect. */
        var online = true
        val revokedEmails = mutableListOf<String>()
        val db = Room.inMemoryDatabaseBuilder(context, WeeklyCollectDatabase::class.java)
            .allowMainThreadQueries().build()
        val repo = WeeklyCollectRepository(db.weeklyCollectDao(), context)
        val prefs = CloudBackupPrefs(context, "cloud_backup_test_$name").also {
            context.getSharedPreferences("cloud_backup_test_$name", Context.MODE_PRIVATE).edit().clear().commit()
            it.setAccount("agent@example.com")
            it.setFrequency(BackupFrequency.DAILY)
        }
        val manager = CloudBackupManager(
            context, repo, prefs,
            authorize = { email -> DriveAuthOutcome.Authorized(FakeDrive.VALID_TOKEN, email) },
            clientFor = { token ->
                if (online) client(token)
                else GoogleDriveClient(token, apiBase = "http://127.0.0.1:1/drive/v3", uploadBase = "http://127.0.0.1:1/upload/drive/v3")
            },
            revokeAccess = { email -> revokedEmails += email }
        )
    }

    @Test
    fun signingInOnAnotherPhoneLogsTheOldPhoneOut() = runTest {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val phoneA = Phone("a")
        val phoneB = Phone("b")
        phoneA.repo.saveCustomer(
            CustomerEntity(firstName = "Lakshmi", lastName = "Devi", phoneNumber = "9000000001",
                aadhaarNumber = "123412341234", placeArea = "Gollapudi", customerCode = "201")
        )

        // A is the first phone: its first backup claims the account
        phoneA.manager.backupNow()
        assertEquals(phoneA.prefs.deviceId, client().readDeviceLock()!!.deviceId)
        assertNull(phoneA.manager.activeDeviceElsewhere())

        // B signs in: sees A is active, takes over and restores A's data
        assertEquals(phoneA.prefs.deviceId, phoneB.manager.activeDeviceElsewhere()!!.deviceId)
        phoneB.manager.claimThisDevice()
        assertTrue(phoneB.manager.restore(phoneB.manager.downloadLatestBackup()!!))
        assertEquals(listOf("201"), phoneB.repo.customers.first().map { it.customerCode })
        assertFalse("restored data counts as backed up", phoneB.manager.hasUnsyncedChanges())

        // A is now logged out: its backup is refused, so it can't overwrite B's data
        val backupsBefore = client().listBackups()
        try {
            phoneA.manager.backupNow()
            fail("old phone must not back up")
        } catch (e: DeviceLoggedOutException) {
            assertEquals(phoneB.prefs.deviceId, e.activeDevice.deviceId)
        }
        assertTrue(phoneA.prefs.read().isLoggedOutByOtherDevice)
        assertEquals(backupsBefore.map { it.id }, client().listBackups().map { it.id })
        assertTrue("A had nothing unsaved: no rescue copy", client().listRescues().isEmpty())
        assertTrue("A's data is wiped once it is safe on Drive", phoneA.repo.customers.first().isEmpty())
        phoneA.manager.scheduleBackupSoon()
        assertTrue(
            "no after-change backups while logged out",
            WorkManager.getInstance(context).getWorkInfosForUniqueWork(CloudBackupManager.SOON_WORK_NAME).get().isEmpty()
        )

        // B keeps working and backing up
        phoneB.manager.backupNow()
        phoneB.manager.scheduleBackupSoon()
        assertEquals(1, WorkManager.getInstance(context).getWorkInfosForUniqueWork(CloudBackupManager.SOON_WORK_NAME).get().size)

        // A takes the account back ("Use on this phone"): B finds out on its next check
        phoneA.manager.claimThisDevice()
        assertFalse(phoneA.prefs.read().isLoggedOutByOtherDevice)
        assertEquals(phoneA.prefs.deviceId, phoneB.manager.checkStillActive()!!.deviceId)
        assertTrue(phoneB.prefs.read().isLoggedOutByOtherDevice)
        assertEquals("only one lock file is kept", 1, fakeDrive.files.values.count { it.name == GoogleDriveClient.DEVICE_LOCK_FILE_NAME })

        phoneA.db.close()
        phoneB.db.close()
    }

    private val lakshmi = CustomerEntity(
        firstName = "Lakshmi", lastName = "Devi", phoneNumber = "9000000001",
        aadhaarNumber = "123412341234", placeArea = "Gollapudi", customerCode = "201"
    )
    private val ravi = CustomerEntity(
        firstName = "Ravi", lastName = "Kumar", phoneNumber = "9000000002",
        aadhaarNumber = "432143214321", placeArea = "Gollapudi", customerCode = "202"
    )

    @Test
    fun signOutSavesEverythingThenClearsThePhone() = runTest {
        val phoneA = Phone("a")
        phoneA.repo.saveCustomer(lakshmi)
        phoneA.manager.backupNow()
        phoneA.repo.saveCustomer(ravi) // not backed up yet
        assertTrue(phoneA.manager.hasUnsyncedChanges())

        phoneA.manager.signOut()

        // Drive has every change, and the account is free for the next phone
        val latest = client().run { downloadBackup(latestBackup()!!.id) }
        assertEquals(2, phoneA.repo.inspectBackupJson(latest)!!.customerCount)
        assertNull(client().readDeviceLock())
        // The phone is empty, signed out and back at the welcome screen
        assertTrue(phoneA.repo.customers.first().isEmpty())
        assertFalse(phoneA.prefs.read().isSignedIn)
        assertEquals("Drive access withdrawn so the next sign-in can pick another account",
            listOf("agent@example.com"), phoneA.revokedEmails)
        assertNull(phoneA.prefs.syncedFingerprint)
        assertTrue(phoneA.repo.isFirstLaunch())
        assertFalse(phoneA.repo.hasLocalSnapshot())

        // A new phone signs in: nobody to log out, restores both customers
        val phoneB = Phone("b")
        assertNull(phoneB.manager.activeDeviceElsewhere())
        assertTrue(phoneB.manager.restore(phoneB.manager.downloadLatestBackup()!!))
        assertEquals(listOf("201", "202"), phoneB.repo.customers.first().map { it.customerCode }.sorted())
        phoneA.db.close()
        phoneB.db.close()
    }

    @Test
    fun signOutWithoutInternetDeletesNothing() = runTest {
        val phoneA = Phone("a")
        phoneA.repo.saveCustomer(lakshmi)
        phoneA.online = false
        try {
            phoneA.manager.signOut()
            fail("sign-out must fail offline")
        } catch (e: java.io.IOException) {
            // expected
        }
        assertEquals(listOf("201"), phoneA.repo.customers.first().map { it.customerCode })
        assertTrue(phoneA.prefs.read().isSignedIn)
        assertTrue("still signed in: access not withdrawn", phoneA.revokedEmails.isEmpty())
        assertTrue(phoneA.manager.hasUnsyncedChanges())
        phoneA.db.close()
    }

    @Test
    fun takenOverPhoneUploadsUnsavedChangesAsRescueCopyThenWipes() = runTest {
        val phoneA = Phone("a")
        phoneA.repo.saveCustomer(lakshmi)
        phoneA.manager.backupNow()

        // A is lost with one more customer that never reached Drive; B takes over from the backup
        phoneA.repo.saveCustomer(ravi)
        val phoneB = Phone("b")
        phoneB.manager.claimThisDevice()
        assertTrue(phoneB.manager.restore(phoneB.manager.downloadLatestBackup()!!))
        assertEquals(listOf("201"), phoneB.repo.customers.first().map { it.customerCode })
        assertTrue(phoneB.manager.unseenRescues().isEmpty())

        // A comes online: logged out, its unsaved change is rescued (normal backups untouched), then wiped
        val backupsBefore = client().listBackups().map { it.id }
        assertEquals(phoneB.prefs.deviceId, phoneA.manager.checkStillActive()!!.deviceId)
        assertEquals(backupsBefore, client().listBackups().map { it.id })
        val rescue = client().listRescues().single()
        assertTrue(rescue.isRescue)
        assertEquals(phoneA.prefs.deviceId, rescue.deviceId)
        assertTrue(phoneA.repo.customers.first().isEmpty())
        assertFalse(phoneA.prefs.read().rescuePending)

        // B is told, and restoring the rescue copy brings both customers
        assertEquals(rescue.id, phoneB.manager.unseenRescues().single().id)
        assertEquals("newest restorable is the rescue copy", rescue.id, phoneB.manager.listRestorable().first().id)
        assertTrue(phoneB.manager.restore(phoneB.manager.download(rescue)))
        assertEquals(listOf("201", "202"), phoneB.repo.customers.first().map { it.customerCode }.sorted())
        phoneB.manager.markRescuesSeen()
        assertTrue(phoneB.manager.unseenRescues().isEmpty())
        phoneA.db.close()
        phoneB.db.close()
    }

    @Test
    fun rescueThatFailsKeepsDataUntilItCanUpload() = runTest {
        val phoneA = Phone("a")
        phoneA.repo.saveCustomer(lakshmi)
        phoneA.manager.backupNow()
        phoneA.repo.saveCustomer(ravi)
        Phone("b").manager.claimThisDevice()

        fakeDrive.failUploads = true
        assertTrue(phoneA.manager.checkStillActive() != null)
        assertTrue(phoneA.prefs.read().isLoggedOutByOtherDevice)
        assertTrue(phoneA.prefs.read().rescuePending)
        assertEquals("data kept until it is safe", 2, phoneA.repo.customers.first().size)
        assertEquals(
            "a network-only retry is queued",
            1,
            WorkManager.getInstance(context).getWorkInfosForUniqueWork(CloudBackupManager.RESCUE_WORK_NAME).get().size
        )

        fakeDrive.failUploads = false
        assertTrue(phoneA.manager.retryRescue())
        assertFalse(phoneA.prefs.read().rescuePending)
        assertTrue(phoneA.repo.customers.first().isEmpty())
        val rescueJson = client().run { downloadBackup(listRescues().single().id) }
        assertEquals(2, phoneA.repo.inspectBackupJson(rescueJson)!!.customerCount)
        phoneA.db.close()
    }

    @Test
    fun backupFingerprintMatchesSameDataOnPhoneOnly() = runTest {
        val phoneA = Phone("a")
        phoneA.repo.saveCustomer(lakshmi)
        val backup = phoneA.repo.createBackupJson()
        assertEquals("same data: sign-in needs no restore question",
            phoneA.repo.fingerprintOf(backup), phoneA.repo.currentFingerprint())
        phoneA.repo.saveCustomer(ravi)
        assertFalse("different data: sign-in asks restore or keep",
            phoneA.repo.fingerprintOf(backup) == phoneA.repo.currentFingerprint())
        phoneA.db.close()
    }

    @Test
    fun unsyncedChangesFollowBackupsAndEdits() = runTest {
        val phoneA = Phone("a")
        assertFalse("empty phone has nothing to lose", phoneA.manager.hasUnsyncedChanges())
        phoneA.repo.saveCustomer(lakshmi)
        assertTrue(phoneA.manager.hasUnsyncedChanges())
        phoneA.manager.backupNow()
        assertFalse(phoneA.manager.hasUnsyncedChanges())
        phoneA.repo.updateAgentProfile(phoneA.db.weeklyCollectDao().getAgentProfileOnce()!!.copy(branchArea = "North"))
        assertTrue("profile is part of the backup", phoneA.manager.hasUnsyncedChanges())
        phoneA.db.close()
    }

    @Test
    fun demoDataIsNeverBackedUpAndDemoModeEndsWithRealUse() = runTest {
        val phoneA = Phone("a")
        phoneA.repo.resetToSampleData()
        assertTrue(phoneA.repo.isDemoMode())
        try {
            phoneA.manager.backupNow()
            fail("demo data must not be uploaded")
        } catch (e: com.example.data.backup.DemoDataNotBackedUpException) {
            // expected
        }
        assertNull("nothing reached Drive", client().latestBackup())

        // Leaving a demo that was signed in: account forgotten, nothing uploaded
        phoneA.manager.forgetAccountWithoutBackup()
        assertFalse(phoneA.prefs.read().isSignedIn)
        assertEquals(listOf("agent@example.com"), phoneA.revokedEmails)
        phoneA.repo.wipeLocalData(showWelcome = true)
        assertFalse(phoneA.repo.isDemoMode())
        assertTrue(phoneA.repo.isFirstLaunch())

        phoneA.repo.startEmpty()
        assertFalse("start fresh is real use", phoneA.repo.isDemoMode())
        phoneA.db.close()
    }

    @Test
    fun demoDataSeededByOlderVersionIsRecognised() = runTest {
        val phoneA = Phone("a")
        com.example.data.local.SampleDataSeeder.resetToSampleData(phoneA.db.weeklyCollectDao()) // no demo flag
        assertTrue(phoneA.repo.isDemoMode())

        val phoneB = Phone("b")
        context.getSharedPreferences("weekly_collect_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        phoneB.repo.saveCustomer(lakshmi)
        assertFalse("a real customer is not demo data", phoneB.repo.isDemoMode())
        phoneA.db.close()
        phoneB.db.close()
    }

    @Test
    fun backupFromNewerAppVersionIsRefused() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, WeeklyCollectDatabase::class.java)
            .allowMainThreadQueries().build()
        val repo = WeeklyCollectRepository(db.weeklyCollectDao(), context)
        val future = JSONObject(repo.createBackupJson())
            .put("version", WeeklyCollectRepository.BACKUP_FORMAT_VERSION + 1).toString()
        assertNull(repo.inspectBackupJson(future))
        assertFalse(repo.restoreBackupJson(future))
        db.close()
    }

    @Test
    fun prefsPersistAccountScheduleAndLastResult() = runTest {
        val prefs = CloudBackupPrefs(context)
        assertFalse(prefs.read().isSignedIn)
        assertEquals(BackupFrequency.OFF, prefs.read().frequency)
        assertFalse(prefs.isFrequencyChosen())

        prefs.setAccount("agent@example.com")
        prefs.setFrequency(BackupFrequency.WEEKLY)
        prefs.recordError("offline")
        prefs.recordSuccess(atMillis = 1_000L, sizeBytes = 2_048L)

        val settings = CloudBackupPrefs(context).observe().first()
        assertEquals("agent@example.com", settings.accountEmail)
        assertEquals(BackupFrequency.WEEKLY, settings.frequency)
        assertEquals(1_000L, settings.lastBackupMillis)
        assertEquals(2_048L, settings.lastBackupSizeBytes)
        assertNull("success clears the last error", settings.lastError)

        prefs.setAccount(null)
        assertFalse(prefs.read().isSignedIn)
        assertEquals("schedule choice survives sign-out", BackupFrequency.WEEKLY, prefs.read().frequency)
    }

    @Test
    fun parsesDriveTimestamps() {
        assertEquals(1_764_497_730_123L, GoogleDriveClient.parseRfc3339("2025-11-30T10:15:30.123Z"))
        assertEquals(1_764_497_730_000L, GoogleDriveClient.parseRfc3339("2025-11-30T10:15:30Z"))
        assertEquals(0L, GoogleDriveClient.parseRfc3339("garbage"))
    }

    /** Just enough of Drive v3 (files list/create/get/delete, about) for the client. */
    private class FakeDrive {
        data class StoredFile(
            val id: String,
            val name: String,
            val content: String,
            val modified: String,
            val appProperties: JSONObject? = null
        )

        val files = linkedMapOf<String, StoredFile>()
        var lastUploadParents: String? = null
        /** Simulates Drive refusing uploads (e.g. 503) while reads still work. */
        @Volatile var failUploads = false
        private var counter = 0

        fun handle(ex: HttpExchange) {
            try {
                if (ex.requestHeaders.getFirst("Authorization") != "Bearer $VALID_TOKEN") {
                    return respond(ex, 401, """{"error":{"code":401}}""")
                }
                val path = ex.requestURI.path
                val query = parseQuery(ex.requestURI.rawQuery)
                when {
                    ex.requestMethod == "POST" && path == "/upload/drive/v3/files" -> {
                        if (failUploads) return respond(ex, 503, """{"error":{"code":503}}""")
                        val body = ex.requestBody.readBytes().toString(Charsets.UTF_8)
                        val parts = body.split(Regex("--weeklycollect-\\d+"))
                            .map { it.trim() }.filter { it.isNotEmpty() && it != "--" }
                        val metadata = JSONObject(parts[0].substringAfter("\r\n\r\n"))
                        lastUploadParents = metadata.getJSONArray("parents").getString(0)
                        val content = parts[1].substringAfter("\r\n\r\n")
                        counter++
                        val file = StoredFile(
                            "f$counter", metadata.getString("name"), content,
                            "2026-11-30T10:%02d:%02d.000Z".format(counter / 60, counter % 60),
                            metadata.optJSONObject("appProperties")
                        )
                        files[file.id] = file
                        respond(ex, 200, toJson(file).toString())
                    }
                    ex.requestMethod == "GET" && path == "/drive/v3/files" -> {
                        assertEquals("appDataFolder", query["spaces"])
                        val name = Regex("name = '([^']+)'").find(query["q"].orEmpty())?.groupValues?.get(1)
                        val arr = JSONArray()
                        files.values.filter { name == null || it.name == name }
                            .sortedByDescending { it.modified }.forEach { arr.put(toJson(it)) }
                        respond(ex, 200, JSONObject().put("files", arr).toString())
                    }
                    ex.requestMethod == "GET" && path == "/drive/v3/about" ->
                        respond(ex, 200, """{"user":{"emailAddress":"agent@example.com","displayName":"Venkata Krishna"}}""")
                    ex.requestMethod == "GET" && path.startsWith("/drive/v3/files/") -> {
                        val file = files[path.removePrefix("/drive/v3/files/")]
                            ?: return respond(ex, 404, "{}")
                        respond(ex, 200, file.content)
                    }
                    ex.requestMethod == "DELETE" && path.startsWith("/drive/v3/files/") -> {
                        files.remove(path.removePrefix("/drive/v3/files/"))
                        respond(ex, 204, null)
                    }
                    else -> respond(ex, 404, "{}")
                }
            } catch (t: Throwable) {
                respond(ex, 500, t.toString())
            }
        }

        private fun toJson(f: StoredFile) = JSONObject()
            .put("id", f.id).put("size", f.content.toByteArray().size.toString()).put("modifiedTime", f.modified)
            .apply { f.appProperties?.let { put("appProperties", it) } }

        private fun parseQuery(raw: String?): Map<String, String> = raw.orEmpty().split("&")
            .filter { it.contains("=") }
            .associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }

        private fun respond(ex: HttpExchange, code: Int, body: String?) {
            val bytes = body?.toByteArray() ?: ByteArray(0)
            ex.sendResponseHeaders(code, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            if (bytes.isNotEmpty()) ex.responseBody.use { it.write(bytes) }
            ex.close()
        }

        companion object {
            const val VALID_TOKEN = "good-token"
        }
    }
}
