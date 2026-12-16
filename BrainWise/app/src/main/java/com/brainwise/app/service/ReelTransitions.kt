package com.brainwise.app.service

import com.brainwise.app.data.Platform
import kotlin.math.abs

/**
 * How a platform's move to the next short video is confirmed. Kept free of Android classes so
 * the rules can be unit-tested on the JVM.
 */
enum class TransitionStrategy {
    /**
     * Instagram Reels. The full-screen pager reports scroll distance (Android 9+) and/or which
     * item is on screen in its scroll events.
     */
    SCROLL_METADATA,

    /**
     * YouTube Shorts, Facebook Reels, Snapchat Spotlight. Their scroll events can't be relied on
     * (distance and item positions are missing or lost when Android merges fast events), so the
     * screen itself is read: which page of the full-screen pager is fully on screen. A different
     * page settling on screen is the transition.
     */
    PAGE_IDENTITY,
}

object PlatformRules {
    fun strategy(p: Platform): TransitionStrategy =
        if (p == Platform.INSTAGRAM) TransitionStrategy.SCROLL_METADATA else TransitionStrategy.PAGE_IDENTITY

    /** View-id fragments of each platform's full-screen pager, preferred over any other scrollable. */
    fun pagerKeys(p: Platform): List<String> = when (p) {
        Platform.INSTAGRAM -> listOf("clips_viewer")
        Platform.YOUTUBE -> listOf("reel_recycler")
        Platform.FACEBOOK -> listOf("reels_viewer", "reel_viewer", "fb_reels")
        Platform.SNAPCHAT -> listOf("spotlight")
    }
}

object ReelGeometry {
    /** A full-screen player: (almost) the whole width and most of the height of the app window. */
    fun fillsWindow(w: Int, h: Int, winW: Int, winH: Int): Boolean =
        winW > 0 && winH > 0 && w >= winW * 0.9f && h >= winH * 0.7f

    /**
     * A page that has settled: it covers nearly all of the pager. Mid-swipe, two pages share the
     * pager (each is clipped), so neither qualifies and no decision is made.
     */
    fun isSettledPage(w: Int, h: Int, pagerW: Int, pagerH: Int): Boolean =
        pagerW > 0 && pagerH > 0 && w >= pagerW * 0.9f && h >= pagerH * 0.9f
}

/** Instagram rules, unchanged from the version that counts correctly. */
class ScrollTransitionTracker {
    private var lastIndex = -1
    private var swipeAcc = 0

    fun reset() {
        lastIndex = -1
        swipeAcc = 0
    }

    /**
     * One scroll event from the full-screen pager. [dy] is the scroll distance, 0 when the app or
     * Android version doesn't report it; [from]/[to] are the visible item positions, -1 when
     * unknown. Returns true for a confirmed move to another video.
     */
    fun onPagerScroll(pagerHeight: Int, dy: Int, from: Int, to: Int): Boolean {
        val haveIdx = from >= 0 && to >= 0
        swipeAcc += dy
        if (dy != 0 && abs(swipeAcc) >= pagerHeight * 0.8f) {
            swipeAcc = 0
            // Point the index tracker at the destination so the settle event of this same
            // swipe is not counted a second time.
            if (haveIdx) lastIndex = if (dy > 0) to else from
            return true
        }
        if (!haveIdx) return false
        if (lastIndex == -1) {
            lastIndex = from // first pager event of the session: remember where we start
            return false
        }
        if (from == to && from != lastIndex) {
            lastIndex = from
            swipeAcc = 0
            return true
        }
        return false
    }
}

/** YouTube / Facebook / Snapchat rules: count when a different page settles full-screen. */
class PageTransitionTracker {
    companion object {
        /** Keys at or above this are view identities; below are list positions reported by the app. */
        const val IDENTITY_FLAG = 1L shl 40

        fun positionKey(row: Int): Long = row.toLong()
        fun identityKey(hash: Int): Long = IDENTITY_FLAG or (hash.toLong() and 0xffffffffL)
    }

    private var current: Long? = null
    private var scrolled = false

    fun reset() {
        current = null
        scrolled = false
    }

    /** The app reported a scroll while the player was open. */
    fun onScroll() {
        scrolled = true
    }

    /**
     * [key] identifies the page fully on screen, or null when none is (mid-swipe, player
     * covered, tree unreadable). Null never changes anything. The first page seen in a session
     * is only remembered. Returns true when a different page has settled.
     *
     * A list position change is proof on its own. A view-identity change also needs a scroll
     * since the last settled page: apps can swap in a new view for the same video (a like or
     * subscribe refresh) without any swipe, and that must not count.
     */
    fun onSettledPage(key: Long?): Boolean {
        if (key == null) return false
        val prev = current
        if (prev == null) { current = key; scrolled = false; return false }
        if (prev == key) { scrolled = false; return false }
        val positional = prev < IDENTITY_FLAG && key < IDENTITY_FLAG
        val confirmed = positional || scrolled
        current = key
        scrolled = false
        return confirmed
    }
}
