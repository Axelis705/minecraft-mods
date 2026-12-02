package com.autoscoleccion.game;

import com.autoscoleccion.T;
/** Un cochecito de la colección: número (1-30), id de objeto, nombre, línea (caja donde aparece por primera vez), rareza y forma. */
public final class CarDef {
    public final int number;
    public final String id;
    public final String name;
    /** Línea: 0 = Ruta Urbana, 1 = Pista Nocturna, 2 = Leyendas del Circuito. */
    public final int line;
    public final Rarity rarity;
    public final String blurb;
    public final CarStyle style;

    public CarDef(int number, String id, String name, int line, Rarity rarity, String blurb, CarStyle style) {
        this.number = number;
        this.id = id;
        this.name = name;
        this.line = line;
        this.rarity = rarity;
        this.blurb = blurb;
        this.style = style;
    }

    /** El nombre en el idioma del jugador (el del objeto). */
    public net.minecraft.network.chat.MutableComponent nameC() {
        return net.minecraft.network.chat.Component.translatable("item.autos_coleccion.auto_" + id);
    }

    /** El nombre ya traducido (solo en el cliente). */
    public String title() {
        return nameC().getString();
    }

    /** La descripción ya traducida (solo en el cliente). */
    public String info() {
        return com.autoscoleccion.T.s("car." + id);
    }

    /** Índice (0-29) dentro de la colección. */
    public int index() {
        return number - 1;
    }
}
