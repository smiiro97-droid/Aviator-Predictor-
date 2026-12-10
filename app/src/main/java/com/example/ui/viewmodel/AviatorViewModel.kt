package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesRepository
import com.example.data.local.RoundRecordEntity
import com.example.data.local.StrategyPreferences
import com.example.data.local.TelemetryRepository
import com.example.data.network.OnlineStatus
import com.example.data.remote.PaymentConfig
import com.example.data.remote.VipEntitlement
import com.example.data.remote.VipPaymentRequest
import com.example.data.remote.VipPlan
import com.example.data.remote.VipRepository
import com.example.domain.AnalyticsSummary
import com.example.domain.MonteCarloResult
import com.example.domain.PredictionSignal
import com.example.domain.PredictorEngine
import com.example.domain.ProvablyFairVerification
import com.example.domain.RiskProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.ln

enum class AnalyticsWindow(val label: String, val limit: Int?) {
    LAST_15("15R", 15),
    LAST_30("30R", 30),
    LAST_50("50R", 50),
    ALL("All", null)
}

enum class AnalyticsSourceFilter(val label: String) {
    ALL("All"),
    MANUAL("Manual"),
    SIMULATED("Simulated")
}

sealed interface FlightPhase {
    data object Standby : FlightPhase
    data class Ascending(
        val currentMultiplier: Double,
        val progress: Float,
        val targetCleared: Boolean
    ) : FlightPhase

    data class Crashed(
        val finalMultiplier: Double,
        val hitPredictedTarget: Boolean
    ) : FlightPhase
}

data class AviatorUiState(
    val flightPhase: FlightPhase = FlightPhase.Standby,
    val activeSignal: PredictionSignal = PredictorEngine.computePredictionSignal(
        recentMultipliers = emptyList(),
        profile = RiskProfile.BALANCED
    ),
    val rounds: List<RoundRecordEntity> = emptyList(),
    val filteredRounds: List<RoundRecordEntity> = emptyList(),
    val analytics: AnalyticsSummary = PredictorEngine.computeAnalyticsSummary(emptyList()),
    val analyticsWindow: AnalyticsWindow = AnalyticsWindow.LAST_30,
    val analyticsSourceFilter: AnalyticsSourceFilter = AnalyticsSourceFilter.ALL,
    val analyticsLiveStream: Boolean = false,
    val preferences: StrategyPreferences = StrategyPreferences(),
    val multiplierInput: String = "",
    val inputError: String? = null,
    val monteCarloResult: MonteCarloResult? = null,
    val serverSeedInput: String = "",
    val clientSeedInput: String = "",
    val seedVerification: ProvablyFairVerification? = null,
    val showMethodologyDialog: Boolean = false,
    val livePulseEnabled: Boolean = false,
    val nextRefreshSeconds: Int = 6,
    val onlineStatus: OnlineStatus = OnlineStatus(),
    val currentUserEmail: String = "",
    val currentUserName: String = "",
    val isAdminUser: Boolean = false,
    val isVipActive: Boolean = false,
    val isCloudConnected: Boolean = false,
    val paymentConfig: PaymentConfig = PaymentConfig(),
    val vipEntitlement: VipEntitlement? = null,
    val userVipRequests: List<VipPaymentRequest> = emptyList(),
    val adminAllRequests: List<VipPaymentRequest> = emptyList(),
    val selectedVipPlan: VipPlan = VipPlan.VIP_MONTHLY,
    val payerPhoneInput: String = "",
    val transactionRefInput: String = "",
    val isSubmittingPayment: Boolean = false,
    val vipActionMessage: String? = null,
    val vipActionIsError: Boolean = false
)

class AviatorViewModel(
    private val telemetryRepository: TelemetryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val vipRepository: VipRepository?,
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val currentUserName: String,
    private val isAdminUser: Boolean,
    private val onlineStatusFlow: StateFlow<OnlineStatus>
) : ViewModel() {

    private val flightPhaseFlow = MutableStateFlow<FlightPhase>(FlightPhase.Standby)
    private val signalIndexFlow = MutableStateFlow(0L)
    private val multiplierInputFlow = MutableStateFlow("")
    private val inputErrorFlow = MutableStateFlow<String?>(null)
    private val monteCarloFlow = MutableStateFlow<MonteCarloResult?>(null)
    private val serverSeedFlow = MutableStateFlow("")
    private val clientSeedFlow = MutableStateFlow("")
    private val seedVerificationFlow = MutableStateFlow<ProvablyFairVerification?>(null)
    private val showMethodologyFlow = MutableStateFlow(false)
    private val livePulseEnabledFlow = MutableStateFlow(isAdminUser)
    private val nextRefreshSecondsFlow = MutableStateFlow(6)

    private val analyticsWindowFlow = MutableStateFlow(AnalyticsWindow.LAST_30)
    private val analyticsSourceFilterFlow = MutableStateFlow(AnalyticsSourceFilter.ALL)
    private val analyticsLiveStreamFlow = MutableStateFlow(false)

    private val selectedVipPlanFlow = MutableStateFlow(VipPlan.VIP_MONTHLY)
    private val payerPhoneInputFlow = MutableStateFlow("")
    private val transactionRefInputFlow = MutableStateFlow("")
    private val isSubmittingPaymentFlow = MutableStateFlow(false)
    private val vipActionMessageFlow = MutableStateFlow<String?>(null)
    private val vipActionIsErrorFlow = MutableStateFlow(false)

    private var flightJob: Job? = null

    private data class SeedState(
        val serverSeed: String,
        val clientSeed: String,
        val verification: ProvablyFairVerification?
    )

    private data class LivePulseState(
        val enabled: Boolean,
        val countdownSeconds: Int
    )

    private data class InputState(
        val multiplierInput: String,
        val inputError: String?,
        val monteCarlo: MonteCarloResult?,
        val showMethodology: Boolean
    )

    private data class TransientState(
        val flightPhase: FlightPhase,
        val signalIndex: Long,
        val inputState: InputState,
        val seedState: SeedState,
        val livePulse: LivePulseState
    )

    private data class VipRemoteState(
        val paymentConfig: PaymentConfig,
        val entitlement: VipEntitlement?,
        val userRequests: List<VipPaymentRequest>,
        val adminRequests: List<VipPaymentRequest>
    )

    private data class VipFormState(
        val selectedPlan: VipPlan,
        val payerPhone: String,
        val transactionRef: String,
        val isSubmitting: Boolean,
        val message: String?,
        val isError: Boolean
    )

    private val seedFlow = combine(
        serverSeedFlow,
        clientSeedFlow,
        seedVerificationFlow
    ) { server, client, verification ->
        SeedState(server, client, verification)
    }

    private val livePulseFlow = combine(
        livePulseEnabledFlow,
        nextRefreshSecondsFlow
    ) { enabled, seconds ->
        LivePulseState(enabled, seconds)
    }

    private val inputStateFlow = combine(
        multiplierInputFlow,
        inputErrorFlow,
        monteCarloFlow,
        showMethodologyFlow
    ) { input, error, monteCarlo, showDialog ->
        InputState(input, error, monteCarlo, showDialog)
    }

    private val transientFlow = combine(
        flightPhaseFlow,
        signalIndexFlow,
        inputStateFlow,
        seedFlow,
        livePulseFlow
    ) { flightPhase, signalIndex, inputState, seedState, livePulse ->
        TransientState(
            flightPhase = flightPhase,
            signalIndex = signalIndex,
            inputState = inputState,
            seedState = seedState,
            livePulse = livePulse
        )
    }

    private val safePaymentConfigFlow: Flow<PaymentConfig> =
        vipRepository?.observePaymentConfig()?.catchWithFallback(PaymentConfig())
            ?: flowOf(PaymentConfig())

    private val safeEntitlementFlow: Flow<VipEntitlement?> =
        if (vipRepository != null && currentUserId.isNotBlank()) {
            vipRepository.observeUserEntitlement(currentUserId).catchWithFallback(null)
        } else {
            flowOf(null)
        }

    private val safeUserRequestsFlow: Flow<List<VipPaymentRequest>> =
        if (vipRepository != null && currentUserId.isNotBlank()) {
            vipRepository.observeUserRequests(currentUserId).catchWithFallback(emptyList())
        } else {
            flowOf(emptyList())
        }

    private val safeAdminRequestsFlow: Flow<List<VipPaymentRequest>> =
        if (vipRepository != null && isAdminUser) {
            vipRepository.observeAllRequestsForAdmin().catchWithFallback(emptyList())
        } else {
            flowOf(emptyList())
        }

    private val vipRemoteFlow = combine(
        safePaymentConfigFlow,
        safeEntitlementFlow,
        safeUserRequestsFlow,
        safeAdminRequestsFlow
    ) { config, entitlement, userReqs, adminReqs ->
        VipRemoteState(
            paymentConfig = config,
            entitlement = entitlement,
            userRequests = userReqs,
            adminRequests = adminReqs
        )
    }

    private val vipFormHeaderFlow = combine(
        selectedVipPlanFlow,
        payerPhoneInputFlow,
        transactionRefInputFlow
    ) { plan, phone, ref ->
        Triple(plan, phone, ref)
    }

    private val vipFormFeedbackFlow = combine(
        isSubmittingPaymentFlow,
        vipActionMessageFlow,
        vipActionIsErrorFlow
    ) { submitting, msg, isErr ->
        Triple(submitting, msg, isErr)
    }

    private val vipFormFlow = combine(
        vipFormHeaderFlow,
        vipFormFeedbackFlow
    ) { header, feedback ->
        VipFormState(
            selectedPlan = header.first,
            payerPhone = header.second,
            transactionRef = header.third,
            isSubmitting = feedback.first,
            message = feedback.second,
            isError = feedback.third
        )
    }

    private val analyticsFilterFlow = combine(
        analyticsWindowFlow,
        analyticsSourceFilterFlow,
        analyticsLiveStreamFlow
    ) { window, source, liveStream ->
        Triple(window, source, liveStream)
    }

    private val combinedVipAndAnalyticsFlow = combine(
        vipRemoteFlow,
        vipFormFlow,
        analyticsFilterFlow
    ) { remote, form, analyticsFilter ->
        Triple(remote, form, analyticsFilter)
    }

    val uiState: StateFlow<AviatorUiState> = combine(
        telemetryRepository.allRounds,
        preferencesRepository.preferencesFlow,
        transientFlow,
        onlineStatusFlow,
        combinedVipAndAnalyticsFlow
    ) { rounds, prefs, transient, onlineStatus, vipAndAnalytics ->
        val (vipRemote, vipForm, analyticsFilter) = vipAndAnalytics
        val (window, sourceFilter, liveStream) = analyticsFilter

        val isVipActive = isAdminUser || (vipRemote.entitlement?.isCurrentlyVip() == true)
        val effectiveProfile = if (!isVipActive && prefs.riskProfile == RiskProfile.HIGH_ALTITUDE) {
            RiskProfile.BALANCED
        } else {
            prefs.riskProfile
        }
        val effectivePrefs = if (effectiveProfile != prefs.riskProfile) {
            prefs.copy(riskProfile = effectiveProfile)
        } else {
            prefs
        }

        val recentMultipliers = rounds.map { it.multiplier }
        val signal = PredictorEngine.computePredictionSignal(
            recentMultipliers = recentMultipliers,
            profile = effectiveProfile,
            signalIndex = transient.signalIndex
        )

        val sourceFiltered = when (sourceFilter) {
            AnalyticsSourceFilter.ALL -> rounds
            AnalyticsSourceFilter.MANUAL -> rounds.filter { it.source == "MANUAL" }
            AnalyticsSourceFilter.SIMULATED -> rounds.filter { it.source == "SIMULATED" }
        }
        val windowedRounds = window.limit?.let { sourceFiltered.take(it) } ?: sourceFiltered
        val analytics = PredictorEngine.computeAnalyticsSummary(windowedRounds)
        val pulseActive = isVipActive && transient.livePulse.enabled

        AviatorUiState(
            flightPhase = transient.flightPhase,
            activeSignal = signal,
            rounds = rounds,
            filteredRounds = windowedRounds,
            analytics = analytics,
            analyticsWindow = window,
            analyticsSourceFilter = sourceFilter,
            analyticsLiveStream = liveStream,
            preferences = effectivePrefs,
            multiplierInput = transient.inputState.multiplierInput,
            inputError = transient.inputState.inputError,
            monteCarloResult = transient.inputState.monteCarlo,
            serverSeedInput = transient.seedState.serverSeed,
            clientSeedInput = transient.seedState.clientSeed,
            seedVerification = transient.seedState.verification,
            showMethodologyDialog = transient.inputState.showMethodology,
            livePulseEnabled = pulseActive,
            nextRefreshSeconds = transient.livePulse.countdownSeconds,
            onlineStatus = onlineStatus,
            currentUserEmail = currentUserEmail,
            currentUserName = currentUserName,
            isAdminUser = isAdminUser,
            isVipActive = isVipActive,
            isCloudConnected = vipRepository != null,
            paymentConfig = vipRemote.paymentConfig,
            vipEntitlement = vipRemote.entitlement,
            userVipRequests = vipRemote.userRequests,
            adminAllRequests = vipRemote.adminRequests,
            selectedVipPlan = vipForm.selectedPlan,
            payerPhoneInput = vipForm.payerPhone,
            transactionRefInput = vipForm.transactionRef,
            isSubmittingPayment = vipForm.isSubmitting,
            vipActionMessage = vipForm.message,
            vipActionIsError = vipForm.isError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AviatorUiState(
            currentUserEmail = currentUserEmail,
            currentUserName = currentUserName,
            isAdminUser = isAdminUser,
            isVipActive = isAdminUser,
            isCloudConnected = vipRepository != null,
            onlineStatus = onlineStatusFlow.value
        )
    )

    init {
        viewModelScope.launch {
            onlineStatusFlow.collect { status ->
                if (!status.isOnline) {
                    flightJob?.cancel()
                    flightPhaseFlow.value = FlightPhase.Standby
                }
            }
        }

        viewModelScope.launch {
            var tick = 0
            while (true) {
                delay(1_000L)
                tick++
                val current = uiState.value
                val isOnline = current.onlineStatus.isOnline
                val pulseAllowed = current.isVipActive && current.livePulseEnabled
                val inFlight = flightPhaseFlow.value is FlightPhase.Ascending

                if (isOnline && pulseAllowed && !inFlight) {
                    val remaining = nextRefreshSecondsFlow.value
                    if (remaining <= 1) {
                        signalIndexFlow.update { it + 1L }
                        if (flightPhaseFlow.value is FlightPhase.Crashed) {
                            flightPhaseFlow.value = FlightPhase.Standby
                        }
                        nextRefreshSecondsFlow.value = 6
                    } else {
                        nextRefreshSecondsFlow.value = remaining - 1
                    }
                }

                if (isOnline && current.analyticsLiveStream && tick % 3 == 0 && !inFlight) {
                    simulateBatch(1)
                }
            }
        }
    }

    fun selectAnalyticsWindow(window: AnalyticsWindow) {
        analyticsWindowFlow.value = window
    }

    fun selectAnalyticsSourceFilter(filter: AnalyticsSourceFilter) {
        analyticsSourceFilterFlow.value = filter
    }

    fun toggleAnalyticsLiveStream() {
        analyticsLiveStreamFlow.update { !it }
    }

    private fun <T> Flow<T>.catchWithFallback(fallback: T): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(fallback)
    }

    fun toggleLivePulse() {
        if (!uiState.value.isVipActive) return
        val next = !livePulseEnabledFlow.value
        livePulseEnabledFlow.value = next
        if (next) {
            nextRefreshSecondsFlow.value = 6
        }
    }

    fun selectRiskProfile(profile: RiskProfile) {
        if (profile == RiskProfile.HIGH_ALTITUDE && !uiState.value.isVipActive) return
        viewModelScope.launch {
            preferencesRepository.setRiskProfile(profile)
            signalIndexFlow.update { it + 1L }
            nextRefreshSecondsFlow.value = 6
        }
    }

    fun refreshSignal() {
        signalIndexFlow.update { it + 1L }
        nextRefreshSecondsFlow.value = 6
        if (flightPhaseFlow.value is FlightPhase.Crashed) {
            flightPhaseFlow.value = FlightPhase.Standby
        }
    }

    fun toggleSimulatedFlight() {
        if (flightJob?.isActive == true) {
            flightJob?.cancel()
            flightPhaseFlow.value = FlightPhase.Standby
            return
        }
        startSimulatedFlight()
    }

    private fun startSimulatedFlight() {
        val currentState = uiState.value
        val targetAtLaunch = currentState.activeSignal.predictedTarget
        val profileAtLaunch = currentState.preferences.riskProfile
        val crashMultiplier = PredictorEngine.generateCrashMultiplier()

        flightJob?.cancel()
        flightJob = viewModelScope.launch {
            val totalSeconds = (0.65 + ln(crashMultiplier.coerceAtLeast(1.01)) * 1.35).coerceIn(0.65, 5.2)
            val totalSteps = (totalSeconds * 40).toInt().coerceAtLeast(18)
            val growthRate = ln(crashMultiplier.coerceAtLeast(1.005)) / totalSteps

            for (step in 1..totalSteps) {
                val progress = step.toFloat() / totalSteps.toFloat()
                val liveMultiplier = if (crashMultiplier <= 1.01) {
                    1.00
                } else {
                    PredictorEngine.roundToTwoDecimals(exp(growthRate * step))
                        .coerceAtMost(crashMultiplier)
                }
                flightPhaseFlow.value = FlightPhase.Ascending(
                    currentMultiplier = liveMultiplier,
                    progress = progress,
                    targetCleared = liveMultiplier >= targetAtLaunch
                )
                delay(25L)
            }

            val hit = crashMultiplier >= targetAtLaunch
            flightPhaseFlow.value = FlightPhase.Crashed(
                finalMultiplier = crashMultiplier,
                hitPredictedTarget = hit
            )

            telemetryRepository.addRound(
                RoundRecordEntity(
                    multiplier = crashMultiplier,
                    predictedTarget = targetAtLaunch,
                    riskProfile = profileAtLaunch.name,
                    hitPrediction = hit,
                    source = "SIMULATED",
                    timestampMillis = System.currentTimeMillis()
                )
            )
            signalIndexFlow.update { it + 1L }
        }
    }

    fun updateMultiplierInput(input: String) {
        val sanitized = input.filter { it.isDigit() || it == '.' }
        if (sanitized.count { it == '.' } <= 1) {
            multiplierInputFlow.value = sanitized
            inputErrorFlow.value = null
        }
    }

    fun logObservedMultiplier(presetValue: Double? = null) {
        val value = presetValue ?: multiplierInputFlow.value.toDoubleOrNull()
        if (value == null || value < 1.00 || value > 1000.00) {
            inputErrorFlow.value = "Enter a valid multiplier between 1.00x and 1000.00x"
            return
        }

        val rounded = PredictorEngine.roundToTwoDecimals(value)
        val currentState = uiState.value
        val target = currentState.activeSignal.predictedTarget
        val hit = rounded >= target

        viewModelScope.launch {
            telemetryRepository.addRound(
                RoundRecordEntity(
                    multiplier = rounded,
                    predictedTarget = target,
                    riskProfile = currentState.preferences.riskProfile.name,
                    hitPrediction = hit,
                    source = "MANUAL",
                    timestampMillis = System.currentTimeMillis()
                )
            )
            if (presetValue == null) {
                multiplierInputFlow.value = ""
            }
            inputErrorFlow.value = null
            flightPhaseFlow.value = FlightPhase.Crashed(
                finalMultiplier = rounded,
                hitPredictedTarget = hit
            )
            signalIndexFlow.update { it + 1L }
        }
    }

    fun simulateBatch(count: Int = 10) {
        val currentState = uiState.value
        val profile = currentState.preferences.riskProfile
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            val existing = currentState.rounds.map { it.multiplier }.toMutableList()
            val generated = mutableListOf<RoundRecordEntity>()
            for (i in 0 until count) {
                val signal = PredictorEngine.computePredictionSignal(
                    recentMultipliers = existing,
                    profile = profile,
                    signalIndex = signalIndexFlow.value + i
                )
                val crash = PredictorEngine.generateCrashMultiplier()
                existing.add(0, crash)
                generated.add(
                    RoundRecordEntity(
                        multiplier = crash,
                        predictedTarget = signal.predictedTarget,
                        riskProfile = profile.name,
                        hitPrediction = crash >= signal.predictedTarget,
                        source = "SIMULATED",
                        timestampMillis = now + i
                    )
                )
            }
            telemetryRepository.addRounds(generated)
            signalIndexFlow.update { it + count }
        }
    }

    fun deleteRound(id: Long) {
        viewModelScope.launch {
            telemetryRepository.deleteRound(id)
        }
    }

    fun clearAllRounds() {
        viewModelScope.launch {
            telemetryRepository.clearAll()
            flightPhaseFlow.value = FlightPhase.Standby
        }
    }

    fun updateStrategySettings(bankrollUgx: Double, stakeUgx: Double, target: Double) {
        viewModelScope.launch {
            preferencesRepository.updateStrategyNumbers(bankrollUgx, stakeUgx, target)
        }
    }

    fun runMonteCarloTest() {
        val prefs = uiState.value.preferences
        monteCarloFlow.value = PredictorEngine.runMonteCarloSimulation(
            startingBankroll = prefs.virtualBankrollUgx,
            stakePerRound = prefs.baseStakeUgx,
            targetMultiplier = prefs.customCashoutTarget,
            rounds = 20
        )
    }

    fun updateServerSeed(seed: String) {
        if (!uiState.value.isVipActive) return
        serverSeedFlow.value = seed
        seedVerificationFlow.value = null
    }

    fun updateClientSeed(seed: String) {
        if (!uiState.value.isVipActive) return
        clientSeedFlow.value = seed
        seedVerificationFlow.value = null
    }

    fun loadSampleSeeds() {
        if (!uiState.value.isVipActive) return
        serverSeedFlow.value = "a49f3e21b8c7d6e5f4a3b2c1d0e9f8a7b6c5d4e3f2a1"
        clientSeedFlow.value = "kampala-pilot-01-ugx-session"
        verifyCurrentSeeds()
    }

    fun verifyCurrentSeeds() {
        if (!uiState.value.isVipActive) return
        val server = serverSeedFlow.value
        val client = clientSeedFlow.value
        if (server.isBlank()) return
        seedVerificationFlow.value = PredictorEngine.verifyProvablyFairSeed(server, client)
    }

    fun setShowMethodologyDialog(show: Boolean) {
        showMethodologyFlow.value = show
    }

    fun selectVipPlan(plan: VipPlan) {
        selectedVipPlanFlow.value = plan
        vipActionMessageFlow.value = null
    }

    fun updatePayerPhone(phone: String) {
        payerPhoneInputFlow.value = phone.filter { it.isDigit() || it == '+' || it == ' ' }.take(24)
        vipActionMessageFlow.value = null
    }

    fun updateTransactionRef(ref: String) {
        transactionRefInputFlow.value = ref.take(60)
        vipActionMessageFlow.value = null
    }

    fun submitVipPaymentRequest() {
        val repo = vipRepository
        if (repo == null) {
            vipActionIsErrorFlow.value = true
            vipActionMessageFlow.value = "Connect your Google owner account first to sync cloud deposits."
            return
        }
        val currentState = uiState.value
        val plan = currentState.selectedVipPlan
        val config = currentState.paymentConfig
        val amountUgx = if (plan == VipPlan.VIP_WEEKLY) config.weeklyPriceUgx else config.monthlyPriceUgx
        val phone = currentState.payerPhoneInput.trim()
        val ref = currentState.transactionRefInput.trim()

        if (phone.length !in 7..24) {
            vipActionIsErrorFlow.value = true
            vipActionMessageFlow.value = "Enter a valid Mobile Money phone number (7–24 characters)."
            return
        }
        if (ref.length !in 4..60) {
            vipActionIsErrorFlow.value = true
            vipActionMessageFlow.value = "Enter your Mobile Money transaction ID or reference (4–60 characters)."
            return
        }

        viewModelScope.launch {
            isSubmittingPaymentFlow.value = true
            vipActionMessageFlow.value = null
            val result = repo.submitVipRequest(
                plan = plan,
                amountUgx = amountUgx,
                depositNumber = config.depositNumber,
                payerPhone = phone,
                transactionRef = ref
            )
            isSubmittingPaymentFlow.value = false
            result.fold(
                onSuccess = {
                    transactionRefInputFlow.value = ""
                    vipActionIsErrorFlow.value = false
                    vipActionMessageFlow.value =
                        "Deposit reference submitted! VIP activates as soon as ${config.depositNumber} payment is verified."
                },
                onFailure = { err ->
                    vipActionIsErrorFlow.value = true
                    vipActionMessageFlow.value =
                        err.localizedMessage ?: "Unable to submit Mobile Money confirmation."
                }
            )
        }
    }

    fun approveVipRequest(request: VipPaymentRequest) {
        val repo = vipRepository ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val result = repo.approveVipRequest(request)
            result.fold(
                onSuccess = {
                    vipActionIsErrorFlow.value = false
                    vipActionMessageFlow.value = "Approved VIP access for ${request.userEmail}."
                },
                onFailure = { err ->
                    vipActionIsErrorFlow.value = true
                    vipActionMessageFlow.value = err.localizedMessage ?: "Approval failed."
                }
            )
        }
    }

    fun rejectVipRequest(request: VipPaymentRequest) {
        val repo = vipRepository ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val result = repo.rejectVipRequest(request)
            result.fold(
                onSuccess = {
                    vipActionIsErrorFlow.value = false
                    vipActionMessageFlow.value = "Rejected submission from ${request.userEmail}."
                },
                onFailure = { err ->
                    vipActionIsErrorFlow.value = true
                    vipActionMessageFlow.value = err.localizedMessage ?: "Rejection failed."
                }
            )
        }
    }

    fun saveAdminPaymentConfig(
        depositNumber: String,
        depositNetwork: String,
        accountName: String,
        weeklyPriceUgx: Long,
        monthlyPriceUgx: Long
    ) {
        val repo = vipRepository ?: return
        if (!isAdminUser) return
        viewModelScope.launch {
            val result = repo.savePaymentConfig(
                depositNumber = depositNumber,
                depositNetwork = depositNetwork,
                accountName = accountName,
                weeklyPriceUgx = weeklyPriceUgx,
                monthlyPriceUgx = monthlyPriceUgx
            )
            result.fold(
                onSuccess = {
                    vipActionIsErrorFlow.value = false
                    vipActionMessageFlow.value =
                        "Updated deposit number ($depositNumber) and VIP fee (${PredictorEngine.formatUgx(monthlyPriceUgx.toDouble())})."
                },
                onFailure = { err ->
                    vipActionIsErrorFlow.value = true
                    vipActionMessageFlow.value = err.localizedMessage ?: "Failed to save payment config."
                }
            )
        }
    }

    override fun onCleared() {
        flightJob?.cancel()
        super.onCleared()
    }
}
