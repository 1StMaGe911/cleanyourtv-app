@file:OptIn(ExperimentalMaterial3Api::class)

package tv.cleanyour.feature.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import tv.cleanyour.core.engine.PauseReason
import tv.cleanyour.core.flows.AppConfirm
import tv.cleanyour.core.flows.AppSettingsIntent
import tv.cleanyour.core.flows.AppSettingsState
import tv.cleanyour.core.flows.LeftoversIntent
import tv.cleanyour.core.flows.LeftoversState
import tv.cleanyour.core.flows.ManageIntent
import tv.cleanyour.core.flows.ManageSection
import tv.cleanyour.core.flows.ManageState
import tv.cleanyour.core.flows.Confirmations
import tv.cleanyour.core.flows.OpenWrite
import tv.cleanyour.core.flows.OpenWriteAction
import tv.cleanyour.core.flows.Reach
import tv.cleanyour.core.flows.OffGroup
import tv.cleanyour.core.flows.SwitchedOffIntent
import tv.cleanyour.core.flows.SwitchedOffState
import tv.cleanyour.core.flows.TvSettingsIntent
import tv.cleanyour.core.flows.TvSettingsState
import tv.cleanyour.core.flows.UpdateCheck
import tv.cleanyour.core.model.Level
import tv.cleanyour.core.model.PackageName
import tv.cleanyour.core.planner.PlanKind
import tv.cleanyour.ui.design.component.ActionColumn
import tv.cleanyour.ui.design.component.Banner
import tv.cleanyour.ui.design.component.BannerTone
import tv.cleanyour.ui.design.component.CheckLine
import tv.cleanyour.ui.design.component.ChoiceList
import tv.cleanyour.ui.design.component.ChoiceOption
import tv.cleanyour.ui.design.component.CytBottomSheet
import tv.cleanyour.ui.design.component.CytIconButton
import tv.cleanyour.ui.design.component.CytTextField
import tv.cleanyour.ui.design.component.CytTopBar
import tv.cleanyour.ui.design.component.DiffGroup
import tv.cleanyour.ui.design.component.DiffGroupSection
import tv.cleanyour.ui.design.component.DiffItem
import tv.cleanyour.ui.design.component.Gap
import tv.cleanyour.ui.design.component.Lead
import tv.cleanyour.ui.design.component.LinkRow
import tv.cleanyour.ui.design.component.ListDivider
import tv.cleanyour.ui.design.component.ListGroup
import tv.cleanyour.ui.design.component.ListRow
import tv.cleanyour.ui.design.component.MonospaceBlock
import tv.cleanyour.ui.design.component.PrimaryButton
import tv.cleanyour.ui.design.component.ProgressBar
import tv.cleanyour.ui.design.component.ScreenScaffold
import tv.cleanyour.ui.design.component.ScreenTitle
import tv.cleanyour.ui.design.component.SecondaryButton
import tv.cleanyour.ui.design.component.SheetHeader
import tv.cleanyour.ui.design.component.Spinner
import tv.cleanyour.ui.design.component.StepCard
import tv.cleanyour.ui.design.component.StopCard
import tv.cleanyour.ui.design.component.SwitchRow
import tv.cleanyour.ui.design.component.TertiaryButton
import tv.cleanyour.ui.design.component.TvCard
import tv.cleanyour.ui.design.component.TvStatus
import tv.cleanyour.ui.design.component.TvStatusChip
import tv.cleanyour.ui.design.component.rememberPng
import tv.cleanyour.ui.design.icon.CytIcons
import tv.cleanyour.ui.design.theme.CytTheme
import tv.cleanyour.ui.design.theme.Glow

// Screens M1, M1a, M4, M5, M7 and M8 (PRODUCT-SPEC 4, UX 4.3, 4.11, 4.13, 6.1), built from the
// :ui:design components (ui/design/API.md). Each sheet keeps its body in an internal *Content
// composable, so the screenshot tests can draw it on SheetSurface (a modal window is not captured).

fun shortDate(ms: Long, locale: java.util.Locale): String = SimpleDateFormat("d MMM", locale).format(Date(ms))
fun shortDateTime(ms: Long, locale: java.util.Locale): String = SimpleDateFormat("d MMM, HH:mm", locale).format(Date(ms))

private val titleTop = Modifier.padding(top = 20.dp)

// M1 Manage: the app's home once a TV exists. Nothing is more than two taps away.
@Composable
fun ManageScreen(state: ManageState, onIntent: (ManageIntent) -> Unit, modifier: Modifier = Modifier) {
    val tv = state.current
    val locale = LocalConfiguration.current.locales[0]
    var confirmCleanAgain by rememberSaveable { mutableStateOf(false) }
    if (confirmCleanAgain) {
        AlertDialog(
            onDismissRequest = { confirmCleanAgain = false },
            title = { Text(stringResource(R.string.manage_clean_again_confirm_title)) },
            text = { Text(stringResource(R.string.manage_clean_again_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmCleanAgain = false
                    onIntent(ManageIntent.CleanAgain)
                }) { Text(stringResource(R.string.manage_clean_again_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCleanAgain = false }) {
                    Text(stringResource(R.string.manage_clean_again_confirm_no))
                }
            },
        )
    }
    ScreenScaffold(Glow.Tv, modifier, topBar = {
        CytTopBar(
            center = { if (tv != null) TvStatusChip(tv.name, tv.chip.toTvStatus()) },
            trailing = { CytIconButton(CytIcons.Settings, stringResource(R.string.manage_settings_cd), { onIntent(ManageIntent.AppSettings) }) },
        )
    }) {
        ScreenTitle(stringResource(R.string.manage_title), titleTop)
        if (state.offline) {
            Banner(
                stringResource(R.string.manage_offline_banner), BannerTone.NEUTRAL, Modifier.padding(top = 16.dp), icon = CytIcons.WifiOff,
                actionLabel = if (state.reconnecting) null else stringResource(R.string.manage_reconnect), onAction = { onIntent(ManageIntent.Reconnect) },
            )
            if (state.reconnecting) LiveLine(stringResource(R.string.manage_reconnecting))
        }
        if (tv != null) {
            val room = tv.room
            val stateWord = stringResource(if (tv.clean) R.string.manage_state_clean else R.string.manage_state_original)
            val checked = msg(R.string.manage_checked, "date" to shortDate(tv.checkedAtMs, locale))
            TvCard(
                name = if (room != null) msg(R.string.manage_tv_title, "tv" to tv.name, "room" to room) else msg(R.string.manage_tv_title_noroom, "tv" to tv.name),
                statusLine = "$stateWord. $checked.",
                thumbnail = rememberPng(tv.thumbnail),
                thumbnailDescription = msg(R.string.manage_thumbnail_cd, "tv" to tv.name),
                modifier = Modifier.padding(top = 20.dp),
                level = stringResource(if (tv.level == Level.CUSTOM) R.string.manage_level_custom else R.string.manage_level_simple),
                onClick = { onIntent(ManageIntent.RefreshThumbnail) },
            )
            // Navigation into the wizard, whose own "Make it clean" is the guarded action (R5-W8 O1).
            // 0.4.7 (PM 11): "Run Setup again" stays visible for every TV, the one name for the way back in.
            // 0.4.7 (StockHomeBack): the TV turned its own home screen back on, so Run Setup again is the way back.
            if (!tv.clean || tv.stockHomeBack) PrimaryButton(stringResource(R.string.manage_clean_again), { confirmCleanAgain = true }, Modifier.padding(top = 16.dp), guardObscured = false)
            else SecondaryButton(stringResource(R.string.manage_clean_again), { onIntent(ManageIntent.CleanAgain) }, Modifier.padding(top = 16.dp))

            SecondaryButton("Диагностика", { onIntent(ManageIntent.Open(ManageSection.DIAGNOSTICS)) }, Modifier.padding(top = 8.dp))
            SecondaryButton("ADB-терминал", { onIntent(ManageIntent.Open(ManageSection.TERMINAL)) }, Modifier.padding(top = 8.dp))

            // 0.3.2 B1: an unlisted TV (no exact profile) invites the person to help add it.
            // 0.4.7 (must 4): once its report was sent, the banner says when and that the issue is
            // where news comes; sending again stays one tap away.
            if (tv.helpAddTv) {
                val sent = tv.reportSentAtMs
                Banner(if (sent != null) msg(R.string.manage_report_sent_banner, "date" to shortDate(sent, locale)) else stringResource(R.string.manage_help_add_tv_banner),
                    BannerTone.INFO, Modifier.padding(top = 16.dp),
                    actionLabel = stringResource(if (sent != null) R.string.manage_send_again else R.string.manage_help_add_tv), onAction = { onIntent(ManageIntent.HelpAddTv) })
            }
            // 0.4.8 (Restarts): what the app counted across this TV's restarts. A restart that failed comes first,
            // with Report a problem; else, once one held, "Tell us it worked" opens the confirmation's preview.
            tv.restarts?.let { r -> RestartsBanner(r, onIntent) }
            // 0.4.6: on this connect a setup wizard claims Home while the TV's own home screen is off
            // (WizardHome). The way back sits above the rows, like the drift banner's "Restore mine";
            // its button writes to the TV, so it is guarded.
            if (tv.wizardHome) {
                val title = stringResource(R.string.manage_wizard_home_title)
                val body = stringResource(R.string.manage_wizard_home_body)
                Banner(
                    buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(title) }; append("\n"); append(body) },
                    BannerTone.WARNING, Modifier.padding(top = 16.dp),
                    actionLabel = if (state.switchingHome) null else stringResource(R.string.manage_wizard_home_button),
                    onAction = { onIntent(ManageIntent.SwitchStockHomeOn) }, guardAction = true,
                )
                if (state.switchingHome) LiveLine(stringResource(R.string.manage_wizard_home_working))
            }

            ListGroup(Modifier.padding(top = 16.dp)) {
                // 0.3.3 D2: without the new home screen there is no dock to name; the row opens the reason.
                // 0.4.7 (UX finding 8): installed but not in use says the TV's own is in use; and when the
                // TV turned its own back on behind this app (StockHomeBack), the row says that.
                ListRow(stringResource(R.string.manage_row_home),
                    subtitle = when {
                        tv.stockHomeBack -> stringResource(R.string.manage_row_home_stock_back)
                        tv.homeHelperOn -> stringResource(R.string.manage_row_home_helper)   // RFC-HELPER-1 (test build)
                        tv.ownHome -> stringResource(R.string.manage_row_home_own)
                        tv.homeInstalledNotInUse -> stringResource(R.string.manage_row_home_not_in_use)
                        else -> tv.dockNames.joinToString(", ").ifEmpty { null }
                    },
                    onClick = { onIntent(ManageIntent.Open(ManageSection.HOME_SCREEN)) })
                ListDivider()
                // STORES-PLAN 1: the Play build has no add-ons, so no row that leads to them.
                // UX finding 9: without the new home screen a card shows as an app, and the row says so.
                if (state.addOns) {
                    ListRow(stringResource(R.string.manage_row_cards), subtitle = if ((tv.ownHome || tv.homeInstalledNotInUse) && !tv.homeHelperOn) stringResource(R.string.manage_row_cards_own_home) else null,
                        onClick = { onIntent(ManageIntent.Open(ManageSection.MODULES)) })
                    ListDivider()
                }
                // WP4 (C6): what the list for this TV now keeps on, as one line into Switched off.
                if (tv.betterBackOn > 0) {
                    ListRow(msg(R.string.manage_row_better_back_on, "count" to tv.betterBackOn), onClick = { onIntent(ManageIntent.Open(ManageSection.SWITCHED_OFF)) })
                    ListDivider()
                }
                ListRow(msg(R.string.manage_row_switched_off, "count" to tv.switchedOff), subtitle = stringResource(R.string.manage_row_switched_off_sub),
                    onClick = { onIntent(ManageIntent.Open(ManageSection.SWITCHED_OFF)) })
                ListDivider()
                ListRow(stringResource(R.string.manage_row_leftovers), subtitle = stringResource(R.string.manage_row_leftovers_sub),
                    onClick = { onIntent(ManageIntent.Open(ManageSection.LEFTOVERS)) })
                ListDivider()
                ListRow(stringResource(R.string.manage_row_restore), subtitle = tv.restorePointAtMs?.let { msg(R.string.manage_row_restore_sub, "date" to shortDateTime(it, locale)) },
                    onClick = { onIntent(ManageIntent.Open(ManageSection.RESTORE_POINT)) })
                ListDivider()
                ListRow(stringResource(R.string.manage_row_tvsettings), onClick = { onIntent(ManageIntent.Open(ManageSection.TV_SETTINGS)) })
            }
        }
        val others = state.cards.filter { it.id != tv?.id }
        ListGroup(Modifier.padding(top = 12.dp, bottom = 16.dp)) {
            others.forEach { other ->
                ListRow(other.name, subtitle = other.room, onClick = { onIntent(ManageIntent.Select(other.id)) })
                ListDivider()
            }
            LinkRow(stringResource(R.string.manage_add_tv), { onIntent(ManageIntent.SetUpAnother) }, chevron = false, minHeight = 56.dp)
        }
    }

}

// 0.4.8: the restart count's banner on Manage. Neither action writes to the TV: one opens the preview, the other the
// prefilled problem form.
@Composable
private fun RestartsBanner(r: tv.cleanyour.core.flows.RestartTally, onIntent: (ManageIntent) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    when {
        r.lastFailed && r.failed > 0 -> {
            val title = stringResource(R.string.manage_restart_failed)
            Banner(
                buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(title) }; append("\n"); append(stringResource(R.string.manage_restart_failed_body)) },
                BannerTone.WARNING, Modifier.padding(top = 16.dp),
                actionLabel = stringResource(R.string.manage_restart_report), onAction = { onIntent(ManageIntent.ReportRestartFailed(title)) },
            )
        }
        r.held > 0 -> {
            val told = r.toldAtMs
            val body = if (told != null) msg(R.string.manage_restarts_told, "date" to shortDate(told, locale)) else stringResource(R.string.manage_restarts_ask)
            val action = when {
                told == null -> stringResource(R.string.manage_restarts_tell)
                r.held > r.toldHeld -> stringResource(R.string.manage_restarts_tell_again)
                else -> null
            }
            Banner(
                buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(msg(R.string.manage_restarts_held, "count" to r.held)) }; append("\n"); append(body) },
                BannerTone.SUCCESS, Modifier.padding(top = 16.dp),
                actionLabel = action, onAction = { onIntent(ManageIntent.TellUsItWorked) },
            )
        }
    }
}

// A Manage write that paused left its run open (R5-W8 O2): every later write on that TV would be
// refused, so the app lays this card over whatever screen asked. A setup run opens the wizard's
// resume card instead, which owns the home screen check.
@Composable
// 0.4.6: `onReport` gets the card's title, for the prefilled GitHub form (ReportContext).
fun OpenWriteSheet(open: OpenWrite, onAction: (OpenWriteAction) -> Unit, onOpenSetup: () -> Unit, onDismiss: () -> Unit, onReport: (String) -> Unit = {}) {
    // 0.4.6: scrolls, so "Report a problem" under the card stays reachable at 200% font.
    CytBottomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) { OpenWriteContent(open, onAction, onOpenSetup, onDismiss, onReport = onReport) }
    }
}

@Composable
internal fun ColumnScope.OpenWriteContent(
    open: OpenWrite, onAction: (OpenWriteAction) -> Unit, onOpenSetup: () -> Unit, onDismiss: () -> Unit,
    initiallyAsking: OpenWriteAction? = null, onReport: (String) -> Unit = {},
) {
    val setup = open.kind == PlanKind.SETUP
    // QA of 0.4.5: a run paused STALE (the TV changed after we read it) is checked again, never
    // carried on; with no step done it says nothing was changed and offers no undo.
    val stale = !setup && open.reason == PauseReason.STALE
    val body = when {
        open.notTaken -> stringResource(R.string.openwrite_not_taken)
        setup -> msg(R.string.openwrite_body_setup, "tv" to open.tvName)
        stale && open.nothingDone -> stringResource(R.string.openwrite_body_stale_nothing)
        stale -> stringResource(R.string.openwrite_body_stale)
        open.reason == PauseReason.CONNECTION_LOST -> stringResource(R.string.openwrite_body_lost)
        else -> stringResource(R.string.openwrite_body)
    }
    val title = msg(if (stale) R.string.openwrite_title_stale else R.string.openwrite_title, "tv" to open.tvName)
    // 0.4.7 (UX finding 19): a look that did not reach the TV (an ApplyTheme run paused, not STALE)
    // says so by name, with "Send it again" and "Undo".
    val look = !setup && !stale && open.kind == PlanKind.THEME && open.tookHome == null
    Gap(8.dp)
    if (look) {
        var asking by rememberSaveable(open.planId.value) { mutableStateOf(initiallyAsking) }
        val pending = asking
        val question = pending?.let { Confirmations.forOpenWrite(it) }
        if (pending != null && question != null && !open.busy) {
            ConfirmQuestionFor(question, onConfirm = { asking = null; onAction(pending) }, onCancel = { asking = null })
            return
        }
        fun act(a: OpenWriteAction) { if (Confirmations.forOpenWrite(a) != null) asking = a else onAction(a) }
        val lookTitle = msg(R.string.openwrite_title_look, "tv" to open.tvName)
        StopCard(lookTitle, if (open.notTaken) stringResource(R.string.openwrite_not_taken) else stringResource(R.string.openwrite_body_look),
            primaryLabel = if (open.busy) null else stringResource(R.string.openwrite_send_again), onPrimary = { act(OpenWriteAction.CARRY_ON) },
            secondaryLabel = if (open.busy) null else stringResource(R.string.action_undo), onSecondary = { act(OpenWriteAction.UNDO) },
            tertiaryLabel = if (open.busy) null else stringResource(R.string.openwrite_stop), onTertiary = { act(OpenWriteAction.STOP_HERE) },
            detailsLabel = if (open.busy) null else stringResource(R.string.openwrite_report), onDetails = { onReport(lookTitle) },
            busyText = if (open.busy) stringResource(R.string.openwrite_busy) else null)
    } else if (setup) {
        StopCard(title, body,
            primaryLabel = stringResource(R.string.openwrite_open_setup), onPrimary = onOpenSetup,
            tertiaryLabel = stringResource(R.string.openwrite_later), onTertiary = onDismiss,
            // 0.3.2 B2: a setup that would not finish is worth a report (issue #2).
            detailsLabel = stringResource(R.string.openwrite_report), onDetails = { onReport(title) },
            primaryGuarded = false)   // navigation: it only opens the wizard's resume card
    } else if (open.tookHome != null) {
        // 0.4.6: the app this put back switched on took the Home button. The buttons say exactly what
        // they do, so neither asks first: switch it off again (the run's undo) or keep it (stop here).
        val app = open.tookHome.orEmpty()
        StopCard(msg(R.string.openwrite_title_took_home, "app" to app),
            if (open.notTaken) stringResource(R.string.openwrite_not_taken) else msg(R.string.openwrite_body_took_home, "app" to app),
            primaryLabel = if (open.busy) null else stringResource(R.string.openwrite_switch_off_again), onPrimary = { onAction(OpenWriteAction.UNDO) },
            tertiaryLabel = if (open.busy) null else stringResource(R.string.openwrite_keep_it), onTertiary = { onAction(OpenWriteAction.STOP_HERE) },
            busyText = if (open.busy) stringResource(R.string.openwrite_busy) else null)
    } else {
        // "Undo what we did" and "Stop here" ask first, in this same sheet; the action is sent on yes.
        var asking by rememberSaveable(open.planId.value) { mutableStateOf(initiallyAsking) }
        val pending = asking
        val question = pending?.let { Confirmations.forOpenWrite(it) }
        if (pending != null && question != null && !open.busy) {
            ConfirmQuestionFor(question, onConfirm = { asking = null; onAction(pending) }, onCancel = { asking = null })
            return
        }
        fun act(a: OpenWriteAction) { if (Confirmations.forOpenWrite(a) != null) asking = a else onAction(a) }
        StopCard(title, body,
            primaryLabel = if (open.busy) null else stringResource(if (stale) R.string.openwrite_check_again else R.string.openwrite_carry_on), onPrimary = { act(OpenWriteAction.CARRY_ON) },
            secondaryLabel = if (open.busy || (stale && open.nothingDone)) null else stringResource(R.string.openwrite_undo), onSecondary = { act(OpenWriteAction.UNDO) },
            tertiaryLabel = if (open.busy) null else stringResource(R.string.openwrite_stop), onTertiary = { act(OpenWriteAction.STOP_HERE) },
            // 0.4.6: a paused change is worth a report too, with the card and the step it paused at.
            detailsLabel = if (open.busy) null else stringResource(R.string.openwrite_report), onDetails = { onReport(title) },
            busyText = if (open.busy) stringResource(R.string.openwrite_busy) else null)
    }
}

// M4 Switched off: "Put back" is one op with a 5 s undo snackbar (the app shows the snackbar).
@Composable
fun SwitchedOffScreen(state: SwitchedOffState, onIntent: (SwitchedOffIntent) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(Glow.Tv, modifier, topBar = { CytTopBar(onBack = onBack) }) {
        ScreenTitle(msg(R.string.switchedoff_title, "count" to state.count), titleTop)
        if (state.loading) {
            Box(Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) { Spinner(size = 24.dp) }
            return@ScreenScaffold
        }
        if (state.groups.isEmpty() && state.askGroups.isEmpty()) {
            Lead(stringResource(R.string.switchedoff_empty), Modifier.padding(top = 12.dp))
            Body(stringResource(R.string.switchedoff_empty_sub), Modifier.padding(top = 8.dp))
        } else {
            Lead(stringResource(R.string.switchedoff_intro), Modifier.padding(top = 12.dp))
        }
        state.groups.forEach { g ->
            // WP4 (C6): "Better back on" at the top, each row with our reason and the ordinary PutBack.
            if (g.id == OffGroup.BETTER_BACK_ON) { BetterBackOnGroup(g, state.busy, onIntent); return@forEach }
            SectionLabel(g.title.ifEmpty { stringResource(R.string.switchedoff_group_other) })
            ListGroup {
                g.rows.forEachIndexed { i, r ->
                    if (i > 0) ListDivider()
                    val cd = msg(R.string.switchedoff_put_back_cd, "name" to r.name)
                    ListRow(r.name, subtitle = r.description, trailing = {
                        if (state.busy == r.pkg) Box(Modifier.padding(horizontal = 16.dp)) { Spinner() }
                        else TertiaryButton(stringResource(R.string.switchedoff_put_back), { onIntent(SwitchedOffIntent.PutBack(r.pkg)) },
                            Modifier.semantics { contentDescription = cd }, enabled = state.busy == null)
                    })
                }
            }
        }
        // Custom adds the ask groups with Off / Kept pills and the package names in grey (D2).
        state.askGroups.forEach { g ->
            val group = DiffGroup(g.id, g.title, g.rows.map { DiffItem(it.pkg.value, it.name, it.description.orEmpty(), it.pkg.value, it.off) })
            DiffGroupSection(
                group, { item -> if (state.busy == null) onIntent(SwitchedOffIntent.SetOff(PackageName(item.key), !item.off)) },
                Modifier.padding(top = 20.dp), showPackageNames = true,
            )
        }
        Gap(24.dp)
    }
}

@Composable
private fun BetterBackOnGroup(g: OffGroup, busy: PackageName?, onIntent: (SwitchedOffIntent) -> Unit) {
    SectionLabel(stringResource(R.string.switchedoff_group_better))
    ListGroup {
        g.rows.forEachIndexed { i, r ->
            if (i > 0) ListDivider()
            val cd = msg(R.string.switchedoff_switch_back_on_cd, "name" to r.name)
            val kept = stringResource(R.string.switchedoff_better_kept)
            ListRow(r.name, subtitle = listOfNotNull(r.reason, kept).joinToString(" "), trailing = {
                if (busy == r.pkg) Box(Modifier.padding(horizontal = 16.dp)) { Spinner() }
                else TertiaryButton(stringResource(R.string.switchedoff_switch_back_on), { onIntent(SwitchedOffIntent.PutBack(r.pkg)) },
                    Modifier.semantics { contentDescription = cd }, enabled = busy == null)
            })
        }
    }
}

// M5 Check for leftovers (D22).
@Composable
fun LeftoversScreen(state: LeftoversState, onIntent: (LeftoversIntent) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val bottom: (@Composable ColumnScope.() -> Unit)? = when (state) {
        is LeftoversState.Found -> ({
            ActionColumn {
                PrimaryButton(stringResource(R.string.leftovers_switch_off), { onIntent(LeftoversIntent.SwitchOff) })
                TertiaryButton(stringResource(R.string.leftovers_not_now), { onIntent(LeftoversIntent.NotNow) })
            }
        })
        LeftoversState.Failed -> ({ SecondaryButton(stringResource(R.string.leftovers_title), { onIntent(LeftoversIntent.CheckAgain) }) })
        else -> null
    }
    ScreenScaffold(Glow.Tv, modifier, topBar = { CytTopBar(onBack = onBack) }, bottomBar = bottom) {
        ScreenTitle(stringResource(R.string.leftovers_title), titleTop)
        when (state) {
            LeftoversState.Checking -> LiveLine(stringResource(R.string.leftovers_checking))
            is LeftoversState.Found -> {
                Lead(msg(R.string.leftovers_found, "count" to state.names.size), Modifier.padding(top = 12.dp))
                ListGroup(Modifier.padding(top = 20.dp)) {
                    state.names.forEachIndexed { i, name ->
                        if (i > 0) ListDivider()
                        ListRow(name)
                    }
                }
            }
            LeftoversState.Nothing -> Lead(stringResource(R.string.leftovers_none), Modifier.padding(top = 12.dp))
            is LeftoversState.Working -> {
                LiveLine(stringResource(R.string.leftovers_checking))
                ProgressBar(state.percent / 100f, Modifier.padding(top = 16.dp))
            }
            is LeftoversState.Done -> CheckLine(stringResource(R.string.leftovers_done), Modifier.padding(top = 20.dp, start = 4.dp))
            LeftoversState.Failed -> Lead(stringResource(R.string.leftovers_error), Modifier.padding(top = 12.dp))
        }
    }
}

// M7 TV settings (D46; "Keep debugging on" is Expert, 0.2, and absent). The level choice carries
// the one-line explanation of each level.
@Composable
fun TvSettingsScreen(state: TvSettingsState, onIntent: (TvSettingsIntent) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    var name by rememberSaveable(state.name) { mutableStateOf(state.name) }
    var room by rememberSaveable(state.room) { mutableStateOf(state.room.orEmpty()) }
    ScreenScaffold(Glow.Tv, modifier, topBar = { CytTopBar(onBack = onBack) }) {
        ScreenTitle(stringResource(R.string.tvsettings_title), titleTop)
        SectionLabel(stringResource(R.string.tvsettings_name_room))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CytTextField(name, { name = it.take(40) }, stringResource(R.string.tvsettings_name_label))
            CytTextField(room, { room = it.take(40) }, stringResource(R.string.tvsettings_room_label))
        }
        if (name != state.name || room != state.room.orEmpty()) {
            SecondaryButton(stringResource(R.string.action_done), { onIntent(TvSettingsIntent.Rename(name, room)) }, Modifier.padding(top = 12.dp), enabled = name.isNotBlank())
        }
        SectionLabel(stringResource(R.string.tvsettings_level_label))
        ChoiceList(
            listOf(
                ChoiceOption(Level.SIMPLE.name, stringResource(R.string.tvsettings_level_simple), stringResource(R.string.manage_level_simple_note), icon = null),
                ChoiceOption(Level.CUSTOM.name, stringResource(R.string.tvsettings_level_custom), stringResource(R.string.manage_level_custom_note), icon = null),
            ),
            state.level.name,
            { onIntent(TvSettingsIntent.SetLevel(Level.valueOf(it.key))) },
        )
        Body(stringResource(R.string.tvsettings_level_note), Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp))
        ListGroup(Modifier.padding(top = 20.dp)) {
            ListRow(stringResource(R.string.tvsettings_address), subtitle = state.lastSeenAtMs?.let { msg(R.string.tvsettings_last_seen, "date" to shortDateTime(it, locale)) },
                value = state.address)
        }
        SecondaryButton(stringResource(R.string.tvsettings_forget), { onIntent(TvSettingsIntent.AskForget) }, Modifier.padding(top = 24.dp), enabled = !state.forgetting)
        Body(stringResource(R.string.tvsettings_forget_explain), Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp, bottom = 24.dp))
    }
    if (state.confirmingForget) CytBottomSheet({ onIntent(TvSettingsIntent.CancelForget) }) { ForgetContent(state.name, onIntent) }
}

@Composable
internal fun ColumnScope.ForgetContent(tvName: String, onIntent: (TvSettingsIntent) -> Unit) {
    SheetHeader(msg(R.string.tvsettings_forget_title, "tv" to tvName))
    Body(stringResource(R.string.tvsettings_forget_explain), Modifier.padding(top = 8.dp))
    ActionColumn(Modifier.padding(top = 20.dp)) {
        PrimaryButton(stringResource(R.string.tvsettings_forget_confirm), { onIntent(TvSettingsIntent.Forget) })
        TertiaryButton(stringResource(R.string.action_cancel), { onIntent(TvSettingsIntent.CancelForget) }, quiet = true)
    }
}

// M8 App settings (D12, F2, F13). The Reset my key confirmation is FLAG_SECURE (D35, set by the app).
@Composable
// RFC-REACH-1: `details` and `onDetails` drive "Connection details" (the app collects and copies or shares the block).
fun AppSettingsScreen(state: AppSettingsState, onIntent: (AppSettingsIntent) -> Unit, onBack: () -> Unit, onOpenRelease: () -> Unit, modifier: Modifier = Modifier,
    details: DetailsUi = DetailsUi(), onDetails: (share: Boolean) -> Unit = {}) {
    var licences by rememberSaveable { mutableStateOf(false) }
    var connection by rememberSaveable { mutableStateOf(false) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(Glow.Tv, modifier, topBar = { CytTopBar(onBack = onBack) }) {
        ScreenTitle(stringResource(R.string.appsettings_title), titleTop)
        ListGroup(Modifier.padding(top = 20.dp)) {
            SwitchRow(stringResource(R.string.appsettings_large_text), state.prefs.largeTextFollowsSystem, { onIntent(AppSettingsIntent.SetLargeText(it)) },
                subtitle = stringResource(R.string.appsettings_large_text_note))
            ListDivider()
            SwitchRow(stringResource(R.string.appsettings_haptics), state.prefs.haptics, { onIntent(AppSettingsIntent.SetHaptics(it)) },
                subtitle = stringResource(R.string.appsettings_haptics_note))
        }
        SectionLabel(stringResource(R.string.appsettings_about))
        ListGroup {
            ListRow(msg(R.string.appsettings_version, "version" to state.version))
            ListDivider()
            ListRow(stringResource(R.string.appsettings_launcher_pin_label))
            MonospaceBlock(
                listOf(msg(R.string.appsettings_launcher_pin_line, "package" to state.launcherPkg, "version" to state.launcherVersion, "digest" to state.launcherDigest)),
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
            ListDivider()
            ListRow(stringResource(R.string.appsettings_key_label), subtitle = stringResource(when (state.keyBacking) {
                "STRONGBOX" -> R.string.appsettings_key_strongbox
                "TEE" -> R.string.appsettings_key_tee
                else -> R.string.appsettings_key_wrapped
            }))
            if (state.keyFingerprint.isNotEmpty()) MonospaceBlock(listOf(state.keyFingerprint), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
            // STORES-PLAN 1: the Play build is updated by Google Play and has no update check.
            if (state.updateCheck) {
                ListDivider()
                val update = state.update
                ListRow(stringResource(R.string.appsettings_check_updates), subtitle = when (update) {
                    UpdateCheck.Checking -> stringResource(R.string.appsettings_checking)
                    is UpdateCheck.Available -> msg(R.string.appsettings_update_available, "version" to update.version)
                    UpdateCheck.Latest -> stringResource(R.string.appsettings_up_to_date)
                    UpdateCheck.Failed -> stringResource(R.string.appsettings_update_error)
                    UpdateCheck.Idle -> null
                }, trailing = if (update == UpdateCheck.Checking) ({ Spinner() }) else null,
                    onClick = { if (update is UpdateCheck.Available) onOpenRelease() else onIntent(AppSettingsIntent.CheckUpdates) })
            }
        }
        ListGroup(Modifier.padding(top = 12.dp)) {
            ListRow(stringResource(R.string.appsettings_licences), onClick = { licences = true })
            ListDivider()
            ListRow(stringResource(R.string.appsettings_privacy), onClick = { privacy = true })
            ListDivider()
            ListRow(stringResource(R.string.appsettings_report), subtitle = stringResource(R.string.appsettings_report_note),
                onClick = { onIntent(AppSettingsIntent.ReportProblem) })
            ListDivider()
            ListRow(stringResource(R.string.appsettings_details), subtitle = stringResource(R.string.appsettings_details_note),
                onClick = { connection = true })
        }
        ListGroup(Modifier.padding(top = 12.dp, bottom = 24.dp)) {
            ListRow(stringResource(R.string.appsettings_reset_key), subtitle = stringResource(R.string.appsettings_reset_key_note),
                onClick = { onIntent(AppSettingsIntent.Ask(AppConfirm.RESET_KEY)) })
            ListDivider()
            ListRow(stringResource(R.string.appsettings_delete_all), subtitle = stringResource(R.string.appsettings_delete_all_note),
                onClick = { onIntent(AppSettingsIntent.Ask(AppConfirm.DELETE_EVERYTHING)) })
        }
    }
    if (licences) CytBottomSheet({ licences = false }) { LicencesContent() }
    if (privacy) CytBottomSheet({ privacy = false }) { PrivacyContent(online = state.updateCheck || state.addOns) }
    if (connection) CytBottomSheet({ connection = false }) { DetailsContent(details, onDetails) }
    state.confirm?.let { what ->
        CytBottomSheet({ onIntent(AppSettingsIntent.CancelConfirm) }) { ConfirmContent(what, state.working, onIntent) }
    }
}

@Composable
internal fun ColumnScope.LicencesContent() {
    SheetHeader(stringResource(R.string.appsettings_licences))
    ListGroup(Modifier.padding(top = 16.dp)) {
        listOf(R.string.appsettings_licence_app, R.string.appsettings_licence_font, R.string.appsettings_licence_pictures, R.string.appsettings_licence_apache,
            R.string.appsettings_licence_bouncycastle)
            .forEachIndexed { i, id ->
                if (i > 0) ListDivider()
                ListRow(stringResource(id))
            }
    }
}

@Composable
internal fun ColumnScope.PrivacyContent(online: Boolean = true) {
    SheetHeader(stringResource(R.string.appsettings_privacy))
    // `online`: the build checks GitHub for updates or downloads add-ons from it (STORES-PLAN 1).
    Body(stringResource(if (online) R.string.appsettings_privacy_text else R.string.appsettings_privacy_text_offline), Modifier.padding(top = 8.dp),
        color = CytTheme.colors.textPrimary)
}

@Composable
internal fun ColumnScope.ConfirmContent(what: AppConfirm, working: Boolean, onIntent: (AppSettingsIntent) -> Unit) {
    val reset = what == AppConfirm.RESET_KEY
    SheetHeader(stringResource(if (reset) R.string.appsettings_reset_key_title else R.string.appsettings_delete_all_title))
    Body(stringResource(if (reset) R.string.appsettings_reset_key_note else R.string.appsettings_delete_all_note), Modifier.padding(top = 8.dp))
    ActionColumn(Modifier.padding(top = 20.dp)) {
        PrimaryButton(stringResource(if (reset) R.string.appsettings_reset_key_confirm else R.string.appsettings_delete_all_confirm),
            { onIntent(if (reset) AppSettingsIntent.ResetKey else AppSettingsIntent.DeleteEverything) }, enabled = !working)
        TertiaryButton(stringResource(R.string.action_cancel), { onIntent(AppSettingsIntent.CancelConfirm) }, quiet = true)
    }
}


@Composable
private fun MetricRing(title: String, usedPercent: Int?, detail: String) {
    val value = usedPercent?.coerceIn(0, 100)
    Column(
        modifier = Modifier.width(144.dp).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier.width(92.dp).height(92.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color(0xFF39332A),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke,
                )
                if (value != null) {
                    drawArc(
                        color = when {
                            value >= 90 -> Color(0xFFE36B55)
                            value >= 75 -> Color(0xFFE6B85C)
                            else -> Color(0xFFD6A84F)
                        },
                        startAngle = -90f,
                        sweepAngle = 3.6f * value,
                        useCenter = false,
                        style = stroke,
                    )
                }
            }
            Text(value?.let { "$it%" } ?: "—", color = CytTheme.colors.textPrimary, fontWeight = FontWeight.Bold)
        }
        Text(title, color = CytTheme.colors.textPrimary, fontWeight = FontWeight.SemiBold)
        Text(detail, color = CytTheme.colors.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

private fun diagnosticSize(mb: Int?): String = when {
    mb == null -> "нет данных"
    mb >= 1024 -> "%.1f ГБ".format(java.util.Locale.ROOT, mb / 1024.0)
    else -> "$mb МБ"
}

// Unified read-only diagnostics dashboard. The full scan runs every probe; each section can
// also be refreshed independently. HOME diagnostics never change the default launcher or packages.
@Composable
fun DiagnosticsScreen(state: ManageState, onIntent: (ManageIntent) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val tv = state.current
    // Collect the first health sample as soon as the diagnostics screen opens.
    // The button remains available for an explicit refresh.
    LaunchedEffect(tv?.id, state.offline) {
        if (tv != null && !state.offline) onIntent(ManageIntent.CheckHealth)
    }
    ScreenScaffold(Glow.Tv, modifier, topBar = { CytTopBar(onBack = onBack, center = { if (tv != null) TvStatusChip(tv.name, tv.chip.toTvStatus()) }) }) {
        ScreenTitle("Диагностика", titleTop)
        Body("Единый отчёт: производительность, память, сеть, автозапуск и домашний экран. Проверки только читают данные — настройки и приложения не меняются.", Modifier.padding(top = 8.dp))
        if (state.offline) Banner(stringResource(R.string.manage_offline_banner), BannerTone.WARNING, Modifier.padding(top = 12.dp))
        PrimaryButton("Запустить полную диагностику", {
            onIntent(ManageIntent.CheckHealth)
            onIntent(ManageIntent.CheckNetworkDiagnostics)
            onIntent(ManageIntent.CheckStartupReceivers)
            onIntent(ManageIntent.CheckHomeDiagnostics)
        }, Modifier.padding(top = 16.dp), enabled = !state.offline && !state.healthLoading && !state.networkDiagnosticsLoading && !state.startupReceiversLoading && !state.homeDiagnosticsLoading)

        SectionLabel("Состояние и производительность")
        if (state.healthLoading) LiveLine("Собираем сведения о состоянии телевизора…")
        if (state.healthError) Banner("Не удалось получить данные о состоянии ТВ.", BannerTone.WARNING, Modifier.padding(top = 8.dp))
        state.health?.let { h ->
            ListGroup(Modifier.padding(top = 4.dp)) {
                ListRow("Общая оценка", value = h.score?.let { "$it / 100" } ?: "Недостаточно данных")
                h.score?.let { ProgressBar((it / 100f).coerceIn(0f, 1f), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) }
                ListDivider()
                val totalRam = h.totalRamMb
                val availableRam = h.availableRamMb
                val ramKnown = totalRam != null && availableRam != null && totalRam > 0
                ListRow("Оперативная память", value = if (ramKnown) "$availableRam из $totalRam МБ свободно" else "Нет данных")
                if (ramKnown) ProgressBar((availableRam!!.toFloat() / totalRam!!).coerceIn(0f, 1f), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                ListDivider()
                val totalStorage = h.totalStorageMb
                val availableStorage = h.availableStorageMb
                val storageKnown = totalStorage != null && availableStorage != null && totalStorage > 0
                ListRow("Внутренняя память (/data)", value = if (storageKnown) "$availableStorage из $totalStorage МБ свободно" else "Нет данных")
                if (storageKnown) ProgressBar((availableStorage!!.toFloat() / totalStorage!!).coerceIn(0f, 1f), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                ListDivider()
                ListRow("Нагрузка CPU", value = h.cpuLoadAverage?.let { "%.2f".format(java.util.Locale.ROOT, it) } ?: "Нет данных")
                ListDivider()
                ListRow("Температура", value = h.temperatureCelsius?.let { "%.1f °C".format(java.util.Locale.ROOT, it) } ?: "Нет данных")
                ListDivider()
                ListRow("Интернет", value = when (h.internetReachable) { true -> "Доступен"; false -> "Нет доступа"; null -> "Неизвестно" })
            }
            val totalRam = h.totalRamMb
            val availableRam = h.availableRamMb
            val ramUsed = if (totalRam != null && availableRam != null && totalRam > 0) {
                (((totalRam - availableRam).coerceAtLeast(0) * 100f) / totalRam).toInt()
            } else null
            val totalStorage = h.totalStorageMb
            val availableStorage = h.availableStorageMb
            val storageUsed = if (totalStorage != null && availableStorage != null && totalStorage > 0) {
                (((totalStorage - availableStorage).coerceAtLeast(0) * 100f) / totalStorage).toInt()
            } else null
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                MetricRing("ОЗУ", ramUsed, if (totalRam != null && availableRam != null) {
                    "Свободно ${diagnosticSize(availableRam)} из ${diagnosticSize(totalRam)}"
                } else "Данные недоступны")
                MetricRing("Память ТВ", storageUsed, if (totalStorage != null && availableStorage != null) {
                    "Свободно ${diagnosticSize(availableStorage)} из ${diagnosticSize(totalStorage)}"
                } else "Данные /data недоступны")
            }
            if (h.warnings.isNotEmpty()) Banner(h.warnings.joinToString("\n"), BannerTone.WARNING, Modifier.padding(top = 8.dp))
        }
        SecondaryButton("Обновить состояние ТВ", { onIntent(ManageIntent.CheckHealth) }, Modifier.padding(top = 8.dp), enabled = !state.healthLoading && !state.offline)

        SectionLabel("Сеть и подключение")
        if (state.networkDiagnosticsLoading) LiveLine("Проверяем сеть…")
        if (state.networkDiagnosticsError) Banner("Не удалось проверить сеть.", BannerTone.WARNING, Modifier.padding(top = 8.dp))
        state.networkDiagnostics?.let { n ->
            ListGroup(Modifier.padding(top = 4.dp)) {
                ListRow("Маршрут по умолчанию", value = when (n.hasDefaultRoute) { true -> "Есть"; false -> "Не найден"; null -> "Нет данных" })
                ListDivider()
                ListRow("DNS", value = when (n.dnsResolved) { true -> "Работает"; false -> "Ошибка"; null -> "Нет данных" })
                ListDivider()
                ListRow("Доступ в интернет", value = when (n.internetReachable) { true -> "Есть"; false -> "Нет"; null -> "Неизвестно" })
                ListDivider()
                ListRow("Потери пакетов", value = n.packetLossPercent?.let { "$it%" } ?: "Нет данных")
                n.packetLossPercent?.let { ProgressBar((it / 100f).coerceIn(0f, 1f), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) }
                ListDivider()
                ListRow("Средняя задержка", value = n.averageLatencyMs?.let { "%.1f мс".format(java.util.Locale.ROOT, it) } ?: "Нет данных")
            }
        }
        SecondaryButton("Повторить проверку сети", { onIntent(ManageIntent.CheckNetworkDiagnostics) }, Modifier.padding(top = 8.dp), enabled = !state.networkDiagnosticsLoading && !state.offline)

        SectionLabel("Автозапуск приложений")
        if (state.startupReceiversLoading) LiveLine(stringResource(R.string.manage_startup_reading))
        if (state.startupReceiversError) Banner(stringResource(R.string.manage_startup_error), BannerTone.WARNING, Modifier.padding(top = 8.dp))
        state.startupReceivers?.let { inv ->
            ListGroup(Modifier.padding(top = 4.dp)) {
                ListRow("Обычная загрузка", value = when (inv.bootQuerySupported) { true -> "Проверено"; false -> "Не поддерживается"; null -> "Нет данных" })
                ListDivider()
                ListRow("Загрузка до разблокировки", value = when (inv.lockedBootQuerySupported) { true -> "Проверено"; false -> "Не поддерживается"; null -> "Нет данных" })
                ListDivider()
                ListRow("Найдено обработчиков", value = inv.receivers.size.toString())
            }
            Body(inv.receivers.joinToString("\n") { "${it.packageName} · ${it.component}" + if (it.lockedBoot) " · до разблокировки" else "" }
                .ifBlank { stringResource(R.string.manage_startup_empty) }, Modifier.padding(top = 8.dp))
        }
        SecondaryButton("Проверить автозапуск", { onIntent(ManageIntent.CheckStartupReceivers) }, Modifier.padding(top = 8.dp), enabled = !state.startupReceiversLoading && !state.offline)

        SectionLabel("Домашний экран — только проверка")
        if (state.homeDiagnosticsLoading) LiveLine("Читаем сведения о HOME и системных лаунчерах…")
        if (state.homeDiagnosticsError) Banner("Не удалось получить данные о домашнем экране. Проверь подключение к телевизору.", BannerTone.WARNING, Modifier.padding(top = 8.dp))
        state.homeDiagnostics?.let { d ->
            val locale = LocalLocale.current.platformLocale
            val resolved = d.resolution.resolved?.let { "${it.pkg.value}/${it.cls}" } ?: "Не определён"
            ListGroup(Modifier.padding(top = 4.dp)) {
                ListRow("Назначенный домашний экран", value = resolved)
                ListDivider()
                ListRow("Приложений, претендующих на HOME", value = d.resolution.claimants.size.toString())
                ListDivider()
                ListRow("Системных состояний пакетов", value = d.packageStates.size.toString())
            }
            SectionLabel("Претенденты на HOME")
            Body(d.resolution.claimants.joinToString("\n") { "${it.component.pkg.value}/${it.component.cls} · priority ${it.priority}" }
                .ifBlank { "Список претендентов пуст." }, Modifier.padding(top = 4.dp))
            SectionLabel("Состояние системных лаунчеров")
            Body(d.packageStates.entries.joinToString("\n") { (pkg, status) -> "$pkg · $status" }.ifBlank { "Нет данных" }, Modifier.padding(top = 4.dp))
            Body("Снято: ${java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", locale).format(java.util.Date(d.capturedAtMs))}. Настройки и приложения не менялись.", Modifier.padding(top = 8.dp))
            SecondaryButton("Скопировать диагностику настройки", { onIntent(ManageIntent.CopyHomeDiagnostics) }, Modifier.padding(top = 8.dp))
        }
        SecondaryButton("Проверить домашний экран", { onIntent(ManageIntent.CheckHomeDiagnostics) }, Modifier.padding(top = 8.dp), enabled = !state.homeDiagnosticsLoading && !state.offline)
    }
}

// Dedicated ADB terminal page for the currently selected TV.
@Composable
fun TerminalScreen(state: ManageState, onIntent: (ManageIntent) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val tv = state.current
    val clipboard = LocalClipboardManager.current
    var command by rememberSaveable(tv?.id?.value) { mutableStateOf("") }
    var pendingCommand by rememberSaveable(tv?.id?.value) { mutableStateOf<String?>(null) }
    fun submit(raw: String) {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || state.terminalRunning) return
        command = ""
        val risky = Regex("(?i)(^|[;&|]\\s*)(pm\\s+(disable-user|disable|uninstall|clear|enable|set-home)|cmd\\s+package\\s+(uninstall|disable-user)|settings\\s+put|rm\\s+-|reboot|setprop|svc\\s+power)").containsMatchIn(cleaned)
        if (risky) pendingCommand = cleaned else onIntent(ManageIntent.RunTerminalCommand(cleaned))
    }
    ScreenScaffold(Glow.Tv, modifier, topBar = { CytTopBar(onBack = onBack, center = { if (tv != null) TvStatusChip(tv.name, tv.chip.toTvStatus()) }) }) {
        ScreenTitle("ADB-терминал", titleTop)
        Body("Команды выполняются на выбранном телевизоре через активное ADB-подключение. Каждая команда запускается отдельно.", Modifier.padding(top = 8.dp))
        if (state.offline) Banner(stringResource(R.string.manage_offline_banner), BannerTone.WARNING, Modifier.padding(top = 12.dp))
        CytTextField(command, { command = it.take(512) }, "Введите ADB Shell-команду")
        PrimaryButton(if (state.terminalRunning) "Выполняется…" else "Выполнить", { submit(command) }, Modifier.padding(top = 8.dp))
        if (state.terminalRunning) LiveLine("Выполняем команду на телевизоре…")
        if (state.terminalOutput.isNotBlank()) {
            SectionLabel("Результат")
            MonospaceBlock(listOf(state.terminalOutput), Modifier.padding(top = 4.dp))
            SecondaryButton("Скопировать результат", {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(state.terminalOutput))
            }, Modifier.padding(top = 8.dp))
        }
        SectionLabel("Быстрые команды")
        listOf("pm list packages -3", "getprop ro.build.version.release", "df -h /data").forEach { cmd ->
            TertiaryButton(cmd, { submit(cmd) })
        }
        if (state.terminalHistory.isNotEmpty()) {
            SectionLabel("История команд")
            state.terminalHistory.forEach { cmd -> TertiaryButton(cmd, { command = cmd }) }
        }
    }
    pendingCommand?.let { cmd ->
        AlertDialog(
            onDismissRequest = { pendingCommand = null },
            title = { Text("Команда может изменить настройки ТВ") },
            text = { Text("Команда:\n$cmd\n\nОна может отключить приложения или изменить системные параметры. Выполняй её только если понимаешь последствия.") },
            confirmButton = { TextButton(onClick = { pendingCommand = null; onIntent(ManageIntent.RunTerminalCommand(cmd)) }) { Text("Выполнить") } },
            dismissButton = { TextButton(onClick = { pendingCommand = null }) { Text("Отмена") } },
        )
    }
}
