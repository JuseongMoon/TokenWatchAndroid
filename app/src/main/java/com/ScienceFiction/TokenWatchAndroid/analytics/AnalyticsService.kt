package com.ScienceFiction.TokenWatchAndroid.analytics

import android.content.Context
import android.os.Bundle
import com.ScienceFiction.TokenWatchAndroid.BuildConfig
import com.ScienceFiction.TokenWatchAndroid.data.AppSettings
import com.ScienceFiction.TokenWatchAndroid.domain.Agent
import com.ScienceFiction.TokenWatchAndroid.domain.WorkHoursSchedule
import com.ScienceFiction.TokenWatchAndroid.localization.AppLanguage
import com.ScienceFiction.TokenWatchAndroid.store.AgentStore
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine

/** The few SDK calls [AnalyticsService] makes, so its gates can be tested without Firebase. */
internal interface AnalyticsSink {
    fun setCollectionEnabled(enabled: Boolean)
    fun setUserProperty(name: String, value: String?)
    fun logEvent(name: String, parameters: Map<String, String>)
}

private class FirebaseSink(private val analytics: FirebaseAnalytics) : AnalyticsSink {
    override fun setCollectionEnabled(enabled: Boolean) = analytics.setAnalyticsCollectionEnabled(enabled)
    override fun setUserProperty(name: String, value: String?) = analytics.setUserProperty(name, value)
    override fun logEvent(name: String, parameters: Map<String, String>) = analytics.logEvent(
        name,
        Bundle().apply { parameters.forEach { (key, value) -> putString(key, value) } },
    )
}

/** Null when the SDK cannot start (no `google-services.json` in the build). */
private fun firebaseSink(context: Context): AnalyticsSink? = runCatching {
    FirebaseSink(FirebaseAnalytics.getInstance(context.applicationContext))
}.getOrNull()

/**
 * The app's only Firebase Analytics touchpoint, mirroring the iOS `AnalyticsService`. (The optional
 * app account uses firebase-auth from the `account` package; Firebase itself is initialized by
 * `FirebaseInitProvider` at startup, so these gates control collection, not initialization.)
 *
 * Three gates, in order:
 *  1. **Unconfigured** — if the SDK cannot start (no `google-services.json` in the build), every
 *     call is a no-op rather than a crash.
 *  2. **Debug builds** — off unless `ANALYTICS_DEBUG=true` is set in `local.properties`, so day-to-day
 *     development does not pollute production statistics. This stands in for the iOS
 *     `-FIRDebugEnabled` launch argument; turn it on when verifying in DebugView.
 *  3. **Opt-out** — the PRIVACY toggle in settings. Default on; switching it off stops SDK
 *     collection *and* short-circuits this wrapper.
 *
 * What must never be logged is enforced at the [AnalyticsEvent] boundary: no account labels, ids,
 * emails, tokens, API keys, raw error text, OAuth URLs, or usage figures.
 */
class AnalyticsService internal constructor(
    private val analytics: AnalyticsSink?,
    private val isDemo: () -> Boolean,
    private val buildCollects: Boolean,
) {
    constructor(context: Context, isDemo: () -> Boolean = { false }) : this(
        analytics = firebaseSink(context),
        isDemo = isDemo,
        buildCollects = !BuildConfig.DEBUG || BuildConfig.ANALYTICS_DEBUG,
    )

    /** Mirrors the persisted opt-out so non-Compose callers can read it without a Flow. */
    @Volatile
    private var collectionEnabled: Boolean = true

    private val isUsable: Boolean
        get() = analytics != null && collectionEnabled && buildCollects

    /**
     * Whether the login failure diagnostic report may be sent: the PRIVACY opt-out and demo mode
     * gate it exactly as they gate analytics, and debug builds stay silent unless explicitly asked.
     */
    private val reportingAllowed: Boolean
        get() = collectionEnabled && !isDemo() && buildCollects

    /**
     * Whether an event logged now would actually be sent: the SDK is configured, the debug gate
     * allows it, the user has not opted out, and the app is not in demo mode. The fetch outcome
     * ledger keeps no baseline while this is false (D021).
     */
    val isCollecting: Boolean
        get() = isUsable && !isDemo()

    /**
     * Keeps the opt-out and every agent- and settings-derived user property in step with the app,
     * until cancelled: at startup, when a card is added or removed, when a setting changes, and when
     * collection is switched back on or demo mode ends.
     *
     * [savedAgents] is the list as stored on disk, not [AgentStore.agents]: the store's list starts
     * out empty and holds the sample cards during demo mode, and neither may be reported. Nothing is
     * applied before the stored settings are read, since their initial value has collection on.
     */
    suspend fun keepInSync(store: AgentStore, savedAgents: Flow<List<Agent>>) {
        store.awaitInitialLoad()
        combine(savedAgents, store.settings, store.isDemo) { agents, settings, _ -> agents to settings }
            .collect { (agents, settings) ->
                try {
                    // First, so that properties sent on an opt-in are not dropped by the SDK.
                    setCollectionEnabled(settings.analyticsEnabled)
                    syncSettingsProperties(settings)
                    syncAgentProperties(agents)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Analytics must never take the app down; the next change sends everything again.
                }
            }
    }

    /** Applies the opt-out to the SDK as well, so nothing is buffered while it is off. */
    private fun setCollectionEnabled(enabled: Boolean) {
        collectionEnabled = enabled
        analytics?.setCollectionEnabled(enabled && buildCollects)
    }

    fun log(event: AnalyticsEvent) {
        // Login failures also go to the diagnostic endpoint, behind the same gate (see
        // [reportingAllowed]) but independent of whether Firebase itself started.
        if (event is AnalyticsEvent.LoginFail && reportingAllowed) {
            LoginFailureReporter.report(
                provider = event.provider,
                stage = event.stage,
                code = event.code,
                appVersion = BuildConfig.VERSION_NAME,
                build = BuildConfig.VERSION_CODE.toString(),
            )
        }
        if (!isUsable) return
        val demo = isDemo()
        if (event.isProviderScoped && demo) return
        val parameters = if (demo) event.parameters - "provider" else event.parameters
        analytics?.logEvent(event.eventName, parameters)
    }

    /** Agent-derived properties. Skipped in demo mode, like every provider-scoped event. */
    private fun syncAgentProperties(agents: List<Agent>) {
        if (!isUsable || isDemo()) return
        analytics?.setUserProperty("agents_count", agents.size.toString())
        val tags = agents.map { it.provider.analyticsShortTag }.distinct().sorted().joinToString(",")
        analytics?.setUserProperty("providers", tags.ifEmpty { null })
    }

    /**
     * Notification permission state. Android asks once and the user can change it in system
     * settings afterwards, so this is re-synced whenever the app comes forward.
     */
    fun syncNotificationAuthorization(tag: String) {
        if (!isUsable) return
        analytics?.setUserProperty("notif_auth", tag)
    }

    /** Settings-derived properties. Real values even in demo mode, so there is no demo gate. */
    private fun syncSettingsProperties(settings: AppSettings) {
        if (!isUsable) return
        analytics?.setUserProperty("refresh_mode", refreshMode(settings.refreshInterval))
        analytics?.setUserProperty("notify", notifyMode(settings))
        analytics?.setUserProperty(
            "work_hours",
            workHoursBucket(
                hours = WorkHoursSchedule.decode(settings.workHours).onHours,
                enabled = WorkHoursSchedule.isEnabled(settings.workHours, settings.workHoursEnabled),
            ),
        )
        analytics?.setUserProperty("heartbeat", heartbeatMode(settings))
        analytics?.setUserProperty(
            "app_lang",
            when (settings.language) {
                AppLanguage.SYSTEM -> "system"
                AppLanguage.KOREAN -> "ko"
                AppLanguage.ENGLISH -> "en"
            },
        )
    }

    private fun refreshMode(interval: Int): String = when (interval) {
        -1 -> "auto"
        0 -> "off"
        else -> "${interval}s"
    }

    private fun notifyMode(settings: AppSettings): String = when {
        settings.notifySessionResets && settings.notifyWeeklyResets -> "both"
        settings.notifySessionResets -> "session"
        settings.notifyWeeklyResets -> "weekly"
        else -> "none"
    }

    private fun heartbeatMode(settings: AppSettings): String = when {
        !settings.heartbeatCursor -> "off"
        settings.heartbeatTracking -> "usage"
        else -> "heart"
    }

    companion object {
        /**
         * Weekly work hours as a bucket. A switched-off schedule reports "off" regardless of how
         * many hours are saved — the feature has no effect, which is what the property measures.
         */
        fun workHoursBucket(hours: Int, enabled: Boolean): String = when {
            !enabled || hours < 1 -> "off"
            hours <= 20 -> "1-20"
            hours <= 40 -> "21-40"
            else -> "41+"
        }
    }
}
