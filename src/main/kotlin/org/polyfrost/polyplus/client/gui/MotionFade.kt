@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import org.polyfrost.design.ui.ExperimentalDesignUiApi
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import org.polyfrost.design.ui.a11y.Motion

internal fun <T> fadeSpec(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> = if (Motion.reduced) tween(Motion.standard) else spec

internal fun motionDistance(distance: Float): Float = if (Motion.reduced) 0f else distance
