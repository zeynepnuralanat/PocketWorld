package com.pocketworld.app.ui.common

import android.animation.ObjectAnimator
import android.content.Context
import android.content.res.Resources
import android.graphics.Rect
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.Navigator
import androidx.navigation.fragment.findNavController
import coil.dispose
import coil.load
import com.pocketworld.app.PocketWorldApp
import com.pocketworld.app.data.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

val Int.dp: Int get() = (this * Resources.getSystem().displayMetrics.density).toInt()
val Float.dp: Float get() = this * Resources.getSystem().displayMetrics.density

val Fragment.app: PocketWorldApp get() = requireActivity().application as PocketWorldApp
val Context.app: PocketWorldApp get() = applicationContext as PocketWorldApp

/** Collects the Flow only while the screen is visible. */
fun <T> Fragment.collectWhileStarted(flow: Flow<T>, action: suspend (T) -> Unit) {
    viewLifecycleOwner.lifecycleScope.launch {
        viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            flow.collect { action(it) }
        }
    }
}

/**
 * On a double tap the first tap has already left the screen and the second one would crash,
 * so check the current screen first.
 */
fun Fragment.navigateSafely(actionId: Int, args: Bundle? = null, extras: Navigator.Extras? = null) {
    val nav = findNavController()
    if (nav.currentDestination?.getAction(actionId) != null) nav.navigate(actionId, args, null, extras)
}

/** Same check for going back */
fun Fragment.navigateBackFrom(destinationId: Int) {
    val nav = findNavController()
    if (nav.currentDestination?.id == destinationId) nav.navigateUp()
}

/**
 * Padding for the status and navigation bar. With [ime] the keyboard height is added too,
 * because adjustResize doesn't work with edge-to-edge on Android 15+.
 */
fun View.applySystemBarPadding(top: Boolean = false, bottom: Boolean = false, ime: Boolean = false) {
    val initialTop = paddingTop
    val initialBottom = paddingBottom
    var keyboardWasVisible = false
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val keyboard = if (ime) insets.getInsets(WindowInsetsCompat.Type.ime()).bottom else 0
        val barBottom = if (bottom) bars.bottom else 0
        v.updatePadding(
            top = if (top) initialTop + bars.top else initialTop,
            bottom = initialBottom + maxOf(barBottom, keyboard)
        )
        val keyboardVisible = keyboard > 0
        if (keyboardVisible && !keyboardWasVisible && v is NestedScrollView) {
            v.post { v.revealFocusedChild() }
        }
        keyboardWasVisible = keyboardVisible
        insets
    }
    if (ime && this is NestedScrollView) keepFocusedChildVisible()
}

/** Scrolls to the focused field so the keyboard doesn't cover it. */
fun NestedScrollView.revealFocusedChild() {
    val focused = findFocus() ?: return
    if (focused === this) return
    // Use the whole TextInputLayout if there is one (label + error)
    val target = (focused.parent?.parent as? com.google.android.material.textfield.TextInputLayout) ?: focused
    val rect = Rect()
    target.getDrawingRect(rect)
    offsetDescendantRectToMyCoords(target, rect)
    val margin = 24.dp
    val visibleTop = scrollY + paddingTop
    val visibleBottom = scrollY + height - paddingBottom
    when {
        rect.bottom + margin > visibleBottom -> smoothScrollBy(0, rect.bottom + margin - visibleBottom)
        rect.top - margin < visibleTop -> smoothScrollBy(0, rect.top - margin - visibleTop)
    }
}

fun NestedScrollView.keepFocusedChildVisible() {
    val scroll = this
    val listener = ViewTreeObserver.OnGlobalFocusChangeListener { _, newFocus ->
        if (newFocus != null && newFocus !== scroll && scroll.isAncestorOf(newFocus)) {
            scroll.postDelayed({ scroll.revealFocusedChild() }, 120)
        }
    }
    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = v.viewTreeObserver.addOnGlobalFocusChangeListener(listener)
        override fun onViewDetachedFromWindow(v: View) = v.viewTreeObserver.removeOnGlobalFocusChangeListener(listener)
    })
    if (isAttachedToWindow) viewTreeObserver.addOnGlobalFocusChangeListener(listener)
}

private fun ViewGroup.isAncestorOf(view: View): Boolean {
    var p = view.parent
    while (p != null) {
        if (p === this) return true
        p = p.parent
    }
    return false
}

/** For recycled rows */
fun View.resetAnimationState() {
    animate().cancel()
    alpha = 1f
    translationY = 0f
    scaleX = 1f
    scaleY = 1f
}

fun View.applySystemBarMargin(top: Boolean = false, bottom: Boolean = false) {
    val lp = layoutParams as? ViewGroup.MarginLayoutParams ?: return
    val initialTop = lp.topMargin
    val initialBottom = lp.bottomMargin
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        v.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            if (top) topMargin = initialTop + bars.top
            if (bottom) bottomMargin = initialBottom + bars.bottom
        }
        insets
    }
}

fun View.shake() {
    ObjectAnimator.ofFloat(this, View.TRANSLATION_X, 0f, 18f, -16f, 12f, -8f, 4f, 0f).apply {
        duration = 420
        start()
    }
    performHapticFeedback(HapticFeedbackConstants.REJECT)
}

fun View.pop() {
    animate().cancel()
    scaleX = 0.7f
    scaleY = 0.7f
    animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(OvershootInterpolator(3f)).start()
    performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
}

fun View.riseIn(delay: Long = 0, distance: Float = 40f.dp) {
    alpha = 0f
    translationY = distance
    animate().alpha(1f).translationY(0f)
        .setStartDelay(delay)
        .setDuration(520)
        .setInterpolator(android.view.animation.PathInterpolator(0.2f, 0.9f, 0.25f, 1f))
        .start()
}

/** Shows the photo, or the generated poster if there is none. */
fun ImageView.loadPlaceImage(uri: String?, category: Category, seed: Long) {
    val poster = PosterDrawable(context, category, seed)
    if (uri.isNullOrBlank()) {
        dispose() // cancel the photo of the previous place
        setImageDrawable(poster)
    } else {
        load(uri) {
            crossfade(250)
            placeholder(poster)
            error(poster)
        }
    }
}

/** Hides the cover when the map is drawn, or after a short wait if it never loads. */
fun com.google.android.gms.maps.GoogleMap.revealWhenLoaded(cover: View) {
    var done = false
    val reveal = Runnable {
        if (done) return@Runnable
        done = true
        cover.animate().alpha(0f).setDuration(220).withEndAction { cover.visibility = View.GONE }.start()
    }
    setOnMapLoadedCallback { cover.post(reveal) }
    cover.postDelayed(reveal, 2_500)
}
