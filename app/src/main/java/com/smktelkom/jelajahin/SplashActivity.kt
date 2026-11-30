package com.smktelkom.jelajahin

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.smktelkom.jelajahin.data.JelajahinRepository
import com.smktelkom.jelajahin.databinding.ActivitySplashBinding

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false

    private val proceedRunnable = Runnable { openMain() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        JelajahinRepository.init(this)
        JelajahinRepository.refreshFromApi()

        binding.splashRoot.setOnClickListener { openMain() }
        handler.postDelayed(proceedRunnable, 1300L)
    }

    private fun openMain() {
        if (navigated) return
        navigated = true
        handler.removeCallbacks(proceedRunnable)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacks(proceedRunnable)
        super.onDestroy()
    }
}
