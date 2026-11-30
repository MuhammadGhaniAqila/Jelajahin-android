package com.smktelkom.jelajahin.ui

import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.smktelkom.jelajahin.MainActivity
import com.smktelkom.jelajahin.R
import com.smktelkom.jelajahin.data.JelajahinRepository
import com.smktelkom.jelajahin.databinding.FragmentAkunBinding

class AkunFragment : Fragment() {

    private var _binding: FragmentAkunBinding? = null
    private val binding get() = _binding!!

    private var isRegisterMode = false
    private var passwordVisible = false

    private val repoListener: () -> Unit = {
        if (_binding != null && isAdded) {
            renderState()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAkunBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = activity as? MainActivity

        binding.btnAkunBack.setOnClickListener {
            main?.navigateToTab(R.id.nav_beranda)
        }

        binding.tabLoginMode.setOnClickListener {
            isRegisterMode = false
            renderAuthMode()
        }
        binding.tabRegisterMode.setOnClickListener {
            isRegisterMode = true
            renderAuthMode()
        }
        binding.tvSwitchAuthPrompt.setOnClickListener {
            isRegisterMode = !isRegisterMode
            renderAuthMode()
        }

        binding.btnTogglePassword.setOnClickListener {
            passwordVisible = !passwordVisible
            binding.etAuthPassword.inputType = if (passwordVisible) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            binding.etAuthPassword.setSelection(binding.etAuthPassword.text?.length ?: 0)
        }

        binding.btnForgotPassword.setOnClickListener {
            Toast.makeText(
                requireContext(),
                "Tautan reset kata sandi telah dikirim ke email terdaftar.",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.btnAuthSubmit.setOnClickListener { handleAuthSubmit() }

        binding.btnQuickGoogle.setOnClickListener {
            JelajahinRepository.login("pengunjung@jelajahin.id", "Findy Alamsyah")
            Toast.makeText(requireContext(), "Berhasil masuk via Google! E-Ticket & Antrean aktif.", Toast.LENGTH_SHORT).show()
        }

        binding.btnQuickWa.setOnClickListener {
            JelajahinRepository.login("wisatawan@jelajahin.id", "Wisatawan Jelajahin")
            Toast.makeText(requireContext(), "Verifikasi WhatsApp OTP berhasil!", Toast.LENGTH_SHORT).show()
        }

        // Profile menu shortcuts
        binding.menuMyTickets.setOnClickListener { main?.openJelajah(0, null) }
        binding.menuBookNew.setOnClickListener { main?.openTiketBooking() }
        binding.menuExplorePromos.setOnClickListener { main?.openJelajah(2, "Promo") }
        binding.menuCareInfo.setOnClickListener {
            Toast.makeText(
                requireContext(),
                "Customer Care Jelajahin: (021) 5000-7788 • Buka 09:00 - 18:00 WIB",
                Toast.LENGTH_LONG
            ).show()
        }
        binding.btnLogout.setOnClickListener {
            JelajahinRepository.logout()
            Toast.makeText(requireContext(), "Anda telah keluar dari akun Jelajahin.", Toast.LENGTH_SHORT).show()
        }

        JelajahinRepository.addListener(repoListener)
        renderAuthMode()
        renderState()
    }

    override fun onDestroyView() {
        JelajahinRepository.removeListener(repoListener)
        _binding = null
        super.onDestroyView()
    }

    private fun renderAuthMode() {
        val ctx = requireContext()
        if (isRegisterMode) {
            binding.tabRegisterMode.setBackgroundResource(R.drawable.bg_segmented_active)
            binding.tabRegisterMode.setTextColor(ContextCompat.getColor(ctx, R.color.brand_navy))
            binding.tabLoginMode.setBackgroundColor(Color.TRANSPARENT)
            binding.tabLoginMode.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            binding.layoutRegisterExtra.visibility = View.VISIBLE
            binding.tvAuthHeading.text = "Daftar Akun Wisatawan"
            binding.btnAuthSubmit.text = "Daftar & Lanjut Pesan"
            binding.tvSwitchAuthPrompt.text = "Sudah punya akun Jelajahin? Masuk Sekarang"
        } else {
            binding.tabLoginMode.setBackgroundResource(R.drawable.bg_segmented_active)
            binding.tabLoginMode.setTextColor(ContextCompat.getColor(ctx, R.color.brand_navy))
            binding.tabRegisterMode.setBackgroundColor(Color.TRANSPARENT)
            binding.tabRegisterMode.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            binding.layoutRegisterExtra.visibility = View.GONE
            binding.tvAuthHeading.text = "Masuk ke Akun Anda"
            binding.btnAuthSubmit.text = "Masuk Sekarang"
            binding.tvSwitchAuthPrompt.text = "Belum memiliki akun wisatawan? Daftar Sekarang"
        }
    }

    private fun renderState() {
        val user = JelajahinRepository.currentUser
        if (user == null) {
            binding.tvAkunToolbarTitle.text = "Masuk Akun"
            binding.layoutAuthView.visibility = View.VISIBLE
            binding.layoutProfileView.visibility = View.GONE
        } else {
            binding.tvAkunToolbarTitle.text = "Profil Wisatawan"
            binding.layoutAuthView.visibility = View.GONE
            binding.layoutProfileView.visibility = View.VISIBLE

            val initials = user.namaLengkap.split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercase() }
                .ifEmpty { "JL" }

            binding.tvProfileInitial.text = initials
            binding.tvProfileName.text = user.namaLengkap
            binding.tvProfileEmail.text = user.email
            binding.tvProfileContact.text = "NIK: ${user.nik.ifBlank { "-" }}  •  WA: ${user.noWa.ifBlank { "-" }}"
            binding.tvStatTickets.text = JelajahinRepository.tickets.size.toString()
            binding.tvStatQueues.text = JelajahinRepository.queues.size.toString()
            binding.tvStatMaxSlot.text = JelajahinRepository.maxAllowedQueues().toString()
        }
    }

    private fun handleAuthSubmit() {
        val email = binding.etAuthEmail.text?.toString()?.trim().orEmpty()
        val pass = binding.etAuthPassword.text?.toString().orEmpty()

        if (email.isEmpty() || !email.contains("@")) {
            binding.etAuthEmail.error = "Masukkan alamat email yang valid"
            return
        }
        if (pass.length < 6) {
            binding.etAuthPassword.error = "Kata sandi minimal 6 karakter"
            return
        }

        if (isRegisterMode) {
            val nama = binding.etRegName.text?.toString()?.trim().orEmpty()
            val nik = binding.etRegNik.text?.toString()?.trim().orEmpty()
            val wa = binding.etRegWa.text?.toString()?.trim().orEmpty()
            if (nama.isEmpty()) {
                binding.etRegName.error = "Nama lengkap wajib diisi"
                return
            }
            if (nik.length < 16) {
                binding.etRegNik.error = "NIK harus 16 digit angka"
                return
            }
            if (wa.length < 9) {
                binding.etRegWa.error = "Masukkan nomor WhatsApp aktif"
                return
            }
            JelajahinRepository.register(nama, email, nik, wa)
            Toast.makeText(requireContext(), "Akun berhasil didaftarkan! Selamat datang, $nama.", Toast.LENGTH_LONG).show()
        } else {
            val profile = JelajahinRepository.login(email)
            Toast.makeText(requireContext(), "Selamat datang kembali, ${profile.namaLengkap}!", Toast.LENGTH_SHORT).show()
        }
    }
}
