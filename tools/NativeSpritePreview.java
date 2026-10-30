import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import shaxe.client.NativeSpriteLayout;
import shaxe.client.NativeSpriteAssembly;

public final class NativeSpritePreview {
    public static void main(String[] args) throws Exception {
        String[] materials={"wooden","stone","copper","iron","golden","diamond","netherite","mixed"};
        boolean assembledOnly=args.length>2 && args[2].equals("assembled");
        BufferedImage sheet=new BufferedImage(1200,assembledOnly?200:400,BufferedImage.TYPE_INT_ARGB);
        var graphics=sheet.createGraphics();
        graphics.setColor(new Color(35,38,43)); graphics.fillRect(0,0,1200,400);
        graphics.setFont(new Font("SansSerif",Font.PLAIN,14));
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        try(var zip=new ZipFile(args[0])) {
            var stick=ImageIO.read(zip.getInputStream(zip.getEntry("assets/minecraft/textures/item/stick.png")));
            int[] stickColors=stick.getRGB(0,0,16,16,null,0,16);
            for(int i=0;i<materials.length;i++) {
                BufferedImage icon=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
                char[] owner=new char[256];
                var pieces=new java.util.ArrayList<NativeSpriteAssembly.Texture>();
                for(char part:new char[]{'H','A','P','S'}) {
                    String kind=switch(part){case 'P'->"pickaxe";case 'A'->"axe";default->"shovel";};
                    String material=materials[i].equals("mixed")?switch(part){case 'P'->"diamond";case 'A'->"iron";default->"golden";}:materials[i];
                    String name=part=='H'?"stick":material+"_"+kind;
                    var source=ImageIO.read(zip.getInputStream(zip.getEntry("assets/minecraft/textures/item/"+name+".png")));
                    int[] colors=source.getRGB(0,0,16,16,null,0,16);
                    pieces.add(new NativeSpriteAssembly.Texture(part,16,16,colors));
                }
                var assembly=NativeSpriteAssembly.compose(pieces);
                for(var pixel:assembly.pixels()) {
                    var source=pieces.stream().filter(piece->piece.part()==pixel.part()).findFirst().orElseThrow();
                    icon.setRGB(pixel.x(),pixel.y(),source.colors()[pixel.sourceX()+pixel.sourceY()*16]);
                    if(owner[pixel.x()+pixel.y()*16]!=0) throw new AssertionError("Overlapping output pixel");
                    owner[pixel.x()+pixel.y()*16]=pixel.part();
                }
                for(char part:new char[]{'H','P','A','S'}) {
                    int count=0; for(char pixelOwner:owner) if(pixelOwner==part) count++;
                    if(count<3) throw new AssertionError("Hidden native part "+part+" for "+materials[i]);
                }
                ImageIO.write(icon,"PNG",new File(args[1],materials[i]+"-native.png"));
                graphics.drawImage(icon,i*150+11,15,128,128,null);
                graphics.setColor(Color.WHITE); graphics.drawString(materials[i],i*150+15,175);
                String kind=i%3==0?"pickaxe":i%3==1?"axe":"shovel";
                String material=i<3?"iron":i<6?"wooden":"netherite";
                var original=ImageIO.read(zip.getInputStream(zip.getEntry("assets/minecraft/textures/item/"+material+"_"+kind+".png")));
                int[] originalColors=original.getRGB(0,0,16,16,null,0,16);
                BufferedImage detached=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
                for(var pixel:NativeSpriteLayout.pixels(kind.charAt(0),16,16,originalColors,16,16,stickColors)) {
                    detached.setRGB(pixel.x(),pixel.y(),originalColors[pixel.sourceX()+pixel.sourceY()*16]);
                }
                graphics.drawImage(detached,i*150+11,210,128,128,null);
                graphics.drawString(material+" "+kind,i*150+8,375);
            }
        }
        graphics.dispose(); ImageIO.write(sheet,"PNG",new File(args[1],
                assembledOnly?"assembled-preview.png":"native-sprite-preview.png"));
        System.out.println("Verified eight native-pixel composites with all three heads and handle visible");
    }
}
