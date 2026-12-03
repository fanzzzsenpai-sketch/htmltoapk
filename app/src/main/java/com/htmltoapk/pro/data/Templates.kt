package com.htmltoapk.pro.data

data class Template(val html: String, val css: String, val js: String)

object Templates {
    val names = listOf("Website", "Portfolio", "Dashboard", "Landing Page", "Web App", "E-Commerce")

    private val baseCss = """
        body { margin: 0; min-height: 100vh; background: #000; color: #fff; font-family: system-ui, sans-serif; padding: 20px; box-sizing: border-box; }
        h1 { font-weight: 700; }
        .glass { background: rgba(255,255,255,.08); border: 1px solid rgba(255,255,255,.3); border-radius: 24px; padding: 18px; margin: 12px 0; }
        .btn { display: inline-block; border: 1px solid rgba(255,255,255,.6); background: rgba(255,255,255,.12); color: #fff; border-radius: 999px; padding: 12px 22px; cursor: pointer; }
        .btn:active { transform: scale(.95); box-shadow: 0 0 18px rgba(255,255,255,.6); }
    """.trimIndent()

    private val baseJs = """
        document.querySelectorAll('.btn').forEach(function (b) {
          b.addEventListener('click', function () { console.log('Klik: ' + b.textContent.trim()); });
        });
    """.trimIndent()

    fun get(name: String): Template {
        val (title, body) = when (name) {
            "Website" -> "Website Saya" to
                "<h1>Selamat datang</h1><div class=\"glass\"><p>Tulis isi website Anda di sini.</p><button class=\"btn\">Hubungi Kami</button></div>"
            "Portfolio" -> "Portfolio" to
                "<h1>Nama Anda</h1><div class=\"glass\"><p>Ceritakan tentang diri dan karya Anda.</p></div>"
            "Dashboard" -> "Dashboard" to
                "<h1>Dashboard</h1><div class=\"glass\"><p>Tambahkan kartu data Anda di sini.</p></div>"
            "Landing Page" -> "Landing Page" to
                "<h1>Judul Produk</h1><div class=\"glass\"><p>Jelaskan manfaat utama produk Anda.</p><button class=\"btn\">Mulai Sekarang</button></div>"
            "Web App" -> "Web App" to
                "<h1>Web App</h1><div class=\"glass\"><input placeholder=\"Ketik sesuatu\"><button class=\"btn\">Kirim</button></div>"
            "E-Commerce" -> "Toko" to
                "<h1>Toko Saya</h1><div class=\"glass\"><p>Daftar produk Anda di sini.</p><button class=\"btn\">Tambah ke Keranjang</button></div>"
            else -> "Project Baru" to
                "<h1>Project Baru</h1><div class=\"glass\"><p>Mulai tulis HTML, CSS, dan JavaScript Anda.</p></div>"
        }
        val html = """<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>$title</title>
<link rel="stylesheet" href="style.css">
</head>
<body>
$body
<script src="script.js"></script>
</body>
</html>
"""
        return Template(html, baseCss, baseJs)
    }
}
