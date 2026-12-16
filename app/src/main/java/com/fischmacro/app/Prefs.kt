package com.fischmacro.app

import android.content.Context
import android.content.SharedPreferences

/** What the macro does with a fish of a given rarity. */
enum class RarityAction(val label: String) { DEFAULT("Default"), PLAY("Play"), SKIP("Skip") }

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(c: Context) {
        if (!::sp.isInitialized) sp = c.applicationContext.getSharedPreferences("fisch_macro", Context.MODE_PRIVATE)
    }

    private fun b(k: String, d: Boolean) = sp.getBoolean(k, d)
    private fun setB(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()

    var cameraMode: Boolean
        get() = b("camera", true)
        set(v) = setB("camera", v)
    var autoShake: Boolean
        get() = b("shake", true)
        set(v) = setB("shake", v)
    var autoReel: Boolean
        get() = b("reel", true)
        set(v) = setB("reel", v)
    var autoCast: Boolean
        get() = b("cast", true)
        set(v) = setB("cast", v)
    var autoEquip: Boolean
        get() = b("equip", true)
        set(v) = setB("equip", v)
    var autoHideUi: Boolean
        get() = b("hide_ui", true)
        set(v) = setB("hide_ui", v)
    var ignoreMinigames: Boolean
        get() = b("ignore_mg", false)
        set(v) = setB("ignore_mg", v)
    var castJitter: Boolean
        get() = b("jitter", true)
        set(v) = setB("jitter", v)
    var rodAuto: Boolean
        get() = b("rod_auto", true)
        set(v) = setB("rod_auto", v)
    var seenGuide: Boolean
        get() = b("seen_guide", false)
        set(v) = setB("seen_guide", v)

    /** How long the cast is held, in milliseconds (the cast power bar fills while held). */
    var castHoldMs: Int
        get() = sp.getInt("cast_ms", 800)
        set(v) = sp.edit().putInt("cast_ms", v.coerceIn(100, 2500)).apply()

    /** Wait after releasing the cast before the shake phase starts. */
    var castSettleMs: Int
        get() = sp.getInt("settle_ms", 1200)
        set(v) = sp.edit().putInt("settle_ms", v.coerceIn(300, 5000)).apply()

    var rodId: String
        get() = sp.getString("rod_id", "default") ?: "default"
        set(v) = sp.edit().putString("rod_id", v).apply()

    fun rarityAction(r: Rarity): RarityAction =
        runCatching { RarityAction.valueOf(sp.getString("rar_" + r.name, "DEFAULT")!!) }.getOrDefault(RarityAction.DEFAULT)

    fun setRarityAction(r: Rarity, a: RarityAction) = sp.edit().putString("rar_" + r.name, a.name).apply()

    /** Resolves "Default" using the global "Ignore rod minigames" switch. */
    fun shouldPlay(r: Rarity): Boolean = when (rarityAction(r)) {
        RarityAction.PLAY -> true
        RarityAction.SKIP -> false
        RarityAction.DEFAULT -> !ignoreMinigames
    }
}
