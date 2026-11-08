package dev.toghrul.ember.data

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class SessionFailureTest {
    @Test fun everyRepeatedSaveFailureCompletesItsRequestEvenWithSameMessage() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val app=ApplicationProvider.getApplicationContext<Application>()
        EmberStore.get(app).dao.tasks()
        val model=EmberViewModel(app)
        try {
            repeat(2) {
                val result=CompletableDeferred<CommandResult>()
                model.session(SessionCommand.SaveNote("missing","x".repeat(121),"")){result.complete(it)}
                val response=withTimeout(10000){result.await()}
                assertNotEquals(CommandResult.Applied,response)
            }
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
