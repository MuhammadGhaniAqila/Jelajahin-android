package com.smktelkom.jelajahin.ui

import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.smktelkom.jelajahin.MainActivity
import com.smktelkom.jelajahin.R
import com.smktelkom.jelajahin.data.JelajahinRepository
import com.smktelkom.jelajahin.data.PaketTiket
import com.smktelkom.jelajahin.data.ParkQuotaDay
import com.smktelkom.jelajahin.databinding.FragmentTiketBinding
import com.smktelkom.jelajahin.databinding.ItemQuotaDayBinding
import com.smktelkom.jelajahin.databinding.ItemTicketPackageBinding

class TiketFragment : Fragment() {

    private var _binding: FragmentTiketBinding? = null
    private val binding get() = _binding!!

    private var currentStep = 2 // 2 = Tanggal & Paket, 3 = Pemesan, 4 = Bayar
    private var selectedDateIndex = 0
    private var selectedPaketId = 2 // default Bundling Prioritas
    private var selectedQty = 2
    private var appliedPromoCode: String? = null
    private var selectedPaymentMethod = "QRIS Instan"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTiketBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = activity as? MainActivity

        // Consume pending selections from Beranda / Promo
        JelajahinRepository.pendingSelectedPaketId?.let {
            selectedPaketId = it
            JelajahinRepository.pendingSelectedPaketId = null
        }
        JelajahinRepository.pendingPromoCode?.let { code ->
            appliedPromoCode = code
            binding.etPromoCode.setText(code)
            JelajahinRepository.pendingPromoCode = null
        }

        // Default to first available paket if selectedPaketId not found
        val pakets = JelajahinRepository.portalData.paketTiket
        if (pakets.none { it.id == selectedPaketId } && pakets.isNotEmpty()) {
            selectedPaketId = pakets.first().id
        }

        binding.rvQuotaDates.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)

        binding.btnTiketProfile.setOnClickListener { main?.navigateToTab(R.id.nav_akun) }
        binding.btnBackStep.setOnClickListener {
            when (currentStep) {
                4 -> {
                    currentStep = 3
                    renderStep()
                }
                3 -> {
                    currentStep = 2
                    renderStep()
                }
                else -> main?.navigateToTab(R.id.nav_beranda)
            }
        }

        binding.btnApplyPromo.setOnClickListener {
            val code = binding.etPromoCode.text?.toString()?.trim()?.uppercase().orEmpty()
            appliedPromoCode = code.ifEmpty { null }
            updateCheckoutBar()
        }

        binding.btnGoLoginFromBooking.setOnClickListener {
            main?.navigateToTab(R.id.nav_akun)
        }

        binding.cardPayQris.setOnClickListener {
            selectedPaymentMethod = "QRIS Instan"
            renderPaymentOptions()
        }
        binding.cardPayVa.setOnClickListener {
            selectedPaymentMethod = "Virtual Account"
            renderPaymentOptions()
        }

        binding.btnCheckoutAction.setOnClickListener { handleCheckoutAction() }

        // Pre-fill visitor fields if logged in
        JelajahinRepository.currentUser?.let { u ->
            binding.etVisitorName.setText(u.namaLengkap)
            binding.etVisitorEmail.setText(u.email)
            binding.etVisitorWa.setText(u.noWa)
        }

        renderDates()
        renderPackages()
        renderPaymentOptions()
        renderStep()
        updateCheckoutBar()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun getSelectedDate(): ParkQuotaDay {
        val list = JelajahinRepository.portalData.kawasan.kalenderKuota
        return list.getOrElse(selectedDateIndex) { JelajahinRepository.portalData.kawasan.hariIni }
    }

    private fun getSelectedPaket(): PaketTiket {
        val list = JelajahinRepository.portalData.paketTiket
        return list.firstOrNull { it.id == selectedPaketId } ?: list.first()
    }

    private fun renderDates() {
        val dates = JelajahinRepository.portalData.kawasan.kalenderKuota
        binding.rvQuotaDates.adapter = QuotaDateAdapter(dates, selectedDateIndex) { idx ->
            selectedDateIndex = idx
            renderDates()
        }
        val d = getSelectedDate()
        binding.tvSelectedDateQuota.text =
            "${JelajahinRepository.formatNumber(d.sisaKuota)} Kuota Tersedia • Pemesanan ditutup 23:59 WIB"
    }

    private fun renderPackages() {
        val pakets = JelajahinRepository.portalData.paketTiket
        binding.tvPaketCount.text = "${pakets.size} Opsi"
        binding.packagesContainer.removeAllViews()

        val inflater = LayoutInflater.from(requireContext())
        val ctx = requireContext()

        pakets.forEach { paket ->
            val b = ItemTicketPackageBinding.inflate(inflater, binding.packagesContainer, false)
            val isSelected = paket.id == selectedPaketId
            val qtyForCard = if (isSelected) selectedQty else 0

            b.viewGoldTopBar.visibility = if (isSelected && paket.isBundle) View.VISIBLE else View.GONE
            b.tvPkgBadgeMain.text = paket.badgeUtama
            if (paket.isBundle) {
                b.tvPkgBadgeMain.setBackgroundResource(R.drawable.bg_pill_gold)
                b.tvPkgBadgeMain.setTextColor(ContextCompat.getColor(ctx, R.color.brand_gold_dark))
            } else {
                b.tvPkgBadgeMain.setBackgroundResource(R.drawable.bg_pill_blue_soft)
                b.tvPkgBadgeMain.setTextColor(ContextCompat.getColor(ctx, R.color.brand_navy))
            }

            if (paket.badgePromo != null) {
                b.tvPkgBadgeSecond.visibility = View.VISIBLE
                b.tvPkgBadgeSecond.text = paket.badgePromo
            } else {
                b.tvPkgBadgeSecond.visibility = View.GONE
            }

            b.tvPkgTitle.text = paket.namaPaket
            b.tvPkgDesc.text = paket.deskripsi
            b.tvPkgPrice.text = JelajahinRepository.formatRupiah(paket.harga)
            if (paket.hargaCoret != null) {
                b.tvPkgStrike.visibility = View.VISIBLE
                b.tvPkgStrike.text = JelajahinRepository.formatRupiah(paket.hargaCoret)
                b.tvPkgStrike.paintFlags = b.tvPkgStrike.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                b.tvPkgStrike.visibility = View.GONE
            }

            b.tvPkgFeatures.text = paket.fasilitas.joinToString("\n") { "✓  $it" }
            b.tvPkgQty.text = qtyForCard.toString()

            val card = b.cardPackage as MaterialCardView
            if (isSelected) {
                card.strokeColor = ContextCompat.getColor(ctx, R.color.brand_blue)
                card.strokeWidth = (2 * ctx.resources.displayMetrics.density).toInt()
                b.ivPkgSelected.setImageResource(R.drawable.ic_check_circle)
                b.ivPkgSelected.setColorFilter(ContextCompat.getColor(ctx, R.color.brand_blue))
            } else {
                card.strokeColor = ContextCompat.getColor(ctx, R.color.brand_blue_border)
                card.strokeWidth = (1 * ctx.resources.displayMetrics.density).toInt()
                b.ivPkgSelected.setImageResource(R.drawable.ic_plus)
                b.ivPkgSelected.setColorFilter(ContextCompat.getColor(ctx, R.color.text_muted))
            }

            card.setOnClickListener {
                if (selectedPaketId != paket.id) {
                    selectedPaketId = paket.id
                    if (selectedQty == 0) selectedQty = 1
                    renderPackages()
                    updateCheckoutBar()
                }
            }

            b.btnQtyPlus.setOnClickListener {
                if (selectedPaketId != paket.id) {
                    selectedPaketId = paket.id
                    selectedQty = 1
                } else if (selectedQty < 10) {
                    selectedQty++
                } else {
                    Toast.makeText(ctx, "Maksimal 10 tiket per transaksi.", Toast.LENGTH_SHORT).show()
                }
                renderPackages()
                updateCheckoutBar()
            }

            b.btnQtyMinus.setOnClickListener {
                if (selectedPaketId == paket.id && selectedQty > 1) {
                    selectedQty--
                    renderPackages()
                    updateCheckoutBar()
                }
            }

            binding.packagesContainer.addView(b.root)
        }
    }

    private fun renderStep() {
        val ctx = requireContext()
        binding.layoutStepPackages.visibility = if (currentStep == 2) View.VISIBLE else View.GONE
        binding.layoutStepVisitor.visibility = if (currentStep == 3) View.VISIBLE else View.GONE
        binding.layoutStepPayment.visibility = if (currentStep == 4) View.VISIBLE else View.GONE

        binding.cardGuestPrompt.visibility =
            if (JelajahinRepository.currentUser == null) View.VISIBLE else View.GONE

        // Update stepper indicators
        fun styleCircle(tv: android.widget.TextView, label: android.widget.TextView, num: Int) {
            when {
                num < currentStep -> {
                    tv.text = "✓"
                    tv.setBackgroundResource(R.drawable.bg_dot_green)
                    tv.setTextColor(ContextCompat.getColor(ctx, R.color.white))
                    label.setTextColor(ContextCompat.getColor(ctx, R.color.status_green))
                }
                num == currentStep -> {
                    tv.text = num.toString()
                    tv.setBackgroundResource(R.drawable.bg_circle_navy)
                    tv.setTextColor(ContextCompat.getColor(ctx, R.color.white))
                    label.setTextColor(ContextCompat.getColor(ctx, R.color.brand_blue))
                }
                else -> {
                    tv.text = num.toString()
                    tv.setBackgroundResource(R.drawable.bg_pill_blue_soft)
                    tv.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
                    label.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
                }
            }
        }
        styleCircle(binding.stepCircle1, binding.stepLabel1, 1)
        styleCircle(binding.stepCircle2, binding.stepLabel2, 2)
        styleCircle(binding.stepCircle3, binding.stepLabel3, 3)
        styleCircle(binding.stepCircle4, binding.stepLabel4, 4)

        binding.btnCheckoutAction.text = when (currentStep) {
            2 -> "Lanjut ke Data →"
            3 -> "Lanjut ke Bayar →"
            else -> "Bayar & Terbitkan →"
        }

        if (currentStep == 4) {
            val paket = getSelectedPaket()
            val date = getSelectedDate()
            val subtotal = paket.harga * selectedQty
            val (disc, _) = JelajahinRepository.calculatePromoDiscount(
                appliedPromoCode, subtotal, selectedQty, paket.isBundle
            )
            val total = (subtotal - disc).coerceAtLeast(0)
            val nama = binding.etVisitorName.text?.toString()?.trim().orEmpty()
                .ifEmpty { JelajahinRepository.currentUser?.namaLengkap ?: "Pengunjung Jelajahin" }

            val promoLine = if (disc > 0) "\nDiskon Promo (${appliedPromoCode}): -${JelajahinRepository.formatRupiah(disc)}" else ""
            binding.tvSummaryDetails.text =
                "Tanggal Kunjungan: ${date.labelHari}, ${date.labelTanggal} 2026\n" +
                "Paket: ${paket.namaPaket}\n" +
                "Pemesan: $nama\n" +
                "Jumlah: $selectedQty Pengunjung × ${JelajahinRepository.formatRupiah(paket.harga)}" +
                promoLine +
                "\nTotal Tagihan: ${JelajahinRepository.formatRupiah(total)}"
        }

        binding.scrollBooking.smoothScrollTo(0, 0)
    }

    private fun renderPaymentOptions() {
        val ctx = requireContext()
        val isQris = selectedPaymentMethod == "QRIS Instan"
        binding.cardPayQris.strokeColor = ContextCompat.getColor(ctx, if (isQris) R.color.brand_blue else R.color.brand_blue_border)
        binding.cardPayQris.strokeWidth = ((if (isQris) 2 else 1) * ctx.resources.displayMetrics.density).toInt()
        binding.ivCheckQris.setColorFilter(ContextCompat.getColor(ctx, if (isQris) R.color.brand_blue else R.color.brand_blue_border))

        binding.cardPayVa.strokeColor = ContextCompat.getColor(ctx, if (!isQris) R.color.brand_blue else R.color.brand_blue_border)
        binding.cardPayVa.strokeWidth = ((if (!isQris) 2 else 1) * ctx.resources.displayMetrics.density).toInt()
        binding.ivCheckVa.setColorFilter(ContextCompat.getColor(ctx, if (!isQris) R.color.brand_blue else R.color.brand_blue_border))
    }

    private fun updateCheckoutBar() {
        val paket = getSelectedPaket()
        val subtotal = paket.harga * selectedQty
        val (disc, feedback) = JelajahinRepository.calculatePromoDiscount(
            appliedPromoCode, subtotal, selectedQty, paket.isBundle
        )
        val total = (subtotal - disc).coerceAtLeast(0)

        binding.tvBottomTotalLabel.text = "TOTAL TAGIHAN ($selectedQty ORANG)"
        binding.tvBottomTotalAmount.text = JelajahinRepository.formatRupiah(total)

        if (disc > 0) {
            binding.tvBottomOriginalAmount.visibility = View.VISIBLE
            binding.tvBottomOriginalAmount.text = JelajahinRepository.formatRupiah(subtotal)
            binding.tvBottomOriginalAmount.paintFlags =
                binding.tvBottomOriginalAmount.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            binding.tvBottomOriginalAmount.visibility = View.GONE
        }

        if (feedback != null) {
            binding.tvPromoFeedback.visibility = View.VISIBLE
            binding.tvPromoFeedback.text = feedback
            binding.tvPromoFeedback.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (disc > 0) R.color.status_green else R.color.status_red
                )
            )
        } else {
            binding.tvPromoFeedback.visibility = View.GONE
        }
    }

    private fun handleCheckoutAction() {
        when (currentStep) {
            2 -> {
                currentStep = 3
                renderStep()
            }
            3 -> {
                val nama = binding.etVisitorName.text?.toString()?.trim().orEmpty()
                val email = binding.etVisitorEmail.text?.toString()?.trim().orEmpty()
                if (nama.isEmpty()) {
                    binding.etVisitorName.error = "Masukkan nama lengkap pemesan"
                    return
                }
                if (email.isEmpty()) {
                    binding.etVisitorEmail.error = "Masukkan email aktif"
                    return
                }
                // Auto sign in visitor locally if guest so ticket persists seamlessly
                if (JelajahinRepository.currentUser == null) {
                    JelajahinRepository.login(email, nama)
                }
                currentStep = 4
                renderStep()
            }
            4 -> {
                val paket = getSelectedPaket()
                val day = getSelectedDate()
                val subtotal = paket.harga * selectedQty
                val (disc, _) = JelajahinRepository.calculatePromoDiscount(
                    appliedPromoCode, subtotal, selectedQty, paket.isBundle
                )
                val total = (subtotal - disc).coerceAtLeast(0)
                val nama = binding.etVisitorName.text?.toString()?.trim().orEmpty()
                    .ifEmpty { JelajahinRepository.currentUser?.namaLengkap ?: "Pengunjung Jelajahin" }

                val ticket = JelajahinRepository.createTicketBooking(
                    paket = paket,
                    day = day,
                    qty = selectedQty,
                    namaPemesan = nama,
                    metodeBayar = selectedPaymentMethod,
                    kodePromo = if (disc > 0) appliedPromoCode else null,
                    totalBayar = total
                )
                Toast.makeText(
                    requireContext(),
                    "Pembayaran $selectedPaymentMethod berhasil! E-Ticket ${ticket.kodePemesanan} aktif.",
                    Toast.LENGTH_LONG
                ).show()
                (activity as? MainActivity)?.openJelajah(0, null)
            }
        }
    }

    private class QuotaDateAdapter(
        private val days: List<ParkQuotaDay>,
        private val selectedIdx: Int,
        private val onSelect: (Int) -> Unit
    ) : RecyclerView.Adapter<QuotaDateAdapter.VH>() {

        inner class VH(val b: ItemQuotaDayBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemQuotaDayBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun getItemCount() = days.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val d = days[position]
            val ctx = holder.itemView.context
            val isSelected = position == selectedIdx

            holder.b.tvDateTitle.text = "${d.labelHari}, ${d.labelTanggal}"
            holder.b.tvDateQuota.text = "Sisa ${JelajahinRepository.formatNumber(d.sisaKuota)} kuota"

            val card = holder.b.cardDate as MaterialCardView
            if (isSelected) {
                card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.brand_navy))
                card.strokeColor = ContextCompat.getColor(ctx, R.color.brand_navy)
                holder.b.tvDateBadge.text = "PILIHAN ANDA"
                holder.b.tvDateBadge.setBackgroundResource(R.drawable.bg_pill_gold)
                holder.b.tvDateBadge.setTextColor(ContextCompat.getColor(ctx, R.color.brand_gold_dark))
                holder.b.tvDateTitle.setTextColor(ContextCompat.getColor(ctx, R.color.white))
                holder.b.tvDateQuota.setTextColor(ContextCompat.getColor(ctx, R.color.brand_blue_soft))
            } else {
                card.setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.white))
                card.strokeColor = ContextCompat.getColor(ctx, R.color.brand_blue_border)
                if (d.isWeekend) {
                    holder.b.tvDateBadge.text = "WEEKEND"
                    holder.b.tvDateBadge.setBackgroundResource(R.drawable.bg_pill_red)
                    holder.b.tvDateBadge.setTextColor(ContextCompat.getColor(ctx, R.color.status_red_dark))
                } else {
                    holder.b.tvDateBadge.text = "TERSEDIA"
                    holder.b.tvDateBadge.setBackgroundResource(R.drawable.bg_pill_blue_soft)
                    holder.b.tvDateBadge.setTextColor(ContextCompat.getColor(ctx, R.color.brand_blue))
                }
                holder.b.tvDateTitle.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                holder.b.tvDateQuota.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            }

            holder.itemView.setOnClickListener { onSelect(position) }
        }
    }
}
