package com.example.youtubeauto.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteDeliveryTest {
    @Test
    fun waitsForDisplayAndIgnoresCompletionFromASupersededRequest() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            PlaybackSyncManager.resetOnDisconnect()
            PlaybackSyncManager.requestRemotePage("https://youtu.be/first")
            assertEquals(RemoteDeliveryStatus.WAITING_FOR_DISPLAY, PlaybackSyncManager.remoteDelivery.value?.status)

            val dispatched = mutableListOf<RemotePageRequest>()
            PlaybackSyncManager.connectRemoteDisplay { dispatched.add(it) }
            assertEquals(RemoteDeliveryStatus.LOADING, PlaybackSyncManager.remoteDelivery.value?.status)
            PlaybackSyncManager.requestRemotePage("https://youtu.be/second")

            PlaybackSyncManager.completeRemotePage(dispatched.first(), RemoteDeliveryStatus.OPENED)
            assertEquals(RemoteDeliveryStatus.LOADING, PlaybackSyncManager.remoteDelivery.value?.status)
            PlaybackSyncManager.completeRemotePage(dispatched.last(), RemoteDeliveryStatus.OPENED)
            assertEquals(RemoteDeliveryStatus.OPENED, PlaybackSyncManager.remoteDelivery.value?.status)
        } finally {
            PlaybackSyncManager.resetOnDisconnect()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun marksAnUnconfirmedRequestAsTimedOut() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            PlaybackSyncManager.connectRemoteDisplay { }
            PlaybackSyncManager.requestRemotePage("https://youtu.be/first")
            advanceTimeBy(15_000)
            runCurrent()
            assertEquals(RemoteDeliveryStatus.TIMED_OUT, PlaybackSyncManager.remoteDelivery.value?.status)
        } finally {
            PlaybackSyncManager.resetOnDisconnect()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun marksWaitingRequestAsConnectionLostOnDisconnect() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            PlaybackSyncManager.resetOnDisconnect()
            PlaybackSyncManager.requestRemotePage("https://youtu.be/queued")
            assertEquals(RemoteDeliveryStatus.WAITING_FOR_DISPLAY, PlaybackSyncManager.remoteDelivery.value?.status)

            PlaybackSyncManager.resetOnDisconnect()
            assertEquals(RemoteDeliveryStatus.CONNECTION_LOST, PlaybackSyncManager.remoteDelivery.value?.status)
        } finally {
            PlaybackSyncManager.resetOnDisconnect()
            Dispatchers.resetMain()
        }
    }
}
