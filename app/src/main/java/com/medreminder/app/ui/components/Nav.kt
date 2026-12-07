package com.medreminder.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Size

enum class Tab(val label: Int, val icon: ImageVector, val iconSelected: ImageVector) {
    Today(R.string.tab_today, Icons.Outlined.Today, Icons.Filled.Today),
    Record(R.string.tab_record, Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    Health(R.string.tab_health, Icons.Outlined.FavoriteBorder, Icons.Filled.Favorite),
    Care(R.string.tab_care, Icons.Outlined.Group, Icons.Filled.Group),
}

/** Five slots like the sample: Today · Record · (+) · Health · Care. Selected = accent + filled icon. */
@Composable
fun AppBottomNav(selected: Tab, onSelect: (Tab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Surface(color = c.surface, modifier = modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider(color = c.border, thickness = 1.dp)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().height(Size.bottomNav).padding(horizontal = 8.dp).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NavItem(Tab.Today, selected, onSelect)
                NavItem(Tab.Record, selected, onSelect)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AppIconButton(Icons.Rounded.Add, stringResource(R.string.action_add_medicine), onAdd, style = IconButtonStyle.Filled)
                }
                NavItem(Tab.Health, selected, onSelect)
                NavItem(Tab.Care, selected, onSelect)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(tab: Tab, selected: Tab, onSelect: (Tab) -> Unit) {
    val c = AppTheme.colors
    val isSel = tab == selected
    val color = if (isSel) c.accent else c.textMuted
    Column(
        Modifier.weight(1f).height(Size.bottomNav).selectable(isSel, role = Role.Tab, onClick = { onSelect(tab) }),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(if (isSel) tab.iconSelected else tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(stringResource(tab.label), style = AppTheme.type.labelSm, color = color)
    }
}
