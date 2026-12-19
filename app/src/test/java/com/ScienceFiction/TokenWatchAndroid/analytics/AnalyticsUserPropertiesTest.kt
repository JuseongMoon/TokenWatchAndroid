package com.ScienceFiction.TokenWatchAndroid.analytics

import com.ScienceFiction.TokenWatchAndroid.auth.OAuthTokens
import com.ScienceFiction.TokenWatchAndroid.data.AppSettings
import com.ScienceFiction.TokenWatchAndroid.domain.Agent
import com.ScienceFiction.TokenWatchAndroid.domain.AgentProvider
import com.ScienceFiction.TokenWatchAndroid.domain.AgentSnapshot
import com.ScienceFiction.TokenWatchAndroid.store.AgentStore
import com.ScienceFiction.TokenWatchAndroid.store.AgentStoreDependencies
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `agents_count` and `providers` were once defined but never sent. The real store and service run
 * here over fake storage and a fake SDK; everything is unconfined, so each step has fully settled
 * (or is suspended on storage) when the call returns.
 */
class AnalyticsUserPropertiesTest {
    private class FakeSink : AnalyticsSink {
        val calls = CopyOnWriteArrayList<String>()
        var failing = false
        private fun record(call: String) {
            calls += call
            if (failing) throw IllegalStateException("analytics is broken")
        }
        override fun setCollectionEnabled(enabled: Boolean) = record("collection=$enabled")
        override fun setUserProperty(name: String, value: String?) = record("$name=$value")
        override fun logEvent(name: String, parameters: Map<String, String>) = record("event:$name")

        fun agentCalls() = calls.filter { it.startsWith("agents_count=") || it.startsWith("providers=") }
        fun takeAgentCalls() = agentCalls().also { calls.clear() }
    }

    private val claude = Agent(AgentProvider.CLAUDE, accountLabel = "synthetic@example.invalid")
    private val codex = Agent(AgentProvider.CODEX)
    private val sink = FakeSink()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    /** Stored values: nothing is emitted until the "disk" has been read. */
    private val savedAgents = MutableSharedFlow<List<Agent>>(replay = 1, extraBufferCapacity = 16)
    private val savedSettings = MutableSharedFlow<AppSettings>(replay = 1, extraBufferCapacity = 16)

    private val store = AgentStore(
        parentScope = scope,
        dependencies = AgentStoreDependencies(
            agentUpdates = savedAgents.distinctUntilChanged(),
            creditPeakUpdates = kotlinx.coroutines.flow.flowOf(emptyMap()),
            settingsUpdates = savedSettings.distinctUntilChanged(),
            persistAgents = { savedAgents.emit(it) },
            persistCreditPeaks = {},
            persistSettings = { savedSettings.emit(it) },
            saveTokens = { _, _ -> },
            loadTokens = { null },
            deleteTokens = {},
            fetchSnapshot = { _, _ -> AgentSnapshot(emptyList(), null, java.time.Instant.EPOCH, error = null) },
            fetchStatus = { null },
        ),
    )

    private fun start(buildCollects: Boolean = true) {
        val analytics = AnalyticsService(sink, isDemo = { store.isDemo.value }, buildCollects = buildCollects)
        scope.launch { analytics.keepInSync(store, savedAgents.distinctUntilChanged()) }
    }

    private suspend fun load(agents: List<Agent>, settings: AppSettings = AppSettings()) {
        savedSettings.emit(settings)
        savedAgents.emit(agents)
    }

    @After fun tearDown() {
        store.close()
        scope.cancel()
    }

    @Test
    fun startupSendsTheStoredListOnlyOnceListAndSettingsAreRead() = runBlocking {
        start()
        assertEquals(emptyList<String>(), sink.calls.toList())
        savedAgents.emit(listOf(codex, claude))
        assertEquals(emptyList<String>(), sink.calls.toList())
        savedSettings.emit(AppSettings())

        assertEquals("collection=true", sink.calls.first())
        assertEquals(listOf("agents_count=2", "providers=${tags(claude, codex)}"), sink.agentCalls())
    }

    @Test
    fun settingsReadFirstStillWaitForTheList() = runBlocking {
        start()
        savedSettings.emit(AppSettings())
        assertEquals(emptyList<String>(), sink.agentCalls())
        savedAgents.emit(listOf(claude))
        assertEquals(listOf("agents_count=1", "providers=${tags(claude)}"), sink.agentCalls())
    }

    @Test
    fun addingAndRemovingCardsSendsTheNewList() = runBlocking {
        start()
        load(listOf(claude))
        sink.takeAgentCalls()

        val added = store.addAgent(AgentProvider.CODEX, OAuthTokens("synthetic")).agent
        assertEquals(listOf("agents_count=2", "providers=${tags(claude, codex)}"), sink.takeAgentCalls())

        store.remove(added)
        assertEquals(listOf("agents_count=1", "providers=${tags(claude)}"), sink.takeAgentCalls())

        store.remove(claude)
        assertEquals(listOf("agents_count=0", "providers=null"), sink.takeAgentCalls())
    }

    @Test
    fun signingInAgainToTheSameCardSendsNothing() = runBlocking {
        start()
        load(listOf(claude))
        sink.takeAgentCalls()

        val result = store.addAgent(
            AgentProvider.CLAUDE,
            OAuthTokens("synthetic", accountEmail = claude.accountLabel),
        )

        assertTrue(result.replacedExisting)
        assertEquals(emptyList<String>(), sink.agentCalls())
    }

    @Test
    fun anOptedOutUserIsNeverSwitchedOnAndSendsNothing() = runBlocking {
        start()
        load(listOf(claude), AppSettings(analyticsEnabled = false))
        store.addAgent(AgentProvider.CODEX, OAuthTokens("synthetic"))

        assertEquals(setOf("collection=false"), sink.calls.toSet())
    }

    @Test
    fun optingBackInEnablesCollectionBeforeSendingTheCurrentList() = runBlocking {
        start()
        load(listOf(claude), AppSettings(analyticsEnabled = false))
        store.addAgent(AgentProvider.CODEX, OAuthTokens("synthetic"))
        sink.calls.clear()

        store.updateSettings { it.copy(analyticsEnabled = true) }

        assertEquals("collection=true", sink.calls.first())
        assertEquals(listOf("agents_count=2", "providers=${tags(claude, codex)}"), sink.agentCalls())
    }

    @Test
    fun demoCardsAreNeverSentAndLeavingDemoSendsTheRealList() = runBlocking {
        start()
        load(listOf(claude))
        sink.takeAgentCalls()

        store.enterDemo()
        store.remove(store.agents.value.first())
        store.updateSettings { it.copy(keepScreenOn = !it.keepScreenOn) }
        assertEquals(emptyList<String>(), sink.takeAgentCalls())

        store.exitDemo()
        assertEquals(listOf("agents_count=1", "providers=${tags(claude)}"), sink.agentCalls())
    }

    @Test
    fun aFailingSdkBlocksNothingAndTheNextChangeIsSent() = runBlocking {
        sink.failing = true
        start()
        load(listOf(claude))
        val added = store.addAgent(AgentProvider.CODEX, OAuthTokens("synthetic")).agent
        assertTrue(store.snapshots.value.containsKey(added.id))
        store.remove(added)
        assertEquals(listOf(claude), store.agents.value)

        sink.failing = false
        sink.calls.clear()
        store.remove(claude)
        assertEquals(listOf("agents_count=0", "providers=null"), sink.agentCalls())
    }

    @Test
    fun aBuildThatDoesNotCollectSendsNothing() = runBlocking {
        start(buildCollects = false)
        load(listOf(claude))
        assertEquals(setOf("collection=false"), sink.calls.toSet())
    }

    /**
     * The container needs an Android context, so its one line of wiring is checked in the source:
     * without it every test above passes and the app still sends nothing, which is the original bug.
     */
    @Test
    fun theAppContainerStartsTheSyncWithTheStoredList() {
        val source = File("src/main/java/com/ScienceFiction/TokenWatchAndroid/TokenWatchApplication.kt")
            .readLines().map(String::trim).filterNot { it.startsWith("//") || it.startsWith("*") }
            .joinToString("\n")
        assertTrue(
            source.contains(
                "scope.launch {\nanalytics.keepInSync(agentStore, savedAgents = agentRepository.agents)\n}",
            ),
        )
        assertFalse(source.contains("savedAgents = agentStore.agents"))
    }

    private fun tags(vararg agents: Agent) =
        agents.map { it.provider.analyticsShortTag }.sorted().joinToString(",")
}
