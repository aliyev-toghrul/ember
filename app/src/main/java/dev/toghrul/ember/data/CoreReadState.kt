package dev.toghrul.ember.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*

enum class CoreReadPhase { LOADING, EMPTY, READY, ERROR }
data class CorePanelState<T>(val phase: CoreReadPhase = CoreReadPhase.LOADING, val payload: T? = null, val refreshing: Boolean = false)

/** One stateIn upstream owns this stream. Its accepted state survives WhileSubscribed restarts. */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> coreReadStates(retry: StateFlow<Int>, source: () -> Flow<T>, empty: (T) -> Boolean): Flow<CorePanelState<T>> {
    var last = CorePanelState<T>()
    return flow {
        emitAll(retry.flatMapLatest {
            flow {
                emit(last.copy(refreshing = true))
                source().collect { value ->
                    last = CorePanelState(if (empty(value)) CoreReadPhase.EMPTY else CoreReadPhase.READY, value)
                    emit(last)
                }
            }.catch { error ->
                if (error is CancellationException) throw error
                last = CorePanelState(CoreReadPhase.ERROR, last.payload)
                emit(last)
            }
        })
    }
}
