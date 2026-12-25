import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;

/** 生成 App 图标：赭石圆角底 + 金色细环 + 白色「药」字 */
public class IconGen {

    static final int BASE = 1024;

    public static void main(String[] args) throws Exception {
        String outDir = args.length > 0 ? args[0] : "res";
        Font font = loadFont();

        BufferedImage master = render(BASE, font, true);
        BufferedImage fg = render(BASE, font, false);

        int[][] sizes = {{48, 48}, {72, 72}, {96, 96}, {144, 144}, {192, 192}};
        String[] dirs = {"mipmap-mdpi", "mipmap-hdpi", "mipmap-xhdpi", "mipmap-xxhdpi", "mipmap-xxxhdpi"};

        for (int i = 0; i < sizes.length; i++) {
            File d = new File(outDir, dirs[i]);
            d.mkdirs();
            ImageIO.write(scale(master, sizes[i][0]), "png", new File(d, "ic_launcher.png"));
            ImageIO.write(scale(master, sizes[i][0]), "png", new File(d, "ic_launcher_round.png"));
        }

        // 自适应图标前景：432x432，内容缩到 60% 安全区
        File xxx = new File(outDir, "mipmap-xxxhdpi");
        xxx.mkdirs();
        ImageIO.write(scale(fg, 432), "png", new File(xxx, "ic_launcher_foreground.png"));

        System.out.println("icon done");
    }

    static Font loadFont() {
        String[] paths = {
                "C:/Windows/Fonts/simsun.ttc",
                "C:/Windows/Fonts/simhei.ttf",
                "C:/Windows/Fonts/msyh.ttc"
        };
        for (String p : paths) {
            try {
                File f = new File(p);
                if (f.exists()) return Font.createFont(Font.TRUETYPE_FONT, f);
            } catch (Exception ignored) {
            }
        }
        return new Font("Serif", Font.PLAIN, 10);
    }

    /** withBg=false 时只画字与环，背景透明（自适应图标前景） */
    static BufferedImage render(int size, Font font, boolean withBg) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        if (withBg) {
            // 圆角底：赭石渐变
            float r = size * 0.22f;
            RoundRectangle2D rect = new RoundRectangle2D.Float(0, 0, size, size, r, r);
            g.setPaint(new GradientPaint(0, 0, new Color(0x9A, 0x66, 0x42),
                    0, size, new Color(0x6A, 0x42, 0x2A)));
            g.fill(rect);

            // 内圈金线
            g.setColor(new Color(201, 162, 39, 150));
            g.setStroke(new BasicStroke(size * 0.012f));
            float inset = size * 0.085f;
            g.draw(new RoundRectangle2D.Float(inset, inset, size - inset * 2, size - inset * 2,
                    r * 0.75f, r * 0.75f));
        }

        // 「药」字
        float fontSize = size * (withBg ? 0.56f : 0.46f);
        Font f = font.deriveFont(Font.PLAIN, fontSize);
        TextLayout tl = new TextLayout("药", f, g.getFontRenderContext());
        Rectangle2D b = tl.getBounds();
        float x = (float) ((size - b.getWidth()) / 2 - b.getX());
        float y = (float) ((size - b.getHeight()) / 2 - b.getY());

        g.setColor(new Color(0xFA, 0xF6, 0xEC));
        tl.draw(g, x, y);

        g.dispose();
        return img;
    }

    static BufferedImage scale(BufferedImage src, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, 0, 0, size, size, null);
        g.dispose();
        return out;
    }
}
