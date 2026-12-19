package com.celular.mascota;

import java.util.List;

/**
 * Lo que se puede comprar en la tienda de Petcraft y las misiones diarias. Lo usan el servidor (precios, efectos) y el celular (para
 * dibujar). El orden de las prendas y los fondos es el de {@code herramientas/mascota.py}.
 */
public final class Catalogo {
    public static final int FOOD = 0, TOY = 1, HAT = 2, BODY = 3, FACE = 4, BG = 5;

    /**
     * Una cosa de la tienda. {@code icon}: el objeto de Minecraft que la dibuja (comida y juguetes); {@code sprite}: la prenda en
     * mascota.png o el fondo en mascota_fondos.png (-1 si no tiene).
     */
    public record Cosa(String id, int kind, int price, String icon, int sprite, int hunger, int happy, int energy) {
    }

    public static final List<Cosa> COSAS = List.of(
            // comida (se compra por pieza; queda en el refri)
            new Cosa("manzana", FOOD, 5, "minecraft:apple", -1, 20, 2, 0),
            new Cosa("bayas", FOOD, 6, "minecraft:sweet_berries", -1, 10, 4, 6),
            new Cosa("galleta", FOOD, 8, "minecraft:cookie", -1, 12, 10, 0),
            new Cosa("pan", FOOD, 10, "minecraft:bread", -1, 30, 2, 0),
            new Cosa("pescado", FOOD, 14, "minecraft:cooked_cod", -1, 35, 6, 0),
            new Cosa("miel", FOOD, 18, "minecraft:honey_bottle", -1, 20, 10, 15),
            new Cosa("pay", FOOD, 20, "minecraft:pumpkin_pie", -1, 40, 12, 0),
            new Cosa("zanahoria", FOOD, 25, "minecraft:golden_carrot", -1, 40, 8, 12),
            new Cosa("pastel", FOOD, 30, "minecraft:cake", -1, 50, 25, 0),
            // juguetes (se compran una vez; jugar alegra más mientras más tenga)
            new Cosa("pluma", TOY, 15, "minecraft:feather", -1, 0, 0, 0),
            new Cosa("pelota", TOY, 25, "minecraft:slime_ball", -1, 0, 0, 0),
            new Cosa("disco", TOY, 60, "minecraft:music_disc_cat", -1, 0, 0, 0),
            // ropa (sprite = número de prenda)
            new Cosa("flor", HAT, 20, "", 3, 0, 0, 0),
            new Cosa("mono", HAT, 25, "", 5, 0, 0, 0),
            new Cosa("gorra", HAT, 30, "", 0, 0, 0, 0),
            new Cosa("gorro", HAT, 40, "", 4, 0, 0, 0),
            new Cosa("vaquero", HAT, 60, "", 7, 0, 0, 0),
            new Cosa("audifonos", HAT, 70, "", 6, 0, 0, 0),
            new Cosa("mago", HAT, 90, "", 2, 0, 0, 0),
            new Cosa("corona", HAT, 150, "", 1, 0, 0, 0),
            new Cosa("corbata", BODY, 30, "", 11, 0, 0, 0),
            new Cosa("bufanda", BODY, 35, "", 8, 0, 0, 0),
            new Cosa("mochila", BODY, 50, "", 10, 0, 0, 0),
            new Cosa("capa", BODY, 110, "", 9, 0, 0, 0),
            new Cosa("bigote", FACE, 25, "", 14, 0, 0, 0),
            new Cosa("lentes", FACE, 35, "", 12, 0, 0, 0),
            new Cosa("lentes_sol", FACE, 55, "", 13, 0, 0, 0),
            new Cosa("monoculo", FACE, 80, "", 15, 0, 0, 0),
            // fondos del cuarto (sprite = número de fondo)
            new Cosa("cuarto", BG, 0, "", 0, 0, 0, 0),
            new Cosa("pradera", BG, 40, "", 1, 0, 0, 0),
            new Cosa("playa", BG, 60, "", 2, 0, 0, 0),
            new Cosa("cueva", BG, 60, "", 3, 0, 0, 0),
            new Cosa("nieve", BG, 70, "", 4, 0, 0, 0),
            new Cosa("nether", BG, 100, "", 5, 0, 0, 0),
            new Cosa("espacio", BG, 150, "", 6, 0, 0, 0));

    public static Cosa get(String id) {
        for (Cosa c : COSAS) {
            if (c.id().equals(id)) {
                return c;
            }
        }
        return null;
    }

    /** Tipos de misión: lo que cuenta, cuánto pide para un jugador, cuántas monedas da y el objeto que la dibuja. */
    public record Tipo(String id, int goal, int coins, String icon) {
    }

    public static final List<Tipo> MISIONES = List.of(
            new Tipo("talar", 10, 25, "minecraft:oak_log"),
            new Tipo("minar", 32, 25, "minecraft:cobblestone"),
            new Tipo("pescar", 3, 30, "minecraft:fishing_rod"),
            new Tipo("cazar", 5, 30, "minecraft:iron_sword"),
            new Tipo("sembrar", 12, 20, "minecraft:wheat_seeds"),
            new Tipo("caminar", 600, 20, "minecraft:leather_boots"),
            new Tipo("dormir", 1, 15, "minecraft:red_bed"),
            new Tipo("criar", 2, 25, "minecraft:wheat"),
            new Tipo("comer", 5, 15, "minecraft:cooked_beef"),
            new Tipo("cuidar", 3, 15, "minecraft:cookie"));

    public static Tipo tipo(String id) {
        for (Tipo t : MISIONES) {
            if (t.id().equals(id)) {
                return t;
            }
        }
        return null;
    }

    /** Lo que el equipo hace más, en orden (la marca que le sale al adulto); igual que ESTILOS en mascota.py. */
    public static final String[] ESTILOS = {"talar", "minar", "pescar", "cazar", "sembrar", "caminar"};

    /** Colores de la mascota (igual que COLORS en mascota.py). */
    public static final int COLORS = 8;

    private Catalogo() {
    }
}
