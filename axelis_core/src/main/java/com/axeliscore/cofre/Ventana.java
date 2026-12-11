package com.axeliscore.cofre;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Lo que un jugador ve de un cofre más grande que la ventana de cofres de Minecraft (6 filas): unas filas seguidas del cofre, que se
 * recorren. Así un cofre de 8 o 16 filas se abre con la ventana de siempre, y cada jugador recorre la suya sin mover la de otros.
 */
public final class Ventana implements Contenedor {
    /** El cofre completo. */
    public final Contenedor base;
    /** Cuántas filas se ven a la vez. */
    public final int vista;
    private int fila;

    public Ventana(Contenedor base, int vista) {
        this.base = base;
        this.vista = vista;
    }

    /** Las filas del cofre completo. */
    public int filas() {
        return (base.getContainerSize() + 8) / 9;
    }

    /** La primera fila que se ve. */
    public int fila() {
        return fila;
    }

    /** Recorre la vista a esa fila (se queda dentro del cofre). Devuelve true si cambió. */
    public boolean ir(int nueva) {
        int n = Math.max(0, Math.min(Math.max(0, filas() - vista), nueva));
        if (n == fila) {
            return false;
        }
        fila = n;
        return true;
    }

    private int real(int i) {
        return i + fila * 9;
    }

    @Override
    public int getContainerSize() {
        return vista * 9;
    }

    @Override
    public ItemStack getItem(int i) {
        int r = real(i);
        return r < base.getContainerSize() ? base.getItem(r) : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int i, ItemStack st) {
        int r = real(i);
        if (r < base.getContainerSize()) {
            base.setItem(r, st);
        }
    }

    @Override
    public boolean canPlaceItem(int i, ItemStack st) {
        int r = real(i);
        return r < base.getContainerSize() && base.canPlaceItem(r, st);
    }

    @Override
    public void setChanged() {
        base.setChanged();
    }

    @Override
    public boolean stillValid(Player p) {
        return base.stillValid(p);
    }

    @Override
    public void alAbrir() {
        base.alAbrir();
    }

    @Override
    public void alCerrar() {
        base.alCerrar();
    }
}
