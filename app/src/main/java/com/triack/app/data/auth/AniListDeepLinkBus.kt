package com.triack.app.data.auth

import android.net.Uri
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

@Singleton
class AniListDeepLinkBus @Inject constructor() {

    private val _authRedirectUris = Channel<Uri>(capacity = Channel.BUFFERED)
    val authRedirectUris: Flow<Uri> = _authRedirectUris.receiveAsFlow()

    fun dispatchIfAniListAuthUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val matches = uri.scheme.equals(CALLBACK_SCHEME, ignoreCase = true) &&
            uri.host.equals(CALLBACK_HOST, ignoreCase = true) &&
            uri.path?.startsWith(CALLBACK_PATH) == true
        if (matches) {
            _authRedirectUris.trySend(uri)
        }
        return matches
    }

    companion object {
        const val CALLBACK_SCHEME = "triack"
        const val CALLBACK_HOST = "auth"
        const val CALLBACK_PATH = "/anilist"
        const val REDIRECT_URI = "$CALLBACK_SCHEME://$CALLBACK_HOST$CALLBACK_PATH"
    }
}
