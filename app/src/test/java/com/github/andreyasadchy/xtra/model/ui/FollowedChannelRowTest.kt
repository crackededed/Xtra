package com.github.andreyasadchy.xtra.model.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FollowedChannelRowTest {
    @Test
    fun `pins lead the list in pin order and use a loaded channel when present`() {
        val pin = User(id = "a", name = "Old name")
        val later = User(id = "b", name = "Another page")
        val first = User(id = "c")
        val live = User(id = "a", name = "Current name", accountFollow = true)
        val last = User(id = "d")

        assertEquals(
            listOf(FollowedChannelRow(later, pinned = true), FollowedChannelRow(live, pinned = true),
                FollowedChannelRow(first), FollowedChannelRow(last)),
            placeFollowedChannelPins(listOf(first, live, last), listOf(later, pin), firstPage = true),
        )
    }

    @Test
    fun `later pages omit pinned duplicates and keep other channels in order`() {
        val pin = User(id = "a")
        val next = User(id = "b")
        val last = User(id = "c")
        assertEquals(
            listOf(FollowedChannelRow(next), FollowedChannelRow(last)),
            placeFollowedChannelPins(listOf(next, pin, last), listOf(pin), firstPage = false),
        )
    }
}
