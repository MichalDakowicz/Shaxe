import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Converts the supplied seven-material reference into one shading stencil and compact palette profiles. */
public final class ImportSpriteReference {
    private static long hash(int[] pixels) {
        long value=0xcbf29ce484222325L;
        for(int color:pixels) for(int shift=0;shift<32;shift+=8) {value^=(color>>>shift)&255;value*=0x100000001b3L;}
        return value;
    }
    public static void main(String[] args)throws Exception {
        BufferedImage reference=ImageIO.read(new File(args[0]));
        if(reference.getWidth()!=3330||reference.getHeight()!=520) throw new IllegalArgumentException("Expected original 3330x520 reference");
        String[] names={"wooden","stone","copper","iron","golden","diamond","netherite"};
        int[][] sprites=new int[7][256];
        for(int m=0;m<7;m++)for(int y=0;y<16;y++)for(int x=0;x<16;x++) {
            int color=reference.getRGB(15+m*465+x*30+15,20+y*30+15);
            sprites[m][x+y*16]=(color&0xFFFFFF)==0?0:color;
        }
        Map<List<Integer>,Integer> tokens=new LinkedHashMap<>();
        String alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        String[] shape=new String[16],owners=new String[16];
        Set<Integer> handleColors=Set.of(0xFF281E0B,0xFF493615,0xFF684E1E,0xFF896727);
        for(int y=0;y<16;y++) {
            shape[y]="";owners[y]="";
            for(int x=0;x<16;x++) {
                List<Integer> vector=new ArrayList<>();for(int m=0;m<7;m++)vector.add(sprites[m][x+y*16]);
                if(vector.stream().allMatch(c->c==0)){shape[y]+=".";owners[y]+=".";continue;}
                int token=tokens.computeIfAbsent(vector,unused->tokens.size());
                shape[y]+=alphabet.charAt(token);
                int iron=sprites[3][x+y*16];
                char owner=handleColors.contains(iron)||y>=8&&x<=11?'H':
                    x>=12&&y>=4||x>=11&&y>=5||x==10&&y==6?'P':
                    y<=3&&x>=8||y==4&&x>=9&&x<=11?'S':'A';
                owners[y]+=owner;
            }
        }
        StringBuilder code=new StringBuilder("package shaxe.client;\n\n/** Shared shading stencil and calibrated vanilla palettes extracted from the supplied texture goal. */\nfinal class ReferenceSpritePattern {\n    private ReferenceSpritePattern() {}\n");
        code.append("    static final String SYMBOLS=\"").append(alphabet.substring(0,tokens.size())).append("\";\n");
        for(var pair:List.of(Map.entry("SHAPE",shape),Map.entry("OWNERS",owners))) {
            code.append("    static final String[] ").append(pair.getKey()).append("={\n");
            for(String row:pair.getValue())code.append("        \"").append(row).append("\",\n");
            code.append("    };\n");
        }
        code.append("    static final int[][] COLORS={\n");
        for(int m=0;m<7;m++) {
            code.append("        {");for(var vector:tokens.keySet())code.append(String.format("0x%08X,",vector.get(m)));
            code.append("}, // ").append(names[m]).append('\n');
        }
        code.append("    };\n    static final long[][] SOURCE_HASHES={\n");
        for(String name:names) {
            code.append("        {");
            for(String kind:new String[]{"pickaxe","axe","shovel"}) {
                var source=ImageIO.read(new File(args[1]+"/"+name+"_"+kind+".png"));
                code.append(String.format("0x%016XL,",hash(source.getRGB(0,0,16,16,null,0,16))));
            }
            code.append("}, // ").append(name).append('\n');
        }
        code.append("    };\n    static final long[] EXPECTED_HASHES={\n");
        for(int m=0;m<7;m++)code.append(String.format("        0x%016XL, // %s\n",hash(sprites[m]),names[m]));
        code.append("    };\n}\n");
        Files.writeString(Path.of(args[2]),code.toString());
        if(args.length>3) {
            BufferedImage white=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
            int[] pixels=new int[256];Arrays.fill(pixels,0xFFFFFFFF);white.setRGB(0,0,16,16,pixels,0,16);
            File output=new File(args[3]);output.getParentFile().mkdirs();ImageIO.write(white,"PNG",output);
        }
        System.out.println("Extracted shared 16x16 stencil, "+tokens.size()+" shading tokens, seven palettes and exact-match fingerprints");
        System.out.println(String.join("\n",owners));
    }
}
