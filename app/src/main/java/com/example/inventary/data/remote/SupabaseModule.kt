package com.example.inventary.data.remote

import com.example.inventary.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage

object SupabaseModule {
    val client: SupabaseClient by lazy {
        val sanitizedUrl = BuildConfig.SUPABASE_URL.trim()
            .removeSuffix("/rest/v1/")
            .removeSuffix("/rest/v1")
            .removeSuffix("/")

        createSupabaseClient(
            supabaseUrl = sanitizedUrl,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY.trim()
        ) {
            install(Auth) {
                alwaysAutoRefresh = true
                autoLoadFromStorage = true
            }
            install(Postgrest)
            install(Realtime)
            install(Storage)
        }
    }
}

