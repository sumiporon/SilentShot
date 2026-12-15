package com.silentshot.app

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val NAME = "silentshot_prefs"
    const val KEY_SHOW_BUTTON = "show_button"
    const val KEY_ALPHA_PERCENT = "alpha_percent"
    const val KEY_SIZE_DP = "size_dp"
    const val KEY_POS_X = "pos_x"
    const val KEY_POS_Y = "pos_y"

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun isShowButton(context: Context): Boolean =
        get(context).getBoolean(KEY_SHOW_BUTTON, true)

    fun setShowButton(context: Context, show: Boolean) {
        get(context).edit().putBoolean(KEY_SHOW_BUTTON, show).apply()
    }

    fun getAlphaPercent(context: Context): Int =
        get(context).getInt(KEY_ALPHA_PERCENT, 75).coerceIn(20, 100)

    fun setAlphaPercent(context: Context, percent: Int) {
        get(context).edit().putInt(KEY_ALPHA_PERCENT, percent.coerceIn(20, 100)).apply()
    }

    fun getSizeDp(context: Context): Int =
        get(context).getInt(KEY_SIZE_DP, 48).coerceIn(36, 72)

    fun setSizeDp(context: Context, dp: Int) {
        get(context).edit().putInt(KEY_SIZE_DP, dp.coerceIn(36, 72)).apply()
    }

    fun getPosX(context: Context, defaultX: Int): Int =
        get(context).getInt(KEY_POS_X, defaultX)

    fun getPosY(context: Context, defaultY: Int): Int =
        get(context).getInt(KEY_POS_Y, defaultY)

    fun setPosition(context: Context, x: Int, y: Int) {
        get(context).edit().putInt(KEY_POS_X, x).putInt(KEY_POS_Y, y).apply()
    }
}
