package com.example.planarm.data.preferences

/** Kualitas audio untuk streaming dan unduhan. */
enum class AudioQuality(val label: String, val description: String) {
    LOW("Rendah", "Hemat kuota, bitrate paling kecil"),
    MEDIUM("Sedang", "Seimbang, sekitar 128 kbps"),
    HIGH("Tinggi", "Kualitas terbaik yang tersedia")
}
