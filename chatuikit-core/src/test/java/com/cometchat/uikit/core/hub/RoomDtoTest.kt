package com.cometchat.uikit.core.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomDtoTest {
    @Test
    fun `room list row carries the DM peer and a text preview`() {
        val room = JSON.decodeFromString(
            RoomDto.serializer(),
            """{"id":"r1","type":"direct","created_at":"x","updated_at":"x",
               "peer":{"id":"u2","username":"bob","display_name":"Bob","role":"user"},
               "last_message":{"id":"m1","author_id":"u2","author_name":"Bob","body":"hi",
                               "has_attachment":false,"created_at":"2026-01-01T00:00:00Z"}}"""
        )
        assertEquals("u2", room.peer?.id)
        val preview = room.lastMessage!!.toMessage("r1")
        assertEquals("m1", preview.id)
        assertEquals("r1", preview.roomId)
        assertEquals("Bob", preview.author?.displayName)
        assertEquals("hi", preview.body)
        assertTrue(preview.attachments.isEmpty())
    }

    @Test
    fun `older server response without peer or preview still decodes`() {
        val room = JSON.decodeFromString(
            RoomDto.serializer(), """{"id":"r1","type":"private","created_at":"x","updated_at":"x"}"""
        )
        assertNull(room.peer)
        assertNull(room.lastMessage)
    }
}
