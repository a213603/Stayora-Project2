
package com.example.lab2

import kotlinx.coroutines.flow.Flow

class StayRepository(
    private val stayDao: StayDao
) {
    val allSavedStays: Flow<List<StayEntity>> =
        stayDao.getAllSavedStays()
    suspend fun insertStay(stay: StayEntity) {
        stayDao.insertStay(stay)
    }
    suspend fun deleteStay(stay: StayEntity) {
        stayDao.deleteStay(stay)
    }
    suspend fun deleteAllSavedStays() {
        stayDao.deleteAllSavedStays()
    }
    suspend fun deleteStayByTitle(title: String) {
        stayDao.deleteStayByTitle(title)
    }
}
