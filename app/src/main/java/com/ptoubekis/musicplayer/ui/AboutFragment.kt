package com.ptoubekis.musicplayer.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import com.ptoubekis.musicplayer.BuildConfig
import com.ptoubekis.musicplayer.R

/**
 * Shows the name and version of the app, and opens its licenses.
 */
class AboutFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_about, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().addMenuProvider(
            EmptyMenuProvider, viewLifecycleOwner, Lifecycle.State.RESUMED
        )

        // Toolbar. The destination has no label, so the title is set here.
        val toolbar = view.findViewById<Toolbar>(R.id.toolbar)
        Toolbars.setUp(this, toolbar, findNavController(), R.id.mainFragment)
        toolbar.setTitle(R.string.about)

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

        view.findViewById<TextView>(R.id.text_version).text =
            getString(R.string.about_version, BuildConfig.VERSION_NAME)
        view.findViewById<View>(R.id.text_licenses).setOnClickListener { openLicenses() }
    }

    private fun openLicenses() {
        val navController = findNavController()
        // Ignore a repeated click while the licenses are opening
        if (navController.currentDestination?.id == R.id.aboutFragment) {
            navController.navigate(R.id.action_aboutFragment_to_licensesFragment)
        }
    }
}
