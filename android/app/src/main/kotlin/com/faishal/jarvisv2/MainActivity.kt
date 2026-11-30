package com.faishal.jarvisv2

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.android.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private val channel = "jarvis.voice"
    override fun configureFlutterEngine(engine: FlutterEngine) {
        super.configureFlutterEngine(engine)
        MethodChannel(engine.dartExecutor.binaryMessenger, channel).setMethodCallHandler { call, result ->
            when (call.method) {
                "start", "manual" -> {
                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7001)
                        result.error("MIC_PERMISSION", "Microphone permission is required", null)
                    } else {
                        val i = Intent(this, com.faishal.jarvisv2.voice.JarvisVoiceService::class.java)
                        if (call.method == "manual") i.action = com.faishal.jarvisv2.voice.JarvisVoiceService.ACTION_MANUAL
                        ContextCompat.startForegroundService(this, i)
                        result.success(true)
                    }
                }
                "stop" -> {
                    stopService(Intent(this, com.faishal.jarvisv2.voice.JarvisVoiceService::class.java))
                    result.success(true)
                }
                else -> result.notImplemented()
            }
        }
    }
}
