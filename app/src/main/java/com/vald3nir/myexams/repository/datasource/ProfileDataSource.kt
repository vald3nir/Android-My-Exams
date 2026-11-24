package com.vald3nir.myexams.repository.datasource

import com.vald3nir.myexams.domain.dto.ProfileDTO
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import javax.inject.Inject

internal class ProfileDataSource @Inject constructor(private val supabase: SupabaseClient) {

    suspend fun findByEmail(email: String): ProfileDTO? = runCatching {
        supabase.from(TABLE_NAME)
            .select {
                filter { eq(COLUMN_EMAIL, email) }
            }
            .decodeSingleOrNull<ProfileDTO>()
    }.getOrElse { null }

    suspend fun insert(profile: ProfileDTO): Result<Unit> = runCatching {
        supabase.from(TABLE_NAME).insert(profile)
    }

    suspend fun update(profile: ProfileDTO): Result<Unit> = runCatching {
        supabase.from(TABLE_NAME).update(profile) {
            filter { eq(COLUMN_ID, profile.id) }
        }
    }

    private companion object {
        const val TABLE_NAME = "profile"
        const val COLUMN_EMAIL = "email"
        const val COLUMN_ID = "id"
    }
}