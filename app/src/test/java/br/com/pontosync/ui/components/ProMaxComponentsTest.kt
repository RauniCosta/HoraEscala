package br.com.pontosync.ui.components

import br.com.pontosync.domain.model.DeveloperProfile
import br.com.pontosync.domain.model.VerbaCode
import br.com.pontosync.ui.theme.AmberDebitLight
import br.com.pontosync.ui.theme.EmeraldCreditLight
import br.com.pontosync.ui.theme.PurpleHolidayLight
import br.com.pontosync.ui.theme.SlateCompensatedLight
import org.junit.Assert.assertEquals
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
        assertEquals("1.0.0", DeveloperProfile.VERSION_NAME)
    }
}
