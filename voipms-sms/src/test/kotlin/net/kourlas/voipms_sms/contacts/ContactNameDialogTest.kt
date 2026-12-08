package net.kourlas.voipms_sms.contacts

import android.app.Application
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import net.kourlas.voipms_sms.R
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class ContactNameDialogTest {
    class CardActivity : AppCompatActivity() {
        override fun onCreate(savedInstanceState: Bundle?) {
            setTheme(androidx.appcompat.R.style.Theme_AppCompat)
            super.onCreate(savedInstanceState)
        }
    }

    @Test fun portraitCardCombinesQuickNamingWithUnqueriedNumberDetailsAndCanadianDirectories() {
        val controller = Robolectric.buildActivity(CardActivity::class.java).setup()
        val activity = controller.get()
        try {
            val dialog = requireNotNull(ContactNameDialog.show(activity, "4165550199") {})
            assertNotNull(dialog.findViewById<EditText>(R.id.local_contact_name_input))
            assertEquals(activity.getString(R.string.contact_details_not_checked),
                dialog.findViewById<TextView>(R.id.contact_details_results)!!.text.toString())
            assertNotNull(dialog.findViewById<View>(R.id.contact_details_check))
            val labels = textLabels(dialog.window!!.decorView)
            for (brand in listOf(R.string.number_directory_truecaller, R.string.number_directory_yellow_pages,
                    R.string.number_directory_canada411)) {
                assertTrue(activity.getString(R.string.number_directory_copy_open, activity.getString(brand)) in labels)
            }
            assertFalse(activity.getString(R.string.number_directory_copy_open,
                activity.getString(R.string.number_directory_whitepages)) in labels)
            assertNull(shadowOf(activity).nextStartedActivity)
            dialog.dismiss()
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun shortCodesKeepNameEditingWithoutOfferingUnrelatedOnlineLookup() {
        val controller = Robolectric.buildActivity(CardActivity::class.java).setup()
        val activity = controller.get()
        try {
            val dialog = requireNotNull(ContactNameDialog.show(activity, "12345") {})
            assertEquals(activity.getString(R.string.contact_details_short_number),
                dialog.findViewById<TextView>(R.id.contact_details_results)!!.text.toString())
            assertNull(dialog.findViewById<View>(R.id.contact_details_check))
            val field = requireNotNull(dialog.findViewById<EditText>(R.id.local_contact_name_input))
            val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            assertFalse(save.isEnabled)
            field.setText("Verification service")
            assertTrue(save.isEnabled)
            field.setText("Invalid\u202ename")
            save.performClick()
            assertNotNull(field.error)
            assertTrue(dialog.isShowing)
            dialog.dismiss()
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun closingTheHostClosesTheContactCard() {
        val controller = Robolectric.buildActivity(CardActivity::class.java).setup()
        val dialog = requireNotNull(ContactNameDialog.show(controller.get(), "4165550199") {})
        assertTrue(dialog.isShowing)
        controller.pause().stop().destroy()
        assertFalse(dialog.isShowing)
    }

    @Test fun contactDetailsPauseWithTheHostResumeOnceAndStopAfterDismissal() {
        val controller = Robolectric.buildActivity(CardActivity::class.java).setup()
        val activity = controller.get()
        val main = shadowOf(Looper.getMainLooper())
        try {
            val dialog = requireNotNull(ContactNameDialog.show(activity, "12345") {})
            val details = requireNotNull(dialog.findViewById<TextView>(R.id.contact_details_results))
            main.idle()
            controller.pause().stop()
            details.text = "Stopped host"
            main.idleFor(Duration.ofSeconds(31))
            assertEquals("Stopped host", details.text.toString())

            controller.restart().start().resume()
            main.idle()
            assertEquals(activity.getString(R.string.contact_details_short_number), details.text.toString())

            dialog.dismiss()
            details.text = "Closed card"
            main.idleFor(Duration.ofSeconds(31))
            assertEquals("Closed card", details.text.toString())
        } finally { controller.pause().stop().destroy() }
    }

    private fun textLabels(view: View): List<String> = buildList {
        if (view is TextView) add(view.text.toString())
        if (view is ViewGroup) for (i in 0 until view.childCount) addAll(textLabels(view.getChildAt(i)))
    }
}
