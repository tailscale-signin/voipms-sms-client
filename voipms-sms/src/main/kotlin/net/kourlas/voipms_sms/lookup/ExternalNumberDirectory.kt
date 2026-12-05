package net.kourlas.voipms_sms.lookup

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.PersistableBundle
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import net.kourlas.voipms_sms.R

/** Public search pages. Opening one never requests or imports directory data in the app. */
internal enum class ExternalNumberDirectory(@param:StringRes val title: Int, val url: String) {
    TRUECALLER(R.string.number_directory_truecaller, "https://www.truecaller.com/reverse-phone-number-lookup"),
    YELLOW_PAGES(R.string.number_directory_yellow_pages, "https://www.yellowpages.ca/search/reverse.html"),
    CANADA411(R.string.number_directory_canada411, "https://www.canada411.ca/search/reverse.html"),
    WHITEPAGES(R.string.number_directory_whitepages, "https://www.whitepages.com/");

    fun supports(region: String?): Boolean = when (this) {
        TRUECALLER -> true
        YELLOW_PAGES, CANADA411 -> region == "CA"
        WHITEPAGES -> region == "US"
    }

    companion object {
        fun available(raw: String): List<ExternalNumberDirectory> {
            val number = WikidataDirectory.number(raw) ?: return emptyList()
            val region = CallerSource.region(number)
            return entries.filter { it.supports(region) }
        }

        /** The caller labels this action as copy-and-open before the user selects it. */
        fun open(activity: AppCompatActivity, raw: String, source: ExternalNumberDirectory): Boolean {
            val number = WikidataDirectory.number(raw)
            if (number == null || !source.supports(CallerSource.region(number))) {
                Toast.makeText(activity, R.string.number_directory_unavailable, Toast.LENGTH_LONG).show()
                return false
            }
            val clipboard = activity.getSystemService(ClipboardManager::class.java)
            if (clipboard == null) {
                Toast.makeText(activity, R.string.number_directory_open_failed, Toast.LENGTH_LONG).show()
                return false
            }
            return try {
                // North American directory forms ask for ten national digits.
                val clipboardNumber = if (source != TRUECALLER && number.startsWith("+1") && number.length == 12) {
                    number.drop(2)
                } else number
                val clip = ClipData.newPlainText(
                    activity.getString(R.string.conversation_contact_clipboard_description), clipboardNumber
                )
                clip.description.extras = PersistableBundle().apply {
                    putBoolean("android.content.extra.IS_SENSITIVE", true)
                }
                clipboard.setPrimaryClip(clip)
                // The selected number stays on the clipboard, never in a URL, extra or referrer.
                activity.startActivity(Intent(Intent.ACTION_VIEW, source.url.toUri())
                    .addCategory(Intent.CATEGORY_BROWSABLE))
                true
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(activity, R.string.lookup_no_browser, Toast.LENGTH_LONG).show()
                false
            } catch (_: SecurityException) {
                Toast.makeText(activity, R.string.number_directory_open_failed, Toast.LENGTH_LONG).show()
                false
            }
        }
    }
}
