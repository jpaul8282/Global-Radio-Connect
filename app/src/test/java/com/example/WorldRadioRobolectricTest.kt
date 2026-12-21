package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SubtitleFontScale
import com.example.data.local.SubtitlePreferences
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.WidgetSnapshot
import com.example.data.model.WorldRadioCatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorldRadioRobolectricTest {

    @Test
    fun `manifest disables cloud backup and declares zero broad storage or overlay permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES
        )

        val allowBackupFlag = (pkgInfo.applicationInfo!!.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
        assertFalse("android:allowBackup must be false", allowBackupFlag)

        val permissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(permissions.contains(Manifest.permission.INTERNET))
        assertTrue(permissions.contains(Manifest.permission.RECORD_AUDIO))
        assertTrue(permissions.contains(Manifest.permission.POST_NOTIFICATIONS))
        assertFalse(permissions.contains("android.permission.SYSTEM_ALERT_WINDOW"))
        assertFalse(permissions.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(permissions.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(permissions.contains("android.permission.READ_MEDIA_VIDEO"))
    }

    @Test
    fun `RadioPlaybackService is registered as mediaPlayback MediaLibraryService for Android Auto`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(
            context.packageName,
            PackageManager.GET_SERVICES or PackageManager.GET_META_DATA or PackageManager.GET_RECEIVERS
        )
        val service = pkgInfo.services?.firstOrNull {
            it.name.endsWith("RadioPlaybackService")
        }
        assertTrue("RadioPlaybackService must be declared in AndroidManifest.xml", service != null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            assertEquals(
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                service!!.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        }

        val appInfo = pm.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        val carMeta = appInfo.metaData?.getInt("com.google.android.gms.car.application", 0) ?: 0
        assertTrue("Android Auto automotive_app_desc metadata must be declared", carMeta != 0)

        val libraryMatches = pm.queryIntentServices(
            Intent("androidx.media3.session.MediaLibraryService").setPackage(context.packageName),
            0
        )
        assertTrue("MediaLibraryService intent filter missing", libraryMatches.isNotEmpty())

        val browserMatches = pm.queryIntentServices(
            Intent("android.media.browse.MediaBrowserService").setPackage(context.packageName),
            0
        )
        assertTrue("MediaBrowserService intent filter missing", browserMatches.isNotEmpty())

        val widgetReceiver = pkgInfo.receivers?.firstOrNull {
            it.name.endsWith("WorldRadioWidgetProvider")
        }
        assertNotNull("WorldRadioWidgetProvider receiver must be declared", widgetReceiver)
    }

    @Test
    fun `MainActivity declares Picture-in-Picture support`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_ACTIVITIES)
        val mainActivity = pkgInfo.activities?.firstOrNull { it.name.endsWith("MainActivity") }
        assertNotNull("MainActivity must be declared", mainActivity)
        assertTrue(
            "MainActivity must support PiP for live broadcast subtitles",
            (mainActivity!!.flags and 0x00400000) != 0 || mainActivity.supportsPictureInPictureCompat()
        )
    }

    private fun android.content.pm.ActivityInfo.supportsPictureInPictureCompat(): Boolean =
        runCatching {
            val field = android.content.pm.ActivityInfo::class.java.getField("flags")
            (field.getInt(this) and 0x00400000) != 0
        }.getOrDefault(false) || toString().contains("supportsPictureInPicture")

    @Test
    fun `UserPreferencesDataStore persists last station subtitles offline cache and widget snapshot`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = UserPreferencesDataStore(context)
        val uid = "test_user_${System.nanoTime()}"

        assertEquals(null, store.observeLastStationId(uid).first())
        store.saveLastStationId(uid, "dlf_germany")
        assertEquals("dlf_germany", store.observeLastStationId(uid).first())

        val subtitlePrefs = SubtitlePreferences(
            enabled = true,
            secondaryLanguage = "French",
            fontScale = SubtitleFontScale.LARGE
        )
        store.saveSubtitlePreferences(uid, subtitlePrefs)
        assertEquals(subtitlePrefs, store.observeSubtitlePreferences(uid).first())

        val sampleStations = WorldRadioCatalog.builtInChannels.take(3)
        store.cacheStationsForOffline(sampleStations)
        val cached = store.observeCachedStations().first()
        assertEquals(3, cached.size)
        assertEquals(sampleStations.first().id, cached.first().id)

        val snapshot = WidgetSnapshot(
            stationId = "kexp_seattle",
            stationName = "KEXP 90.3 FM",
            stationMeta = "English • Seattle",
            subtitleLine = "Live studio session",
            isPlaying = true,
            healthLabel = "HEALTHY"
        )
        store.saveWidgetSnapshot(snapshot)
        assertEquals(snapshot, store.observeWidgetSnapshot().first())
    }
}
