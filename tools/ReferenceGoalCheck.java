package shaxe.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/** Independent comparison with the supplied source image; the committed hashes allow checks without Temp files. */
public final class ReferenceGoalCheck {
    private static NativeSpriteAssembly.Texture read(ZipFile zip,char part,String name)throws Exception {
        var image=ImageIO.read(zip.getInputStream(zip.getEntry("assets/minecraft/textures/item/"+name+".png")));
        return new NativeSpriteAssembly.Texture(part,16,16,image.getRGB(0,0,16,16,null,0,16));
    }
    public static void main(String[] args)throws Exception {
        String[] names={"wooden","stone","copper","iron","golden","diamond","netherite"};
        BufferedImage reference=args.length>1?ImageIO.read(new File(args[1])):null;
        int compared=0;
        try(var zip=new ZipFile(args[0])) {
            var stick=read(zip,'H',"stick");
            for(int material=0;material<7;material++) {
                var textures=List.of(stick,read(zip,'P',names[material]+"_pickaxe"),
                        read(zip,'A',names[material]+"_axe"),read(zip,'S',names[material]+"_shovel"));
                int[] pixels=new int[256];
                for(var pixel:NativeSpriteAssembly.compose(textures).pixels()) pixels[pixel.x()+pixel.y()*16]=pixel.color();
                if(NativeSpriteAssembly.fingerprint(pixels)!=ReferenceSpritePattern.EXPECTED_HASHES[material]) {
                    throw new AssertionError("Reference fingerprint mismatch: "+names[material]);
                }
                if(reference!=null) for(int y=0;y<16;y++) for(int x=0;x<16;x++) {
                    int expected=reference.getRGB(15+material*465+x*30+15,20+y*30+15);
                    if((expected&0xFFFFFF)==0)expected=0;
                    if(pixels[x+y*16]!=expected) throw new AssertionError(names[material]+" mismatch at "+x+","+y);
                    compared++;
                }
            }
            List<NativeSpriteAssembly.Texture> modded=new ArrayList<>();modded.add(stick);
            for(char part:new char[]{'P','A','S'}) {
                String kind=part=='P'?"pickaxe":part=='A'?"axe":"shovel";
                var original=read(zip,part,"iron_"+kind);int[] colors=original.colors().clone();
                for(int i=0;i<colors.length;i++) if((colors[i]>>>24)>=128) {
                    colors[i]=0xFF0000FF|((colors[i]>>17&127)<<16)|((colors[i]>>9&127)<<8);
                }
                modded.add(new NativeSpriteAssembly.Texture(part,16,16,colors));
            }
            for(var pixel:NativeSpriteAssembly.compose(modded).pixels()) {
                char sourcePart=pixel.part()=='H'?'P':pixel.part();
                var source=modded.stream().filter(t->t.part()==sourcePart).findFirst().orElseThrow();
                boolean found=false;for(int color:source.colors())if(color==pixel.color())found=true;
                if(!found)throw new AssertionError("Unknown material used a fixed vanilla color");
            }
        }
        System.out.println("All seven sprites match the reference exactly"+(reference==null?"":" ("+compared+" / 1792 pixels)"));
        System.out.println("Unknown material fallback verified against its own source palette");
    }
}
