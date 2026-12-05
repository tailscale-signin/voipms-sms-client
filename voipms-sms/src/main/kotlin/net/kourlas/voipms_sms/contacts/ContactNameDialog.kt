package net.kourlas.voipms_sms.contacts

import android.os.Build
import android.text.InputFilter
import android.text.InputType
import android.graphics.Typeface
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.view.ViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.kourlas.voipms_sms.R
import net.kourlas.voipms_sms.lookup.ExternalNumberDirectory
import net.kourlas.voipms_sms.lookup.NumberOrigin
import net.kourlas.voipms_sms.lookup.OnlineNumberLookup
import net.kourlas.voipms_sms.lookup.ReportedNumbers
import net.kourlas.voipms_sms.lookup.WikidataDirectory
import net.kourlas.voipms_sms.preferences.currentDirectoryAccountGeneration
import net.kourlas.voipms_sms.utils.getContactName
import net.kourlas.voipms_sms.utils.getFormattedPhoneNumber

/** The same card is opened from the inbox portrait and each incoming message portrait. */
internal object ContactNameDialog {
    fun show(activity: AppCompatActivity, raw: String, onSaved: () -> Unit): AlertDialog? {
        if (activity.isFinishing || activity.isDestroyed) return null
        val number = LocalContacts.number(raw) ?: return null
        val canonical = WikidataDirectory.number(raw)
        val generation = currentDirectoryAccountGeneration(activity)
        val builder = AlertDialog.Builder(activity)
        val context = builder.context
        val margin = activity.resources.getDimensionPixelSize(R.dimen.double_margin)
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(margin, 0, margin, margin)
            isFocusableInTouchMode = true
        }
        fun text(value: CharSequence, heading: Boolean = false) = AppCompatTextView(context).apply {
            text = value
            setPadding(0, margin / 2, 0, margin / 4)
            if (heading) {
                setTypeface(typeface, Typeface.BOLD)
                ViewCompat.setAccessibilityHeading(this, true)
            }
            panel.addView(this, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        text(getFormattedPhoneNumber(raw)).setTextIsSelectable(true)
        val nameLabel = text(activity.getString(R.string.local_contact_title), heading = true)
        val field = AppCompatEditText(context).apply {
            id = R.id.local_contact_name_input
            setSingleLine()
            hint = activity.getString(R.string.local_contact_title)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME or
                InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(InputFilter.LengthFilter(LocalContacts.MAX_NAME))
            imeOptions = EditorInfo.IME_ACTION_DONE
            if (Build.VERSION.SDK_INT >= 26) {
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                imeOptions = imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            }
            isSaveEnabled = false
        }
        nameLabel.labelFor = field.id
        panel.addView(field)
        text(activity.getString(R.string.contact_details_name_note))
        val origin = text(activity.getString(R.string.contact_details_loading)).apply {
            id = R.id.contact_details_origin
        }
        val reports = text("").apply { visibility = View.GONE; id = R.id.contact_details_reports }
        text(activity.getString(R.string.contact_details_online), heading = true)
        val details = text(OnlineNumberLookup.details(activity, raw)).apply {
            id = R.id.contact_details_results
            setTextIsSelectable(true)
        }
        fun action(label: String, click: () -> Unit) = AppCompatButton(context).apply {
            text = label
            isAllCaps = false
            setOnClickListener { click() }
            panel.addView(this, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val useName = action(activity.getString(R.string.contact_details_use_name)) {
            OnlineNumberLookup.suggestedName(activity, raw)?.let {
                field.setText(it)
                field.setSelection(field.length())
                field.requestFocus()
            }
        }.apply { visibility = View.GONE; id = R.id.contact_details_use_name }
        if (canonical != null) {
            action(activity.getString(R.string.contact_details_check)) {
                OnlineNumberLookup.check(activity, raw)
            }.id = R.id.contact_details_check
            text(activity.getString(R.string.contact_details_lookup_note))
            val directories = ExternalNumberDirectory.available(raw)
            if (directories.isNotEmpty()) {
                text(activity.getString(R.string.number_directory_title), heading = true)
                text(activity.getString(R.string.number_directory_disclosure))
                for (directory in directories) {
                    action(activity.getString(R.string.number_directory_copy_open, activity.getString(directory.title))) {
                        ExternalNumberDirectory.open(activity, raw, directory)
                    }.contentDescription = activity.getString(R.string.number_directory_copy_open_description,
                        activity.getString(directory.title))
                }
            }
        }
        val scroll = ScrollView(context).apply { addView(panel) }
        val dialog = builder.setTitle(R.string.contact_details_title).setView(scroll)
            .setPositiveButton(R.string.contact_details_save, null).setNegativeButton(R.string.contact_details_close, null).create()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        // Keep details visible on opening; tapping the name field opens the keyboard.
        @Suppress("DEPRECATION")
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.show()
        panel.requestFocus()
        val ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        ok.isEnabled = false
        var edited = false
        var saving = false
        var saved = false
        var savedName: String? = null
        field.doAfterTextChanged {
            edited = true
            ok.isEnabled = !saving && !it.isNullOrBlank() && it.toString().trim() != savedName
        }
        val host = activity.applicationContext
        val load = activity.lifecycleScope.launch {
            val (existing, area) = withContext(Dispatchers.IO) {
                (LocalContacts.find(host, raw) ?: getContactName(host, raw)) to
                    NumberOrigin.offline(raw, activity.resources.configuration.locales[0])
            }
            if (dialog.isShowing && generation == currentDirectoryAccountGeneration(activity)) {
                if (!saving && !saved) savedName = existing
                if (!edited && existing != null) field.setText(existing)
                origin.text = area?.let { activity.getString(R.string.lookup_offline_region, it) }
                    ?: activity.getString(R.string.contact_details_origin_unknown)
            }
        }
        fun renderLookup() {
            if (generation != currentDirectoryAccountGeneration(activity)) { dialog.dismiss(); return }
            details.text = OnlineNumberLookup.details(activity, raw)
            val suggestion = OnlineNumberLookup.suggestedName(activity, raw)
            useName.visibility = if (suggestion == null) View.GONE else View.VISIBLE
            if (suggestion != null) useName.text = activity.getString(R.string.contact_details_use_listed_name, suggestion)
        }
        var observation: Job? = null
        val lifecycle = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (observation != null || !dialog.isShowing) return
                val job = owner.lifecycleScope.launch(start = CoroutineStart.LAZY) {
                    launch { OnlineNumberLookup.updates.collect { renderLookup() } }
                    launch {
                        ReportedNumbers.revision.collect {
                            val reported = withContext(Dispatchers.IO) { canonical != null && canonical in ReportedNumbers.snapshot(host) }
                            reports.text = activity.getString(R.string.contact_details_fcc_report)
                            reports.visibility = if (reported) View.VISIBLE else View.GONE
                        }
                    }
                    // Expire displayed session results without performing background number lookups.
                    launch { while (true) { delay(30_000L); renderLookup() } }
                }
                // Register before a StateFlow replay can dismiss the card after an account change.
                observation = job
                job.start()
            }
            override fun onStop(owner: LifecycleOwner) {
                observation?.cancel()
                observation = null
            }
            override fun onDestroy(owner: LifecycleOwner) { dialog.dismiss() }
        }
        dialog.setOnDismissListener {
            load.cancel()
            observation?.cancel()
            observation = null
            activity.lifecycle.removeObserver(lifecycle)
        }
        activity.lifecycle.addObserver(lifecycle)
        ok.setOnClickListener {
            if (saving) return@setOnClickListener
            val name = field.text.toString().trim()
            if (!LocalContacts.validateEntry(number, name)) {
                field.error = activity.getString(R.string.local_contact_invalid)
                return@setOnClickListener
            }
            saving = true
            ok.isEnabled = false
            field.isEnabled = false
            useName.isEnabled = false
            activity.lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) { LocalContacts.save(host, number, name) }
                    saved = true
                    savedName = name
                    if (!activity.isFinishing && !activity.isDestroyed &&
                        generation == currentDirectoryAccountGeneration(activity)) {
                        if (dialog.isShowing) {
                            field.setText(name)
                            Toast.makeText(activity, R.string.contact_details_saved, Toast.LENGTH_SHORT).show()
                        }
                        // An accepted save still refreshes the live inbox if the user closed the card.
                        onSaved()
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    if (dialog.isShowing) field.error = activity.getString(R.string.local_contact_error)
                } finally {
                    saving = false
                    if (dialog.isShowing) {
                        field.isEnabled = true
                        useName.isEnabled = true
                        ok.isEnabled = !field.text.isNullOrBlank() && field.text.toString().trim() != savedName
                    }
                }
            }
        }
        field.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE && ok.isEnabled) { ok.performClick(); true } else false
        }
        return dialog
    }
}
