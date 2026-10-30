package shaxe.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A single ownership mask cuts intersecting textures into contour-following pieces before meshing. */
public final class NativeSpriteAssembly {
    public record Texture(char part, int width, int height, int[] colors) {}
    public record Pixel(char part, int sourceX, int sourceY, int x, int y) {}
    public record Result(int size, List<Pixel> pixels) {}
    private record Sample(int sourceX, int sourceY, int color) {}
    private NativeSpriteAssembly() {}

    public static Result compose(List<Texture> textures) {
        Texture stick = textures.stream().filter(t -> t.part() == 'H').findFirst().orElseThrow();
        int size = Math.min(64, textures.stream().mapToInt(t -> Math.max(t.width(), t.height())).max().orElse(16));
        boolean hasAxe = textures.stream().anyMatch(t -> t.part() == 'A');
        int[] socketContour = socketContour(stick, size);
        Map<Character, Sample[]> samples = new LinkedHashMap<>();
        Map<Character, int[]> depths = new LinkedHashMap<>();
        boolean[] headUnion = new boolean[size * size];
        for (Texture texture : textures) {
            boolean[] nativeMask = new boolean[texture.width() * texture.height()];
            for (var pixel : NativeSpriteLayout.pixels(texture.part(), texture.width(), texture.height(),
                    texture.colors(), stick.width(), stick.height(), stick.colors())) {
                nativeMask[pixel.sourceX() + pixel.sourceY() * texture.width()] = true;
            }
            Sample[] grid = new Sample[size * size];
            boolean[] mask = new boolean[grid.length];
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int sourceRow = y + ((texture.part() == 'P' || texture.part() == 'A') ? Math.max(1, size / 16) : 0);
                if (sourceRow >= size) continue;
                int sx = Math.min(texture.width() - 1, (int) ((x + 0.5) * texture.width() / size));
                int sy = Math.min(texture.height() - 1, (int) ((sourceRow + 0.5) * texture.height() / size));
                if (nativeMask[sx + sy * texture.width()]) {
                    // The axe supplies the left blade. Cut the pick's left arm along the actual stepped
                    // stick/socket contour, rather than leaving its horizontal bar underneath the axe.
                    if (texture.part() == 'P' && hasAxe && x <= socketContour[sourceRow]) continue;
                    grid[x + y * size] = new Sample(sx, sy, texture.colors()[sx + sy * texture.width()]);
                    mask[x + y * size] = true;
                    if (texture.part() != 'H') headUnion[x + y * size] = true;
                }
            }
            samples.put(texture.part(), grid);
            depths.put(texture.part(), depth(mask, size));
        }
        int[] unionDepth = depth(headUnion, size);
        char[] owner = new char[size * size];
        List<Pixel> result = new ArrayList<>();
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int index = x + y * size;
            char chosen = 0;
            double best = -Double.MAX_VALUE;
            for (var entry : samples.entrySet()) {
                char part = entry.getKey();
                Sample sample = entry.getValue()[index];
                if (part == 'H' || sample == null) continue;
                double px = (x + 0.5) * 16 / size, py = (y + 0.5) * 16 / size;
                double distance = switch (part) {
                    case 'A' -> squared(px - 8, py - 4);
                    case 'S' -> squared(px - 12, py - 3.5);
                    default -> Math.min(squared(px - 8, py - 1.5), squared(px - 13, py - 7.5));
                };
                // Source opacity contours dominate the seam; affinity keeps each blade one coherent piece.
                double score = depths.get(part)[index] * 16.0 / size * 1.5 - distance * 0.12;
                if (x > 0 && owner[index - 1] == part) score += 0.12;
                if (y > 0 && owner[index - size] == part) score += 0.12;
                if (score > best || score == best && part < chosen) { best = score; chosen = part; }
            }
            if (chosen == 0 && samples.get('H')[index] != null) chosen = 'H';
            if (chosen == 0) continue;
            owner[index] = chosen;
            Sample sample = samples.get(chosen)[index];
            if (chosen != 'H' && unionDepth[index] > depths.get(chosen)[index]) {
                sample = interiorSample(samples.get(chosen), depths.get(chosen), size, x, y, sample);
            }
            result.add(new Pixel(chosen, sample.sourceX(), sample.sourceY(), x, y));
        }
        return new Result(size, List.copyOf(result));
    }

    public static int[] socketContour(Texture stick, int size) {
        int[] result = new int[size];
        java.util.Arrays.fill(result, -1);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int sx = Math.min(stick.width() - 1, (int) ((x + 0.5) * stick.width() / size));
            int sy = Math.min(stick.height() - 1, (int) ((y + 0.5) * stick.height() / size));
            if ((stick.colors()[sx + sy * stick.width()] >>> 24) >= 128) result[y] = x;
        }
        int[] observed = result.clone();
        for (int y = 0; y < size; y++) {
            if (observed[y] >= 0) continue;
            int nearest = -1;
            for (int row = 0; row < size; row++) if (observed[row] >= 0
                    && (nearest < 0 || Math.abs(row - y) < Math.abs(nearest - y))) nearest = row;
            if (nearest >= 0) result[y] = observed[nearest] + nearest - y;
        }
        return result;
    }

    private static Sample interiorSample(Sample[] samples, int[] depth, int size, int x, int y, Sample original) {
        int index = x + y * size;
        int radius = Math.max(1, size / 16);
        Sample best = original;
        int bestDistance = Integer.MAX_VALUE;
        for (int dy = -radius; dy <= radius; dy++) for (int dx = -radius; dx <= radius; dx++) {
            int nx = x + dx, ny = y + dy;
            if (nx < 0 || ny < 0 || nx >= size || ny >= size) continue;
            Sample candidate = samples[nx + ny * size];
            if (candidate == null || depth[nx + ny * size] <= depth[index]
                    || luminance(candidate.color()) <= luminance(original.color()) + 5) continue;
            int distance = dx * dx + dy * dy;
            if (distance < bestDistance) { best = candidate; bestDistance = distance; }
        }
        // At an internal join the old outer outline is cut away. Sample that head's adjacent native interior,
        // rather than leaving a dark outline across the middle or introducing a newly painted color.
        return best;
    }

    private static int[] depth(boolean[] mask, int size) {
        int[] result = new int[mask.length];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            if (!mask[x + y * size]) continue;
            int distance = 1;
            search: for (; distance <= size; distance++) {
                for (int dy = -distance; dy <= distance; dy++) for (int dx = -distance; dx <= distance; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != distance) continue;
                    int nx = x + dx, ny = y + dy;
                    if (nx < 0 || ny < 0 || nx >= size || ny >= size || !mask[nx + ny * size]) break search;
                }
            }
            result[x + y * size] = distance;
        }
        return result;
    }

    private static double squared(double x, double y) { return x * x + y * y; }
    private static int luminance(int color) {
        return ((color >> 16 & 255) * 54 + (color >> 8 & 255) * 183 + (color & 255) * 19) / 256;
    }
}
