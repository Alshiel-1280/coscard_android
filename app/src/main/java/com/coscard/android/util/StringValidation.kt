package com.coscard.android.util

fun String.trimmedCoscard(): String = trim()

fun String.normalizedForPeerKey(): String = trimmedCoscard().lowercase()

fun String.normalizedSnsForPeerKey(): String = trimmedCoscard().lowercase()

object ProfileValidation {
    fun isDisplayNameValid(value: String): Boolean = value.trimmedCoscard().length in 1..24

    fun isCharacterNameValid(value: String?): Boolean =
        (value ?: "").trimmedCoscard().length in 0..40

    fun isSnsUserIdValid(value: String?): Boolean {
        val trimmed = (value ?: "").trimmedCoscard()
        val disallowed = setOf('/', ':', '?', '#')
        return trimmed.length <= 50 &&
            trimmed.none { it.isWhitespace() || it in disallowed }
    }

    fun cleanOptional(value: String?): String? =
        value?.trimmedCoscard()?.takeIf { it.isNotEmpty() }
}
