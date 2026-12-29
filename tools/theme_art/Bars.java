import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.util.Random;
import javax.imageio.*;

/**
 * Molduras das barras de mana e estamina de cada tema (bars.png).
 * Como o gui.png: 1024 px para 256 unidades, 4 px por unidade.
 *
 *   0,  0, 116, 8  moldura da mana       (o preenchimento entra em +2, +2 com 112 x 4)
 *   0, 12, 116, 6  moldura da estamina   (o preenchimento entra em +2, +2 com 112 x 2)
 *   0, 24, 112, 4  preenchimento da mana      (branco, o fragmento pinta a cor)
 *   0, 32, 112, 2  preenchimento da estamina  (branco, o fragmento pinta a cor)
 *
 * Uso: java Bars.java <alo|underworld|medieval|sombrio> <saida.png>
 */
public class Bars {
    static final int K = 4, W = 116 * K;

    public static void main(String[] a) throws Exception {
        BufferedImage img = new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_ARGB);
        frame(img, a[0], 0, 8 * K);
        frame(img, a[0], 12 * K, 6 * K);
        fill(img, a[0], 24 * K, 4 * K);
        fill(img, a[0], 32 * K, 2 * K);
        ImageIO.write(img, "png", new File(a[1]));
    }

    static void frame(BufferedImage img, String theme, int y, int h) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        int ix = 2 * K, iy = y + 2 * K, iw = 112 * K, ih = h - 4 * K; // onde entra o preenchimento
        switch (theme) {
            case "alo" -> {
                Shape s = new RoundRectangle2D.Double(2, y + 2, W - 4, h - 4, h - 6, h - 6);
                g.setColor(new Color(0xF0244A38, true));
                g.fill(s);
                g.setPaint(new GradientPaint(0, 0, new Color(0x9EF0C4), W, 0, new Color(0xB98CF0)));
                g.setStroke(new BasicStroke(3f));
                g.draw(s);
                g.setColor(new Color(0x142A22));
                g.fillRect(ix, iy, iw, ih);
            }
            case "underworld" -> {
                Path2D p = new Path2D.Double();
                p.moveTo(2, y + 2);
                p.lineTo(W - 8, y + 2);
                p.lineTo(W - 2, y + h / 2.0);
                p.lineTo(W - 8, y + h - 2);
                p.lineTo(2, y + h - 2);
                p.closePath();
                g.setColor(new Color(0xF0302612, true));
                g.fill(p);
                g.setColor(new Color(0xD4AF37));
                g.setStroke(new BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
                g.draw(p);
                g.setColor(new Color(0x1B130A));
                g.fillRect(ix, iy, iw, ih);
            }
            case "medieval" -> {
                Random r = new Random(7 + h);
                int[] wood = {0x4A2F18, 0x5C3B1E, 0x6B4726, 0x553619};
                int top = 0, bottom = 0;
                for (int x = 0; x < W; x += 2) {
                    if (x % 12 == 0) { top = r.nextInt(2) * 2; bottom = r.nextInt(2) * 2; } // borda lascada
                    for (int yy = top; yy < h - bottom; yy += 2) {
                        boolean edge = yy == top || yy == h - bottom - 2 || x == 0 || x == W - 2;
                        int c = edge ? 0x20130A : wood[(yy / 2 + (x + yy * 7) / 34) % 4];
                        dot(img, x, y + yy, c);
                    }
                }
                g.setColor(new Color(0x170D07));
                g.fillRect(ix, iy, iw, ih);
                // cintas de ferro nas pontas
                for (int x : new int[]{0, W - 8}) {
                    for (int yy = 0; yy < h; yy += 2) for (int xx = 0; xx < 8; xx += 2)
                        dot(img, x + xx, y + yy, yy == 0 || yy == h - 2 || xx == 0 || xx == 6 ? 0x2C2A2A : 0x6E6A68);
                    dot(img, x + 2, y + 4, 0xA8A29C);
                    dot(img, x + 2, y + h - 6, 0xA8A29C);
                }
            }
            case "sombrio" -> {
                g.setColor(new Color(0x0C0A12));
                g.fillRect(0, y, W, h);
                int gold = 0xD8963A, bright = 0xFFD27A, dark = 0x6E3F1C;
                for (int x = 2; x < W - 2; x += 2) {
                    dot(img, x, y + 2, gold);
                    dot(img, x, y + h - 4, gold);
                    dot(img, x, y + 4, dark);
                    dot(img, x, y + h - 6, dark);
                }
                for (int yy = 2; yy < h - 2; yy += 2) {
                    dot(img, 2, y + yy, gold);
                    dot(img, W - 4, y + yy, gold);
                }
                // brilho a cada trecho, como os enfeites da moldura da vida
                for (int c = W / 8; c < W; c += W / 4) for (int d = -6; d <= 6; d += 2) {
                    int cc = c / 2 * 2 + d;
                    dot(img, cc, y + 2, bright);
                    dot(img, cc, y + h - 4, bright);
                    if (Math.abs(d) <= 2) {
                        dot(img, cc, y, gold);
                        dot(img, cc, y + h - 2, gold);
                    }
                }
                for (int x : new int[]{0, W - 8}) for (int yy : new int[]{0, h - 8}) // cantos
                    for (int i = 0; i < 8; i += 2) {
                        dot(img, x + i, y + yy + i, bright);
                        dot(img, x + 6 - i, y + yy + i, bright);
                    }
                g.setColor(new Color(0x100E16));
                g.fillRect(ix, iy, iw, ih);
            }
            default -> throw new IllegalArgumentException(theme);
        }
        g.dispose();
    }

    /** Branco com brilho em cima e sombra embaixo; nos temas de pixel, com um pouco de grão. */
    static void fill(BufferedImage img, String theme, int y, int h) {
        boolean pixel = theme.equals("medieval") || theme.equals("sombrio");
        Random r = new Random(3 + h);
        for (int yy = 0; yy < h; yy += 2) {
            float t = yy / (float) (h - 2);
            int base = t < 0.3f ? 255 : t < 0.7f ? 226 : 176;
            for (int x = 0; x < 112 * K; x += 2) {
                int v = pixel ? Math.max(0, base - r.nextInt(3) * 9) : base;
                dot(img, x, y + yy, v << 16 | v << 8 | v);
            }
        }
    }

    static void dot(BufferedImage img, int x, int y, int rgb) {
        for (int j = 0; j < 2; j++) for (int i = 0; i < 2; i++) img.setRGB(x + i, y + j, 0xFF000000 | rgb);
    }
}
