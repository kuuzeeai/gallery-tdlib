package com.fibelatti.photowidget.configure

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fibelatti.photowidget.R
import com.fibelatti.ui.component.AutoSizeText
import com.fibelatti.ui.preview.PreviewLocales
import com.fibelatti.ui.preview.PreviewThemesAndColors
import com.fibelatti.ui.theme.ExtendedTheme

enum class ConfigureTab(
    @StringRes val title: Int,
) {

    CONTENT(title = R.string.photo_widget_configure_tab_content),
    APPEARANCE(title = R.string.photo_widget_configure_tab_appearance),
    TEXT(title = R.string.photo_widget_configure_tab_text),
    BEHAVIOR(title = R.string.photo_widget_configure_tab_behavior),
    SCREEN_SAVER(title = R.string.screen_saver_settings_title),
}

@Composable
inline fun ConfigureTabs(
    tabs: List<ConfigureTab>,
    modifier: Modifier = Modifier,
    tabHeight: Dp = 48.dp,
    tabContent: @Composable (ConfigureTab) -> Unit,
) {
    var selectedTab: ConfigureTab by rememberSaveable { mutableStateOf(ConfigureTab.CONTENT) }
    // The restored tab may not be available yet, e.g. the screen saver tab before the widget loads
    val currentTab: ConfigureTab = if (selectedTab in tabs) selectedTab else tabs.first()

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Pastillas como los filtros de Gallery
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEach { tab ->
                FilterChip(
                    selected = currentTab == tab,
                    onClick = { selectedTab = tab },
                    modifier = Modifier.height(tabHeight - 8.dp),
                    shape = CircleShape,
                    label = { Text(text = stringResource(tab.title), maxLines = 1) },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            tabContent(currentTab)
        }
    }
}

// region Previews
@Composable
@PreviewThemesAndColors
@PreviewLocales
private fun ConfigureTabsPreview() {
    ExtendedTheme {
        ConfigureTabs(
            tabs = ConfigureTab.entries,
            modifier = Modifier.systemBarsPadding(),
            tabContent = {},
        )
    }
}
// endregion Previews
