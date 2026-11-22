package com.ScienceFiction.TokenWatchAndroid.network.core

import java.time.Instant

sealed class UsageException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /**
     * The provider refused the credential. [statusCode] is the HTTP status when one was received
     * (an API key provider may refuse with 403 as well as 401); it only refines the wording.
     */
    class Unauthorized(val statusCode: Int? = null) : UsageException("Authentication expired")
    class RateLimited(val retryAfter: Instant?) : UsageException("Rate limited")
    class Http(val statusCode: Int, val responseBody: String) :
        UsageException("Usage request failed with HTTP $statusCode")
    class Decode(detail: String, cause: Throwable? = null) : UsageException(detail, cause)
    class NoWindows : UsageException("No usage windows")
}
