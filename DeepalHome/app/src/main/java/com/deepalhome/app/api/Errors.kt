package com.deepalhome.app.api

/** Base error for anything that goes wrong talking to the Changan cloud. */
open class DeepalException(
    message: String,
    val code: String? = null,
    val httpStatus: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

/** The session is missing, expired or was ended elsewhere: refresh or log in again. */
open class DeepalAuthException(message: String, code: String? = null) : DeepalException(message, code)

/** The cloud asked us to slow down, or the PIN attempts are used up. */
class DeepalRateLimitException(message: String, code: String? = null) : DeepalException(message, code)

/** The remote-control PIN or command-signing key was rejected. */
class DeepalCommandAuthException(message: String, code: String? = null) : DeepalException(message, code)

/** A command cannot be sent yet (no signing key, or a PIN is needed). */
class DeepalCommandNotReadyException(message: String) : DeepalException(message)

/** No network, timeout or similar. */
class DeepalConnectionException(message: String, cause: Throwable? = null) :
    DeepalException(message, cause = cause)
