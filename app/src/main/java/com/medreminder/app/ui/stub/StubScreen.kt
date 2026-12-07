package com.medreminder.app.ui.stub

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.medreminder.app.R
import com.medreminder.app.ui.components.EmptyState
import com.medreminder.app.ui.components.ScreenHeader
import com.medreminder.app.ui.components.Tab
import com.medreminder.app.ui.theme.Space

/** Placeholder for tabs built in later milestones (Record S12, Health S13, Care S17). */
@Composable
fun StubScreen(tab: Tab) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = Space[4])) {
        ScreenHeader(stringResource(tab.label))
        EmptyState(Icons.Outlined.Construction, stringResource(R.string.stub_title), stringResource(R.string.stub_body))
    }
}
