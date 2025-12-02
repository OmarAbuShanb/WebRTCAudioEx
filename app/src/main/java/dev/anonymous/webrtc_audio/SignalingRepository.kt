package dev.anonymous.webrtc_audio

import kotlinx.coroutines.flow.Flow

interface SignalingRepository {
    fun observeMessages(): Flow<SignalingMessage>
    suspend fun send(message: SignalingMessage)
    fun disconnect()
}
