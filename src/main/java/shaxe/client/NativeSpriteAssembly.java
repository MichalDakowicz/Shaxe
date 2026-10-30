package shaxe.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Generates a shared reference silhouette with independent material palettes, rather than overlapping tool art. */
public final class NativeSpriteAssembly {
    public record Texture(char part, int width, int height, int[] colors) {}
    public record Pixel(char part, int sourceX, int sourceY, int x, int y, int color) {}
    public record Result(int size, List<Pixel> pixels) {}
    private record Palette(int vanilla, int[] colors) {}
    private NativeSpriteAssembly() {}

    public static Result compose(List<Texture> textures) {
        Map<Character, Texture> sources = new LinkedHashMap<>();
        for (Texture texture : textures) sources.put(texture.part(), texture);
        Texture stick = sources.get('H');
        if (stick == null) throw new IllegalArgumentException("A handle texture is required");
        Texture anchor = sources.getOrDefault('P', sources.getOrDefault('A', sources.getOrDefault('S', stick)));
        Map<Character, Palette> palettes = new LinkedHashMap<>();
        for (var entry : sources.entrySet()) {
            Texture texture = entry.getKey() == 'H' ? anchor : entry.getValue();
            palettes.put(entry.getKey(), new Palette(vanillaMaterial(texture),
                    palette(texture, stick, entry.getKey() == 'H')));
        }
        List<Pixel> pixels = new ArrayList<>();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char part = ReferenceSpritePattern.OWNERS[y].charAt(x);
            Texture source = sources.get(part);
            if (source == null) continue;
            int token = ReferenceSpritePattern.SYMBOLS.indexOf(ReferenceSpritePattern.SHAPE[y].charAt(x));
            Palette palette = palettes.get(part);
            int color = palette.vanilla() >= 0 ? ReferenceSpritePattern.COLORS[palette.vanilla()][token]
                    : transfer(token, part == 'H', palette.colors());
            if ((color >>> 24) < 128) continue;
            int sample = sample(source, color);
            if (sample < 0) continue;
            pixels.add(new Pixel(part, sample % source.width(), sample / source.width(), x, y, color));
        }
        return new Result(16, List.copyOf(pixels));
    }

    private static int[] palette(Texture texture, Texture stick, boolean handle) {
        boolean[] head = new boolean[texture.width() * texture.height()];
        if (texture.part() != 'H') for (var pixel : NativeSpriteLayout.pixels(texture.part(), texture.width(),
                texture.height(), texture.colors(), stick.width(), stick.height(), stick.colors())) {
            head[pixel.sourceX() + pixel.sourceY() * texture.width()] = true;
        }
        TreeSet<Integer> result = new TreeSet<>(Comparator.comparingInt(NativeSpriteAssembly::luminance)
                .thenComparingInt(Integer::intValue));
        for (int i = 0; i < texture.colors().length; i++) {
            int color = texture.colors()[i];
            if ((color >>> 24) >= 128 && (texture.part() == 'H' || head[i] != handle)) result.add(color);
        }
        if (result.isEmpty()) for (int color : texture.colors()) if ((color >>> 24) >= 128) result.add(color);
        return result.stream().mapToInt(Integer::intValue).toArray();
    }

    private static int transfer(int token, boolean handle, int[] palette) {
        if (palette.length == 0) return 0;
        TreeSet<Integer> reference = new TreeSet<>(Comparator.comparingInt(NativeSpriteAssembly::luminance)
                .thenComparingInt(Integer::intValue));
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char owner = ReferenceSpritePattern.OWNERS[y].charAt(x);
            if (owner != '.' && (owner == 'H') == handle) {
                int index = ReferenceSpritePattern.SYMBOLS.indexOf(ReferenceSpritePattern.SHAPE[y].charAt(x));
                reference.add(ReferenceSpritePattern.COLORS[3][index]);
            }
        }
        List<Integer> shades = new ArrayList<>(reference);
        int rank = shades.indexOf(ReferenceSpritePattern.COLORS[3][token]);
        double position = rank < 0 ? 0.5 : (double) rank / Math.max(1, shades.size() - 1);
        return palette[(int) Math.round(position * (palette.length - 1))];
    }

    private static int sample(Texture source, int color) {
        int best = -1;
        long distance = Long.MAX_VALUE;
        for (int i = 0; i < source.colors().length; i++) {
            int candidate = source.colors()[i];
            if ((candidate >>> 24) < 128) continue;
            if (candidate == color) return i;
            long red = (candidate >> 16 & 255) - (color >> 16 & 255);
            long green = (candidate >> 8 & 255) - (color >> 8 & 255);
            long blue = (candidate & 255) - (color & 255);
            long current = red * red + green * green + blue * blue;
            if (current < distance) { distance = current; best = i; }
        }
        return best;
    }

    private static int vanillaMaterial(Texture texture) {
        if (texture.width() != 16 || texture.height() != 16) return -1;
        long fingerprint = fingerprint(texture.colors());
        for (int material = 0; material < ReferenceSpritePattern.SOURCE_HASHES.length; material++) {
            for (long known : ReferenceSpritePattern.SOURCE_HASHES[material]) if (known == fingerprint) return material;
        }
        return -1;
    }

    public static long fingerprint(int[] pixels) {
        long value = 0xcbf29ce484222325L;
        for (int color : pixels) for (int shift = 0; shift < 32; shift += 8) {
            value ^= (color >>> shift) & 255;
            value *= 0x100000001b3L;
        }
        return value;
    }

    private static int luminance(int color) {
        return ((color >> 16 & 255) * 54 + (color >> 8 & 255) * 183 + (color & 255) * 19) / 256;
    }
}
