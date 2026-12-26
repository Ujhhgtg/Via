package dev.ujhhgtg.via.browser

import android.content.DialogInterface
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.ui.dialog.ViaDialogFragment

/** HTTP Basic/Digest authentication sign-in dialog. */
class HttpAuthDialogFragment : ViaDialogFragment() {
    private lateinit var username: EditText
    private lateinit var password: EditText
    private var answer: Bundle = Bundle()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.password_auth_dialog, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        dialog?.setCanceledOnTouchOutside(false)
        username = view.findViewById<EditText>(R.id.auth_username).apply { setAutofillHints(View.AUTOFILL_HINT_USERNAME) }
        password = view.findViewById<EditText>(R.id.auth_password).apply {
            setAutofillHints(View.AUTOFILL_HINT_PASSWORD)
            inputType = 524417
            if (Build.VERSION.SDK_INT >= 35) isLocalePreferredLineHeightForMinimumUsed = false
        }
        applyFont(view)
        view.findViewById<View>(R.id.auth_cancel).setOnClickListener { answer = Bundle(); dismiss() }
        view.findViewById<View>(R.id.auth_ok).setOnClickListener {
            answer = Bundle().apply {
                putString("username", username.text.toString().trim())
                putString("password", password.text.toString().trim())
            }
            dismiss()
        }
    }

    private fun applyFont(view: View) {
        if (view is TextView) view.typeface = Typeface.create(BrowserPreferences(requireContext()).selectedTypeface(), view.typeface?.style ?: Typeface.NORMAL)
        if (view is ViewGroup) for (index in 0 until view.childCount) applyFont(view.getChildAt(index))
    }

    override fun onDismiss(dialog: DialogInterface) {
        parentFragmentManager.setFragmentResult(RESULT, answer)
        super.onDismiss(dialog)
    }

    companion object {
        const val RESULT = "http_auth_result"
        fun newInstance() = HttpAuthDialogFragment()
    }
}
