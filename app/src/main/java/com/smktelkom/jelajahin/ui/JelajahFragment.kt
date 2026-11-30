package com.smktelkom.jelajahin.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.smktelkom.jelajahin.MainActivity
import com.smktelkom.jelajahin.R
import com.smktelkom.jelajahin.data.JelajahinRepository
import com.smktelkom.jelajahin.data.UserTicket
import com.smktelkom.jelajahin.databinding.FragmentJelajahBinding
import com.smktelkom.jelajahin.databinding.ItemQueueReadyBinding
import com.smktelkom.jelajahin.databinding.ItemQueueWaitingBinding

class JelajahFragment : Fragment() {

    private var _binding: FragmentJelajahBinding? = null
    private val binding get() = _binding!!

    private var activeSubTab = 0 // 0=Tiket, 1=Antrean Aktif, 2=Kawasan
    private var activeKawasanCat = "Acara"
    private var maxBrightnessOn = false
    private var selectedTicketIdx = 0

    private var qrSecondsLeft = 24
    private val timerHandler = Handler(Looper.getMainLooper())
    private val qrTicker = object : Runnable {
        override fun run() {
            if (_binding == null || !isAdded) return
            qrSecondsLeft--
            if (qrSecondsLeft <= 0) qrSecondsLeft = 30
            binding.tvQrRefreshTimer.text = "↻ Otomatis disegarkan dalam $qrSecondsLeft detik"
            timerHandler.postDelayed(this, 1000L)
        }
    }

    private val repoListener: () -> Unit = {
        if (_binding != null && isAdded) {
            renderAll()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentJelajahBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = activity as? MainActivity

        JelajahinRepository.pendingJelajahSubTab?.let {
            activeSubTab = it
            JelajahinRepository.pendingJelajahSubTab = null
        }
        JelajahinRepository.pendingKawasanCategory?.let {
            activeKawasanCat = it
            JelajahinRepository.pendingKawasanCategory = null
        }

        binding.topBar.btnTopSearch.setOnClickListener { main?.openWahanaWithSearch("") }
        binding.topBar.btnTopNotif.setOnClickListener { main?.showNotificationsSheet() }
        binding.topBar.btnTopProfile.setOnClickListener { main?.navigateToTab(R.id.nav_akun) }

        binding.btnAutoMaxBrightness.setOnClickListener {
            toggleMaxBrightness()
        }

        binding.subTabTiket.setOnClickListener {
            activeSubTab = 0
            renderAll()
        }
        binding.subTabAntrean.setOnClickListener {
            activeSubTab = 1
            renderAll()
        }
        binding.subTabKawasan.setOnClickListener {
            activeSubTab = 2
            renderAll()
        }

        binding.btnEmptyLogin.setOnClickListener { main?.navigateToTab(R.id.nav_akun) }
        binding.btnEmptyBook.setOnClickListener { main?.openTiketBooking() }
        binding.btnTakeAnotherQueue.setOnClickListener { main?.navigateToTab(R.id.nav_wahana) }

        // Kawasan category chips
        val kawChips = listOf(
            binding.chipKawAcara to "Acara",
            binding.chipKawVenue to "Venue",
            binding.chipKawKuliner to "Kuliner",
            binding.chipKawPromo to "Promo",
            binding.chipKawBlog to "Blog"
        )
        kawChips.forEach { (chip, cat) ->
            chip.setOnClickListener {
                activeKawasanCat = cat
                renderKawasan()
            }
        }

        JelajahinRepository.addListener(repoListener)
        renderAll()
        timerHandler.postDelayed(qrTicker, 1000L)
    }

    override fun onDestroyView() {
        timerHandler.removeCallbacks(qrTicker)
        if (maxBrightnessOn) {
            setWindowBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
        JelajahinRepository.removeListener(repoListener)
        _binding = null
        super.onDestroyView()
    }

    private fun toggleMaxBrightness() {
        maxBrightnessOn = !maxBrightnessOn
        val value = if (maxBrightnessOn) 1.0f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        setWindowBrightness(value)
        binding.btnAutoMaxBrightness.text = if (maxBrightnessOn) "☀ Max Aktif" else "☀ Auto-Max"
        Toast.makeText(
            requireContext(),
            if (maxBrightnessOn) "Kecerahan layar dimaksimalkan untuk scan QR" else "Kecerahan layar dikembalikan normal",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun setWindowBrightness(level: Float) {
        val win = activity?.window ?: return
        val params = win.attributes
        params.screenBrightness = level
        win.attributes = params
    }

    private fun renderAll() {
        val ctx = requireContext()
        val tickets = JelajahinRepository.tickets
        val queues = JelajahinRepository.queues

        binding.subTabTiket.text = if (tickets.isNotEmpty()) "Tiket (${tickets.size})" else "E-Ticket"
        binding.subTabAntrean.text = if (queues.isNotEmpty()) "Antrean (${queues.size}) ●" else "Antrean Aktif"

        val subTabs = listOf(binding.subTabTiket, binding.subTabAntrean, binding.subTabKawasan)
        subTabs.forEachIndexed { idx, tv ->
            if (idx == activeSubTab) {
                tv.setBackgroundResource(R.drawable.bg_segmented_active)
                tv.setTextColor(ContextCompat.getColor(ctx, R.color.brand_navy))
            } else {
                tv.setBackgroundColor(Color.TRANSPARENT)
                tv.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            }
        }

        when (activeSubTab) {
            0 -> {
                binding.sectionEticket.visibility = View.VISIBLE
                binding.sectionQueues.visibility = if (JelajahinRepository.currentUser != null) View.VISIBLE else View.GONE
                binding.sectionKawasan.visibility = View.GONE
                renderTickets(tickets)
                renderQueues()
            }
            1 -> {
                binding.sectionEticket.visibility = View.GONE
                binding.sectionQueues.visibility = View.VISIBLE
                binding.sectionKawasan.visibility = View.GONE
                renderQueues()
            }
            else -> {
                binding.sectionEticket.visibility = View.GONE
                binding.sectionQueues.visibility = View.GONE
                binding.sectionKawasan.visibility = View.VISIBLE
                renderKawasan()
            }
        }
    }

    private fun renderTickets(tickets: List<UserTicket>) {
        val isLoggedIn = JelajahinRepository.currentUser != null
        if (!isLoggedIn || tickets.isEmpty()) {
            binding.cardEmptyTicket.visibility = View.VISIBLE
            binding.activeTicketContent.visibility = View.GONE
            return
        }

        binding.cardEmptyTicket.visibility = View.GONE
        binding.activeTicketContent.visibility = View.VISIBLE

        if (selectedTicketIdx >= tickets.size) selectedTicketIdx = 0
        val mainTicket = tickets[selectedTicketIdx]

        binding.tvTicketPaketName.text = mainTicket.namaPaket
        binding.tvTicketStatusBadge.text = "✓ ${mainTicket.status}"
        binding.tvTicketCode.text = mainTicket.kodePemesanan
        binding.qrTicketView.setQrCode("${mainTicket.kodePemesanan}-${mainTicket.namaPemesan}")
        binding.tvTicketOwner.text = mainTicket.namaPemesan
        binding.tvTicketQty.text = "${mainTicket.jumlahPengunjung} Wisatawan (Maks. ${mainTicket.jatahAntreanAktif} Antrean)"
        binding.tvTicketDateTime.text = "📅 ${mainTicket.tanggalKunjungan} • ${mainTicket.jamOperasional}"

        binding.btnCopyTicketCode.setOnClickListener {
            copyToClipboard("Kode Tiket Jelajahin", mainTicket.kodePemesanan)
        }
        binding.btnSaveTicket.setOnClickListener {
            val detail = "E-Ticket Jelajahin Theme Park\nKode: ${mainTicket.kodePemesanan}\nPaket: ${mainTicket.namaPaket}\nPemesan: ${mainTicket.namaPemesan}\nJumlah: ${mainTicket.jumlahPengunjung} Wisatawan\nJadwal: ${mainTicket.tanggalKunjungan} (${mainTicket.jamOperasional})"
            copyToClipboard("E-Ticket Jelajahin", detail)
        }
        binding.btnShareTicket.setOnClickListener {
            val shareText = "E-Ticket Jelajahin Theme Park 🎢\nKode: ${mainTicket.kodePemesanan}\nPaket: ${mainTicket.namaPaket}\nTanggal: ${mainTicket.tanggalKunjungan}\nJumlah: ${mainTicket.jumlahPengunjung} Wisatawan"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "E-Ticket Jelajahin ${mainTicket.kodePemesanan}")
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(intent, "Bagikan E-Ticket"))
        }

        // Extra tickets switcher (if > 1)
        binding.extraTicketsContainer.removeAllViews()
        if (tickets.size > 1) {
            val inflater = LayoutInflater.from(requireContext())
            tickets.forEachIndexed { idx, t ->
                if (idx == selectedTicketIdx) return@forEachIndexed
                val row = inflater.inflate(R.layout.item_kawasan_compact, binding.extraTicketsContainer, false)
                row.findViewById<ImageView>(R.id.imgKawasan).setImageResource(R.drawable.img_jelajahin_logo)
                row.findViewById<TextView>(R.id.tvKawasanBadge).text = "TIKET #${idx + 1} • ${t.kodePemesanan}"
                row.findViewById<TextView>(R.id.tvKawasanTitle).text = t.namaPaket
                row.findViewById<TextView>(R.id.tvKawasanMeta1).text = "${t.namaPemesan} • ${t.jumlahPengunjung} Orang"
                row.findViewById<TextView>(R.id.tvKawasanMeta2).text = t.tanggalKunjungan
                row.setOnClickListener {
                    selectedTicketIdx = idx
                    renderTickets(tickets)
                }
                binding.extraTicketsContainer.addView(row)
            }
        }
    }

    private fun renderQueues() {
        val queues = JelajahinRepository.queues
        binding.tvActiveQueueCountBadge.text = "${queues.size} Aktif"
        binding.queuesListContainer.removeAllViews()
        binding.tvEmptyQueue.visibility = if (queues.isEmpty()) View.VISIBLE else View.GONE

        val inflater = LayoutInflater.from(requireContext())
        queues.forEach { slot ->
            if (slot.status == "GILIRAN_TIBA") {
                val b = ItemQueueReadyBinding.inflate(inflater, binding.queuesListContainer, false)
                b.imgReadyRide.setImageResource(slot.imageRes)
                b.tvReadyZone.text = slot.zona
                b.tvReadyName.text = slot.namaWahana
                b.tvReadyNumber.text = slot.nomorAntrean
                b.tvReadyCountdown.text = "Tersisa ${slot.estimasiMenit} Menit"
                b.tvReadyGroup.text = slot.grupLabel
                b.tvReadyWindow.text = slot.jendelaKedatangan
                b.tvReadyGate.text = "Masuk lewat ${slot.pintuMasuk}"
                b.btnReadyOpenQr.setOnClickListener {
                    DetailSheets.showQueueBarcodeSheet(requireActivity(), slot)
                }
                b.btnReadyCancel.setOnClickListener {
                    JelajahinRepository.cancelVirtualQueue(slot.id)
                    Toast.makeText(requireContext(), "Antrean ${slot.namaWahana} dibatalkan.", Toast.LENGTH_SHORT).show()
                }
                binding.queuesListContainer.addView(b.root)
            } else {
                val b = ItemQueueWaitingBinding.inflate(inflater, binding.queuesListContainer, false)
                b.imgWaitRide.setImageResource(slot.imageRes)
                b.tvWaitName.text = slot.namaWahana
                b.tvWaitZone.text = "${slot.zona} • ${slot.grupLabel}"
                b.tvWaitNumber.text = slot.nomorAntrean
                b.tvWaitGroup.text = slot.pintuMasuk.substringAfter("(").removeSuffix(")")
                b.tvWaitEstimate.text = "Estimasi Panggilan: ~${slot.estimasiMenit} Menit Lagi"
                b.tvWaitTime.text = slot.jendelaKedatangan.substringBefore(" -") + " WIB"
                b.tvWaitAhead.text = "${slot.posisiAntrean} grup di depan Anda • Silakan santai di area kuliner"
                b.btnWaitQr.setOnClickListener {
                    DetailSheets.showQueueBarcodeSheet(requireActivity(), slot)
                }
                b.btnWaitCancel.setOnClickListener {
                    JelajahinRepository.cancelVirtualQueue(slot.id)
                    Toast.makeText(requireContext(), "Antrean ${slot.namaWahana} dibatalkan.", Toast.LENGTH_SHORT).show()
                }
                binding.queuesListContainer.addView(b.root)
            }
        }
    }

    private fun renderKawasan() {
        val ctx = requireContext()
        val chips = listOf(
            binding.chipKawAcara to "Acara",
            binding.chipKawVenue to "Venue",
            binding.chipKawKuliner to "Kuliner",
            binding.chipKawPromo to "Promo",
            binding.chipKawBlog to "Blog"
        )
        chips.forEach { (tv, cat) ->
            val active = activeKawasanCat == cat
            tv.setBackgroundResource(if (active) R.drawable.bg_pill_navy else R.drawable.bg_pill_blue_soft)
            tv.setTextColor(ContextCompat.getColor(ctx, if (active) R.color.white else R.color.brand_navy))
        }

        val container = binding.kawasanFullListContainer
        container.removeAllViews()
        val inflater = LayoutInflater.from(ctx)
        val data = JelajahinRepository.portalData

        when (activeKawasanCat) {
            "Acara" -> data.acara.forEach { ac ->
                addKawasanCard(inflater, container, ac.imageRes, ac.kategori.uppercase(), ac.judul, "${ac.jadwal} • ${ac.jam}", ac.lokasi) {
                    DetailSheets.showAcaraDetail(requireActivity(), ac)
                }
            }
            "Venue" -> data.venue.forEach { vn ->
                addKawasanCard(inflater, container, vn.imageRes, vn.kategori.uppercase(), vn.nama, vn.hargaMulai, vn.area) {
                    DetailSheets.showVenueDetail(requireActivity(), vn)
                }
            }
            "Kuliner" -> data.kuliner.forEach { ku ->
                addKawasanCard(inflater, container, ku.imageRes, ku.kategori.uppercase(), ku.nama, "${ku.kisaranHarga} • ${ku.jamBuka}", ku.area) {
                    DetailSheets.showKulinerDetail(requireActivity(), ku)
                }
            }
            "Promo" -> data.promo.forEach { pr ->
                addKawasanCard(inflater, container, pr.imageRes, pr.diskonBadge.uppercase(), pr.judul, "Kode: ${pr.kodePromo} • ${pr.periode}", pr.ringkasan) {
                    DetailSheets.showPromoDetail(requireActivity(), pr)
                }
            }
            "Blog" -> data.blog.forEach { bl ->
                addKawasanCard(inflater, container, bl.imageRes, bl.kategori.uppercase(), bl.judul, "${bl.waktuBaca} • ${bl.tanggal}", bl.ringkasan) {
                    DetailSheets.showBlogDetail(requireActivity(), bl)
                }
            }
        }
    }

    private fun addKawasanCard(
        inflater: LayoutInflater,
        parent: ViewGroup,
        imgRes: Int,
        badge: String,
        title: String,
        meta1: String,
        meta2: String,
        onClick: () -> Unit
    ) {
        val card = inflater.inflate(R.layout.item_kawasan_compact, parent, false)
        card.findViewById<ImageView>(R.id.imgKawasan).setImageResource(imgRes)
        card.findViewById<TextView>(R.id.tvKawasanBadge).text = badge
        card.findViewById<TextView>(R.id.tvKawasanTitle).text = title
        card.findViewById<TextView>(R.id.tvKawasanMeta1).text = meta1
        card.findViewById<TextView>(R.id.tvKawasanMeta2).text = meta2
        card.setOnClickListener { onClick() }
        parent.addView(card)
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(requireContext(), "$label disalin!", Toast.LENGTH_SHORT).show()
    }
}
