package com.neilb.nonocraft.presentation.settings

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.domain.repository.NotificationRepository
import com.neilb.nonocraft.domain.use_case.notification.GetNotificationPreferences
import com.neilb.nonocraft.domain.use_case.notification.UpdateNotificationPreferences
import com.neilb.nonocraft.presentation.screens.settings.subscreens.notifications.NotificationSettingsViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeNotifications : NotificationRepository {
    var stored = NotificationPreferences()
    var failNextUpdate = false
    val sent = mutableListOf<NotificationPreferences>()

    override suspend fun getPreferences(): Resource<NotificationPreferences> = Resource.Success(stored)

    override suspend fun registerPushToken(token: String, platform: String, tzOffsetMinutes: Int): Resource<Unit> = Resource.Success(Unit)

    override suspend fun unregisterPushToken(token: String): Resource<Unit> = Resource.Success(Unit)

    override suspend fun updatePreferences(preferences: NotificationPreferences): Resource<NotificationPreferences> {
        sent += preferences
        if (failNextUpdate) { failNextUpdate = false; return Resource.Error(ErrorCode.NETWORK) }
        stored = preferences
        return Resource.Success(stored)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationSettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = FakeNotifications()

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private fun vm(loggedIn: Boolean = true) = NotificationSettingsViewModel(
        TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" },
        GetNotificationPreferences(repo),
        UpdateNotificationPreferences(repo),
    )

    @Test
    fun loadsTheServerSwitches() = runTest(dispatcher) {
        repo.stored = NotificationPreferences(dailyReminder = false, announcements = true)
        val vm = vm()
        advanceUntilIdle()
        assertEquals(NotificationPreferences(dailyReminder = false, announcements = true), vm.state.value.preferences)
        assertTrue(vm.state.value.canEdit)
    }

    @Test
    fun aToggleIsSavedOnTheServer() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.setLikesAndComments(false)
        assertEquals(false, vm.state.value.preferences?.likesAndComments)
        advanceUntilIdle()
        assertEquals(false, repo.stored.likesAndComments)
        assertNull(vm.state.value.error)
    }

    @Test
    fun aFailedSaveRollsTheSwitchBack() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        repo.failNextUpdate = true
        vm.setAnnouncements(true)
        advanceUntilIdle()
        assertEquals(false, vm.state.value.preferences?.announcements)
        assertEquals(ErrorCode.NETWORK, vm.state.value.error)
    }

    @Test
    fun guestsAreAskedToSignInAndNothingIsSent() = runTest(dispatcher) {
        val vm = vm(loggedIn = false)
        advanceUntilIdle()
        assertTrue(vm.state.value.needsSignIn)
        vm.setDailyReminder(false)
        advanceUntilIdle()
        assertTrue(repo.sent.isEmpty())
    }
}
