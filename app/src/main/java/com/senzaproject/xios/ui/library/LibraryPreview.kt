package com.senzaproject.xios.ui.library

/**
 * Susunan pratinjau kartu kategori App Library (kuadran kiri-atas, kanan-atas, kiri-bawah, kanan-bawah).
 * Hingga 4 aplikasi: semuanya ikon penuh berurutan. Lebih dari 4: 3 ikon penuh dan kuadran
 * keempat berisi 2x2 ikon mini (maksimal 4).
 */
data class LibraryPreview(val full: Int, val mini: Int)

fun libraryPreview(count: Int): LibraryPreview =
    if (count <= 4) LibraryPreview(count.coerceAtLeast(0), 0)
    else LibraryPreview(3, minOf(4, count - 3))
