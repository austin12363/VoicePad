package com.voicepad.app.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MicrophoneInfo
import android.os.Build

/**
 * Inspects device microphone hardware and stereo capture capability at runtime.
 */
object MicrophoneCapabilityDetector {

    fun detect(context: Context): MicrophoneCapabilities {
        val appContext = context.applicationContext
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return MicrophoneCapabilities()

        val micDetails = readBuiltInMicrophones(audioManager)
        val externalInputs = readExternalInputs(audioManager)
        val supportsStereo = probeStereoSupport(audioManager)
        val supportsUnprocessed = runCatching {
            audioManager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED)
                .equals("true", ignoreCase = true)
        }.getOrDefault(false)

        val inferredBuiltInCount = if (micDetails.isNotEmpty()) {
            micDetails.size
        } else {
            // If getMicrophones() is restricted on an OEM ROM or pre-permission, infer 2 when stereo probes true.
            if (supportsStereo) 2 else 1
        }

        return MicrophoneCapabilities(
            builtInMicCount = inferredBuiltInCount,
            externalInputNames = externalInputs,
            supportsStereoCapture = supportsStereo,
            supportsUnprocessedSource = supportsUnprocessed,
            micDetails = micDetails,
        )
    }

    private fun readBuiltInMicrophones(audioManager: AudioManager): List<DetectedMicInfo> {
        val mics = runCatching { audioManager.microphones }.getOrNull().orEmpty()
        return mics.mapIndexed { index, mic ->
            val location = when (mic.location) {
                MicrophoneInfo.LOCATION_MAINBODY -> "Main body"
                MicrophoneInfo.LOCATION_MAINBODY_MOVABLE -> "Movable body"
                MicrophoneInfo.LOCATION_PERIPHERAL -> "Peripheral"
                else -> "Device"
            }
            val directionality = when (mic.directionality) {
                MicrophoneInfo.DIRECTIONALITY_OMNI -> "Omnidirectional"
                MicrophoneInfo.DIRECTIONALITY_BI_DIRECTIONAL -> "Bi-directional"
                MicrophoneInfo.DIRECTIONALITY_CARDIOID -> "Cardioid"
                MicrophoneInfo.DIRECTIONALITY_HYPER_CARDIOID -> "Hyper-cardioid"
                MicrophoneInfo.DIRECTIONALITY_SUPER_CARDIOID -> "Super-cardioid"
                else -> "Standard"
            }
            val rawDesc = mic.description?.trim().orEmpty()
            val label = if (rawDesc.isNotEmpty() && rawDesc != "null") {
                rawDesc
            } else {
                "Mic ${index + 1}"
            }
            DetectedMicInfo(
                id = mic.id,
                label = label,
                locationLabel = location,
                directionalityLabel = directionality,
            )
        }
    }

    private fun readExternalInputs(audioManager: AudioManager): List<String> {
        val devices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        }.getOrNull().orEmpty()

        return devices.mapNotNull { device ->
            when (device.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> friendlyDeviceName(device, "Wired headset mic")
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY,
                -> friendlyDeviceName(device, "USB microphone")
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                -> friendlyDeviceName(device, "Bluetooth mic")
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_LINE_DIGITAL,
                -> friendlyDeviceName(device, "Line input")
                else -> null
            }
        }.distinct()
    }

    private fun friendlyDeviceName(device: AudioDeviceInfo, fallback: String): String {
        val productName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            device.productName?.toString()?.trim().orEmpty()
        } else {
            ""
        }
        return if (productName.isNotEmpty() && !productName.equals(Build.MODEL, ignoreCase = true)) {
            productName
        } else {
            fallback
        }
    }

    private fun probeStereoSupport(audioManager: AudioManager): Boolean {
        val minBuf = runCatching {
            AudioRecord.getMinBufferSize(
                48_000,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        }.getOrDefault(-1)
        if (minBuf > 0) return true

        val devices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        }.getOrNull().orEmpty()
        return devices.any { device -> device.channelCounts.any { it >= 2 } }
    }
}
