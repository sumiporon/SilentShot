package com.silentshot.app

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        val btnOpenAccessibility = findViewById<Button>(R.id.btnOpenAccessibility)
        val switchShowButton = findViewById<SwitchMaterial>(R.id.switchShowButton)
        val tvAlphaLabel = findViewById<TextView>(R.id.tvAlphaLabel)
        val seekAlpha = findViewById<SeekBar>(R.id.seekAlpha)
        val tvSizeLabel = findViewById<TextView>(R.id.tvSizeLabel)
        val seekSize = findViewById<SeekBar>(R.id.seekSize)

        btnOpenAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        switchShowButton.isChecked = Prefs.isShowButton(this)
        switchShowButton.setOnCheckedChangeListener { _, isChecked ->
            Prefs.setShowButton(this, isChecked)
        }

        val currentAlpha = Prefs.getAlphaPercent(this)
        seekAlpha.progress = currentAlpha - 20
        tvAlphaLabel.text = "ボタンの濃さ：${currentAlpha}%"
        seekAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val percent = progress + 20
                tvAlphaLabel.text = "ボタンの濃さ：${percent}%"
                Prefs.setAlphaPercent(this@MainActivity, percent)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val currentSize = Prefs.getSizeDp(this)
        seekSize.progress = currentSize - 36
        tvSizeLabel.text = "ボタンの大きさ：${currentSize}dp"
        seekSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val dp = progress + 36
                tvSizeLabel.text = "ボタンの大きさ：${dp}dp"
                Prefs.setSizeDp(this@MainActivity, dp)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        updateServiceStatus()
    }

    private fun updateServiceStatus() {
        if (isAccessibilityServiceEnabled()) {
            tvStatus.text = "状態：準備OK！（画面にボタンが表示されています）"
            tvStatus.setTextColor(Color.parseColor("#188038"))
        } else {
            tvStatus.text = "状態：まだOFFです（下のボタンからONにしてください）"
            tvStatus.setTextColor(Color.parseColor("#D93025"))
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(this, ScreenshotAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentName = ComponentName.unflattenFromString(splitter.next())
            if (componentName == expected) {
                return true
            }
        }
        return false
    }
}
