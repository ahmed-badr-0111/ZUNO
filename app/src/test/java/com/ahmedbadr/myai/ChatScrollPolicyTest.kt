package com.ahmedbadr.myai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatScrollPolicyTest {
    @Test
    fun welcomeEmptyStateIsShownOnlyForAnIdleBlankUnselectedChat() {
        assertTrue(shouldShowWelcomeEmptyState(0, null, "", isSending = false))

        assertFalse(shouldShowWelcomeEmptyState(0, null, "", isSending = true))
        assertFalse(shouldShowWelcomeEmptyState(0, null, "First token", isSending = false))
        assertFalse(shouldShowWelcomeEmptyState(1, null, "", isSending = false))
        assertFalse(shouldShowWelcomeEmptyState(0, "conversation-1", "", isSending = false))
    }

    @Test
    fun totalItemCountAndBottomIndexAccountForWelcomeMessagesAndStreaming() {
        assertEquals(0, chatTotalLazyItemCount(0, showWelcome = false, showStreaming = false))
        assertEquals(null, resolveChatBottomItemIndex(0, showWelcome = false, showStreaming = false))

        assertEquals(1, chatTotalLazyItemCount(0, showWelcome = false, showStreaming = true))
        assertEquals(0, resolveChatBottomItemIndex(0, showWelcome = false, showStreaming = true))

        assertEquals(6, chatTotalLazyItemCount(5, showWelcome = false, showStreaming = true))
        assertEquals(5, resolveChatBottomItemIndex(5, showWelcome = false, showStreaming = true))

        assertEquals(5, chatTotalLazyItemCount(5, showWelcome = false, showStreaming = false))
        assertEquals(4, resolveChatBottomItemIndex(5, showWelcome = false, showStreaming = false))
    }

    @Test
    fun negativeMessageCountIsClampedWhenCalculatingTotalItems() {
        assertEquals(2, chatTotalLazyItemCount(-3, showWelcome = true, showStreaming = true))
        assertEquals(1, resolveChatBottomItemIndex(-3, showWelcome = true, showStreaming = false))
    }

    @Test
    fun autoFollowRequiresStreamingAndEveryFollowGuardToAllowIt() {
        assertTrue(
            shouldAutoFollowStreaming(
                isStreamingOrSending = true,
                autoFollowEnabled = true,
                inChatSearchOpen = false,
                hasPendingJump = false,
                hasHighlightedMessage = false
            )
        )

        assertFalse(
            shouldAutoFollowStreaming(
                isStreamingOrSending = false,
                autoFollowEnabled = true,
                inChatSearchOpen = false,
                hasPendingJump = false,
                hasHighlightedMessage = false
            )
        )
        assertFalse(
            shouldAutoFollowStreaming(
                isStreamingOrSending = true,
                autoFollowEnabled = false,
                inChatSearchOpen = false,
                hasPendingJump = false,
                hasHighlightedMessage = false
            )
        )
        assertFalse(
            shouldAutoFollowStreaming(
                isStreamingOrSending = true,
                autoFollowEnabled = true,
                inChatSearchOpen = true,
                hasPendingJump = false,
                hasHighlightedMessage = false
            )
        )
        assertFalse(
            shouldAutoFollowStreaming(
                isStreamingOrSending = true,
                autoFollowEnabled = true,
                inChatSearchOpen = false,
                hasPendingJump = true,
                hasHighlightedMessage = false
            )
        )
        assertFalse(
            shouldAutoFollowStreaming(
                isStreamingOrSending = true,
                autoFollowEnabled = true,
                inChatSearchOpen = false,
                hasPendingJump = false,
                hasHighlightedMessage = true
            )
        )
    }

    @Test
    fun jumpToBottomButtonTracksItemsBelowViewportAndMeaningfulLastItemOverflow() {
        assertFalse(
            shouldShowJumpToBottomButton(
                totalItemCount = 5,
                canScrollForward = false,
                lastVisibleItemIndex = 4
            )
        )
        assertTrue(
            shouldShowJumpToBottomButton(
                totalItemCount = 5,
                canScrollForward = true,
                lastVisibleItemIndex = 2
            )
        )
        assertFalse(
            shouldShowJumpToBottomButton(
                totalItemCount = 5,
                canScrollForward = true,
                lastVisibleItemIndex = 4,
                lastItemOverflowPx = 40
            )
        )
        assertTrue(
            shouldShowJumpToBottomButton(
                totalItemCount = 5,
                canScrollForward = true,
                lastVisibleItemIndex = 4,
                lastItemOverflowPx = 240
            )
        )
    }

    @Test
    fun jumpToBottomButtonRejectsEmptyOrUnknownViewportAndClampsThreshold() {
        assertFalse(
            shouldShowJumpToBottomButton(
                totalItemCount = 0,
                canScrollForward = true,
                lastVisibleItemIndex = 0,
                lastItemOverflowPx = 500
            )
        )
        assertFalse(
            shouldShowJumpToBottomButton(
                totalItemCount = 5,
                canScrollForward = true,
                lastVisibleItemIndex = null,
                lastItemOverflowPx = 500
            )
        )
        assertTrue(
            shouldShowJumpToBottomButton(
                totalItemCount = 1,
                canScrollForward = true,
                lastVisibleItemIndex = 0,
                lastItemOverflowPx = 0,
                minOverflowPx = -1
            )
        )
    }

    @Test
    fun streamingMarkdownThrottleUsesShortMediumAndLongCadences() {
        assertEquals(0L, streamingMarkdownThrottleMillis(0))
        assertEquals(0L, streamingMarkdownThrottleMillis(399))
        assertEquals(60L, streamingMarkdownThrottleMillis(400))
        assertEquals(60L, streamingMarkdownThrottleMillis(2_000))
        assertEquals(110L, streamingMarkdownThrottleMillis(2_001))
        assertEquals(110L, streamingMarkdownThrottleMillis(10_000))
    }
}
