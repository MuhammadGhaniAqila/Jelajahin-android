package com.smktelkom.jelajahin

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.smktelkom.jelajahin.data.JelajahinRepository
import com.smktelkom.jelajahin.databinding.ActivityMainBinding
import com.smktelkom.jelajahin.ui.AkunFragment
import com.smktelkom.jelajahin.ui.BerandaFragment
import com.smktelkom.jelajahin.ui.DetailSheets
import com.smktelkom.jelajahin.ui.JelajahFragment
import com.smktelkom.jelajahin.ui.TiketFragment
import com.smktelkom.jelajahin.ui.WahanaFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentTabId: Int = R.id.nav_beranda

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        JelajahinRepository.init(this)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            switchFragment(item.itemId)
            true
        }

        if (savedInstanceState == null) {
            switchFragment(R.id.nav_beranda, force = true)
        } else {
            currentTabId = savedInstanceState.getInt("tab_id", R.id.nav_beranda)
        }

        JelajahinRepository.refreshFromApi()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab_id", currentTabId)
    }

    private fun switchFragment(tabId: Int, force: Boolean = false) {
        if (!force && tabId == currentTabId) return
        currentTabId = tabId
        val fragment: Fragment = when (tabId) {
            R.id.nav_beranda -> BerandaFragment()
            R.id.nav_wahana -> WahanaFragment()
            R.id.nav_tiket -> TiketFragment()
            R.id.nav_jelajah -> JelajahFragment()
            R.id.nav_akun -> AkunFragment()
            else -> BerandaFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    fun navigateToTab(tabId: Int) {
        if (binding.bottomNav.selectedItemId == tabId) {
            switchFragment(tabId, force = true)
        } else {
            binding.bottomNav.selectedItemId = tabId
        }
    }

    fun openWahanaWithSearch(query: String = "") {
        JelajahinRepository.pendingSearchQuery = query
        navigateToTab(R.id.nav_wahana)
    }

    fun openTiketBooking(paketId: Int? = null, promoCode: String? = null) {
        if (paketId != null) JelajahinRepository.pendingSelectedPaketId = paketId
        if (promoCode != null) JelajahinRepository.pendingPromoCode = promoCode
        navigateToTab(R.id.nav_tiket)
    }

    fun openJelajah(subTab: Int = 0, kawasanCategory: String? = null) {
        JelajahinRepository.pendingJelajahSubTab = subTab
        JelajahinRepository.pendingKawasanCategory = kawasanCategory
        navigateToTab(R.id.nav_jelajah)
    }

    fun showNotificationsSheet() {
        DetailSheets.showNotificationsSheet(this)
    }
}
