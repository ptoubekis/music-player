package com.ptoubekis.musicplayer.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.widget.Toolbar
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import com.ptoubekis.musicplayer.AppContainer
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.data.ThemeMode

/**
 * The settings of the app.
 */
class SettingsFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_settings, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().addMenuProvider(
            EmptyMenuProvider, viewLifecycleOwner, Lifecycle.State.RESUMED
        )

        // Toolbar. The destination has no label, so the title is set here.
        val toolbar = view.findViewById<Toolbar>(R.id.toolbar)
        Toolbars.setUp(this, toolbar, findNavController(), R.id.mainFragment)
        toolbar.setTitle(R.string.action_settings)

        // The app bar handles the top inset. Margins rather than padding, so that the content
        // is not drawn behind the system bars while scrolling.
        val insetsMask =
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        val bodyLayout = view.findViewById<View>(R.id.layout_body)
        ViewCompat.setOnApplyWindowInsetsListener(bodyLayout) { v, windowInsets ->
            val insets = windowInsets.getInsets(insetsMask)
            v.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                leftMargin = insets.left
                rightMargin = insets.right
                bottomMargin = insets.bottom
            }
            windowInsets.inset(insets.left, 0, insets.right, insets.bottom)
        }

        // Theme. The activity is recreated when it changes, unless the new theme looks the same,
        // e.g. from light to system in light mode, so the value is also updated by the dialog.
        showTheme(AppContainer.from(requireContext()).settingsRepository.themeMode)
        view.findViewById<View>(R.id.layout_theme).setOnClickListener { ThemeDialog.show(this) }
        ThemeDialog.setOnThemeChangedListener(this) { theme -> showTheme(theme) }

        // About
        val aboutText = view.findViewById<TextView>(R.id.text_about)
        aboutText.text = getString(R.string.about_app, getString(R.string.app_name))
        aboutText.setOnClickListener { openAbout() }
    }

    private fun openAbout() {
        val navController = findNavController()
        // Ignore a repeated click while the about page is opening
        if (navController.currentDestination?.id == R.id.settingsFragment) {
            navController.navigate(R.id.action_settingsFragment_to_aboutFragment)
        }
    }

    private fun showTheme(theme: ThemeMode) {
        requireView().findViewById<TextView>(R.id.text_theme).setText(themeName(theme))
    }

    companion object {
        @StringRes
        fun themeName(theme: ThemeMode): Int = when (theme) {
            ThemeMode.SYSTEM -> R.string.theme_system
            ThemeMode.LIGHT -> R.string.theme_light
            ThemeMode.DARK -> R.string.theme_dark
        }
    }
}
