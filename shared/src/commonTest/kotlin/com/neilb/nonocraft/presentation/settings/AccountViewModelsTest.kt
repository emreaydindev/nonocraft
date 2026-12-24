package com.neilb.nonocraft.presentation.settings

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.data.RecordingAnalytics
import com.neilb.nonocraft.domain.use_case.analytics.AnalyticsChoice
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.PreferencesStore
import com.neilb.nonocraft.data.local.PushStateStore
import com.neilb.nonocraft.domain.model.AppPreferences
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.domain.platform.RewardedAdOutcome
import com.neilb.nonocraft.domain.repository.AdsRepository
import com.neilb.nonocraft.domain.repository.NotificationRepository
import com.neilb.nonocraft.domain.repository.UserRepository
import com.neilb.nonocraft.domain.use_case.monetization.StartAds
import com.neilb.nonocraft.domain.use_case.notification.UnregisterPushToken
import com.neilb.nonocraft.domain.use_case.settings.ObserveAppearance
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import com.neilb.nonocraft.domain.use_case.settings.SelectAppearance
import com.neilb.nonocraft.domain.use_case.settings.UpdatePreferences
import com.neilb.nonocraft.domain.use_case.user.ChangePassword
import com.neilb.nonocraft.domain.use_case.user.DeleteAccount
import com.neilb.nonocraft.domain.use_case.user.ExportMyData
import com.neilb.nonocraft.domain.use_case.user.UpdateProfile
import com.neilb.nonocraft.presentation.library.FakeAvatarUsers
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.presentation.library.awaitUntil
import com.neilb.nonocraft.presentation.library.testSession
import com.neilb.nonocraft.presentation.screens.settings.SettingsUiEvent
import com.neilb.nonocraft.presentation.screens.settings.SettingsViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.ChangePasswordUiEvent
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.ChangePasswordViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.EditProfileUiEvent
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.EditProfileViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class AccountUsers(var error: ErrorCode? = null) : UserRepository by FakeAvatarUsers {
    private fun <T> answer(value: T): Resource<T> = error?.let { Resource.Error(it) } ?: Resource.Success(value)
    override suspend fun updateProfile(username: String?, bio: String?) = answer(Unit)
    override suspend fun changePassword(currentPassword: String, newPassword: String) = answer(Unit)
    override suspend fun deleteAccount() = answer(Unit)
    override suspend fun exportData() = answer("{\"exportedAt\":1}")
}

private object SilentAds : AdsRepository {
    override fun start() = Unit
    override val rewardedAvailable = false
    override val isPrivacyOptionsRequired = false
    override suspend fun showPrivacyOptions() = Unit
    override suspend fun showRewarded(userId: String, customData: String): RewardedAdOutcome = error("unused")
    override suspend fun afterWinDismissed(isDaily: Boolean) = 0
}

private object SilentNotifications : NotificationRepository {
    override suspend fun getPreferences(): Resource<NotificationPreferences> = Resource.Success(NotificationPreferences())
    override suspend fun updatePreferences(preferences: NotificationPreferences) = Resource.Success(preferences)
    override suspend fun registerPushToken(token: String, platform: String, tzOffsetMinutes: Int): Resource<Unit> = Resource.Success(Unit)
    override suspend fun unregisterPushToken(token: String): Resource<Unit> = Resource.Success(Unit)
}

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private fun <T> TestScope.record(flow: Flow<T>): List<T> = mutableListOf<T>().also { seen -> backgroundScope.launch { flow.collect { seen += it } }; testScheduler.runCurrent() }

    @Test
    fun changePasswordReportsWrongThenSaved() = runTest(dispatcher) {
        val users = AccountUsers(ErrorCode.WRONG_PASSWORD)
        val vm = ChangePasswordViewModel(ChangePassword(users))
        val events = record(vm.uiEvent)
        vm.changePassword("bad", "new"); testScheduler.runCurrent()
        users.error = null
        vm.changePassword("old", "new"); testScheduler.runCurrent()
        assertEquals(
            listOf(ChangePasswordUiEvent.Loading, ChangePasswordUiEvent.Error(ErrorCode.WRONG_PASSWORD), ChangePasswordUiEvent.Loading, ChangePasswordUiEvent.Success),
            events,
        )
    }

    @Test
    fun editProfileReportsTakenThenSaved() = runTest(dispatcher) {
        val users = AccountUsers(ErrorCode.USERNAME_TAKEN)
        val vm = EditProfileViewModel(testSession(loggedIn = true), UpdateProfile(users))
        val events = record(vm.uiEvent)
        assertEquals("me", vm.currentUser.value?.username)
        vm.updateProfile("taken", ""); testScheduler.runCurrent()
        users.error = null
        vm.updateProfile("free", "bio"); awaitUntil { events.size == 4 }
        assertEquals(EditProfileUiEvent.Error(ErrorCode.USERNAME_TAKEN), events[1])
        assertEquals(EditProfileUiEvent.Success, events.last())
    }

    @Test
    fun settingsSaveSwitchesExportAndDeleteAccount() = runTest(dispatcher) {
        val users = AccountUsers()
        val session = testSession(loggedIn = true)
        val store = PreferencesStore(MapSettings())
        val pro = FixedProMonetization()
        val vm = SettingsViewModel(
            session, DeleteAccount(users), StartAds(SilentAds), ObservePreferences(store), UpdatePreferences(store),
            ObserveAppearance(store, pro), SelectAppearance(store, pro),
            UnregisterPushToken(SilentNotifications, PushStateStore(MapSettings())), ExportMyData(users), AnalyticsChoice(RecordingAnalytics()),
        )
        val events = record(vm.uiEvent)
        assertFalse(vm.isGuest.value, "a registered player manages an account")
        val before: AppPreferences = vm.preferences.value
        vm.setWrongMoveWarning(!before.wrongMoveWarning)
        assertEquals(!before.wrongMoveWarning, vm.preferences.value.wrongMoveWarning)

        vm.setSharesUsageData(false)
        assertFalse(vm.sharesUsageData.value)

        vm.exportData(); testScheduler.runCurrent()
        assertEquals(SettingsUiEvent.ShareExport("nonocraft-data.json", "{\"exportedAt\":1}"), events.last())
        users.error = ErrorCode.NETWORK
        vm.exportData(); testScheduler.runCurrent()
        assertEquals(SettingsUiEvent.ExportFailed(ErrorCode.NETWORK), events.last())
        assertFalse(vm.isExporting.value)

        vm.deleteAccount(); testScheduler.runCurrent()
        assertEquals(SettingsUiEvent.ShowError(ErrorCode.NETWORK), events.last())
        assertNotNull(session.userProfile.value, "a failed deletion keeps the player signed in")
        users.error = null
        vm.deleteAccount(); testScheduler.runCurrent()
        assertEquals(SettingsUiEvent.NavigateToAuth, events.last())
        assertNull(session.userProfile.value)
        assertTrue(vm.isGuest.value)
    }
}
