package com.brainwise.app.service

import com.brainwise.app.data.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for the counting rules. They feed the trackers the same numbers the
 * accessibility service reads from the screen, for each platform's strategy.
 */
class ReelTransitionsTest {
    private val h = 2200 // full-screen pager height in px

    // ---------------------------------------------------------------- strategy per platform

    @Test fun strategies() {
        assertEquals(TransitionStrategy.SCROLL_METADATA, PlatformRules.strategy(Platform.INSTAGRAM))
        assertEquals(TransitionStrategy.PAGE_IDENTITY, PlatformRules.strategy(Platform.YOUTUBE))
        assertEquals(TransitionStrategy.PAGE_IDENTITY, PlatformRules.strategy(Platform.FACEBOOK))
        assertEquals(TransitionStrategy.PAGE_IDENTITY, PlatformRules.strategy(Platform.SNAPCHAT))
    }

    // ---------------------------------------------------------------- geometry

    @Test fun feedPreviewIsNotFullScreen() {
        assertFalse(ReelGeometry.fillsWindow(1080, 1350, 1080, 2400)) // 4:5 reel in the feed
        assertTrue(ReelGeometry.fillsWindow(1080, 2200, 1080, 2400))  // full-screen player
    }

    @Test fun midSwipePagesAreNotSettled() {
        assertFalse(ReelGeometry.isSettledPage(1080, 1320, 1080, h)) // 60 % of the pager
        assertFalse(ReelGeometry.isSettledPage(1080, 880, 1080, h))  // 40 %
        assertTrue(ReelGeometry.isSettledPage(1080, h, 1080, h))
    }

    // ---------------------------------------------------------------- Instagram (scroll metadata)

    @Test fun instagram_fullSwipeWithDistance_countsOnceIncludingSettleEvent() {
        val t = ScrollTransitionTracker()
        var n = 0
        for (dy in listOf(500, 700, 700, 300)) if (t.onPagerScroll(h, dy, 3, 4)) n++
        if (t.onPagerScroll(h, 0, 4, 4)) n++ // settle event of the same swipe
        assertEquals(1, n)
    }

    @Test fun instagram_partialSwipeSnapsBack_noCount() {
        val t = ScrollTransitionTracker()
        var n = 0
        for (dy in listOf(400, 300, -300, -400)) if (t.onPagerScroll(h, dy, 3, 4)) n++
        if (t.onPagerScroll(h, 0, 3, 3)) n++
        assertEquals(0, n)
    }

    @Test fun instagram_indexOnly_dragThenSettle_countsOnce() {
        val t = ScrollTransitionTracker()
        assertFalse(t.onPagerScroll(h, 0, 3, 4)) // baseline: starting reel 3
        assertTrue(t.onPagerScroll(h, 0, 4, 4))  // settled on 4
        assertFalse(t.onPagerScroll(h, 0, 4, 4)) // repeated settle event
    }

    @Test fun instagram_noMetadata_neverCounts() {
        val t = ScrollTransitionTracker()
        repeat(20) { assertFalse(t.onPagerScroll(h, 0, -1, -1)) }
    }

    @Test fun instagram_resetStartsFresh() {
        val t = ScrollTransitionTracker()
        t.onPagerScroll(h, 0, 3, 4)
        t.reset()
        assertFalse(t.onPagerScroll(h, 0, 7, 7)) // first event after reset is a baseline
    }

    // ---------------------------------------------------------------- YouTube Shorts (page identity)

    @Test fun youtubeShorts_openingThePlayer_doesNotCount() {
        val t = PageTransitionTracker()
        assertFalse(t.onSettledPage(PageTransitionTracker.positionKey(0)))
    }

    @Test fun youtubeShorts_swipeToNextShort_countsOnce() {
        val t = PageTransitionTracker()
        t.onSettledPage(PageTransitionTracker.positionKey(0))
        t.onScroll()
        assertFalse(t.onSettledPage(null)) // mid-swipe: no page settled
        assertTrue(t.onSettledPage(PageTransitionTracker.positionKey(1)))
        assertFalse(t.onSettledPage(PageTransitionTracker.positionKey(1))) // delayed settle re-check
    }

    @Test fun youtubeShorts_loopingIdle2xComments_neverCount() {
        val t = PageTransitionTracker()
        val k = PageTransitionTracker.positionKey(5)
        t.onSettledPage(k)
        // Looping, 2x speed and doing nothing: the same page stays settled.
        repeat(50) { assertFalse(t.onSettledPage(k)) }
        // Scrolling the comments sheet sends scroll events but the video page doesn't change.
        repeat(5) { t.onScroll(); assertFalse(t.onSettledPage(k)) }
    }

    @Test fun youtubeShorts_partialSwipeSnapsBack_noCount() {
        val t = PageTransitionTracker()
        val k = PageTransitionTracker.positionKey(2)
        t.onSettledPage(k)
        t.onScroll()
        assertFalse(t.onSettledPage(null))
        assertFalse(t.onSettledPage(k))
    }

    @Test fun youtubeShorts_backToPreviousShort_counts() {
        val t = PageTransitionTracker()
        t.onSettledPage(PageTransitionTracker.positionKey(4))
        assertTrue(t.onSettledPage(PageTransitionTracker.positionKey(3)))
    }

    // ---------------------------------------------------------------- Facebook Reels (page identity, view fallback)

    @Test fun facebookReels_newPageViewAfterSwipe_counts() {
        val t = PageTransitionTracker()
        t.onSettledPage(PageTransitionTracker.identityKey(0x1111))
        t.onScroll()
        assertTrue(t.onSettledPage(PageTransitionTracker.identityKey(0x2222)))
    }

    @Test fun facebookReels_viewSwappedWithoutSwipe_noCount() {
        val t = PageTransitionTracker()
        t.onSettledPage(PageTransitionTracker.identityKey(0x1111))
        // e.g. a like-count refresh rebinds the same video into another view; no scroll happened
        assertFalse(t.onSettledPage(PageTransitionTracker.identityKey(0x3333)))
        // and that new view is the baseline from now on
        assertFalse(t.onSettledPage(PageTransitionTracker.identityKey(0x3333)))
    }

    @Test fun facebookReels_commentScrollThenSamePage_doesNotArmALaterRebind() {
        val t = PageTransitionTracker()
        t.onSettledPage(PageTransitionTracker.identityKey(0x1111))
        t.onScroll()                                                         // comments scrolled
        assertFalse(t.onSettledPage(PageTransitionTracker.identityKey(0x1111))) // same page seen
        assertFalse(t.onSettledPage(PageTransitionTracker.identityKey(0x4444))) // later rebind
    }

    // ---------------------------------------------------------------- Snapchat Spotlight (page identity)

    @Test fun snapchatSpotlight_twoSwipes_countTwice() {
        val t = PageTransitionTracker()
        var n = 0
        t.onSettledPage(PageTransitionTracker.identityKey(0xA))
        t.onScroll(); t.onSettledPage(null); if (t.onSettledPage(PageTransitionTracker.identityKey(0xB))) n++
        t.onScroll(); t.onSettledPage(null); if (t.onSettledPage(PageTransitionTracker.identityKey(0xC))) n++
        assertEquals(2, n)
    }

    @Test fun snapchatSpotlight_unreadableScreen_neverCounts() {
        val t = PageTransitionTracker()
        repeat(20) { t.onScroll(); assertFalse(t.onSettledPage(null)) }
    }

    @Test fun pageTracker_resetStartsFresh() {
        val t = PageTransitionTracker()
        t.onSettledPage(PageTransitionTracker.positionKey(1))
        t.reset()
        assertFalse(t.onSettledPage(PageTransitionTracker.positionKey(9)))
    }
}
