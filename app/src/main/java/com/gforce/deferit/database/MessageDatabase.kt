// MessageDatabase.kt
package com.gforce.deferit.database

import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import com.google.firebase.database.ServerValue

/**
 * Service class for managing chat messages and conversations in Firebase.
 *
 * This class provides methods to send and receive messages, track conversations,
 * and manage unread message counts for users. It uses a consistent conversation ID
 * generation strategy to ensure both participants share the same message thread.
 *
 * @property database The reference to the Firebase Realtime Database.
 */
class MessageDatabase(val database: DatabaseReference = Firebase.database.reference) {

    private val messagesRef = database.child("messages")
    private val conversationsRef = database.child("conversations")

    /**
     * Sends a new text message.
     *
     * This operation updates:
     * 1. The message thread between the two users.
     * 2. The metadata for both participants' conversation lists (last message, timestamp).
     * 3. The unread message count for the receiver.
     *
     * @param senderId The database ID of the user sending the message.
     * @param senderName The display name of the sender.
     * @param receiverId The database ID of the user receiving the message.
     * @param receiverName The display name of the receiver.
     * @param text The content of the message.
     * @param onComplete Callback invoked with the success status of the operation.
     */
    fun sendMessage(
        senderId: String,
        senderName: String,
        receiverId: String,
        receiverName: String,
        text: String,
        onComplete: (Boolean) -> Unit
    ) {
        val conversationId = getConversationId(senderId, receiverId)
        val messageRef = messagesRef.child(conversationId).push()
        val messageId = messageRef.key ?: return onComplete(false)

        val message = mapOf(
            "id" to messageId,
            "senderId" to senderId,
            "senderName" to senderName,
            "receiverId" to receiverId,
            "text" to text,
            "timestamp" to ServerValue.TIMESTAMP
        )

        messageRef.setValue(message).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                // Update conversation metadata for both users
                val conversationData = mapOf(
                    "lastMessage" to text,
                    "lastTimestamp" to ServerValue.TIMESTAMP,
                    "lastSenderId" to senderId
                )

                val senderConvo = mapOf(
                    "otherUserId" to receiverId,
                    "otherUserName" to receiverName
                ) + conversationData

                val receiverConvo = mapOf(
                    "otherUserId" to senderId,
                    "otherUserName" to senderName
                ) + conversationData

                conversationsRef.child(senderId).child(conversationId).updateChildren(senderConvo)
                conversationsRef.child(receiverId).child(conversationId).updateChildren(receiverConvo)

                // Increment unread count for the RECEIVER only
                conversationsRef.child(receiverId).child(conversationId).child("unreadCount")
                    .get().addOnSuccessListener { snapshot ->
                        val current = snapshot.getValue(Long::class.java) ?: 0L
                        conversationsRef.child(receiverId).child(conversationId)
                            .child("unreadCount").setValue(current + 1)
                    }

                onComplete(true)
            } else {
                onComplete(false)
            }
        }
    }

    /**
     * Retrieves all messages for a specific conversation in real-time.
     * @param senderId One participant's ID.
     * @param receiverId The other participant's ID.
     * @param onResult Callback invoked whenever the message list changes.
     */
    fun getMessages(
        senderId: String,
        receiverId: String,
        onResult: (List<Map<String, Any>>) -> Unit
    ) {
        val conversationId = getConversationId(senderId, receiverId)
        messagesRef.child(conversationId).orderByChild("timestamp")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val messages = mutableListOf<Map<String, Any>>()
                    for (child in snapshot.children) {
                        val map = child.value as? Map<String, Any>
                        if (map != null) {
                            messages.add(map)
                        }
                    }
                    onResult(messages)
                }

                override fun onCancelled(error: DatabaseError) {
                    onResult(emptyList())
                }
            })
    }

    /**
     * Fetches all active conversations for a specific user in real-time.
     * @param userId The database ID of the user.
     * @param onResult Callback invoked whenever the conversation list changes.
     */
    fun getConversations(
        userId: String,
        onResult: (List<Map<String, Any>>) -> Unit
    ) {
        conversationsRef.child(userId).orderByChild("lastTimestamp")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val conversations = mutableListOf<Map<String, Any>>()
                    for (child in snapshot.children) {
                        val map = child.value as? Map<String, Any>
                        if (map != null) {
                            val convoWithId = map.toMutableMap()
                            convoWithId["conversationId"] = child.key ?: ""
                            conversations.add(convoWithId)
                        }
                    }
                    // Sort by most recent
                    conversations.sortByDescending { (it["lastTimestamp"] as? Long) ?: 0L }
                    onResult(conversations)
                }

                override fun onCancelled(error: DatabaseError) {
                    onResult(emptyList())
                }
            })
    }

    /**
     * Generates a unique ID for a conversation between two users by sorting their IDs alphabetically.
     */
    private fun getConversationId(userId1: String, userId2: String): String {
        return if (userId1 < userId2) "${userId1}_${userId2}" else "${userId2}_${userId1}"
    }

    /**
     * Resets the unread message count for a specific conversation to zero.
     * @param userId The ID of the user viewing the messages.
     * @param otherUserId The ID of the other participant.
     */
    fun markAsRead(userId: String, otherUserId: String) {
        val conversationId = getConversationId(userId, otherUserId)
        conversationsRef.child(userId).child(conversationId).child("unreadCount").setValue(0)
    }

    /**
     * Subscribes to real-time updates for the total number of unread messages across all conversations.
     * @param userId The database ID of the user.
     * @param onResult Callback returning the current total unread count.
     */
    fun getTotalUnreadCount(userId: String, onResult: (Int) -> Unit) {
        conversationsRef.child(userId).addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                var total = 0
                for (child in snapshot.children) {
                    val unread = child.child("unreadCount").getValue(Long::class.java) ?: 0L
                    total += unread.toInt()
                }
                onResult(total)
            }

            override fun onCancelled(error: DatabaseError) {
                onResult(0)
            }
        })
    }
}