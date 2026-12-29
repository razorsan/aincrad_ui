import java.awt.image.*;import javax.imageio.*;import java.io.*;
public class Crop{public static void main(String[] a)throws Exception{BufferedImage s=ImageIO.read(new File(a[0]));int x=Integer.parseInt(a[1]),y=Integer.parseInt(a[2]),w=Integer.parseInt(a[3]),h=Integer.parseInt(a[4]),k=Integer.parseInt(a[5]);
BufferedImage o=new BufferedImage(w*k,h*k,BufferedImage.TYPE_INT_RGB);for(int j=0;j<h*k;j++)for(int i=0;i<w*k;i++){int c=s.getRGB(x+i/k,y+j/k);int al=c>>>24;int bg=((i/8+j/8)%2==0)?0x30:0x50;int r=((c>>16&255)*al+bg*(255-al))/255,g=((c>>8&255)*al+bg*(255-al))/255,b=((c&255)*al+bg*(255-al))/255;o.setRGB(i,j,r<<16|g<<8|b);}
ImageIO.write(o,"png",new File(a[6]));}}
