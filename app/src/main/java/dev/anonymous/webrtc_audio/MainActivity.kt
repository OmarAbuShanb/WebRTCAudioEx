package dev.anonymous.webrtc_audio

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.anonymous.webrtc_audio.databinding.ActivityMainBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var binding: ActivityMainBinding

    private val vm: CallViewModel by viewModels {
        CallViewModel.Factory(
            //            signalingRepo = WebSocketSignalingRepositoryImpl("ws://10.0.2.2:8080")
            signalingRepo = WebSocketSignalingRepositoryImpl("ws://192.168.137.1:8080")
//                    signalingRepo = WebSocketSignalingRepositoryImpl ("ws://localhost:8080")
        )
    }

    private val requestMicPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startCallAsCaller()
        } else {
            binding.tvStatus.text = "❌ Mic permission is required"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUIListeners()
        observeState()
    }

    private fun setupUIListeners() = with(binding) {
        btnCall.setOnClickListener {
            requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
        }

        btnMute.setOnClickListener {
            vm.toggleMic()
        }

        btnHangup.setOnClickListener {
            vm.endCall()
        }
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {

                launch {
                    vm.status.collectLatest { text ->
                        binding.tvStatus.text = text
                    }
                }

                launch {
                    vm.isMicEnabled.collectLatest { enabled ->
                        binding.btnMute.text = if (enabled) "🔇 Mute" else "🎤 Unmute"
                    }
                }

                launch {
                    vm.isInCall.collectLatest { inCall ->
                        binding.btnHangup.isEnabled = inCall
                    }
                }
            }
        }
    }
}
