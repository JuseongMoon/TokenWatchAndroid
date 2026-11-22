package com.ScienceFiction.TokenWatchAndroid.network.orchestration

import com.ScienceFiction.TokenWatchAndroid.analytics.FetchErrorReason
import com.ScienceFiction.TokenWatchAndroid.auth.CredentialVault
import com.ScienceFiction.TokenWatchAndroid.auth.OAuthTokens
import com.ScienceFiction.TokenWatchAndroid.auth.TokenRefresher
import com.ScienceFiction.TokenWatchAndroid.auth.TokenStore
import com.ScienceFiction.TokenWatchAndroid.auth.oauth.OAuthException
import com.ScienceFiction.TokenWatchAndroid.domain.AgentProvider
import com.ScienceFiction.TokenWatchAndroid.domain.AuthKind
import com.ScienceFiction.TokenWatchAndroid.domain.AgentSnapshot
import com.ScienceFiction.TokenWatchAndroid.localization.L10n
import com.ScienceFiction.TokenWatchAndroid.localization.Lang
import com.ScienceFiction.TokenWatchAndroid.network.core.NetworkResponse
import com.ScienceFiction.TokenWatchAndroid.network.core.NetworkTransport
import com.ScienceFiction.TokenWatchAndroid.network.providers.subscription.CodexAccountClient
import com.ScienceFiction.TokenWatchAndroid.ui.add.authErrorMessage
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * D025: an API key provider's 401 says the service rejected the key and asks to remove the card and
 * add it again with a new key (OpenRouter: with a management key). Only a real 401 gets this text;
 * the analytics reason stays `auth`, and a card with no stored credential keeps the D024 text first.
 * The responses go through the real usage clients.
 */
class ApiKeyRejectionMessageTest {
    private val now = Instant.parse("2026-11-22T00:00:00Z")
    private val apiKeyProviders = listOf(
        AgentProvider.KIMI, AgentProvider.OPENROUTER, AgentProvider.DEEPSEEK, AgentProvider.POE,
        AgentProvider.ELEVENLABS,
    )

    @Test fun theFiveApiKeyProvidersAreTheOnesCovered() {
        assertEquals(apiKeyProviders.toSet(), AgentProvider.entries.filter { it.authKind == AuthKind.API_KEY }.toSet())
    }

    @Test fun theTextsAreExactlyTheAgreedStrings() {
        val ko = L10n(Lang.KO)
        val en = L10n(Lang.EN)
        val names = mapOf(
            AgentProvider.KIMI to "Kimi",
            AgentProvider.DEEPSEEK to "DeepSeek",
            AgentProvider.POE to "Poe",
            AgentProvider.ELEVENLABS to "ElevenLabs",
        )
        for ((provider, name) in names) {
            assertEquals(name, provider.displayName)
            assertEquals(
                "${name}에서 키를 거부했습니다(HTTP 401). 키가 만료되거나 삭제되지 않았는지 확인한 뒤, 이 카드를 지우고 새 키로 다시 추가해 주세요.",
                ko.errApiKeyRejected(provider.displayName),
            )
            assertEquals(
                "$name rejected the key (HTTP 401). Check that it has not expired or been deleted, then remove this card and add it again with a new key.",
                en.errApiKeyRejected(provider.displayName),
            )
        }
        assertEquals(
            "OpenRouter에서 키를 거부했습니다(HTTP 401). 키가 만료되거나 삭제되지 않았는지 확인한 뒤, 이 카드를 지우고 관리 키로 다시 추가해 주세요.",
            ko.errOpenRouterKeyRejected,
        )
        assertEquals(
            "OpenRouter rejected the key (HTTP 401). Check that it has not expired or been deleted, then remove this card and add it again with a management key.",
            en.errOpenRouterKeyRejected,
        )
    }

    @Test fun a401FromEachApiKeyProviderSaysTheKeyWasRejected() = runBlocking {
        for (lang in Lang.entries) {
            val loc = L10n(lang)
            for (provider in apiKeyProviders) {
                val snapshot = fetch(provider, status = 401, loc = loc)

                val expected = if (provider == AgentProvider.OPENROUTER) {
                    loc.errOpenRouterKeyRejected
                } else {
                    loc.errApiKeyRejected(provider.displayName)
                }
                assertEquals("$lang $provider", expected, snapshot.error)
                assertEquals("$lang $provider", FetchErrorReason.AUTH, snapshot.errorReason)
            }
        }
    }

    /** Poe's client also treats a 403 (a key without the permission) as a refusal; it is not a 401. */
    @Test fun poesRefusalWith403KeepsLoginRequired() = runBlocking {
        for (lang in Lang.entries) {
            val loc = L10n(lang)
            val snapshot = fetch(AgentProvider.POE, status = 403, loc = loc)

            assertEquals("$lang", loc.errNotAuthenticated, snapshot.error)
            assertEquals("$lang", FetchErrorReason.AUTH, snapshot.errorReason)
        }
    }

    @Test fun openRouters403StillAsksForAManagementKey() = runBlocking {
        for (lang in Lang.entries) {
            val loc = L10n(lang)
            val snapshot = fetch(AgentProvider.OPENROUTER, status = 403, loc = loc)

            assertEquals("$lang", loc.errOpenRouterKeyPermission, snapshot.error)
            assertEquals("$lang", FetchErrorReason.HTTP_4XX, snapshot.errorReason)
        }
    }

    @Test fun otherStatusesKeepTheirGenericText() = runBlocking {
        val en = L10n(Lang.EN)
        for (provider in apiKeyProviders) {
            for (status in listOf(400, 402, 404, 500, 503)) {
                assertEquals("$provider $status", en.errHttp(status), fetch(provider, status, en).error)
            }
            if (provider != AgentProvider.POE && provider != AgentProvider.OPENROUTER) {
                assertEquals("$provider 403", en.errHttp(403), fetch(provider, 403, en).error)
            }
            assertEquals("$provider 429", en.errRateLimitedRetry(5), fetch(provider, 429, en).error)
        }
    }

    @Test fun aCardWithNoStoredCredentialKeepsTheD024TextFirst() = runBlocking {
        for (lang in Lang.entries) {
            val loc = L10n(lang)
            for (provider in apiKeyProviders) {
                val snapshot = gateway(store(MemoryVault()), loc, statusFor = { error("no request without a credential") })
                    .fetchSnapshot(provider, UUID.randomUUID())
                assertEquals("$lang $provider", loc.errNoSavedSignInRemoveCard, snapshot.error)
                assertEquals("$lang $provider", FetchErrorReason.AUTH, snapshot.errorReason)
                // Even when a 401 were known as well, no saved sign-in comes first.
                assertEquals(
                    "$lang $provider",
                    loc.errNoSavedSignInRemoveCard,
                    UsageGateway.localizedMessage(
                        OAuthException.NotAuthenticated(), loc, provider, credentialMissing = true, rejectedStatus = 401,
                    ),
                )
            }
        }
    }

    @Test fun onlyApiKeyProvidersUseTheText() {
        val en = L10n(Lang.EN)
        for (provider in AgentProvider.entries - apiKeyProviders.toSet()) {
            assertEquals(
                "$provider",
                en.errNotAuthenticated,
                UsageGateway.localizedMessage(OAuthException.NotAuthenticated(), en, provider, rejectedStatus = 401),
            )
        }
    }

    /** The sign-in screen has no card to remove; its text is unchanged. */
    @Test fun theSignInScreenTextIsUnchanged() {
        for (lang in Lang.entries) {
            val loc = L10n(lang)
            assertEquals(loc.errNotAuthenticated, authErrorMessage(OAuthException.NotAuthenticated(), loc))
        }
    }

    private suspend fun fetch(provider: AgentProvider, status: Int, loc: L10n): AgentSnapshot {
        val id = UUID.randomUUID()
        val vault = MemoryVault().apply { save(id, OAuthTokens.apiKey("sk-synthetic-key")) }
        return gateway(store(vault), loc, statusFor = { status }).fetchSnapshot(provider, id)
    }

    private fun store(vault: CredentialVault) =
        TokenStore(vault, TokenRefresher { _, _ -> error("API keys cannot refresh") }, now = { now })

    private fun gateway(store: TokenStore, loc: L10n, statusFor: () -> Int): UsageGateway {
        val transport = NetworkTransport { NetworkResponse(statusFor(), emptyMap(), "{}".toByteArray()) }
        return UsageGateway(
            registry = ProviderUsageRegistry.create(transport = transport, noRedirectTransport = transport),
            tokenStore = store,
            rateLimitGate = RateLimitGate(now = { now }),
            codexAccountClient = CodexAccountClient(NetworkTransport { error("Codex plan lookup not expected") }),
            localization = { loc },
            now = { now },
        )
    }

    private class MemoryVault : CredentialVault {
        private val values = mutableMapOf<UUID, OAuthTokens>()
        override fun save(agentId: UUID, tokens: OAuthTokens) {
            values[agentId] = tokens
        }
        override fun load(agentId: UUID): OAuthTokens? = values[agentId]
        override fun delete(agentId: UUID) {
            values.remove(agentId)
        }
    }
}
