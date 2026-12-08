package com.ptoubekis.musicplayer

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

sealed interface UiText {
    fun asString(context: Context): String
}

class StringResource(
    @StringRes val resId: Int,
    vararg val args: Any
) : UiText {
    override fun asString(context: Context): String {
        return context.getString(resId, *args)
    }
}

class QuantityStringResource(
    @PluralsRes val resId: Int,
    val quantity: Int,
    vararg val args: Any
) : UiText {
    override fun asString(context: Context): String {
        return context.resources.getQuantityString(resId, quantity, *args)
    }
}
