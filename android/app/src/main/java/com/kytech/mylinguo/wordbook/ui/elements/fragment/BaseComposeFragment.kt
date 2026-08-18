package com.kytech.mylinguo.wordbook.ui.elements.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.kytech.mylinguo.core.theme.Mylinguov2Theme

abstract class BaseComposeFragment : Fragment() {
    @Composable
    protected abstract fun FragmentContent()

    final override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            Mylinguov2Theme {
                FragmentContent()
            }
        }
    }

    protected fun navigateBack() {
        findNavController().navigateUp()
    }
}
