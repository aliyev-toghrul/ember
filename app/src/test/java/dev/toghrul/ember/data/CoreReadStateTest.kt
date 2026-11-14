package dev.toghrul.ember.data

import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CoreReadStateTest {
    @Test fun readFailureRetainsAcceptedDataAndExplicitRetryCanRecover()=runTest {
        val retry=MutableStateFlow(0);val input=MutableSharedFlow<Int>();val states=mutableListOf<CorePanelState<Int>>()
        val job=backgroundScope.launch { coreReadStates(retry,{input.map { check(it>=0);it }},{it==0}).collect{states+=it} }
        runCurrent();input.emit(7);runCurrent()
        assertEquals(CoreReadPhase.READY,states.last().phase);assertEquals(7,states.last().payload)
        input.emit(-1);runCurrent()
        assertEquals(CoreReadPhase.ERROR,states.last().phase);assertEquals(7,states.last().payload)
        retry.value++;runCurrent();assertEquals(CoreReadPhase.ERROR,states.last().phase);input.emit(9);runCurrent()
        assertEquals(CoreReadPhase.READY,states.last().phase);assertEquals(9,states.last().payload)
        job.cancel()
    }
    @Test fun firstReadFailureIsNotAnEmptyCore()=runTest {
        val states=mutableListOf<CorePanelState<Int>>()
        backgroundScope.launch {coreReadStates(MutableStateFlow(0),{flow<Int>{error("read failed")}},{it==0}).collect{states+=it}}
        runCurrent();assertEquals(CoreReadPhase.ERROR,states.last().phase);assertNull(states.last().payload)
    }
    @Test fun acceptedStateAndErrorSurviveCollectorRestart()=runTest {
        for(value in listOf(0,7)) {
            val input=MutableSharedFlow<Int>(); val retry=MutableStateFlow(0)
            val stream=coreReadStates(retry,{input.map { check(it>=0);it }},{it==0})
            val states=mutableListOf<CorePanelState<Int>>()
            var job=backgroundScope.launch {stream.collect {states+=it}}
            runCurrent();input.emit(value);runCurrent();job.cancel();runCurrent()
            job=backgroundScope.launch {stream.collect {states+=it}};runCurrent()
            assertEquals(if(value==0) CoreReadPhase.EMPTY else CoreReadPhase.READY,states.last().phase)
            assertEquals(value,states.last().payload)
            input.emit(-1);runCurrent();job.cancel();runCurrent()
            job=backgroundScope.launch {stream.collect {states+=it}};runCurrent()
            assertEquals(CoreReadPhase.ERROR,states.last().phase);assertEquals(value,states.last().payload)
            job.cancel();runCurrent()
        }
    }

}
