package com.ScienceFiction.TokenWatchAndroid.network.orchestration

import com.ScienceFiction.TokenWatchAndroid.analytics.FetchErrorReason
import com.ScienceFiction.TokenWatchAndroid.analytics.toFetchErrorReason
import com.ScienceFiction.TokenWatchAndroid.auth.CredentialUnavailableException
import com.ScienceFiction.TokenWatchAndroid.auth.TokenStore
import com.ScienceFiction.TokenWatchAndroid.auth.oauth.OAuthException
import com.ScienceFiction.TokenWatchAndroid.domain.AgentProvider
import com.ScienceFiction.TokenWatchAndroid.domain.AgentSnapshot
import com.ScienceFiction.TokenWatchAndroid.domain.AuthKind
import com.ScienceFiction.TokenWatchAndroid.localization.AppLanguage
import com.ScienceFiction.TokenWatchAndroid.localization.L10n
import com.ScienceFiction.TokenWatchAndroid.localization.signInRefillsLostCard
import com.ScienceFiction.TokenWatchAndroid.network.core.UsageException
import com.ScienceFiction.TokenWatchAndroid.network.providers.subscription.CodexAccountClient
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlin.math.max

/**
 * Token validation, one-shot 401 refresh, 429 gating, and last-good snapshot orchestration.
 *
 * A failed fetch comes back as a snapshot with [AgentSnapshot.errorReason] set. Nothing is logged
 * here: the store records the outcome only once it has accepted the result (D021), so a result it
 * discards (the account was removed, or signed in again meanwhile) is never counted.
 */
class UsageGateway(
    private val registry: ProviderUsageRegistry,
    private val tokenStore: TokenStore,
    private val rateLimitGate: RateLimitGate,
    private val codexAccountClient: CodexAccountClient = CodexAccountClient(),
    private val localization: () -> L10n = { L10n(AppLanguage.SYSTEM.resolved()) },
    private val now: () -> Instant = Instant::now,
) {
    suspend fun fetchSnapshot(
        provider: AgentProvider,
        agentId: UUID,
        manual: Boolean = false,
    ): AgentSnapshot {
        rateLimitGate.blocked(agentId)?.let { until ->
            return rateLimitedSnapshot(agentId, until)
        }

        // The status of a refusal, kept for the wording: an API key has no refresh token, so the
        // retry below ends in NotAuthenticated and the status is gone from the error itself.
        var rejectedStatus: Int? = null
        return try {
            var tokens = tokenStore.validTokens(agentId, provider)
            val usage = try {
                registry.fetchUsage(provider, tokens)
            } catch (unauthorized: UsageException.Unauthorized) {
                rejectedStatus = unauthorized.statusCode
                tokens = tokenStore.forceRefresh(agentId, provider)
                registry.fetchUsage(provider, tokens)
            }
            val windows = usage.windows
            if (windows.isEmpty()) throw UsageException.NoWindows()

            // A plan label that rides on the usage response (Grok, Cursor) is stored with the
            // credential on every fetch, manual or automatic; no extra request is involved.
            usage.plan?.takeIf { it != tokens.plan }?.let { livePlan ->
                tokens = tokens.copy(plan = livePlan)
                tokenStore.updatePlan(agentId, livePlan)
            }

            if (provider == AgentProvider.CODEX && manual) {
                runCatching { codexAccountClient.fetchPlan(tokens) }
                    .getOrNull()
                    ?.takeIf { it != tokens.plan }
                    ?.let { livePlan ->
                        tokens = tokens.copy(plan = livePlan)
                        tokenStore.updatePlan(agentId, livePlan)
                    }
            }

            AgentSnapshot(
                windows = windows,
                planLabel = tokens.plan,
                fetchedAt = now(),
                error = null,
            ).also { snapshot ->
                rateLimitGate.recordSuccess(agentId, snapshot)
            }
        } catch (error: UsageException.RateLimited) {
            rateLimitGate.recordRateLimit(agentId, error.retryAfter)
            val until = rateLimitGate.blocked(agentId) ?: now().plusSeconds(300)
            rateLimitedSnapshot(agentId, until)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val credentialMissing = error is OAuthException.NotAuthenticated &&
                !signInRefillsLostCard(provider) && hasNoStoredCredential(agentId)
            errorSnapshot(
                localizedMessage(error, localization(), provider, credentialMissing, rejectedStatus),
                error.toFetchErrorReason(),
            )
        }
    }

    /**
     * Whether this card has no stored credential at all, as opposed to one the server turned down
     * or one that expired without a refresh token. Read only to choose the wording.
     */
    private suspend fun hasNoStoredCredential(agentId: UUID): Boolean = try {
        tokenStore.tokens(agentId) == null
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    /**
     * Keeps the last successful graph visible while clearly marking it as stale during backoff. A
     * fetch held back by the backoff counts as rate limited too, as on iOS.
     */
    private suspend fun rateLimitedSnapshot(agentId: UUID, until: Instant): AgentSnapshot {
        val minutes = minutesUntil(until)
        val l10n = localization()
        return rateLimitGate.lastGood(agentId)?.copy(
            error = l10n.errRateLimitedRetryStale(minutes),
            errorReason = FetchErrorReason.RATE_LIMIT,
        ) ?: errorSnapshot(l10n.errRateLimitedRetry(minutes), FetchErrorReason.RATE_LIMIT)
    }

    private fun errorSnapshot(message: String, reason: FetchErrorReason) = AgentSnapshot(
        windows = emptyList(),
        planLabel = null,
        fetchedAt = now(),
        error = message,
        errorReason = reason,
    )

    private fun minutesUntil(until: Instant): Int {
        val remainingMillis = max(0L, Duration.between(now(), until).toMillis())
        return max(1, ((remainingMillis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE).toInt())
    }

    companion object {
        private const val MILLIS_PER_MINUTE = 60_000L

        /**
         * [provider] only refines the wording for errors whose meaning is provider-specific; the
         * exception (and therefore the analytics bucket) is unchanged. [credentialMissing] says the
         * card has no stored credential at all (it was never saved, or was discarded as damaged,
         * e.g. sealed by a keystore key that is gone). [rejectedStatus] is the HTTP status the
         * provider refused the credential with, when it did.
         */
        internal fun localizedMessage(
            error: Throwable,
            l10n: L10n,
            provider: AgentProvider? = null,
            credentialMissing: Boolean = false,
            rejectedStatus: Int? = null,
        ): String = when {
            // Signing in again would only add a new card, so the old one is to be removed.
            provider != null && credentialMissing && error is OAuthException.NotAuthenticated &&
                !signInRefillsLostCard(provider) -> l10n.errNoSavedSignInRemoveCard
            provider != null && error is CredentialUnavailableException -> l10n.errCredential(error.reason, provider)
            // An API key has no refresh token, so its 401 surfaces as NotAuthenticated (D025). Only a
            // real 401: Poe also refuses with 403, which means a key without the permission.
            provider != null && provider.authKind == AuthKind.API_KEY && error is OAuthException.NotAuthenticated &&
                rejectedStatus == 401 ->
                if (provider == AgentProvider.OPENROUTER) {
                    l10n.errOpenRouterKeyRejected
                } else {
                    l10n.errApiKeyRejected(provider.displayName)
                }
            provider == AgentProvider.OPENROUTER && error is UsageException.Http && error.statusCode == 403 ->
                l10n.errOpenRouterKeyPermission
            else -> genericMessage(error, l10n)
        }

        private fun genericMessage(error: Throwable, l10n: L10n): String = when (error) {
            is UsageException.Unauthorized -> l10n.errAuthExpired
            is UsageException.RateLimited -> l10n.errRateLimited
            is UsageException.Http -> l10n.errHttp(error.statusCode)
            is UsageException.Decode -> l10n.errDecode(error.message.orEmpty())
            is UsageException.NoWindows -> l10n.errNoWindows
            is CredentialUnavailableException -> l10n.errCredential(error.reason)
            is OAuthException.NotAuthenticated -> l10n.errNotAuthenticated
            is OAuthException.RefreshRevoked -> l10n.errAuthExpired
            is OAuthException.RefreshFailed -> l10n.errTokenRefresh(error.detailAfterPrefix())
            is OAuthException.ExchangeFailed -> l10n.errTokenExchange(error.detailAfterPrefix())
            is OAuthException.StateMismatch -> l10n.errStateMismatch
            is OAuthException.CodeExpired -> l10n.errTokenExchange(l10n.errCodeExpired)
            is java.io.IOException -> l10n.errNetwork
            else -> error.localizedMessage?.takeIf(String::isNotBlank)
                ?: error::class.java.simpleName
        }

        private fun Throwable.detailAfterPrefix(): String =
            message?.substringAfter(": ", message.orEmpty()).orEmpty()
    }
}
