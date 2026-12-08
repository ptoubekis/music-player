package com.ptoubekis.musicplayer.ui

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AppCompatDialogFragment
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ptoubekis.musicplayer.AppContainer
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.data.ThemeMode

/**
 * Lets the user choose the theme of the app. The theme is stored and applied by the dialog, and
 * the parent fragment is notified with a fragment result.
 */
class ThemeDialog : AppCompatDialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val settingsRepository = AppContainer.from(requireContext()).settingsRepository
        val themes = ThemeMode.entries
        val names = themes.map { getString(SettingsFragment.themeName(it)) }.toTypedArray()
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.theme)
            .setSingleChoiceItems(names, themes.indexOf(settingsRepository.themeMode)) { _, which ->
                val theme = themes[which]
                // Before the theme is applied, so that the dialog is not restored when the
                // activity is recreated
                parentFragmentManager.setFragmentResult(REQUEST_THEME, Bundle().apply {
                    putString(ARG_THEME, theme.key)
                })
                dismiss()
                settingsRepository.themeMode = theme
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
    }

    companion object {
        private const val TAG = "ThemeDialog"
        private const val REQUEST_THEME = "ThemeDialog.theme"
        private const val ARG_THEME = "theme"

        /** Shows the dialog as a child of [parent], unless it is already shown. */
        fun show(parent: Fragment) {
            val fragmentManager = parent.childFragmentManager
            if (fragmentManager.findFragmentByTag(TAG) == null) {
                ThemeDialog().show(fragmentManager, TAG)
            }
        }

        /** Sets the listener of the theme chosen in a dialog shown as a child of [parent]. */
        fun setOnThemeChangedListener(parent: Fragment, listener: (ThemeMode) -> Unit) {
            parent.childFragmentManager.setFragmentResultListener(
                REQUEST_THEME, parent.viewLifecycleOwner
            ) { _, result -> listener(ThemeMode.fromKey(result.getString(ARG_THEME))) }
        }
    }
}
