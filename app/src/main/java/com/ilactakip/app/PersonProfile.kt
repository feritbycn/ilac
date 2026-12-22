package com.ilactakip.app

import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset

const val NO_BIRTH_DATE: Long = Long.MIN_VALUE

data class ChildProfile(
    val id: Int,
    val name: String,
    val age: String = "",
    val weight: String = "",
    val sickSince: Long = 0L,
    val note: String = "",
    val kind: String = "CHILD",
    val birthDate: Long = NO_BIRTH_DATE,
) {
    fun ageMonths(): Int? = if (birthDate == NO_BIRTH_DATE) null else runCatching {
        val born = Instant.ofEpochMilli(birthDate).atZone(ZoneOffset.UTC).toLocalDate()
        val today = LocalDate.now()
        if (born.isAfter(today)) null else Period.between(born, today).let { it.years * 12 + it.months }
    }.getOrNull()
    fun effectiveKind(): String = ageMonths()?.let { if (it >= 216) "ADULT" else "CHILD" } ?: kind
    fun kindLabel(): String = if (effectiveKind() == "ADULT") "Yetişkin" else "Çocuk"
    fun owns(m: Medicine): Boolean = if (m.personId > 0) m.personId == id else m.child.equals(name, ignoreCase = true)
}

