package net.kourlas.voipms_sms.lookup

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import net.kourlas.voipms_sms.R
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ExternalNumberDirectoryTest {
    class DirectoryActivity : AppCompatActivity() {
        var missingBrowser = false
        var denied = false

        override fun onCreate(savedInstanceState: Bundle?) {
            setTheme(androidx.appcompat.R.style.Theme_AppCompat)
            super.onCreate(savedInstanceState)
        }

        override fun startActivity(intent: Intent) {
            if (missingBrowser) throw ActivityNotFoundException()
            if (denied) throw SecurityException()
            super.startActivity(intent)
        }
    }

    @Test fun normalizesTheSelectedNumberAndOffersOnlyRelevantRegionalDirectories() {
        val canada = listOf(ExternalNumberDirectory.TRUECALLER, ExternalNumberDirectory.YELLOW_PAGES,
            ExternalNumberDirectory.CANADA411)
        for (number in listOf("4165550199", "14165550199", "+1 (416) 555-0199")) {
            assertEquals(canada, ExternalNumberDirectory.available(number))
        }
        assertEquals(listOf(ExternalNumberDirectory.TRUECALLER, ExternalNumberDirectory.WHITEPAGES),
            ExternalNumberDirectory.available("+1 (202) 555-0123"))
        assertEquals(listOf(ExternalNumberDirectory.TRUECALLER),
            ExternalNumberDirectory.available("+44 20 7946 0958"))
        assertEquals(listOf(ExternalNumberDirectory.TRUECALLER),
            ExternalNumberDirectory.available("+1 876 555 0123"))
        for (raw in listOf("911", "12345", "BANK", "1-800-FLOWERS", "4165550199x123")) {
            assertTrue(ExternalNumberDirectory.available(raw).isEmpty())
        }
    }

    @Test fun copiesTheSelectedNumberInTheDirectoryFormatWithoutSendingItToTheLandingPage() {
        val controller = Robolectric.buildActivity(DirectoryActivity::class.java).setup()
        val activity = controller.get()
        try {
            val cases = listOf(
                Triple(ExternalNumberDirectory.CANADA411, "+1 (416) 555-0199", "4165550199"),
                Triple(ExternalNumberDirectory.YELLOW_PAGES, "4165550199", "4165550199"),
                Triple(ExternalNumberDirectory.WHITEPAGES, "+1 (202) 555-0123", "2025550123"),
                Triple(ExternalNumberDirectory.TRUECALLER, "+1 (416) 555-0199", "+14165550199"),
                Triple(ExternalNumberDirectory.TRUECALLER, "+44 20 7946 0958", "+442079460958")
            )
            for ((source, raw, expected) in cases) {
                assertTrue(ExternalNumberDirectory.open(activity, raw, source))
                val clip = activity.getSystemService(ClipboardManager::class.java).primaryClip!!
                assertEquals(1, clip.itemCount)
                assertEquals(expected, clip.getItemAt(0).text.toString())
                assertTrue(clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true)
                val intent = shadowOf(activity).nextStartedActivity
                assertEquals(Intent.ACTION_VIEW, intent.action)
                assertTrue(intent.hasCategory(Intent.CATEGORY_BROWSABLE))
                assertEquals(source.url, intent.dataString)
                assertNull(intent.data?.query)
                assertNull(intent.extras)
                assertNull(intent.clipData)
            }
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun rejectsInvalidAndUnsupportedSelectionsWithoutReplacingTheClipboardOrOpeningABrowser() {
        val controller = Robolectric.buildActivity(DirectoryActivity::class.java).setup()
        val activity = controller.get()
        try {
            val clipboard = activity.getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("fixture", "previous"))
            assertFalse(ExternalNumberDirectory.open(activity, "BANK", ExternalNumberDirectory.TRUECALLER))
            assertFalse(ExternalNumberDirectory.open(activity, "4165550199", ExternalNumberDirectory.WHITEPAGES))
            assertEquals("previous", clipboard.primaryClip!!.getItemAt(0).text.toString())
            assertNull(shadowOf(activity).nextStartedActivity)
            assertEquals(activity.getString(R.string.number_directory_unavailable), ShadowToast.getTextOfLatestToast())
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun browserAndDevicePolicyFailuresAreRecoverable() {
        val controller = Robolectric.buildActivity(DirectoryActivity::class.java).setup()
        val activity = controller.get()
        try {
            activity.missingBrowser = true
            assertFalse(ExternalNumberDirectory.open(activity, "4165550199", ExternalNumberDirectory.TRUECALLER))
            assertEquals(activity.getString(R.string.lookup_no_browser), ShadowToast.getTextOfLatestToast())
            activity.missingBrowser = false
            activity.denied = true
            assertFalse(ExternalNumberDirectory.open(activity, "4165550199", ExternalNumberDirectory.TRUECALLER))
            assertEquals(activity.getString(R.string.number_directory_open_failed), ShadowToast.getTextOfLatestToast())
        } finally { controller.pause().stop().destroy() }
    }
}
