package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AndroidUsageReaderTest {
    private class Platform : UsagePlatform {
        var allowed=true;var unlocked=true;var result:List<UsageEvent>?=emptyList();var failure:Exception?=null
        override fun hasAccess()=allowed
        override fun isUserUnlocked()=unlocked
        override fun events(beginMs:Long,endMs:Long):List<UsageEvent>? { failure?.let{throw it};return result }
        override fun label(packageName:String):String?=null
    }
    private val query=UsageReadRequest(UsageRange(1000,5000),"phone",1000,"epoch",1)
    @Test fun deniedAccessAndLockedUserAreNotEmptyUsage()=runTest {
        val p=Platform();val reader=AndroidUsageReader(p){5000}
        p.allowed=false;assertEquals(UsageReadResult.AccessRequired,reader.read(query))
        p.allowed=true;p.unlocked=false;assertEquals(UsageReadResult.UserStorageLocked,reader.read(query))
    }
    @Test fun nullQueryWhileUnlockedIsUnavailableAndSecurityFailureRevokesRead()=runTest {
        val p=Platform();val reader=AndroidUsageReader(p){5000};p.result=null
        assertEquals(UsageReadResult.Unavailable,reader.read(query))
        p.failure=SecurityException("denied")
        assertEquals(UsageReadResult.AccessRequired,reader.read(query))
    }
    @Test fun platformExceptionBecomesFailureInsteadOfZeroOrRawUiTrace()=runTest {
        val p=Platform();p.failure=IllegalStateException("private package details")
        assertEquals(UsageReadResult.Failed(UsageProblemCode.QUERY_FAILED),AndroidUsageReader(p){5000}.read(query))
    }
    @Test fun genuineEmptyPlatformEventsStayEventsForReplayToAssess()=runTest {
        assertEquals(UsageReadResult.Events(emptyList(),5000),AndroidUsageReader(Platform()){5000}.read(query))
    }
}
