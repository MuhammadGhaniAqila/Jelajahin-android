package com.smktelkom.jelajahin.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.annotation.DrawableRes
import com.smktelkom.jelajahin.R
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.random.Random

object JelajahinRepository {

    private const val API_PORTAL_HOME = "https://ngejelajah-yukss.vercel.app/api/portal-home"
    private const val PREFS_NAME = "jelajahin_prefs_v1"
    private const val KEY_USER = "logged_in_user"
    private const val KEY_TICKETS = "user_tickets"
    private const val KEY_QUEUES = "virtual_queues"

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var prefs: SharedPreferences? = null

    var portalData: PortalData = buildDefaultPortalData()
        private set

    var currentUser: UserProfile? = null
        private set

    private val _tickets = mutableListOf<UserTicket>()
    val tickets: List<UserTicket> get() = _tickets.toList()

    private val _queues = mutableListOf<VirtualQueueSlot>()
    val queues: List<VirtualQueueSlot> get() = _queues.toList()

    // Pending cross-tab actions
    var pendingPromoCode: String? = null
    var pendingSelectedPaketId: Int? = null
    var pendingJelajahSubTab: Int? = null // 0=Tiket, 1=Antrean, 2=Kawasan
    var pendingKawasanCategory: String? = null // "Acara", "Venue", "Kuliner", "Promo", "Blog"
    var pendingSearchQuery: String? = null

    private val listeners = mutableSetOf<() -> Unit>()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadPersistedState()
    }

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        mainHandler.post {
            listeners.toList().forEach { it.invoke() }
        }
    }

    fun formatRupiah(amount: Int): String {
        val nf = NumberFormat.getNumberInstance(Locale("in", "ID"))
        return "Rp ${nf.format(amount)}"
    }

    fun formatNumber(num: Int): String {
        val nf = NumberFormat.getNumberInstance(Locale("in", "ID"))
        return nf.format(num)
    }

    fun resolveImageRes(gambarUrl: String?, fallbackName: String = ""): Int {
        val nameLower = fallbackName.lowercase()
        when {
            nameLower.contains("lintas langit") -> return R.drawable.img_ride_lintas_langit
            nameLower.contains("galeon") -> return R.drawable.img_ride_galeon
            nameLower.contains("bianglala") -> return R.drawable.img_ride_bianglala
            nameLower.contains("diorama") || nameLower.contains("boneka") -> return R.drawable.img_ride_diorama
            nameLower.contains("arung jeram") -> return R.drawable.img_ride_arung_jeram
            nameLower.contains("komidi") -> return R.drawable.photo_unit_satwa
            nameLower.contains("antrean") -> return R.drawable.img_blog_antrean
            nameLower.contains("makan") || nameLower.contains("kuliner") -> return R.drawable.img_blog_kuliner
        }
        return when {
            gambarUrl == null -> R.drawable.photo_hero_jelajahin
            gambarUrl.contains("unit-wahana") -> R.drawable.photo_unit_wahana
            gambarUrl.contains("hero-jelajahin") -> R.drawable.photo_hero_jelajahin
            gambarUrl.contains("unit-akuarium") -> R.drawable.photo_unit_akuarium
            gambarUrl.contains("unit-air") -> R.drawable.photo_unit_air
            gambarUrl.contains("unit-satwa") -> R.drawable.photo_unit_satwa
            gambarUrl.contains("resort-kuliner") -> R.drawable.photo_resort_kuliner
            else -> R.drawable.photo_hero_jelajahin
        }
    }

    // ==================== AUTH & SESSION ====================

    fun login(email: String, nama: String? = null): UserProfile {
        val cleanEmail = email.trim().ifEmpty { "pengunjung@jelajahin.id" }
        val derivedName = nama?.takeIf { it.isNotBlank() } ?: when {
            cleanEmail.equals("pengunjung@jelajahin.id", ignoreCase = true) -> "Findy Alamsyah"
            else -> cleanEmail.substringBefore("@")
                .replace(".", " ")
                .replace("_", " ")
                .split(" ")
                .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
        }
        val profile = UserProfile(
            namaLengkap = derivedName,
            email = cleanEmail,
            nik = "3172051908980004",
            noWa = "081234567890"
        )
        currentUser = profile
        seedStarterTicketsAndQueuesIfEmpty(profile)
        savePersistedState()
        notifyListeners()
        return profile
    }

    fun register(namaLengkap: String, email: String, nik: String, noWa: String): UserProfile {
        val profile = UserProfile(
            namaLengkap = namaLengkap.trim(),
            email = email.trim(),
            nik = nik.trim(),
            noWa = noWa.trim()
        )
        currentUser = profile
        seedStarterTicketsAndQueuesIfEmpty(profile)
        savePersistedState()
        notifyListeners()
        return profile
    }

    fun logout() {
        currentUser = null
        savePersistedState()
        notifyListeners()
    }

    private fun seedStarterTicketsAndQueuesIfEmpty(profile: UserProfile) {
        if (_tickets.isEmpty()) {
            val today = portalData.kawasan.hariIni
            _tickets.add(
                UserTicket(
                    kodePemesanan = "#JLH-2026-9812",
                    namaPaket = "Paket Bundling Hemat + Antrean Prioritas",
                    namaPemesan = profile.namaLengkap,
                    jumlahPengunjung = 2,
                    tanggalKunjungan = "${today.labelHari}, ${today.labelTanggal} 2026",
                    jamOperasional = "${portalData.kawasan.jamBuka} - ${portalData.kawasan.jamTutup} WIB",
                    totalBayar = 790000,
                    metodeBayar = "QRIS Instan",
                    jatahAntreanAktif = 4,
                    status = "PASS AKTIF"
                )
            )
        }
        if (_queues.isEmpty()) {
            _queues.add(
                VirtualQueueSlot(
                    id = "vq_seed_1",
                    wahanaId = 1,
                    namaWahana = "Lintas Langit Coaster",
                    zona = "Zona Ekstrem",
                    nomorAntrean = "#LL-042",
                    grupLabel = "Kloter 4 (2 Orang)",
                    jendelaKedatangan = "14:15 - 14:30 WIB",
                    pintuMasuk = "Pintu Jalur Cepat (Virtual Gate B)",
                    estimasiMenit = 8,
                    posisiAntrean = 0,
                    status = "GILIRAN_TIBA",
                    imageRes = R.drawable.img_ride_lintas_langit
                )
            )
            _queues.add(
                VirtualQueueSlot(
                    id = "vq_seed_2",
                    wahanaId = 2,
                    namaWahana = "Galeon Nusantara",
                    zona = "Zona Ekstrem",
                    nomorAntrean = "#GN-089",
                    grupLabel = "Kloter 6 (2 Orang)",
                    jendelaKedatangan = "14:55 - 15:10 WIB",
                    pintuMasuk = "Gerbang Virtual Zona Ekstrem",
                    estimasiMenit = 18,
                    posisiAntrean = 12,
                    status = "MENUNGGU",
                    imageRes = R.drawable.img_ride_galeon
                )
            )
        }
    }

    // ==================== TICKET BOOKING ====================

    fun calculatePromoDiscount(code: String?, subtotal: Int, qty: Int, isBundle: Boolean): Pair<Int, String?> {
        val clean = code?.trim()?.uppercase() ?: return 0 to null
        if (clean.isEmpty()) return 0 to null
        return when (clean) {
            "JELAJAHPELAJAR20" -> {
                if (qty >= 4) {
                    val disc = (subtotal * 0.20).toInt()
                    disc to "Promo Pelajar 20% diterapkan (-${formatRupiah(disc)})"
                } else {
                    0 to "Kode JELAJAHPELAJAR20 minimal 4 tiket"
                }
            }
            "PAGIJELAJAH40" -> {
                val disc = 40000 * qty
                disc to "Early Bird diterapkan (-${formatRupiah(disc)})"
            }
            "BUNDLINGCEPAT" -> {
                if (isBundle) {
                    val disc = 25000 * qty
                    disc to "Promo Bundling Prioritas (-${formatRupiah(disc)})"
                } else {
                    0 to "Kode BUNDLINGCEPAT khusus Paket Bundling Prioritas"
                }
            }
            "WEEKENDKULINER" -> {
                if (qty >= 3) {
                    val disc = 30000
                    disc to "Bonus Kupon F&B + Potongan Rp 30.000 diterapkan"
                } else {
                    0 to "Kode WEEKENDKULINER minimal 3 tiket"
                }
            }
            else -> 0 to "Kode promo tidak dikenali"
        }
    }

    fun createTicketBooking(
        paket: PaketTiket,
        day: ParkQuotaDay,
        qty: Int,
        namaPemesan: String,
        metodeBayar: String,
        kodePromo: String?,
        totalBayar: Int
    ): UserTicket {
        val rand = Random.nextInt(1000, 9999)
        val ticket = UserTicket(
            kodePemesanan = "#JLH-2026-$rand",
            namaPaket = paket.namaPaket,
            namaPemesan = namaPemesan.ifBlank { currentUser?.namaLengkap ?: "Pengunjung Jelajahin" },
            jumlahPengunjung = qty,
            tanggalKunjungan = "${day.labelHari}, ${day.labelTanggal} 2026",
            jamOperasional = "${portalData.kawasan.jamBuka} - ${portalData.kawasan.jamTutup} WIB",
            totalBayar = totalBayar,
            metodeBayar = metodeBayar,
            jatahAntreanAktif = paket.jatahAntreanAktif,
            status = "PASS AKTIF",
            kodePromo = kodePromo?.takeIf { it.isNotBlank() }
        )
        _tickets.add(0, ticket)
        savePersistedState()
        notifyListeners()
        return ticket
    }

    // ==================== VIRTUAL QUEUE ====================

    fun maxAllowedQueues(): Int {
        return _tickets.maxOfOrNull { it.jatahAntreanAktif } ?: 2
    }

    fun takeVirtualQueue(wahana: Wahana): Result<VirtualQueueSlot> {
        if (currentUser == null) {
            return Result.failure(IllegalStateException("Masuk akun terlebih dahulu untuk mengambil antrean virtual."))
        }
        if (_queues.any { it.wahanaId == wahana.id }) {
            return Result.failure(IllegalStateException("Kamu sudah memiliki antrean aktif di ${wahana.namaWahana}."))
        }
        val maxSlot = maxAllowedQueues()
        if (_queues.size >= maxSlot) {
            return Result.failure(IllegalStateException("Batas maksimal $maxSlot antrean virtual aktif tercapai. Batalkan salah satu atau upgrade ke Paket Bundling Prioritas (4 slot)."))
        }

        val num = Random.nextInt(10, 99)
        val queueNumber = "#${wahana.kodeSingkat}-0$num"
        val now = Calendar.getInstance()
        val est = wahana.estimasiMenit
        now.add(Calendar.MINUTE, est)
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val startWin = fmt.format(now.time)
        now.add(Calendar.MINUTE, 15)
        val endWin = fmt.format(now.time)

        val isReadyNow = wahana.isLampuHijau && wahana.crowdMeter.equals("Sepi", ignoreCase = true)
        val visitorCount = _tickets.firstOrNull()?.jumlahPengunjung ?: 2

        val slot = VirtualQueueSlot(
            id = "vq_${System.currentTimeMillis()}",
            wahanaId = wahana.id,
            namaWahana = wahana.namaWahana,
            zona = "Zona ${wahana.zona}",
            nomorAntrean = queueNumber,
            grupLabel = "Kloter ${wahana.kloterBerjalan + 1} ($visitorCount Orang)",
            jendelaKedatangan = "$startWin - $endWin WIB",
            pintuMasuk = "Pintu Jalur Cepat (Virtual Gate ${wahana.zona.firstOrNull() ?: 'A'})",
            estimasiMenit = if (isReadyNow) 5 else est,
            posisiAntrean = if (isReadyNow) 0 else Random.nextInt(4, 18),
            status = if (isReadyNow) "GILIRAN_TIBA" else "MENUNGGU",
            imageRes = wahana.imageRes
        )
        _queues.add(0, slot)
        savePersistedState()
        notifyListeners()
        return Result.success(slot)
    }

    fun cancelVirtualQueue(slotId: String) {
        _queues.removeAll { it.id == slotId }
        savePersistedState()
        notifyListeners()
    }

    // ==================== LIVE API SYNC ====================

    fun refreshFromApi(onComplete: ((Boolean) -> Unit)? = null) {
        executor.execute {
            try {
                val conn = (URL(API_PORTAL_HOME).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val parsed = parsePortalJson(body)
                    if (parsed != null) {
                        portalData = parsed
                        notifyListeners()
                        mainHandler.post { onComplete?.invoke(true) }
                        return@execute
                    }
                }
                mainHandler.post { onComplete?.invoke(false) }
            } catch (_: Exception) {
                mainHandler.post { onComplete?.invoke(false) }
            }
        }
    }

    private fun parsePortalJson(raw: String): PortalData? {
        return try {
            val root = JSONObject(raw)
            if (!root.optBoolean("success", false)) return null
            val data = root.getJSONObject("data")

            val kObj = data.getJSONObject("kawasan")
            val hariIniObj = kObj.getJSONObject("hari_ini")
            val kalArr = kObj.getJSONArray("kalender_kuota")
            val kalList = mutableListOf<ParkQuotaDay>()
            for (i in 0 until kalArr.length()) {
                kalList.add(parseQuotaDay(kalArr.getJSONObject(i)))
            }
            val kawasan = KawasanInfo(
                namaKawasan = kObj.optString("nama_kawasan", "Jelajahin Theme Park"),
                jamBuka = kObj.optString("jam_buka", "09:00"),
                jamTutup = kObj.optString("jam_tutup", "18:00"),
                hariIni = parseQuotaDay(hariIniObj),
                kalenderKuota = kalList.ifEmpty { buildDefaultPortalData().kawasan.kalenderKuota }
            )

            val paketList = mutableListOf<PaketTiket>()
            val paketArr = data.optJSONArray("paket_tiket") ?: JSONArray()
            for (i in 0 until paketArr.length()) {
                val p = paketArr.getJSONObject(i)
                val isBundle = p.optBoolean("is_bundle", false)
                val jatah = p.optInt("jatah_antrean_aktif", if (isBundle) 4 else 2)
                val harga = p.optInt("harga", if (isBundle) 395000 else 275000)
                paketList.add(
                    PaketTiket(
                        id = p.optInt("id", i + 1),
                        namaPaket = p.optString("nama_paket"),
                        deskripsi = p.optString("deskripsi"),
                        harga = harga,
                        hargaCoret = if (isBundle) 495000 else null,
                        jatahAntreanAktif = jatah,
                        isBundle = isBundle,
                        badgeUtama = if (isBundle) "PALING LARIS" else "Standar",
                        badgePromo = if (isBundle) "PRIORITAS $jatah SLOT" else null,
                        fasilitas = if (isBundle) listOf(
                            "Tiket masuk terusan ke seluruh wahana Jelajahin",
                            "Maksimal $jatah slot antrean virtual aktif bersamaan",
                            "Prioritas masuk jalur cepat (Virtual Gate)"
                        ) else listOf(
                            "Akses penuh ke seluruh wahana reguler seharian",
                            "Maksimal $jatah slot antrean virtual aktif bersamaan",
                            "E-Ticket QR instan langsung aktif di gerbang utama"
                        )
                    )
                )
            }
            // Show bundle first like Figma!
            paketList.sortByDescending { it.isBundle }

            val wahanaList = mutableListOf<Wahana>()
            val wArr = data.optJSONArray("wahana") ?: JSONArray()
            for (i in 0 until wArr.length()) {
                val w = wArr.getJSONObject(i)
                val nama = w.optString("nama_wahana")
                val gUrl = w.optString("gambar_url")
                wahanaList.add(
                    Wahana(
                        id = w.optInt("id", i + 1),
                        namaWahana = nama,
                        zona = w.optString("zona", "Keluarga"),
                        deskripsi = w.optString("deskripsi"),
                        gambarUrl = gUrl,
                        imageRes = resolveImageRes(gUrl, nama),
                        tinggiMinimalCm = w.optInt("tinggi_minimal_cm", 0),
                        kategoriUsia = w.optString("kategori_usia", "Semua Usia"),
                        kapasitasKloter = w.optInt("kapasitas_kloter", 24),
                        durasiMenit = w.optInt("durasi_menit", 5),
                        statusLampu = w.optString("status_lampu", "Hijau"),
                        crowdMeter = w.optString("crowd_meter", "Sepi"),
                        kloterBerjalan = w.optInt("kloter_berjalan", 1),
                        jumlahAntreanAktif = w.optInt("jumlah_antrean_aktif", 0)
                    )
                )
            }

            val promoList = mutableListOf<PromoItem>()
            val prArr = data.optJSONArray("promo") ?: JSONArray()
            for (i in 0 until prArr.length()) {
                val pr = prArr.getJSONObject(i)
                promoList.add(
                    PromoItem(
                        id = pr.optInt("id", i + 1),
                        judul = pr.optString("judul"),
                        kategori = pr.optString("kategori"),
                        diskonBadge = pr.optString("diskon_badge"),
                        periode = pr.optString("periode"),
                        kodePromo = pr.optString("kode_promo"),
                        ringkasan = pr.optString("ringkasan"),
                        ketentuan = pr.optString("ketentuan"),
                        imageRes = resolveImageRes(pr.optString("gambar_url"))
                    )
                )
            }

            val acaraList = mutableListOf<AcaraItem>()
            val acArr = data.optJSONArray("acara") ?: JSONArray()
            for (i in 0 until acArr.length()) {
                val ac = acArr.getJSONObject(i)
                acaraList.add(
                    AcaraItem(
                        id = ac.optInt("id", i + 1),
                        judul = ac.optString("judul"),
                        kategori = ac.optString("kategori"),
                        lokasi = ac.optString("lokasi"),
                        jadwal = ac.optString("jadwal"),
                        jam = ac.optString("jam"),
                        ringkasan = ac.optString("ringkasan"),
                        imageRes = resolveImageRes(ac.optString("gambar_url"))
                    )
                )
            }

            val venueList = mutableListOf<VenueItem>()
            val vnArr = data.optJSONArray("venue") ?: JSONArray()
            for (i in 0 until vnArr.length()) {
                val vn = vnArr.getJSONObject(i)
                venueList.add(
                    VenueItem(
                        id = vn.optInt("id", i + 1),
                        nama = vn.optString("nama"),
                        kategori = vn.optString("kategori"),
                        area = vn.optString("area"),
                        hargaMulai = vn.optString("harga_mulai"),
                        fasilitas = vn.optString("fasilitas"),
                        ringkasan = vn.optString("ringkasan"),
                        imageRes = resolveImageRes(vn.optString("gambar_url"))
                    )
                )
            }

            val kulinerList = mutableListOf<KulinerItem>()
            val kuArr = data.optJSONArray("kuliner") ?: JSONArray()
            for (i in 0 until kuArr.length()) {
                val ku = kuArr.getJSONObject(i)
                kulinerList.add(
                    KulinerItem(
                        id = ku.optInt("id", i + 1),
                        nama = ku.optString("nama"),
                        kategori = ku.optString("kategori"),
                        area = ku.optString("area"),
                        jamBuka = ku.optString("jam_buka"),
                        kisaranHarga = ku.optString("kisaran_harga"),
                        menuAndalan = ku.optString("menu_andalan"),
                        imageRes = resolveImageRes(ku.optString("gambar_url"))
                    )
                )
            }

            val blogList = mutableListOf<BlogItem>()
            val blArr = data.optJSONArray("blog") ?: JSONArray()
            for (i in 0 until blArr.length()) {
                val bl = blArr.getJSONObject(i)
                val isiArr = bl.optJSONArray("isi") ?: JSONArray()
                val paras = mutableListOf<String>()
                for (j in 0 until isiArr.length()) paras.add(isiArr.optString(j))
                val judul = bl.optString("judul")
                blogList.add(
                    BlogItem(
                        id = bl.optInt("id", i + 1),
                        judul = judul,
                        kategori = bl.optString("kategori"),
                        tanggal = bl.optString("tanggal"),
                        waktuBaca = bl.optString("waktu_baca"),
                        ringkasan = bl.optString("ringkasan"),
                        isi = paras,
                        imageRes = resolveImageRes(bl.optString("gambar_url"), judul)
                    )
                )
            }

            val nowStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val fallback = buildDefaultPortalData()
            PortalData(
                kawasan = kawasan,
                paketTiket = paketList.ifEmpty { fallback.paketTiket },
                wahana = wahanaList.ifEmpty { fallback.wahana },
                promo = promoList.ifEmpty { fallback.promo },
                acara = acaraList.ifEmpty { fallback.acara },
                venue = venueList.ifEmpty { fallback.venue },
                kuliner = kulinerList.ifEmpty { fallback.kuliner },
                blog = blogList.ifEmpty { fallback.blog },
                isLiveSynced = true,
                lastUpdatedLabel = "Live • Update $nowStr WIB"
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQuotaDay(obj: JSONObject): ParkQuotaDay {
        val tgl = obj.optString("tanggal", "2026-11-30")
        val (hari, tglShort, isWeekend) = formatIndonesianDate(tgl)
        return ParkQuotaDay(
            tanggal = tgl,
            labelHari = hari,
            labelTanggal = tglShort,
            isWeekend = isWeekend,
            kuotaMaksimal = obj.optInt("kuota_maksimal", 5000),
            kuotaTerpakai = obj.optInt("kuota_terpakai", 422),
            sisaKuota = obj.optInt("sisa_kuota", 4578),
            statusKawasan = obj.optString("status_kawasan", "Buka")
        )
    }

    private fun formatIndonesianDate(isoDate: String): Triple<String, String, Boolean> {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = sdf.parse(isoDate) ?: return Triple("Hari Ini", isoDate, false)
            val cal = Calendar.getInstance().apply { time = date }
            val dayNames = arrayOf("", "Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")
            val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val hari = dayNames[dow]
            val tglShort = "${cal.get(Calendar.DAY_OF_MONTH)} ${monthNames[cal.get(Calendar.MONTH)]}"
            val isWeekend = dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
            Triple(hari, tglShort, isWeekend)
        } catch (_: Exception) {
            Triple("Hari Ini", isoDate, false)
        }
    }

    // ==================== PERSISTENCE ====================

    private fun savePersistedState() {
        val sp = prefs ?: return
        val editor = sp.edit()
        val user = currentUser
        if (user == null) {
            editor.remove(KEY_USER)
        } else {
            val uObj = JSONObject().apply {
                put("nama", user.namaLengkap)
                put("email", user.email)
                put("nik", user.nik)
                put("wa", user.noWa)
            }
            editor.putString(KEY_USER, uObj.toString())
        }

        val tArr = JSONArray()
        _tickets.forEach { t ->
            tArr.put(JSONObject().apply {
                put("kode", t.kodePemesanan)
                put("paket", t.namaPaket)
                put("pemesan", t.namaPemesan)
                put("qty", t.jumlahPengunjung)
                put("tgl", t.tanggalKunjungan)
                put("jam", t.jamOperasional)
                put("total", t.totalBayar)
                put("metode", t.metodeBayar)
                put("jatah", t.jatahAntreanAktif)
                put("status", t.status)
                put("promo", t.kodePromo ?: "")
            })
        }
        editor.putString(KEY_TICKETS, tArr.toString())

        val qArr = JSONArray()
        _queues.forEach { q ->
            qArr.put(JSONObject().apply {
                put("id", q.id)
                put("wahanaId", q.wahanaId)
                put("nama", q.namaWahana)
                put("zona", q.zona)
                put("nomor", q.nomorAntrean)
                put("grup", q.grupLabel)
                put("jendela", q.jendelaKedatangan)
                put("pintu", q.pintuMasuk)
                put("est", q.estimasiMenit)
                put("pos", q.posisiAntrean)
                put("status", q.status)
                put("img", q.imageRes)
            })
        }
        editor.putString(KEY_QUEUES, qArr.toString())
        editor.apply()
    }

    private fun loadPersistedState() {
        val sp = prefs ?: return
        sp.getString(KEY_USER, null)?.let { raw ->
            try {
                val u = JSONObject(raw)
                currentUser = UserProfile(
                    namaLengkap = u.getString("nama"),
                    email = u.getString("email"),
                    nik = u.optString("nik", ""),
                    noWa = u.optString("wa", "")
                )
            } catch (_: Exception) {}
        }

        sp.getString(KEY_TICKETS, null)?.let { raw ->
            try {
                val arr = JSONArray(raw)
                _tickets.clear()
                for (i in 0 until arr.length()) {
                    val t = arr.getJSONObject(i)
                    _tickets.add(
                        UserTicket(
                            kodePemesanan = t.getString("kode"),
                            namaPaket = t.getString("paket"),
                            namaPemesan = t.getString("pemesan"),
                            jumlahPengunjung = t.getInt("qty"),
                            tanggalKunjungan = t.getString("tgl"),
                            jamOperasional = t.getString("jam"),
                            totalBayar = t.getInt("total"),
                            metodeBayar = t.getString("metode"),
                            jatahAntreanAktif = t.getInt("jatah"),
                            status = t.optString("status", "PASS AKTIF"),
                            kodePromo = t.optString("promo").takeIf { it.isNotBlank() }
                        )
                    )
                }
            } catch (_: Exception) {}
        }

        sp.getString(KEY_QUEUES, null)?.let { raw ->
            try {
                val arr = JSONArray(raw)
                _queues.clear()
                for (i in 0 until arr.length()) {
                    val q = arr.getJSONObject(i)
                    _queues.add(
                        VirtualQueueSlot(
                            id = q.getString("id"),
                            wahanaId = q.getInt("wahanaId"),
                            namaWahana = q.getString("nama"),
                            zona = q.getString("zona"),
                            nomorAntrean = q.getString("nomor"),
                            grupLabel = q.getString("grup"),
                            jendelaKedatangan = q.getString("jendela"),
                            pintuMasuk = q.getString("pintu"),
                            estimasiMenit = q.getInt("est"),
                            posisiAntrean = q.getInt("pos"),
                            status = q.getString("status"),
                            imageRes = resolveImageRes(null, q.getString("nama"))
                        )
                    )
                }
            } catch (_: Exception) {}
        }
    }

    // ==================== COMPLETE WEBSITE DATASET (EXACT FALLBACK) ====================

    private fun buildDefaultPortalData(): PortalData {
        val kalender = listOf(
            ParkQuotaDay("2026-11-30", "Senin", "30 Nov", false, 5000, 422, 4578, "Buka"),
            ParkQuotaDay("2026-12-01", "Selasa", "1 Des", false, 5000, 420, 4580, "Buka"),
            ParkQuotaDay("2026-12-02", "Rabu", "2 Des", false, 5000, 940, 4060, "Buka"),
            ParkQuotaDay("2026-12-03", "Kamis", "3 Des", false, 5000, 420, 4580, "Buka"),
            ParkQuotaDay("2026-12-04", "Jumat", "4 Des", false, 5000, 420, 4580, "Buka"),
            ParkQuotaDay("2026-12-05", "Sabtu", "5 Des", true, 5000, 940, 4060, "Buka"),
            ParkQuotaDay("2026-12-06", "Minggu", "6 Des", true, 5000, 420, 4580, "Buka")
        )
        val kawasan = KawasanInfo(
            namaKawasan = "Jelajahin Theme Park",
            jamBuka = "09:00",
            jamTutup = "18:00",
            hariIni = kalender.first(),
            kalenderKuota = kalender
        )
        val paketTiket = listOf(
            PaketTiket(
                id = 2,
                namaPaket = "Paket Bundling Hemat + Antrean Prioritas",
                deskripsi = "Tiket terusan Jelajahin ditambah jatah hingga 4 slot antrean virtual aktif bersamaan untuk memaksimalkan waktu bermain tanpa antre panjang.",
                harga = 395000,
                hargaCoret = 495000,
                jatahAntreanAktif = 4,
                isBundle = true,
                badgeUtama = "PALING LARIS",
                badgePromo = "PRIORITAS 4 SLOT",
                fasilitas = listOf(
                    "Tiket masuk terusan ke seluruh wahana Jelajahin",
                    "Maksimal 4 slot antrean virtual aktif bersamaan",
                    "Prioritas masuk jalur cepat (Virtual Gate)"
                )
            ),
            PaketTiket(
                id = 1,
                namaPaket = "Tiket Masuk Terusan Reguler Jelajahin",
                deskripsi = "Akses penuh ke seluruh wahana reguler Jelajahin Theme Park selama 1 hari kunjungan, lengkap dengan maksimal 2 slot antrean virtual aktif secara bersamaan.",
                harga = 275000,
                hargaCoret = null,
                jatahAntreanAktif = 2,
                isBundle = false,
                badgeUtama = "Standar",
                badgePromo = null,
                fasilitas = listOf(
                    "Akses penuh ke seluruh wahana reguler seharian",
                    "Maksimal 2 slot antrean virtual aktif bersamaan",
                    "E-Ticket QR instan langsung aktif di gerbang utama"
                )
            )
        )
        val wahana = listOf(
            Wahana(
                id = 1,
                namaWahana = "Lintas Langit Coaster",
                zona = "Ekstrem",
                deskripsi = "Roller coaster berkecepatan tinggi dengan lintasan corkscrew dan loop ganda yang memacu adrenalin.",
                gambarUrl = "/photos/unit-wahana.jpg",
                imageRes = R.drawable.img_ride_lintas_langit,
                tinggiMinimalCm = 125,
                kategoriUsia = "Remaja & Dewasa",
                kapasitasKloter = 24,
                durasiMenit = 5,
                statusLampu = "Merah",
                crowdMeter = "Padat",
                kloterBerjalan = 2,
                jumlahAntreanAktif = 1
            ),
            Wahana(
                id = 2,
                namaWahana = "Galeon Nusantara",
                zona = "Ekstrem",
                deskripsi = "Ayunan perahu raksasa yang mengayun hingga kemiringan tinggi dan memberi sensasi melayang.",
                gambarUrl = "/photos/hero-jelajahin.jpg",
                imageRes = R.drawable.img_ride_galeon,
                tinggiMinimalCm = 125,
                kategoriUsia = "Remaja & Dewasa",
                kapasitasKloter = 30,
                durasiMenit = 4,
                statusLampu = "Hijau",
                crowdMeter = "Sedang",
                kloterBerjalan = 5,
                jumlahAntreanAktif = 0
            ),
            Wahana(
                id = 3,
                namaWahana = "Bianglala Skyline",
                zona = "Keluarga",
                deskripsi = "Kincir ria ikonik setinggi 33 meter untuk menikmati panorama kawasan wisata pesisir dan laut utara.",
                gambarUrl = "/photos/unit-wahana.jpg",
                imageRes = R.drawable.img_ride_bianglala,
                tinggiMinimalCm = 100,
                kategoriUsia = "Semua Usia (Pendamping <110cm)",
                kapasitasKloter = 36,
                durasiMenit = 8,
                statusLampu = "Hijau",
                crowdMeter = "Sepi",
                kloterBerjalan = 3,
                jumlahAntreanAktif = 0
            ),
            Wahana(
                id = 4,
                namaWahana = "Galeri Diorama Nusantara",
                zona = "Keluarga",
                deskripsi = "Perjalanan perahu menyusuri diorama budaya Nusantara dan mancanegara di ruangan sejuk ber-AC.",
                gambarUrl = "/photos/unit-akuarium.jpg",
                imageRes = R.drawable.img_ride_diorama,
                tinggiMinimalCm = 0,
                kategoriUsia = "Semua Usia & Balita",
                kapasitasKloter = 50,
                durasiMenit = 10,
                statusLampu = "Hijau",
                crowdMeter = "Sepi",
                kloterBerjalan = 1,
                jumlahAntreanAktif = 0
            ),
            Wahana(
                id = 5,
                namaWahana = "Arung Jeram Jelajahin",
                zona = "Air",
                deskripsi = "Petualangan perahu karet bundar menyusuri jeram buatan berarus deras bersama teman atau keluarga.",
                gambarUrl = "/photos/unit-air.jpg",
                imageRes = R.drawable.img_ride_arung_jeram,
                tinggiMinimalCm = 110,
                kategoriUsia = "Anak, Remaja & Dewasa",
                kapasitasKloter = 12,
                durasiMenit = 6,
                statusLampu = "Merah",
                crowdMeter = "Padat",
                kloterBerjalan = 4,
                jumlahAntreanAktif = 0
            ),
            Wahana(
                id = 6,
                namaWahana = "Komidi Putar Klasik",
                zona = "Keluarga",
                deskripsi = "Komidi putar klasik berlampu hangat yang ramah bagi anak-anak maupun foto keluarga.",
                gambarUrl = "/photos/unit-satwa.jpg",
                imageRes = R.drawable.photo_unit_satwa,
                tinggiMinimalCm = 90,
                kategoriUsia = "Anak & Keluarga",
                kapasitasKloter = 40,
                durasiMenit = 3,
                statusLampu = "Hijau",
                crowdMeter = "Sepi",
                kloterBerjalan = 2,
                jumlahAntreanAktif = 0
            )
        )
        val promo = listOf(
            PromoItem(
                id = 1,
                judul = "Hemat Rombongan Sekolah & Pelajar",
                kategori = "Member & Pelajar",
                diskonBadge = "Hemat 20%",
                periode = "Berlaku hingga 30 Des 2026",
                kodePromo = "JELAJAHPELAJAR20",
                ringkasan = "Potongan tiket masuk reguler untuk minimal pemesanan 4 tiket dengan kartu pelajar atau akun terdaftar.",
                ketentuan = "Berlaku pada hari kerja (Senin sampai Jumat) di luar musim liburan nasional dan tidak digabung dengan promo bundling lain.",
                imageRes = R.drawable.photo_unit_wahana
            ),
            PromoItem(
                id = 2,
                judul = "Paket Bundling Antrean Prioritas Keluarga",
                kategori = "Bundling",
                diskonBadge = "Prioritas 4 Wahana",
                periode = "Setiap Akhir Pekan",
                kodePromo = "BUNDLINGCEPAT",
                ringkasan = "Tiket terusan seharian dilengkapi jatah hingga 4 slot antrean virtual bersamaan untuk keluarga dan rombongan.",
                ketentuan = "Berlaku untuk seluruh wahana yang berstatus Lampu Hijau dan memenuhi syarat tinggi badan minimal pengunjung.",
                imageRes = R.drawable.photo_hero_jelajahin
            ),
            PromoItem(
                id = 3,
                judul = "Early Bird Kunjungan Pagi Hari",
                kategori = "Tiket Hemat",
                diskonBadge = "Diskon Rp 40.000",
                periode = "Pembelian H-3 Kunjungan",
                kodePromo = "PAGIJELAJAH40",
                ringkasan = "Potongan langsung per tiket untuk pemesanan online minimal 3 hari sebelum tanggal kunjungan yang masih tersedia.",
                ketentuan = "Kuota promo terbatas untuk 500 pemesan pertama setiap harinya dan langsung aktif saat check-in di gerbang utama.",
                imageRes = R.drawable.photo_unit_air
            ),
            PromoItem(
                id = 4,
                judul = "Promo Weekend Seru Bareng Teman",
                kategori = "Tiket Hemat",
                diskonBadge = "Beli 3 Dapat Kupon F&B",
                periode = "Sabtu & Minggu",
                kodePromo = "WEEKENDKULINER",
                ringkasan = "Bonus voucher minuman segar di area restoran kawasan untuk setiap transaksi minimal 3 tiket terusan akhir pekan.",
                ketentuan = "Voucher dapat ditukarkan di outlet Food & Beverages mitra selama tiket berstatus Aktif di Kawasan.",
                imageRes = R.drawable.photo_resort_kuliner
            )
        )
        val acara = listOf(
            AcaraItem(
                id = 1,
                judul = "Parade Fantasi Keliling Dunia",
                kategori = "Parade",
                lokasi = "Boulevard Utama Jelajahin",
                jadwal = "Setiap Sabtu & Minggu",
                jam = "15:30 - 16:30 WIB",
                ringkasan = "Iring-iringan karakter maskot Jelajahin, kostum tematik zona Eropa hingga Asia, dan atraksi musik jalanan.",
                imageRes = R.drawable.photo_unit_wahana
            ),
            AcaraItem(
                id = 2,
                judul = "Pentas Musik Senja Pesisir",
                kategori = "Musik",
                lokasi = "Panggung Terbuka Pantai Timur",
                jadwal = "Akhir Pekan & Hari Libur",
                jam = "17:00 - 19:30 WIB",
                ringkasan = "Penampilan band akustik dan musisi tamu di tepi pantai yang dapat dinikmati setelah keluar dari area wahana.",
                imageRes = R.drawable.photo_hero_jelajahin
            ),
            AcaraItem(
                id = 3,
                judul = "Pertunjukan Sulap & Ilusi Keluarga",
                kategori = "Pertunjukan",
                lokasi = "Indoor Stage Zona Keluarga",
                jadwal = "Harian (Selasa sampai Minggu)",
                jam = "13:00 & 16:00 WIB",
                ringkasan = "Pertunjukan interaktif keluarga yang cocok ditonton anak-anak sembari beristirahat menunggu panggilan kloter antrean virtual.",
                imageRes = R.drawable.photo_unit_satwa
            ),
            AcaraItem(
                id = 4,
                judul = "Festival Kuliner Nusantara Malam",
                kategori = "Parade",
                lokasi = "Promenade Pesisir Jelajahin",
                jadwal = "Jumat sampai Minggu",
                jam = "16:00 - 21:00 WIB",
                ringkasan = "Deretan gerai kuliner khas daerah dengan pertunjukan seni tari tradisional dan area duduk terbuka tepi laut.",
                imageRes = R.drawable.photo_resort_kuliner
            )
        )
        val venue = listOf(
            VenueItem(
                id = 1,
                nama = "Laguna Pesisir Cottage",
                kategori = "Resort",
                area = "Tepi Pantai Timur Kawasan",
                hargaMulai = "Mulai Rp 1.150.000 / malam",
                fasilitas = "Cottage keluarga, kolam renang tepi laut, akses shuttle kawasan",
                ringkasan = "Penginapan bernuansa cottage pribadi di pinggir pantai yang dekat dengan gerbang utama kawasan wisata Jelajahin.",
                imageRes = R.drawable.photo_resort_kuliner
            ),
            VenueItem(
                id = 2,
                nama = "Grand Marina Resort & Convention",
                kategori = "Hotel",
                area = "Kawasan Pesisir Jelajahin",
                hargaMulai = "Mulai Rp 980.000 / malam",
                fasilitas = "Kamar menghadap laut, kolam anak, ruang pertemuan & aula acara",
                ringkasan = "Hotel bintang empat dengan akses berjalan kaki menuju pantai dan layanan kendaraan kawasan menuju pintu masuk taman wisata.",
                imageRes = R.drawable.photo_hero_jelajahin
            ),
            VenueItem(
                id = 3,
                nama = "Jelajahin Gateway Hotel",
                kategori = "Hotel",
                area = "Dekat Gerbang Utama Taman Wisata",
                hargaMulai = "Mulai Rp 920.000 / malam",
                fasilitas = "Hanya 5 menit ke gerbang utama, kolam renang laguna, taman bermain anak",
                ringkasan = "Pilihan menginap terdekat dari pintu gerbang utama agar pengunjung bisa masuk kawasan lebih pagi saat wahana baru dibuka.",
                imageRes = R.drawable.photo_unit_air
            ),
            VenueItem(
                id = 4,
                nama = "Taman Hijau Multipurpose Venue",
                kategori = "Venue Acara",
                area = "Taman Hijau Jelajahin",
                hargaMulai = "Reservasi Rombongan & Sekolah",
                fasilitas = "Area gathering hingga 1.500 orang, taman hijau, panggung outdoor",
                ringkasan = "Area terbuka hijau untuk acara studi tur sekolah, gathering komunitas, dan kegiatan luar ruang keluarga.",
                imageRes = R.drawable.photo_unit_satwa
            )
        )
        val kuliner = listOf(
            KulinerItem(
                id = 1,
                nama = "Dermaga Rasa Seafood",
                kategori = "Tepi Pantai",
                area = "Pintu Timur Pesisir Jelajahin",
                jamBuka = "11:00 - 22:00 WIB",
                kisaranHarga = "Rp 85.000 - Rp 250.000 / porsi",
                menuAndalan = "Ikan bakar segar, udang saus madu, kepiting lada hitam",
                imageRes = R.drawable.photo_resort_kuliner
            ),
            KulinerItem(
                id = 2,
                nama = "Food Court Zona Petualangan",
                kategori = "Restoran Keluarga",
                area = "Zona Air (Dekat Arung Jeram)",
                jamBuka = "09:30 - 18:00 WIB",
                kisaranHarga = "Rp 35.000 - Rp 75.000 / porsi",
                menuAndalan = "Nasi ayam crispy, mi goreng spesial, es teh tarik dingin",
                imageRes = R.drawable.photo_unit_wahana
            ),
            KulinerItem(
                id = 3,
                nama = "Kapal Pinisi Resto",
                kategori = "Restoran Keluarga",
                area = "Area Tengah Taman Wisata",
                jamBuka = "10:00 - 17:30 WIB",
                kisaranHarga = "Rp 45.000 - Rp 95.000 / porsi",
                menuAndalan = "Paket nasi bento keluarga, soto betawi, es kelapa muda",
                imageRes = R.drawable.photo_unit_akuarium
            ),
            KulinerItem(
                id = 4,
                nama = "Dermaga Senja Kopi & Gelato",
                kategori = "Kafe & Minuman",
                area = "Dermaga Timur Pantai Jelajahin",
                jamBuka = "10:00 - 21:00 WIB",
                kisaranHarga = "Rp 28.000 - Rp 80.000",
                menuAndalan = "Kopi susu gula aren, gelato artisan, kentang goreng keju",
                imageRes = R.drawable.photo_hero_jelajahin
            )
        )
        val blog = listOf(
            BlogItem(
                id = 1,
                judul = "Cara Keliling Taman Wisata Bebas Antre Lama Pakai Antrean Virtual",
                kategori = "Panduan Kunjungan",
                tanggal = "18 November 2026",
                waktuBaca = "4 menit baca",
                ringkasan = "Atur urutan naik wahana ekstrem dan wahana air sejak pagi dengan memantau lampu status dan mengambil kloter virtual lewat ponsel.",
                isi = listOf(
                    "Datang sebelum pukul 09:30 WIB memberi kesempatan paling leluasa karena gerbang baru dibuka dan kuota pengunjung masih tersebar di area depan.",
                    "Gunakan halaman Wahana untuk melihat kombinasi Lampu Hijau dan tingkat keramaian Sepi terlebih dahulu. Naiklah wahana dengan durasi cepat atau antrean pendek sambil mendaftarkan nomor antrean virtual untuk wahana favorit seperti Lintas Langit Coaster.",
                    "Selama nomor antreanmu masih berstatus Menunggu, manfaatkan waktu untuk beristirahat di area kuliner atau menonton pertunjukan dalam ruangan tanpa takut kehilangan giliran kloter."
                ),
                imageRes = R.drawable.img_blog_antrean
            ),
            BlogItem(
                id = 2,
                judul = "Panduan Memilih Wahana Aman Berdasarkan Tinggi Badan Anak",
                kategori = "Tips Wahana",
                tanggal = "14 November 2026",
                waktuBaca = "3 menit baca",
                ringkasan = "Ketahui patokan tinggi badan minimal sebelum berjalan ke lokasi wahana agar anak tidak kecewa saat diperiksa petugas di pintu antrean.",
                isi = listOf(
                    "Setiap wahana di kawasan wisata memiliki batas tinggi minimal demi menjaga pengaman kursi bekerja sempurna sepanjang permainan berlangsung.",
                    "Untuk anak dengan tinggi di bawah 100 cm, pilihan paling nyaman meliputi Galeri Diorama Nusantara dan Komidi Putar Klasik. Anak bertinggi 110 cm sudah dapat mencoba Arung Jeram Jelajahin dengan pendampingan keluarga.",
                    "Fitur Filter Tinggi Badan di Jelajahin langsung menandai wahana mana yang sudah memenuhi syarat dan mana yang perlu dilewati sebelum kamu mengambil nomor antrean."
                ),
                imageRes = R.drawable.photo_unit_satwa
            ),
            BlogItem(
                id = 3,
                judul = "Rekomendasi Tempat Makan & Menginap Satu Kawasan Jelajahin",
                kategori = "Kuliner & Menginap",
                tanggal = "10 November 2026",
                waktuBaca = "5 menit baca",
                ringkasan = "Padukan seharian bermain di taman wisata dengan pilihan makan siang cepat di dalam taman serta penginapan resort tepi pantai untuk liburan keluarga.",
                isi = listOf(
                    "Untuk makan siang di sela permainan wahana, pilih Food Court Zona Petualangan atau Kapal Pinisi Resto agar tidak perlu keluar dari gerbang utama kawasan.",
                    "Bagi pengunjung dari luar kota yang ingin masuk paling pagi keesokan harinya, menginap di hotel sekitar gerbang utama seperti Jelajahin Gateway Hotel atau cottage Laguna Pesisir Cottage mempersingkat waktu tempuh ke area parkir.",
                    "Menjelang sore setelah pukul 17:00 WIB, kamu bisa bergeser ke kawasan tepi pantai untuk menikmati hidangan laut di Dermaga Rasa Seafood sambil menyaksikan hiburan musik senja."
                ),
                imageRes = R.drawable.img_blog_kuliner
            )
        )
        return PortalData(kawasan, paketTiket, wahana, promo, acara, venue, kuliner, blog)
    }
}
