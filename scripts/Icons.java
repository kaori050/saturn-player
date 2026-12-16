import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.geom.*;
import java.io.File;
import javax.imageio.ImageIO;

// Run from the project root: dwebp app/src/main/res/drawable-nodpi/saturn.webp -o source.png
// java scripts/Icons.java source.png
class Icons {
    static BufferedImage mark;
    static void save(BufferedImage image,String name) throws Exception {
        File out=new File(name+".png");
        out.getParentFile().mkdirs();
        ImageIO.write(image,"png",out);
    }
    static BufferedImage render(int n, int w, Shape mask) {
        BufferedImage image=new BufferedImage(n,n,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        if(mask!=null) {
            g.setColor(Color.BLACK);
            g.fill(mask);
        }
        int h=Math.round(w*304f/560);
        g.drawImage(mark.getScaledInstance(w,h,Image.SCALE_AREA_AVERAGING),(n-w)/2,(n-h)/2,null);
        g.dispose();
        return image;
    }
    public static void main(String[] args) throws Exception {
        var src=ImageIO.read(new File(args[0]));
        if(src.getWidth()!=1024 || src.getHeight()!=1024) throw new IllegalArgumentException();
        save(src.getSubimage(152,252,720,520),"docs/saturn");
        mark=new BufferedImage(560,304,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<304;y++) for(int x=0;x<560;x++) {
            int a=src.getRGB(x+232,y+310)&255;
            if(a>8) mark.setRGB(x,y,((a>=248?255:a)<<24)|0xffffff);
        }
        String res="app/src/main/res/";
        int index=0;
        for(String density:new String[]{"mdpi","hdpi","xhdpi","xxhdpi","xxxhdpi"}) {
            int scale=new int[]{2,3,4,6,8}[index++];
            int n=24*scale;
            String base=res+"mipmap-"+density+"/ic_launcher";
            save(render(n,18*scale,new RoundRectangle2D.Double(0,0,n,n,n*.38,n*.38)),base);
            save(render(n,18*scale,new Ellipse2D.Double(0,0,n,n)),base+"_round");
            save(render(54*scale,29*scale,null),res+"drawable-"+density+"/saturn_foreground");
            save(render(12*scale,11*scale,null),res+"drawable-"+density+"/ic_notification");
        }
        // Every mask includes the 66 dp safe circle. Verify all visible pixels.
        var fg=render(432,232,null);
        for(int y=0;y<432;y++) for(int x=0;x<432;x++)
            if((fg.getRGB(x,y)>>>24)>0 && Math.hypot(x-216,y-216)>132)
                throw new AssertionError("Unsafe icon pixel");
        System.out.println("Safe zone passed for circle, square, rounded square and squircle");
    }
}
