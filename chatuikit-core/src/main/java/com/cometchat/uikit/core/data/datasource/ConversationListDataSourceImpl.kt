package com.cometchat.uikit.core.data.datasource

import com.gochathub.chat.core.ConversationsRequest
import com.gochathub.chat.models.BaseMessage
import com.gochathub.chat.models.User
import com.gochathub.chat.models.Conversation
import com.cometchat.uikit.core.hub.Hub
import com.cometchat.uikit.core.hub.HubMappers
import com.cometchat.uikit.core.hub.RoomDto
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * GoChatHub-backed conversations datasource. The request carries the limit and
 * search keyword; server offers one page per call (no cursor — list is complete).
 */
internal class ConversationListDataSourceImpl : ConversationListDataSource {

    override suspend fun fetchConversations(request: ConversationsRequest): List<Conversation> {
        val rooms = Hub.client.rooms()
        // Peer name/avatar and the preview are part of the row, but the rooms list
        // carries neither. Fetch only what the caches lack (60 RPM server limit);
        // later refreshes cost one request; live frames keep the rows current.
        // GET /rooms carries the DM peer and a text preview, so a cold start is one
        // request; only an attachment preview (needs its attachments) or an older
        // server response falls back to a per-room fetch, run in parallel.
        val missing = mutableListOf<RoomDto>()
        for (room in rooms) {
            Hub.rememberRoom(room)
            if (room.type == "direct" && Hub.members(room.id) == null) {
                if (room.peer != null) Hub.rememberMembers(room.id, listOf(room.peer))
                else missing += room
            }
            val last = room.lastMessage
            if (Hub.lastMessageCache[room.id] == null && last != null && !last.hasAttachment) {
                Hub.lastMessageCache[room.id] = last.toMessage(room.id)
            }
            if (Hub.lastMessageCache[room.id] == null && (last == null || last.hasAttachment)) missing += room
        }
        coroutineScope {
            missing.distinctBy { it.id }.map { room ->
                async {
                    try {
                        if (room.type == "direct" && Hub.members(room.id) == null) {
                            Hub.rememberMembers(room.id, Hub.client.roomMembers(room.id))
                        }
                        if (Hub.lastMessageCache[room.id] == null || room.lastMessage?.hasAttachment == true) {
                            Hub.client.messages(room.id, limit = 1).items.firstOrNull()
                                ?.let { Hub.lastMessageCache[room.id] = it }
                        }
                    } catch (_: Exception) { /* row renders without the extras */ }
                }
            }.awaitAll()
        }
        val keyword = request.searchKeyword?.lowercase()
        return rooms.map { HubMappers.conversation(it) }
            .filter { conversation ->
                if (keyword.isNullOrEmpty()) true
                else (conversation.conversationWith as? User)?.name?.lowercase()?.contains(keyword) == true
            }
    }

    override suspend fun deleteConversation(conversationWith: String, conversationType: String): String {
        // Server keeps message history; member-level archive is the client parity surface.
        Hub.client.setMemberArchive(conversationWith, true)
        return "archived"
    }

    override suspend fun markAsDelivered(message: BaseMessage) {
        HubImpls.delivered(message)
    }
}
