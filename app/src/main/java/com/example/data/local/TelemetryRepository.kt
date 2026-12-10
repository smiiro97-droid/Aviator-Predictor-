package com.example.data.local

import kotlinx.coroutines.flow.Flow

class TelemetryRepository(private val dao: RoundRecordDao) {
    val allRounds: Flow<List<RoundRecordEntity>> = dao.getAllRoundsFlow()

    suspend fun addRound(record: RoundRecordEntity) {
        dao.insertRound(record)
    }

    suspend fun addRounds(records: List<RoundRecordEntity>) {
        dao.insertRounds(records)
    }

    suspend fun deleteRound(id: Long) {
        dao.deleteRoundById(id)
    }

    suspend fun clearAll() {
        dao.clearAllRounds()
    }
}
