package com.brootp.app.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.brootp.app.BroOtpApplication
import com.brootp.app.data.local.ConnectedDeviceEntity
import com.brootp.app.data.local.ForwardedMessageEntity
import com.brootp.app.data.preferences.FilterMode
import com.brootp.app.data.preferences.RelaySettings
import com.brootp.app.network.GatewayStatus
import com.brootp.app.network.GatewayTestResult
import com.brootp.app.security.AuthStepResult
import com.brootp.app.security.GeneratedAdminCredentials
import com.brootp.app.service.SmsRelayService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val title: String) {
    RELAY("Relay"),
    INBOX("Inbox"),
    RULES("Rules")
}

enum class AdminSessionStage {
    LOCKED,
    SETUP,
    STEP_1_CREDENTIALS,
    STEP_2_SECURITY_QA,
    UNLOCKED
}

enum class DeviceFilter(val label: String) {
    ALL("Total"),
    ONLINE("Online"),
    OFFLINE("Offline")
}

data class AdminAuthUiState(
    val stage: AdminSessionStage = AdminSessionStage.LOCKED,
    val generatedPreview: GeneratedAdminCredentials? = null,
    val errorMessage: String? = null,
    val lockoutSecondsRemaining: Long = 0L,
    val isSubmitting: Boolean = false
)

data class GatewayUiState(
    val status: GatewayStatus = GatewayStatus(isConfigured = false, hasMigratedSupergroup = false),
    val isTesting: Boolean = false,
    val isSendingTestOtp: Boolean = false,
    val lastFeedback: String? = null
)

class BroOtpViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BroOtpApplication
    private val repository = app.repository
    private val preferences = app.preferences
    private val authManager = app.adminAuthManager

    val settings: StateFlow<RelaySettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RelaySettings()
    )

    val messages: StateFlow<List<ForwardedMessageEntity>> = repository.messagesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val devices: StateFlow<List<ConnectedDeviceEntity>> = repository.devicesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _selectedTab = MutableStateFlow(MainTab.RELAY)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _gatewayState = MutableStateFlow(GatewayUiState())
    val gatewayState: StateFlow<GatewayUiState> = _gatewayState.asStateFlow()

    private val _adminAuthState = MutableStateFlow(AdminAuthUiState())
    val adminAuthState: StateFlow<AdminAuthUiState> = _adminAuthState.asStateFlow()

    private val _deviceSearch = MutableStateFlow("")
    val deviceSearch: StateFlow<String> = _deviceSearch.asStateFlow()

    private val _deviceFilter = MutableStateFlow(DeviceFilter.ALL)
    val deviceFilter: StateFlow<DeviceFilter> = _deviceFilter.asStateFlow()

    private val _nowTickerMs = MutableStateFlow(System.currentTimeMillis())
    val nowTickerMs: StateFlow<Long> = _nowTickerMs.asStateFlow()

    val filteredDevices: StateFlow<List<ConnectedDeviceEntity>> = combine(
        devices,
        _deviceSearch,
        _deviceFilter,
        _nowTickerMs
    ) { list, query, filter, now ->
        val q = query.trim().lowercase()
        list.filter { device ->
            val online = (now - device.lastSeenEpochMs) <= ONLINE_THRESHOLD_MS
            val matchesFilter = when (filter) {
                DeviceFilter.ALL -> true
                DeviceFilter.ONLINE -> online
                DeviceFilter.OFFLINE -> !online
            }
            val matchesQuery = q.isEmpty() ||
                device.deviceName.lowercase().contains(q) ||
                device.deviceId.lowercase().contains(q) ||
                device.phoneNumber.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    init {
        refreshGatewayStatus()
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                _nowTickerMs.value = now
                val lockUntil = settings.value.lockoutUntilEpochMs
                if (lockUntil > now) {
                    val remaining = ((lockUntil - now) + 999L) / 1000L
                    _adminAuthState.update { it.copy(lockoutSecondsRemaining = remaining) }
                } else if (_adminAuthState.value.lockoutSecondsRemaining > 0L) {
                    _adminAuthState.update { it.copy(lockoutSecondsRemaining = 0L, errorMessage = null) }
                }
                delay(1_000L)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun refreshGatewayStatus() {
        viewModelScope.launch {
            val status = app.telegramClient.getGatewayStatus()
            _gatewayState.update { it.copy(status = status) }
        }
    }

    fun toggleRelayService(enabled: Boolean) {
        viewModelScope.launch {
            if (settings.value.isDeviceRevoked) return@launch
            preferences.setRelayEnabled(enabled)
            if (enabled) {
                SmsRelayService.start(app)
            } else {
                SmsRelayService.stop(app)
            }
        }
    }

    fun updateSimLabel(label: String) {
        viewModelScope.launch {
            preferences.setSimLabel(label)
            repository.recordHeartbeat()
        }
    }

    fun testBuiltInGateway() {
        viewModelScope.launch {
            _gatewayState.update { it.copy(isTesting = true, lastFeedback = null) }
            val result: GatewayTestResult = app.telegramClient.testGateway()
            val updatedStatus = app.telegramClient.getGatewayStatus()
            _gatewayState.update {
                it.copy(
                    status = updatedStatus,
                    isTesting = false,
                    lastFeedback = result.summary
                )
            }
        }
    }

    fun sendTestOtpToTelegram() {
        viewModelScope.launch {
            _gatewayState.update { it.copy(isSendingTestOtp = true, lastFeedback = null) }
            repository.sendTestOtp()
            val updatedStatus = app.telegramClient.getGatewayStatus()
            _gatewayState.update {
                it.copy(
                    status = updatedStatus,
                    isSendingTestOtp = false,
                    lastFeedback = "Test OTP dispatched to Telegram Inbox log."
                )
            }
        }
    }

    fun retryMessage(messageId: Long) {
        viewModelScope.launch {
            repository.retryMessage(messageId)
        }
    }

    fun setFilterMode(mode: FilterMode) {
        viewModelScope.launch {
            preferences.setFilterMode(mode)
        }
    }

    fun addKeyword(keyword: String) {
        viewModelScope.launch {
            preferences.addKeyword(keyword)
        }
    }

    fun removeKeyword(keyword: String) {
        viewModelScope.launch {
            preferences.removeKeyword(keyword)
        }
    }

    fun addBlockedSender(sender: String) {
        viewModelScope.launch {
            preferences.addBlockedSender(sender)
        }
    }

    fun removeBlockedSender(sender: String) {
        viewModelScope.launch {
            preferences.removeBlockedSender(sender)
        }
    }

    fun openAdminAuthFlow() {
        val currentSettings = settings.value
        val nextStage = if (authManager.isConfigured(currentSettings)) {
            AdminSessionStage.STEP_1_CREDENTIALS
        } else {
            AdminSessionStage.SETUP
        }
        _adminAuthState.update {
            it.copy(
                stage = nextStage,
                generatedPreview = if (nextStage == AdminSessionStage.SETUP) {
                    authManager.generateHighSecurityCredentials()
                } else null,
                errorMessage = null
            )
        }
    }

    fun regenerateCredentials() {
        _adminAuthState.update {
            it.copy(generatedPreview = authManager.generateHighSecurityCredentials(), errorMessage = null)
        }
    }

    fun saveInitialAdminSetup(
        userId: String,
        password: String,
        securityQuestion: String,
        securityAnswer: String
    ) {
        if (userId.isBlank() || password.length < 8 || securityQuestion.isBlank() || securityAnswer.isBlank()) {
            _adminAuthState.update {
                it.copy(errorMessage = "Provide User ID, 8+ char password, security question, and answer.")
            }
            return
        }
        viewModelScope.launch {
            _adminAuthState.update { it.copy(isSubmitting = true, errorMessage = null) }
            authManager.setupInAppAdmin(userId, password, securityQuestion, securityAnswer)
            _adminAuthState.update {
                it.copy(
                    stage = AdminSessionStage.UNLOCKED,
                    isSubmitting = false,
                    generatedPreview = null,
                    errorMessage = null
                )
            }
        }
    }

    fun submitAdminStepOne(userId: String, password: String) {
        viewModelScope.launch {
            _adminAuthState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = authManager.verifyStepOne(userId, password)) {
                is AuthStepResult.Success -> {
                    _adminAuthState.update {
                        it.copy(
                            stage = AdminSessionStage.STEP_2_SECURITY_QA,
                            isSubmitting = false,
                            errorMessage = null
                        )
                    }
                }
                is AuthStepResult.Invalid -> {
                    _adminAuthState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Invalid credentials. ${res.remainingAttempts} attempt(s) remaining before 30s lockout."
                        )
                    }
                }
                is AuthStepResult.LockedOut -> {
                    _adminAuthState.update {
                        it.copy(
                            isSubmitting = false,
                            lockoutSecondsRemaining = res.remainingSeconds,
                            errorMessage = "Too many failed attempts. Locked for ${res.remainingSeconds}s."
                        )
                    }
                }
                is AuthStepResult.NotConfigured -> {
                    _adminAuthState.update {
                        it.copy(stage = AdminSessionStage.SETUP, isSubmitting = false)
                    }
                }
            }
        }
    }

    fun submitAdminStepTwo(answer: String) {
        viewModelScope.launch {
            _adminAuthState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (authManager.verifyStepTwo(answer)) {
                is AuthStepResult.Success -> {
                    repository.recordHeartbeat()
                    _adminAuthState.update {
                        it.copy(
                            stage = AdminSessionStage.UNLOCKED,
                            isSubmitting = false,
                            errorMessage = null
                        )
                    }
                }
                else -> {
                    _adminAuthState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Security answer did not match."
                        )
                    }
                }
            }
        }
    }

    fun lockAdminSession() {
        _adminAuthState.update {
            AdminAuthUiState(stage = AdminSessionStage.LOCKED)
        }
        _selectedTab.value = MainTab.RULES
    }

    fun setDeviceSearch(query: String) {
        _deviceSearch.value = query
    }

    fun setDeviceFilter(filter: DeviceFilter) {
        _deviceFilter.value = filter
    }

    fun removeAndBlockDevice(deviceId: String) {
        viewModelScope.launch {
            repository.removeAndBlockDevice(deviceId)
            if (deviceId == settings.value.deviceId) {
                SmsRelayService.stop(app)
            }
        }
    }

    fun restoreLocalDeviceAccess() {
        viewModelScope.launch {
            repository.restoreLocalDevice()
        }
    }

    fun getSecurityQuestion(): String = authManager.getSecurityQuestion(settings.value)

    fun isOnline(device: ConnectedDeviceEntity, nowMs: Long): Boolean {
        return (nowMs - device.lastSeenEpochMs) <= ONLINE_THRESHOLD_MS
    }

    fun requiresNotificationPermission(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    companion object {
        const val ONLINE_THRESHOLD_MS = 90_000L
    }
}
