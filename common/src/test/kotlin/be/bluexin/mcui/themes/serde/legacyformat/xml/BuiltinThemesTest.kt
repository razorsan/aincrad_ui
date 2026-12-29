package be.bluexin.mcui.themes.serde.legacyformat.xml

import kotlinx.serialization.decodeFromString
import nl.adaptivity.xmlutil.serialization.XML
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Os temas ALO, Underworld e Medieval: fragmentos válidos, sem apontar para o SAO, e com as texturas que usam. */
class BuiltinThemesTest {
    private val xml = XML { autoPolymorphic = true }
    private val fragments = listOf(
        "crosshair", "effects", "entity_health", "experience", "health_box", "hotbar", "jump_bar", "label", "party",
    )

    private fun text(path: String): String = requireNotNull(javaClass.getResourceAsStream(path)) { "$path não encontrado" }
        .use { it.bufferedReader().readText() }

    private fun check(theme: String) {
        for (name in fragments) {
            val src = text("/assets/saoui/themes/$theme/fragments/$name.xml")
            xml.decodeFromString<FragmentXml>(src)
            assertTrue("textures/sao/" !in src && "themes/sao/" !in src, "$theme/$name ainda usa textura do SAO")
        }
        val hud = text("/assets/saoui/themes/$theme/hud.xml")
        assertTrue("saoui.sao:" !in hud, "$theme/hud.xml aponta para fragmentos do SAO")
        for (tex in listOf("/assets/saoui/textures/$theme/gui.png", "/assets/saoui/textures/$theme/entities.png",
            "/assets/saoui/textures/$theme/bars.png",
            "/assets/saoui/themes/$theme/textures/slot.png", "/assets/saoui/themes/$theme/theme.mcui.json")) {
            assertNotNull(javaClass.getResource(tex), "$tex não existe")
        }
    }

    /** Todo tema mostra mana e estamina e segue a opção de hotbar do menu (e não uma opção só dele). */
    @Test
    fun `every theme has mana, stamina and the hotbar option`() {
        for (theme in listOf("sao", "alo", "underworld", "medieval", "sombrio", "os", "hex")) {
            val modern = theme != "os" && theme != "hex"
            val root = "/assets/saoui/themes/$theme"
            val health = text(if (modern) "$root/fragments/health_box.xml" else "$root/hud.xml")
            val hotbar = text(if (modern) "$root/fragments/hotbar.xml" else "$root/hud.xml")
            for (use in listOf("player.hasMana", "player.manaShown", "player.hasStamina", "player.staminaShown"))
                assertTrue(use in health, "$theme sem $use")
            for (use in listOf("isEnabled(VER_HOTBAR)", "isEnabled(HOR_HOTBAR)")) assertTrue(use in hotbar, "$theme sem $use")
            assertTrue("vertical_hotbar" !in hotbar, "$theme usa a opção antiga de hotbar")
            if (modern) assertTrue("staminaShown" in text("$root/fragments/party.xml"), "$theme sem estamina na party")
        }
    }

    @Test
    fun `alo theme is complete`() = check("alo")

    @Test
    fun `underworld theme is complete`() = check("underworld")

    @Test
    fun `medieval theme is complete`() = check("medieval")

    @Test
    fun `sombrio theme is complete`() = check("sombrio")

    @Test
    fun `ggo theme is gone`() {
        assertTrue(javaClass.getResource("/assets/saoui/themes/ggo/hud.xml") == null)
    }
}
