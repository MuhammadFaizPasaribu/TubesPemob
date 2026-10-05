package com.kensato.stokobat.domain

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object Keamanan {
    const val MAKS_SALAH = 5
    const val KUNCI_MS = 30_000L

    const val USERNAME_MIN = 3
    const val USERNAME_MAKS = 20
    const val PASSWORD_MIN = 8
    const val PASSWORD_MAKS = 64

    private const val ITERASI = 100_000
    private const val PANJANG_KUNCI_BIT = 256

    fun normalUsername(username: String): String = username.trim().lowercase()

    fun cekUsername(username: String): String? = when {
        username.length < USERNAME_MIN -> "Username minimal $USERNAME_MIN karakter"
        username.length > USERNAME_MAKS -> "Username maksimal $USERNAME_MAKS karakter"
        !username.all { it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '_' } ->
            "Username hanya boleh huruf, angka, titik, dan garis bawah, tanpa spasi"
        !username.first().isLetter() -> "Username harus diawali huruf"
        else -> null
    }

    fun cekPassword(password: String): String? = when {
        password.length < PASSWORD_MIN -> "Password minimal $PASSWORD_MIN karakter"
        password.length > PASSWORD_MAKS -> "Password maksimal $PASSWORD_MAKS karakter"
        password.any { it.isWhitespace() } -> "Password tidak boleh berisi spasi"
        !password.any { it.isLetter() } || !password.any { it.isDigit() } -> "Password harus berisi huruf dan angka"
        else -> null
    }

    fun saltBaru(): String {
        val acak = ByteArray(16)
        SecureRandom().nextBytes(acak)
        return acak.hex()
    }

    fun hash(password: String, salt: String): String {
        val spec = PBEKeySpec(password.toCharArray(), salt.toByteArray(), ITERASI, PANJANG_KUNCI_BIT)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.hex()
        } finally {
            spec.clearPassword()
        }
    }

    fun cocok(password: String, salt: String, hashTersimpan: String): Boolean =
        MessageDigest.isEqual(hash(password, salt).toByteArray(), hashTersimpan.toByteArray())

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }
}
