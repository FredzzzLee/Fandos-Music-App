/*
 * Fando's Music - Firebase Auth & Firestore Configuration
 * Connects natively to the Fando's Music web Firebase project (fandomusic)
 * via Identity Toolkit, SecureToken, and Firestore REST APIs.
 */

package com.fandos.music.auth

import com.fandos.music.BuildConfig
import com.fandos.music.constants.FandoFirebaseAvatarUrlPrefKey
import com.fandos.music.constants.FandoFirebaseEmailPrefKey
import com.fandos.music.constants.FandoFirebaseIdTokenPrefKey
import com.fandos.music.constants.FandoFirebaseLastSyncPrefKey
import com.fandos.music.constants.FandoFirebaseNicknamePrefKey
import com.fandos.music.constants.FandoFirebaseRefreshTokenPrefKey
import com.fandos.music.constants.FandoFirebaseStatsJsonPrefKey
import com.fandos.music.constants.FandoFirebaseSyncedPlaylistIdsPrefKey
import com.fandos.music.constants.FandoFirebaseTokenExpiryPrefKey
import com.fandos.music.constants.FandoFirebaseUidPrefKey

object FandoFirebaseConfig {
    val API_KEY: String
        get() = BuildConfig.FIREBASE_API_KEY
    const val PROJECT_ID = "fandomusic"
    const val AUTH_DOMAIN = "fandomusic.firebaseapp.com"
    const val WEB_BASE_URL = "https://fandomusic.web.app"
    const val WEB_MOBILE_AUTH_URL = "$WEB_BASE_URL/mobile-auth"
    const val MOBILE_AUTH_CALLBACK_SCHEME = "fandosmusic"
    const val MOBILE_AUTH_CALLBACK_HOST = "auth-callback"

    const val IDENTITY_TOOLKIT_BASE = "https://identitytoolkit.googleapis.com/v1"
    const val SECURE_TOKEN_URL = "https://securetoken.googleapis.com/v1/token"
    const val FIRESTORE_DOCUMENTS_BASE =
        "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"
}

val FandoFirebaseUidKey = FandoFirebaseUidPrefKey
val FandoFirebaseEmailKey = FandoFirebaseEmailPrefKey
val FandoFirebaseNicknameKey = FandoFirebaseNicknamePrefKey
val FandoFirebaseAvatarUrlKey = FandoFirebaseAvatarUrlPrefKey
val FandoFirebaseIdTokenKey = FandoFirebaseIdTokenPrefKey
val FandoFirebaseRefreshTokenKey = FandoFirebaseRefreshTokenPrefKey
val FandoFirebaseTokenExpiryKey = FandoFirebaseTokenExpiryPrefKey
val FandoFirebaseLastSyncKey = FandoFirebaseLastSyncPrefKey
val FandoFirebaseStatsJsonKey = FandoFirebaseStatsJsonPrefKey
val FandoFirebaseSyncedPlaylistIdsKey = FandoFirebaseSyncedPlaylistIdsPrefKey
