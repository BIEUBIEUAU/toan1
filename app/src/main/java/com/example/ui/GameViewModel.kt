package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.curriculum.CurriculumRepository
import com.example.data.local.GameDatabase
import com.example.data.local.GameRepository
import com.example.data.local.GameSettingEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.model.ActiveOverlay
import com.example.data.model.AppTab
import com.example.data.model.QuizQuestion
import com.example.util.BrainwaveMusicPlayer
import com.example.util.BrainwaveTrack
import com.example.util.SpeechHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val MIN_FONT_SCALE_PERCENT = 90
const val MAX_FONT_SCALE_PERCENT = 170
const val DEFAULT_FONT_SCALE_PERCENT = 110
const val FONT_SCALE_STEP_PERCENT = 10
const val MIN_AUTO_NEXT_SECONDS = 1
const val MAX_AUTO_NEXT_SECONDS = 60

enum class AutoNextMode(val key: String, val label: String) {
    OFF("off", "Tắt"),
    AFTER_SECONDS("seconds", "Nhập giây"),
    AFTER_SPEECH("after_speech", "Đọc xong");

    companion object {
        fun fromKey(key: String?, legacyEnabled: Boolean): AutoNextMode =
            entries.firstOrNull { it.key == key }
                ?: if (legacyEnabled) AFTER_SECONDS else OFF
    }
}

data class QuizSessionState(
    val lessonNumber: Int = 21,
    val questionIndex: Int = 0,
    val answersCorrect: Int = 0,
    val selectedOption: Int? = null,
    val matchConnections: Map<String, String> = emptyMap(),
    val matchChecked: Boolean = false,
    val questionAnswered: Boolean = false,
    val isCurrentCorrect: Boolean = false,
    val feedbackTitle: String = "",
    val autoAdvanceRemainingSec: Int? = null,
    val autoAdvanceWaitingSpeech: Boolean = false,
    val diamondBurstTick: Int = 0,
)

data class AppSettingsState(
    val soundEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val bgmEnabled: Boolean = false,
    val bgmTrack: BrainwaveTrack = BrainwaveTrack.SUNNY_GARDEN,
    val darkMode: Boolean = false,
    val autoNextMode: AutoNextMode = AutoNextMode.OFF,
    val autoNextSeconds: Int = 3,
    val fontScalePercent: Int = DEFAULT_FONT_SCALE_PERCENT,
    val testModeEnabled: Boolean = false,
) {
    val autoNextEnabled: Boolean get() = autoNextMode != AutoNextMode.OFF
}

data class MainUiState(
    val currentTab: AppTab = AppTab.MAP,
    val overlay: ActiveOverlay = ActiveOverlay.None,
    val selectedRegionFilter: Int? = null,
    val progressByLesson: Map<Int, LessonProgressEntity> = emptyMap(),
    val ownedQuantities: Map<String, Int> = emptyMap(),
    val settings: AppSettingsState = AppSettingsState(),
    val showSettingsDialog: Boolean = false,
    val xuBalance: Int = 0,
    val quizSession: QuizSessionState = QuizSessionState(),
    val cart: Map<String, Int> = emptyMap(),
    val lastCheckoutMessage: String? = null,
    val mapToastMessage: String? = null,
    val hasVietnameseVoice: Boolean = true,
) {
    val soundEnabled: Boolean get() = settings.soundEnabled || settings.voiceEnabled

    val diamondCount: Int
        get() = progressByLesson.values.count { it.hasDiamond }

    val supermarketUnlocked: Boolean
        get() = diamondCount >= CurriculumRepository.TOTAL_DIAMONDS || settings.testModeEnabled

    val hasAllRealDiamonds: Boolean
        get() = diamondCount >= CurriculumRepository.TOTAL_DIAMONDS

    val cartTotalXu: Int
        get() = cart.entries.sumOf { (itemId, qty) ->
            val price = CurriculumRepository.shopItems.firstOrNull { it.id == itemId }?.priceXu ?: 0
            price * qty
        }

    fun isLessonUnlocked(lessonNumber: Int): Boolean {
        if (settings.testModeEnabled || lessonNumber <= 21) return true
        return progressByLesson[lessonNumber - 1]?.hasDiamond == true
    }
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = GameDatabase.getInstance(application).gameDao()
    private val repository = GameRepository(dao)
    private val speechHelper = SpeechHelper(application)
    private val musicPlayer = BrainwaveMusicPlayer()

    private val currentTab = MutableStateFlow(AppTab.MAP)
    private val overlay = MutableStateFlow<ActiveOverlay>(ActiveOverlay.None)
    private val selectedRegionFilter = MutableStateFlow<Int?>(null)
    private val quizSession = MutableStateFlow(QuizSessionState())
    private val cart = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val lastCheckoutMessage = MutableStateFlow<String?>(null)
    private val showSettingsDialog = MutableStateFlow(false)
    private val mapToastMessage = MutableStateFlow<String?>(null)
    private val isAppForeground = MutableStateFlow(true)

    private var autoAdvanceJob: Job? = null

    private data class PersistedSnapshot(
        val progress: Map<Int, LessonProgressEntity>,
        val owned: Map<String, Int>,
        val settings: AppSettingsState,
        val xuBalance: Int,
    )

    private data class NavSnapshot(
        val tab: AppTab,
        val overlay: ActiveOverlay,
        val region: Int?,
        val session: QuizSessionState,
        val cart: Map<String, Int>,
        val checkoutMsg: String?,
        val showSettings: Boolean,
        val toastMsg: String?,
    )

    private val persistedFlow = combine(
        repository.allProgress,
        repository.ownedItems,
        repository.settings,
    ) { progressList, ownedList, settingsList ->
        val settingsMap = settingsList.associate { it.key to it.value }
        val bonusXu = settingsMap["bonus_xu"]?.toIntOrNull() ?: 0
        val spentXu = settingsMap["spent_xu"]?.toIntOrNull() ?: 0
        val legacyFontPct = when (settingsMap["font_size"]) {
            "small" -> 90
            "large" -> 120
            else -> DEFAULT_FONT_SCALE_PERCENT
        }
        val parsedFontPct = (settingsMap["font_scale_pct"]?.toIntOrNull() ?: legacyFontPct)
            .coerceIn(MIN_FONT_SCALE_PERCENT, MAX_FONT_SCALE_PERCENT)
        val legacyAutoEnabled = settingsMap["auto_next_enabled"]?.toBooleanStrictOrNull() ?: false
        val parsedSettings = AppSettingsState(
            soundEnabled = settingsMap["sound_enabled"]?.toBooleanStrictOrNull() ?: true,
            voiceEnabled = settingsMap["voice_enabled"]?.toBooleanStrictOrNull() ?: true,
            bgmEnabled = settingsMap["bgm_enabled"]?.toBooleanStrictOrNull() ?: false,
            bgmTrack = BrainwaveTrack.fromKey(settingsMap["bgm_track"]),
            darkMode = settingsMap["dark_mode"]?.toBooleanStrictOrNull() ?: false,
            autoNextMode = AutoNextMode.fromKey(settingsMap["auto_next_mode"], legacyAutoEnabled),
            autoNextSeconds = (settingsMap["auto_next_seconds"]?.toIntOrNull() ?: 3)
                .coerceIn(MIN_AUTO_NEXT_SECONDS, MAX_AUTO_NEXT_SECONDS),
            fontScalePercent = parsedFontPct,
            testModeEnabled = settingsMap["test_mode_enabled"]?.toBooleanStrictOrNull() ?: false,
        )
        PersistedSnapshot(
            progress = progressList.associateBy { it.lessonNumber },
            owned = ownedList.associate { it.itemId to it.quantity },
            settings = parsedSettings,
            xuBalance = (bonusXu - spentXu).coerceAtLeast(0),
        )
    }

    private val navPart1 = combine(currentTab, overlay, selectedRegionFilter, quizSession) { tab, ov, reg, sess ->
        Quad(tab, ov, reg, sess)
    }

    private val navPart2 = combine(cart, lastCheckoutMessage, showSettingsDialog, mapToastMessage) { c, msg, show, toast ->
        Quad(c, msg, show, toast)
    }

    private val navFlow = combine(navPart1, navPart2) { p1, p2 ->
        NavSnapshot(
            tab = p1.a,
            overlay = p1.b,
            region = p1.c,
            session = p1.d,
            cart = p2.a,
            checkoutMsg = p2.b,
            showSettings = p2.c,
            toastMsg = p2.d,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        persistedFlow,
        navFlow,
        speechHelper.hasVietnameseVoice,
    ) { persisted, nav, hasVi ->
        MainUiState(
            currentTab = nav.tab,
            overlay = nav.overlay,
            selectedRegionFilter = nav.region,
            progressByLesson = persisted.progress,
            ownedQuantities = persisted.owned,
            settings = persisted.settings,
            showSettingsDialog = nav.showSettings,
            xuBalance = persisted.xuBalance,
            quizSession = nav.session,
            cart = nav.cart,
            lastCheckoutMessage = nav.checkoutMsg,
            mapToastMessage = nav.toastMsg,
            hasVietnameseVoice = hasVi,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            combine(
                uiState.map { it.settings.bgmEnabled to it.settings.bgmTrack }.distinctUntilChanged(),
                isAppForeground,
            ) { (enabled, track), foreground ->
                Triple(enabled, track, foreground)
            }.collect { (enabled, track, foreground) ->
                musicPlayer.update(enabled, track, foreground)
            }
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun setAppForeground(foreground: Boolean) {
        isAppForeground.value = foreground
        if (!foreground) {
            speechHelper.stopSpeaking()
        }
    }

    fun selectTab(tab: AppTab) {
        cancelAutoAdvance()
        currentTab.value = tab
        overlay.value = ActiveOverlay.None
        lastCheckoutMessage.value = null
    }

    fun selectRegionFilter(regionId: Int?) {
        selectedRegionFilter.value = regionId
    }

    fun openSettings() {
        cancelAutoAdvance()
        showSettingsDialog.value = true
    }

    fun closeSettings() {
        showSettingsDialog.value = false
    }

    fun setTestModeEnabled(enabled: Boolean) {
        mapToastMessage.value = null
        viewModelScope.launch {
            dao.upsertSetting(GameSettingEntity("test_mode_enabled", enabled.toString()))
        }
    }

    fun clearMapToast() {
        mapToastMessage.value = null
    }

    fun openLessonIntro(lessonNumber: Int) {
        if (!uiState.value.isLessonUnlocked(lessonNumber)) {
            mapToastMessage.value = "Bé hoàn thành Bài ${lessonNumber - 1} (đạt 8/10) để mở khóa Bài $lessonNumber nhé!"
            speechHelper.playWrong(uiState.value.settings.soundEnabled)
            return
        }
        mapToastMessage.value = null
        overlay.value = ActiveOverlay.LessonIntro(lessonNumber)
    }

    fun startLesson(lessonNumber: Int) {
        cancelAutoAdvance()
        quizSession.value = QuizSessionState(lessonNumber = lessonNumber)
        overlay.value = ActiveOverlay.Quiz(lessonNumber)
        val firstQ = CurriculumRepository.lessonByNumber(lessonNumber).questions.firstOrNull()
        if (firstQ != null) {
            speechHelper.speak(firstQ.speakText, uiState.value.settings.voiceEnabled)
        }
    }

    fun closeOverlay() {
        cancelAutoAdvance()
        speechHelper.stopSpeaking()
        overlay.value = ActiveOverlay.None
    }

    /** Quick mute/unmute toggle from the Map top bar. */
    fun toggleSound() {
        val currentlyAnyOn = uiState.value.settings.soundEnabled || uiState.value.settings.voiceEnabled
        val next = !currentlyAnyOn
        if (!next) speechHelper.stopSpeaking()
        viewModelScope.launch {
            repository.setSoundEnabled(next)
            dao.upsertSetting(GameSettingEntity("voice_enabled", next.toString()))
        }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundEnabled(enabled) }
    }

    fun setVoiceEnabled(enabled: Boolean) {
        if (!enabled) speechHelper.stopSpeaking()
        viewModelScope.launch {
            dao.upsertSetting(GameSettingEntity("voice_enabled", enabled.toString()))
        }
        if (enabled) {
            speechHelper.speak("Đã bật giọng đọc tiếng Việt!", true)
        }
    }

    fun testVoiceSample() {
        speechHelper.speak("Đúng rồi! 35 cộng 14 bằng 49.", true)
    }

    fun setBgmEnabled(enabled: Boolean) {
        viewModelScope.launch {
            dao.upsertSetting(GameSettingEntity("bgm_enabled", enabled.toString()))
        }
    }

    fun selectBgmTrack(track: BrainwaveTrack) {
        viewModelScope.launch {
            dao.upsertSetting(GameSettingEntity("bgm_track", track.key))
            dao.upsertSetting(GameSettingEntity("bgm_enabled", "true"))
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { dao.upsertSetting(GameSettingEntity("dark_mode", enabled.toString())) }
    }

    fun setAutoNextMode(mode: AutoNextMode) {
        viewModelScope.launch {
            dao.upsertSetting(GameSettingEntity("auto_next_mode", mode.key))
            dao.upsertSetting(GameSettingEntity("auto_next_enabled", (mode != AutoNextMode.OFF).toString()))
        }
        if (mode == AutoNextMode.OFF) cancelAutoAdvance()
    }

    fun setAutoNextSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(MIN_AUTO_NEXT_SECONDS, MAX_AUTO_NEXT_SECONDS)
        viewModelScope.launch { dao.upsertSetting(GameSettingEntity("auto_next_seconds", clamped.toString())) }
    }

    fun increaseFontSize() {
        val next = (uiState.value.settings.fontScalePercent + FONT_SCALE_STEP_PERCENT)
            .coerceIn(MIN_FONT_SCALE_PERCENT, MAX_FONT_SCALE_PERCENT)
        viewModelScope.launch {
            dao.upsertSetting(GameSettingEntity("font_scale_pct", next.toString()))
        }
    }

    fun decreaseFontSize() {
        val next = (uiState.value.settings.fontScalePercent - FONT_SCALE_STEP_PERCENT)
            .coerceIn(MIN_FONT_SCALE_PERCENT, MAX_FONT_SCALE_PERCENT)
        viewModelScope.launch {
            dao.upsertSetting(GameSettingEntity("font_scale_pct", next.toString()))
        }
    }

    fun resetFontSize() {
        viewModelScope.launch {
            dao.upsertSetting(GameSettingEntity("font_scale_pct", DEFAULT_FONT_SCALE_PERCENT.toString()))
        }
    }

    fun speakText(text: String) {
        speechHelper.speak(text, uiState.value.settings.voiceEnabled)
    }

    fun selectMultipleChoice(optionIndex: Int) {
        val session = quizSession.value
        if (session.questionAnswered) return
        val lesson = CurriculumRepository.lessonByNumber(session.lessonNumber)
        val q = lesson.questions.getOrNull(session.questionIndex) as? QuizQuestion.MultipleChoice ?: return
        val correct = optionIndex == q.correctIndex
        val settings = uiState.value.settings
        val feedbackTitle = if (correct) {
            "Đúng rồi! Bé giỏi quá!"
        } else {
            "Chưa đúng rồi! Cùng xem đáp án nhé."
        }
        val spokenFeedback = "$feedbackTitle ${q.explanation}"
        if (correct) speechHelper.playDiamond(settings.soundEnabled)
        else speechHelper.playWrong(settings.soundEnabled)
        quizSession.value = session.copy(
            selectedOption = optionIndex,
            questionAnswered = true,
            isCurrentCorrect = correct,
            feedbackTitle = feedbackTitle,
            answersCorrect = session.answersCorrect + if (correct) 1 else 0,
            diamondBurstTick = if (correct) session.diamondBurstTick + 1 else session.diamondBurstTick,
        )
        speakFeedbackAndScheduleAdvance(
            lessonNumber = session.lessonNumber,
            questionIndex = session.questionIndex,
            spokenFeedback = spokenFeedback,
        )
    }

    fun updateMatchConnection(leftPairId: String, rightText: String) {
        val session = quizSession.value
        if (session.questionAnswered) return
        val mutable = session.matchConnections.toMutableMap()
        mutable.entries.removeAll { it.value == rightText }
        mutable[leftPairId] = rightText
        quizSession.value = session.copy(matchConnections = mutable, matchChecked = false)
    }

    fun clearMatchConnections() {
        val session = quizSession.value
        if (session.questionAnswered) return
        quizSession.value = session.copy(matchConnections = emptyMap(), matchChecked = false)
    }

    fun checkMatchAnswer() {
        val session = quizSession.value
        if (session.questionAnswered) return
        val lesson = CurriculumRepository.lessonByNumber(session.lessonNumber)
        val q = lesson.questions.getOrNull(session.questionIndex) as? QuizQuestion.TouchMatch ?: return
        val allLinked = q.pairs.all { session.matchConnections.containsKey(it.id) }
        if (!allLinked) return
        val allCorrect = q.pairs.all { session.matchConnections[it.id] == it.rightText }
        val settings = uiState.value.settings
        if (allCorrect) {
            val feedbackTitle = "Đúng rồi! Bé giỏi quá!"
            val spokenFeedback = "$feedbackTitle ${q.explanation}"
            speechHelper.playDiamond(settings.soundEnabled)
            quizSession.value = session.copy(
                matchChecked = true,
                questionAnswered = true,
                isCurrentCorrect = true,
                feedbackTitle = feedbackTitle,
                answersCorrect = session.answersCorrect + 1,
                diamondBurstTick = session.diamondBurstTick + 1,
            )
            speakFeedbackAndScheduleAdvance(
                lessonNumber = session.lessonNumber,
                questionIndex = session.questionIndex,
                spokenFeedback = spokenFeedback,
            )
        } else {
            speechHelper.playWrong(settings.soundEnabled)
            if (session.matchChecked) {
                val feedbackTitle = "Chưa đúng rồi! Cùng xem đáp án nhé."
                val spokenFeedback = "$feedbackTitle ${q.explanation}"
                quizSession.value = session.copy(
                    questionAnswered = true,
                    isCurrentCorrect = false,
                    feedbackTitle = feedbackTitle,
                )
                speakFeedbackAndScheduleAdvance(
                    lessonNumber = session.lessonNumber,
                    questionIndex = session.questionIndex,
                    spokenFeedback = spokenFeedback,
                )
            } else {
                speechHelper.speak(
                    "Có đường nối màu đỏ chưa đúng rồi! Bé kéo lại giúp bạn Rô-bốt nhé!",
                    settings.voiceEnabled,
                )
                quizSession.value = session.copy(matchChecked = true)
            }
        }
    }

    private fun speakFeedbackAndScheduleAdvance(
        lessonNumber: Int,
        questionIndex: Int,
        spokenFeedback: String,
    ) {
        cancelAutoAdvance()
        val settings = uiState.value.settings
        when (settings.autoNextMode) {
            AutoNextMode.OFF -> {
                speechHelper.speak(spokenFeedback, settings.voiceEnabled)
            }

            AutoNextMode.AFTER_SECONDS -> {
                speechHelper.speak(spokenFeedback, settings.voiceEnabled)
                scheduleSecondsCountdown(settings.autoNextSeconds)
            }

            AutoNextMode.AFTER_SPEECH -> {
                if (!settings.voiceEnabled) {
                    // Fallback to seconds if voice is turned off so child doesn't wait forever
                    scheduleSecondsCountdown(settings.autoNextSeconds.coerceAtLeast(2))
                    return
                }
                quizSession.value = quizSession.value.copy(
                    autoAdvanceWaitingSpeech = true,
                    autoAdvanceRemainingSec = null,
                )
                val started = speechHelper.speak(
                    text = spokenFeedback,
                    enabled = true,
                    onComplete = {
                        viewModelScope.launch {
                            // Wait briefly after voice finishes, pausing if Settings dialog is open
                            delay(650L)
                            while (showSettingsDialog.value) {
                                delay(200L)
                            }
                            val cur = quizSession.value
                            if (cur.lessonNumber == lessonNumber &&
                                cur.questionIndex == questionIndex &&
                                cur.questionAnswered &&
                                cur.autoAdvanceWaitingSpeech &&
                                uiState.value.settings.autoNextMode == AutoNextMode.AFTER_SPEECH
                            ) {
                                quizSession.value = cur.copy(autoAdvanceWaitingSpeech = false)
                                nextQuestion()
                            }
                        }
                    },
                )
                if (!started) {
                    // TTS engine unavailable on device/emulator -> fall back gently to timed advance
                    quizSession.value = quizSession.value.copy(autoAdvanceWaitingSpeech = false)
                    scheduleSecondsCountdown(settings.autoNextSeconds.coerceAtLeast(2))
                }
            }
        }
    }

    private fun scheduleSecondsCountdown(seconds: Int) {
        cancelAutoAdvance()
        val totalSeconds = seconds.coerceIn(MIN_AUTO_NEXT_SECONDS, MAX_AUTO_NEXT_SECONDS)
        autoAdvanceJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                if (showSettingsDialog.value) {
                    delay(200L)
                    continue
                }
                quizSession.value = quizSession.value.copy(
                    autoAdvanceRemainingSec = remaining,
                    autoAdvanceWaitingSpeech = false,
                )
                delay(1_000L)
                remaining--
            }
            quizSession.value = quizSession.value.copy(
                autoAdvanceRemainingSec = null,
                autoAdvanceWaitingSpeech = false,
            )
            nextQuestion()
        }
    }

    private fun cancelAutoAdvance() {
        autoAdvanceJob?.cancel()
        autoAdvanceJob = null
        val cur = quizSession.value
        if (cur.autoAdvanceRemainingSec != null || cur.autoAdvanceWaitingSpeech) {
            quizSession.value = cur.copy(
                autoAdvanceRemainingSec = null,
                autoAdvanceWaitingSpeech = false,
            )
        }
    }

    fun nextQuestion() {
        cancelAutoAdvance()
        val session = quizSession.value
        val lesson = CurriculumRepository.lessonByNumber(session.lessonNumber)
        val nextIdx = session.questionIndex + 1
        if (nextIdx >= lesson.questions.size) {
            finishLesson(session.lessonNumber, session.answersCorrect, lesson.questions.size)
        } else {
            quizSession.value = QuizSessionState(
                lessonNumber = session.lessonNumber,
                questionIndex = nextIdx,
                answersCorrect = session.answersCorrect,
                diamondBurstTick = session.diamondBurstTick,
            )
            speechHelper.speak(lesson.questions[nextIdx].speakText, uiState.value.settings.voiceEnabled)
        }
    }

    fun skipQuestionInTestMode() {
        if (!uiState.value.settings.testModeEnabled) return
        nextQuestion()
    }

    private fun finishLesson(lessonNumber: Int, score: Int, total: Int) {
        viewModelScope.launch {
            val (earnedNew, earnedXu) = repository.recordLessonResult(lessonNumber, score, total)
            val settings = uiState.value.settings
            if (score * 100 >= total * 80) {
                speechHelper.playDiamond(settings.soundEnabled)
                speechHelper.speak("Tuyệt vời! Bé được $score trên $total điểm!", settings.voiceEnabled)
            } else {
                speechHelper.speak("Bé được $score trên $total điểm. Cố thêm chút nữa nhé!", settings.voiceEnabled)
            }
            overlay.value = ActiveOverlay.Result(
                lessonNumber = lessonNumber,
                score = score,
                total = total,
                earnedNewDiamond = earnedNew,
                earnedXu = earnedXu,
            )
        }
    }

    fun addToCart(itemId: String) {
        val item = CurriculumRepository.shopItems.firstOrNull { it.id == itemId } ?: return
        val nextTotal = uiState.value.cartTotalXu + item.priceXu
        if (nextTotal > uiState.value.xuBalance) {
            lastCheckoutMessage.value = "Bé chưa đủ xu cho món này! Chọn món nhẹ hơn nhé."
            speechHelper.playWrong(uiState.value.settings.soundEnabled)
            return
        }
        val current = cart.value.toMutableMap()
        current[itemId] = (current[itemId] ?: 0) + 1
        cart.value = current
        lastCheckoutMessage.value = null
        speechHelper.playCheckoutBeep(uiState.value.settings.soundEnabled)
    }

    fun removeFromCart(itemId: String) {
        val current = cart.value.toMutableMap()
        val qty = (current[itemId] ?: 0) - 1
        if (qty <= 0) current.remove(itemId) else current[itemId] = qty
        cart.value = current
        lastCheckoutMessage.value = null
    }

    fun checkout() {
        val snapshotCart = cart.value
        val total = uiState.value.cartTotalXu
        if (snapshotCart.isEmpty() || total <= 0) return
        viewModelScope.launch {
            val ok = repository.checkoutCart(snapshotCart, total)
            if (ok) {
                cart.value = emptyMap()
                lastCheckoutMessage.value = "Tít tít! Mua xong rồi, quà đã cất vào Phòng quà của bé!"
                speechHelper.playDiamond(uiState.value.settings.soundEnabled)
            } else {
                lastCheckoutMessage.value = "Không đủ xu rồi bé ơi!"
            }
        }
    }

    fun resetAllProgress() {
        cancelAutoAdvance()
        viewModelScope.launch {
            repository.resetAll()
            cart.value = emptyMap()
            overlay.value = ActiveOverlay.None
            currentTab.value = AppTab.MAP
            lastCheckoutMessage.value = null
            showSettingsDialog.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelAutoAdvance()
        musicPlayer.release()
        speechHelper.release()
    }
}
