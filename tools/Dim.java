import javax.imageio.ImageIO; import java.awt.image.BufferedImage; import java.io.File;
public class Dim { public static void main(String[] a) throws Exception {
  BufferedImage i = ImageIO.read(new File(a[0]));
  System.out.println(i==null? "null" : i.getWidth()+"x"+i.getHeight()); } }
