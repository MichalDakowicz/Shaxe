package shaxe.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Extracts heads by subtracting the loaded stick texture rather than clipping a rectangular head region. */
public final class NativeSpriteLayout {
    public record Pixel(int sourceX, int sourceY, int x, int y) {}
    private NativeSpriteLayout() {}

    public static List<Pixel> pixels(char part, int width, int height, int[] colors,
            int stickWidth, int stickHeight, int[] stick) {
        boolean handle = Character.toUpperCase(part) == 'H';
        boolean detached = Character.isLowerCase(part);
        int offsetX = 0, offsetY = 0, bestScore = -1;
        Set<Integer> handleColors = new HashSet<>();
        for (int color : stick) if (opaque(color)) handleColors.add(color & 0xFFFFFF);
        if (!handle) {
            // Native tool handles can be shifted relative to the stick. Match the shaft, away from the head,
            // so wooden head colors cannot pull the alignment toward the blade.
            for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
                int score = 0;
                for (int y = height / 2; y < height; y++) for (int x = 0; x < width; x++) {
                    int color = colors[x + y * width];
                    int reference = reference(stick, stickWidth, stickHeight, width, height, x, y, dx, dy);
                    if (opaque(color) && opaque(reference)) {
                        score++;
                        if ((color & 0xFFFFFF) == (reference & 0xFFFFFF)) score += 16;
                    }
                }
                if (score > bestScore || score == bestScore
                        && Math.abs(dx) + Math.abs(dy) < Math.abs(offsetX) + Math.abs(offsetY)) {
                    bestScore = score;
                    offsetX = dx;
                    offsetY = dy;
                }
            }
        }
        // Netherite and modded handles can recolor the same stick shape. Learn their shaft colors from
        // the overlap below the socket, so subtracting wood never punches holes in a metal shovel head.
        if (!handle) for (int y = height / 2; y < height; y++) for (int x = 0; x < width; x++) {
            int color = colors[x + y * width];
            if (opaque(color) && onHandle(stick, stickWidth, stickHeight, width, height, x, y, offsetX, offsetY)) {
                handleColors.add(color & 0xFFFFFF);
            }
        }
        List<Pixel> result = new ArrayList<>();
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int color = colors[x + y * width];
            if (!opaque(color)) continue;
            boolean matchingHandle = !handle && handleColors.contains(color & 0xFFFFFF)
                    && onHandle(stick, stickWidth, stickHeight, width, height, x, y, offsetX, offsetY);
            if (!matchingHandle) result.add(new Pixel(x, y, x, y));
        }
        if (!handle) result = removeHandleFragments(result, colors, width, height, handleColors);
        if (detached && !result.isEmpty()) {
            int minX = result.stream().mapToInt(Pixel::x).min().orElse(0);
            int maxX = result.stream().mapToInt(Pixel::x).max().orElse(0);
            int minY = result.stream().mapToInt(Pixel::y).min().orElse(0);
            int maxY = result.stream().mapToInt(Pixel::y).max().orElse(0);
            int dx = (width - (maxX - minX + 1)) / 2 - minX;
            int dy = (height - (maxY - minY + 1)) / 2 - minY;
            return result.stream().map(p -> new Pixel(p.sourceX(), p.sourceY(), p.x() + dx, p.y() + dy)).toList();
        }
        // Installed heads retain their original positions, so the axe joins the same upper socket as the others.
        return List.copyOf(result);
    }

    private static boolean opaque(int color) {
        return (color >>> 24) >= 128;
    }

    private static List<Pixel> removeHandleFragments(List<Pixel> pixels, int[] colors, int width, int height,
            Set<Integer> handleColors) {
        boolean[] present = new boolean[width * height];
        boolean[] visited = new boolean[present.length];
        boolean[] removed = new boolean[present.length];
        for (Pixel pixel : pixels) present[pixel.x() + pixel.y() * width] = true;
        for (Pixel pixel : pixels) {
            int start = pixel.x() + pixel.y() * width;
            if (visited[start]) continue;
            List<Integer> component = new ArrayList<>();
            component.add(start);
            visited[start] = true;
            for (int next = 0; next < component.size(); next++) {
                int index = component.get(next), x = index % width, y = index / width;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx, ny = y + dy;
                    if (nx < 0 || ny < 0 || nx >= width || ny >= height) continue;
                    int neighbor = nx + ny * width;
                    if (present[neighbor] && !visited[neighbor]) {
                        visited[neighbor] = true;
                        component.add(neighbor);
                    }
                }
            }
            // Native shafts have occasional differently shaded end pixels. Remove only tiny, disconnected
            // handle-colored leftovers; a detached metal highlight is not a reason to discard head artwork.
            int fragmentLimit = Math.max(2, width * height / 128);
            if (component.size() <= fragmentLimit && component.stream().allMatch(index -> handleColors.stream()
                    .anyMatch(reference -> similarColor(colors[index], reference)))) {
                for (int index : component) removed[index] = true;
            }
        }
        return pixels.stream().filter(pixel -> !removed[pixel.x() + pixel.y() * width]).toList();
    }

    private static boolean similarColor(int color, int reference) {
        return Math.abs((color >> 16 & 255) - (reference >> 16 & 255)) <= 32
                && Math.abs((color >> 8 & 255) - (reference >> 8 & 255)) <= 32
                && Math.abs((color & 255) - (reference & 255)) <= 32;
    }

    private static boolean onHandle(int[] stick, int stickWidth, int stickHeight, int width, int height,
            int x, int y, int offsetX, int offsetY) {
        // Extending along the shaft by one texel covers native tools' slightly different handle endpoints.
        for (int along = -1; along <= 1; along++) {
            if (opaque(reference(stick, stickWidth, stickHeight, width, height,
                    x, y, offsetX + along, offsetY - along))) return true;
        }
        return false;
    }

    private static int reference(int[] stick, int stickWidth, int stickHeight, int width, int height,
            int x, int y, int offsetX, int offsetY) {
        double sx = (x + 0.5) / width - offsetX / 16.0;
        double sy = (y + 0.5) / height - offsetY / 16.0;
        if (sx < 0 || sy < 0 || sx >= 1 || sy >= 1) return 0;
        return stick[(int) (sx * stickWidth) + (int) (sy * stickHeight) * stickWidth];
    }
}
