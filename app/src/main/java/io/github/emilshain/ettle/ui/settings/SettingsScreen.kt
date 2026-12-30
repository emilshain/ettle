package io.github.emilshain.ettle.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.TelephonyManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.emilshain.ettle.AppContainer
import io.github.emilshain.ettle.data.local.AppearancePalette
import io.github.emilshain.ettle.data.local.ThemeChoice
import io.github.emilshain.ettle.data.remote.UpdateCheck
import io.github.emilshain.ettle.domain.Donations
import io.github.emilshain.ettle.domain.ServerInstance
import io.github.emilshain.ettle.ui.theme.flexibleTopBarScrollBehavior
import io.github.emilshain.ettle.ui.theme.PaletteTemplates
import io.github.emilshain.ettle.ui.theme.SpliitDimens
import io.github.emilshain.ettle.ui.theme.SpliitMotion
import io.github.emilshain.ettle.ui.theme.SpliitPalette
import io.github.emilshain.ettle.ui.theme.SpliitType
import io.github.emilshain.ettle.ui.theme.Symbols
import io.github.emilshain.ettle.ui.theme.pressScale
import io.github.emilshain.ettle.ui.theme.stackedCardPadding
import io.github.emilshain.ettle.ui.theme.stackedCardShape
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/** Which page of the settings the screen is showing. Nested pages are one level deep. */
private enum class SettingsPage { Root, Appearance, Server, Donate, About }

/**
 * The app's settings: a title, then groups of cards where the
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
    // Read once, above the pages: the row that opens the donation page and the page itself
    // must agree on which way of donating exists, and neither is worth asking twice.
    val region = rememberDonationRegion()

    BackHandler(enabled = page != SettingsPage.Root) { page = SettingsPage.Root }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            // A page of settings is a page, so it pushes in from the edge and the one behind it
            // leaves the other way, as a stack does. A crossfade read as a flicker: both pages
            // were half-drawn for the length of the animation, and a list scrolling under a
            // fading copy of itself looks broken.
            val forward = targetState != SettingsPage.Root
            SpliitMotion.pageTransform(forward)
        },
        label = "settings page",
    ) { current ->
        when (current) {
            SettingsPage.Root -> SettingsPage(
                title = "Settings",
                onBack = onBack,
                onOpenAppearance = { page = SettingsPage.Appearance },
                onOpenServer = { page = SettingsPage.Server },
                onOpenDonate = { page = SettingsPage.Donate },
                onOpenAbout = { page = SettingsPage.About },
                region = region,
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

            SettingsPage.Donate -> DonatePage(
                region = region,
                onBack = { page = SettingsPage.Root },
            )

            SettingsPage.About -> AboutPage(onBack = { page = SettingsPage.Root })
        }
    }
}

@Composable
private fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenServer: () -> Unit,
    onOpenDonate: () -> Unit,
    onOpenAbout: () -> Unit,
    region: Donations.Region,
    container: AppContainer,
) {
    val theme by container.appearance.theme.collectAsState(initial = ThemeChoice.System)
    val palette by container.appearance.palette.collectAsState(initial = AppearancePalette.Default)
    val autoCheck by container.updates.autoCheck.collectAsState(initial = true)
    val lastCheck by container.updates.lastCheck.collectAsState(initial = 0L)
    val lastUpToDate by container.updates.lastUpToDate.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var checking by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<UpdateCheck?>(null) }

    // Four things to open, and a heading over each of them would be a second name for a row
    // that already has one. The gap between stacks is what tells them apart.
    SettingsScaffold(title = title, onBack = onBack) {
        SettingsSection(null) {
            SettingsRow(
                first = true,
                last = false,
                icon = Symbols.Palette,
                title = "Appearance",
                subtitle = "${theme.label()} · ${palette.label()}",
                onClick = onOpenAppearance,
            )
            SettingsRow(
                first = false,
                last = true,
                icon = Symbols.Storage,
                title = "Default server",
                subtitle = ServerInstance.DEFAULT_BASE_URL.removePrefix("https://")
                    .removePrefix("http://"),
                onClick = onOpenServer,
            )
        }

        SettingsSection(null) {
            SettingsRow(
                first = true,
                last = true,
                icon = Symbols.FavoriteBorder,
                // What the page will offer, said before it is opened: where the phone says
                // India the row is about UPI, everywhere else about Ko-fi, and a phone that
                // will not say gets both.
                title = "Donate",
                subtitle = when (region) {
                    Donations.Region.India -> "Support Ettle over UPI"
                    Donations.Region.Elsewhere -> "Support Ettle on Ko-fi"
                    Donations.Region.Unknown -> "Support Ettle"
                },
                onClick = onOpenDonate,
            )
        }

        SettingsSection(null) {
            SettingsRow(
                first = true,
                last = false,
                icon = Symbols.Download,
                title = "Check for updates",
                subtitle = when {
                    checking -> "Asking GitHub…"
                    outcome is UpdateCheck.Available ->
                        "Version ${(outcome as UpdateCheck.Available).version} is available"
                    outcome is UpdateCheck.UpToDate -> "You're on the latest version"
                    outcome is UpdateCheck.NoReleases -> "No release published yet"
                    outcome is UpdateCheck.Unreachable -> "Couldn't reach GitHub"
                    lastUpToDate && System.currentTimeMillis() - lastCheck < 24L * 60L * 60L * 1000L ->
                        "You're using the latest version"
                    else -> "You have version ${container.appVersion}"
                },
                // A check is an action, so the row takes a spinner while it runs rather than
                // a chevron that promises a page.
                showsChevron = false,
                trailing = if (checking) {
                    { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
                } else {
                    null
                },
                onClick = {
                    if (!checking) {
                        scope.launch {
                            checking = true
                            outcome = container.checkForUpdates()
                            checking = false
                        }
                    }
                },
            )
            SettingsRow(
                first = false,
                last = true,
                icon = Symbols.NewReleases,
                title = "Check automatically",
                subtitle = "Ask GitHub once a day when the app opens",
                onClick = { scope.launch { container.updates.setAutoCheck(!autoCheck) } },
                trailing = {
                    Switch(
                        checked = autoCheck,
                        onCheckedChange = { enabled ->
                            scope.launch { container.updates.setAutoCheck(enabled) }
                        },
                    )
                },
            )
        }
        Text(
            text = if (lastCheck > 0L) {
                "Last checked " + DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM,
                    DateFormat.SHORT,
                ).format(Date(lastCheck))
            } else {
                "Not checked yet"
            },
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = SpliitDimens.ScreenGutter,
                end = SpliitDimens.ScreenGutter,
                top = SpliitDimens.Space100,
            ),
        )

        SettingsSection(null) {
            SettingsRow(
                first = true,
                last = true,
                icon = Symbols.Info,
                title = "About Ettle",
                subtitle = "Version, source and support",
                onClick = onOpenAbout,
            )
        }
    }

    // The answer to a check, said once. Up to date is worth confirming; a newer release gets
    // its page opened here, and the installer is still F-Droid's or the phone's.
    outcome?.let { result ->
        val available = result as? UpdateCheck.Available
        AlertDialog(
            onDismissRequest = { outcome = null },
            icon = { Icon(Symbols.NewReleases, contentDescription = null) },
            title = {
                Text(
                    when {
                        available != null -> "Update available"
                        result is UpdateCheck.UpToDate -> "You're up to date"
                        result is UpdateCheck.NoReleases -> "No release published yet"
                        else -> "Couldn't check for updates"
                    },
                )
            },
            text = {
                Text(
                    when {
                        available != null -> "Ettle ${available.version} is on GitHub. " +
                            "You have ${container.appVersion}."
                        result is UpdateCheck.UpToDate -> "Ettle ${container.appVersion} is the " +
                            "newest version published."
                        result is UpdateCheck.NoReleases -> "This build came from the source. " +
                            "GitHub has no release to compare it with yet."
                        else -> "GitHub didn't answer. Check your connection and try again."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (available != null) openLink(context, available.pageUrl)
                        outcome = null
                    },
                ) {
                    Text(if (available != null) "See release" else "OK")
                }
            },
            dismissButton = if (available != null) {
                { TextButton(onClick = { outcome = null }) { Text("Later") } }
            } else {
                null
            },
        )
    }
}

/** What this app is, and where its code, its bugs and its releases live. */
@Composable
private fun AboutPage(onBack: () -> Unit) {
    val context = LocalContext.current
    // One row per place, once: two links that land in the same place are the same link and are
    // not drawn twice.
    val links = listOf(
        AboutLink(
            "Source code",
            "Read how Ettle is built",
            Symbols.Code,
            Donations.SOURCE_URL,
        ),
        AboutLink(
            "Report an issue",
            "Tell us when something goes wrong",
            Symbols.BugReport,
            Donations.ISSUES_URL,
        ),
        AboutLink(
            "Latest release",
            "See what changed in the newest version",
            Symbols.NewReleases,
            Donations.RELEASES_URL,
        ),
    ).distinctBy { it.url }

    SettingsScaffold(title = "About", onBack = onBack) {
        Text(
            text = "Ettle is a free Spliit client for Android. No ads, no accounts of its own, " +
                "and nothing about you kept on the phone.",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = SpliitDimens.ScreenGutter,
                end = SpliitDimens.ScreenGutter,
                top = SpliitDimens.Space150,
            ),
        )
        SettingsSection(null) {
            links.forEachIndexed { index, link ->
                SettingsRow(
                    first = index == 0,
                    last = index == links.lastIndex,
                    icon = link.icon,
                    title = link.title,
                    subtitle = link.subtitle,
                    onClick = { openLink(context, link.url) },
                )
            }
        }
    }
}

/**
 * Giving the app something back, in the way that suits where the person is.
 *
 * Neither way is shown on its own guesswork: India is UPI, everywhere else is Ko-fi, and a
 * phone that cannot name its country gets both rather than an either-or this app made up.
 */
@Composable
private fun DonatePage(
    region: Donations.Region,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var problem by remember { mutableStateOf<String?>(null) }

    fun open(uri: String) {
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
        }.isSuccess
        problem = if (opened) null else "No app on this phone can open that."
    }

    SettingsScaffold(title = "Donate", onBack = onBack) {
        Text(
            text = "Ettle is free and has no ads, and keeps nothing about you. If it has been " +
                "useful, you can buy it a coffee.",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = SpliitDimens.ScreenGutter,
                end = SpliitDimens.ScreenGutter,
                top = SpliitDimens.Space150,
            ),
        )

        if (Donations.offersUpi(region)) {
            SettingsSection(null) {
                SettingsRow(
                    first = true,
                    last = true,
                    title = "Pay with UPI",
                    subtitle = Donations.UPI_ID,
                    onClick = { open(Donations.upiUri()) },
                )
            }
            Text(
                text = "Opens whichever UPI app is on your phone, with the amount left for you " +
                    "to enter.",
                style = SpliitType.Secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = SpliitDimens.ScreenGutter,
                    end = SpliitDimens.ScreenGutter,
                    top = SpliitDimens.Space100,
                ),
            )
        }

        if (Donations.offersKofi(region)) {
            SettingsSection(null) {
                SettingsRow(
                    first = true,
                    last = true,
                    title = "Buy me a coffee",
                    subtitle = "ko-fi.com/emilshain",
                    onClick = { open(Donations.KOFI_URL) },
                )
            }
        }

        if (problem != null) {
            Text(
                text = problem.orEmpty(),
                style = SpliitType.Secondary,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(
                    start = SpliitDimens.ScreenGutter,
                    end = SpliitDimens.ScreenGutter,
                    top = SpliitDimens.Space100,
                ),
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
    val palette by container.appearance.palette.collectAsState(initial = AppearancePalette.Default)
    val reduceMotion by container.appearance.reduceMotion.collectAsState(initial = false)
    val offersDynamicColor = SpliitPalette.supportsDynamicColor

    SettingsScaffold(title = "Appearance", onBack = onBack) {
        SettingsSection(null) {
            ThemeChoice.entries.forEachIndexed { index, option ->
                SettingsRow(
                    first = index == 0,
                    last = index == ThemeChoice.entries.lastIndex,
                    title = option.label(),
                    selected = option == theme,
                    // A choice, not a doorway: it takes the tick, never a chevron.
                    showsChevron = false,
                    onClick = { scope.launch { container.appearance.setTheme(option) } },
                )
            }
        }

        // The two switches that change how the app behaves rather than what it looks like in
        // one of its colours: where the palette comes from, and how much it moves.
        SettingsSection(null) {
            if (offersDynamicColor) {
                SettingsRow(
                    first = true,
                    last = false,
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
            SettingsRow(
                first = !offersDynamicColor,
                last = true,
                icon = Symbols.Speed,
                title = "Reduce motion",
                subtitle = "Turn off page, list and control animations",
                onClick = {
                    scope.launch { container.appearance.setReduceMotion(!reduceMotion) }
                },
                trailing = {
                    Switch(
                        checked = reduceMotion,
                        onCheckedChange = { enabled ->
                            scope.launch { container.appearance.setReduceMotion(enabled) }
                        },
                    )
                },
            )
        }

        // Templates are colours, so they are picked as colours: a swatch of the palette itself,
        // not a row that happens to be about one. The reference app's picker does the same.
        SettingsSection(null) {
            PaletteSwatches(
                selected = palette,
                onSelect = { option -> scope.launch { container.appearance.setPalette(option) } },
            )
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
    // Everywhere this list already has a group, plus spliit.app — the same list the create form
    // offers, so a self-hosted server is picked here and there the same way.
    var known by remember { mutableStateOf(listOf(ServerInstance.DEFAULT_BASE_URL)) }
    var address by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(baseUrl) { known = container.knownInstances() }

    fun use(url: String) {
        if (isSaving) return
        isSaving = true
        scope.launch {
            if (container.serverSettings.setBaseUrl(url)) {
                address = ""
                problem = null
            }
            isSaving = false
            known = container.knownInstances()
        }
    }

    fun addAddress() {
        val normalized = ServerInstance.normalize(address)
        if (normalized == null) {
            problem = "That doesn’t look like a web address. Try something like " +
                "spliit.mydomain.com."
            return
        }
        use(normalized)
    }

    SettingsScaffold(title = "Server", onBack = onBack) {
        SettingsSection(null) {
            SettingsRow(
                first = true,
                last = true,
                title = ServerInstance.displayName(baseUrl),
                subtitle = "New groups are created here unless another server is picked",
                selected = true,
            )
        }

        if (known.size > 1) {
            SettingsSection(null) {
                known.forEachIndexed { index, url ->
                    SettingsRow(
                        first = index == 0,
                        last = index == known.lastIndex,
                        title = ServerInstance.displayName(url),
                        selected = url.trimEnd('/') == baseUrl.trimEnd('/'),
                        onClick = { use(url) },
                    )
                }
            }
        }

        // A server nobody has used yet: self-hosted, so its address is the only thing this app
        // could be told about it.
        SettingsSection(null) {
            OutlinedTextField(
                value = address,
                onValueChange = {
                    address = it
                    problem = null
                },
                label = { Text("spliit.mydomain.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    autoCorrectEnabled = false,
                ),
                // A self-hosted instance is rarely at a bare `spliit.` name: the docker image
                // answers on a port, and a server with other apps on it is often mounted under
                // a path.
                supportingText = {
                    Text(
                        "A host, or a host with a port or path: " +
                            "mydomain.com/spliit, 192.168.1.20:3000",
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SpliitDimens.ScreenGutter),
            )
            if (problem != null) {
                Text(
                    text = problem.orEmpty(),
                    style = SpliitType.Secondary,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(
                        start = SpliitDimens.ScreenGutter,
                        end = SpliitDimens.ScreenGutter,
                        top = SpliitDimens.Space100,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(SpliitDimens.Space100))
            SettingsRow(
                first = true,
                last = true,
                title = "Use this server",
                subtitle = "Make it the one new groups are created on",
                showsChevron = false,
                onClick = { addAddress() },
            )
        }

        Text(
            text = "A group stays on the server it was created on, so changing this never " +
                "moves the groups you already have. Groups from different Spliit servers sit " +
                "in the same list.",
            style = SpliitType.Secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = SpliitDimens.SectionLabelStart,
                end = SpliitDimens.SectionLabelStart,
                top = SpliitDimens.Space100,
            ),
        )

        if (!ServerInstance.isDefault(baseUrl)) {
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

/**
 * Where the phone is, as the donation page needs to know it — from the SIM, the network and the
 * language, never from a location permission.
 */
@Composable
private fun rememberDonationRegion(): Donations.Region {
    val context = LocalContext.current
    return remember(context) {
        val telephony = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()
        Donations.region(
            simCountry = runCatching { telephony?.simCountryIso }.getOrNull(),
            networkCountry = runCatching { telephony?.networkCountryIso }.getOrNull(),
            localeCountry = Locale.getDefault().country,
        )
    }
}

/** One destination in the About group: what it is called, where it goes, and its own mark. */
private data class AboutLink(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val url: String,
)

/** Hands a link to whatever app claims it — a browser for the profile, a UPI app for the payment. */
private fun openLink(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scrollBehavior = flexibleTopBarScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            // The whole page, bar included: while the screen slides in, a header without its own
            // colour is a window onto the outgoing screen's header underneath it.
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Symbols.ArrowBack, contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                // The page paints its own background: during the push from another settings page
                // an unpainted page showed the outgoing one's list behind it for a frame, which
                // read as the background arriving late.
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(bottom = SpliitDimens.Space400),
        ) {
            content()
        }
    }
}

/**
 * The templates as swatches of their own colour: a disc per template, a tick on the chosen one,
 * and the name under it. Nothing here is a card — a card says "a row of settings", and a row is
 * exactly what a choice between colours is not.
 *
 * The swatches are a grid, not a run of chips: every cell is the same width and how many fit
 * across follows the page, so a phone lays four out per line with the last line holding its
 * columns instead of a ragged tail, and a tablet lays them all in one row.
 */
@Composable
private fun PaletteSwatches(
    selected: AppearancePalette,
    onSelect: (AppearancePalette) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SpliitDimens.ScreenGutter),
    ) {
        // The room a disc and the name under it need, and the air between two cells.
        val cell = 72.dp
        val gap = 12.dp
        val columns = ((maxWidth + gap) / (cell + gap)).toInt().coerceIn(3, 6)

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppearancePalette.entries.chunked(columns).forEach { line ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    line.forEach { option ->
                        PaletteSwatch(
                            option = option,
                            chosen = option == selected,
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // A short last line keeps its columns: the cells it does not fill are held
                    // empty, so its discs stay under the ones above them.
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** One template: its colour, a tick when it is the chosen one, and its name. */
@Composable
private fun PaletteSwatch(
    option: AppearancePalette,
    chosen: Boolean,
    onSelect: (AppearancePalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    val seed = PaletteTemplates.seed(option)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onSelect(option) },
            )
            .padding(vertical = 4.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(seed),
            )
            if (chosen) {
                Icon(
                    imageVector = Symbols.Check,
                    contentDescription = "Selected",
                    // White on a dark swatch, ink on a light one, so the tick is always the
                    // thing you see first.
                    tint = if (seed.luminance() > 0.5f) Color.Black else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = option.label(),
            style = SpliitType.Secondary,
            maxLines = 1,
            color = if (chosen) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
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
    showsChevron: Boolean = true,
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
                        // A settings row is a button, and a button says so when it is pressed.
                        indication = LocalIndication.current,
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
                    imageVector = Symbols.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                )

                onClick != null && showsChevron -> Icon(
                    imageVector = Symbols.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                selected -> Icon(
                    imageVector = Symbols.Check,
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
    AppearancePalette.Default -> "Default"
    AppearancePalette.Spliit -> "Spliit"
    AppearancePalette.Iris -> "Iris"
    AppearancePalette.Lagoon -> "Lagoon"
    AppearancePalette.Ember -> "Ember"
    AppearancePalette.Meadow -> "Meadow"
    AppearancePalette.Rose -> "Rose"
    AppearancePalette.Gold -> "Gold"
    AppearancePalette.Ocean -> "Ocean"
    AppearancePalette.Clay -> "Clay"
}
