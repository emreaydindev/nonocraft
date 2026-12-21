package com.neilb.nonocraft.presentation.settings

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.PushStateStore
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.domain.platform.PushMessaging
import com.neilb.nonocraft.domain.repository.NotificationRepository
import com.neilb.nonocraft.domain.use_case.notification.SyncPushToken
import com.neilb.nonocraft.domain.use_case.notification.UnregisterPushToken
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakePush(var token: String? = "token-1", var allowed: Boolean = true) : PushMessaging {
    override val platform = "android"
    override suspend fun token() = token
    override fun notificationsAllowed() = allowed
}

private class RecordingNotifications : NotificationRepository {
    val registered = mutableListOf<String>()
    val unregistered = mutableListOf<String>()
    var fail = false
    override suspend fun getPreferences(): Resource<NotificationPreferences> = Resource.Success(NotificationPreferences())
    override suspend fun updatePreferences(preferences: NotificationPreferences) = Resource.Success(preferences)
    override suspend fun registerPushToken(token: String, platform: String, tzOffsetMinutes: Int): Resource<Unit> {
        if (fail) return Resource.Error(com.neilb.nonocraft.common.ErrorCode.UNKNOWN)
        registered += token
        return Resource.Success(Unit)
    }
    override suspend fun unregisterPushToken(token: String): Resource<Unit> {
        unregistered += token
        return Resource.Success(Unit)
    }
}

class PushTokenTest {
    private val time = TimeProvider { 1_700_000_000_000 }

    @Test
    fun registersOncePerTokenAndAccount() = runTest {
        val push = FakePush(); val api = RecordingNotifications(); val store = PushStateStore(MapSettings())
        val sync = SyncPushToken(push, api, store, time)
        assertTrue(sync("u1"))
        assertTrue(sync("u1"))
        assertEquals(listOf("token-1"), api.registered)
        push.token = "token-2"
        sync("u1")
        sync("u2")
        assertEquals(listOf("token-1", "token-2", "token-2"), api.registered)
    }

    @Test
    fun aChangedUtcOffsetRegistersAgain() = runTest {
        val push = FakePush(); val api = RecordingNotifications(); val store = PushStateStore(MapSettings())
        val sync = SyncPushToken(push, api, store, time)
        sync("u1")
        val offset = store.registeredOffset!!
        // A DST switch or a flight: the offset saved last time no longer matches the device's.
        store.saveRegistration("token-1", "u1", offset + 60)
        assertTrue(sync("u1"))
        assertEquals(listOf("token-1", "token-1"), api.registered)
        assertEquals(offset, store.registeredOffset)
        sync("u1")
        assertEquals(2, api.registered.size)
    }

    @Test
    fun nothingWithoutPermissionAccountOrServer() = runTest {
        val push = FakePush(allowed = false); val api = RecordingNotifications(); val store = PushStateStore(MapSettings())
        val sync = SyncPushToken(push, api, store, time)
        assertFalse(sync("u1"))
        push.allowed = true
        assertFalse(sync(null))
        api.fail = true
        assertFalse(sync("u1"))
        assertNull(store.registeredToken)
        assertEquals(emptyList(), api.registered)
    }

    @Test
    fun logoutUnregistersTheSavedToken() = runTest {
        val api = RecordingNotifications(); val store = PushStateStore(MapSettings())
        SyncPushToken(FakePush(), api, store, time)("u1")
        UnregisterPushToken(api, store)()
        assertEquals(listOf("token-1"), api.unregistered)
        assertNull(store.registeredToken)
        UnregisterPushToken(api, store)()
        assertEquals(1, api.unregistered.size)
    }

    @Test
    fun promptIsDueOnceAfterTheFirstDaily() {
        val settings = MapSettings()
        val store = PushStateStore(settings)
        assertFalse(store.promptDue.value)
        store.markPromptDue()
        assertTrue(store.promptDue.value)
        store.completePrompt()
        store.markPromptDue()
        assertFalse(store.promptDue.value)
        assertFalse(PushStateStore(settings).promptDue.value)
    }
}
