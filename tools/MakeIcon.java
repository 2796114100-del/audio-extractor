import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * 用任意图片生成 Android 自适应启动图标：
 *   java MakeIcon <源图路径> <res目录路径>
 * 生成 mipmap-mdpi~xxxhdpi 的 ic_launcher.png（整图）和
 * ic_launcher_foreground.png（安全区内缩放的图标层），
 * 背景色取图片四角平均色，写入 values/ic_launcher_background.xml。
 */
public class MakeIcon {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("用法: java MakeIcon <源图路径> <res目录路径>");
            System.exit(1);
        }
        File src = new File(args[0]);
        File res = new File(args[1]);
        BufferedImage img = ImageIO.read(src);
        if (img == null) {
            System.out.println("无法读取图片: " + src.getAbsolutePath());
            System.exit(1);
        }

        // 居中裁成正方形
        int s = Math.min(img.getWidth(), img.getHeight());
        int x = (img.getWidth() - s) / 2;
        int y = (img.getHeight() - s) / 2;
        BufferedImage sq = img.getSubimage(x, y, s, s);

        // 背景色 = 四角平均色
        int corner = 16;
        long r = 0, g = 0, b = 0;
        int[][] pts = {{0,0},{0,s-corner},{s-corner,0},{s-corner,s-corner}};
        for (int[] p : pts) {
            Color c = new Color(sq.getRGB(p[0], p[1]), true);
            r += c.getRed(); g += c.getGreen(); b += c.getBlue();
        }
        String bgHex = String.format("#FF%02X%02X%02X", r/4, g/4, b/4);

        int[] sizes = {108, 162, 216, 324, 432};
        String[] dirs = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
        double scale = 0.58; // 安全区约 66/108=0.611，留点余量

        for (int i = 0; i < sizes.length; i++) {
            int size = sizes[i];
            File dir = new File(res, "mipmap-" + dirs[i]);
            dir.mkdirs();

            // 自适应前景层（透明背景，图标居中缩小）
            BufferedImage fg = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = fg.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int art = (int) Math.round(size * scale);
            int off = (size - art) / 2;
            g2.drawImage(sq, off, off, art, art, null);
            g2.dispose();
            ImageIO.write(fg, "png", new File(dir, "ic_launcher_foreground.png"));

            // 传统整图图标（兜底）
            BufferedImage legacy = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
            Graphics2D g3 = legacy.createGraphics();
            g3.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g3.drawImage(sq, 0, 0, size, size, null);
            g3.dispose();
            ImageIO.write(legacy, "png", new File(dir, "ic_launcher.png"));
        }

        // 背景色资源
        File values = new File(res, "values");
        values.mkdirs();
        File colorXml = new File(values, "ic_launcher_background.xml");
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        sb.append("<resources>\n");
        sb.append("    <color name=\"ic_launcher_background\">").append(bgHex).append("</color>\n");
        sb.append("</resources>\n");
        java.nio.file.Files.write(colorXml.toPath(), sb.toString().getBytes("UTF-8"));

        System.out.println("图标生成完成，背景色 " + bgHex + "，输出到 " + res.getAbsolutePath());
    }
}
