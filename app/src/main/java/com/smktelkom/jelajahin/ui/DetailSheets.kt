package com.smktelkom.jelajahin.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.smktelkom.jelajahin.MainActivity
import com.smktelkom.jelajahin.R
import com.smktelkom.jelajahin.data.AcaraItem
import com.smktelkom.jelajahin.data.BlogItem
import com.smktelkom.jelajahin.data.JelajahinRepository
import com.smktelkom.jelajahin.data.KulinerItem
import com.smktelkom.jelajahin.data.PromoItem
import com.smktelkom.jelajahin.data.VenueItem
import com.smktelkom.jelajahin.data.VirtualQueueSlot
import com.smktelkom.jelajahin.data.Wahana
import com.smktelkom.jelajahin.databinding.SheetDetailGenericBinding
import com.smktelkom.jelajahin.databinding.SheetQueueBarcodeBinding

object DetailSheets {

    fun handleTakeQueue(activity: Activity, w: Wahana) {
        if (JelajahinRepository.currentUser == null) {
            Toast.makeText(
                activity,
                "Masuk akun terlebih dahulu untuk mengambil antrean virtual.",
                Toast.LENGTH_LONG
            ).show()
            (activity as? MainActivity)?.navigateToTab(R.id.nav_akun)
            return
        }
        JelajahinRepository.takeVirtualQueue(w).onSuccess { slot ->
            Toast.makeText(
                activity,
                "Antrean ${slot.nomorAntrean} untuk ${w.namaWahana} berhasil diambil!",
                Toast.LENGTH_LONG
            ).show()
            (activity as? MainActivity)?.openJelajah(1, null)
        }.onFailure { err ->
            Toast.makeText(activity, err.message, Toast.LENGTH_LONG).show()
        }
    }

    fun showWahanaDetail(activity: Activity, w: Wahana) {
        val dialog = BottomSheetDialog(activity, R.style.Jelajahin_BottomSheetDialog)
        val b = SheetDetailGenericBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        b.imgSheetHero.setImageResource(w.imageRes)
        b.tvSheetBadge1.text = "ZONA ${w.zona.uppercase()}"
        b.tvSheetBadge2.visibility = View.VISIBLE
        b.tvSheetBadge2.text = if (w.isLampuHijau) "● LAMPU HIJAU · SIAP" else "● LAMPU MERAH · BERMAIN"
        b.tvSheetTitle.text = w.namaWahana
        b.tvSheetSubtitle.text = "Tingkat Keramaian: ${w.estimasiLabel}"
        b.tvSheetSpecs.text =
            "↕ Tinggi Minimal: ${w.tinggiLabel}\n" +
            "👥 Kapasitas Kloter: ${w.kapasitasKloter} kursi\n" +
            "⏱ Durasi Main: ${w.durasiMenit} menit\n" +
            "🎟 Kloter Berjalan: Kloter ${w.kloterBerjalan} (${w.jumlahAntreanAktif} mengantre)\n" +
            "🧒 Kategori Usia: ${w.kategoriUsia}"
        b.tvSheetBody.text = w.deskripsi

        val isLoggedIn = JelajahinRepository.currentUser != null
        b.btnSheetPrimary.text = if (isLoggedIn) "Ambil Antrean Virtual Sekarang" else "Masuk Akun untuk Ambil Antrean"
        b.btnSheetPrimary.setOnClickListener {
            dialog.dismiss()
            if (!isLoggedIn) {
                (activity as? MainActivity)?.navigateToTab(R.id.nav_akun)
                return@setOnClickListener
            }
            JelajahinRepository.takeVirtualQueue(w).onSuccess { slot ->
                Toast.makeText(activity, "Antrean ${slot.nomorAntrean} berhasil diambil!", Toast.LENGTH_LONG).show()
                (activity as? MainActivity)?.openJelajah(1, null)
            }.onFailure { err ->
                Toast.makeText(activity, err.message, Toast.LENGTH_LONG).show()
            }
        }
        b.btnSheetSecondary.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    fun showPromoDetail(activity: Activity, pr: PromoItem) {
        val dialog = BottomSheetDialog(activity, R.style.Jelajahin_BottomSheetDialog)
        val b = SheetDetailGenericBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        b.imgSheetHero.setImageResource(pr.imageRes)
        b.tvSheetBadge1.text = pr.kategori.uppercase()
        b.tvSheetBadge2.visibility = View.VISIBLE
        b.tvSheetBadge2.text = pr.diskonBadge.uppercase()
        b.tvSheetTitle.text = pr.judul
        b.tvSheetSubtitle.text = "Periode: ${pr.periode}"
        b.tvSheetSpecs.text = "🏷 Kode Promo: ${pr.kodePromo}\n📋 Ketentuan: ${pr.ketentuan}"
        b.tvSheetBody.text = pr.ringkasan

        b.btnSheetPrimary.text = "Gunakan Kode ${pr.kodePromo} & Pesan Tiket"
        b.btnSheetPrimary.setOnClickListener {
            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Kode Promo", pr.kodePromo))
            dialog.dismiss()
            Toast.makeText(activity, "Kode ${pr.kodePromo} diterapkan ke pemesanan!", Toast.LENGTH_SHORT).show()
            val paketId = if (pr.kodePromo == "BUNDLINGCEPAT") 2 else null
            (activity as? MainActivity)?.openTiketBooking(paketId = paketId, promoCode = pr.kodePromo)
        }
        b.btnSheetSecondary.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    fun showAcaraDetail(activity: Activity, ac: AcaraItem) {
        val dialog = BottomSheetDialog(activity, R.style.Jelajahin_BottomSheetDialog)
        val b = SheetDetailGenericBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        b.imgSheetHero.setImageResource(ac.imageRes)
        b.tvSheetBadge1.text = ac.kategori.uppercase()
        b.tvSheetTitle.text = ac.judul
        b.tvSheetSubtitle.text = "${ac.jadwal} • ${ac.jam}"
        b.tvSheetSpecs.text = "📍 Lokasi: ${ac.lokasi}\n📅 Jadwal: ${ac.jadwal}\n⏰ Jam Pertunjukan: ${ac.jam}"
        b.tvSheetBody.text = ac.ringkasan

        b.btnSheetPrimary.text = "Pesan Tiket Kunjungan"
        b.btnSheetPrimary.setOnClickListener {
            dialog.dismiss()
            (activity as? MainActivity)?.openTiketBooking()
        }
        b.btnSheetSecondary.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    fun showVenueDetail(activity: Activity, vn: VenueItem) {
        val dialog = BottomSheetDialog(activity, R.style.Jelajahin_BottomSheetDialog)
        val b = SheetDetailGenericBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        b.imgSheetHero.setImageResource(vn.imageRes)
        b.tvSheetBadge1.text = vn.kategori.uppercase()
        b.tvSheetTitle.text = vn.nama
        b.tvSheetSubtitle.text = vn.hargaMulai
        b.tvSheetSpecs.text = "📍 Area: ${vn.area}\n✨ Fasilitas: ${vn.fasilitas}"
        b.tvSheetBody.text = vn.ringkasan

        b.btnSheetPrimary.text = "Hubungi Reservasi (021) 5000-7788"
        b.btnSheetPrimary.setOnClickListener {
            dialog.dismiss()
            Toast.makeText(activity, "Reservasi ${vn.nama}: hubungi (021) 5000-7788 atau loket kawasan.", Toast.LENGTH_LONG).show()
        }
        b.btnSheetSecondary.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    fun showKulinerDetail(activity: Activity, ku: KulinerItem) {
        val dialog = BottomSheetDialog(activity, R.style.Jelajahin_BottomSheetDialog)
        val b = SheetDetailGenericBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        b.imgSheetHero.setImageResource(ku.imageRes)
        b.tvSheetBadge1.text = ku.kategori.uppercase()
        b.tvSheetTitle.text = ku.nama
        b.tvSheetSubtitle.text = ku.kisaranHarga
        b.tvSheetSpecs.text =
            "📍 Lokasi: ${ku.area}\n" +
            "⏰ Jam Buka: ${ku.jamBuka}\n" +
            "🍽 Menu Andalan: ${ku.menuAndalan}"
        b.tvSheetBody.text = "Nikmati sajian favorit di ${ku.nama} selagi menunggu panggilan antrean virtual wahana di Jelajahin Theme Park."

        b.btnSheetPrimary.text = "Lihat Promo Kuliner & Tiket"
        b.btnSheetPrimary.setOnClickListener {
            dialog.dismiss()
            (activity as? MainActivity)?.openJelajah(2, "Promo")
        }
        b.btnSheetSecondary.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    fun showBlogDetail(activity: Activity, bl: BlogItem) {
        val dialog = BottomSheetDialog(activity, R.style.Jelajahin_BottomSheetDialog)
        val b = SheetDetailGenericBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        b.imgSheetHero.setImageResource(bl.imageRes)
        b.tvSheetBadge1.text = bl.kategori.uppercase()
        b.tvSheetTitle.text = bl.judul
        b.tvSheetSubtitle.text = "${bl.tanggal} • ${bl.waktuBaca}"
        b.tvSheetSpecs.text = bl.ringkasan
        b.tvSheetBody.text = bl.isi.joinToString("\n\n")

        b.btnSheetPrimary.text = "Eksplor Katalog Wahana"
        b.btnSheetPrimary.setOnClickListener {
            dialog.dismiss()
            (activity as? MainActivity)?.navigateToTab(R.id.nav_wahana)
        }
        b.btnSheetSecondary.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    fun showQueueBarcodeSheet(activity: Activity, slot: VirtualQueueSlot) {
        val dialog = BottomSheetDialog(activity, R.style.Jelajahin_BottomSheetDialog)
        val b = SheetQueueBarcodeBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        b.tvQrSheetBadge.text = if (slot.status == "GILIRAN_TIBA") "🔔 GILIRAN ANDA TIBA!" else "ANTRIAN VIRTUAL AKTIF"
        b.tvQrSheetTitle.text = slot.namaWahana
        b.tvQrSheetNumber.text = slot.nomorAntrean
        b.qrSheetCodeView.setQrCode("${slot.nomorAntrean}-${slot.wahanaId}-${slot.grupLabel}")
        b.tvQrSheetMeta.text = "${slot.grupLabel}\nJendela Kedatangan: ${slot.jendelaKedatangan}\n${slot.pintuMasuk}"
        b.btnQrSheetClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    fun showNotificationsSheet(activity: Activity) {
        val dialog = BottomSheetDialog(activity, R.style.Jelajahin_BottomSheetDialog)
        val b = SheetDetailGenericBinding.inflate(LayoutInflater.from(activity))
        dialog.setContentView(b.root)

        val today = JelajahinRepository.portalData.kawasan.hariIni
        val queues = JelajahinRepository.queues
        val queueMsg = if (queues.isEmpty()) {
            "Belum ada antrean virtual aktif. Ambil slot di tab Wahana agar tidak antre lama."
        } else {
            queues.joinToString("\n") { "• ${it.namaWahana} (${it.nomorAntrean}) — ${if (it.status == "GILIRAN_TIBA") "Giliran Tiba!" else "Estimasi ~${it.estimasiMenit} mnt"}" }
        }

        b.imgSheetHero.visibility = View.GONE
        b.tvSheetBadge1.text = "NOTIFIKASI REAL-TIME"
        b.tvSheetTitle.text = "Info Kawasan & Antrean"
        b.tvSheetSubtitle.text = JelajahinRepository.portalData.lastUpdatedLabel
        b.tvSheetSpecs.text =
            "🟢 Status Kawasan: ${today.statusKawasan} (${JelajahinRepository.portalData.kawasan.jamBuka} - ${JelajahinRepository.portalData.kawasan.jamTutup} WIB)\n" +
            "🎟 Kuota Hari Ini: Sisa ${JelajahinRepository.formatNumber(today.sisaKuota)} dari ${JelajahinRepository.formatNumber(today.kuotaMaksimal)}"
        b.tvSheetBody.text = "Status Antrean Virtual:\n$queueMsg\n\nPromo Aktif:\n• Gunakan PAGIJELAJAH40 untuk diskon Rp 40.000/tiket\n• Gunakan JELAJAHPELAJAR20 untuk hemat 20% (min. 4 tiket)"

        b.btnSheetPrimary.text = "Buka E-Ticket & Antrean"
        b.btnSheetPrimary.setOnClickListener {
            dialog.dismiss()
            (activity as? MainActivity)?.openJelajah(1, null)
        }
        b.btnSheetSecondary.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }
}
