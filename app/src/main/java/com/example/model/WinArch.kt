package com.example.model

enum class WinArch(
    val bits: Int,
    val code: String,
    val titleUz: String,
    val osBadge: String,
    val programFilesFolder: String
) {
    X86(
        bits = 32,
        code = "x86",
        titleUz = "32-bit (x86)",
        osBadge = "Windows 11 Pro • 32-bit (x86)",
        programFilesFolder = "Program Files (x86)"
    ),
    X64(
        bits = 64,
        code = "x64",
        titleUz = "64-bit (x64)",
        osBadge = "Windows 11 Pro • 64-bit (x64)",
        programFilesFolder = "Program Files"
    );

    companion object {
        fun fromCode(code: String?): WinArch = when (code) {
            "x86" -> X86
            else -> X64
        }
    }
}
