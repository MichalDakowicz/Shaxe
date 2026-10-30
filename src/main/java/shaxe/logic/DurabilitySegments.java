package shaxe.logic;

public final class DurabilitySegments {
    private DurabilitySegments() {}

    public static int fill(int damage, int maximum, int width) {
        if (maximum <= 0 || width <= 0) return 0;
        double remaining = Math.max(0.0, Math.min(1.0, 1.0 - (double) damage / maximum));
        return (int) Math.round(remaining * width);
    }
}
