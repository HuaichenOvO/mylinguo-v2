package com.kytech.mylinguo.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.kytech.mylinguo.R
import com.kytech.mylinguo.core.theme.Mylinguov2Theme

class HomeFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(requireContext()).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            Mylinguov2Theme {
                HomeScreen(
                    onOpenWordBook = {
                        findNavController().navigate(
                            HomeFragmentDirections.actionHomeFragmentToWordBookListFragment(),
                        )
                    },
                )
            }
        }
    }
}

@Composable
internal fun HomeScreen(onOpenWordBook: () -> Unit) {
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.entries.forEach { destination ->
                item(
                    icon = {
                        Icon(
                            painterResource(destination.icon),
                            contentDescription = stringResource(destination.label),
                        )
                    },
                    label = { Text(stringResource(destination.label)) },
                    selected = destination == AppDestinations.HOME,
                    onClick = {
                        when (destination) {
                            AppDestinations.HOME,
                            AppDestinations.EXPLORE,
                            AppDestinations.ME -> Unit

                            AppDestinations.WORD_STUDY -> onOpenWordBook()
                        }
                    },
                )
            }
        },
    ) {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.home_message))
            }
        }
    }
}

@PreviewScreenSizes
@Composable
private fun HomeScreenPreview() {
    Mylinguov2Theme {
        HomeScreen(onOpenWordBook = {})
    }
}
