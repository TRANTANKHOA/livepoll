package com.plutusoft.livepulse

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.plutusoft.livepulse.data.local.AppDatabase
import com.plutusoft.livepulse.data.local.AuthPreferences
import com.plutusoft.livepulse.data.local.NotificationPreferences
import com.plutusoft.livepulse.data.repository.PollRepository
import com.plutusoft.livepulse.ui.screens.CreatePollScreen
import com.plutusoft.livepulse.ui.screens.PollAnalyticsScreen
import com.plutusoft.livepulse.ui.screens.PollListScreen
import com.plutusoft.livepulse.ui.screens.VotingScreen
import com.plutusoft.livepulse.ui.theme.LivePulseTheme
import com.plutusoft.livepulse.ui.viewmodel.PollViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * UX review harness: renders the core screens with first-run (seeded) data
 * so they can be inspected as static images without an emulator.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class UxCatalogScreenshotTest {

    // Registered only through resourceTeardown below (double registration
    // would run its setup/teardown twice).
    val composeTestRule = createComposeRule()

    // One DB per test, closed after: every open in-memory database keeps a
    // live InvalidationTracker thread + native SQLite handle, and a full
    // class run used to leak 30+ of them into one JVM. On GitHub's shared
    // runners that pressure is the suspected trigger behind the random
    // "allPolls never emits" 90s hangs (INFRA-05: sparse/dark/narrow each
    // hit it on different runs while siblings with identical seeding pass).
    // Teardown order matters: the rule chain below disposes the composition
    // first, then cancels the VM scopes (stops the WhileSubscribed upstream
    // Room collectors), and only then closes the database — closing with a
    // live collector throws SQLiteConnectionPool IllegalStateException
    // (reproduced locally; exactly the sparse trio).
    private var testDb: AppDatabase? = null
    private val testVms = mutableListOf<PollViewModel>()

    private fun buildDb(): AppDatabase {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        return Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .build()
            .also { testDb = it }
    }

    private fun track(vm: PollViewModel) = vm.also { testVms.add(it) }

    /**
     * INFRA-05 root cause, from the timeout autopsy: the Room emission lands
     * on the main looper via viewModelScope (stateIn), but waitUntil polls
     * the condition WITHOUT draining queued main-thread tasks — so allPolls
     * can hold the data while the condition still reads the old empty value
     * forever (autopsy showed semantics=rendered, allPolls=2, minutes after
     * the timeout threw). Espresso-sync calls DO drain the queue, so poke
     * the semantics pump on every poll to flush pending main-thread tasks.
     * The leftover race — compose's frame pump occasionally never flushing
     * the queue during a whole wait — is what randomly killed one PollList
     * test per CI run while siblings passed in milliseconds.
     */
    private fun awaitPollsNonEmpty(vm: PollViewModel, timeoutMillis: Long = 30_000) {
        try {
            composeTestRule.waitUntil(timeoutMillis) {
                // Espresso-sync call as looper pump: forces queued main-thread
                // tasks (the viewModelScope stateIn update) to run — plain
                // waitUntil polling never drains them (INFRA-05).
                composeTestRule.onAllNodesWithText("").fetchSemanticsNodes()
                vm.allPolls.value.isNotEmpty()
            }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            println("INFRA-05 autopsy =========")
            val db = testDb
            if (db == null) {
                println("INFRA-05: no tracked db?!")
            } else {
                runCatching { println("INFRA-05: db poll count = " + runBlocking { db.pollDao().getPollsCount() }) }
                    .onFailure { println("INFRA-05: db count query FAILED: $it") }
                runCatching {
                    val rows = runBlocking {
                        kotlinx.coroutines.withTimeout(5_000) { db.pollDao().getAllPolls().first() }
                    }
                    println("INFRA-05: direct dao flow emitted ${rows.size} rows")
                }.onFailure { println("INFRA-05: direct dao flow probe FAILED: $it") }
            }
            runCatching {
                val nodes = composeTestRule.onAllNodesWithText("Pizza on Friday?").fetchSemanticsNodes().size
                println("INFRA-05: semantics nodes showing seeded title = $nodes")
            }.onFailure { println("INFRA-05: semantics probe FAILED: $it") }
            println("INFRA-05: allPolls.value.size = ${vm.allPolls.value.size}")
            Thread.getAllStackTraces().forEach { (t, st) ->
                println("INFRA-05 thread ${t.name} (${t.state}): ${st.take(3).joinToString(" <- ")}")
            }
            println("INFRA-05 autopsy end =========")
            throw e
        }
    }

    @get:Rule val resourceTeardown: org.junit.rules.TestRule =
        org.junit.rules.RuleChain.outerRule(org.junit.rules.TestRule { base, _ ->
            object : org.junit.runners.model.Statement() {
                override fun evaluate() {
                    try {
                        base.evaluate()
                    } finally {
                        testVms.forEach { it.viewModelScope.cancel() }
                        testVms.clear()
                        testDb?.close()
                        testDb = null
                    }
                }
            }
        }).around(composeTestRule)

    private fun buildSeededViewModel(): PollViewModel {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = buildDb()
        val repository = PollRepository(
            pollDao = db.pollDao(),
            pollOptionDao = db.pollOptionDao(),
            voteDao = db.voteDao(),
            notificationDao = db.notificationDao(),
            groupDao = db.groupDao()
        )
        runBlocking { repository.ensureSeeded() }
        return track(PollViewModel(
            repository,
            NotificationPreferences(context),
            AuthPreferences(context)
        ))
    }

    @Test
    fun ux_pollListScreen_empty() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = buildDb()
        val repository = PollRepository(
            pollDao = db.pollDao(),
            pollOptionDao = db.pollOptionDao(),
            voteDao = db.voteDao(),
            notificationDao = db.notificationDao(),
            groupDao = db.groupDao()
        )
        val vm = track(PollViewModel(repository, NotificationPreferences(context), AuthPreferences(context)))
        composeTestRule.setContent {
            LivePulseTheme {
                PollListScreen(
                    viewModel = vm,
                    onCreatePollClick = {},
                    onVotePollClick = {},
                    onAnalyticsPollClick = {},
                    onNotificationsClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_poll_list_empty.png")
    }

    @Test
    fun ux_pollListScreen_seeded() {
        org.junit.Assume.assumeTrue(com.plutusoft.livepulse.BuildConfig.ENABLE_DEMO_DATA)
        val vm = buildSeededViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                PollListScreen(
                    viewModel = vm,
                    onCreatePollClick = {},
                    onVotePollClick = {},
                    onAnalyticsPollClick = {},
                    onNotificationsClick = {}
                )
            }
        }
        awaitPollsNonEmpty(vm)
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_poll_list_demo.png")
    }

    // Note: JoinCodeDialog can't be captured here — M3 AlertDialog windows never
    // reach Espresso idle under Robolectric (AppNotIdleException). Review it in code.

    @Test
    fun ux_analyticsScreen_seededPoll() {
        org.junit.Assume.assumeTrue(com.plutusoft.livepulse.BuildConfig.ENABLE_DEMO_DATA)
        val vm = buildSeededViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                PollAnalyticsScreen(
                    pollId = "poll_soccer_001",
                    viewModel = vm,
                    onNavigateBack = {},
                    onNavigateToVote = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 30_000) {
            composeTestRule.onAllNodesWithText("Vote", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_analytics.png")
    }

    /**
     * Sparse-data harness: polls exactly like a real first-time user creates —
     * a title, plain-text options, no venue/time/price metadata, no group,
     * optionally no deadline and no votes.
     */
    private fun buildSparseViewModel(): PollViewModel {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = buildDb()
        val repository = PollRepository(
            pollDao = db.pollDao(),
            pollOptionDao = db.pollOptionDao(),
            voteDao = db.voteDao(),
            notificationDao = db.notificationDao(),
            groupDao = db.groupDao()
        )
        val now = System.currentTimeMillis()

        // Bare poll: nothing but a title and two text options. No deadline,
        // no group, no description, zero votes.
        val barePoll = com.plutusoft.livepulse.data.local.entity.PollEntity(
            id = "poll_bare",
            code = "BARE01",
            title = "Pizza on Friday?",
            description = "",
            category = "FOOD",
            categoryIcon = "🍕",
            creatorName = "Guest",
            createdAt = now,
            deadlineTimestamp = null,
            targetHeadcount = null,
            groupId = null,
            groupName = null
        )
        val bareOptions = listOf(
            com.plutusoft.livepulse.data.local.entity.PollOptionEntity(id = "opt_bare_1", pollId = "poll_bare", text = "Yes", displayOrder = 1),
            com.plutusoft.livepulse.data.local.entity.PollOptionEntity(id = "opt_bare_2", pollId = "poll_bare", text = "No", displayOrder = 2)
        )

        // Partial poll: has a deadline and votes, but its options carry only
        // text — one of them also has a price, to see mixed alignment.
        val partialPoll = com.plutusoft.livepulse.data.local.entity.PollEntity(
            id = "poll_partial",
            code = "PART22",
            title = "Board game night this weekend",
            description = "Pick a game",
            category = "EVENT",
            categoryIcon = "🎲",
            creatorName = "Guest",
            createdAt = now,
            deadlineTimestamp = now + 5 * 3600 * 1000L,
            targetHeadcount = 6,
            groupId = null,
            groupName = null
        )
        val partialOptions = listOf(
            com.plutusoft.livepulse.data.local.entity.PollOptionEntity(id = "opt_part_1", pollId = "poll_partial", text = "Catan", displayOrder = 1),
            com.plutusoft.livepulse.data.local.entity.PollOptionEntity(id = "opt_part_2", pollId = "poll_partial", text = "Ticket to Ride", priceRating = "$25", displayOrder = 2),
            com.plutusoft.livepulse.data.local.entity.PollOptionEntity(id = "opt_part_3", pollId = "poll_partial", text = "Codenames", displayOrder = 3)
        )
        val partialVotes = listOf(
            com.plutusoft.livepulse.data.local.entity.VoteEntity(id = "v1", pollId = "poll_partial", optionId = "opt_part_1", voterId = "u1", voterName = "Guest", timestamp = now),
            com.plutusoft.livepulse.data.local.entity.VoteEntity(id = "v2", pollId = "poll_partial", optionId = "opt_part_1", voterId = "u2", voterName = "Alex", timestamp = now),
            com.plutusoft.livepulse.data.local.entity.VoteEntity(id = "v3", pollId = "poll_partial", optionId = "opt_part_2", voterId = "u3", voterName = "Sam", timestamp = now)
        )

        return track(PollViewModel(repository, NotificationPreferences(context), AuthPreferences(context))).also {
            runBlocking {
                db.pollDao().insertPoll(barePoll)
                db.pollOptionDao().insertOptions(bareOptions)
                db.pollDao().insertPoll(partialPoll)
                db.pollOptionDao().insertOptions(partialOptions)
                db.voteDao().insertVotes(partialVotes)
            }
        }
    }

    @Test
    // INFRA-05 reopen: quarantined at first (random 90s "allPolls never emits"
    // hangs on runners only). The per-test DB leak fix below is the suspected
    // root cause — if this hangs again, re-quarantine and look further.
    fun ux_pollListScreen_sparse() {
        val vm = buildSparseViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                PollListScreen(
                    viewModel = vm,
                    onCreatePollClick = {},
                    onVotePollClick = {},
                    onAnalyticsPollClick = {},
                    onNotificationsClick = {}
                )
            }
        }
        awaitPollsNonEmpty(vm)
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_poll_list_sparse.png")
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-night", sdk = [34])
    fun ux_pollListScreen_dark() {
        val vm = buildSparseViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                PollListScreen(
                    viewModel = vm,
                    onCreatePollClick = {},
                    onVotePollClick = {},
                    onAnalyticsPollClick = {},
                    onNotificationsClick = {}
                )
            }
        }
        awaitPollsNonEmpty(vm)
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_poll_list_dark.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-normal-long-notround-any-420dpi-keyshidden-nonav", sdk = [34])
    fun ux_pollListScreen_narrow() {
        val vm = buildSparseViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                PollListScreen(
                    viewModel = vm,
                    onCreatePollClick = {},
                    onVotePollClick = {},
                    onAnalyticsPollClick = {},
                    onNotificationsClick = {}
                )
            }
        }
        awaitPollsNonEmpty(vm)
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_poll_list_narrow.png")
    }

    @Test
    fun ux_votingScreen_sparse() {
        val vm = buildSparseViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                VotingScreen(
                    pollId = "poll_bare",
                    viewModel = vm,
                    onNavigateBack = {},
                    onNavigateToAnalytics = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 30_000) {
            composeTestRule.onAllNodesWithText("Submit Vote", substring = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Update My Response", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_voting_sparse.png")
    }

    @Test
    fun ux_votingScreen_partialAttributes() {
        val vm = buildSparseViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                VotingScreen(
                    pollId = "poll_partial",
                    viewModel = vm,
                    onNavigateBack = {},
                    onNavigateToAnalytics = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 30_000) {
            composeTestRule.onAllNodesWithText("Submit Vote", substring = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Update My Response", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_voting_partial.png")
    }

    @Test
    fun ux_analyticsScreen_zeroVotes() {
        val vm = buildSparseViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                PollAnalyticsScreen(
                    pollId = "poll_bare",
                    viewModel = vm,
                    onNavigateBack = {},
                    onNavigateToVote = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 30_000) {
            composeTestRule.onAllNodesWithText("Vote", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_analytics_zero_votes.png")
    }

    @Test
    fun ux_analyticsScreen_largeFont() {
        // Regression guard for large-font-scale phones (the user's device runs
        // an enlarged system font): buttons must grow, not overrun.
        org.junit.Assume.assumeTrue(com.plutusoft.livepulse.BuildConfig.ENABLE_DEMO_DATA)
        val vm = buildSeededViewModel()
        composeTestRule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(d.density, fontScale = 1.5f)
            ) {
                LivePulseTheme {
                    PollAnalyticsScreen(
                        pollId = "poll_soccer_001",
                        viewModel = vm,
                        onNavigateBack = {},
                        onNavigateToVote = {}
                    )
                }
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 30_000) {
            composeTestRule.onAllNodesWithText("Vote", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_analytics_largefont.png")
    }

    @Test
    fun ux_createPollScreen_blankTap() {
        val vm = buildSeededViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                CreatePollScreen(
                    viewModel = vm,
                    initialTemplate = null,
                    onNavigateBack = {},
                    onPollCreated = {}
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_create_poll.png")
    }

    @Test
    fun ux_votingScreen_seededPoll() {
        org.junit.Assume.assumeTrue(com.plutusoft.livepulse.BuildConfig.ENABLE_DEMO_DATA)
        val vm = buildSeededViewModel()
        composeTestRule.setContent {
            LivePulseTheme {
                VotingScreen(
                    pollId = "poll_soccer_001",
                    viewModel = vm,
                    onNavigateBack = {},
                    onNavigateToAnalytics = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 30_000) {
            composeTestRule.onAllNodesWithText("Submit Vote", substring = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Update My Response", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/ux_voting.png")
    }
}
