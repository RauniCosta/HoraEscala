package br.com.pontosync.ui.components

import br.com.pontosync.domain.model.DeveloperProfile
import br.com.pontosync.domain.model.VerbaCode
import br.com.pontosync.ui.theme.AmberDebitLight
import br.com.pontosync.ui.theme.DarkPontoSyncPalette
import br.com.pontosync.ui.theme.EmeraldCreditLight
import br.com.pontosync.ui.theme.LightPontoSyncPalette
import br.com.pontosync.ui.theme.PurpleHolidayLight
import br.com.pontosync.ui.theme.SlateCompensatedLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProMaxComponentsTest {

    @Test
    fun `deve aplicar identificacao tripla Icone + Rotulo + Cor distinta para cada verba oficial`() {
        val v154Style = resolveVerbaVisualStyle(VerbaCode.V154)
        assertTrue(v154Style.badgeTitle.contains("V154"))
        assertEquals(EmeraldCreditLight, v154Style.contentColor)

        val d036Style = resolveVerbaVisualStyle(VerbaCode.D036)
        assertTrue(d036Style.badgeTitle.contains("D036"))
        assertEquals(AmberDebitLight, d036Style.contentColor)

        val c502Style = resolveVerbaVisualStyle(VerbaCode.C502)
        assertTrue(c502Style.badgeTitle.contains("C502"))
        assertEquals(SlateCompensatedLight, c502Style.contentColor)

        val v171Style = resolveVerbaVisualStyle(VerbaCode.V171)
        assertTrue(v171Style.badgeTitle.contains("V171"))
        assertEquals(PurpleHolidayLight, v171Style.contentColor)

        val v003Style = resolveVerbaVisualStyle(VerbaCode.V003)
        assertTrue(v003Style.badgeTitle.contains("V003"))
    }

    @Test
    fun `deve conter os metadados validos do aplicativo no DeveloperProfile`() {
        assertEquals("PontoSync Project", DeveloperProfile.DEVELOPER_NAME)
        assertEquals("contato@pontosync.example", DeveloperProfile.DEVELOPER_EMAIL)
        assertEquals("https://github.com/RauniCosta/HoraEscala", DeveloperProfile.DEVELOPER_GITHUB)
        assertEquals("br.com.pontosync", DeveloperProfile.APPLICATION_ID)
        assertEquals("1.2.0", DeveloperProfile.VERSION_NAME)
    }

    @Test
    fun `HumanDateFormatter deve formatar competencias e datas em portugues natural`() {
        assertEquals("Setembro 2026", HumanDateFormatter.formatYearMonth("2026-09"))
        assertEquals("Novembro 2026", HumanDateFormatter.formatYearMonth("2026-11"))
        assertEquals("17/11/2026", HumanDateFormatter.formatBrDate("2026-11-17"))
        assertTrue(HumanDateFormatter.formatShortDate("2026-11-17").startsWith("17 "))
        assertTrue(HumanDateFormatter.formatShortWeekday("2026-11-17").isNotBlank())
    }

    @Test
    fun `paletas claro e escuro devem manter tokens distintos e coerentes`() {
        assertFalse(LightPontoSyncPalette.isDark)
        assertTrue(DarkPontoSyncPalette.isDark)
        assertNotEquals(LightPontoSyncPalette.canvas, DarkPontoSyncPalette.canvas)
        assertNotEquals(LightPontoSyncPalette.actionPrimary, DarkPontoSyncPalette.actionPrimary)
        assertEquals(EmeraldCreditLight, LightPontoSyncPalette.credit)
        assertEquals(AmberDebitLight, LightPontoSyncPalette.debit)
        assertEquals(SlateCompensatedLight, LightPontoSyncPalette.scheduled)
        assertEquals(PurpleHolidayLight, LightPontoSyncPalette.holiday)
    }
}
