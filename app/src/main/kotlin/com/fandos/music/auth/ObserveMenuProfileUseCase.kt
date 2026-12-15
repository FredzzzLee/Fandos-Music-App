/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.auth

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

@Immutable
data class MenuProfile(
    val name: String,
    val email: String,
    val avatarUrl: String? = null,
)

class ObserveMenuProfileUseCase
    @Inject
    constructor(
        private val fandoFirebaseRepository: FandoFirebaseRepository,
        private val youTubeRepository: YouTubeLoginRepository,
    ) {
        operator fun invoke(): Flow<MenuProfile?> =
            combine(
                fandoFirebaseRepository.observeSession(),
                youTubeRepository.observeAccountIdentity(),
            ) { firebaseSession, ytIdentity ->
                when {
                    firebaseSession != null -> {
                        MenuProfile(
                            name = firebaseSession.nickname.trim(),
                            email = firebaseSession.email.trim(),
                            avatarUrl = firebaseSession.avatarUrl.takeIf { it.isNotBlank() },
                        )
                    }

                    ytIdentity.isLoggedIn -> {
                        MenuProfile(
                            name = ytIdentity.name.trim(),
                            email = ytIdentity.email.trim(),
                            avatarUrl = null,
                        )
                    }

                    else -> null
                }
            }
    }
