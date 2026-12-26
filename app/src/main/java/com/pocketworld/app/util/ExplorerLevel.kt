package com.pocketworld.app.util

import androidx.annotation.StringRes
import com.pocketworld.app.R

/**
 * Level of a user, based on the number of visited places.
 * [progress] is 0-100, [remaining] is the visits left for the next level (0 = max level).
 */
data class ExplorerLevel(@StringRes val titleRes: Int, val progress: Int, val remaining: Int, val index: Int) {

    companion object {
        private val THRESHOLDS = listOf(0, 3, 8, 15)
        private val TITLES = listOf(R.string.level_1, R.string.level_2, R.string.level_3, R.string.level_4)

        fun forVisits(visits: Int): ExplorerLevel {
            val index = THRESHOLDS.indexOfLast { visits >= it }.coerceAtLeast(0)
            if (index == THRESHOLDS.lastIndex) return ExplorerLevel(TITLES[index], 100, 0, index)
            val start = THRESHOLDS[index]
            val next = THRESHOLDS[index + 1]
            return ExplorerLevel(TITLES[index], (visits - start) * 100 / (next - start), next - visits, index)
        }
    }
}
