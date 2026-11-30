package com.smktelkom.jelajahin.ui

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.smktelkom.jelajahin.MainActivity
import com.smktelkom.jelajahin.R
import com.smktelkom.jelajahin.data.BlogItem
import com.smktelkom.jelajahin.data.JelajahinRepository
import com.smktelkom.jelajahin.data.Wahana
import com.smktelkom.jelajahin.databinding.FragmentBerandaBinding
import com.smktelkom.jelajahin.databinding.ItemBlogCardBinding
import com.smktelkom.jelajahin.databinding.ItemHeroThumbBinding
import com.smktelkom.jelajahin.databinding.ItemPopularRideBinding

class BerandaFragment : Fragment() {

    private var _binding: FragmentBerandaBinding? = null
    private val binding get() = _binding!!

    private var currentHeroIndex = 0
    private var miniKawasanTab = 0 // 0=Acara, 1=Venue, 2=Kuliner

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
        _binding = FragmentBerandaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = activity as? MainActivity

        binding.topBar.btnTopSearch.setOnClickListener { main?.openWahanaWithSearch("") }
        binding.topBar.btnTopNotif.setOnClickListener { main?.showNotificationsSheet() }
        binding.topBar.btnTopProfile.setOnClickListener { main?.navigateToTab(R.id.nav_akun) }

        binding.cardParkStatus.setOnClickListener { main?.openTiketBooking() }

        binding.btnHeroPrev.setOnClickListener {
            val size = JelajahinRepository.portalData.wahana.size
            if (size > 0) {
                currentHeroIndex = (currentHeroIndex - 1 + size) % size
                renderHero()
            }
        }
        binding.btnHeroNext.setOnClickListener {
            val size = JelajahinRepository.portalData.wahana.size
            if (size > 0) {
                currentHeroIndex = (currentHeroIndex + 1) % size
                renderHero()
            }
        }
        binding.btnHeroDetail.setOnClickListener {
            JelajahinRepository.portalData.wahana.getOrNull(currentHeroIndex)?.let { w ->
                DetailSheets.showWahanaDetail(requireActivity(), w)
            }
        }
        binding.btnHeroBook.setOnClickListener { main?.openTiketBooking() }

        binding.quickTiketPromo.setOnClickListener { main?.openJelajah(2, "Promo") }
        binding.quickAntrean.setOnClickListener { main?.openJelajah(1, null) }
        binding.quickAcaraVenue.setOnClickListener { main?.openJelajah(2, "Acara") }
        binding.quickKuliner.setOnClickListener { main?.openJelajah(2, "Kuliner") }

        binding.btnSeeAllRides.setOnClickListener { main?.navigateToTab(R.id.nav_wahana) }
        binding.btnSeeAllPromo.setOnClickListener { main?.openJelajah(2, "Promo") }
        binding.btnClaimPromo.setOnClickListener {
            val promo = JelajahinRepository.portalData.promo.getOrNull(1)
                ?: JelajahinRepository.portalData.promo.firstOrNull()
            if (promo != null) {
                DetailSheets.showPromoDetail(requireActivity(), promo)
            } else {
                main?.openTiketBooking(paketId = 2)
            }
        }
        binding.btnSeeAllKawasan.setOnClickListener { main?.openJelajah(2, "Acara") }
        binding.btnSeeAllBlog.setOnClickListener { main?.openJelajah(2, "Blog") }

        binding.tabMiniAcara.setOnClickListener {
            miniKawasanTab = 0
            renderKawasanPreview()
        }
        binding.tabMiniVenue.setOnClickListener {
            miniKawasanTab = 1
            renderKawasanPreview()
        }
        binding.tabMiniKuliner.setOnClickListener {
            miniKawasanTab = 2
            renderKawasanPreview()
        }

        binding.rvHeroThumbs.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvBlogCards.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)

        JelajahinRepository.addListener(repoListener)
        renderAll()
    }

    override fun onDestroyView() {
        JelajahinRepository.removeListener(repoListener)
        _binding = null
        super.onDestroyView()
    }

    private fun renderAll() {
        val data = JelajahinRepository.portalData
        val today = data.kawasan.hariIni
        binding.tvParkStatusBadge.text = today.statusKawasan.uppercase()
        binding.tvParkQuota.text = "• Sisa ${JelajahinRepository.formatNumber(today.sisaKuota)} Kuota Hari Ini"
        binding.tvParkHours.text = "${data.kawasan.jamBuka} - ${data.kawasan.jamTutup}"

        renderHero()
        renderPopularRides(data.wahana.drop(1).take(3).ifEmpty { data.wahana.take(3) })

        val featuredPromo = data.promo.firstOrNull { it.kategori.equals("Bundling", true) }
            ?: data.promo.firstOrNull()
        if (featuredPromo != null) {
            binding.tvPromoBannerTitle.text = featuredPromo.judul
            binding.tvPromoBannerDesc.text =
                "${featuredPromo.ringkasan} Gunakan kode ${featuredPromo.kodePromo}."
        }
        binding.btnSeeAllPromo.text = "${data.promo.size} Promo ›"

        renderKawasanPreview()

        binding.rvBlogCards.adapter = BlogCardAdapter(data.blog) { article ->
            DetailSheets.showBlogDetail(requireActivity(), article)
        }
    }

    private fun renderHero() {
        val rides = JelajahinRepository.portalData.wahana
        if (rides.isEmpty()) return
        if (currentHeroIndex >= rides.size) currentHeroIndex = 0
        val ride = rides[currentHeroIndex]
        val ctx = requireContext()

        val minPrice = JelajahinRepository.portalData.paketTiket.minOfOrNull { it.harga } ?: 275000
        val idxStr = String.format("%02d", currentHeroIndex + 1)
        val totalStr = String.format("%02d", rides.size)

        binding.tvHeroIndex.text = idxStr
        binding.tvHeroCounter.text = "$idxStr / $totalStr"
        binding.tvHeroZone.text = "Zona ${ride.zona}"
        binding.tvHeroTitle.text = ride.namaWahana.uppercase()
        binding.tvHeroChipZone.text = when (ride.zona.lowercase()) {
            "ekstrem" -> "⚡ Ekstrem"
            "air" -> "🌊 Air"
            else -> "🎡 Keluarga"
        }
        binding.tvHeroChipHeight.text = "↕ ${ride.tinggiLabel}"
        binding.tvHeroChipDuration.text = "⏱ ${ride.durasiMenit} Menit"
        binding.tvHeroPrice.text = "Mulai ${JelajahinRepository.formatRupiah(minPrice)} /tiket"
        binding.tvHeroDesc.text = ride.deskripsi
        binding.imgHeroBg.setImageResource(ride.imageRes)

        if (ride.isLampuHijau) {
            binding.tvHeroLampStatus.text = "● Lampu Hijau | ${ride.estimasiLabel}"
            binding.tvHeroLampStatus.setBackgroundResource(R.drawable.bg_pill_green)
            binding.tvHeroLampStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_green_dark))
        } else {
            binding.tvHeroLampStatus.text = "● Lampu Merah | ${ride.estimasiLabel}"
            binding.tvHeroLampStatus.setBackgroundResource(R.drawable.bg_pill_red)
            binding.tvHeroLampStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_red_dark))
        }

        binding.rvHeroThumbs.adapter = HeroThumbAdapter(rides, currentHeroIndex) { pos ->
            currentHeroIndex = pos
            renderHero()
        }
    }

    private fun renderPopularRides(rides: List<Wahana>) {
        val ctx = requireContext()
        binding.popularRidesContainer.removeAllViews()
        val inflater = LayoutInflater.from(ctx)
        rides.forEach { ride ->
            val item = ItemPopularRideBinding.inflate(inflater, binding.popularRidesContainer, false)
            item.imgPopular.setImageResource(ride.imageRes)
            item.tvPopularZone.text = "Zona ${ride.zona}"
            item.tvPopularName.text = ride.namaWahana
            item.tvPopularDesc.text = ride.deskripsi
            item.tvPopularWait.text = "${ride.estimasiMenit} Mnt Antre"
            item.tvPopularHeight.text = ride.tinggiLabel

            if (ride.isLampuHijau) {
                item.tvPopularStatus.text = "Lampu Hijau • Antrean Virtual Aktif"
                item.tvPopularStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_green))
                item.ivPopularStatus.setColorFilter(ContextCompat.getColor(ctx, R.color.status_green))
            } else {
                item.tvPopularStatus.text = "Lampu Merah • Kloter ${ride.kloterBerjalan} Berjalan"
                item.tvPopularStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_red))
                item.ivPopularStatus.setColorFilter(ContextCompat.getColor(ctx, R.color.status_red))
            }

            item.root.setOnClickListener { DetailSheets.showWahanaDetail(requireActivity(), ride) }
            item.btnPopularQueue.setOnClickListener { DetailSheets.handleTakeQueue(requireActivity(), ride) }
            binding.popularRidesContainer.addView(item.root)
        }
    }

    private fun renderKawasanPreview() {
        val tabs = listOf(binding.tabMiniAcara, binding.tabMiniVenue, binding.tabMiniKuliner)
        tabs.forEachIndexed { idx, tv ->
            if (idx == miniKawasanTab) {
                tv.setBackgroundResource(R.drawable.bg_segmented_active)
                tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.brand_navy))
            } else {
                tv.setBackgroundColor(Color.TRANSPARENT)
                tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_muted))
            }
        }

        val container = binding.kawasanPreviewContainer
        container.removeAllViews()
        val data = JelajahinRepository.portalData
        val inflater = LayoutInflater.from(requireContext())

        when (miniKawasanTab) {
            0 -> data.acara.take(2).forEach { ac ->
                addMiniKawasanCard(
                    inflater, container, ac.imageRes, ac.kategori.uppercase(),
                    ac.judul, "${ac.jadwal} • ${ac.jam}", ac.lokasi
                ) { DetailSheets.showAcaraDetail(requireActivity(), ac) }
            }
            1 -> data.venue.take(2).forEach { vn ->
                addMiniKawasanCard(
                    inflater, container, vn.imageRes, vn.kategori.uppercase(),
                    vn.nama, vn.hargaMulai, vn.area
                ) { DetailSheets.showVenueDetail(requireActivity(), vn) }
            }
            else -> data.kuliner.take(2).forEach { ku ->
                addMiniKawasanCard(
                    inflater, container, ku.imageRes, ku.kategori.uppercase(),
                    ku.nama, "${ku.kisaranHarga} • ${ku.jamBuka}", ku.area
                ) { DetailSheets.showKulinerDetail(requireActivity(), ku) }
            }
        }
    }

    private fun addMiniKawasanCard(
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

    private class HeroThumbAdapter(
        private val items: List<Wahana>,
        private val selectedPos: Int,
        private val onSelect: (Int) -> Unit
    ) : RecyclerView.Adapter<HeroThumbAdapter.VH>() {

        inner class VH(val b: ItemHeroThumbBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemHeroThumbBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val w = items[position]
            val ctx = holder.itemView.context
            holder.b.imgThumb.setImageResource(w.imageRes)
            holder.b.tvThumbZone.text = "ZONA ${w.zona.uppercase()}"
            holder.b.tvThumbName.text = w.namaWahana
            holder.b.tvThumbHeight.text = w.tinggiLabel
            holder.b.tvCrowdBadge.text = w.crowdMeter

            when (w.crowdMeter.lowercase()) {
                "sepi" -> {
                    holder.b.tvCrowdBadge.setBackgroundResource(R.drawable.bg_pill_green)
                    holder.b.tvCrowdBadge.setTextColor(ContextCompat.getColor(ctx, R.color.status_green_dark))
                }
                "sedang" -> {
                    holder.b.tvCrowdBadge.setBackgroundResource(R.drawable.bg_pill_amber)
                    holder.b.tvCrowdBadge.setTextColor(ContextCompat.getColor(ctx, R.color.status_amber))
                }
                else -> {
                    holder.b.tvCrowdBadge.setBackgroundResource(R.drawable.bg_pill_red)
                    holder.b.tvCrowdBadge.setTextColor(ContextCompat.getColor(ctx, R.color.status_red_dark))
                }
            }

            val card = holder.b.cardThumb as MaterialCardView
            if (position == selectedPos) {
                card.strokeColor = ContextCompat.getColor(ctx, R.color.brand_gold)
                card.strokeWidth = (2.5f * ctx.resources.displayMetrics.density).toInt()
            } else {
                card.strokeColor = ContextCompat.getColor(ctx, R.color.brand_blue_border)
                card.strokeWidth = (1f * ctx.resources.displayMetrics.density).toInt()
            }

            holder.itemView.setOnClickListener { onSelect(position) }
        }
    }

    private class BlogCardAdapter(
        private val items: List<BlogItem>,
        private val onClick: (BlogItem) -> Unit
    ) : RecyclerView.Adapter<BlogCardAdapter.VH>() {

        inner class VH(val b: ItemBlogCardBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemBlogCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.b.imgBlog.setImageResource(item.imageRes)
            holder.b.tvBlogCategory.text = item.kategori.uppercase()
            holder.b.tvBlogTitle.text = item.judul
            holder.b.tvBlogMeta.text = "${item.waktuBaca} • ${item.tanggal}"
            holder.itemView.setOnClickListener { onClick(item) }
        }
    }
}
