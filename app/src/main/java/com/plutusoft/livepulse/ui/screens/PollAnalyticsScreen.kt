package com.plutusoft.livepulse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.plutusoft.livepulse.data.model.FeedbackItem
import com.plutusoft.livepulse.data.model.PollWithDetails
import com.plutusoft.livepulse.ui.components.AnalyticsBarOptionCard
import com.plutusoft.livepulse.ui.components.DataExportDialog
import com.plutusoft.livepulse.ui.components.DeadlineCountdownBadge
import com.plutusoft.livepulse.ui.components.HeadcountSummaryCard
import com.plutusoft.livepulse.ui.components.SharePollDialog
import com.plutusoft.livepulse.ui.theme.PrimaryLight
import com.plutusoft.livepulse.ui.theme.travertineBackground
import com.plutusoft.livepulse.ui.theme.SecondaryLight
import com.plutusoft.livepulse.ui.theme.StatusActive
import com.plutusoft.livepulse.ui.theme.StatusMaybe
import com.plutusoft.livepulse.ui.theme.StatusTokens
import com.plutusoft.livepulse.ui.theme.TopWinnerGold
import com.plutusoft.livepulse.ui.viewmodel.PollViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PollAnalyticsScreen(
    pollId: String,
    viewModel: PollViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToVote: (String) -> Unit,
    autoOpenShare: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pollDetails by viewModel.getPollDetails(pollId).collectAsState(initial = null)

    // Live cloud sync: without this, votes cast on the web (or other devices)
    // never appear while the organizer watches the results screen.
    LaunchedEffect(pollId) {
        viewModel.attachPollCloudListener(pollId)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var autoShareConsumed by remember { mutableStateOf(false) }
    var showCloseConfirm by remember { mutableStateOf(false) }

    val details = pollDetails

    // Post-create flow: open the share-the-code dialog once details arrive.
    LaunchedEffect(autoOpenShare, details) {
        if (autoOpenShare && !autoShareConsumed && details != null) {
            showShareDialog = true
            autoShareConsumed = true
        }
    }

    if (showShareDialog && details != null) {
        SharePollDialog(
            pollDetails = details,
            onDismiss = { showShareDialog = false }
        )
    }

    if (showCloseConfirm && details != null) {
        val closingPoll = details.poll
        AlertDialog(
            onDismissRequest = { showCloseConfirm = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null) },
            title = { Text("Close voting for everyone?") },
            text = {
                Text(
                    "This closes \"${closingPoll.title}\" on every device — " +
                        "no one can vote or change their vote afterwards."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCloseConfirm = false
                        viewModel.togglePollStatus(closingPoll.id, true, context, closingPoll.title)
                    }
                ) {
                    Text(
                        "Close Voting",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showExportDialog && details != null) {
        DataExportDialog(
            pollDetails = details,
            onDismiss = { showExportDialog = false }
        )
    }

    if (details == null) {
        Scaffold { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading real-time analytics...")
            }
        }
        return
    }

    val poll = details.poll
    val winningOption = details.winningOption

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Poll Results & Analytics",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${details.totalVotes} ${if (details.totalVotes == 1) "vote" else "votes"} from " +
                                "${details.uniqueVotersCount} ${if (details.uniqueVotersCount == 1) "participant" else "participants"}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("analytics_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    // Export CSV/Report
                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.testTag("export_data_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Export Data",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Share
                    IconButton(
                        onClick = { showShareDialog = true },
                        modifier = Modifier.testTag("share_poll_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .travertineBackground()
        ) {
            // Offline transparency: a ballot saved on this device but not yet
            // published to the cloud is invisible to other voters — say so.
            if (details.hasUserVoted && details.userVotes.any { it.cloudSyncedAt == null }) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_sync_chip"),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Your vote is saved on this device — it will sync when you're back online",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Tabs Row: 1. Visual Charts, 2. RSVP & Roster, 3. Feedback / Notes
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Charts", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("tab_visual_charts")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("RSVP (${details.headcountSummary.totalAttendingHeadcount})", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("tab_rsvp_roster")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Notes (${details.feedbackList.size})", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("tab_feedback_notes")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val outlineVariant = MaterialTheme.colorScheme.outlineVariant
                // One remembered border shared by the outline-styled cards below —
                // BorderStroke has no equals impl, so sharing it lets Compose skip
                // cards whose content didn't change across vote emissions.
                val outlineBorder = remember(outlineVariant) { BorderStroke(1.dp, outlineVariant) }

                // Poll Banner Header
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = outlineBorder
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = poll.categoryIcon, fontSize = 22.sp)
                                }
                                Column {
                                    Text(
                                        text = poll.category.uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        letterSpacing = 1.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Code: ${poll.code}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            DeadlineCountdownBadge(
                                deadlineTimestamp = poll.deadlineTimestamp,
                                isClosed = poll.isClosed
                            )
                        }

                        Text(
                            text = poll.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (poll.description.isNotBlank()) {
                            Text(
                                text = poll.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Winner Spotlight Banner (if votes exist)
                if (winningOption != null && details.totalVotes > 0) {
                    WinnerSpotlightCard(
                        winningOptionText = winningOption.text,
                        winningVoteCount = details.getOptionVoteCount(winningOption.id),
                        winningPercent = details.getOptionVotePercent(winningOption.id),
                        timeSlot = winningOption.dateTimeSlot,
                        location = winningOption.venueAddress
                    )
                }

                // TAB 1: Visual Charts & Analytics
                if (selectedTab == 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = "VOTE DISTRIBUTION",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (details.totalVotes == 0) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                border = outlineBorder
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(text = "🗳️", fontSize = 30.sp)
                                    Text(
                                        text = "No votes yet",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Share the code ${poll.code} with your group — results appear here the moment votes land.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            details.options.forEach { option ->
                                val voteCount = details.getOptionVoteCount(option.id)
                                val percent = details.getOptionVotePercent(option.id)
                                val isLeader = winningOption?.id == option.id && voteCount > 0
                                val voters = details.getOptionVoters(option.id)

                                AnalyticsBarOptionCard(
                                    option = option,
                                    voteCount = voteCount,
                                    votePercent = percent,
                                    totalVotes = details.totalVotes,
                                    isLeader = isLeader,
                                    voters = voters
                                )
                            }
                        }

                        // Average Rating Box if available
                        if (details.averageRating != null) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                border = outlineBorder
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = String.format(Locale.US, "%.1f / 5.0 Stars", details.averageRating),
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Average participant preference rating",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 2: RSVP Headcount & Roster
                if (selectedTab == 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HeadcountSummaryCard(
                            rsvp = details.headcountSummary,
                            targetHeadcount = poll.targetHeadcount
                        )

                        // Participant Roster List
                        Text(
                            text = "PARTICIPANT ROSTER",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Grouped once per votes emission, not once per frame (KB-14)
                        val votersGrouped = remember(details.votes) {
                            details.votes.groupBy { it.voterId }
                        }
                        if (votersGrouped.isEmpty()) {
                            Text(
                                text = "No votes registered yet.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            votersGrouped.values.forEach { voteList ->
                                val firstVote = voteList.first()
                                val selectedOptions = voteList.mapNotNull { v ->
                                    details.options.find { it.id == v.optionId }?.text
                                }

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    border = outlineBorder
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (poll.isAnonymous) "👤"
                                                       else if (firstVote.voterName.isNotBlank()) firstVote.voterName.take(1).uppercase()
                                                       else "👤",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (poll.isAnonymous) "Anonymous Voter" else firstVote.voterName,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                )
                                                if (firstVote.plusGuests > 0) {
                                                    Text(
                                                        text = "(+${firstVote.plusGuests} guests)",
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "Chose: ${selectedOptions.joinToString(", ")}",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        // RSVP pill
                                        val (rsvpBg, rsvpFg) = when (firstVote.rsvpStatus) {
                                            "GOING" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                                            "MAYBE" -> StatusTokens.maybeContainer to StatusTokens.onMaybeContainer
                                            else -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f) to MaterialTheme.colorScheme.error
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(rsvpBg)
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = firstVote.rsvpStatus,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = rsvpFg
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 3: Comments & Feedback Notes
                if (selectedTab == 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "PARTICIPANT NOTES & SUGGESTIONS",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (details.feedbackList.isEmpty()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                border = outlineBorder
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No comments or suggestions submitted yet.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        } else {
                            val dateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                            details.feedbackList.forEach { item ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    border = outlineBorder
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.voterName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = dateFormat.format(Date(item.timestamp)),
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Text(
                                            text = "\"${item.comment}\"",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Poll Controls & Deadline Simulation Toolbar Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = outlineBorder
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "POLL MANAGEMENT & ALERTS",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Close / Re-open Poll Toggle Button
                        OutlinedButton(
                            onClick = {
                                if (!poll.isClosed) {
                                    showCloseConfirm = true
                                } else {
                                    viewModel.togglePollStatus(poll.id, false, context, poll.title)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("toggle_poll_closed_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = if (poll.isClosed) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (poll.isClosed) "Re-open Voting" else "Close Voting Now", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Bottom CTA: Vote or Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onNavigateToVote(poll.id) },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("analytics_vote_cta_button"),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Icon(imageVector = Icons.Default.HowToVote, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (details.hasUserVoted) "Edit My Vote" else "Cast Vote", fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = { showShareDialog = true },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("analytics_share_cta_button"),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (details.totalVotes > 0) "Share Results" else "Share Poll", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WinnerSpotlightCard(
    winningOptionText: String,
    winningVoteCount: Int,
    winningPercent: Float,
    timeSlot: String?,
    location: String?
) {
    val primary = MaterialTheme.colorScheme.primary
    val winnerBorder = remember(primary) { BorderStroke(1.5.dp, primary.copy(alpha = 0.5f)) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = winnerBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Winner accent is theme-aware: bronze on light stone (7.5:1) but
            // honey-tertiary on dark — bronze-on-clay reads 1.3:1 in dark mode.
            val winnerAccent = if (isSystemInDarkTheme()) {
                MaterialTheme.colorScheme.tertiary
            } else {
                TopWinnerGold
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(winnerAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Leader",
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "In the lead",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = winnerAccent
                    )
                    Text(
                        text = "$winningVoteCount ${if (winningVoteCount == 1) "vote" else "votes"} " +
                            "(${String.format(Locale.US, "%.0f%%", winningPercent)} of total)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = winningOptionText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!timeSlot.isNullOrBlank() || !location.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!timeSlot.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = timeSlot,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (!location.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = location,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
