package com.ilactakip.app

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

class CatalogRulesTest {
    private fun born(ageYears: Long) = LocalDate.now().minusYears(ageYears).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val child = ChildProfile(1, "Çocuk", kind = "CHILD", birthDate = born(4))
    private val adult = ChildProfile(2, "Yetişkin", kind = "ADULT", birthDate = born(30))

    @Test fun childAdultRestrictions() {
        val childDrug = CatalogMedicine("c", "Çocuk formu", ageGroup = "CHILD", minMonths = 3, maxMonths = 71)
        val adultDrug = CatalogMedicine("a", "Yetişkin formu", ageGroup = "ADULT", minMonths = 216)
        assertNull(childDrug.blockedReason(child))
        assertNotNull(childDrug.blockedReason(adult))
        assertNull(adultDrug.blockedReason(adult))
        assertNotNull(adultDrug.blockedReason(child))
        assertNotNull(childDrug.blockedReason(child.copy(birthDate = NO_BIRTH_DATE)))
        assertNotNull(childDrug.blockedReason(child.copy(birthDate = born(8))))
        assertNotNull(CatalogMedicine("x", "Askıda", status = "SUSPENDED").blockedReason(adult))
    }

    @Test fun unknownDoesNotBecomeVerified() {
        val unknown = CatalogMedicine("u", "Bilinmeyen yaş")
        assertEquals("UNKNOWN", unknown.ageGroup)
        assertEquals("Yaş bilgisi doğrulanmadı", unknown.ageLabel)
        assertNull(unknown.blockedReason(child)) // form requires person-specific prescription confirmation
        assertEquals("ilac surubu", catalogNormalize("İLAÇ ŞURUBU"))
        assertEquals("ibuprofen", catalogNormalize("İBUPROFEN"))
    }

    @Test fun legacyAndStablePersonIdentity() {
        assertTrue(child.owns(Medicine(1, "Eski", "çocuk", 4)))
        assertTrue(child.owns(Medicine(2, "Yeni", "Eski isim", 4, personId = child.id)))
        assertFalse(child.owns(Medicine(3, "Diğer", "Çocuk", 4, personId = adult.id)))
        assertEquals("ADULT", ChildProfile(4, "1970", birthDate = 0L).effectiveKind())
    }

    @Test fun officialAssetIsComplete() {
        val file = listOf(File("src/main/assets/drug_catalog.tsv"), File("app/src/main/assets/drug_catalog.tsv"))
            .first { it.isFile }
        val products = file.bufferedReader().useLines(::parseCatalogLines)
        assertEquals(23618, products.size)
        assertEquals(22469, products.count { it.status == "ACTIVE" })
        assertEquals(843, products.count { it.status == "SUSPENDED" })
        assertEquals(305, products.count { it.status == "SPECIAL" })
        assertEquals(18, products.count { it.ageGroup != "UNKNOWN" })
        assertTrue(products.filter { it.ageGroup != "UNKNOWN" }.all { it.source.startsWith("https://") && it.canPlan })
        assertEquals("CHILD", products.single { it.id == "r:8699522705009" }.ageGroup)
        assertEquals("ADULT", products.single { it.id == "r:8699832090055" }.ageGroup)
        assertEquals("BOTH", products.single { it.id == "r:8683060570021" }.ageGroup)
    }
}
