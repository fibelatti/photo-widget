package com.fibelatti.photowidget.home

import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.backup.PhotoWidgetBackupScreen
import com.fibelatti.photowidget.configure.BackgroundRestrictionBottomSheet
import com.fibelatti.photowidget.configure.CustomAspectRatioBottomSheet
import com.fibelatti.photowidget.configure.appWidgetId
import com.fibelatti.photowidget.di.PhotoWidgetEntryPoint
import com.fibelatti.photowidget.di.entryPoint
import com.fibelatti.photowidget.help.HelpBottomSheet
import com.fibelatti.photowidget.licenses.OssLicensesScreen
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.model.PhotoWidgetStatus
import com.fibelatti.photowidget.model.canLock
import com.fibelatti.photowidget.model.canSync
import com.fibelatti.photowidget.model.isWidgetRemoved
import com.fibelatti.photowidget.platform.popNavKey
import com.fibelatti.photowidget.preferences.AppAppearanceBottomSheet
import com.fibelatti.photowidget.preferences.AppColorsBottomSheet
import com.fibelatti.photowidget.preferences.DataSaverBottomSheet
import com.fibelatti.photowidget.preferences.KeepAliveServiceBottomSheet
import com.fibelatti.photowidget.preferences.WidgetDefaultsScreen
import com.fibelatti.photowidget.preferences.WidgetSettingsScreen
import com.fibelatti.photowidget.screensaver.ScreenSaverSettingsActivity
import com.fibelatti.ui.component.rememberAppSheetState
import com.fibelatti.ui.foundation.dpToPx
import com.fibelatti.ui.icons.AppIcons
import com.fibelatti.ui.icons.MyWidgets
import com.fibelatti.ui.icons.MyWidgetsSelected
import com.fibelatti.ui.icons.NewWidget
import com.fibelatti.ui.icons.NewWidgetSelected
import com.fibelatti.ui.icons.Settings
import com.fibelatti.ui.icons.SettingsSelected
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme

private typealias NewWidgetClick = (PhotoWidgetAspectRatio, PhotoWidgetCustomAspectRatio?, PhotoWidgetSource?) -> Unit

@Suppress("ktlint:compose:vm-forwarding-check")
@Composable
fun HomeScreenNavDisplay(
    homeViewModel: HomeViewModel,
    preparedIntent: Intent?,
    onIntentConsume: () -> Unit,
    onCreateNewWidgetClick: NewWidgetClick,
    onCreateTransparentWidgetClick: () -> Unit,
    onRestoreWidgetClick: (PhotoWidget) -> Unit,
    onAppLanguageClick: () -> Unit,
    onShareClick: () -> Unit,
) {
    val navBackStack: NavBackStack<NavKey> = rememberNavBackStack(HomeNav.Home)
    val localContext: Context = LocalContext.current

    NavDisplay(
        backStack = navBackStack,
        transitionSpec = { HorizontalSharedAxisNavigationTransitions.forwardTransform() },
        popTransitionSpec = { HorizontalSharedAxisNavigationTransitions.backwardTransform() },
        predictivePopTransitionSpec = { HorizontalSharedAxisNavigationTransitions.backwardTransform() },
        entryProvider = entryProvider {
            entry<HomeNav.Home> {
                HomeScreen(
                    homeViewModel = homeViewModel,
                    preparedIntent = preparedIntent,
                    onIntentConsume = onIntentConsume,
                    onCreateNewWidgetClick = onCreateNewWidgetClick,
                    onCreateTransparentWidgetClick = onCreateTransparentWidgetClick,
                    onDefaultsClick = { navBackStack.add(HomeNav.WidgetDefaults) },
                    onWidgetSettingsClick = { navBackStack.add(HomeNav.WidgetSettings) },
                    onScreenSaverClick = {
                        localContext.startActivity(ScreenSaverSettingsActivity.newIntent(localContext))
                    },
                    onBackupClick = { navBackStack.add(HomeNav.WidgetBackup) },
                    onAppLanguageClick = onAppLanguageClick,
                    onShareClick = onShareClick,
                    onViewLicensesClick = { navBackStack.add(HomeNav.OssLicenses) },
                )
            }

            entry<HomeNav.WidgetDefaults> {
                PredictiveBackRoundedContainer {
                    WidgetDefaultsScreen(
                        onNavClick = navBackStack::popNavKey,
                    )
                }
            }

            entry<HomeNav.WidgetSettings> {
                PredictiveBackRoundedContainer {
                    WidgetSettingsScreen(
                        onNavClick = navBackStack::popNavKey,
                    )
                }
            }

            entry<HomeNav.WidgetBackup> {
                PredictiveBackRoundedContainer {
                    PhotoWidgetBackupScreen(
                        onNavClick = navBackStack::popNavKey,
                        onRestoreClick = onRestoreWidgetClick,
                    )
                }
            }

            entry<HomeNav.OssLicenses> {
                PredictiveBackRoundedContainer {
                    OssLicensesScreen(
                        onBackNavClick = navBackStack::popNavKey,
                    )
                }
            }
        },
    )
}

@Composable
private fun PredictiveBackRoundedContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val content: @Composable () -> Unit = remember { movableContentOf(content) }

    val owner: NavigationEventDispatcherOwner = LocalNavigationEventDispatcherOwner.current
        ?: return Box(modifier = modifier) { content() }
    val transitionState by owner.navigationEventDispatcher.transitionState.collectAsState()

    var latchedProgress: Float by remember { mutableFloatStateOf(0f) }
    var latchedTouchY: Float? by remember { mutableStateOf(null) }

    when (val state: NavigationEventTransitionState = transitionState) {
        is NavigationEventTransitionState.InProgress -> {
            latchedProgress = state.latestEvent.progress
            latchedTouchY = state.latestEvent.touchY
        }

        is NavigationEventTransitionState.Idle -> {}
    }

    val cornerRadius: Dp by animateDpAsState(
        targetValue = lerp(start = 0.dp, stop = 36.dp, fraction = latchedProgress),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
    )

    val maxTranslationPx: Float = 72.dp.dpToPx()
    val screenHeightPx: Float = LocalWindowInfo.current.containerSize.height.toFloat()
    val normalizedY: Float = latchedTouchY
        ?.let { ((it / screenHeightPx) - 0.5f) * 2f }
        ?: 0f

    val transY: Float = normalizedY * maxTranslationPx * latchedProgress
    val scale: Float = lerp(start = 1f, stop = 0.8f, fraction = latchedProgress)

    Box(
        modifier = modifier.graphicsLayer {
            clip = true
            shape = RoundedCornerShape(cornerRadius)
            translationY = transY
            scaleX = scale
            scaleY = scale
        },
    ) {
        content()
    }
}

@Composable
private fun HomeScreen(
    homeViewModel: HomeViewModel,
    preparedIntent: Intent?,
    onIntentConsume: () -> Unit,
    onCreateNewWidgetClick: NewWidgetClick,
    onCreateTransparentWidgetClick: () -> Unit,
    onDefaultsClick: () -> Unit,
    onWidgetSettingsClick: () -> Unit,
    onScreenSaverClick: () -> Unit,
    onBackupClick: () -> Unit,
    onAppLanguageClick: () -> Unit,
    onShareClick: () -> Unit,
    onViewLicensesClick: () -> Unit,
) {
    val currentWidgets by homeViewModel.currentWidgets.collectAsStateWithLifecycle()
    val highlightTransparentWidgets by homeViewModel.highlightTransparentWidgets.collectAsStateWithLifecycle()

    val existingWidgetMenuSheetState = rememberAppSheetState()
    val removedWidgetSheetState = rememberAppSheetState()
    val invalidWidgetSheetState = rememberAppSheetState()
    val draftWidgetSheetState = rememberAppSheetState()
    val appAppearanceSheetState = rememberAppSheetState()
    val appColorsSheetState = rememberAppSheetState()

    val localContext = LocalContext.current
    val localUriHandler = LocalUriHandler.current

    val hintStorage = remember(localContext) {
        entryPoint<PhotoWidgetEntryPoint>(localContext).hintStorage()
    }
    var showBackgroundRestrictionHint by remember {
        mutableStateOf(hintStorage.showHomeBackgroundRestrictionsHint)
    }

    HomeScreen(
        onCreateNewWidgetClick = onCreateNewWidgetClick,
        onCreateTransparentWidgetClick = onCreateTransparentWidgetClick,
        showCreateWidgetFromSource = preparedIntent == null,
        currentWidgets = currentWidgets,
        highlightTransparentWidgets = highlightTransparentWidgets,
        onHighlightTransparentWidgetsChange = homeViewModel::setHighlightTransparentWidgets,
        onWidgetClick = { appWidgetId: Int, widget: PhotoWidget ->
            when {
                widget.status == PhotoWidgetStatus.DRAFT -> {
                    draftWidgetSheetState.showBottomSheet(data = appWidgetId)
                }

                widget.status.isWidgetRemoved -> {
                    removedWidgetSheetState.showBottomSheet(
                        data = RemovedWidgetBottomSheetData(appWidgetId = appWidgetId, status = widget.status),
                    )
                }

                widget.status == PhotoWidgetStatus.INVALID -> {
                    invalidWidgetSheetState.showBottomSheet(data = appWidgetId)
                }

                preparedIntent != null -> {
                    preparedIntent.appWidgetId = appWidgetId
                    onIntentConsume()
                    localContext.startActivity(preparedIntent)
                }

                else -> {
                    existingWidgetMenuSheetState.showBottomSheet(
                        data = ExistingWidgetMenuBottomSheetData(
                            appWidgetId = appWidgetId,
                            canSync = widget.canSync,
                            canLock = widget.canLock,
                            isLocked = widget.status == PhotoWidgetStatus.LOCKED,
                            isPaused = widget.status == PhotoWidgetStatus.PAUSED,
                        ),
                    )
                }
            }
        },
        onDefaultsClick = onDefaultsClick,
        onWidgetSettingsClick = onWidgetSettingsClick,
        onScreenSaverClick = onScreenSaverClick,
        onAppearanceClick = appAppearanceSheetState::showBottomSheet,
        onColorsClick = appColorsSheetState::showBottomSheet,
        onAppLanguageClick = onAppLanguageClick,
        onBackupClick = onBackupClick,
        onRateClick = {
            localUriHandler.openUri("https://play.google.com/store/apps/details?id=com.fibelatti.photowidget")
        },
        onShareClick = onShareClick,
        showBackgroundRestrictionHint = showBackgroundRestrictionHint,
        onDismissWarningClick = {
            hintStorage.showHomeBackgroundRestrictionsHint = false
            showBackgroundRestrictionHint = false
        },
        onPrivacyPolicyClick = {
            localUriHandler.openUri("https://www.fibelatti.com/privacy-policy/material-photo-widget")
        },
        onViewLicensesClick = onViewLicensesClick,
    )

    // region Bottom sheets
    ExistingWidgetMenuBottomSheet(
        sheetState = existingWidgetMenuSheetState,
        onSync = homeViewModel::syncPhotos,
        onLock = homeViewModel::lockWidget,
        onUnlock = homeViewModel::unlockWidget,
        onResume = homeViewModel::resumeWidget,
    )

    RemovedWidgetBottomSheet(
        sheetState = removedWidgetSheetState,
        onKeep = homeViewModel::keepWidget,
        onDelete = homeViewModel::deleteWidget,
    )

    InvalidWidgetBottomSheet(
        sheetState = invalidWidgetSheetState,
        onDelete = homeViewModel::deleteWidget,
    )

    DraftWidgetBottomSheet(
        sheetState = draftWidgetSheetState,
        onDelete = homeViewModel::deleteWidget,
    )

    AppAppearanceBottomSheet(
        sheetState = appAppearanceSheetState,
    )

    AppColorsBottomSheet(
        sheetState = appColorsSheetState,
    )
    // endregion Bottom sheets
}

@Composable
fun HomeScreen(
    onCreateNewWidgetClick: NewWidgetClick,
    onCreateTransparentWidgetClick: () -> Unit,
    showCreateWidgetFromSource: Boolean,
    currentWidgets: List<Pair<Int, PhotoWidget>>,
    highlightTransparentWidgets: Boolean,
    onHighlightTransparentWidgetsChange: (Boolean) -> Unit,
    onWidgetClick: (id: Int, PhotoWidget) -> Unit,
    onDefaultsClick: () -> Unit,
    onWidgetSettingsClick: () -> Unit,
    onScreenSaverClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onColorsClick: () -> Unit,
    onAppLanguageClick: () -> Unit,
    onBackupClick: () -> Unit,
    onRateClick: () -> Unit,
    onShareClick: () -> Unit,
    showBackgroundRestrictionHint: Boolean,
    onDismissWarningClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onViewLicensesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentDestination: HomeNavigationDestination by rememberSaveable {
        mutableStateOf(HomeNavigationDestination.NEW_WIDGET)
    }

    val helpSheetState = rememberAppSheetState()
    val backgroundRestrictionSheetState = rememberAppSheetState()
    val dataSaverSheetState = rememberAppSheetState()
    val keepAliveSheetState = rememberAppSheetState()
    val customAspectRatioSheetState = rememberAppSheetState()

    Scaffold(
        modifier = modifier,
        bottomBar = {
            HomeNavigation(
                currentDestination = currentDestination,
                onDestinationClick = { currentDestination = it },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { paddingValues ->
        AnimatedContent(
            targetState = currentDestination,
            modifier = Modifier
                .background(color = MaterialTheme.colorScheme.background)
                .fillMaxSize()
                .padding(paddingValues),
            transitionSpec = {
                fadeIn(animationSpec = tween(220))
                    .plus(scaleIn(initialScale = 0.97f, animationSpec = tween(220)))
                    .togetherWith(fadeOut(animationSpec = tween(90)))
            },
            contentAlignment = Alignment.Center,
            label = "Home_Navigation",
        ) { destination ->
            when (destination) {
                HomeNavigationDestination.NEW_WIDGET -> {
                    NewWidgetScreen(
                        onCreateNewWidgetClick = { aspectRatio ->
                            if (aspectRatio == PhotoWidgetAspectRatio.CUSTOM) {
                                customAspectRatioSheetState.showBottomSheet()
                            } else {
                                onCreateNewWidgetClick(aspectRatio, null, null)
                            }
                        },
                        onCreateTransparentWidgetClick = onCreateTransparentWidgetClick,
                        onHelpClick = helpSheetState::showBottomSheet,
                        showBackgroundRestrictionHint = showBackgroundRestrictionHint,
                        onBackgroundRestrictionClick = backgroundRestrictionSheetState::showBottomSheet,
                        onDismissWarningClick = onDismissWarningClick,
                    )
                }

                HomeNavigationDestination.MY_WIDGETS -> {
                    MyWidgetsScreen(
                        widgets = currentWidgets,
                        onWidgetClick = onWidgetClick,
                        showCreateWidget = showCreateWidgetFromSource,
                        onCreateWidgetClick = { source ->
                            onCreateNewWidgetClick(PhotoWidgetAspectRatio.SQUARE, null, source)
                        },
                        highlightTransparentWidgets = highlightTransparentWidgets,
                        onHighlightTransparentWidgetsChange = onHighlightTransparentWidgetsChange,
                    )
                }

                HomeNavigationDestination.SETTINGS -> {
                    SettingsScreen(
                        onDefaultsClick = onDefaultsClick,
                        onWidgetSettingsClick = onWidgetSettingsClick,
                        onScreenSaverClick = onScreenSaverClick,
                        onDataSaverClick = dataSaverSheetState::showBottomSheet,
                        onKeepAliveClick = keepAliveSheetState::showBottomSheet,
                        onAppearanceClick = onAppearanceClick,
                        onColorsClick = onColorsClick,
                        onAppLanguageClick = onAppLanguageClick,
                        onBackupClick = onBackupClick,
                        onSendFeedbackClick = helpSheetState::showBottomSheet,
                        onRateClick = onRateClick,
                        onShareClick = onShareClick,
                        onPrivacyPolicyClick = onPrivacyPolicyClick,
                        onViewLicensesClick = onViewLicensesClick,
                    )
                }
            }
        }
    }

    HelpBottomSheet(
        sheetState = helpSheetState,
        onBackgroundRestrictionClick = {
            helpSheetState.hideBottomSheet()
            backgroundRestrictionSheetState.showBottomSheet()
        },
    )

    BackgroundRestrictionBottomSheet(
        sheetState = backgroundRestrictionSheetState,
    )

    DataSaverBottomSheet(
        sheetState = dataSaverSheetState,
    )

    KeepAliveServiceBottomSheet(
        sheetState = keepAliveSheetState,
    )

    CustomAspectRatioBottomSheet(
        sheetState = customAspectRatioSheetState,
        currentValue = PhotoWidgetCustomAspectRatio.DEFAULT,
        onApplyClick = { customAspectRatio ->
            onCreateNewWidgetClick(PhotoWidgetAspectRatio.CUSTOM, customAspectRatio, null)
        },
    )
}

@Composable
private fun HomeNavigation(
    currentDestination: HomeNavigationDestination,
    onDestinationClick: (HomeNavigationDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier,
    ) {
        HomeNavigationDestination.entries.forEach { destination ->
            val selected = destination == currentDestination

            val scale by animateFloatAsState(
                targetValue = if (selected) 1.1f else 1f,
                animationSpec = tween(),
                label = "NavIcon_Scale",
            )

            NavigationBarItem(
                selected = selected,
                onClick = { onDestinationClick(destination) },
                icon = {
                    AnimatedContent(
                        targetState = if (selected) destination.iconSelected else destination.icon,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "NavIcon",
                    ) { vector ->
                        Icon(
                            painter = rememberVectorPainter(vector),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                },
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
                label = {
                    Text(text = stringResource(id = destination.label))
                },
            )
        }
    }
}

private enum class HomeNavigationDestination(
    @StringRes val label: Int,
    val icon: ImageVector,
    val iconSelected: ImageVector,
) {

    NEW_WIDGET(
        label = R.string.photo_widget_home_new,
        icon = AppIcons.NewWidget,
        iconSelected = AppIcons.NewWidgetSelected,
    ),
    MY_WIDGETS(
        label = R.string.photo_widget_home_current,
        icon = AppIcons.MyWidgets,
        iconSelected = AppIcons.MyWidgetsSelected,
    ),
    SETTINGS(
        label = R.string.photo_widget_home_settings,
        icon = AppIcons.Settings,
        iconSelected = AppIcons.SettingsSelected,
    ),
}

// region Previews
@Composable
@PreviewAll
private fun HomeScreenPreview() {
    ExtendedTheme {
        HomeScreen(
            onCreateNewWidgetClick = { _, _, _ -> },
            onCreateTransparentWidgetClick = {},
            showCreateWidgetFromSource = true,
            currentWidgets = emptyList(),
            highlightTransparentWidgets = false,
            onHighlightTransparentWidgetsChange = {},
            onWidgetClick = { _, _ -> },
            onDefaultsClick = {},
            onWidgetSettingsClick = {},
            onScreenSaverClick = {},
            onAppearanceClick = {},
            onColorsClick = {},
            onAppLanguageClick = {},
            onBackupClick = {},
            onRateClick = {},
            onShareClick = {},
            showBackgroundRestrictionHint = true,
            onDismissWarningClick = {},
            onPrivacyPolicyClick = {},
            onViewLicensesClick = {},
        )
    }
}
// endregion Previews
