import java.util.Arrays;
import shaxe.client.NativeSpriteLayout;

/** Distinct source pixels outside conventional crop boxes must survive; aligned handle pixels must not. */
public final class StickMaskCheck {
    public static void main(String[] args) {
        int[] stick = new int[256];
        int[] tool = new int[256];
        for (int i=2;i<14;i++) stick[i+(15-i)*16]=0xFF805020;
        System.arraycopy(stick,0,tool,0,256);
        tool[0]=0xFF00FFFF;
        tool[15+15*16]=0xFF00FFFF;
        tool[11+4*16]=0xFF00FFFF;
        for(char kind:new char[]{'P','A','S'}) {
            var pixels=NativeSpriteLayout.pixels(kind,16,16,tool,16,16,stick);
            if(pixels.size()!=3) throw new AssertionError("Handle was not subtracted exactly: "+kind);
            for(var pixel:pixels) {
                if(pixel.sourceX()!=pixel.x() || pixel.sourceY()!=pixel.y()) {
                    throw new AssertionError("Installed head shifted from its original socket");
                }
                if(tool[pixel.sourceX()+pixel.sourceY()*16]!=0xFF00FFFF) {
                    throw new AssertionError("Handle pixel survived");
                }
            }
        }
        int[] recolored=Arrays.copyOf(tool,256);
        for(int i=0;i<256;i++) if(recolored[i]==0xFF805020) recolored[i]=0xFF302028;
        if(NativeSpriteLayout.pixels('A',16,16,recolored,16,16,stick).size()!=3) {
            throw new AssertionError("Recolored shaft was not recognized");
        }
        System.out.println("Verified stick subtraction, recolored shafts, nonrectangular heads, and unchanged socket placement");
    }
}
