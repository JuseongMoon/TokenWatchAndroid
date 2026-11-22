package com.ScienceFiction.TokenWatchAndroid.localization

import com.ScienceFiction.TokenWatchAndroid.auth.CredentialUnavailableException
import com.ScienceFiction.TokenWatchAndroid.domain.AgentProvider
import com.ScienceFiction.TokenWatchAndroid.domain.ServiceHealth
import com.ScienceFiction.TokenWatchAndroid.domain.UsageCategory
import com.ScienceFiction.TokenWatchAndroid.domain.WindowKind
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

const val APP_LANGUAGE_STORAGE_KEY = "tokenwatch.language"

enum class AppLanguage(val wireId: String, val segmentLabel: String) {
    SYSTEM("system", "auto"),
    KOREAN("korean", "한국어"),
    ENGLISH("english", "English"),
    ;

    fun resolved(systemLanguageTag: String = Locale.getDefault().toLanguageTag()): Lang = when (this) {
        KOREAN -> Lang.KO
        ENGLISH -> Lang.EN
        SYSTEM -> if (systemLanguageTag.startsWith("ko", ignoreCase = true)) Lang.KO else Lang.EN
    }

    companion object {
        fun fromWireId(value: String?): AppLanguage = entries.firstOrNull { it.wireId == value } ?: SYSTEM
    }
}

enum class Lang { KO, EN }

/**
 * Korean/English catalog mirrored through iOS parity commit `565cfff`.
 *
 * Terminal chrome intentionally remains English in both languages; this catalog contains natural
 * language help, error, date, dialog, and accessibility text.
 */
data class L10n(val lang: Lang) {
    val a11ySettings get() = choose("설정", "Settings")
    val a11yRefresh get() = choose("새로고침", "Refresh")
    val menuRefresh get() = choose("새로고침", "Refresh")
    val menuDelete get() = choose("삭제", "Delete")
    val a11yMoveUp get() = choose("위로 이동", "Move up")
    val a11yMoveDown get() = choose("아래로 이동", "Move down")
    val demoHint get() = choose("계정 없이 표본 데이터로 앱을 둘러봅니다.", "Explore the app with sample data — no account needed.")
    val demoBanner get() = choose("표본 데이터입니다. 실제 사용량이 아닙니다.", "Sample data — not your real usage.")

    /** The first screen with no account, above its connect button (D022, iOS `emptyStateMessage`). */
    val emptyStateMessage get() = choose(
        "아직 연결한 계정이 없습니다. 쓰고 있는 AI 서비스를 연결하면 남은 사용량이 여기에 표시됩니다.",
        "No accounts connected yet. Connect the AI services you use to see your remaining usage here.",
    )

    /** Above the card list during demo mode (D022, iOS `demoConnectMessage`). */
    val demoConnectMessage get() = choose(
        "데모 화면입니다. 내 계정을 연결하면 실제 사용량이 표시됩니다.",
        "This is a demo. Connect your own account to see your real usage.",
    )
    val a11yRunDemo get() = choose("데모 실행", "Run demo")
    val a11yExitDemo get() = choose("데모 종료", "Exit demo")

    val settingsWorkHoursHelp get() = choose(
        "주간 그래프의 현재 시각 세로선이 설정한 업무시간에만 흐릅니다. 체크를 끄면 한 주 내내 균일하게 흐르고, 설정해 둔 시간대는 그대로 보관됩니다.",
        "The current-time line on weekly graphs advances only during your work hours. Uncheck to flow evenly across the whole week — your saved hours are kept.",
    )
    val workHoursButton get() = choose("[ 업무시간 설정 ]", "[ set work hours ]")
    val workHoursNotSet get() = choose("설정 안 됨", "not set")
    fun workHoursSummary(hours: Int) = choose("주 ${hours}시간", "$hours h/week")
    val workHoursEditorHelp get() = choose("블록을 탭해 해당 시간을 켜거나 끕니다.", "Tap a block to toggle that hour.")
    val workHoursSave get() = choose("[ 저장 ]", "[ save ]")
    val workHoursCancel get() = choose("[ 취소 ]", "[ cancel ]")
    val workHoursClear get() = choose("[ 지우기 ]", "[ clear ]")
    fun weekdayShort(index: Int): String = if (lang == Lang.KO) {
        listOf("월", "화", "수", "목", "금", "토", "일").getOrElse(index) { "" }
    } else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").getOrElse(index) { "" }

    val settingsRefreshHelp: String
        get() = choose(
            "화면이 켜져 있을 때만 갱신. 너무 짧으면 429 제한에 걸릴 수 있습니다. 창이 리셋되는 시각에는 한 번 더 갱신합니다.",
            "Refreshes only while the screen is on. Too short may hit the 429 rate limit. An extra refresh runs when a window resets.",
        )

    fun settingsRefreshAutoHelp(current: String) = choose(
        "auto: 사용량이 빠르게 오르면 간격을 줄이고, 멈추면 늘립니다(10초~5분). 현재 $current",
        "auto: shortens the interval while usage climbs and relaxes it when idle (10s–5m). now $current",
    )

    val settingsScreenHelp get() = choose(
        "켜면 앱을 보는 동안 화면이 꺼지지 않습니다.",
        "When on, the screen stays awake while you view the app.",
    )
    val settingsHideUnusedHelp get() = choose(
        "목록·상세에서 미사용 그래프를 숨깁니다. 퍼센테이지는 사용률 0%인 구독 그래프, 충전식은 한 번도 쓰지 않은 충전식 잔액(Extra usage 등)입니다. 총액을 알 수 없는 잔액은 항상 표시합니다.",
        "Hides unused graphs from the list and detail. Percentage covers plan graphs at 0%; credit covers prepaid balances never spent (e.g. Extra usage). Balances with an unknown total always stay visible.",
    )
    val settingsGaugeCritterHelp get() = choose(
        "사용률 100%가 된 게이지에 몬스터가 나타나고, 가끔은 쓰고 있는 게이지에도 나타나요. 게이지 줄을 눌러 잡을 수 있어요. 끄면 몬스터 출현도 멈춰요.",
        "Monsters appear on gauges that hit 100%, and now and then on gauges in use. Tap the gauge row to fight them. Turning this off also stops monsters from appearing.",
    )
    val settingsHeartbeatHelp get() = choose(
        "'$ watching …' 뒤 커서를 언더바 대신 하트로 표시합니다.",
        "Shows a heart instead of the underscore cursor after '$ watching …'.",
    )
    val settingsHeartbeatModeHelp get() = choose(
        "usage를 고르면 선택한 그래프의 잔여량을 하트 5칸으로 표시합니다(10%당 반 칸).",
        "With usage, the selected graph's remaining amount shows as 5 hearts (half a heart per 10%).",
    )
    val settingsHeartbeatNoGraphs get() = choose(
        "추적할 그래프가 없습니다. 먼저 게이지형 에이전트를 추가하세요.",
        "No graphs to track. Add a gauge-based agent first.",
    )
    val settingsHeartbeatMultiHelp get() = choose(
        "여러 개를 고르면 남은 비율의 평균을 하트로 표시합니다.",
        "Pick several and the heart shows the average of their remaining amounts.",
    )
    val settingsLanguageHelp get() = choose(
        "시스템 언어를 따르거나 직접 선택합니다.",
        "Follow the system language or pick one manually.",
    )

    val settingsNotifHelp get() = choose(
        "사용량 한도가 리셋되면 알림을 보냅니다. 세션은 5시간마다 리셋되어 자주 올 수 있습니다.",
        "Notifies you when a usage limit resets. Sessions reset every 5 hours, so they can be frequent.",
    )
    val settingsNotifDenied get() = choose(
        "알림이 꺼져 있습니다. 아래에서 Android 설정을 열어 켜세요.",
        "Notifications are off. Open Android Settings below to turn them on.",
    )
    val settingsNotifOpenSettings get() = choose(
        "[ Android 설정 열기 ↗ ]",
        "[ open Android Settings ↗ ]",
    )

    fun notifResetTitle(provider: String, account: String?): String =
        account?.takeIf(String::isNotBlank)?.let { "$provider · $it" } ?: provider

    fun notifResetBody(session: Boolean, weekly: Boolean): String = when (lang) {
        Lang.KO -> when {
            session && weekly -> "사용량 한도가 리셋되었습니다. 다시 사용할 수 있어요."
            session -> "세션 한도가 리셋되었습니다. 다시 사용할 수 있어요."
            else -> "주간 한도가 리셋되었습니다. 다시 사용할 수 있어요."
        }
        Lang.EN -> when {
            session && weekly -> "Your usage limits have reset — you're good to go."
            session -> "Your session limit has reset — you're good to go."
            else -> "Your weekly limit has reset — you're good to go."
        }
    }

    val notifDefaultTitle get() = "TokenWatch"

    val a11yBack get() = choose("뒤로", "Back")

    val settingsPrivacyHelp get() = choose(
        "화면 이동·기능 사용 여부·오류 발생 같은 익명 통계와 로그인 실패 진단(서비스·단계·오류 코드)을 앱 개선에 씁니다. 계정·이메일·토큰·API 키·사용량 수치는 전송하지 않고, 광고 식별자와 이용자 추적도 없습니다.",
        "Anonymous statistics — screens visited, features used, errors — and login failure diagnostics (service, step, error code) help improve the app. Never your accounts, emails, tokens, API keys, or usage numbers. No advertising identifiers, no tracking.",
    )
    val privacyPolicyButton get() = choose("[ 개인정보처리방침 ]", "[ privacy policy ]")
    val announcementClose get() = choose("닫기", "Close")
    val announcementNever get() = choose("다시 열지 않기", "Don't show again")
    val announcementsEmpty get() = choose("아직 받은 공지가 없습니다.", "No announcements yet.")
    val announcementsUnavailable get() = choose(
        "공지를 불러오지 못했습니다. 잠시 뒤 다시 열어보세요.",
        "Couldn't load announcements. Try again in a moment.",
    )
    fun a11yAnnouncements(unread: Int) = if (unread == 0) {
        choose("공지", "Announcements")
    } else {
        choose("공지, 안 읽음 ${unread}개", "Announcements, $unread unread")
    }

    /** Publication date. The year is only spelled out when it is not the current one. */
    fun announcementDate(
        date: Instant,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val sameYear = date.atZone(zoneId).year == now.atZone(zoneId).year
        val pattern = when {
            lang == Lang.KO && sameYear -> "M월 d일"
            lang == Lang.KO -> "yyyy년 M월 d일"
            sameYear -> "MMM d"
            else -> "MMM d, yyyy"
        }
        return DateTimeFormatter.ofPattern(pattern, dateLocale).format(date.atZone(zoneId))
    }
    val a11yStatusPage get() = choose("서비스 상태 페이지 열기", "Open service status page")
    val logoutConfirmTitle get() = choose("로그아웃하시겠어요?", "Log out?")
    val logout get() = choose("로그아웃", "Log out")
    val cancel get() = choose("취소", "Cancel")
    fun logoutMessage(provider: String) = choose(
        "$provider 계정의 저장된 토큰이 이 기기에서 삭제됩니다.",
        "The saved token for your $provider account will be removed from this device.",
    )
    val checking get() = choose("확인 중…", "Checking…")
    val unavailable get() = choose("정보 없음", "No info")
    val usageLegend get() = choose(
        "= 현재 시각 · 채움이 이 선보다 앞서면 시간보다 빠른 소비",
        "= current time · fill past this line means faster-than-time usage",
    )
    val usageAllUnusedHidden get() = choose("미사용 창은 숨김", "unused windows hidden")

    fun paceAhead(percent: Int) = choose("↑ 시간 대비 $percent%p 빠름", "↑ $percent%p ahead of pace")
    fun paceUnder(percent: Int) = choose("↓ 시간 대비 $percent%p 여유", "↓ $percent%p under pace")
    val paceEven get() = choose("≈ 시간과 비슷한 속도", "≈ on pace with time")

    fun depletionEta(days: Int, hours: Int, minutes: Int): String = when (lang) {
        Lang.KO -> when {
            days > 0 -> "약 ${days}일 ${hours}시간 후"
            hours > 0 -> "약 ${hours}시간 ${minutes}분 후"
            else -> "약 ${max(1, minutes)}분 후"
        }
        Lang.EN -> when {
            days > 0 -> "in ~${days}d ${hours}h"
            hours > 0 -> "in ~${hours}h ${minutes}m"
            else -> "in ~${max(1, minutes)}m"
        }
    }

    fun depletionWarning(eta: String) = choose(
        "이 속도면 리셋 전 소진 예상 ($eta)",
        "At this rate, will run out before reset ($eta)",
    )

    fun a11yUsed(percent: Int) = choose("$percent% 사용", "$percent% used")
    fun a11yRemaining(percent: Int) = choose("$percent% 남음", "$percent% left")
    val creditApproxNote get() = choose(
        "총액은 관측된 최고 잔액 기준 추정",
        "total estimated from highest observed balance",
    )
    val creditResetButton get() = choose("[재설정]", "[reset]")
    val creditResetTitle get() = choose("게이지 기준 재설정", "Reset gauge scale")
    val creditResetConfirm get() = choose("재설정", "Reset")
    val creditResetMessage get() = choose(
        "현재 잔액을 100%(가득)로 삼아 이 게이지의 기준을 다시 잡습니다. 이상값으로 게이지가 낮게 굳었을 때 사용하세요.",
        "Re-baselines this gauge, treating the current balance as 100% (full). Use when a spike has frozen the gauge too low.",
    )
    val resetDone get() = choose("리셋됨", "reset")

    fun resetExact(date: Instant, kind: WindowKind, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val pattern = when (lang to kind) {
            Lang.KO to WindowKind.SESSION -> "a h:mm"
            Lang.KO to WindowKind.WEEKLY -> "M월 d일 a h:mm"
            Lang.EN to WindowKind.SESSION -> "h:mm a"
            Lang.EN to WindowKind.WEEKLY -> "MMM d, h:mm a"
            else -> error("Unsupported language/window kind")
        }
        return DateTimeFormatter.ofPattern(pattern, dateLocale)
            .format(date.atZone(zoneId))
    }

    fun resetRemaining(kind: WindowKind, days: Int, hours: Int, minutes: Int): String = when (kind) {
        WindowKind.SESSION -> when (lang) {
            Lang.KO -> if (hours > 0) "${hours}시간 ${minutes}분 남음" else "${minutes}분 남음"
            Lang.EN -> if (hours > 0) "${hours}h ${minutes}m left" else "${minutes}m left"
        }
        WindowKind.WEEKLY -> when (lang) {
            Lang.KO -> if (days > 0) "${days}일 ${hours}시간 남음" else "${hours}시간 남음"
            Lang.EN -> if (days > 0) "${days}d ${hours}h left" else "${hours}h left"
        }
    }

    fun resetLine(exact: String, remaining: String?): String = when (lang) {
        Lang.KO -> remaining?.let { "리셋 $exact · $it" } ?: "리셋 $exact"
        Lang.EN -> remaining?.let { "resets $exact · $it" } ?: "resets $exact"
    }

    val errAuthExpired get() = choose(
        "인증이 만료되었습니다. 다시 로그인해 주세요.",
        "Authentication expired. Please log in again.",
    )
    val errRateLimited get() = choose("요청이 많아 잠시 대기 중입니다.", "Too many requests. Waiting a moment.")
    fun errHttp(code: Int) = choose("사용량 조회 실패 (HTTP $code).", "Failed to fetch usage (HTTP $code).")
    fun errDecode(message: String) = choose("응답 해석 실패: $message", "Failed to read response: $message")
    val errNoWindows get() = choose("표시할 사용량 창이 없습니다.", "No usage windows to display.")
    fun errRateLimitedRetry(minutes: Int) = choose(
        "요청이 많아 잠시 대기 중입니다. 약 ${minutes}분 후 재시도합니다.",
        "Too many requests. Retrying in ~$minutes min.",
    )
    fun errRateLimitedRetryStale(minutes: Int) = choose(
        "요청이 많아 대기 중입니다. 약 ${minutes}분 후 재시도 · 아래 그래프는 갱신되지 않습니다.",
        "Too many requests. Retrying in ~$minutes min · usage below isn't updating.",
    )
    fun errTokenExchange(message: String) = choose("토큰 교환 실패: $message", "Token exchange failed: $message")
    fun errTokenRefresh(message: String) = choose("토큰 갱신 실패: $message", "Token refresh failed: $message")
    val errNotAuthenticated get() = choose("로그인이 필요합니다.", "Login required.")

    /** A stored credential this device could not read or write just now (D021). No retry is promised. */
    val errCredentialUnavailable get() = choose(
        "기기 보안 저장소를 잠시 읽지 못했습니다. 잠시 후 다시 시도해 주세요.",
        "Couldn't read this device's secure storage just now. Please try again in a moment.",
    )

    /** The keystore key that sealed a credential is gone, which does not come back (I003). */
    val errCredentialKeyMissing get() = choose(
        "이 기기의 보안 저장소 키를 찾을 수 없어 다시 로그인해야 합니다.",
        "This device's secure storage key is missing. Please sign in again.",
    )

    /** [errCredentialKeyMissing] for a card that signing in again would not refill ([signInRefillsLostCard]). */
    val errCredentialKeyMissingRemoveCard get() = choose(
        "이 기기의 보안 저장소 키를 찾을 수 없습니다. 이 카드를 지우고 다시 추가해 주세요.",
        "This device's secure storage key is missing. Remove this card and add it again.",
    )

    /** A card with no stored credential at all, which signing in again would not refill. */
    val errNoSavedSignInRemoveCard get() = choose(
        "저장된 로그인 정보가 없습니다. 이 카드를 지우고 다시 추가해 주세요.",
        "No saved sign-in for this card. Remove this card and add it again.",
    )

    /** The text for an unusable stored credential; only a missing key asks to sign in again. */
    fun errCredential(reason: CredentialUnavailableException.Reason): String =
        if (reason == CredentialUnavailableException.Reason.KEY_MISSING) errCredentialKeyMissing else errCredentialUnavailable

    /**
     * A card's text for an unusable stored credential. A missing key asks to sign in again where
     * that refills this card, and to remove it and add it again where it would only add a new one.
     */
    fun errCredential(reason: CredentialUnavailableException.Reason, provider: AgentProvider): String =
        if (reason == CredentialUnavailableException.Reason.KEY_MISSING && !signInRefillsLostCard(provider)) {
            errCredentialKeyMissingRemoveCard
        } else {
            errCredential(reason)
        }
    val errNetwork get() = choose(
        "네트워크에 연결할 수 없습니다. 인터넷 연결을 확인한 뒤 다시 시도해 주세요.",
        "Couldn't reach the network. Check your internet connection and try again.",
    )

    /** OpenRouter 401: the key is wrong, expired, or deleted. */
    val errOpenRouterKeyRejected get() = choose(
        "OpenRouter에서 키를 거부했습니다(HTTP 401). 키가 만료되거나 삭제되지 않았는지 확인한 뒤, 이 카드를 지우고 관리 키로 다시 추가해 주세요.",
        "OpenRouter rejected the key (HTTP 401). Check that it has not expired or been deleted, then remove this card and add it again with a management key.",
    )

    /** An API key provider's 401 (D025). [name] is the service name shown in the app. */
    fun errApiKeyRejected(name: String) = choose(
        "${name}에서 키를 거부했습니다(HTTP 401). 키가 만료되거나 삭제되지 않았는지 확인한 뒤, 이 카드를 지우고 새 키로 다시 추가해 주세요.",
        "$name rejected the key (HTTP 401). Check that it has not expired or been deleted, then remove this card and add it again with a new key.",
    )

    /** OpenRouter 403: authenticated, but this key may not read the account's credits. */
    val errOpenRouterKeyPermission get() = choose(
        "이 키로는 계정 크레딧 잔액을 조회할 수 없습니다(HTTP 403). 일반 API 키가 아닌 관리 키가 필요하며, 워크스페이스 전용 관리 키는 계정 단위 조회가 거부될 수 있습니다.",
        "This key cannot read the account's credit balance (HTTP 403). A management key is required, not a regular API key, and a workspace-scoped management key may be refused for account-level lookups.",
    )
    fun errParse(message: String) = choose("응답 파싱 실패: $message", "Failed to parse response: $message")
    val errInvalidApiKey get() = choose(
        "API 키가 올바르지 않습니다. 키를 다시 확인해 주세요.",
        "That API key isn't valid. Please check it and try again.",
    )

    /**
     * First line of the API key screen, above the field (D021): where to create which key, before
     * anything is typed. Byte-for-byte the iOS `apiKeyGuide`; it also absorbed the old hints under
     * the field, so nothing is said twice. Null for providers that do not sign in with a key.
     */
    fun apiKeyGuide(provider: AgentProvider): String? = when (provider) {
        AgentProvider.KIMI -> choose(
            "Kimi Code 콘솔에서 이 앱 전용 API 키를 새로 만들어 붙여넣으세요. 이 키로 쿼터를 사용할 수도 있습니다.",
            "Create a new API key just for this app in the Kimi Code console and paste it here. A key can also spend your quota.",
        )
        // GET /api/v1/credits (the account-wide balance) accepts only a management key.
        AgentProvider.OPENROUTER -> choose(
            "일반 API 키가 아니라 관리 키(Management Key)가 필요합니다. OpenRouter 설정 > Management Keys에서 만든 키를 붙여넣으세요.",
            "This needs a Management Key, not a regular API key. Paste a key created under Settings > Management Keys in OpenRouter.",
        )
        AgentProvider.DEEPSEEK -> choose(
            "DeepSeek 플랫폼의 API keys 페이지에서 키를 만들어 붙여넣으세요.",
            "Create a key on the DeepSeek Platform's API keys page and paste it here.",
        )
        AgentProvider.POE -> choose(
            "Poe의 API key 페이지에서 키를 복사해 붙여넣으세요.",
            "Copy your key from Poe's API key page and paste it here.",
        )
        AgentProvider.ELEVENLABS -> choose(
            "ElevenLabs 설정의 API Keys에서 키를 만들어 붙여넣으세요.",
            "Create a key under API Keys in your ElevenLabs settings and paste it here.",
        )
        AgentProvider.CLAUDE, AgentProvider.CODEX, AgentProvider.COPILOT, AgentProvider.GROK,
        AgentProvider.CURSOR,
        -> null
    }

    /** Pastes the clipboard into the API key field; the clipboard is read only on this tap. */
    val apiKeyPaste get() = choose("[ 붙여넣기 ]", "[ paste ]")
    val errStateMismatch get() = choose(
        "로그인 응답 검증에 실패했습니다(state 불일치). 다시 시도해 주세요.",
        "Login response failed verification (state mismatch). Please try again.",
    )
    val errCodeInvalid get() = choose(
        "코드 형식을 알아볼 수 없습니다. 복사한 내용을 다시 확인해 주세요.",
        "That code isn't in a format we recognize. Check what you copied.",
    )
    val errCodeExpired get() = choose(
        "코드가 만료되었거나 이미 사용되었습니다. 다시 로그인해 주세요.",
        "The code expired or was already used. Please sign in again.",
    )

    /**
     * Top of the provider list: sign-in and lookups depend on each provider's policies and can stop
     * without notice, with the promise that outages are watched and fixed quickly.
     */
    val addAgentPolicyNotice get() = choose(
        "로그인 및 사용량 조회는 각 제공업체의 정책에 의존하며, 정책 변경 시 예고 없이 중단될 수 있습니다. 장애는 여러 경로로 상시 모니터링 중이며, 문제 발생 시 신속히 대응합니다.",
        "Sign-in and usage lookups depend on each provider's policies and may stop working without notice when those change. Outages are monitored continuously across multiple signals; issues are addressed promptly.",
    )

    /** Signature at the notice's bottom-right, in front of the slime. */
    val addAgentNoticeSignature get() = choose("토큰워치 팀", "TokenWatch team")

    /**
     * Above Claude's sign-in button (D021): what the next screen asks for and what the connection
     * is used for. Kept byte-for-byte identical to iOS.
     */
    val claudeSignInNotice get() = choose(
        "다음 화면에서 Anthropic 로그인과 권한 동의를 진행합니다. TokenWatch는 이 연결을 계정 이메일·조직 이름 표시와 남은 사용량·리셋 시간 조회에만 쓰며, 메시지를 보내지 않습니다. 로그인 토큰은 이 기기의 보안 저장소에만 저장되고 개발자 서버로 보내지 않습니다.",
        "Next, you'll sign in to Anthropic and review the permission request. TokenWatch uses this connection only to show your account email and organization name and to read your remaining usage and reset times. It never sends messages. Your sign-in token is stored only in this device's secure storage and is never sent to our servers.",
    )

    /** The notice above a provider's sign-in button, or null. Only Claude has one (D021). */
    fun signInNotice(provider: AgentProvider): String? =
        if (provider == AgentProvider.CLAUDE) claudeSignInNotice else null

    fun browserSheetIntro(provider: String) = choose(
        "$provider 계정으로 로그인하고 연결을 승인하세요. 로그인 창은 앱 안에서 열리고, 승인하면 자동으로 닫힙니다.",
        "Sign in with your $provider account and approve the connection. The sign-in window opens inside the app and closes automatically once you approve.",
    )
    val browserSheetOpen get() = choose("[ 로그인 ]", "[ sign in ]")
    val browserOtherAccountHint get() = choose(
        "이미 로그인돼 있으면 바로 승인 화면이 열립니다. 다른 계정을 추가하려면 아래 버튼을 쓰세요.",
        "If you're already signed in, the approval screen opens right away. To add a different account, use the button below.",
    )
    val browserOtherAccount get() = choose("[ 다른 계정으로 로그인 ]", "[ sign in with another account ]")
    val browserWaiting get() = choose("로그인 창에서 승인을 기다리는 중…", "waiting for approval in the sign-in window…")
    val browserCancelledHint get() = choose(
        "로그인 창이 닫혔습니다. 다시 시도할 수 있습니다.",
        "The sign-in window was closed. You can try again.",
    )

    /** [manualFallback]: the provider has the paste-the-code fallback, so it is suggested too. */
    fun browserSessionFailed(manualFallback: Boolean) = if (manualFallback) {
        choose(
            "로그인 창을 열지 못했습니다. 다시 시도하거나 코드를 직접 입력해 주세요.",
            "Couldn't open the sign-in window. Try again or enter the code manually.",
        )
    } else {
        choose("로그인 창을 열지 못했습니다. 다시 시도해 주세요.", "Couldn't open the sign-in window. Please try again.")
    }
    /** The fixed loopback port (Codex) is taken, usually by a sign-in still waiting elsewhere. */
    val browserPortInUse get() = choose(
        "로그인을 받을 준비를 하지 못했습니다. 다른 앱에서 진행 중인 로그인이 있다면 끝낸 뒤, 잠시 후 다시 시도해 주세요.",
        "Couldn't get ready to receive the sign-in. If another app has a sign-in in progress, finish it, then try again in a moment.",
    )
    val browserProviderError get() = choose(
        "로그인 창에서 승인이 완료되지 않았습니다. 다시 시도해 주세요.",
        "Sign-in was not completed in the sign-in window. Please try again.",
    )
    val browserManualHint get() = choose("자동으로 연결되지 않나요?", "Not connecting automatically?")
    val browserManualButton get() = choose("[ 코드 직접 입력 ]", "[ enter code manually ]")
    val manualCodeGet get() = choose("[ 코드 받기 ↗ ]", "[ get code ↗ ]")
    val manualCodePrompt get() = choose(
        "승인 후 표시되는 코드를 복사해 아래에 붙여넣으세요.",
        "Copy the code shown after approving and paste it below.",
    )
    val manualCodePlaceholder get() = choose("코드 붙여넣기…", "paste code…")
    val manualConnect get() = "[ CONNECT ]"
    val manualPaste get() = choose("[ 붙여넣기 ]", "[ paste ]")
    val errAuthMethodUnavailable get() = choose(
        "이 로그인 방식은 곧 지원됩니다.",
        "This sign-in method is coming soon.",
    )

    val deviceFlowRequesting get() = choose("코드 요청 중…", "requesting code…")
    val deviceFlowPrompt get() = choose(
        "브라우저에서 아래 코드를 입력해 인증하세요.",
        "Enter this code in your browser to authorize.",
    )
    val deviceFlowOpen get() = choose("[ 브라우저 열기 ↗ ]", "[ open browser ↗ ]")
    val deviceFlowWaiting get() = choose("인증 대기 중…", "waiting for authorization…")
    val deviceFlowExpired get() = choose(
        "코드가 만료되었습니다. 다시 시도해 주세요.",
        "The code expired. Please try again.",
    )
    val deviceFlowDenied get() = choose("인증이 거부되었습니다.", "Authorization was denied.")
    val copilotAccountLookupFailed get() = choose(
        "GitHub 계정 정보를 확인하지 못해 로그인을 완료하지 않았습니다. 다시 시도해 주세요.",
        "Couldn't confirm the GitHub account, so sign-in was not completed. Please try again.",
    )

    /** Polling login that only needs the page approved, without a code to enter (Cursor). */
    fun pollingLoginPrompt(provider: String) = choose(
        "앱 안에 열린 $provider 로그인 페이지에서 로그인하고 승인하세요. 승인되면 자동으로 연결됩니다.",
        "Sign in on the $provider page opened in the app and approve. It connects automatically once approved.",
    )
    val pollingLoginOpen get() = choose("[ 로그인 페이지 열기 ↗ ]", "[ open sign-in page ↗ ]")
    val pollingLoginTimedOut get() = choose(
        "로그인 대기 시간이 지났습니다. 다시 시도해 주세요.",
        "Sign-in timed out. Please try again.",
    )
    val codexAdditionalLimit get() = choose("추가 한도", "Additional limit")

    fun usageCategoryLabel(category: UsageCategory) = when (category) {
        UsageCategory.SUBSCRIPTION -> choose("구독 사용량", "subscription")
        UsageCategory.API_CREDIT -> choose("API 크레딧", "API credit")
    }

    fun serviceHealthLabel(health: ServiceHealth) = when (health) {
        ServiceHealth.OPERATIONAL -> choose("정상", "operational")
        ServiceHealth.CAUTION -> choose("주의", "caution")
        ServiceHealth.MAJOR -> choose("이상", "outage")
        ServiceHealth.TOTAL_OUTAGE -> choose("전체 이상", "total outage")
        ServiceHealth.MAINTENANCE -> choose("전체 점검중", "under maintenance")
        ServiceHealth.UNKNOWN -> choose("알 수 없음", "unknown")
    }

    val serviceMaintenanceBadge get() = choose("점검중", "maintenance")

    val dateLocale: Locale
        get() = Locale.forLanguageTag(if (lang == Lang.KO) "ko-KR" else "en-US")

    fun relativeTime(date: Instant, relativeTo: Instant = Instant.now()): String {
        val duration = Duration.between(relativeTo, date)
        val future = !duration.isNegative
        val seconds = kotlin.math.abs(duration.seconds)
        val amountAndUnit = when {
            seconds < 60 -> return choose("방금", "now")
            seconds < 3_600 -> (seconds / 60) to choose("분", "m")
            seconds < 86_400 -> (seconds / 3_600) to choose("시간", "h")
            else -> (seconds / 86_400) to choose("일", "d")
        }
        val (amount, unit) = amountAndUnit
        return when (lang) {
            Lang.KO -> if (future) "$amount$unit 후" else "$amount$unit 전"
            Lang.EN -> if (future) "in $amount$unit" else "$amount$unit ago"
        }
    }

    fun absoluteDateTime(date: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val pattern = if (lang == Lang.KO) "M월 d일 a h:mm" else "MMM d, h:mm a"
        return DateTimeFormatter.ofPattern(pattern, dateLocale).format(date.atZone(zoneId))
    }

    internal fun choose(korean: String, english: String): String = if (lang == Lang.KO) korean else english
}

/**
 * Whether signing in again refills a card that lost its stored credential, so its text may say
 * "sign in again". It follows how a sign-in finds its card: email providers by the signed-in email.
 * Copilot matches by the GitHub id in the card's stored credential, which such a card no longer
 * has, and an API key carries no account, so for them a sign-in only adds a new card and the text
 * says to remove this one and add it again instead.
 */
internal fun signInRefillsLostCard(provider: AgentProvider): Boolean = when (provider) {
    AgentProvider.CLAUDE, AgentProvider.CODEX, AgentProvider.GROK, AgentProvider.CURSOR -> true
    AgentProvider.COPILOT, AgentProvider.KIMI, AgentProvider.OPENROUTER, AgentProvider.DEEPSEEK,
    AgentProvider.POE, AgentProvider.ELEVENLABS,
    -> false
}
