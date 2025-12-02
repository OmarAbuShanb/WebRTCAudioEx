package dev.anonymous.webrtc_audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

class CallViewModel(
    private val signalingRepo: SignalingRepository
) : ViewModel() {

    private val rtc: WebRTCAudioManager

    private val _status = MutableStateFlow("💤 جاهز")
    val status = _status.asStateFlow()

    private val _isMicEnabled = MutableStateFlow(true)
    val isMicEnabled = _isMicEnabled.asStateFlow()

    private val _isInCall = MutableStateFlow(false)
    val isInCall = _isInCall.asStateFlow()

    init {
        rtc = WebRTCAudioManager(
            onLocalIceCandidate = { candidate ->
                sendIceCandidate(candidate)
            }
        )
        observeSignaling()
    }

    private fun observeSignaling() {
        viewModelScope.launch {
            signalingRepo.observeMessages().collect { msg ->

                when (msg.type) {

                    "offer" -> {
                        _status.value = "📩 تم استلام العرض"
                        rtc.setRemoteDescription(SessionDescription.Type.OFFER, msg.sdp!!)
                        rtc.createAnswer { answer ->
                            sendAnswer(answer)
                        }
                        _isInCall.value = true
                    }

                    "answer" -> {
                        _status.value = "🤝 تم الرد"
                        rtc.setRemoteDescription(SessionDescription.Type.ANSWER, msg.sdp!!)
                        _isInCall.value = true
                    }

                    "candidate" -> {
                        if (msg.candidate != null && msg.sdpMid != null && msg.sdpMLineIndex != null) {
                            val ice = IceCandidate(msg.sdpMid, msg.sdpMLineIndex, msg.candidate)
                            rtc.addRemoteIceCandidate(ice)
                        }
                    }
                }
            }
        }
    }

    fun startCallAsCaller() {
        _status.value = "🔄 تجهيز الاتصال..."
        rtc.createOffer { offer ->
            _status.value = "📤 إرسال العرض..."
            sendOffer(offer)
            _isInCall.value = true
        }
    }

    fun endCall() {
        _status.value = "🟥 تم إنهاء المكالمة"
        _isInCall.value = false
        signalingRepo.disconnect()
        rtc.release()
    }

    fun toggleMic() {
        _isMicEnabled.value = !_isMicEnabled.value
        rtc.toggleMic(_isMicEnabled.value)
    }

    private fun sendOffer(offer: SessionDescription) {
        send(SignalingMessage("offer", offer.description))
    }

    private fun sendAnswer(answer: SessionDescription) {
        send(SignalingMessage("answer", answer.description))
    }

    private fun sendIceCandidate(c: IceCandidate) {
        send(
            SignalingMessage(
                type = "candidate",
                candidate = c.sdp,
                sdpMid = c.sdpMid,
                sdpMLineIndex = c.sdpMLineIndex
            )
        )
    }

    private fun send(msg: SignalingMessage) {
        viewModelScope.launch { signalingRepo.send(msg) }
    }



    override fun onCleared() {
        rtc.release()
        signalingRepo.disconnect()
        super.onCleared()
    }

    class Factory(
        private val signalingRepo: SignalingRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(CallViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return CallViewModel(signalingRepo) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
