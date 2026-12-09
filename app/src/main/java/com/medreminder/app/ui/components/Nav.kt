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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Person
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import com.medreminder.app.R
import com.medreminder.app.ui.theme.AppTheme
import com.medreminder.app.ui.theme.Size

enum class Tab(val label: Int, val icon: ImageVector, val iconSelected: ImageVector) {
    Today(R.string.tab_today, Icons.Outlined.Today, Icons.Filled.Today),
    Meds(R.string.tab_meds, MedIcons.Capsule, MedIcons.CapsuleFilled),
    Record(R.string.tab_record, Icons.Outlined.BarChart, Icons.Filled.BarChart),
    Health(R.string.tab_health, Icons.Outlined.FavoriteBorder, Icons.Filled.Favorite),
    Care(R.string.tab_me, Icons.Outlined.Person, Icons.Filled.Person),
}

/** Five tabs: Today · Meds · Progress · Health · Me. Selected = accent + filled icon on a soft pill. */
@Composable
fun AppBottomNav(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    // Floating frosted pill over the page background, like a dock.
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.fillMaxWidth().background(c.bg).navigationBarsPadding().padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 10.dp)) {
        Surface(color = androidx.compose.ui.graphics.lerp(c.surface, c.accentSoft, if (c.isDark) 0.35f else 0.55f), shape = shape,
            modifier = Modifier.fillMaxWidth().softShadow(shape, 14.dp)) {
            Row(
                Modifier.fillMaxWidth().height(Size.bottomNav).padding(horizontal = 2.dp).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tab.entries.forEach { NavItem(it, selected, onSelect) }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(tab: Tab, selected: Tab, onSelect: (Tab) -> Unit) {
    val c = AppTheme.colors
    val isSel = tab == selected
    val color = if (isSel) c.accent else c.textMuted
    Box(Modifier.weight(1f).height(Size.bottomNav).selectable(isSel, role = Role.Tab, onClick = { onSelect(tab) }), contentAlignment = Alignment.Center) {
        Column(
            Modifier.background(if (isSel) c.surface else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(12.dp))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(if (isSel) tab.iconSelected else tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            Text(stringResource(tab.label), style = AppTheme.type.labelSm.copy(fontSize = 11.sp), color = color, maxLines = 1, softWrap = false)
        }
    }
}
