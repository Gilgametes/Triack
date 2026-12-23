package com.triack.app.data.auth

import android.net.Uri
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

@Singleton
class GoogleOAuthDeepLinkBus @Inject constructor() {

    private val _authRedirectUris = Channel<Uri>(capacity = Channel.BUFFERED)
    val authRedirectUris: Flow<Uri> = _authRedirectUris.receiveAsFlow()

    fun dispatchIfGoogleAuthUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        val isCustomTriackGoogle = scheme == "triack" &&
            uri.host.equals("auth", ignoreCase = true) &&
            uri.path?.startsWith("/google") == true
        val isReverseGoogleScheme = scheme.startsWith("com.googleusercontent.apps.")

        val hasAuthParams = !uri.getQueryParameter("code").isNullOrBlank() ||
            !uri.getQueryParameter("error").isNullOrBlank()

        val matches = (isCustomTriackGoogle || isReverseGoogleScheme) && hasAuthParams
        if (matches) {
            _authRedirectUris.trySend(uri)
        }
        return matches
    }
}
