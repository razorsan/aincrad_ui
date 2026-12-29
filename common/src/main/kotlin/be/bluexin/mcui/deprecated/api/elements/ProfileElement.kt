package be.bluexin.mcui.deprecated.api.elements

import be.bluexin.mcui.GLCore
import be.bluexin.mcui.deprecated.screens.CoreGUI
import be.bluexin.mcui.themes.loader.ThemePalette
import be.bluexin.mcui.themes.miniscript.ColSource
import be.bluexin.mcui.themes.miniscript.WeightSource
import be.bluexin.mcui.util.Client
import be.bluexin.mcui.util.HealthStep
import be.bluexin.mcui.util.IconCore
import be.bluexin.mcui.util.math.BoundingBox2D
import be.bluexin.mcui.util.math.Vec2d
import be.bluexin.mcui.util.math.vec
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.util.Mth
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Player
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Painel Perfil ao lado do menu (como no Aincrad UI): nome, o jogador em 3D seguindo o mouse,
 * LV e vida, barras de vida e XP, DEF / ATK e o saldo de Col do Aincrad Market.
 */
class ProfileElement(var player: Player, override var listed: Boolean) : IconElement(IconCore.PROFILE) {

    var w = 110
    var h = 190

    override var pos: Vec2d = if (!listed) Vec2d(-w - 25.0, -(h / 2.0) - 25) else super.pos

    override var destination: Vec2d = if (!listed) Vec2d(-w - 20.0, -(h / 2.0) - 13) else super.destination

    override val boundingBox: BoundingBox2D
        get() = if (!listed) BoundingBox2D(pos, pos) else BoundingBox2D(pos, pos + vec(w, h))


    override fun drawBackground(poseStack: PoseStack, mouse: Vec2d, partialTicks: Float) {
        if (!canDraw) return
        val a = transparency
        if (a < 0.05f) return
        val x = pos.xi
        // Centralizado na altura da tela (a posição do elemento é relativa ao orbe, que fica alto).
        val screenH = Client.mc.window.guiScaledHeight
        val originY = poseStack.last().pose().m31()
        val y = ((screenH - h) / 2f - originY).roundToInt()
        GLCore.withGraphics(poseStack) { g -> drawPanel(g, player, x, y, w, h, a, mouse.x.toFloat(), mouse.y.toFloat()) }
        GLCore.color(1f, 1f, 1f, 1f)
    }

    override fun draw(poseStack: PoseStack, mouse: Vec2d, partialTicks: Float) {
    }

    override fun drawForeground(poseStack: PoseStack, mouse: Vec2d, partialTicks: Float) {
    }

    override fun move(delta: Vec2d) {
        CoreGUI.animator.removeAnimationsFor(this)
    }

    companion object {
        private fun argb(alpha: Float, rgb: Int) = ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24) or (rgb and 0xFFFFFF)

        /** Desenha o painel em coordenadas do [g]; usado pela categoria Perfil e direto no menu de pausa. */
        fun drawPanel(g: GuiGraphics, player: Player, x: Int, y: Int, w: Int, h: Int, a: Float, mouseX: Float, mouseY: Float) {
            val font = Client.mc.font

            ThemePalette.panel(g, x, y, w, h, a, 0.85f)

            val name = font.plainSubstrByWidth(player.name.string, w - 12)
            g.drawString(font, name, x + w / 2 - font.width(name) / 2, y + 7, argb(a, ThemePalette.ink(0x202020)), false)

            val col = ColSource.text()
            val weight = WeightSource.text()
            val extra = (if (col.isNotEmpty()) 12 else 0) + (if (weight.isNotEmpty()) 12 else 0)
            val modelBottom = y + h - 52 - extra
            val scale = max(18, min(42, (h - 80 - extra) / 2))
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                g, x + w / 2, modelBottom, scale,
                (x + w / 2) - mouseX, (modelBottom - scale * 1.6f) - mouseY, player
            )

            val ly = y + h - 46 - extra
            val pct = if (player.maxHealth > 0) (player.health / player.maxHealth).coerceIn(0f, 1f) else 0f
            val hpText = "${Mth.ceil(player.health)} / ${Mth.ceil(player.maxHealth)}"
            g.drawString(font, "LV ${be.bluexin.mcui.themes.miniscript.LevelSource.level(player)}", x + 8, ly, argb(a, ThemePalette.ink(0x303030)), false)
            g.drawString(font, hpText, x + w - 8 - font.width(hpText), ly, argb(a, ThemePalette.ink(0x303030)), false)
            val step = HealthStep.getStep(player, pct.toDouble()).rgba ushr 8
            g.fill(x + 8, ly + 11, x + w - 8, ly + 15, ThemePalette.shade(argb(0.33f * a, 0x101418)))
            g.fill(x + 8, ly + 11, x + 8 + ((w - 16) * pct).toInt(), ly + 15, argb(a, step))
            g.fill(x + 8, ly + 17, x + w - 8, ly + 19, ThemePalette.shade(argb(0.33f * a, 0x101418)))
            g.fill(x + 8, ly + 17, x + 8 + ((w - 16) * be.bluexin.mcui.themes.miniscript.LevelSource.progress(player)).toInt(), ly + 19, argb(a, ThemePalette.xp))

            val atk = "ATK " + (Math.round(player.getAttributeValue(Attributes.ATTACK_DAMAGE) * 10) / 10.0)
            g.drawString(font, "DEF ${player.armorValue}", x + 8, ly + 24, argb(a, ThemePalette.ink(0x505050)), false)
            g.drawString(font, atk, x + w - 8 - font.width(atk), ly + 24, argb(a, ThemePalette.ink(0x505050)), false)
            var row = ly + 36
            if (weight.isNotEmpty()) {
                g.drawString(font, "Peso", x + 8, row, argb(a, ThemePalette.ink(0x505050)), false)
                g.drawString(font, weight, x + w - 8 - font.width(weight), row, argb(a, ThemePalette.vivid(WeightSource.rgb())), false)
                row += 12
            }
            if (col.isNotEmpty()) {
                g.drawString(font, "Saldo", x + 8, row, argb(a, ThemePalette.ink(0x505050)), false)
                g.drawString(font, col, x + w - 8 - font.width(col), row, argb(a, ThemePalette.gold), false)
            }
                }
    }
}
