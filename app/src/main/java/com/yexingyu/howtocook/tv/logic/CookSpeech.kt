package com.yexingyu.howtocook.tv.logic

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * 做法语音播报状态：
 * - [IDLE]：未启动 / 已 [CookSpeech.shutdown]；
 * - [INITIALIZING]：TextToSpeech 引擎初始化中（此时 [CookSpeech.speak] 只记下最后一句，就绪后补播）；
 * - [READY]：中文语言可用，可以播报；
 * - [UNAVAILABLE]：初始化失败、设备没有 TTS 引擎、或中文语言不可用 —— 静默降级，所有调用都只是空转，不崩。
 */
enum class CookSpeechState { IDLE, INITIALIZING, READY, UNAVAILABLE }

/**
 * 语音播报的纯逻辑部分（无 Android 依赖，JVM 单测直接覆盖）：
 * - [sanitize]：把步骤文本洗成适合朗读的纯文本（去 Markdown / HTML / 链接图片 / 零宽字符，压空白，限长）；
 * - [localeChain]：语言回退链 —— 先 [Locale.SIMPLIFIED_CHINESE]，不可用再回退 [Locale.CHINESE]；
 * - [isLanguageSupported]：判断 `TextToSpeech.setLanguage(...)` 的返回值是否可用。
 */
object CookSpeechPolicy {

    /** 单次朗读文本上限（超出截断，避免一口气念完一整篇）。 */
    const val MAX_SPEAK_CHARS = 400

    /** 中文语言回退链：简体中文 → 泛中文。 */
    val localeChain: List<Locale> = listOf(Locale.SIMPLIFIED_CHINESE, Locale.CHINESE)

    private val HTML_TAG = Regex("<[^<>]{1,80}>")
    private val IMAGE = Regex("!\\[[^\\]]*\\]\\([^)]*\\)")
    private val LINK = Regex("\\[([^\\]]*)\\]\\([^)]*\\)")
    private val MARKDOWN = Regex("[`*_#>~|\\\\]+")
    private val ZERO_WIDTH = Regex("[\\u200B-\\u200D\\uFEFF]")
    private val WHITESPACE = Regex("\\s+")

    /** 清洗成可朗读文本；空 / 全空白返回空串（调用方据此跳过播报）。 */
    fun sanitize(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw
        text = IMAGE.replace(text, " ")
        text = LINK.replace(text, "$1")
        text = HTML_TAG.replace(text, " ")
        text = ZERO_WIDTH.replace(text, "")
        text = MARKDOWN.replace(text, " ")
        text = WHITESPACE.replace(text, " ").trim()
        if (text.length > MAX_SPEAK_CHARS) {
            text = text.substring(0, MAX_SPEAK_CHARS).trimEnd()
        }
        return text
    }

    /**
     * `TextToSpeech.setLanguage` 的返回值是否算可用：
     * ≥ 0 可用（LANG_AVAILABLE=0 / LANG_COUNTRY_AVAILABLE=1 / LANG_COUNTRY_VAR_AVAILABLE=2）；
     * -1（LANG_MISSING_DATA / ERROR）、-2（LANG_NOT_SUPPORTED）不可用。
     */
    fun isLanguageSupported(setLanguageResult: Int): Boolean = setLanguageResult >= 0

    /** 给定引擎可用语言列表时的回退选择：优先简体中文，其次任意中文，都没有返回 null（→ 降级）。 */
    fun chooseLocale(available: List<Locale>): Locale? {
        for (wanted in localeChain) {
            if (available.any { it.language == wanted.language && it.country == wanted.country }) return wanted
        }
        return available.firstOrNull { it.language == Locale.CHINESE.language }
    }
}

/**
 * 0.4.0 做法语音播报封装（Android `TextToSpeech`），停在 logic 层，Activity 只负责持有与开关。
 *
 * 约定：
 * - 不新增权限、不联网：只用系统离线 TTS 引擎；
 * - [Locale.SIMPLIFIED_CHINESE] 不可用时回退 [Locale.CHINESE]；两者都不支持，或引擎初始化失败 / 设备无 TTS 引擎
 *   → 状态置 [CookSpeechState.UNAVAILABLE]，之后 [speak] 直接返回 UNAVAILABLE，静默降级、绝不抛异常；
 * - [speak] 内部先走 [CookSpeechPolicy.sanitize]，空文本不播；
 * - 开关是否打开由调用方读 [com.yexingyu.howtocook.tv.data.UserStore.speakEnabled]（默认关）决定，本类不持久化；
 * - 生命周期：随调用方创建与 [shutdown]（Activity onDestroy 调），重复 [shutdown] 安全。
 *
 * 用法：
 * ```
 * val speech = CookSpeech(this)
 * speech.speak(stepText)        // 初始化中就绪后补播；READY 立即播；无法播报返回 UNAVAILABLE
 * speech.stop()                  // 翻页 / 退出做饭模式时停
 * speech.shutdown()              // onDestroy
 * ```
 */
class CookSpeech(
    context: Context,
    private val onStateChanged: ((CookSpeechState) -> Unit)? = null,
) {
    private val lock = Any()
    private var engine: TextToSpeech? = null
    private var state: CookSpeechState = CookSpeechState.IDLE
    private var pendingText: String? = null
    private var released: Boolean = false
    private var earlyInitStatus: Int? = null

    init {
        val appContext = context.applicationContext ?: context
        synchronized(lock) { state = CookSpeechState.INITIALIZING }
        val created = runCatching {
            TextToSpeech(appContext) { status -> onEngineInit(status) }
        }.getOrNull()
        if (created == null) {
            synchronized(lock) {
                engine = null
                state = CookSpeechState.UNAVAILABLE
            }
            notifyState(CookSpeechState.UNAVAILABLE)
        } else {
            var early: Int? = null
            var shouldShutdown = false
            synchronized(lock) {
                if (released) {
                    shouldShutdown = true
                } else {
                    engine = created
                    early = earlyInitStatus
                    earlyInitStatus = null
                }
            }
            if (shouldShutdown) {
                runCatching { created.shutdown() }
            } else if (early != null) {
                applyInit(early)
            }
        }
    }

    /** 当前状态（线程安全）。 */
    fun state(): CookSpeechState = synchronized(lock) { state }

    fun isReady(): Boolean = state() == CookSpeechState.READY

    /**
     * 朗读一段文本（内部先清洗；空文本不播、不改状态）。
     *
     * @return 调用后的状态：[CookSpeechState.READY] 已提交给引擎；[CookSpeechState.INITIALIZING] 引擎还没就绪，
     * 已记下这句（就绪后补播一次）；[CookSpeechState.UNAVAILABLE] 降级不播。
     */
    fun speak(text: String): CookSpeechState {
        val clean = CookSpeechPolicy.sanitize(text)
        if (clean.isEmpty()) return state()
        var outcome: CookSpeechState = CookSpeechState.UNAVAILABLE
        var engineNow: TextToSpeech? = null
        synchronized(lock) {
            val tts = engine
            if (released || tts == null) {
                outcome = CookSpeechState.UNAVAILABLE
            } else {
                when (state) {
                    CookSpeechState.READY -> {
                        engineNow = tts
                        outcome = CookSpeechState.READY
                    }
                    CookSpeechState.UNAVAILABLE -> outcome = CookSpeechState.UNAVAILABLE
                    // INITIALIZING / IDLE：记下最后一句，就绪后补播
                    else -> {
                        pendingText = clean
                        outcome = state
                    }
                }
            }
        }
        val target = engineNow ?: return outcome
        return if (submit(target, clean)) CookSpeechState.READY else degrade()
    }

    /** 立即停止当前播报（不改变引擎状态）。 */
    fun stop() {
        val tts = synchronized(lock) { engine }
        runCatching { tts?.stop() }
    }

    /** 释放引擎（调用方 onDestroy 时调）；之后 [speak] 返回 UNAVAILABLE，不崩。 */
    fun shutdown() {
        val tts: TextToSpeech?
        synchronized(lock) {
            released = true
            pendingText = null
            tts = engine
            engine = null
            state = CookSpeechState.IDLE
        }
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
    }

    /** TextToSpeech 的初始化回调（可能在构造期间就回来，先暂存 [earlyInitStatus]）。 */
    private fun onEngineInit(status: Int) {
        synchronized(lock) {
            if (released) return
            if (engine == null) {
                earlyInitStatus = status
                return
            }
        }
        applyInit(status)
    }

    private fun applyInit(status: Int) {
        var changedTo: CookSpeechState = CookSpeechState.UNAVAILABLE
        var pending: String? = null
        synchronized(lock) {
            if (released) return
            val tts = engine
            if (status == TextToSpeech.SUCCESS && tts != null && applyLanguage(tts)) {
                runCatching { tts.setSpeechRate(SPEECH_RATE) }
                state = CookSpeechState.READY
                pending = pendingText
                pendingText = null
                changedTo = CookSpeechState.READY
            } else {
                state = CookSpeechState.UNAVAILABLE
                pendingText = null
                changedTo = CookSpeechState.UNAVAILABLE
            }
        }
        notifyState(changedTo)
        if (pending != null) {
            val tts = synchronized(lock) { if (released) null else engine }
            if (tts != null && !submit(tts, pending)) degrade()
        }
    }

    /** 先简体中文，不可用回退泛中文；都不支持返回 false（→ UNAVAILABLE）。 */
    private fun applyLanguage(tts: TextToSpeech): Boolean {
        for (locale in CookSpeechPolicy.localeChain) {
            val result = runCatching { tts.setLanguage(locale) }.getOrDefault(Int.MIN_VALUE)
            if (CookSpeechPolicy.isLanguageSupported(result)) return true
        }
        return false
    }

    private fun submit(tts: TextToSpeech, text: String): Boolean = runCatching {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID) == TextToSpeech.SUCCESS
    }.getOrDefault(false)

    private fun degrade(): CookSpeechState {
        synchronized(lock) {
            state = CookSpeechState.UNAVAILABLE
            pendingText = null
        }
        notifyState(CookSpeechState.UNAVAILABLE)
        return CookSpeechState.UNAVAILABLE
    }

    private fun notifyState(newState: CookSpeechState) {
        runCatching { onStateChanged?.invoke(newState) }
    }

    companion object {
        /** 做饭场景语速（略慢于默认 1.0）。 */
        const val SPEECH_RATE = 0.95f

        private const val UTTERANCE_ID = "howtocook-cook-step"
    }
}
