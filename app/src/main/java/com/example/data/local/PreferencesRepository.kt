package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.RiskProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aviatorDataStore: DataStore<Preferences> by preferencesDataStore(name = "aviator_prefs")

data class StrategyPreferences(
    val riskProfile: RiskProfile = RiskProfile.BALANCED,
    val virtualBankrollUgx: Double = 50_000.0,
    val baseStakeUgx: Double = 2_000.0,
    val customCashoutTarget: Double = 2.00
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val RISK_PROFILE = stringPreferencesKey("risk_profile")
        val VIRTUAL_BANKROLL_UGX = doublePreferencesKey("virtual_bankroll_ugx")
        val BASE_STAKE_UGX = doublePreferencesKey("base_stake_ugx")
        val CUSTOM_CASHOUT_TARGET = doublePreferencesKey("custom_cashout_target")
    }

    val preferencesFlow: Flow<StrategyPreferences> = context.aviatorDataStore.data.map { prefs ->
        StrategyPreferences(
            riskProfile = RiskProfile.fromName(prefs[Keys.RISK_PROFILE]),
            virtualBankrollUgx = prefs[Keys.VIRTUAL_BANKROLL_UGX] ?: 50_000.0,
            baseStakeUgx = prefs[Keys.BASE_STAKE_UGX] ?: 2_000.0,
            customCashoutTarget = prefs[Keys.CUSTOM_CASHOUT_TARGET] ?: 2.00
        )
    }

    suspend fun setRiskProfile(profile: RiskProfile) {
        context.aviatorDataStore.edit { it[Keys.RISK_PROFILE] = profile.name }
    }

    suspend fun updateStrategyNumbers(
        bankrollUgx: Double,
        stakeUgx: Double,
        target: Double
    ) {
        context.aviatorDataStore.edit { prefs ->
            prefs[Keys.VIRTUAL_BANKROLL_UGX] = bankrollUgx.coerceIn(5_000.0, 5_000_000.0)
            prefs[Keys.BASE_STAKE_UGX] = stakeUgx.coerceIn(200.0, 500_000.0)
            prefs[Keys.CUSTOM_CASHOUT_TARGET] = target.coerceIn(1.10, 50.0)
        }
    }
}
