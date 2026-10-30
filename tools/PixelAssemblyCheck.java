import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import shaxe.client.NativeSpriteAssembly;
import shaxe.client.NativeSpriteLayout;

public final class PixelAssemblyCheck {
    private static NativeSpriteAssembly.Texture texture(ZipFile zip, char part, String name) throws Exception {
        var image=ImageIO.read(zip.getInputStream(zip.getEntry("assets/minecraft/textures/item/"+name+".png")));
        return new NativeSpriteAssembly.Texture(part,16,16,image.getRGB(0,0,16,16,null,0,16));
    }
    public static void main(String[] args) throws Exception {
        String[] materials={"wooden","stone","copper","iron","golden","diamond","netherite"};
        int tested=0;
        try(var zip=new ZipFile(args[0])) {
            var stick=texture(zip,'H',"stick");
            var pickaxes=new ArrayList<NativeSpriteAssembly.Texture>();
            var axes=new ArrayList<NativeSpriteAssembly.Texture>();
            var shovels=new ArrayList<NativeSpriteAssembly.Texture>();
            for(String material:materials) {
                pickaxes.add(texture(zip,'P',material+"_pickaxe"));
                axes.add(texture(zip,'A',material+"_axe"));
                shovels.add(texture(zip,'S',material+"_shovel"));
            }
            for(var pick:pickaxes) for(var axe:axes) for(var shovel:shovels) {
                check(List.of(stick,pick,axe,shovel)); tested++;
            }
            for(int mask=0;mask<8;mask++) {
                var pieces=new ArrayList<NativeSpriteAssembly.Texture>(); pieces.add(stick);
                if((mask&1)!=0) pieces.add(pickaxes.get(3));
                if((mask&2)!=0) pieces.add(axes.get(3));
                if((mask&4)!=0) pieces.add(shovels.get(3));
                check(pieces); tested++;
            }
        }
        System.out.println("Verified "+tested+" assemblies: unique pixels, native source colors, visible heads, missing slots, order-independent seams");
    }

    private static void check(List<NativeSpriteAssembly.Texture> textures) {
        var result=NativeSpriteAssembly.compose(textures);
        var occupied=new HashSet<Integer>();
        var counts=new HashMap<Character,Integer>();
        boolean hasAxe=textures.stream().anyMatch(t->t.part()=='A');
        var handle=textures.stream().filter(t->t.part()=='H').findFirst().orElseThrow();
        int[] socket=NativeSpriteAssembly.socketContour(handle,result.size());
        for(var pixel:result.pixels()) {
            if(!occupied.add(pixel.x()+pixel.y()*result.size())) throw new AssertionError("Overlapping front surfaces");
            int originalRow=Math.min(result.size()-1,pixel.y()+Math.max(1,result.size()/16));
            if(hasAxe && pixel.part()=='P' && pixel.x()<=socket[originalRow]) {
                throw new AssertionError("Pickaxe left arm intrudes into the axe blade");
            }
            var source=textures.stream().filter(t->t.part()==pixel.part()).findFirst().orElseThrow();
            if((source.colors()[pixel.sourceX()+pixel.sourceY()*source.width()]>>>24)<128) {
                throw new AssertionError("Join sampled transparent source");
            }
            counts.merge(pixel.part(),1,Integer::sum);
        }
        var stick=textures.stream().filter(t->t.part()=='H').findFirst().orElseThrow();
        for(var source:textures) {
            int original=NativeSpriteLayout.pixels(source.part(),source.width(),source.height(),source.colors(),
                    stick.width(),stick.height(),stick.colors()).size();
            int required=Math.max(3,(int)Math.ceil(original*0.2));
            if(counts.getOrDefault(source.part(),0)<required) {
                throw new AssertionError("Head hidden by join: "+source.part()+" "+counts+" minimum "+required);
            }
        }
        if(!hasAxe && textures.stream().anyMatch(t->t.part()=='P') && result.pixels().stream()
                .noneMatch(pixel->pixel.part()=='P'
                        && pixel.x()<=socket[Math.min(result.size()-1,pixel.y()+Math.max(1,result.size()/16))])) {
            throw new AssertionError("Pickaxe left arm was cut even though the axe slot is empty");
        }
        var reversed=new ArrayList<>(textures); Collections.reverse(reversed);
        if(!result.equals(NativeSpriteAssembly.compose(reversed))) {
            throw new AssertionError("Texture order changed the cut masks");
        }
    }
}
