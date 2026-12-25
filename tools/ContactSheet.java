import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;

/** 生成核查用拼图：每张 4x5 小图带编号 */
public class ContactSheet {

    public static void main(String[] args) throws Exception {
        String imgDir = args[0];
        String outDir = args[1];
        int perSheet = 20, cols = 4, cell = 220, label = 26;

        File[] files = new File(imgDir).listFiles((d, n) -> n.endsWith(".jpg"));
        if (files == null) return;
        List<File> list = new ArrayList<>(Arrays.asList(files));
        list.sort(Comparator.comparingInt(f -> Integer.parseInt(f.getName().replace(".jpg", ""))));

        new File(outDir).mkdirs();
        int rows = perSheet / cols;
        int sheetW = cols * cell, sheetH = rows * (cell + label);
        Font font = new Font("Microsoft YaHei", Font.PLAIN, 16);

        for (int s = 0; s * perSheet < list.size(); s++) {
            BufferedImage sheet = new BufferedImage(sheetW, sheetH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = sheet.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, sheetW, sheetH);
            g.setFont(font);

            for (int i = 0; i < perSheet; i++) {
                int idx = s * perSheet + i;
                if (idx >= list.size()) break;
                File f = list.get(idx);
                BufferedImage im = ImageIO.read(f);
                if (im == null) continue;
                int cx = (i % cols) * cell, cy = (i / cols) * (cell + label);
                double sc = Math.min((cell - 8) / (double) im.getWidth(), (cell - 8) / (double) im.getHeight());
                int w = (int) (im.getWidth() * sc), h = (int) (im.getHeight() * sc);
                g.drawImage(im, cx + (cell - w) / 2, cy + (cell - h) / 2, w, h, null);
                g.setColor(Color.DARK_GRAY);
                g.drawString(f.getName().replace(".jpg", ""), cx + 6, cy + cell + 18);
            }
            g.dispose();
            ImageIO.write(sheet, "jpg", new File(outDir, String.format("sheet_%02d.jpg", s)));
        }
        System.out.println("sheets=" + ((list.size() + perSheet - 1) / perSheet) + " imgs=" + list.size());
    }
}
