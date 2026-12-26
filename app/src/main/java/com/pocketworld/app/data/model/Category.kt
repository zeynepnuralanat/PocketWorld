package com.pocketworld.app.data.model

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.pocketworld.app.R

/** Saved in the database by name (e.g. "CAFE"). [isEvent] categories have a date and countdown. */
enum class Category(
    @StringRes val titleRes: Int,
    @DrawableRes val iconRes: Int,
    @ColorRes val colorRes: Int,
    val isEvent: Boolean = false
) {
    CAFE(R.string.cat_cafe, R.drawable.ic_local_cafe, R.color.cat_cafe),
    WORK(R.string.cat_work, R.drawable.ic_desk, R.color.cat_work),
    FOOD(R.string.cat_food, R.drawable.ic_restaurant, R.color.cat_food),
    NATURE(R.string.cat_nature, R.drawable.ic_park, R.color.cat_nature),
    HISTORY(R.string.cat_history, R.drawable.ic_account_balance, R.color.cat_history),
    CONCERT(R.string.cat_concert, R.drawable.ic_music_note, R.color.cat_concert, isEvent = true),
    EXHIBITION(R.string.cat_exhibition, R.drawable.ic_palette, R.color.cat_exhibition, isEvent = true);

    companion object {
        /** CAFE if the value is unknown */
        fun from(value: String?): Category = entries.firstOrNull { it.name == value } ?: CAFE
    }
}
