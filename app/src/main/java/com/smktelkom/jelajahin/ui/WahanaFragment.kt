package com.smktelkom.jelajahin.ui

import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.smktelkom.jelajahin.MainActivity
import com.smktelkom.jelajahin.R
import com.smktelkom.jelajahin.data.JelajahinRepository
import com.smktelkom.jelajahin.data.Wahana
import com.smktelkom.jelajahin.databinding.FragmentWahanaBinding
import com.smktelkom.jelajahin.databinding.ItemWahanaCatalogBinding

class WahanaFragment : Fragment() {

    private var _binding: FragmentWahanaBinding? = null
    private val binding get() = _binding!!

    private var selectedHeightCm: Int? = null
    private var selectedCrowd: String = "Semua"
    private var selectedZone: String = "Semua"
    private var searchQuery: String = ""

    private val repoListener: () -> Unit = {
        if (_binding != null && isAdded) {
            renderCatalog()
            renderFloatingQueueBar()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWahanaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = activity as? MainActivity

        binding.topBar.btnTopSearch.setOnClickListener {
            binding.etSearchWahana.requestFocus()
        }
        binding.topBar.btnTopNotif.setOnClickListener { main?.showNotificationsSheet() }
        binding.topBar.btnTopProfile.setOnClickListener { main?.navigateToTab(R.id.nav_akun) }

        // Pending search query from Beranda
        JelajahinRepository.pendingSearchQuery?.let { q ->
            searchQuery = q
            binding.etSearchWahana.setText(q)
            JelajahinRepository.pendingSearchQuery = null
        }

        binding.etSearchWahana.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim() ?: ""
                renderCatalog()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Height Filter Chips
        val heightOptions = listOf(
            binding.chipHAll to null,
            binding.chipH100 to 100,
            binding.chipH115 to 115,
            binding.chipH125 to 125,
            binding.chipH140 to 140
        )
        heightOptions.forEach { (chip, value) ->
            chip.setOnClickListener {
                selectedHeightCm = value
                updateHeightChipStyles()
                renderCatalog()
            }
        }

        // Crowd Filter Chips
        val crowdOptions = listOf(
            binding.chipCrowdAll to "Semua",
            binding.chipCrowdSepi to "Sepi",
            binding.chipCrowdSedang to "Sedang",
            binding.chipCrowdPadat to "Padat"
        )
        crowdOptions.forEach { (chip, value) ->
            chip.setOnClickListener {
                selectedCrowd = value
                updateCrowdChipStyles()
                renderCatalog()
            }
        }

        // Zone Filter Chips
        val zoneOptions = listOf(
            binding.chipZonaAll to "Semua",
            binding.chipZonaEkstrem to "Ekstrem",
            binding.chipZonaKeluarga to "Keluarga",
            binding.chipZonaAir to "Air"
        )
        zoneOptions.forEach { (chip, value) ->
            chip.setOnClickListener {
                selectedZone = value
                updateZoneChipStyles()
                renderCatalog()
            }
        }

        // Refresh Live API
        binding.btnRefreshLive.setOnClickListener {
            binding.tvLastSync.text = "↻ Menyegarkan status live..."
            JelajahinRepository.refreshFromApi { ok ->
                if (_binding != null && isAdded) {
                    val msg = if (ok) "Status wahana & kuota berhasil disegarkan!" else "Menampilkan data portal Jelajahin terbaru."
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    renderCatalog()
                }
            }
        }

        binding.btnFloatingOpenPass.setOnClickListener {
            main?.openJelajah(1, null)
        }

        updateHeightChipStyles()
        updateCrowdChipStyles()
        updateZoneChipStyles()

        JelajahinRepository.addListener(repoListener)
        renderCatalog()
        renderFloatingQueueBar()
    }

    override fun onDestroyView() {
        JelajahinRepository.removeListener(repoListener)
        _binding = null
        super.onDestroyView()
    }

    private fun updateHeightChipStyles() {
        val pairs = listOf(
            binding.chipHAll to null,
            binding.chipH100 to 100,
            binding.chipH115 to 115,
            binding.chipH125 to 125,
            binding.chipH140 to 140
        )
        pairs.forEach { (tv, value) ->
            val active = selectedHeightCm == value
            tv.setBackgroundResource(if (active) R.drawable.bg_pill_navy else R.drawable.bg_pill_blue_soft)
            tv.setTextColor(ContextCompat.getColor(requireContext(), if (active) R.color.white else R.color.brand_navy))
        }
    }

    private fun updateCrowdChipStyles() {
        val pairs = listOf(
            binding.chipCrowdAll to "Semua",
            binding.chipCrowdSepi to "Sepi",
            binding.chipCrowdSedang to "Sedang",
            binding.chipCrowdPadat to "Padat"
        )
        pairs.forEach { (tv, value) ->
            val active = selectedCrowd == value
            if (active) {
                tv.setBackgroundResource(R.drawable.bg_segmented_active)
                tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.brand_navy))
            } else {
                tv.setBackgroundColor(Color.TRANSPARENT)
                tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            }
        }
    }

    private fun updateZoneChipStyles() {
        val pairs = listOf(
            binding.chipZonaAll to "Semua",
            binding.chipZonaEkstrem to "Ekstrem",
            binding.chipZonaKeluarga to "Keluarga",
            binding.chipZonaAir to "Air"
        )
        pairs.forEach { (tv, value) ->
            val active = selectedZone == value
            tv.setBackgroundResource(if (active) R.drawable.bg_pill_navy else R.drawable.bg_pill_blue_soft)
            tv.setTextColor(ContextCompat.getColor(requireContext(), if (active) R.color.white else R.color.brand_navy))
        }
    }

    private fun renderCatalog() {
        val data = JelajahinRepository.portalData
        binding.tvLastSync.text = "↻ ${data.lastUpdatedLabel}"

        val filtered = data.wahana.filter { w ->
            val matchQuery = searchQuery.isEmpty() ||
                w.namaWahana.contains(searchQuery, ignoreCase = true) ||
                w.deskripsi.contains(searchQuery, ignoreCase = true) ||
                w.zona.contains(searchQuery, ignoreCase = true)
            val matchCrowd = selectedCrowd == "Semua" || w.crowdMeter.equals(selectedCrowd, ignoreCase = true)
            val matchZone = selectedZone == "Semua" || w.zona.equals(selectedZone, ignoreCase = true)
            matchQuery && matchCrowd && matchZone
        }

        binding.catalogListContainer.removeAllViews()
        binding.tvEmptyWahana.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE

        val inflater = LayoutInflater.from(requireContext())
        val ctx = requireContext()

        filtered.forEach { ride ->
            val b = ItemWahanaCatalogBinding.inflate(inflater, binding.catalogListContainer, false)
            b.imgCatalogRide.setImageResource(ride.imageRes)
            b.tvCatalogName.text = ride.namaWahana
            b.tvCatalogDesc.text = ride.deskripsi
            b.tvCatalogMinHeight.text = "↕ Tinggi ${ride.tinggiLabel}"
            b.tvCatalogKloter.text = "Kloter ${ride.kloterBerjalan} • ${ride.jumlahAntreanAktif} antre"
            b.tvCatalogMeta.text = "Kapasitas ${ride.kapasitasKloter} kursi • Durasi ${ride.durasiMenit} mnt • ${ride.kategoriUsia}"

            // Zone Badge + Icon
            when (ride.zona.lowercase()) {
                "ekstrem" -> {
                    b.tvCatalogZone.text = "⚡ Zona Ekstrem"
                    b.iconZoneCircle.setBackgroundResource(R.drawable.bg_pill_amber)
                    b.ivZoneSymbol.setImageResource(R.drawable.ic_bolt)
                    b.ivZoneSymbol.setColorFilter(ContextCompat.getColor(ctx, R.color.brand_gold_text))
                }
                "air" -> {
                    b.tvCatalogZone.text = "🌊 Zona Air"
                    b.iconZoneCircle.setBackgroundResource(R.drawable.bg_pill_blue_soft)
                    b.ivZoneSymbol.setImageResource(R.drawable.ic_nav_jelajah)
                    b.ivZoneSymbol.setColorFilter(ContextCompat.getColor(ctx, R.color.brand_blue))
                }
                else -> {
                    b.tvCatalogZone.text = "🎡 Zona Keluarga"
                    b.iconZoneCircle.setBackgroundResource(R.drawable.bg_pill_green)
                    b.ivZoneSymbol.setImageResource(R.drawable.ic_nav_wahana)
                    b.ivZoneSymbol.setColorFilter(ContextCompat.getColor(ctx, R.color.status_green))
                }
            }

            // Crowd badge
            b.tvCatalogCrowd.text = "• ${ride.estimasiLabel}"
            when (ride.crowdMeter.lowercase()) {
                "sepi" -> {
                    b.tvCatalogCrowd.setBackgroundResource(R.drawable.bg_pill_green)
                    b.tvCatalogCrowd.setTextColor(ContextCompat.getColor(ctx, R.color.status_green_dark))
                }
                "sedang" -> {
                    b.tvCatalogCrowd.setBackgroundResource(R.drawable.bg_pill_amber)
                    b.tvCatalogCrowd.setTextColor(ContextCompat.getColor(ctx, R.color.status_amber))
                }
                else -> {
                    b.tvCatalogCrowd.setBackgroundResource(R.drawable.bg_pill_red)
                    b.tvCatalogCrowd.setTextColor(ContextCompat.getColor(ctx, R.color.status_red_dark))
                }
            }

            // Lamp status
            if (ride.isLampuHijau) {
                b.tvCatalogLamp.text = "✓ Lampu Hijau • Siap Naik"
                b.tvCatalogLamp.setTextColor(ContextCompat.getColor(ctx, R.color.status_green))
            } else {
                b.tvCatalogLamp.text = "● Lampu Merah • Sedang Bermain (Kloter ${ride.kloterBerjalan})"
                b.tvCatalogLamp.setTextColor(ContextCompat.getColor(ctx, R.color.status_red))
            }

            // Height Eligibility Check (Exact website feature!)
            val h = selectedHeightCm
            val eligible = ride.isEligibleForHeight(h)
            if (h != null) {
                b.tvHeightEligibility.visibility = View.VISIBLE
                if (eligible) {
                    b.tvHeightEligibility.text = "✓ Sesuai untuk tinggi $h cm"
                    b.tvHeightEligibility.setBackgroundResource(R.drawable.bg_pill_green)
                    b.tvHeightEligibility.setTextColor(ContextCompat.getColor(ctx, R.color.status_green_dark))
                } else {
                    b.tvHeightEligibility.text = "⚠ Tinggi $h cm belum memenuhi syarat min. ${ride.tinggiMinimalCm} cm"
                    b.tvHeightEligibility.setBackgroundResource(R.drawable.bg_pill_amber)
                    b.tvHeightEligibility.setTextColor(ContextCompat.getColor(ctx, R.color.status_amber))
                }
            } else {
                b.tvHeightEligibility.visibility = View.GONE
            }

            // Already queued check
            val alreadyQueued = JelajahinRepository.queues.any { it.wahanaId == ride.id }
            when {
                alreadyQueued -> {
                    b.btnCatalogQueue.text = "Sudah di Antrean"
                    b.btnCatalogQueue.setBackgroundColor(ContextCompat.getColor(ctx, R.color.status_green))
                    b.btnCatalogQueue.setOnClickListener {
                        (activity as? MainActivity)?.openJelajah(1, null)
                    }
                }
                !eligible -> {
                    b.btnCatalogQueue.text = "Tinggi Belum Memenuhi"
                    b.btnCatalogQueue.setBackgroundColor(ContextCompat.getColor(ctx, R.color.text_muted))
                    b.btnCatalogQueue.setOnClickListener {
                        Toast.makeText(ctx, "Syarat tinggi minimal ${ride.namaWahana} adalah ${ride.tinggiMinimalCm} cm.", Toast.LENGTH_SHORT).show()
                    }
                }
                else -> {
                    b.btnCatalogQueue.text = "Ambil Antrean"
                    b.btnCatalogQueue.setBackgroundColor(ContextCompat.getColor(ctx, R.color.brand_blue))
                    b.btnCatalogQueue.setOnClickListener { takeQueue(ride) }
                }
            }

            b.btnCatalogDetail.setOnClickListener {
                DetailSheets.showWahanaDetail(requireActivity(), ride)
            }
            b.root.setOnClickListener {
                DetailSheets.showWahanaDetail(requireActivity(), ride)
            }

            binding.catalogListContainer.addView(b.root)
        }
    }

    private fun takeQueue(ride: Wahana) {
        val result = JelajahinRepository.takeVirtualQueue(ride)
        result.onSuccess { slot ->
            Toast.makeText(
                requireContext(),
                "Antrean ${slot.nomorAntrean} untuk ${ride.namaWahana} berhasil diambil!",
                Toast.LENGTH_LONG
            ).show()
            renderCatalog()
            renderFloatingQueueBar()
        }.onFailure { err ->
            Toast.makeText(requireContext(), err.message, Toast.LENGTH_LONG).show()
            if (JelajahinRepository.currentUser == null) {
                (activity as? MainActivity)?.navigateToTab(R.id.nav_akun)
            }
        }
    }

    private fun renderFloatingQueueBar() {
        val queues = JelajahinRepository.queues
        if (queues.isEmpty()) {
            binding.floatingQueueBar.visibility = View.GONE
        } else {
            binding.floatingQueueBar.visibility = View.VISIBLE
            binding.tvFloatingQueueTitle.text = "${queues.size} Antrean Virtual Aktif"
            val first = queues.first()
            binding.tvFloatingQueueSub.text = if (first.status == "GILIRAN_TIBA") {
                "${first.namaWahana}: Giliran tiba! (${first.nomorAntrean})"
            } else {
                "${first.namaWahana}: Estimasi ~${first.estimasiMenit} mnt lagi"
            }
        }
    }
}

