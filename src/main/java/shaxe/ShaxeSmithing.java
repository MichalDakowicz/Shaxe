package shaxe;

public interface ShaxeSmithing {
    int HEAD_START = 40;
    int HEAD_END = 43;
    int HAMMER_BUTTON = 3;

    boolean shaxe$isUpgrading();
    int shaxe$selectedHead();
    boolean shaxe$showsTemplate();
    boolean shaxe$canUpgrade();
}
