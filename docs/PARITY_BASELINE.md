# TokenWatch Android parity baseline

> This document is the public feature-comparison table between the iOS and Android apps,
> and the single place recording how far Android has been synced. Pricing strategy,
> unreleased plans and operational procedures do not belong in this repository's `docs/`.

The Android sources mirror the portable iOS patches through commit `bfdb4ed` on `dev`, the iOS
1.3.0 (16) content: the review prompt, login failure diagnostics, the two analytics additions,
the split "hide unused graphs" setting, and the credit-gauge reset confirmation described below.
Since 2.0.0 (17) it also mirrors the optional app account and the monster hunt
through iOS commit `758d853` on `feature/account` (`a8fc3a9`, `2d268f8`, `dfae3ea`, `26b74fc`,
`0ab185e`, `816d6aa`, `8e5ab75`, `bef30eb`, `6bc67ae`, `b5aa200`, `e2e2152`, `5a452e8`,
`35c4764`, `e5309c2`, `c18446d`, `d481230`, `9f86767`, `b4ba166`, `70c5f73`, `798d946`, `d536b55`,
`29edee1`, `834613b`, `8c62ad9`, `78e7b1f`, `4a9112b`, `dd427e5`, `399898c`, `758d853`), described under
"Optional app account" and "Monster hunt and adventurer ranks" below; `4a9112b` is the 2.0.0 (17)
version bump.
It also mirrors the authentication fixes of iOS `cfe6076` on `dev`: a per-account credential
generation so a refresh or fetch that finishes after a re-login or removal cannot overwrite or clear
the newer credential, Codex refresh failures classified like the official Codex CLI, Copilot
accounts identified by the GitHub numeric user id, Copilot Free quotas read per lane, one outcome per
loopback sign-in attempt (code, provider error or timeout), polling logins that survive transient
network errors and poll again on return to the foreground, network failures shown as a localized
message, and OpenRouter key rejections explained (the balance needs a management key).
`a9867ee` only adds an iOS DEBUG launch argument, `5e62173` only extends the iOS privacy manifest and
`ec0169e` only raises the iOS build number, so none of them has an Android counterpart.
It also mirrors iOS `e356be2` and `50d53f7` on `dev` (D012): credit gauges carry monsters too,
described under "Monster hunt and adventurer ranks" below.
It also mirrors iOS `dd8e282` on `dev` (D019, D020): Codex signs in through the sign-in window and
the loopback listener on its registered port 1455 on both platforms, and `login_abandon` carries
`elapsed` and `attempt`, both described below.
It also mirrors iOS `b313f3d` on `dev` (D021, first pass): the notice above Claude's sign-in
button, the API key guides and paste button, token failures classified by cause, and `credential`
for secure storage that cannot be read right now, described below.
It also mirrors iOS `c564aa0` on `dev` (D021, second pass): fetch error and recovery events compare
each result with the outcome kept on the device, described below.
It also mirrors iOS `586c045` on `dev` (D022): the first screen with no account leads with
connecting one, and demo mode offers a way straight to connecting, described below.
It also mirrors iOS `280e382` on `dev` (D023): a 100% bar no longer draws the decorative slime, so
everything on a bar can be fought, and the detail screen draws no monster, described under
"Monster hunt and adventurer ranks" below.
Uncommitted iOS working-tree changes are deliberately not part of this baseline.

Firebase Analytics runs against the Android app's own Firebase registration and
`google-services.json`; the iOS Firebase application identifier is not reused.

## Included behavior

- Credit-gauge peak reset confirmation (iOS `2d86bd8`): an estimated-total gauge's reset button
  requests a terminal-styled confirmation at the detail-screen level. It shows the affected window
  label and only resets that window after confirmation; cancel leaves the observed peak intact.
- Review prompt (iOS `3fe80c8`): one request per install, gated by the shared
  `ReviewPromptPolicy` — signed in, three days since the first launch, five cold starts, and every
  card currently loading without an error. Android launches the Play in-app review flow, whose
  sheet Play may decline to show, so `store_review {source=prompt}` counts requests rather than
  displays; the prompt is marked spent before the flow starts. The settings row opens the store
  listing instead (`source=settings`), since Play's sheet cannot be triggered on demand, where iOS
  can deep-link to its review page. Demo mode never qualifies.
- Login failure diagnostics (iOS `c86095a`): a fire-and-forget POST of platform, app version,
  build, provider, auth method, stage and a bucketed error code to the developer endpoint, so a
  provider-side sign-in change is visible before the store reviews are. `LoginFailureCode` is the
  shared classification table; the report carries no identifier, account data or raw error text and
  is gated by the same PRIVACY opt-out, demo check and debug rule as analytics. Android classifies
  the exchange/refresh/device/API-key failures from the exception, matching what iOS sends.
- `login_abandon` diagnostics (D020, iOS `dd8e282`): the event adds `elapsed` (`lt10s` under
  10 s, `10_60s` from 10 s to 60 s inclusive, `gt60s` over 60 s, wall-clock time since that
  attempt's `login_start`, background time included) and `attempt` (`1`, `2`, `3` for three and
  more: that provider's `login_start` count since its last `login_success`). No `auth_kind`, since
  the stage already tells the methods apart. The start times and counts are process-wide and never
  stored, like the iOS `LoginFunnelTracker` singleton: Android keeps them in the app container, so
  only an app restart starts them over. The funnel's provider and stage live in the
  activity-retained add-agent view model, so an activity recreated mid-login (rotation, dark mode,
  language) no longer logs a second `login_start` or loses the failure that follows.
- Add-agent guidance (D021, iOS `b313f3d`): Claude's sign-in screen shows a notice above its
  sign-in button saying what the next screen asks for and what the connection is used for. Each API
  key screen opens with a one-line guide to where its key is made (OpenRouter: a Management Key,
  said before anything is typed), which replaces the hints that used to sit under the field. Both
  are the iOS strings byte for byte. A paste button next to the masked field reads the clipboard
  only when tapped, and the field is still cleared on submit.
- First-run entry (D022, iOS `586c045`): with no account and outside demo mode, the main screen
  shows a one-line explanation, a full-width `[ + ADD AGENT ]`, the on-device storage note, and a
  smaller `[ ▶ RUN DEMO ]` with its hint; the add button under the list appears once an account
  exists. During demo mode a box above the cards offers `[ + ADD MY AGENT ]`, which goes through
  the usual demo exit (`demo_end`, demo mode off) and then opens the add-agent screen; the existing
  exit button stays. The texts are the iOS strings byte for byte. The add-agent `screen_view`
  carries `source` (`empty_state`, `demo`, `list`); other screen views are unchanged. Android has no
  store screenshot mode, so the demo box has nothing to hide for.
- Fetch outcome transitions (D021, iOS `c564aa0`): `usage_fetch_error` and `usage_fetch_recover`
  compare each result with the account's last outcome kept on the device (`ok`, an error reason, or
  `paused`), so a new process does not count the same error again. None or `ok` to an error, or an
  error to another reason, is one error; an error to `ok` is one recovery; the same value, a first
  success, or anything after `paused` sends nothing. A result is recorded only once the store has
  accepted it, so a result discarded because the account was removed or signed in again meanwhile
  is never counted; the check, the comparison and the write share one DataStore transaction, and the
  event is sent after it. While analytics is not actually collecting (opt-out, debug gate,
  unconfigured), a result only marks its account `paused`; entering demo mode marks every account
  `paused` and nothing is recorded during demo mode; removing an account forgets it. A fetch held back
  by the 429 backoff counts as `rate_limit`, as on iOS. Analytics bookkeeping never fails a fetch,
  and an event may be lost if the process ends right after the write.
- User properties `agents_count` and `providers` (iOS `831120d` sends them at the same moments): sent
  at startup, when a card is added or removed, and when the PRIVACY toggle is switched back on, with
  collection enabled first. Signing in again to an existing card changes neither value. With no card
  left they are `0` and unset. Android follows the list stored on the device, so nothing is sent
  before the stored list and settings are read and the demo cards are never counted; it also sends
  the same values again after a settings change and when demo mode ends. `providers` lists each
  service once, where iOS repeats it per card. Android versions up to 2.0.4 never sent these two.
- Token failures by cause (D021, iOS `b313f3d`): `usage_fetch_error.reason` for a failed token
  request follows its `LoginFailureCode`. Signed out, revoked, 400/401, or an OAuth rejection named
  in the body (`invalid_grant`, `invalid_client`, `redirect_mismatch`) is `auth`; 429 `rate_limit`;
  5xx `http_5xx`; any other 4xx `http_4xx`; an unreadable 2xx `parse`; no code, 0 or 3xx `other`.
  A provider outage or throttling therefore no longer reads as users having to sign in again.
  Secure storage that cannot be read right now is `credential`, and its card message does not ask
  the user to sign in again.
- Copilot same-account matching is the same as iOS (`AgentStore.existingAgent(for:tokens:)`): a
  Copilot sign-in is matched by GitHub numeric user id only. Readable cards that store an id are
  compared directly, then a legacy card without one is matched only when its own stored token still
  proves the same id; the matched card keeps its id and gets the new token. A card whose stored
  credential cannot be read (a missing key or a keystore error included) cannot prove its account,
  so it is skipped: it no longer blocks the sign-in, and with no proven match the sign-in becomes a
  new card while the old card stays until the user removes it.
- API key rejection (D025, the same texts as iOS): a 401 from Kimi, DeepSeek, Poe or ElevenLabs says
  the service rejected the key and asks to check that it has not expired or been deleted, then to
  remove the card and add it again with a new key; OpenRouter's 401 asks for a management key the
  same way, and its 403 keeps the management-key text. Only a real 401 gets these texts (Poe's 403,
  a key without the permission, still reads "Login required."), a card with no stored credential
  keeps the D024 text first, and the analytics reason stays `auth`.
- "hide unused graphs" split (iOS `6171f42`): a heading with two checkboxes. `percentage (0%)`
  keeps the single-toggle era key and `hide_unused` event, so existing choices carry over;
  `credit (never used)` hides credit gauges whose provider-supplied total is untouched (e.g.
  Claude Extra usage at $0 this month) and logs `hide_unused_credit`. Estimated-total gauges and
  plain balances always stay visible, since "full" cannot be told apart from "unused" there.
- `notif_auth` user property: Android has no provisional notification state, so a granted runtime
  permission with notifications enabled reads `authorized`, an unanswered permission
  `not_determined`, and anything else `denied`. Re-read whenever the app comes forward.

- Ten providers: the seven audited at `31a2e2c`, plus Grok and Cursor re-introduced with official
  CLI login flows (`8cff71c`, `d856eac`) and Kimi Code (`db7fc6b`). Grok reads the weekly pool
  from `creditUsagePercent` only, refreshes on 401 but not on 403, and has no status source
  (status.x.ai blocks automated reads). Cursor reads the dashboard usage summary with a session
  cookie over a transport that never follows redirects, and signs in again when its token
  expires. Kimi probes both regional hosts before a card exists and reads the new
  `usages.limit_*` shape before the legacy one. Plans carried by a usage response (Grok,
  Cursor) are stored on every fetch.
- Three authentication families on Android: in-app sign-in window with a loopback callback
  (Claude, Grok, Codex; Claude keeps a paste-the-code fallback), polling login with the approval
  page in an in-app tab (Copilot with a code, Cursor without), and API keys. Pages involved in
  signing in (approval, key issuance, code pages) open inside the app. Codex moved off the
  embedded WebView (Android 2.0.3, iOS `dd8e282`), which many users found blocked (Cloudflare's
  browser check, identity providers that refuse embedded browsers); its authorize parameters,
  token exchange, refresh and stored credential are unchanged, so existing Codex accounts need no
  migration, and its login events are tagged `auth_kind=oauth_browser` on both platforms.
- The loopback listener binds 127.0.0.1 and ::1 on one port (an ephemeral one, or the port a
  provider's redirect is registered on: Codex `localhost:1455/auth/callback`), accepts only the
  callback path and the expected state, answers `302` to `tokenwatch://login-complete`, and hands the code over only after that
  response is written. ::1 is best-effort on an ephemeral port. On a fixed port, another app
  holding either address ends the attempt as `loopback_port_in_use`, since `localhost` resolving to
  ::1 would hand that app the callback; a device without an IPv6 loopback listens on IPv4 alone. A code exchange that fails before reaching the server is retried once,
  and the failure screen's RETRY repeats only the exchange; `invalid_grant` at exchange reads as
  an expired code rather than "log in again".
- Signing in again with an account that already has a card replaces that card's token instead
  of adding a second card.
- The add-agent list opens with a policy notice signed by the team and the weekly green slime.
- Work-hour-aware weekly gauge markers with a persisted 7 x 24 schedule.
- A side-effect-isolated demo mode with sample subscription and credit data.
- Demo samples keep one exhausted gauge animated and one warning-red gauge visible, with the demo
  notice colocated with the exit control instead of occupying a persistent top banner.
- OAuth refresh-token rotation is caller-cancellation-safe, coalesced per account, persisted with a
  retry, and permanently revoked refresh tokens are invalidated locally.
- Hardened Retry-After parsing, local-date Copilot resets, one-shot browser storage, masked API keys,
  cancellation preservation, and empty-window failure handling from `d45432d`.
- Surprise-reset detection rejects sliding unused reset timestamps and keeps fired notification IDs
  outside the scheduled-notification namespace.
- Subscription gauges, reverse-fill prepaid-credit gauges, and absolute balance
  fallback text.
- Exact credit totals where providers expose them, observed-peak estimates where
  they do not, and per-window peak reset.
- Claude extra-usage monthly credit balance.
- Foreground-only refresh with off/30s/60s/5m/adaptive settings.
- Adaptive ladder `[10, 20, 30, 60, 120, 180, 300]`, a 60-second entry reset,
  surge jumps to 30 or 10 seconds, and reset-time refresh.
- Per-agent in-flight suppression and a 20-second minimum usage-fetch spacing.
- 429 `Retry-After` handling with five-minute fallback, last-good graphs, and a
  localized stale-data/retry notice.
- Claude usage requests identified as `claude-code/2.1.0` with JSON headers.
- Provider status polling based on leaf-component counts, with operational,
  caution, major, total-outage, and all-maintenance classifications. Transient
  transport/schema failures preserve the last good value and retry immediately.
- Inline card-header service status (major blinks, total outage remains static,
  and all-maintenance uses text), remaining-balance accessibility text, and
  gauge-like heartbeat tracking for both subscription and credit gauges.
- An animated settings preview and the lighter slime shadow palette. (The 100% gauge slime and
  its eight-step fades were removed in D023.)
- A vertically constrained settings screen whose heartbeat target marker (`[v]`)
  is visually distinct from on/off toggles (`[x]`).
- Manual Codex detail refresh reads the current plan from `accounts/check`,
  persists plan changes, bypasses burst spacing, and refreshes account metadata.
- Gauge monsters walk at the slower weekly pace on weekly gauges and at the faster session pace
  on session gauges.
- Terminal-styled account-aware logout confirmation is shared by detail and
  settings, and the loading spinner uses the six-frame four-lit-dot animation.
- Hybrid reset notifications combine scheduled reset alarms with persisted
  surprise-reset detection and best-effort background refresh. Weekly alerts
  default on, session alerts default off.
- Exactly unused heartbeat tracking shows five filled hearts with a blinking
  thin inner rim.
- A startup announcement/patch-note popup driven by a server feed, plus an inbox that lists
  delivered announcements. The popup and the list disagree on purpose: the list keeps items that
  have been taken down, fall outside this build's version range, or were dismissed, because it is
  history rather than an interruption. Closing hides an announcement for one launch, dismissing
  excludes it permanently, and reading in the list never switches the popup off. Unread badges
  count only currently live announcements.
- Feed fetches are throttled to one hour after a success and held off five minutes after a
  failure, with the first check of each process always running. The cached feed decides what to
  show, so a popup still appears offline, and a network result never replaces a card being read.
- The work-hours feature has an on/off toggle separate from the schedule. The flag is tri-state:
  unset derives from whether hours are painted, so existing installs keep the feature after
  updating, and switching it off preserves the saved schedule.

## Optional app account

- A TokenWatch account of its own, separate from the AI service accounts: Sign in with Apple or
  Google through Firebase Auth. It is optional; every usage feature works signed out. Settings gains
  a PLAYER box that opens the sign-in, profile setup or account screen depending on the account state.
  Demo mode leaves the real account out of sight: the PLAYER box and the account screen show a sample
  adventurer instead, with its editing controls switched off.
- First sign-in leads to profile setup: a nickname (2–12 characters of Korean, English, digits,
  `_` and `-`, screened against the shared banned-word list on save, never while typing; the
  server's wider list decides), one of sixteen pixel-art avatars, and agreement to the terms and
  privacy policy. That agreement is terms version 2, which covers the monster hunt, so a new account
  never sees the monster consent; a note under it says what goes to the server and what is public.
  Nicknames may repeat: a random four-digit tag, drawn by the server, makes the pair unique, and it
  is always shown as `nickname #1234` with the tag dimmed. Tags with four identical digits are never
  assigned. The avatar set ships as the same JSON bytes as iOS and is verified by SHA-256 in the
  unit tests. The first avatar is picked at random, as on iOS.
- The account screen changes the avatar at any time and the nickname once every thirty days
  (checked first against the server's `Date` header; every change, even a case-only one, gets a new
  tag different from the last), links the other sign-in method, signs out, and deletes the account.
  Deletion re-authenticates first (for Apple it revokes the Apple token and stops if revocation
  fails), then the server erases the profile, the monster records, the adventurer rank and the sign-in
  record; an answer lost after the sign-in record is already gone still counts as done.
- Profiles are read over Firestore REST, and written and deleted through server callables
  (`setProfile`, `deleteAccount`), with the signed-in user's ID token, fetched right before each
  request and never stored by the app. A 401 (or 403 on a read) fetches a fresh token and retries
  once, which also picks up a custom claim set after sign-in; deletion always sends a token
  refreshed right after re-authenticating. Nickname errors from the server show as input errors;
  a failed creation re-reads the profile in case only the answer was lost. The offline profile
  cache holds only the uid, nickname, tag, avatar ID and accepted terms version; a cache from
  before the terms version reads as not yet consented until the server answers.
- Accounts carrying the operator custom claim are drawn with a dedicated avatar that never appears
  in the picker; the stored avatar stays an ordinary preset. The operator artwork ships as the same
  JSON bytes as iOS, verified by SHA-256 in the unit tests.
- An account deleted on the web or another device is noticed when the PLAYER box next appears (at
  most every 30 seconds): the app signs out and drops the cached profile. Offline, the profile on
  screen stays.
- Analytics adds `account_login` (method, `is_new`), `account_login_fail` (method, stage),
  `account_link`, `account_logout`, `account_delete` and `profile_update` (which field changed,
  never its value), plus one screen event per account screen. No uid, nickname or email is sent.

## Monster hunt and adventurer ranks

- Monsters appear on subscription gauges that have a future reset: a completion monster when a
  gauge reaches 100% (one per provider and reset, however many windows share that reset), and now
  and then a random monster on a gauge in use (at least 1% used): each connected AI account draws once
  every 20 to 40 minutes, picked at random, among its gauges without a living monster. Agents that look
  like the same AI account added more than once (the same service with the same label, reset time and
  rounded usage on every gauge, compared on the device only) draw only once. A gauge at 100% joins once
  its completion monster is defeated and the draws go on until the reset even when the usage ran out
  early. A gauge still showing a ghost from the last hour is picked only when no gauge is free, and the
  new monster then clears that ghost away: a bar shows one monster or ghost at a time. One seen for the
  first time only gets its first draw time. The schedule stays on the device per AI account whichever
  app account is signed in. Credit gauges carry monsters as well, whatever their balance (an account
  at 0 included), the same way on both platforms (D012); balances never carry one. A slime drawn for a session
  window (the 5-hour kind) is the blue slime, its own species with 2 HP and 15 points, whenever the
  catalog has it released for this app version; it is never drawn by weight on its own and follows the
  slime in the bestiary. The slime is always green and the blue slime always sky blue. Monsters hop across the bar
  and come back in from the left past the right edge: a completion monster sets
  out from the left edge, a random one from the spot it appeared at, at a pace that differs slightly by
  monster. The sword and the halo may rise above the bar but are cut at its ends with the body. Nothing
  else walks on a bar: the decorative slime of a 100% bar was removed (D023), so a 100% bar without
  a monster shows only its fill. Monsters live on the list cards only; the detail screen draws none
  and its gauge rows are not hit areas (D023). Tapping anywhere on
  the gauge row hits the monster, ahead of the card's detail tap; monsters with 2 HP or more show their
  HP as hearts after the first hit, and TalkBack offers an "attack" action. A defeat holds the sword
  briefly, plays the monster's own death animation, then the monster walks on in gray with a halo at
  half speed: a completion monster's ghost until the reset, a random one's from where it fell, coming
  back in from the left, for an hour after the kill. The "gauge monsters" setting switches both
  spawning and drawing off.
- Signed-in players who agree to the monster terms get server-judged spawns and defeats that count
  in the adventurer ranks. Everyone else hunts as a guest with deterministic device draws that
  stay unranked and are merged once, as history, after agreeing (up to 500 defeats, the most-hunted
  species first). Spawns are requested only from
  foreground refreshes. The server receives the provider, window name, whether it is a session window,
  reset bucket, period, an agent
  key (a hash of the app account and the device's random agent ID, different per account), platform
  and app version — never usage percentages or AI service account details. Session keys
  (300-second reset buckets, Copilot's UTC-midnight date, the language-free Codex label, the period
  table), the draw and the gray tone match iOS bit for bit and are pinned by the same test
  constants. The monster sprites ship as the same JSON bytes as iOS, verified by SHA-256.
- A sign in the main header, left of the announcements button, opens the adventurer ranks: a
  "this week" tab (starting over every Monday at 00:00 KST, the default) and an "all time" tab, each
  with the top 10 by score (ties go to whoever got there first) and the player's own rank in it;
  outside the top 10 the player's rank shows only in their own box. Each tab caches its list for five
  minutes, and the week tab reads again as soon as the week turns. Before agreeing the sign opens
  the consent screen instead and carries a dot. In demo mode the sign opens sample ranks, where the
  sample adventurer stands fourth this week and sixth all time, and its bestiary has caught the slime and
  the goblin only; all of it comes from constants, with no server call and nothing stored. Memory-only
  sample monsters appear on the sample 100% gauges and, as a random-spawn sample, a goblin on the sample
  Codex weekly gauge that sets out from 35% of the bar. They play the same defeat animation as real ones,
  their ghosts stay for the rest of the demo, and defeating them counts toward no record, score or guest
  history.
- The account screen carries a bestiary under the profile: every released species this app can draw, plus
  any species already defeated, in catalog order on a four-column grid as wide as the avatar grid, with the account's defeats per
  species (its own record plus the merged guest history, read from the player's document with a field mask
  each time the screen opens) and a found/total summary. A species never defeated is a dim silhouette with a
  question mark, its name hidden; a species not yet released stays out until defeated. Gray squares with a
  question mark hold the places of monsters still to come, so the grid shows at least eight cells; the
  summary counts real species only. Switching accounts hides the previous account's defeats at once,
  before the next read.
- A device session ledger remembers which account received each session on this device, so
  switching accounts does not collect the same usage twice.
- Analytics adds `monster_spawn` (monster ID, source) and `monster_kill` (monster ID, HP, score,
  source), plus `leaderboard` and `monster_consent` screen events; all are dropped in demo mode.

## Android identity

- Application ID/namespace: `com.ScienceFiction.TokenWatchAndroid`
- Minimum SDK: 28
- Target/compile SDK: 36
- Version: 2.0.0 (17)

## Platform-specific parity adaptations

- Android keeps the screen-awake flag through `ON_PAUSE` and clears it only at
  `ON_STOP`, matching the iOS rule that preserves the flag while inactive and
  clears it only after entering the background.
- Compose settings already use a vertical-only scroll container; the content is
  also width-constrained to prevent children from creating horizontal overflow.
- Android maps iOS local notification scheduling and BG app refresh to
  `AlarmManager` and a persisted, network-constrained `JobScheduler` job. The
  Android 13+ runtime notification permission is requested after the first
  account is added.
- Phones allow portrait and reverse portrait like the current iPhone target;
  Android tablets retain all orientations like the iPad target.
- The announcement feed is read from `feeds/android`, a separate materialized document, and the
  client accepts only `platform` values `android` and `all`. Both a 404 and a seeded empty feed
  mean "no announcements" and must stay silent.
- The feed is read over Firestore REST, not the Firebase SDK. Its credentials arrive through
  `buildConfigField`, injected from `local.properties`; leaving them unset disables announcements
  quietly in debug builds, and release builds refuse to build without them. Firebase Analytics is
  a separate concern configured by `google-services.json`.
- Tightening the feed key with an app (SHA-1) restriction would require `X-Android-Package` and
  `X-Android-Cert` headers on the feed request.
- `versionInRange` compares version segments numerically, padding missing segments with zero and
  degrading a non-numeric segment to zero. iOS uses a numeric string comparison, which differs
  only for inputs the dashboard rejects (it enforces `x.y.z` and blocks `all` + a version range).
- The in-app sign-in window is an Auth Tab (androidx.browser), the counterpart of
  `ASWebAuthenticationSession`: it closes itself on the `tokenwatch://login-complete` redirect.
  Browsers without Auth Tab show the same intent as a Custom Tab; that redirect then reaches
  `LoginCompleteActivity`, which only returns to the app (the code already travelled through the
  loopback listener, so the intent's own code is ignored). "Sign in with another account" is
  offered only when the browser supports ephemeral browsing, since elsewhere it would behave
  exactly like the normal sign-in.
- `SFSafariViewController` maps to Custom Tabs. Android cannot close a Custom Tab from the app, so
  when a polling login completes under an open approval tab the app brings itself to the front
  (best effort; newer Android versions may block it, and the user closes the tab).
- The paste fallback and the API key field use an explicit `[ paste ]` button instead of iOS
  `PasteButton`; the clipboard is read on that tap only, and Android shows its own clipboard notice.
- `credential` (D021) on Android: the vault deletes a stored credential only when it is damaged (it
  does not parse, its tag fails under the existing key, or it is not a credential). A missing
  Keystore key, a keystore error or an unknown format version keeps it, and reading never creates a
  key. A missing key does not come back, so that card asks the user to sign in again where that
  refills it (the email providers). For Copilot and the API key providers a sign-in adds a new card,
  so their card asks to remove it and add it again instead; so does a card of theirs with no stored
  credential left (once a sign-in has created a new key, the old payload fails its tag and is
  discarded). A token the server turns down keeps its usual text. The other reasons say to try
  again in a moment. A rotated refresh token the vault would not take is kept in
  memory and used while it is valid, and every later access tries to write it; a request that would
  need another refresh before then fails as `credential` instead of rotating it again. iOS reports
  `credential` when data protection keeps the Keychain from being read.
- App account sign-in: Apple runs Firebase's web OAuth flow in a browser tab instead of the native
  sheet. That flow cannot request an empty scope, so Apple's consent page asks for name and email
  where iOS requests neither. Google uses Credential Manager's "Sign in with Google" option; a
  build without a web client ID in `google-services.json` hides the Google button.
- The firebase-auth SDK keeps the app-account session in the app's private storage, which is
  excluded from cloud backup and device transfer. AI service tokens stay in the Keystore vault.
- The sign-in buttons are drawn by the app to match iOS: white, 50 dp tall, 12 dp corners, a black
  logo and an English "Sign in with …" / "Continue with …" label.
- The monster device session ledger lives in Block Store (device-only, cloud backup off, a compact
  form split into 4 KB entries) with a copy in the monster DataStore file for when Play services is
  missing; iOS keeps it in the Keychain. Block Store only survives a reinstall when the device
  backup is on, so it is weaker than the Keychain; clearing it also clears every AI service login,
  since app data is excluded from backup.
- The refresh hook hands each refreshed agent to the monster store without waiting for it, so a slow
  monster server never holds up the usage refresh; iOS awaits the hook.
- The leaderboard and the monster consent are full screens rather than sheets, like the other
  secondary screens on Android.
- The popup is suppressed on the add and settings routes, which are full screens here rather
  than sheets and would otherwise be covered mid-login, and while running under instrumentation,
  where a modal scrim would swallow taps in the UI tests.
