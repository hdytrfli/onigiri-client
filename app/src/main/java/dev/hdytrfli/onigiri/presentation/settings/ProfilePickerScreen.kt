package dev.hdytrfli.onigiri.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.R
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.presentation.onboarding.PinCodeField
import dev.hdytrfli.onigiri.settings.R as SettingsR
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonSize
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppDropdownMenu
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppTextField
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.MenuActionItem
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.pressScale
import dev.hdytrfli.onigiri.utils.ObserveAsEvents

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilePickerScreen(
    onBack: (() -> Unit)?,
    onAddProfile: () -> Unit,
    canGoBack: Boolean,
    viewModel: ProfilePickerViewModel = hiltViewModel(),
    resetViewModel: ServerResetViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showChangeServerDialog by remember { mutableStateOf(false) }

    ObserveAsEvents(viewModel.events) { event ->
        if (event is ProfilePickerEvent.Switched) {
            context.clearProfileCachesAndRestart()
        }
    }
    ObserveAsEvents(resetViewModel.events) { event ->
        if (event is ServerResetEvent.Reset) {
            context.clearProfileCachesAndRestart()
        }
    }

    BackHandler(enabled = !canGoBack) {}

    TopBarPageShell(
        topBar = {
            ItemTopBar(
                hasBackButton = canGoBack && onBack != null,
                onBackClick = { onBack?.invoke() },
                trailingContent = {
                    AppIconButton(
                        onClick = { showChangeServerDialog = true },
                        variant = AppButtonVariant.Secondary,
                    ) {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_server),
                            contentDescription =
                                stringResource(SettingsR.string.settings_change_server),
                            modifier = Modifier.size(AppIconSize),
                        )
                    }
                },
            )
        }
    ) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceContainerLow,
                                MaterialTheme.colorScheme.background,
                            )
                        )
                    )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            ProfilePickerContent(
                state = state,
                onProfileClick = { profile ->
                    if (profile.isCurrent && canGoBack) Unit else viewModel.onProfileClick(profile)
                },
                onAddProfile = onAddProfile,
                onDismissPin = viewModel::dismissPin,
                onSubmitPin = viewModel::submitPin,
                onForgotPin = viewModel::showForgotPin,
                onDismissForgot = viewModel::dismissForgotPin,
                onSubmitPassword = viewModel::submitPassword,
                onRemoveProfile = viewModel::showRemoveProfile,
                onDismissRemove = viewModel::dismissRemoveProfile,
                onConfirmRemove = viewModel::confirmRemoveProfile,
                onChangePin = viewModel::showPinEditor,
                onUnlockProfile = viewModel::unlockProfile,
                onDismissPinEditor = viewModel::dismissPinEditor,
                onSavePin = viewModel::saveProfilePin,
                modifier =
                    Modifier.weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = MaterialTheme.spacings.gutter),
            )
        }
    }

    if (showChangeServerDialog) {
        BaseDialog(
            title = stringResource(SettingsR.string.settings_change_server),
            description = stringResource(SettingsR.string.settings_change_server_summary),
            onDismiss = { showChangeServerDialog = false },
            negativeButton = {
                AppButton(
                    onClick = { showChangeServerDialog = false },
                    variant = AppButtonVariant.Secondary,
                ) {
                    Text(text = stringResource(R.string.profile_cancel))
                }
            },
            positiveButton = {
                AppButton(
                    onClick = {
                        showChangeServerDialog = false
                        resetViewModel.reset()
                    },
                    variant = AppButtonVariant.Destructive,
                ) {
                    Text(text = stringResource(R.string.settings_change_server_action))
                }
            },
        ) { contentPadding ->
            Text(
                text = stringResource(R.string.settings_change_server_confirm),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(contentPadding),
            )
        }
    }
}

private sealed interface ProfileCell {
    data class Profile(val item: ProfileItem) : ProfileCell

    data object Add : ProfileCell
}

/** Mirrors the real profile grid - round avatars with a name and role line - while loading. */
@Composable
private fun ProfilePickerSkeleton(
    configuredColumns: Int,
    gap: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val skeleton = rememberSkeletonStyle()
    BoxWithConstraints(
        modifier = modifier.fillMaxSize().padding(top = LocalRootPageContentInset.current)
    ) {
        val maxColumns = (maxWidth / 96.dp).toInt().coerceAtLeast(1)
        val columns = configuredColumns.coerceIn(1, maxColumns)
        val cellWidth = (maxWidth - gap * (columns - 1).toFloat()) / columns.toFloat()
        val placeholderCount = (columns * 2).coerceIn(columns, 6)
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            (0 until placeholderCount).chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                ) {
                    row.forEach { index ->
                        ProfileCardSkeleton(
                            width = cellWidth,
                            skeleton = skeleton,
                            nameWidthFraction = if (index % 2 == 0) 0.62f else 0.48f,
                        )
                    }
                    repeat(columns - row.size) { Box(modifier = Modifier.width(cellWidth)) }
                }
            }
        }
    }
}

@Composable
private fun ProfileCardSkeleton(
    width: androidx.compose.ui.unit.Dp,
    skeleton: SkeletonStyle,
    nameWidthFraction: Float,
) {
    Column(
        modifier = Modifier.width(width).padding(vertical = MaterialTheme.spacings.small),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        SkeletonBox(
            modifier = Modifier.size(96.dp),
            style = skeleton,
            shape = CircleShape,
        )
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(nameWidthFraction).height(16.dp),
            style = skeleton,
            shape = SkeletonLineShape,
        )
        SkeletonBox(
            modifier = Modifier.width(42.dp).height(12.dp),
            style = skeleton,
            shape = SkeletonLineShape,
        )
    }
}

@Composable
private fun ProfilePickerContent(
    state: ProfilePickerState,
    onProfileClick: (ProfileItem) -> Unit,
    onAddProfile: () -> Unit,
    onDismissPin: () -> Unit,
    onSubmitPin: (String) -> Unit,
    onForgotPin: (ProfileItem) -> Unit,
    onDismissForgot: () -> Unit,
    onSubmitPassword: (String) -> Unit,
    onRemoveProfile: (ProfileItem) -> Unit,
    onDismissRemove: () -> Unit,
    onConfirmRemove: () -> Unit,
    onChangePin: (ProfileItem) -> Unit,
    onUnlockProfile: (ProfileItem) -> Unit,
    onDismissPinEditor: () -> Unit,
    onSavePin: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val configuredColumns = gridColumns(GridSize.PROFILE)
    val gap = LocalGridGap.current

    AnimatedContent(
        targetState = state.isLoading,
        modifier = modifier,
        transitionSpec = { fadeIn(AppMotion.fadeIn) togetherWith fadeOut(AppMotion.fadeOut) },
        label = "profile-picker-content",
    ) { loading ->
        if (loading) {
            ProfilePickerSkeleton(configuredColumns = configuredColumns, gap = gap)
        } else {
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                // Keep the 96dp avatars from overlapping; the configured column count is the
                // target.
                val maxColumns = (maxWidth / 96.dp).toInt().coerceAtLeast(1)
                val columns = configuredColumns.coerceIn(1, maxColumns)
                val cellWidth = (maxWidth - gap * (columns - 1).toFloat()) / columns.toFloat()
                val hasCurrentUser = state.profiles.any { it.isCurrent }
                val cells =
                    buildList<ProfileCell> {
                        state.profiles.forEach { add(ProfileCell.Profile(it)) }
                        add(ProfileCell.Add)
                    }

                Column(
                    modifier =
                        Modifier.fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = LocalRootPageContentInset.current),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier =
                            Modifier.fillMaxWidth().padding(bottom = MaterialTheme.spacings.medium),
                    )
                    cells.chunked(columns).forEachIndexed { rowIndex, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                        ) {
                            row.forEachIndexed { columnIndex, cell ->
                                val cellIndex = rowIndex * columns + columnIndex
                                when (cell) {
                                    is ProfileCell.Profile ->
                                        ProfileCard(
                                            profile = cell.item,
                                            baseUrl = state.baseUrl,
                                            width = cellWidth,
                                            onClick = { onProfileClick(cell.item) },
                                            onRemove =
                                                if (
                                                    hasCurrentUser &&
                                                        (state.viewerIsAdmin || cell.item.isCurrent)
                                                ) {
                                                    { onRemoveProfile(cell.item) }
                                                } else {
                                                    null
                                                },
                                            onChangePin =
                                                if (
                                                    hasCurrentUser &&
                                                        (state.viewerIsAdmin || cell.item.isCurrent)
                                                ) {
                                                    { onChangePin(cell.item) }
                                                } else {
                                                    null
                                                },
                                            onUnlock =
                                                if (
                                                    hasCurrentUser &&
                                                        cell.item.isLocked &&
                                                        (state.viewerIsAdmin || cell.item.isCurrent)
                                                ) {
                                                    { onUnlockProfile(cell.item) }
                                                } else {
                                                    null
                                                },
                                            showActions =
                                                hasCurrentUser &&
                                                    (state.viewerIsAdmin || cell.item.isCurrent),
                                            modifier = Modifier.appearOnLoad(cellIndex),
                                        )

                                    ProfileCell.Add ->
                                        AddProfileCard(
                                            width = cellWidth,
                                            onClick = onAddProfile,
                                            modifier = Modifier.appearOnLoad(cellIndex),
                                        )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.pinPrompt?.let { profile ->
        var pin by remember(profile.id) { mutableStateOf("") }
        BaseDialog(
            title = stringResource(R.string.profile_pin_title),
            description = stringResource(R.string.profile_pin_description, profile.name),
            onDismiss = onDismissPin,
            negativeButton = {
                AppButton(
                    onClick = { onForgotPin(profile) },
                    variant = AppButtonVariant.Secondary,
                ) {
                    Text(text = stringResource(R.string.profile_forgot_pin))
                }
            },
            positiveButton = {
                AppButton(onClick = { onSubmitPin(pin) }) {
                    Text(text = stringResource(R.string.profile_pin_unlock))
                }
            },
        ) { contentPadding ->
            ProfilePinField(
                value = pin,
                onValueChange = { pin = it },
                label = stringResource(R.string.profile_pin_field_label),
                description = stringResource(R.string.profile_pin_unlock_field_description),
                isError = state.pinError != null,
                error = state.pinError?.asString(),
                modifier = Modifier.padding(contentPadding),
            )
        }
    }

    state.removePrompt?.let { profile ->
        BaseDialog(
            title = stringResource(R.string.profile_remove_title),
            description = stringResource(R.string.profile_remove_description, profile.name),
            onDismiss = onDismissRemove,
            negativeButton = {
                AppButton(onClick = onDismissRemove, variant = AppButtonVariant.Secondary) {
                    Text(text = stringResource(R.string.profile_cancel))
                }
            },
            positiveButton = {
                AppButton(
                    onClick = onConfirmRemove,
                    variant = AppButtonVariant.Destructive,
                    enabled = !state.isBusy,
                ) {
                    Text(text = stringResource(R.string.profile_remove_action))
                }
            },
        ) { contentPadding ->
            Text(
                text = stringResource(R.string.profile_remove_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(contentPadding),
            )
        }
    }

    state.pinEditorPrompt?.let { profile ->
        var pin by rememberSaveable(profile.id) { mutableStateOf("") }
        BaseDialog(
            title =
                stringResource(
                    if (profile.isLocked) {
                        R.string.profile_change_lock
                    } else {
                        R.string.profile_add_lock
                    }
                ),
            description = stringResource(R.string.profile_pin_description, profile.name),
            onDismiss = onDismissPinEditor,
            negativeButton = {
                AppButton(onClick = onDismissPinEditor, variant = AppButtonVariant.Secondary) {
                    Text(text = stringResource(R.string.profile_cancel))
                }
            },
            positiveButton = {
                AppButton(
                    onClick = { onSavePin(pin) },
                    enabled = !state.isBusy,
                ) {
                    Text(text = stringResource(R.string.profile_save_pin))
                }
            },
        ) { contentPadding ->
            ProfilePinField(
                value = pin,
                onValueChange = { pin = it },
                label = stringResource(R.string.profile_pin_field_label),
                description =
                    stringResource(
                        if (profile.isLocked) {
                            R.string.profile_pin_change_field_description
                        } else {
                            R.string.profile_pin_add_field_description
                        }
                    ),
                isError = state.pinEditorError != null,
                error = state.pinEditorError?.asString(),
                modifier = Modifier.padding(contentPadding),
            )
        }
    }

    state.forgotPrompt?.let { profile ->
        var password by rememberSaveable(profile.id) { mutableStateOf("") }
        BaseDialog(
            title = stringResource(R.string.profile_password_title),
            description = stringResource(R.string.profile_password_description, profile.name),
            onDismiss = onDismissForgot,
            negativeButton = {
                AppButton(onClick = onDismissForgot, variant = AppButtonVariant.Secondary) {
                    Text(text = stringResource(R.string.profile_cancel))
                }
            },
            positiveButton = {
                AppButton(
                    onClick = { onSubmitPassword(password) },
                    enabled = !state.isBusy,
                ) {
                    Text(text = stringResource(R.string.profile_password_sign_in))
                }
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier.padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            ) {
                AppTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = stringResource(R.string.onboarding_password),
                    leadingContent = {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_lock),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !state.isBusy,
                    isError = state.forgotError != null,
                    supportingText =
                        state.forgotError?.asString()
                            ?: stringResource(R.string.profile_password_field_description),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ProfileCard(
    profile: ProfileItem,
    baseUrl: String?,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
    onChangePin: (() -> Unit)?,
    onUnlock: (() -> Unit)?,
    showActions: Boolean,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val currentScale = remember { Animatable(1f) }
    LaunchedEffect(profile.isCurrent) {
        if (profile.isCurrent) {
            currentScale.snapTo(0.92f)
            currentScale.animateTo(1f, animationSpec = AppMotion.defaultSpatial())
        }
    }

    Column(
        modifier =
            modifier.width(width).padding(vertical = MaterialTheme.spacings.small).graphicsLayer {
                scaleX = currentScale.value
                scaleY = currentScale.value
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                ProfileAvatar(
                    avatarUrl =
                        baseUrl?.let { "$it/Users/${profile.id}/Images/Primary?maxWidth=200" },
                    accessToken = profile.accessToken,
                    size = 96.dp,
                    modifier =
                        Modifier.pressScale(interactionSource)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = onClick,
                            ),
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = profile.isLocked,
                    enter =
                        fadeIn(AppMotion.fadeIn) +
                            scaleIn(initialScale = 0.6f, animationSpec = AppMotion.fastSpatial()),
                    exit =
                        fadeOut(AppMotion.fastEffects()) +
                            scaleOut(targetScale = 0.6f, animationSpec = AppMotion.fastSpatial()),
                    modifier = Modifier.align(Alignment.BottomEnd),
                ) {
                    Box(
                        modifier =
                            Modifier.size(24.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    CircleShape,
                                )
                                .padding(5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_lock),
                            contentDescription = stringResource(R.string.profile_locked),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = profile.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileRoleBadge(isAdmin = profile.isAdmin)
            if (showActions && (onChangePin != null || onUnlock != null || onRemove != null)) {
                Box {
                    AppIconButton(
                        onClick = { menuExpanded = true },
                        size = AppButtonSize.Decorator,
                        variant = AppButtonVariant.Secondary,
                    ) {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_ellipsis),
                            contentDescription = stringResource(R.string.profile_options),
                            modifier = Modifier.size(AppIconSize),
                        )
                    }
                    AppDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (onChangePin != null) {
                            MenuActionItem(
                                icon = CoreR.drawable.ic_asterisk,
                                label =
                                    stringResource(
                                        if (profile.isLocked) {
                                            R.string.profile_change_lock
                                        } else {
                                            R.string.profile_add_lock
                                        }
                                    ),
                                onClick = {
                                    menuExpanded = false
                                    onChangePin()
                                },
                            )
                        }
                        if (onUnlock != null) {
                            MenuActionItem(
                                icon = CoreR.drawable.ic_lock_open,
                                label = stringResource(R.string.profile_unlock),
                                onClick = {
                                    menuExpanded = false
                                    onUnlock()
                                },
                            )
                        }
                        if (onRemove != null) {
                            MenuActionItem(
                                icon = CoreR.drawable.ic_trash,
                                label = stringResource(R.string.profile_remove),
                                onClick = {
                                    menuExpanded = false
                                    onRemove()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilePinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    description: String,
    isError: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
) {
    val labelColor by
        animateColorAsState(
            targetValue =
                if (isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = AppMotion.defaultEffects(),
            label = "pin-field-label-color",
        )
    val supportingColor by
        animateColorAsState(
            targetValue =
                if (isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = AppMotion.defaultEffects(),
            label = "pin-field-supporting-color",
        )
    Column(
        modifier = modifier.animateContentSize(AppMotion.defaultSpatial()),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = labelColor,
        )
        PinCodeField(
            value = value,
            onValueChange = onValueChange,
            length = 4,
            isError = isError,
        )
        AnimatedContent(
            targetState = error ?: description,
            transitionSpec = {
                (fadeIn(AppMotion.fadeIn) +
                    slideInVertically(animationSpec = AppMotion.defaultSpatial()) { height ->
                        height / 3
                    }) togetherWith
                    (fadeOut(AppMotion.fastEffects()) +
                        slideOutVertically(animationSpec = AppMotion.fastSpatial()) { height ->
                            -height / 3
                        })
            },
            label = "pin-field-supporting-text",
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = supportingColor,
            )
        }
    }
}

@Composable
private fun AddProfileCard(
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val plusRotation by
        animateFloatAsState(
            targetValue = if (pressed) 90f else 0f,
            animationSpec = AppMotion.defaultSpatial(),
            label = "add-profile-plus-rotation",
        )
    Column(
        modifier = modifier.width(width).padding(vertical = MaterialTheme.spacings.small),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        Box(
            modifier =
                Modifier.size(96.dp)
                    .pressScale(interactionSource)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(CoreR.drawable.ic_plus),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(32.dp).graphicsLayer { rotationZ = plusRotation },
            )
        }
        Text(
            text = stringResource(R.string.profile_add),
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
        )
    }
}
