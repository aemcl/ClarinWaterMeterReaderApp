package com.example.watermeterreader

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReadingEventService @Inject constructor() {
    private val _readingSavedEvents = MutableSharedFlow<String>(replay = 0)
    val readingSavedEvents: SharedFlow<String> = _readingSavedEvents.asSharedFlow()

    suspend fun emitReadingSaved(consumerAccountNumber: String) {
        _readingSavedEvents.emit(consumerAccountNumber)
    }
}