package com.ptoubekis.musicplayer.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.appcompat.widget.Toolbar
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import com.ptoubekis.musicplayer.R

/**
 * Shows the text of a license bundled in res/raw: the GPL, under which the app is licensed, or the
 * Apache License 2.0, which the app has to include with its libraries.
 */
class LicenseFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_license, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().addMenuProvider(
            EmptyMenuProvider, viewLifecycleOwner, Lifecycle.State.RESUMED
        )

        // Toolbar. The destination has no label, so the title is set here.
        val toolbar = view.findViewById<Toolbar>(R.id.toolbar)
        Toolbars.setUp(this, toolbar, findNavController(), R.id.mainFragment)
        val args = requireArguments()
        toolbar.setTitle(args.getInt(TITLE_ID_KEY))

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

        val text = resources.openRawResource(args.getInt(TEXT_ID_KEY))
            .bufferedReader()
            .use { it.readText() }
        view.findViewById<TextView>(R.id.text_license).text = reflow(text)
    }

    companion object {
        private const val TITLE_ID_KEY = "titleId"
        private const val TEXT_ID_KEY = "textId"

        /**
         * Opens the license with the given title and text from the licenses screen. A repeated click
         * while a license is opening is ignored.
         */
        fun open(fragment: Fragment, @StringRes titleId: Int, @RawRes textId: Int) {
            val navController = fragment.findNavController()
            if (navController.currentDestination?.id == R.id.licensesFragment) {
                navController.navigate(
                    R.id.action_licensesFragment_to_licenseFragment,
                    bundleOf(TITLE_ID_KEY to titleId, TEXT_ID_KEY to textId)
                )
            }
        }

        /**
         * Joins the lines of each paragraph of [text], which is wrapped at 80 columns, so that it
         * wraps to the width of the screen instead. Paragraphs are separated by blank lines.
         */
        internal fun reflow(text: String): String = text
            .split(Regex("\\n\\s*\\n"))
            .map { paragraph -> paragraph.trim().split(Regex("\\s+")).joinToString(" ") }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
    }
}
