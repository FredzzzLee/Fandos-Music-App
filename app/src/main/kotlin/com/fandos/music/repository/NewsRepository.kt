/*
 * Fando's Music — Built-in News & Feature Highlights Repository
 */

package com.fandos.music.repository

import com.fandos.music.models.NewsItem
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NewsRepository
    @Inject
    constructor() {
        private val builtInNews: List<NewsItem> =
            listOf(
                NewsItem(
                    id = "fando-blend-launch",
                    title = "BARU: Fando's Music Blend — Gabungkan Selera Musik hingga 5 Teman!",
                    description = "Buat playlist otomatis yang diperbarui setiap hari, lengkap dengan Taste Match %, Generative Cover Art, Track Avatar Attribution, dan Blend Story yang bisa dibagikan.",
                    imageUrls = listOf("https://fandomusic.web.app/logo.png"),
                    important = true,
                    author = "Fando's Music",
                    timestamp = 1796400000L,
                ),
                NewsItem(
                    id = "fando-listen-together",
                    title = "Listen Together Online & LAN — Dengar Musik Bareng Real-Time",
                    description = "Buat room dengan kode 6 huruf atau link undangan, lalu sinkronkan pemutaran lagu bersama teman lewat Cloud Online maupun jaringan Wi-Fi lokal.",
                    imageUrls = listOf("https://fandomusic.web.app/logo.png"),
                    important = true,
                    author = "Fando's Music",
                    timestamp = 1796313600L,
                ),
                NewsItem(
                    id = "fando-cloud-sync",
                    title = "Sinkronisasi Cloud & Statistik Lintas Platform",
                    description = "Login sekali dengan akun Fando's Music untuk menyinkronkan Liked Songs, Playlist, riwayat dengar, dan statistik musik antara Android dan fandomusic.web.app.",
                    imageUrls = listOf("https://fandomusic.web.app/logo.png"),
                    important = false,
                    author = "Fando's Music",
                    timestamp = 1796227200L,
                ),
                NewsItem(
                    id = "fando-lyrics-canvas-audio",
                    title = "Lirik Sinkron Multi-Sumber, Terjemahan AI & Canvas Visual",
                    description = "Nikmati lirik real-time dari berbagai penyedia, terjemahan AI otomatis, visual animasi Canvas, serta pemutaran audio berkualitas tinggi.",
                    imageUrls = listOf("https://fandomusic.web.app/logo.png"),
                    important = false,
                    author = "Fando's Music",
                    timestamp = 1796140800L,
                ),
                NewsItem(
                    id = "fando-recognition-recap",
                    title = "Music Recognition & Kilas Balik Musik (Recap)",
                    description = "Kenali lagu yang sedang diputar di sekitarmu secara instan, dan pantau artis, album, serta jam dengar favoritmu lewat Recap interaktif.",
                    imageUrls = listOf("https://fandomusic.web.app/logo.png"),
                    important = false,
                    author = "Fando's Music",
                    timestamp = 1796054400L,
                ),
            )

        private val builtInContents: Map<String, String> =
            mapOf(
                "fando-blend-launch" to
                    """
                    # Fando's Music Blend

                    Sekarang kamu bisa menggabungkan selera musik dengan teman-temanmu secara otomatis!

                    ## Fitur Unggulan Blend:
                    - **Hingga 5 Peserta:** Undang hingga 4 teman lewat kode 6 karakter atau link `fandomusic.web.app/blend`.
                    - **Taste Match Score:** Hitung persentase kecocokan selera musik kalian berdasarkan artis, lagu favorit, dan pola jam mendengarkan.
                    - **Generative Cover Art:** Setiap Blend memiliki sampul gradien & geometris unik yang dibuat khusus dari kombinasi peserta.
                    - **Track Avatar Attribution:** Lihat avatar teman yang membawa setiap lagu di playlist — atau avatar bertumpuk untuk lagu favorit bersama.
                    - **Blend Story yang Bisa Dibagikan:** Buka modal Story interaktif berisi Taste Match, Lagu Pemersatu, Artis Favorit Bersama, dan Listening Vibe, lalu bagikan sebagai gambar HD ke WhatsApp atau Instagram Story.
                    - **Pembaruan Harian Otomatis:** Daftar lagu Blend berputar otomatis setiap hari mengikuti lagu yang sedang sering kalian putar.

                    Buka menu cepat di layar Beranda → **Blend** untuk mulai membuat Blend pertamamu!
                    """.trimIndent(),
                "fando-listen-together" to
                    """
                    # Listen Together (Online & LAN)

                    Nikmati sesi mendengarkan musik bareng teman tanpa repot:

                    - **Mode Online Cloud:** Buat room dengan kode 6 huruf dan bagikan link ke teman di mana saja.
                    - **Mode LAN / Wi-Fi Lokal:** Cocok untuk nongkrong bareng dengan latensi super rendah.
                    - **Sinkronisasi Presisi:** Play, pause, seek, dan antrean lagu tetap sinkron di semua perangkat.
                    """.trimIndent(),
                "fando-cloud-sync" to
                    """
                    # Sinkronisasi Cloud & Statistik Lintas Platform

                    Masuk menggunakan akun **Fando's Music** (Email atau Google) untuk menjaga koleksimu tetap aman:

                    - Sinkronisasi otomatis **Liked Songs**, **Playlist**, dan **Riwayat Putar**.
                    - Statistik mendengarkan (total waktu dengar, artis teratas, lagu teratas, jam & hari paling aktif) tersinkronisasi antara aplikasi Android dan **fandomusic.web.app**.
                    - Data statistik ini juga menjadi bahan utama untuk menghitung **Taste Match** di fitur **Blend**.
                    """.trimIndent(),
                "fando-lyrics-canvas-audio" to
                    """
                    # Pengalaman Audio & Visual Maksimal

                    - **Multi-Provider Lyrics:** Lirik sinkron baris demi baris dan kata demi kata.
                    - **Terjemahan AI:** Terjemahkan lirik lagu asing langsung di layar pemutar.
                    - **Fando's Music Canvas:** Tampilan animasi visual bergerak saat lagu diputar.
                    - **Equalizer & Audio Berkualitas:** Atur karakter suara sesuai perangkat audio favoritmu.
                    """.trimIndent(),
                "fando-recognition-recap" to
                    """
                    # Music Recognition & Recap

                    - **Kenali Lagu Instan:** Buka *Music Recognition* dari menu cepat Beranda untuk mendeteksi lagu yang sedang diputar di sekitarmu.
                    - **Recap & Listening Insights:** Lihat rangkuman artis, lagu, dan kebiasaan mendengarkanmu lengkap dengan kartu yang siap dibagikan.
                    """.trimIndent(),
            )

        suspend fun fetchNews(): List<NewsItem> = builtInNews

        suspend fun fetchNewsContent(id: String): String =
            builtInContents[id]
                ?: builtInNews.find { it.id == id }?.description.orEmpty()

        fun getCachedItem(id: String): NewsItem? = builtInNews.find { it.id == id }
    }
