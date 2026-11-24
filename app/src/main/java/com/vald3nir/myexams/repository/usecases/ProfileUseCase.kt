package com.vald3nir.myexams.repository.usecases

import com.vald3nir.myexams.domain.dto.ProfileDTO
import com.vald3nir.myexams.repository.datasource.ProfileDataSource
import com.vald3nir.toolkit.auth.domain.AuthenticatedUserDTO
import com.vald3nir.toolkit.auth.repository.FirebaseAuthenticator
import com.vald3nir.toolkit.core.services.analytics.AnalyticsHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ProfileUseCase @Inject constructor(
    private val analytics: AnalyticsHelper,
    private val dataSource: ProfileDataSource
) {
    private val profileState = MutableStateFlow<ProfileDTO?>(null)

    private suspend fun refresh(): ProfileDTO? {
        val email = FirebaseAuthenticator.getFirebaseUser()?.email.orEmpty()
        val profile = dataSource.findByEmail(email)
        analytics.onLog("loadProfile email = $email, profile = $profile")
        profileState.value = profile
        return profile
    }

    fun loadProfileFlow(): Flow<ProfileDTO?> = profileState.asStateFlow().onStart {
        refresh()
    }

    suspend fun createProfile(authenticatedUser: AuthenticatedUserDTO?): Result<Unit> {
        val email = authenticatedUser?.email.orEmpty()
        analytics.onLog("createProfile email=$email, authenticatedUser=$authenticatedUser")

        val existing = dataSource.findByEmail(email)
        if (existing != null) {
            analytics.onLog("profile created!!!")
            profileState.value = existing
            return Result.success(Unit)
        }

        val profile = ProfileDTO(
            name = authenticatedUser?.name,
            email = authenticatedUser?.email,
            photoUrl = authenticatedUser?.photoUrl,
        )

        analytics.onLog("insertProfile $profile")
        return dataSource.insert(profile).onSuccess {
            profileState.value = profile
        }
    }

    suspend fun updateProfile(profile: ProfileDTO): Result<Unit> {
        analytics.onLog("updateProfile $profile")
        return dataSource.update(profile).onSuccess {
            profileState.value = profile
        }
    }

    suspend fun completeProfile(birthday: String?, gender: String?): Result<Unit> {
        val email = FirebaseAuthenticator.getFirebaseUser()?.email.orEmpty()
        val profile = (dataSource.findByEmail(email) ?: ProfileDTO()).copy(birthday = birthday, gender = gender)
        analytics.onLog("completeProfile email=$email, birthday=$birthday, gender=$gender profile=$profile")
        return updateProfile(profile)
    }
}