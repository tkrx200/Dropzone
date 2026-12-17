package com.example.data

import com.example.database.TransferHistoryDao
import com.example.database.TransferHistoryEntity
import com.example.domain.TransferHistoryItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TransferHistoryRepository(private val dao: TransferHistoryDao) {
  val allHistory: Flow<List<TransferHistoryItem>> =
    dao.observeAll().map { entities -> entities.map { it.toDomain() } }

  fun recentHistory(limit: Int = 5): Flow<List<TransferHistoryItem>> =
    dao.observeRecent(limit).map { entities -> entities.map { it.toDomain() } }

  suspend fun recordTransfer(item: TransferHistoryItem) {
    dao.insert(TransferHistoryEntity.fromDomain(item))
  }

  suspend fun deleteEntry(id: Long) {
    dao.deleteById(id)
  }

  suspend fun clearHistory() {
    dao.clearAll()
  }
}
