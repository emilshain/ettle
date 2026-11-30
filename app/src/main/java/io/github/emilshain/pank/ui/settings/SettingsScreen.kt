package io.github.emilshain.pank.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emilshain.pank.AppContainer
import io.github.emilshain.pank.data.local.AppearancePalette
import io.github.emilshain.pank.data.local.ThemeChoice
import io.github.emilshain.pank.domain.ServerInstance
import io.github.emilshain.pank.ui.theme.SpliitDimens
import io.github.emilshain.pank.ui.theme.SpliitMotion
import io.github.emilshain.pank.ui.theme.SpliitPalette
import io.github.emilshain.pank.ui.theme.SpliitType
import io.github.emilshain.pank.ui.theme.pressScale
import io.github.emilshain.pank.ui.theme.stackedCardPadding
import io.github.emilshain.pank.ui.theme.stackedCardShape
import kotlinx.coroutines.launch

/** Which page of the settings the screen is showing. Nested pages are one level deep. */
private enum class SettingsPage { Root, Appearance, Server }

/**
 * The app's settings, in the shape ArchiveTune's are: a title, then groups of cards where the
 * cards in a group touch and share small corners, and a tap rounds the whole card out.
 *
 * Every row is a card of the same stack rather than a line inside one card, so the pressed row
 * can claim all four of its corners — a row inside a shared surface cannot do that without
 * cutting a hole in the surface around it.
 */
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    var page by remember { mutableStateOf(SettingsPage.Root) }

    BackHandler(enabled = page != SettingsPage.Root) { page = SettingsPage.Root }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            // A page of settings is a page, so it pushes in from the edge and the one behind it
            // leaves the other way, as a stack does. A crossfade read as a flicker: both pages
            // were half-drawn for the length of the animation, and a list scrolling under a
            // fading copy of itself looks broken.
            val forward = targetState != SettingsPage.Root
            SpliitMotion.pageEnter(forward) togetherWith SpliitMotion.pageExit(forward)
        },
        label = "settings page",
    ) { current ->
        when (current) {
            SettingsPage.Root -> SettingsPage(
                title = "Settings",
                onBack = onBack,
                onOpenAppearance = { page = SettingsPage.Appearance },
                onOpenServer = { page = SettingsPage.Server },
                container = container,
            )

            SettingsPage.Appearance -> AppearancePage(
                container = container,
                onBack = { page = SettingsPage.Root },
            )

            SettingsPage.Server -> ServerPage(
                container = container,
                onBack = { page = SettingsPage.Root },
            )
        }
    }
}

@Composable
private fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenServer: () -> Unit,
    container: AppContainer,
) {
    val theme by container.appearance.theme.collectAsState(initial = ThemeChoice.System)
    val palette by container.appearance.palette.collectAsState(initial = AppearancePalette.Spliit)

    SettingsScaffold(title = title, onBack = onBack) {
        SettingsSection("Appearance") {
            SettingsRow(
                first = true,
                last = false,
                icon = Icons.Outlined.DarkMode,
                title = "Theme",
                subtitle = theme.label(),
                onClick = onOpenAppearance,
            )
            SettingsRow(
                first = false,
                last = true,
                icon = Icons.Outlined.Palette,
                title = "Colour",
                subtitle = palette.label(),
                onClick = onOpenAppearance,
            )
        }

        SettingsSection("Server") {
            SettingsRow(
                first = true,
                last = true,
                icon = Icons.Outlined.Storage,
                title = "Default server",
                subtitle = ServerInstance.DEFAULT_BASE_URL.removePrefix("https://")
                    .removePrefix("http://"),
                onClick = onOpenServer,
            )
        }

        SettingsSection("About") {
            SettingsRow(
                first = true,
                last = true,
                icon = Icons.Outlined.Info,
                title = "Pank",
                subtitle = "A Spliit client for Android",
            )
        }
    }
}

@Composable
private fun AppearancePage(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val theme by container.appearance.theme.collectAsState(initial = ThemeChoice.System)
    val dynamicColor by container.appearance.dynamicColor.collectAsState(initial = true)
    val palette by container.appearance.palette.collectAsState(initial = AppearancePalette.Spliit)
    val offersDynamicColor = SpliitPalette.supportsDynamicColor

    SettingsScaffold(title = "Appearance", onBack = onBack) {
        SettingsSection("Theme") {
            ThemeChoice.entries.forEachIndexed { index, option ->
                SettingsRow(
                    first = index == 0,
                    last = index == ThemeChoice.entries.lastIndex,
                    title = option.label(),
                    selected = option == theme,
                    onClick = { scope.launch { container.appearance.setTheme(option) } },
                )
            }
        }

        if (offersDynamicColor) {
            SettingsSection("Wallpaper") {
                SettingsRow(
                    first = true,
                    last = true,
                    title = "Use my wallpaper's colours",
                    subtitle = "Match the phone's palette instead of a template",
                    onClick = {
                        scope.launch { container.appearance.setDynamicColor(!dynamicColor) }
                    },
                    trailing = {
                        Switch(
                            checked = dynamicColor,
                            onCheckedChange = { enabled ->
                                scope.launch { container.appearance.setDynamicColor(enabled) }
                            },
                        )
                    },
                )
            }
        }

        SettingsSection("Colour template") {
            AppearancePalette.entries.forEachIndexed { index, option ->
                SettingsRow(
                    first = index == 0,
                    last = index == AppearancePalette.entries.lastIndex,
                    title = option.label(),
                    selected = option == palette,
                    onClick = { scope.launch { container.appearance.setPalette(option) } },
                )
            }
        }
    }
}

@Composable
private fun ServerPage(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val baseUrl by container.serverSettings.baseUrl.collectAsState(
        initial = ServerInstance.DEFAULT_BASE_URL,
    )

    SettingsScaffold(title = "Server", onBack = onBack) {
        SettingsSection("Default server") {
            SettingsRow(
                first = true,
                last = true,
                title = baseUrl.removePrefix("https://").removePrefix("http://"),
                subtitle = "New groups are created here unless another server is picked",
                selected = true,
            )
        }

        Text(
            text = "A group stays on the server it was created on. Groups from different " +
                "Spliit servers sit in the same list.",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = SpliitDimens.SectionLabelStart,
                end = SpliitDimens.SectionLabelStart,
                top = SpliitDimens.Space100,
            ),
        )

        if (baseUrl != ServerInstance.DEFAULT_BASE_URL) {
            SettingsSection(null) {
                SettingsRow(
                    first = true,
                    last = true,
                    title = "Use spliit.app",
                    onClick = { scope.launch { container.serverSettings.reset() } },
                )
            }
        }
    }
}

@Composable
private fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = title,
                style = SpliitType.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = SpliitDimens.Space400),
        ) {
            content()
        }
    }
}

/** A titled group: the label, then the cards that belong to it, touching. */
@Composable
private fun SettingsSection(
    title: String?,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                style = SpliitType.SectionHeader,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = SpliitDimens.SectionLabelStart,
                    end = SpliitDimens.SectionLabelStart,
                    top = SpliitDimens.Space250,
                    bottom = SpliitDimens.Space100,
                ),
            )
        } else {
            Spacer(modifier = Modifier.height(SpliitDimens.Space200))
        }
        content()
    }
}

/**
 * One card in a group. Pressed, it rounds out to the same corner on all four sides — the move
 * the reference app's settings rows make — and settles back into the stack when let go.
 */
@Composable
private fun SettingsRow(
    first: Boolean,
    last: Boolean,
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape: RoundedCornerShape = stackedCardShape(first = first, last = last, pressed = pressed)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .stackedCardPadding(first)
            .pressScale(interaction, pressedScale = 0.985f)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SpliitDimens.RowPaddingHorizontal,
                    vertical = SpliitDimens.RowPaddingVertical,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpliitDimens.Space150),
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(SpliitDimens.TileCorner))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = SpliitType.RowTitle)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = SpliitType.Secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when {
                trailing != null -> trailing()
                selected && onClick != null -> Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                )

                onClick != null -> Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                selected -> Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun ThemeChoice.label(): String = when (this) {
    ThemeChoice.System -> "Follow the phone"
    ThemeChoice.Light -> "Light"
    ThemeChoice.Dark -> "Dark"
}

private fun AppearancePalette.label(): String = when (this) {
    AppearancePalette.Spliit -> "Spliit"
    AppearancePalette.Iris -> "Iris"
    AppearancePalette.Lagoon -> "Lagoon"
    AppearancePalette.Ember -> "Ember"
    AppearancePalette.Meadow -> "Meadow"
}
