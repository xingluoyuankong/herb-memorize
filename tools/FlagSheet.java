import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.List;

public class FlagSheet {
    public static void main(String[] a) throws Exception {
        String imgDir=a[0], out=a[1], listFile=a[2];
        Map<Integer,String> names=new HashMap<>();
        // 从 manifest 读名字
        String mf=new String(java.nio.file.Files.readAllBytes(new File("img_manifest.json").toPath()),"UTF-8");
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\"(\\d+)\":\\{[^}]*?\"name\":\"([^\"]+)\"").matcher(mf);
        while(m.find()) names.put(Integer.parseInt(m.group(1)), m.group(2));

        List<Integer> ids=new ArrayList<>();
        for(String s: new String(java.nio.file.Files.readAllBytes(new File(listFile).toPath()),"UTF-8").split("[,\\s]+"))
            if(s.matches("\\d+")) ids.add(Integer.parseInt(s));

        int cols=5, cell=210, label=22, rows=(ids.size()+cols-1)/cols;
        BufferedImage sheet=new BufferedImage(cols*cell, rows*(cell+label), BufferedImage.TYPE_INT_RGB);
        Graphics2D g=sheet.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0,0,sheet.getWidth(),sheet.getHeight());
        Font uf; try { uf = Font.createFont(Font.TRUETYPE_FONT, new File("C:/Windows/Fonts/Deng.ttf")).deriveFont(14f); } catch (Exception e) { uf = new Font("SansSerif", Font.PLAIN, 14); } g.setFont(uf);
        for(int i=0;i<ids.size();i++){
            File f=new File(imgDir, ids.get(i)+".jpg");
            if(!f.exists()) continue;
            BufferedImage im=ImageIO.read(f); if(im==null) continue;
            int cx=(i%cols)*cell, cy=(i/cols)*(cell+label);
            double sc=Math.min((cell-8)/(double)im.getWidth(),(cell-8)/(double)im.getHeight());
            int w=(int)(im.getWidth()*sc), h=(int)(im.getHeight()*sc);
            g.drawImage(im, cx+(cell-w)/2, cy+(cell-h)/2, w, h, null);
            g.setColor(Color.BLACK);
            g.drawString(ids.get(i)+" "+names.getOrDefault(ids.get(i),""), cx+4, cy+cell+16);
        }
        g.dispose();
        ImageIO.write(sheet,"jpg",new File(out));
        System.out.println("ok "+ids.size());
    }
}
