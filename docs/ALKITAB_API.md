# Integrasi Alkitab API (`sonnylazuardi/alkitab-api`)

## Skema GraphQL yang Didukung
Aplikasi mengimplementasikan query GraphQL persis sesuai dokumentasi repositori [`sonnylazuardi/alkitab-api`](https://github.com/sonnylazuardi/alkitab-api):

```graphql
{
  passages(version: tb, book: "Mazmur", chapter: 23) {
    verses {
      verse
      type
      content
    }
  }
}
```

## Sumber Hulu & Resiliensi
- Jika pengguna mengisi URL endpoint GraphQL self-hosted pada halaman **Pengaturan**, klien akan memprioritaskan endpoint tersebut.
- Jika kosong atau tidak dapat dijangkau, `AlkitabApiClient` secara otomatis mengakses sumber hulu yang sama dengan `sonnylazuardi/alkitab-api` (`https://alkitab.mobi/<version>/<bookAbbr>/<chapter>/`) dan mem-parsing HTML menggunakan Jsoup (ekuivalen Cheerio) dengan menjaga teks, nomor ayat, judul perikop (`title`), dan urutan ayat secara verbatim.

## Sinkronisasi SQLite (Room)
- Semua pasal tersimpan pada tabel `bible_verses` dan `synced_chapters`.
- Tabel `sync_checkpoints` menyimpan progres unduhan multi-pasal agar sinkronisasi kitab/seluruh Alkitab dapat dilanjutkan setelah koneksi terputus tanpa mengunduh ulang pasal yang sudah ada.
