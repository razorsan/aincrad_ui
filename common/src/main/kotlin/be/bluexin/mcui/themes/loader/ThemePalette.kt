package be.bluexin.mcui.themes.loader

import be.bluexin.mcui.Constants
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.ResourceLocation
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Cores do tema ativo para os painéis desenhados por código (Perfil, Efeitos/Durabilidade, inventário, popups).
 * O tema define no style.css:
 *
 * ```
 * .panel { background-color: #1C1622F2; color: #E8D5B0FF; }  fundo e texto
 * .panel .accent { background-color: #D8963AFF; }            filete, seleção e contorno
 * .panel .gold { color: #FFD27AFF; }                         saldo de Col
 * .panel .xp { background-color: #8A5CE0FF; }                barra de XP
 * .panel .mana { background-color: #8A5CE0FF; }              barra de mana do Grimório
 * ```
 *
 * O Aincrad Market usa [color], [onAccent], [header], [night], [frame] e [dark] por reflexão, e o Epic Arcana
 * [themed], [dark], [ink], [night], [frame], [container], [nightTexture] e [containerTexture]: não renomear.
 *
 * Sem `.panel` (SAO, OS, Hex) nada muda: os painéis claros de sempre.
 */
object ThemePalette {
    private const val ACCENT = 0xFFBA66
    private const val GOLD = 0xB37400
    private const val XP = 0x2ADDF5
    private const val MANA = 0x3A8DFF

    /** O amarelo de destaque e os brilhos das barras nas telas claras. */
    private const val LIGHT_GOLD = 0xF5C24A
    private const val XP_SHINE = 0x8AF0FF
    private const val MANA_SHINE = 0x8ABFFF

    /** Marca, junto com a versão, a textura que não deu para recolorir neste tema. */
    private const val FAILED = -1

    private var background: Int? = null
    private var backgroundAlpha = 1f
    private var text = 0x202020

    /** O tema pinta os painéis. Sem isto, tudo aqui devolve a cor recebida. */
    @JvmStatic
    val themed get() = background != null

    /** Sombra no texto dos painéis do HUD: num fundo claro ela só borra. */
    @JvmStatic
    val hudShadow get() = background == null || dark

    /** Muda a cada tema carregado: as texturas recoloridas se refazem. */
    internal var version = 0
        private set

    @JvmStatic
    var accent = ACCENT
        private set

    @JvmStatic
    var gold = GOLD
        private set

    @JvmStatic
    var xp = XP
        private set

    @JvmStatic
    var mana = MANA
        private set

    /** O fundo do painel é escuro: sombras viram brilho e as cores vivas não são escurecidas. */
    @JvmStatic
    var dark = false
        private set

    internal fun reset() {
        version++
        background = null
        backgroundAlpha = 1f
        text = 0x202020
        accent = ACCENT
        gold = GOLD
        xp = XP
        mana = MANA
        dark = false
    }

    /** Uma regra do style.css, cores em RRGGBBAA. */
    internal fun style(selector: String, bg: Int?, fg: Int?) {
        when (selector) {
            ".panel" -> {
                if (bg != null) {
                    background = bg ushr 8
                    backgroundAlpha = (bg and 0xFF) / 255f
                    dark = luminance(bg ushr 8) < 0.45f
                }
                if (fg != null) text = fg ushr 8
            }

            ".panel .accent" -> if (bg != null) accent = bg ushr 8
            ".panel .gold" -> if (fg != null) gold = fg ushr 8
            ".panel .xp" -> if (bg != null) xp = bg ushr 8
            ".panel .mana" -> if (bg != null) mana = bg ushr 8
        }
    }

    /** Texto do painel: recebe o cinza do painel claro do SAO e devolve o tom igual no tema (0xRRGGBB). */
    @JvmStatic
    fun ink(grey: Int): Int {
        val bg = background ?: return grey and 0xFFFFFF
        val t = (((grey and 0xFF) - 0x20) / (0xFF - 0x20).toFloat()).coerceIn(0f, 1f)
        return mix(text, bg, t)
    }

    /** Preto translúcido do painel claro (linhas, trilhos, divisórias); num painel escuro vira claro. 0xAARRGGBB. */
    @JvmStatic
    fun shade(argb: Int): Int = if (background == null) argb else (argb and 0xFF000000.toInt()) or text

    /** Cor com significado (bom, ruim, peso): clareia num painel escuro para continuar legível. 0xRRGGBB. */
    @JvmStatic
    fun vivid(rgb: Int): Int = if (dark) mix(rgb and 0xFFFFFF, 0xFFFFFF, max(0f, 0.62f - luminance(rgb))) else rgb and 0xFFFFFF

    /**
     * Converte uma cor das telas claras do SAO (0xAARRGGBB) para a do tema, com a mesma transparência:
     * cinzas viram o tom igual entre o texto e o fundo, amarelos viram o destaque, tons pastel viram o fundo
     * tingido e o resto só clareia se o fundo for escuro. Sem `.panel`, devolve a própria cor.
     */
    @JvmStatic
    fun color(argb: Int): Int {
        val bg = background ?: return argb
        val rgb = argb and 0xFFFFFF
        val r = rgb shr 16 and 0xFF
        val g = rgb shr 8 and 0xFF
        val b = rgb and 0xFF
        val hi = max(r, max(g, b))
        val lo = min(r, min(g, b))
        val saturation = if (hi == 0) 0f else (hi - lo) / hi.toFloat()
        val out = when {
            rgb == LIGHT_GOLD || rgb == ACCENT -> accent
            rgb == GOLD -> gold
            rgb == XP -> xp
            rgb == XP_SHINE -> mix(xp, 0xFFFFFF, 0.35f)
            rgb == MANA -> mana
            rgb == MANA_SHINE -> mix(mana, 0xFFFFFF, 0.35f)
            saturation < 0.06f -> {
                val t = ((g - 0x20) / (0xFF - 0x20).toFloat()).coerceIn(0f, 1f)
                // Texto secundário um pouco mais forte: no fundo do tema ele some mais que no branco.
                mix(text, bg, if (t < 0.7f) t * 0.75f else t)
            }
            lo >= 0x90 -> {
                val yellow = r >= g && g > b && g - b > r - g
                val hue = if (yellow) accent else full(r, g, b, lo, hi)
                mix(bg, hue, min(0.6f, saturation * if (yellow) 1.1f else 2f))
            }
            dark -> vivid(rgb)
            // Num fundo claro mas não branco (o bege do Medieval), escurece para não sumir.
            else -> mix(rgb, text, min(0.5f, (1f - luminance(bg)) * 1.4f))
        }
        return (argb and 0xFF000000.toInt()) or out
    }

    /** Texto em cima da cor de destaque; sem tema, a cor recebida. 0xAARRGGBB. */
    @JvmStatic
    fun onAccent(argb: Int): Int = when {
        background == null -> argb
        luminance(accent) > 0.5f -> 0xFF1B1B1B.toInt()
        else -> 0xFFFFF8E8.toInt()
    }

    /** Faixa de título com texto branco em cima; sem tema, a cor recebida. 0xAARRGGBB. */
    @JvmStatic
    fun header(argb: Int): Int {
        val bg = background ?: return argb
        return (argb and 0xFF000000.toInt()) or if (dark) mix(bg, accent, 0.4f) else mix(text, accent, 0.5f)
    }

    /** Elemento escuro do HUD (calendário, montaria) no painel do tema: branco vira o texto, preto o fundo. 0xAARRGGBB. */
    @JvmStatic
    fun hud(argb: Int): Int {
        val bg = background ?: return argb
        val rgb = argb and 0xFFFFFF
        val out = when {
            rgb == ACCENT -> accent
            chroma(rgb) < 0.12f -> mix(bg, text, luminance(rgb))
            dark -> vivid(rgb)
            else -> mix(rgb, text, 0.55f)
        }
        return (argb and 0xFF000000.toInt()) or out
    }

    /** Painel do HUD: o do tema ou, sem tema, o escuro translúcido com o filete em [line]. */
    @JvmStatic
    fun hudPanel(g: GuiGraphics, x: Int, y: Int, w: Int, h: Int, line: Int) {
        if (background != null) return panel(g, x, y, w, h, 1f, 0.85f)
        g.fill(x, y, x + w, y + h, 0xA0141414.toInt())
        g.fill(x, y, x + w, y + 1, line)
    }

    /** Tom escuro do tema: o fundo, ou a cor do texto escurecida se o painel é claro. */
    private val deep get() = background.let { if (it == null || dark) it ?: 0 else mix(text, 0, 0.45f) }

    /** Tom claro do tema, para texto em cima de [deep]. */
    private val light get() = background.let { if (it == null || dark) text else mix(it, 0xFFFFFF, 0.35f) }

    /** O destaque, claro o bastante para aparecer em cima de [deep]. */
    private val glow get() = background.let { if (it == null || dark || luminance(accent) >= 0.5f) lift(accent) else mix(accent, it, 0.8f) }

    private fun lift(rgb: Int) = mix(rgb, 0xFFFFFF, max(0f, 0.62f - luminance(rgb)))

    /**
     * Telas que são escuras em qualquer tema (Epic Arcana, roda de magias, tela de morte): o escuro ganha o tom do tema,
     * dourado e molduras viram o destaque, ciano vira a mana e o branco o tom claro. 0xAARRGGBB.
     */
    @JvmStatic
    fun night(argb: Int): Int {
        if (background == null) return argb
        val rgb = argb and 0xFFFFFF
        val r = rgb shr 16 and 0xFF
        val g = rgb shr 8 and 0xFF
        val b = rgb and 0xFF
        val hi = max(r, max(g, b))
        val lo = min(r, min(g, b))
        val l = luminance(rgb)
        val out = when {
            rgb == XP -> lift(xp)
            hi < 0x60 || (hi - lo) < 0.2f * hi ->
                if (l < 0.08f) mix(0, deep, 0.35f + 0.65f * l / 0.08f) else mix(deep, light, l - 0.08f + 0.08f * l)
            r < hi * 0.6f && b >= g * 0.85f && g > r -> mix(mix(0, lift(mana), hi / 255f), 0xFFFFFF, lo / 510f)
            else -> mix(mix(deep, glow, min(1f, hi / 229f)), 0xFFFFFF, max(0, lo - 0x40) / 510f)
        }
        return (argb and 0xFF000000.toInt()) or out
    }

    /** Moldura ou título numa tela escura: o destaque do tema, tão forte quanto a cor recebida. 0xAARRGGBB. */
    @JvmStatic
    fun frame(argb: Int): Int {
        if (background == null) return argb
        val hi = max(argb shr 16 and 0xFF, max(argb shr 8 and 0xFF, argb and 0xFF))
        return (argb and 0xFF000000.toInt()) or mix(deep, glow, min(1f, hi / 229f))
    }

    /** Os cinzas de um baú do Minecraft: painel, espaços, sombra e brilho no tom do tema. 0xAARRGGBB. */
    @JvmStatic
    fun container(argb: Int): Int {
        val bg = background ?: return argb
        val grey = argb shr 8 and 0xFF
        val out = when {
            grey > 0xC6 -> mix(bg, if (dark) accent else 0xFFFFFF, (grey - 0xC6) / 57f * 0.6f)
            grey >= 0x8B -> mix(bg, text, (0xC6 - grey) / 59f * 0.22f)
            grey >= 0x37 -> mix(bg, text, 0.22f + (0x8B - grey) / 84f * 0.33f)
            else -> mix(bg, text, 0.55f + (0x37 - grey) / 55f * 0.25f)
        }
        return (argb and 0xFF000000.toInt()) or out
    }

    /** O painel "You are Dead": fundo do tema, favos no destaque e as letras na cor do texto. */
    private fun death(argb: Int, x: Int, y: Int): Int {
        val bg = background ?: return argb
        val alpha = argb ushr 24
        if (alpha < 0x20) return argb
        val grey = argb shr 8 and 0xFF
        val line = ((grey - 0x94) / 27f).coerceIn(0f, 1f)
        val out = when {
            grey < 0x8C -> accent
            x in 104..214 && y in 40..68 -> mix(bg, text, line)
            else -> mix(bg, accent, line * 0.6f)
        }
        return (min(255, alpha * 3 / 2) shl 24) or out
    }

    /** A cor do orbe atrás dos ícones, do repouso (0) ao mouse em cima (1). 0xRRGGBB. */
    @JvmStatic
    fun orb(hover: Float): Int {
        val bg = background ?: return mix(0xCCCCCC, 0xFFBA66, hover)
        return mix(if (dark) mix(bg, text, 0.3f) else mix(bg, 0xFFFFFF, 0.3f), accent, hover)
    }

    /** O orbe no formato do tema (menu redondo, escudo...); sem tema, o do SAO. */
    @JvmStatic
    val orbTexture get() = if (background == null) ThemeTextures.SAO_GUI else ThemeTextures.gui

    /** Textura escura recolorida por [night]; sem tema, ela mesma. Só na thread de desenho. */
    @JvmStatic
    fun nightTexture(source: ResourceLocation) = recolored("night", source) { argb, _, _ -> night(argb) }

    /** Textura de baú recolorida por [container]; sem tema, ela mesma. Só na thread de desenho. */
    @JvmStatic
    fun containerTexture(source: ResourceLocation) = recolored("container", source) { argb, _, _ -> container(argb) }

    @JvmStatic
    fun deathTexture(source: ResourceLocation) = recolored("death", source, ::death)

    private val recoloredAt = HashMap<ResourceLocation, Int>()

    private inline fun recolored(kind: String, source: ResourceLocation, map: (Int, Int, Int) -> Int): ResourceLocation {
        if (background == null) return source
        val target = ResourceLocation("saoui", "themed/$kind/${source.namespace}/${source.path}")
        val done = recoloredAt[target]
        if (done == version) return target
        if (done == FAILED - version) return source
        val mc = Minecraft.getInstance()
        try {
            val image = mc.resourceManager.open(source).use(NativeImage::read)
            for (y in 0 until image.height) for (x in 0 until image.width) {
                // NativeImage guarda ABGR
                val out = map(swap(image.getPixelRGBA(x, y)), x, y)
                image.setPixelRGBA(x, y, swap(out))
            }
            mc.textureManager.register(target, DynamicTexture(image)) // fecha a do tema anterior
            recoloredAt[target] = version
        } catch (e: Exception) {
            Constants.LOG.warn("Não recolori {} para o tema", source, e)
            recoloredAt[target] = FAILED - version
            return source
        }
        return target
    }

    private fun swap(c: Int) = (c and 0xFF00FF00.toInt()) or (c shr 16 and 0xFF) or (c and 0xFF shl 16)

    private fun chroma(rgb: Int): Float {
        val r = rgb shr 16 and 0xFF
        val g = rgb shr 8 and 0xFF
        val b = rgb and 0xFF
        return (max(r, max(g, b)) - min(r, min(g, b))) / 255f
    }

    /** A cor pastel na saturação máxima. */
    private fun full(r: Int, g: Int, b: Int, lo: Int, hi: Int): Int {
        fun ch(v: Int) = (v - lo) * 255 / (hi - lo)
        return (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** Fundo do painel com o filete em cima. [alpha] é a animação de entrada, [opacity] a opacidade do corpo. */
    @JvmStatic
    fun panel(g: GuiGraphics, x: Int, y: Int, w: Int, h: Int, alpha: Float, opacity: Float) {
        body(g, x, y, w, h, alpha * opacity)
        val a = alpha.coerceIn(0f, 1f)
        if (background != null) {
            val line = ((a * 0.55f * 255).roundToInt() shl 24) or accent
            g.fill(x, y + 2, x + 1, y + h - 1, line)
            g.fill(x + w - 1, y + 2, x + w, y + h - 1, line)
            g.fill(x, y + h - 1, x + w, y + h, line)
        }
        g.fill(x, y, x + w, y + 2, ((a * 255).roundToInt() shl 24) or accent)
    }

    /** Só o corpo do painel, sem filete (botões). */
    @JvmStatic
    fun body(g: GuiGraphics, x: Int, y: Int, w: Int, h: Int, alpha: Float) {
        val bg = background
        if (bg != null) {
            val a = (alpha.coerceIn(0f, 1f) * backgroundAlpha * 255).roundToInt() shl 24
            g.fillGradient(x, y, x + w, y + h, a or bg, a or mix(bg, 0, 0.12f))
            return
        }
        g.setColor(1f, 1f, 1f, alpha)
        g.blit(ThemeTextures.SAO_GUI, x, y, w, h, 0f, 46f, 199, 69, 256, 256)
        g.setColor(1f, 1f, 1f, 1f)
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int) = ((a shr s and 0xFF) + ((b shr s and 0xFF) - (a shr s and 0xFF)) * t).roundToInt().coerceIn(0, 255) shl s
        return ch(16) or ch(8) or ch(0)
    }

    private fun luminance(rgb: Int) =
        (0.299f * (rgb shr 16 and 0xFF) + 0.587f * (rgb shr 8 and 0xFF) + 0.114f * (rgb and 0xFF)) / 255f
}
