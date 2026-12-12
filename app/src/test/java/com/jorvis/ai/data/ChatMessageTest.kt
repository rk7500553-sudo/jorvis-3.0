package com.jorvis.ai.data
import org.junit.Assert.assertEquals
import org.junit.Test
class ChatMessageTest {
    @Test fun storesRoleAndText() {
        val message = ChatMessage("user", "Hello")
        assertEquals("user", message.role)
        assertEquals("Hello", message.content)
    }
}
