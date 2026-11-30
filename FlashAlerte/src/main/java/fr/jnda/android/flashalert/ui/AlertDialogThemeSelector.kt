package fr.jnda.android.flashalert.ui

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.core.content.edit
import androidx.fragment.app.DialogFragment
import androidx.preference.PreferenceManager
import fr.jnda.android.flashalert.R
import fr.jnda.android.flashalert.tools.ThemeSelector


class AlertDialogThemeSelector : DialogFragment() {

    private var listener: OnDialogCloseListener? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return activity?.let { mActivity ->
            val builder = MaterialAlertDialogBuilder(mActivity)
            val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(mActivity)
            val savedTheme = sharedPreferences.getInt("settings_theme", 2)
            val selected = if (savedTheme in 0..2) savedTheme else 2
            builder.apply {
                setTitle(R.string.theme_dialog_title)
                setSingleChoiceItems(R.array.theme, selected) { _, which ->
                    val fm = parentFragmentManager
                    val closeListener = listener
                    sharedPreferences.edit {
                        putInt("settings_theme", which)
                    }
                    // Dismiss and remove from FragmentManager before theme recreation so the dialog does not reopen.
                    dismissAllowingStateLoss()
                    fm.executePendingTransactions()
                    ThemeSelector.changeTheme(which)
                    closeListener?.onDialogClose()
                }
                setNegativeButton(R.string.cancel, null)
            }
            isCancelable = true
            builder.create()
        } ?: throw IllegalStateException("Activity cannot be null")
    }

    fun addDialogCloseListener(listerner: OnDialogCloseListener) {
        this.listener = listerner
    }
}