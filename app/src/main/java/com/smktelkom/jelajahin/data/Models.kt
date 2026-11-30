package com.smktelkom.jelajahin.data

import androidx.annotation.DrawableRes

data class ParkQuotaDay(
    val tanggal: String,
    val labelHari: String,
    val labelTanggal: String,
    val isWeekend: Boolean,
    val kuotaMaksimal: Int,
    val kuotaTerpakai: Int,
    val sisaKuota: Int,
    val statusKawasan: String
)

data class KawasanInfo(
    val namaKawasan: String,
    val jamBuka: String,
    val jamTutup: String,
    val hariIni: ParkQuotaDay,
    val kalenderKuota: List<ParkQuotaDay>
)

data class PaketTiket(
    val id: Int,
    val namaPaket: String,
    val deskripsi: String,
    val harga: Int,
    val hargaCoret: Int?,
    val jatahAntreanAktif: Int,
    val isBundle: Boolean,
    val badgeUtama: String,
    val badgePromo: String?,
    val fasilitas: List<String>
)

data class Wahana(
    val id: Int,
    val namaWahana: String,
    val zona: String,
    val deskripsi: String,
    val gambarUrl: String,
    @DrawableRes val imageRes: Int,
    val tinggiMinimalCm: Int,
    val kategoriUsia: String,
    val kapasitasKloter: Int,
    val durasiMenit: Int,
    val statusLampu: String,
    val crowdMeter: String,
    val kloterBerjalan: Int,
    val jumlahAntreanAktif: Int
) {
    val isLampuHijau: Boolean
        get() = statusLampu.equals("Hijau", ignoreCase = true)

    val estimasiMenit: Int
        get() = when (crowdMeter.lowercase()) {
            "sepi" -> 8
            "sedang" -> 18
            else -> 35
        }

    val estimasiLabel: String
        get() = when (crowdMeter.lowercase()) {
            "sepi" -> "Sepi (<10 mnt)"
            "sedang" -> "Sedang (10-25 mnt)"
            else -> "Padat (>30 mnt)"
        }

    val tinggiLabel: String
        get() = if (tinggiMinimalCm <= 0) "Semua Tinggi" else "Min. $tinggiMinimalCm cm"

    fun isEligibleForHeight(heightCm: Int?): Boolean {
        if (heightCm == null || heightCm <= 0) return true
        return heightCm >= tinggiMinimalCm
    }

    val kodeSingkat: String
        get() = namaWahana
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "WL" }
}

data class PromoItem(
    val id: Int,
    val judul: String,
    val kategori: String,
    val diskonBadge: String,
    val periode: String,
    val kodePromo: String,
    val ringkasan: String,
    val ketentuan: String,
    @DrawableRes val imageRes: Int
)

data class AcaraItem(
    val id: Int,
    val judul: String,
    val kategori: String,
    val lokasi: String,
    val jadwal: String,
    val jam: String,
    val ringkasan: String,
    @DrawableRes val imageRes: Int
)

data class VenueItem(
    val id: Int,
    val nama: String,
    val kategori: String,
    val area: String,
    val hargaMulai: String,
    val fasilitas: String,
    val ringkasan: String,
    @DrawableRes val imageRes: Int
)

data class KulinerItem(
    val id: Int,
    val nama: String,
    val kategori: String,
    val area: String,
    val jamBuka: String,
    val kisaranHarga: String,
    val menuAndalan: String,
    @DrawableRes val imageRes: Int
)

data class BlogItem(
    val id: Int,
    val judul: String,
    val kategori: String,
    val tanggal: String,
    val waktuBaca: String,
    val ringkasan: String,
    val isi: List<String>,
    @DrawableRes val imageRes: Int
)

data class PortalData(
    val kawasan: KawasanInfo,
    val paketTiket: List<PaketTiket>,
    val wahana: List<Wahana>,
    val promo: List<PromoItem>,
    val acara: List<AcaraItem>,
    val venue: List<VenueItem>,
    val kuliner: List<KulinerItem>,
    val blog: List<BlogItem>,
    val isLiveSynced: Boolean = false,
    val lastUpdatedLabel: String = "Data Portal Jelajahin"
)

data class UserProfile(
    val namaLengkap: String,
    val email: String,
    val nik: String,
    val noWa: String
)

data class UserTicket(
    val kodePemesanan: String,
    val namaPaket: String,
    val namaPemesan: String,
    val jumlahPengunjung: Int,
    val tanggalKunjungan: String,
    val jamOperasional: String,
    val totalBayar: Int,
    val metodeBayar: String,
    val jatahAntreanAktif: Int,
    val status: String = "PASS AKTIF",
    val kodePromo: String? = null
)

data class VirtualQueueSlot(
    val id: String,
    val wahanaId: Int,
    val namaWahana: String,
    val zona: String,
    val nomorAntrean: String,
    val grupLabel: String,
    val jendelaKedatangan: String,
    val pintuMasuk: String,
    val estimasiMenit: Int,
    val posisiAntrean: Int,
    val status: String, // "GILIRAN_TIBA" or "MENUNGGU"
    @DrawableRes val imageRes: Int
)
