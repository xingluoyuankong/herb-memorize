import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** 校验 + 压缩图片：太小/读不出的直接丢弃 */
public class ImgProc {

    public static void main(String[] args) throws Exception {
        String rawDir = args[0];
        String outDir = args[1];
        int minW = Integer.parseInt(args[2]);
        int minH = Integer.parseInt(args[3]);
        int maxW = Integer.parseInt(args[4]);

        new File(outDir).mkdirs();
        File[] files = new File(rawDir).listFiles((d, n) -> n.endsWith(".bin"));
        if (files == null) { System.out.println("no input"); return; }

        List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
        for (File f : files) {
            String id = f.getName().replace(".bin", "");
            try {
                BufferedImage src = ImageIO.read(f);
                if (src == null) { bad.add(id + ":decode"); continue; }
                int w = src.getWidth(), h = src.getHeight();
                if (w < minW || h < minH) { bad.add(id + ":small " + w + "x" + h); continue; }
                BufferedImage dst = src;
                if (w > maxW) {
                    int nh = (int) (h * (maxW / (double) w));
                    dst = new BufferedImage(maxW, nh, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = dst.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    g.drawImage(src, 0, 0, maxW, nh, null);
                    g.dispose();
                } else if (dst.getType() != BufferedImage.TYPE_INT_RGB) {
                    BufferedImage tmp = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = tmp.createGraphics();
                    g.drawImage(src, 0, 0, null);
                    g.dispose();
                    dst = tmp;
                }
                writeJpeg(dst, new File(outDir, id + ".jpg"), 0.74f);
                ok.add(id);
            } catch (Exception e) {
                bad.add(id + ":err");
            }
        }
        System.out.println("ok=" + ok.size() + " bad=" + bad.size());
        for (int i = 0; i < Math.min(bad.size(), 20); i++) System.out.println("  " + bad.get(i));
        java.nio.file.Files.write(new File(outDir, "_bad.txt").toPath(),
                String.join("\n", bad).getBytes("UTF-8"));
    }

    static void writeJpeg(BufferedImage img, File out, float q) throws Exception {
        Iterator<ImageWriter> it = ImageIO.getImageWritersByFormatName("jpeg");
        ImageWriter w = it.next();
        ImageWriteParam p = w.getDefaultWriteParam();
        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        p.setCompressionQuality(q);
        ImageOutputStream os = ImageIO.createImageOutputStream(out);
        w.setOutput(os);
        w.write(null, new IIOImage(img, null, null), p);
        os.close();
        w.dispose();
    }
}
