import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import javax.imageio.*;
import java.io.*;

/**
 * Builds a theme's textures from the SAO ones.
 * The atlas keeps the SAO layout (the HUD fragments and the menu read fixed regions), but the
 * shapes the player sees most are redrawn per theme and everything else is recoloured.
 *
 * Usage: Paint <alo|underworld|medieval|sombrio> <saoGui> <saoEntities> <saoSlot> <outGui> <outEntities> <outSlot>
 */
public class Paint {
    static final int K = 4; // gui.png is 1024px for 256 atlas units

    public static void main(String[] a) throws Exception {
        String theme = a[0];
        BufferedImage gui = copy(ImageIO.read(new File(a[1])));
        BufferedImage ent = copy(ImageIO.read(new File(a[2])));
        BufferedImage slot = copy(ImageIO.read(new File(a[3])));

        Palette p = switch (theme) {
            case "alo" -> Palette.ALO;
            case "medieval" -> Palette.MEDIEVAL;
            case "sombrio" -> Palette.SOMBRIO;
            default -> Palette.UNDERWORLD;
        };
        tint(gui, p);
        tint(ent, p);
        tint(slot, p);

        Graphics2D g = gui.createGraphics();
        hints(g);
        switch (theme) {
            case "alo" -> alo(g);
            case "medieval" -> medieval(g, gui);
            case "sombrio" -> sombrio(g, gui, slot);
            default -> underworld(g);
        }
        g.dispose();

        Graphics2D ge = ent.createGraphics();
        hints(ge);
        double ks = ent.getWidth() / 256.0;
        switch (theme) {
            case "alo" -> aloEntity(ge, ks);
            case "medieval" -> medievalEntity(ge, ks, ent);
            case "sombrio" -> sombrioEntity(ge, ks, ent);
            default -> underworldEntity(ge, ks);
        }
        ge.dispose();

        ImageIO.write(gui, "png", new File(a[4]));
        ImageIO.write(ent, "png", new File(a[5]));
        ImageIO.write(slot, "png", new File(a[6]));
    }

    // ---------- palettes and recolouring ----------

    record Palette(Color dark, Color light, Color accent) {
        static final Palette ALO = new Palette(new Color(0x16302A), new Color(0xE4F8EC), new Color(0x9C6CE6));
        static final Palette MEDIEVAL = new Palette(new Color(0x24170D), new Color(0xEBDDB8), new Color(0x8B1E1E));
        static final Palette UNDERWORLD = new Palette(new Color(0x2E2312), new Color(0xFAF4E2), new Color(0xD4AF37));
        static final Palette SOMBRIO = new Palette(new Color(0x14101A), new Color(0xE8D8BC), new Color(0xC81D38));
    }

    /** Maps the grey SAO art onto the theme's dark→light ramp, keeping alpha (coloured icons keep their hue but shift a little). */
    static void tint(BufferedImage img, Palette p) {
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int c = img.getRGB(x, y);
                int al = c >>> 24, r = c >> 16 & 255, gr = c >> 8 & 255, b = c & 255;
                if (al == 0) continue;
                int max = Math.max(r, Math.max(gr, b)), min = Math.min(r, Math.min(gr, b));
                if (max - min > 40) continue; // saturated pixels are icons: leave them alone
                double l = (0.299 * r + 0.587 * gr + 0.114 * b) / 255.0;
                int nr = lerp(p.dark.getRed(), p.light.getRed(), l);
                int ng = lerp(p.dark.getGreen(), p.light.getGreen(), l);
                int nb = lerp(p.dark.getBlue(), p.light.getBlue(), l);
                img.setRGB(x, y, al << 24 | nr << 16 | ng << 8 | nb);
            }
    }

    static int lerp(int a, int b, double t) { return (int) Math.round(a + (b - a) * t); }

    static BufferedImage copy(BufferedImage s) {
        BufferedImage o = new BufferedImage(s.getWidth(), s.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = o.createGraphics();
        g.drawImage(s, 0, 0, null);
        g.dispose();
        return o;
    }

    static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    /** Clears a region given in atlas units. */
    static void clear(Graphics2D g, double x, double y, double w, double h) {
        Composite c = g.getComposite();
        g.setComposite(AlphaComposite.Clear);
        g.fill(new Rectangle2D.Double(x * K, y * K, w * K, h * K));
        g.setComposite(c);
    }

    static Shape u(Shape s) { return AffineTransform.getScaleInstance(K, K).createTransformedShape(s); }

    static Path2D poly(double... xy) {
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        p.closePath();
        return p;
    }

    static Color c(int argb) { return new Color(argb, true); }

    // ---------- ALfheim Online: soft, rounded, fairy wings ----------

    static void alo(Graphics2D g) {
        // Name plate: emblem cap (0..16), stretch (16..21), frame with the bar slot (21..255), 15 tall.
        clear(g, 0, 0, 256, 15);
        // cap: two wings
        g.setColor(c(0xD0163A30));
        g.fill(u(new RoundRectangle2D.Double(0.5, 0.5, 15.5, 14, 6, 6)));
        wing(g, 8, 7.5, -1, c(0xFFB894F2));
        wing(g, 8, 7.5, 1, c(0xFF9DEBC0));
        // stretch: plain translucent band under the name
        g.setColor(c(0xD0163A30));
        g.fill(u(new Rectangle2D.Double(16, 0.5, 5, 14)));
        g.setColor(c(0xFF9DEBC0));
        g.fill(u(new Rectangle2D.Double(16, 13.5, 5, 0.6)));
        // frame: capsule that ends in a leaf tip
        Path2D frame = new Path2D.Double();
        frame.moveTo(21, 0.5);
        frame.lineTo(238, 0.5);
        frame.curveTo(248, 0.5, 254, 7.5, 255.5, 7.5);
        frame.curveTo(254, 7.5, 248, 14.5, 238, 14.5);
        frame.lineTo(21, 14.5);
        frame.closePath();
        g.setColor(c(0xC0163A30));
        g.fill(u(frame));
        g.setStroke(new BasicStroke(0.7f * K));
        g.setPaint(new GradientPaint(21 * K, 0, c(0xFF9DEBC0), 255 * K, 0, c(0xFFB894F2)));
        g.draw(u(frame));
        // bar slot (fill is drawn at +2,+3 in the frame, 215 x 9)
        g.setColor(c(0xA0081A14));
        g.fill(u(new RoundRectangle2D.Double(22.5, 2.5, 216, 10, 9, 9)));

        // Health fill: white capsule, tinted by the HUD (health colour, ghost, air, hunger reads rows 193..195)
        clear(g, 0, 188, 216, 9);
        g.setColor(Color.WHITE);
        g.fill(u(new RoundRectangle2D.Double(0, 188, 215, 9, 9, 9)));
        // soft highlight
        g.setColor(c(0x60FFFFFF));
        g.fill(u(new RoundRectangle2D.Double(3, 188.8, 209, 2.2, 2, 2)));

        // Party member bar (117..216 x 197..200)
        clear(g, 117, 197, 100, 3);
        g.setColor(Color.WHITE);
        g.fill(u(new RoundRectangle2D.Double(117, 197, 99, 3, 3, 3)));

        // Menu button (srcX 1, srcY 26, drawn ~20 units): rounded leaf / squircle
        clear(g, 0, 25, 21, 21);
        g.setColor(Color.WHITE);
        Path2D leaf = new Path2D.Double();
        leaf.moveTo(10.5, 26.2);
        leaf.curveTo(17, 26.2, 20.8, 30, 20.8, 36);
        leaf.curveTo(20.8, 42, 17, 45.8, 10.5, 45.8);
        leaf.curveTo(4, 45.8, 1.2, 42, 1.2, 36);
        leaf.curveTo(1.2, 30, 4, 26.2, 10.5, 26.2);
        g.fill(u(new RoundRectangle2D.Double(1.2, 26.2, 19.6, 19.6, 11, 11)));
        g.setColor(c(0x50000000));
        g.setStroke(new BasicStroke(0.5f * K));
        g.draw(u(new RoundRectangle2D.Double(2.2, 27.2, 17.6, 17.6, 9, 9)));
    }

    static void wing(Graphics2D g, double cx, double cy, int side, Color col) {
        g.setColor(col);
        AffineTransform t = new AffineTransform();
        t.translate(cx * K, cy * K);
        t.scale(side, 1);
        t.rotate(Math.toRadians(-30));
        g.fill(t.createTransformedShape(new Ellipse2D.Double(0.2 * K, -1.6 * K, 6.5 * K, 3.2 * K)));
        AffineTransform t2 = new AffineTransform();
        t2.translate(cx * K, cy * K);
        t2.scale(side, 1);
        t2.rotate(Math.toRadians(25));
        g.fill(t2.createTransformedShape(new Ellipse2D.Double(0.2 * K, -1.1 * K, 4.6 * K, 2.2 * K)));
    }

    static void aloEntity(Graphics2D g, double k) {
        // Mob bar frame/fill live in the top 60 units of entities.png: soften both into capsules.
        double s = k;
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.Clear);
        g.fill(new Rectangle2D.Double(0, 0, 256 * s, 62 * s));
        g.setComposite(old);
        // fill (srcY 0, 30 tall)
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Double(1 * s, 2 * s, 254 * s, 26 * s, 26 * s, 26 * s));
        g.setColor(c(0x50FFFFFF));
        g.fill(new RoundRectangle2D.Double(8 * s, 5 * s, 240 * s, 7 * s, 7 * s, 7 * s));
        // frame (srcY 30, 30 tall)
        g.setStroke(new BasicStroke((float) (2.5 * s)));
        g.setPaint(new GradientPaint(0, 0, c(0xFF9DEBC0), (float) (256 * s), 0, c(0xFFB894F2)));
        g.draw(new RoundRectangle2D.Double(2 * s, 33 * s, 252 * s, 24 * s, 24 * s, 24 * s));
    }

    // ---------- Underworld (Alicization): ivory and gold, sharp chamfers ----------

    static final Color GOLD = new Color(0xD4AF37), GOLD_DARK = new Color(0x8A6A1C), IVORY = new Color(0xF6EFDA);

    static void underworld(Graphics2D g) {
        clear(g, 0, 0, 256, 15);
        // cap: gold diamond with a sword through it
        g.setColor(c(0xE82A2010));
        g.fill(u(poly(0.5, 0.5, 16, 0.5, 16, 14.5, 0.5, 14.5)));
        g.setColor(GOLD);
        g.fill(u(poly(8, 1.8, 13.7, 7.5, 8, 13.2, 2.3, 7.5)));
        g.setColor(c(0xFF2A2010));
        g.fill(u(poly(8, 3.6, 11.9, 7.5, 8, 11.4, 4.1, 7.5)));
        g.setColor(IVORY);
        g.fill(u(poly(7.6, 2.6, 8.4, 2.6, 8.4, 10.4, 8, 12.4, 7.6, 10.4))); // blade
        g.fill(u(new Rectangle2D.Double(6, 9.6, 4, 0.8))); // guard
        // stretch
        g.setColor(c(0xE82A2010));
        g.fill(u(new Rectangle2D.Double(16, 0.5, 5, 14)));
        g.setColor(GOLD);
        g.fill(u(new Rectangle2D.Double(16, 0.5, 5, 0.7)));
        g.fill(u(new Rectangle2D.Double(16, 13.8, 5, 0.7)));
        // frame: long plate with chamfered ends and a double gold line
        Path2D frame = poly(21, 0.5, 250, 0.5, 255.5, 7.5, 250, 14.5, 21, 14.5);
        g.setColor(c(0xD82A2010));
        g.fill(u(frame));
        g.setStroke(new BasicStroke(0.8f * K, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.setColor(GOLD);
        g.draw(u(frame));
        g.setStroke(new BasicStroke(0.35f * K));
        g.setColor(GOLD_DARK);
        g.draw(u(poly(22, 1.8, 249.4, 1.8, 253.9, 7.5, 249.4, 13.2, 22, 13.2)));
        // bar slot
        g.setColor(c(0xC0100A04));
        g.fill(u(poly(22.6, 2.6, 239, 2.6, 241.4, 7.5, 239, 12.4, 22.6, 12.4)));
        // tiny gold studs
        g.setColor(GOLD);
        for (double x : new double[]{244, 247.5}) g.fill(u(poly(x, 6.4, x + 1.1, 7.5, x, 8.6, x - 1.1, 7.5)));

        // Health fill: flat bar with an angled tip
        clear(g, 0, 188, 216, 9);
        g.setColor(Color.WHITE);
        g.fill(u(poly(0, 188, 211, 188, 215, 192.5, 211, 197, 0, 197)));
        g.setColor(c(0x70FFFFFF));
        g.fill(u(new Rectangle2D.Double(0, 188, 210, 1.3)));
        g.setColor(c(0x30000000));
        g.fill(u(new Rectangle2D.Double(0, 195.8, 210, 1.2)));

        // Party bar
        clear(g, 117, 197, 100, 3);
        g.setColor(Color.WHITE);
        g.fill(u(poly(117, 197, 214, 197, 216, 198.5, 214, 200, 117, 200)));

        // Menu button: octagon with an inner gold-ish line (tinted white -> style colour)
        clear(g, 0, 25, 21, 21);
        double x0 = 1.2, y0 = 26.2, sz = 19.6, ch = 5.4;
        Path2D oct = poly(x0 + ch, y0, x0 + sz - ch, y0, x0 + sz, y0 + ch, x0 + sz, y0 + sz - ch,
                x0 + sz - ch, y0 + sz, x0 + ch, y0 + sz, x0, y0 + sz - ch, x0, y0 + ch);
        g.setColor(Color.WHITE);
        g.fill(u(oct));
        double i = 1.6, ci = 4.6;
        Path2D in = poly(x0 + i + ci, y0 + i, x0 + sz - i - ci, y0 + i, x0 + sz - i, y0 + i + ci, x0 + sz - i, y0 + sz - i - ci,
                x0 + sz - i - ci, y0 + sz - i, x0 + i + ci, y0 + sz - i, x0 + i, y0 + sz - i - ci, x0 + i, y0 + i + ci);
        g.setColor(c(0x55000000));
        g.setStroke(new BasicStroke(0.45f * K));
        g.draw(u(in));
    }

    static void underworldEntity(Graphics2D g, double s) {
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.Clear);
        g.fill(new Rectangle2D.Double(0, 0, 256 * s, 62 * s));
        g.setComposite(old);
        // fill: flat with an angled right tip
        g.setColor(Color.WHITE);
        g.fill(scale(poly(1, 2, 240, 2, 254, 15, 240, 28, 1, 28), s));
        g.setColor(c(0x60FFFFFF));
        g.fill(new Rectangle2D.Double(1 * s, 2 * s, 238 * s, 4 * s));
        // frame: double gold line
        g.setStroke(new BasicStroke((float) (2.4 * s), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.setColor(GOLD);
        g.draw(scale(poly(2, 32, 240, 32, 254, 45, 240, 58, 2, 58), s));
        g.setStroke(new BasicStroke((float) (1.0 * s)));
        g.setColor(GOLD_DARK);
        g.draw(scale(poly(5, 35, 238.5, 35, 250, 45, 238.5, 55, 5, 55), s));
    }

    // ---------- Medieval (rustic): rough-hewn wood with knots, rusty iron, worn parchment ----------

    static final Color WOOD = new Color(0x4A2F18), WOOD_DARK = new Color(0x1E1209), IRON = new Color(0x6E6A66),
            IRON_DARK = new Color(0x2E2B28), RUST = new Color(0x8A4A22), PARCH = new Color(0xD9C291), BLOOD = new Color(0x6E1414);

    /** Smooth value noise in [0,1]. */
    static double noise(double x, double y, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double fx = x - xi, fy = y - yi;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    static double hash(int x, int y, int seed) {
        long h = x * 374761393L + y * 668265263L + seed * 982451653L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        return ((h ^ (h >>> 16)) & 0xFFFFFF) / (double) 0xFFFFFF;
    }

    static double fbm(double x, double y, int seed) {
        return 0.55 * noise(x, y, seed) + 0.3 * noise(x * 2.1, y * 2.1, seed + 1) + 0.15 * noise(x * 4.3, y * 4.3, seed + 2);
    }

    static int mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return lerp(a.getRed(), b.getRed(), t) << 16 | lerp(a.getGreen(), b.getGreen(), t) << 8 | lerp(a.getBlue(), b.getBlue(), t);
    }

    interface Shader { int rgb(double ux, double uy); }

    /** Paints every pixel inside {@code shape} (atlas units) with a per-pixel shader, opaque. */
    static void shade(BufferedImage img, Shape shape, Shader sh) {
        Shape px = u(shape);
        Rectangle r = px.getBounds().intersection(new Rectangle(0, 0, img.getWidth(), img.getHeight()));
        for (int y = r.y; y < r.y + r.height; y++)
            for (int x = r.x; x < r.x + r.width; x++)
                if (px.contains(x + 0.5, y + 0.5)) img.setRGB(x, y, 0xFF000000 | sh.rgb((x + 0.5) / K, (y + 0.5) / K));
    }

    /** Planks running along x: grain streaks, darker seams every {@code plank} units of height, knots. */
    static Shader wood(int seed, double plank, double[][] knots) {
        return (x, y) -> {
            double kx = 0, ky = 0;
            for (double[] k : knots) { // grain bends around knots
                double dx = x - k[0], dy = y - k[1], d2 = dx * dx + dy * dy * 4;
                double f = Math.exp(-d2 / (k[2] * k[2]));
                ky += f * Math.signum(dy) * k[2] * 0.8;
            }
            double grain = Math.sin((y + ky) * 3.1 + fbm(x * 0.08, y * 0.6, seed) * 6.0);
            double t = 0.45 + 0.18 * grain + 0.25 * (fbm(x * 0.25, y * 0.9, seed + 7) - 0.5);
            for (double[] k : knots) {
                double dx = x - k[0], dy = (y - k[1]) * 1.7, d = Math.sqrt(dx * dx + dy * dy);
                if (d < k[2]) t -= 0.35 * (1 - d / k[2]) + 0.12 * Math.sin(d * 4);
            }
            double seam = (y % plank + plank) % plank;
            if (seam < 0.45) t -= 0.35;
            // scratches
            if (noise(x * 0.9, y * 9, seed + 3) > 0.93) t -= 0.18;
            return mix(WOOD_DARK, new Color(0x8A6038), t);
        };
    }

    /** Worn, slightly rusty iron. */
    static Shader iron(int seed) {
        return (x, y) -> {
            double n = fbm(x * 0.7, y * 0.7, seed);
            int base = mix(IRON_DARK, IRON, 0.35 + 0.6 * n);
            double rust = fbm(x * 0.35, y * 0.35, seed + 11);
            return rust > 0.62 ? mix(new Color(base), RUST, (rust - 0.62) * 3) : base;
        };
    }

    /** A rough outline: the polygon with each edge broken into jittered segments. */
    static Path2D rough(int seed, double amp, double... xy) {
        java.util.Random rnd = new java.util.Random(seed);
        Path2D p = new Path2D.Double();
        int n = xy.length / 2;
        for (int i = 0; i < n; i++) {
            double x0 = xy[2 * i], y0 = xy[2 * i + 1], x1 = xy[(2 * i + 2) % xy.length], y1 = xy[(2 * i + 3) % xy.length];
            int steps = Math.max(1, (int) (Math.hypot(x1 - x0, y1 - y0) / 2.5));
            for (int s = 0; s < steps; s++) {
                double t = s / (double) steps;
                double x = x0 + (x1 - x0) * t + (s == 0 ? 0 : (rnd.nextDouble() - 0.5) * amp);
                double y = y0 + (y1 - y0) * t + (s == 0 ? 0 : (rnd.nextDouble() - 0.5) * amp);
                if (i == 0 && s == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
        }
        p.closePath();
        return p;
    }

    static void nail(BufferedImage img, Graphics2D g, double x, double y, double r, int seed) {
        g.setColor(c(0x90000000));
        g.fill(u(new Ellipse2D.Double(x - r + 0.25, y - r + 0.3, 2 * r, 2 * r)));
        shade(img, new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r), iron(seed));
        g.setColor(c(0x50FFFFFF));
        g.fill(u(new Ellipse2D.Double(x - r * 0.55, y - r * 0.65, r * 0.6, r * 0.5)));
    }

    static void medieval(Graphics2D g, BufferedImage img) {
        clear(g, 0, 0, 256, 15);

        // cap: battered wooden round shield with an iron boss
        Ellipse2D disk = new Ellipse2D.Double(1.3, 0.6, 13.6, 13.8);
        shade(img, disk, (x, y) -> {
            double ang = Math.atan2(y - 7.5, x - 8.1);
            int plankRgb = wood(5, 3.4, new double[0][]).rgb(x, y);
            double rim = Math.hypot(x - 8.1, y - 7.5);
            if (rim > 6.0) return iron(9).rgb(x, y);
            return (Math.abs(Math.sin(ang * 2)) < 0.08) ? mix(new Color(plankRgb), BLOOD, 0.8) : plankRgb;
        });
        g.setStroke(new BasicStroke(0.5f * K));
        g.setColor(c(0xC0000000));
        g.draw(u(disk));
        nail(img, g, 8.1, 7.5, 1.7, 4);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + 0.3;
            nail(img, g, 8.1 + Math.cos(a) * 6.4, 7.5 + Math.sin(a) * 6.5, 0.55, 20 + i);
        }

        // stretch: plank under the name (tileable along x: no knots)
        shade(img, new Rectangle2D.Double(16, 0.5, 5, 14), wood(2, 4.7, new double[0][]));
        g.setColor(c(0xA0000000));
        g.fill(u(new Rectangle2D.Double(16, 0.5, 5, 0.6)));
        g.fill(u(new Rectangle2D.Double(16, 13.9, 5, 0.6)));

        // frame: rough-hewn board, ragged split end, iron straps nailed across
        Path2D board = rough(11, 0.55, 21, 0.4, 247, 0.6, 255.6, 2.5, 251.5, 5.5, 255.2, 8.6, 249.8, 11.4, 254.4, 14.6, 21, 14.6);
        shade(img, board, wood(1, 4.7, new double[][]{{60, 4.2, 2.6}, {131, 11.5, 2.1}, {196, 3.5, 2.4}, {236, 9.5, 1.8}}));
        g.setStroke(new BasicStroke(0.7f * K, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(c(0xD0140A04));
        g.draw(u(board));
        // dark worn slot where the bar sits
        Path2D slot = rough(12, 0.35, 22.4, 2.4, 239.6, 2.3, 239.8, 12.6, 22.4, 12.7);
        g.setColor(c(0xE8120A05));
        g.fill(u(slot));
        g.setStroke(new BasicStroke(0.45f * K));
        g.setColor(c(0x804A3020));
        g.draw(u(slot));
        // iron straps at the end
        for (double x : new double[]{241.2, 246.2}) {
            Path2D strap = rough((int) x, 0.25, x, 0.6, x + 3, 0.7, x + 3.1, 14.4, x - 0.1, 14.5);
            shade(img, strap, iron((int) x));
            g.setColor(c(0xB0000000));
            g.setStroke(new BasicStroke(0.35f * K));
            g.draw(u(strap));
            nail(img, g, x + 1.5, 3.0, 0.7, (int) x + 1);
            nail(img, g, x + 1.5, 12.0, 0.7, (int) x + 2);
        }
        // a crack in the board
        g.setColor(c(0xB0120A04));
        g.setStroke(new BasicStroke(0.35f * K, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(u(rough(31, 0.6, 252, 7.5, 247.5, 7.8, 244, 7.4)));

        // Health fill: white, chipped edges (tinted by the HUD); light streaks so it reads as painted wood
        clear(g, 0, 188, 216, 9);
        Path2D fill = rough(41, 0.5, 0, 188, 215, 188.2, 213.8, 192.5, 215, 196.8, 0, 197);
        g.setColor(Color.WHITE);
        g.fill(u(fill));
        Shape oldClip = g.getClip();
        g.clip(u(fill));
        for (double y = 188.6; y < 197; y += 1.3) {
            g.setColor(new Color(0, 0, 0, 22 + (int) (hash((int) (y * 10), 1, 5) * 30)));
            g.fill(u(new Rectangle2D.Double(0, y, 215, 0.35)));
        }
        g.setClip(oldClip);

        // Party bar
        clear(g, 117, 197, 100, 3);
        g.setColor(Color.WHITE);
        g.fill(u(rough(51, 0.3, 117, 197, 216, 197.1, 215.6, 200, 117, 199.9)));

        // Menu button: battered heater shield made of planks with an iron rim (grey shading survives the style tint)
        clear(g, 0, 25, 21, 21);
        Path2D sh = new Path2D.Double();
        sh.moveTo(1.6, 26.4); sh.lineTo(20.4, 26.4); sh.lineTo(20.4, 35);
        sh.curveTo(20.4, 41, 15.5, 44, 11, 45.8); sh.curveTo(6.5, 44, 1.6, 41, 1.6, 35); sh.closePath();
        Shader planks = (x, y) -> {
            double v = 0.86 + 0.1 * Math.sin(x * 2.6 + fbm(x * 0.5, y * 0.15, 61) * 5) + 0.06 * (fbm(x, y, 62) - 0.5);
            if (((x - 1.6) % 4.7) < 0.4) v -= 0.3;          // plank seams (vertical)
            int gv = (int) (Math.max(0, Math.min(1, v)) * 255);
            return gv << 16 | gv << 8 | gv;
        };
        shade(img, sh, planks);
        g.setStroke(new BasicStroke(1.0f * K));
        g.setColor(c(0xA0303030));
        g.draw(u(sh));
        for (double[] p : new double[][]{{3.2, 28}, {18.8, 28}, {3.4, 36}, {18.6, 36}, {11, 43.6}})
            nail(img, g, p[0], p[1], 0.6, (int) (p[0] * 7 + p[1]));
    }

    static void medievalEntity(Graphics2D g, double s, BufferedImage img) {
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.Clear);
        g.fill(new Rectangle2D.Double(0, 0, 256 * s, 62 * s));
        g.setComposite(old);
        // fill: chipped white bar with a ragged end
        g.setColor(Color.WHITE);
        g.fill(scale(rough(71, 1.2, 1, 3, 252, 3.5, 247, 15, 253, 26.5, 1, 27), s));
        // frame: rough wooden rails with iron corner plates
        g.setStroke(new BasicStroke((float) (3.6 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(WOOD);
        g.draw(scale(rough(72, 1.0, 2, 32, 253, 32.5, 246, 45, 253, 57.5, 2, 58), s));
        g.setColor(WOOD_DARK);
        g.setStroke(new BasicStroke((float) (1.0 * s)));
        g.draw(scale(rough(73, 0.8, 4.5, 34.5, 248, 35, 243, 45, 248, 55.5, 4.5, 55.5), s));
        g.setColor(IRON);
        for (double[] p : new double[][]{{1, 31}, {1, 51}, {236, 31}, {236, 51}}) {
            g.fill(new Rectangle2D.Double(p[0] * s, p[1] * s, 9 * s, 8 * s));
            g.setColor(IRON_DARK);
            g.fill(new Ellipse2D.Double((p[0] + 3.5) * s, (p[1] + 3) * s, 2 * s, 2 * s));
            g.setColor(IRON);
        }
    }

    // ---------- Sombrio (gothic crimson & antique gold pixel art) ----------

    static BufferedImage loadSombrioSheet() {
        try {
            File f = new File("tools/theme_art/sombrio_sheet.png");
            if (!f.exists()) f = new File("sombrio_sheet.png");
            return ImageIO.read(f);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Writes a single pixel-art dot of size scale x scale onto dst (ignoring transparent pixels unless force). */
    static void px(BufferedImage dst, int x, int y, int argb, int scale) {
        int a = argb >>> 24;
        if (a == 0) return;
        for (int dy = 0; dy < scale; dy++) {
            int py = y * scale + dy;
            if (py < 0 || py >= dst.getHeight()) continue;
            for (int dx = 0; dx < scale; dx++) {
                int pxx = x * scale + dx;
                if (pxx < 0 || pxx >= dst.getWidth()) continue;
                if (a == 255) {
                    dst.setRGB(pxx, py, argb);
                } else {
                    int bg = dst.getRGB(pxx, py);
                    int ba = bg >>> 24;
                    int outA = a + ba * (255 - a) / 255;
                    if (outA == 0) { dst.setRGB(pxx, py, 0); continue; }
                    int r = (((argb >> 16) & 255) * a + ((bg >> 16) & 255) * ba * (255 - a) / 255) / outA;
                    int gr = (((argb >> 8) & 255) * a + ((bg >> 8) & 255) * ba * (255 - a) / 255) / outA;
                    int b = ((argb & 255) * a + (bg & 255) * ba * (255 - a) / 255) / outA;
                    dst.setRGB(pxx, py, (outA << 24) | (r << 16) | (gr << 8) | b);
                }
            }
        }
    }

    static void pxRect(BufferedImage dst, int x, int y, int w, int h, int argb, int scale) {
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++)
                px(dst, x + i, y + j, argb, scale);
    }

    static void blit(BufferedImage src, int sx, int sy, int w, int h, BufferedImage dst, int dx, int dy, int scale) {
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) {
                int c = src.getRGB(sx + i, sy + j);
                if ((c >>> 24) > 0) px(dst, dx + i, dy + j, c, scale);
            }
    }

    static void blitFlipX(BufferedImage src, int sx, int sy, int w, int h, BufferedImage dst, int dx, int dy, int scale) {
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++) {
                int c = src.getRGB(sx + w - 1 - i, sy + j);
                if ((c >>> 24) > 0) px(dst, dx + i, dy + j, c, scale);
            }
    }

    static final int S_OUTLINE = 0xFF0A080D;
    static final int S_OBSIDIAN = 0xFF14111A;
    static final int S_TROUGH = 0xFF0E0C13;
    static final int S_SLATE_DARK = 0xFF23202D;
    static final int S_SLATE = 0xFF383446;
    static final int S_SLATE_HI = 0xFF524D62;
    static final int S_GOLD_DARK = 0xFF7B4E24;
    static final int S_GOLD = 0xFFC58C44;
    static final int S_GOLD_HI = 0xFFE8BC6A;
    static final int S_RUBY_DARK = 0xFF6B0B20;
    static final int S_RUBY = 0xFFC81A38;
    static final int S_RUBY_HI = 0xFFFF5A72;

    /** Draws tiny 3x3 carved golden runes along a horizontal obsidian border strip. */
    static void drawRunes(BufferedImage img, int x0, int x1, int y, int scale) {
        int[][] glyphs = {
            {0b010, 0b101, 0b010},
            {0b110, 0b010, 0b011},
            {0b101, 0b010, 0b101},
            {0b011, 0b100, 0b011},
            {0b100, 0b111, 0b001},
            {0b010, 0b111, 0b010},
            {0b111, 0b010, 0b100},
        };
        int gi = 0;
        for (int x = x0; x + 3 <= x1; x += 6) {
            int[] gl = glyphs[gi++ % glyphs.length];
            for (int r = 0; r < 3; r++)
                for (int col = 0; col < 3; col++)
                    if (((gl[r] >> (2 - col)) & 1) != 0)
                        px(img, x + col, y + r, (r == 0) ? S_GOLD_HI : S_GOLD, scale);
        }
    }

    static void sombrio(Graphics2D g, BufferedImage img, BufferedImage slotImg) {
        BufferedImage sheet = loadSombrioSheet();
        final int S = 2; // 2x2 real px per pixel-art dot on 1024x1024 gui.png (512x512 art grid)

        // 1. Top Nameplate & Health Bar (atlas y 0..15 -> art y 0..29, full width 512)
        clear(g, 0, 0, 256, 15);

        // Stretch band under player name (atlas x 16..21 -> art x 32..41): horizontally uniform gothic rail
        // Also pre-fill art x 26..483 so cap joins seamlessly into stretch band and health bar
        for (int x = 26; x < 484; x++) {
            px(img, x, 0, S_OUTLINE, S);
            px(img, x, 1, S_GOLD, S);
            px(img, x, 2, S_SLATE_DARK, S);
            px(img, x, 3, S_OBSIDIAN, S);
            px(img, x, 4, S_SLATE_DARK, S);
            px(img, x, 5, S_SLATE, S);
            for (int y = 6; y <= 23; y++) px(img, x, y, S_OBSIDIAN, S);
            px(img, x, 24, S_SLATE, S);
            px(img, x, 25, S_SLATE_DARK, S);
            px(img, x, 26, S_OBSIDIAN, S);
            px(img, x, 27, S_SLATE_DARK, S);
            px(img, x, 28, S_GOLD, S);
            px(img, x, 29, S_OUTLINE, S);
        }

        // Left emblem cap (atlas x 0..16 -> art x 0..31): glowing crimson 'R' rune stone medallion from top bar
        // Sheet coords x=23..49 (w=27), y=9..38 (h=30)
        blit(sheet, 23, 9, 27, 30, img, 1, 0, S);
        // Subtle dark left edge framing at x=0
        for (int y = 7; y <= 22; y++) px(img, 0, y, S_OUTLINE, S);

        // Health bar frame (atlas x 21..255 -> art x 42..509):
        // Left divider rail between player name and health trough (art x 42..45)
        for (int y = 5; y <= 24; y++) {
            px(img, 42, y, S_SLATE_DARK, S);
            px(img, 43, y, S_SLATE_HI, S);
            px(img, 44, y, S_GOLD_DARK, S);
            px(img, 45, y, S_OUTLINE, S);
        }

        // Recessed bar trough where the 215x9 health fill renders (atlas x 23..238, y 3..12 -> art x 46..475, y 6..23)
        pxRect(img, 46, 6, 430, 18, S_TROUGH, S);
        // Subtle 1-dot recessed shadow on top & bottom of trough
        pxRect(img, 46, 6, 430, 1, S_OUTLINE, S);
        pxRect(img, 46, 23, 430, 1, S_SLATE_DARK, S);

        // Authentic gold filigree scrolls along top (art y 0..5) & bottom (art y 24..29) outside the bar fill
        blit(sheet, 169, 12, 18, 6, img, 44, 0, S);
        blit(sheet, 169, 30, 18, 6, img, 44, 24, S);
        blit(sheet, 192, 11, 24, 6, img, 249, 0, S);
        blit(sheet, 192, 31, 24, 6, img, 249, 24, S);
        blit(sheet, 192, 11, 24, 6, img, 146, 0, S);
        blit(sheet, 192, 31, 24, 6, img, 146, 24, S);
        blit(sheet, 192, 11, 24, 6, img, 352, 0, S);
        blit(sheet, 192, 31, 24, 6, img, 352, 24, S);
        blit(sheet, 220, 12, 18, 6, img, 460, 0, S);
        blit(sheet, 220, 30, 18, 6, img, 460, 24, S);

        // Tiny carved golden runes on the dark obsidian strips between crests (art y 2..4 and 25..27)
        drawRunes(img, 68, 140, 2, S);
        drawRunes(img, 176, 243, 2, S);
        drawRunes(img, 279, 346, 2, S);
        drawRunes(img, 382, 454, 2, S);
        drawRunes(img, 68, 140, 25, S);
        drawRunes(img, 176, 243, 25, S);
        drawRunes(img, 279, 346, 25, S);
        drawRunes(img, 382, 454, 25, S);

        // Right pointed obsidian spearhead + glowing ruby jewel from top bar [00]
        // Solid stone divider wall right after the health trough (art x 476..482)
        for (int y = 5; y <= 24; y++) {
            px(img, 476, y, S_OUTLINE, S);
            px(img, 477, y, S_GOLD_DARK, S);
            px(img, 478, y, S_SLATE_HI, S);
            px(img, 479, y, S_SLATE, S);
            px(img, 480, y, S_SLATE_DARK, S);
        }
        // Blit clean gold filigree shoulders + pointed ruby spearhead (sheet x=128..151, y=9..38 -> 24x30)
        // Clear right of x=480 first so outside of pointed tip stays transparent
        clear(g, 240.5, 0, 15.5, 15);
        blit(sheet, 128, 9, 24, 30, img, 481, 0, S);
        // Clean up the 3-px leftover trough stub at art x=481..484, y=12..17 with clean beveled slate
        for (int y = 11; y <= 18; y++) {
            px(img, 481, y, S_SLATE_DARK, S);
            px(img, 482, y, S_SLATE, S);
            px(img, 483, y, S_SLATE, S);
            px(img, 484, y, S_SLATE_DARK, S);
            px(img, 485, y, S_SLATE_DARK, S);
        }

        // 2. Small HUD plates for HP / LV / XP / Mana / Col (atlas x 60..81, y 15..28 -> art x 120..162, y 30..55)
        clear(g, 60, 15, 36, 13);
        for (int x = 120; x < 162; x++) {
            px(img, x, 31, S_OUTLINE, S);
            px(img, x, 32, S_GOLD_DARK, S);
            px(img, x, 33, S_SLATE, S);
            for (int y = 34; y <= 51; y++) px(img, x, y, 0xE814111A, S);
            px(img, x, 52, S_SLATE_DARK, S);
            px(img, x, 53, S_GOLD_DARK, S);
            px(img, x, 54, S_OUTLINE, S);
        }
        // Left & right crisp vertical obsidian/gold end caps on the small plates
        for (int y = 32; y <= 53; y++) {
            px(img, 120, y, S_OUTLINE, S);
            px(img, 121, y, S_SLATE, S);
            px(img, 160, y, S_SLATE, S);
            px(img, 161, y, S_OUTLINE, S);
        }
        // Small ruby/gold corner pips
        px(img, 122, 33, S_GOLD_HI, S); px(img, 122, 52, S_GOLD_HI, S);
        px(img, 159, 33, S_GOLD_HI, S); px(img, 159, 52, S_GOLD_HI, S);

        // Party member left emblem (atlas x 81..96, y 15..28 -> art x 162..191, y 30..55)
        // 81..85 (art 162..171): connector; 86..96 (art 172..191): ruby-obsidian shield cap
        for (int x = 162; x < 192; x++) {
            px(img, x, 31, S_OUTLINE, S);
            px(img, x, 32, S_GOLD_DARK, S);
            px(img, x, 33, S_SLATE, S);
            for (int y = 34; y <= 51; y++) px(img, x, y, S_OBSIDIAN, S);
            px(img, x, 52, S_SLATE_DARK, S);
            px(img, x, 53, S_GOLD_DARK, S);
            px(img, x, 54, S_OUTLINE, S);
        }
        // Miniature ruby diamond emblem inside art x 174..189, y 35..50
        int rcx = 181, rcy = 43;
        for (int dy = -6; dy <= 6; dy++) {
            int hw = 6 - Math.abs(dy);
            for (int dx = -hw; dx <= hw; dx++) {
                int col = (Math.abs(dx) == hw) ? S_GOLD : (Math.abs(dx) + Math.abs(dy) <= 2 ? S_RUBY_HI : (dy < 0 ? S_RUBY : S_RUBY_DARK));
                px(img, rcx + dx, rcy + dy, col, S);
            }
        }

        // 3. Party Health Bar Frame (atlas x 40..140, y 28..41 -> art x 80..279, y 56..81, height = 26 art px!)
        // Matches the 26-art-px height of the 3-slice gold-filigree bar [01][02][03] 1:1!
        clear(g, 40, 28, 100, 13);
        blit(sheet, 165, 11, 23, 26, img, 80, 56, S);
        // Tile straight middle section from [01] x=184..187 across art x 103..256
        for (int x = 103; x < 257; x++) {
            for (int j = 0; j < 26; j++) {
                int c = sheet.getRGB(184 + ((x - 103) % 4), 11 + j);
                if ((c >>> 24) > 0) px(img, x, 56 + j, c, S);
            }
        }
        // Center gold crest from [02]
        blit(sheet, 192, 11, 24, 26, img, 168, 56, S);
        // Right cap from [03]
        blit(sheet, 220, 11, 23, 26, img, 257, 56, S);

        // 4. Health Fill (atlas x 0..215, y 188..197 -> art x 0..429, y 376..393)
        // White with glowing core line (like the glowing crimson bar in [00] once tinted by style.css)
        clear(g, 0, 188, 216, 9);
        for (int y = 0; y < 18; y++) {
            int tipInset = Math.max(0, Math.abs(y - 8) - 4); // crisp chamfered gothic tip
            int v;
            if (y == 0 || y == 17) v = 175;
            else if (y == 1 || y == 16) v = 205;
            else if (y >= 6 && y <= 11) v = 255; // bright glowing core + covers (50, 190) = art (100, 380)
            else v = 232;
            int col = 0xFF000000 | (v << 16) | (v << 8) | v;
            for (int x = 0; x < 430 - tipInset; x++) px(img, x, 376 + y, col, S);
        }
        // Guarantee pure white at atlas (50, 190) for stamina/mana/XP 1x1 sampler
        pxRect(img, 98, 378, 6, 6, 0xFFFFFFFF, S);

        // 5. Party Health Bar Fill (atlas x 117..216, y 197..200 -> art x 234..431, y 394..399)
        clear(g, 117, 197, 100, 3);
        for (int y = 0; y < 6; y++) {
            int tipInset = (y == 0 || y == 5) ? 2 : 0;
            int v = (y == 2 || y == 3) ? 255 : (y == 1 || y == 4 ? 225 : 190);
            int col = 0xFF000000 | (v << 16) | (v << 8) | v;
            for (int x = 0; x < 198 - tipInset; x++) px(img, 234 + x, 394 + y, col, S);
        }

        // 6. Menu Button & Hotbar Slot (atlas x 0..21, y 25..46)
        // Drawn inside art x 2..39, y 52..89 (atlas 1..20, 26..45) so both hotbar (0,25,20,20) and menu (1,26,20,20) show it cleanly!
        // Grayscale-white gothic octagonal medallion with 4 cardinal studs (modeled on [04]/[11] in the photo)
        clear(g, 0, 25, 21, 21);
        int bx = 2, by = 52, bsz = 38;
        int bcx = bx + bsz / 2, bcy = by + bsz / 2;
        for (int j = 0; j < bsz; j++) {
            for (int i = 0; i < bsz; i++) {
                int ax = Math.abs(i - (bsz - 1) / 2);
                int ay = Math.abs(j - (bsz - 1) / 2);
                int manh = ax + ay;
                int cheb = Math.max(ax, ay);
                // Octagonal silhouette with subtle cardinal protrusions
                boolean cardinal = (ax <= 3 && ay <= 18) || (ay <= 3 && ax <= 18);
                boolean insideOct = (cheb <= 17 && manh <= 26);
                if (!insideOct && !cardinal) continue;

                int col;
                boolean isOuter = (cheb == 17 || manh == 26) && !cardinal
                        || (cardinal && (ax == 18 || ay == 18 || (ax == 3 && ay == 18) || (ay == 3 && ax == 18)));
                if (isOuter) {
                    col = 0xFF686272; // crisp dark gothic pixel outline (survives color tinting)
                } else if (cardinal && cheb >= 15) {
                    col = 0xFFFFFFFF; // bright cardinal gothic studs (top, bottom, left, right)
                } else if (cheb >= 15 || manh >= 24) {
                    col = (i + j < bsz) ? 0xFFE6E2EE : 0xFFB0AAB8; // beveled outer stone rim
                } else if (cheb == 14 || manh == 23) {
                    col = 0xFF8A8496; // recessed dark inner groove
                } else if (cheb == 13 || manh == 22) {
                    col = 0xFFFFFFFF; // inner filigree highlight line
                } else {
                    // Subtle vertical gradient inside face so tinted ruby/obsidian buttons have depth
                    int v = 248 - j / 2;
                    col = 0xFF000000 | (v << 16) | (v << 8) | v;
                }
                px(img, bx + i, by + j, col, S);
            }
        }
        // Subtle corner diamond accents inside the octagonal rim
        int[][] corners = {{-10, -10}, {10, -10}, {-10, 10}, {10, 10}};
        for (int[] co : corners) {
            px(img, bcx + co[0], bcy + co[1], 0xFFFFFFFF, S);
        }

        // 7. slot.png (256x256, K=1): gothic chamfered stone button rows for menu & settings
        sombrioSlot(slotImg);
    }

    static void sombrioSlot(BufferedImage slot) {
        // Clear & redraw top 3 row bands: y=0..18 (menu rows, tinted by style.css), y=20..38 (gold accent), y=40..58 (widget buttons)
        Graphics2D gs = slot.createGraphics();
        gs.setComposite(AlphaComposite.Clear);
        gs.fillRect(0, 0, 86, 60);
        gs.dispose();

        // Band 0 (y=0..18) and Band 2 (y=40..58): high-value grayscale gothic chamfered stone plates
        for (int y0 : new int[]{0, 40}) {
            for (int y = 0; y < 18; y++) {
                for (int x = 0; x < 84; x++) {
                    boolean corner = (x == 0 || x == 83) && (y == 0 || y == 17);
                    if (corner) continue;
                    int col;
                    boolean outer = (x == 0 || x == 83 || y == 0 || y == 17)
                            || ((x == 1 || x == 82) && (y == 1 || y == 16));
                    if (outer) col = 0xFF70687C;
                    else if (y == 1 || x == 1) col = 0xFFFFFFFF;
                    else if (y == 16 || x == 82) col = 0xFFB8B0C2;
                    else if (y == 2 || y == 15) col = 0xFFD4CEDC;
                    else {
                        int v = 244 - y;
                        col = 0xFF000000 | (v << 16) | (v << 8) | v;
                    }
                    slot.setRGB(x, y0 + y, col);
                }
            }
            // Gothic corner notches (bright highlights at ends)
            for (int cx : new int[]{2, 81}) {
                slot.setRGB(cx, y0 + 2, 0xFFFFFFFF);
                slot.setRGB(cx, y0 + 15, 0xFFFFFFFF);
            }
        }

        // Band 1 (y=20..38): antique gold gothic plate (legacy highlighted slot)
        for (int y = 0; y < 18; y++) {
            for (int x = 0; x < 84; x++) {
                boolean corner = (x == 0 || x == 83) && (y == 0 || y == 17);
                if (corner) continue;
                int col;
                boolean outer = (x == 0 || x == 83 || y == 0 || y == 17)
                        || ((x == 1 || x == 82) && (y == 1 || y == 16));
                if (outer) col = S_OUTLINE;
                else if (y == 1 || x == 1) col = S_GOLD_HI;
                else if (y == 16 || x == 82) col = S_GOLD_DARK;
                else col = S_GOLD;
                slot.setRGB(x, 20 + y, col);
            }
        }
    }

    static void sombrioEntity(Graphics2D g, double s, BufferedImage ent) {
        BufferedImage sheet = loadSombrioSheet();
        int S = Math.max(1, (int) Math.round(s)); // 2 px per atlas unit on 512x512 entities.png (256x256 art grid)

        // Clear mob health fill (y 0..30) and frame (y 30..60)
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.Clear);
        g.fill(new Rectangle2D.Double(0, 0, 256 * s, 62 * s));
        g.setComposite(old);

        // 1. Mob health fill (art y 9..20, x 7..248): fits 100% inside the hollow gothic frame window!
        for (int y = 9; y <= 20; y++) {
            int inset = Math.max(0, Math.abs(y - 14) - 4);
            int v;
            if (y == 9 || y == 20) v = 185;
            else if (y == 10 || y == 19) v = 215;
            else if (y >= 13 && y <= 16) v = 255;
            else v = 236;
            int col = 0xFF000000 | (v << 16) | (v << 8) | v;
            for (int x = 7 + inset / 2; x <= 248 - inset / 2; x++) px(ent, x, y, col, S);
        }

        // 2. Mob health frame (art y 30..59, x 0..255): hollow ornate obsidian & gold filigree bar from [01][02][03]
        // Blit left cap [01], tiled middle, center crest [02], right cap [03] at y=32..57 (26 art px tall)
        blit(sheet, 165, 11, 23, 26, ent, 1, 32, S);
        for (int x = 24; x < 232; x++) {
            for (int j = 0; j < 26; j++) {
                int c = sheet.getRGB(184 + ((x - 24) % 4), 11 + j);
                if ((c >>> 24) > 0) px(ent, x, 32 + j, c, S);
            }
        }
        blit(sheet, 192, 11, 24, 26, ent, 116, 32, S);
        blit(sheet, 220, 11, 23, 26, ent, 232, 32, S);

        // Hollow out the interior bar window (art x 7..248, y 39..50) keeping the gold rails at y=38 & y=51 intact!
        g.setComposite(AlphaComposite.Clear);
        g.fill(new Rectangle2D.Double(7 * S, 39 * S, 242 * S, 12 * S));
        g.setComposite(old);

        // Add tiny ruby jewel pips at left & right ends of the frame (outside the window)
        px(ent, 4, 44, S_RUBY, S); px(ent, 4, 45, S_RUBY_HI, S); px(ent, 5, 44, S_RUBY_DARK, S);
        px(ent, 251, 44, S_RUBY, S); px(ent, 251, 45, S_RUBY_HI, S); px(ent, 250, 44, S_RUBY_DARK, S);

        // 3. Entity cursor crystal (art x 8..24, y 64..90): crisp pixel-art faceted white gothic diamond
        g.setComposite(AlphaComposite.Clear);
        g.fill(new Rectangle2D.Double(6 * S, 62 * S, 20 * S, 30 * S));
        g.setComposite(old);
        int cx = 16, cy = 77;
        for (int dy = -12; dy <= 12; dy++) {
            int hw = (int) Math.round(7.5 * (1.0 - Math.abs(dy) / 12.5));
            for (int dx = -hw; dx <= hw; dx++) {
                int col;
                if (Math.abs(dx) == hw) col = 0xFF90889C; // crisp faceted rim
                else if (dx <= 0 && dy <= 0) col = 0xFFFFFFFF; // bright top-left facet
                else if (dx > 0 && dy <= 0) col = 0xFFE2DCE8;  // top-right facet
                else if (dx <= 0) col = 0xFFD0C8D8;            // bottom-left facet
                else col = 0xFFB4ACBE;                         // bottom-right shadow facet
                px(ent, cx + dx, cy + dy, col, S);
            }
        }
        // Central bright diamond core
        px(ent, cx, cy - 2, 0xFFFFFFFF, S);
        px(ent, cx - 1, cy - 1, 0xFFFFFFFF, S);
        px(ent, cx, cy - 1, 0xFFFFFFFF, S);
    }

    static Shape scale(Shape sh, double s) { return AffineTransform.getScaleInstance(s, s).createTransformedShape(sh); }
}
