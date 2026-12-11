package com.axeliscore.cofre;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Las dos mitades de un cofre reforzado doble como un solo contenedor: primero los espacios de una y luego los de la otra. */
public final class Doble implements Contenedor {
    public final CofreReforzadoBE a, b;

    public Doble(CofreReforzadoBE a, CofreReforzadoBE b) {
        this.a = a;
        this.b = b;
    }

    @Override
    public int getContainerSize() {
        return a.getContainerSize() + b.getContainerSize();
    }

    @Override
    public ItemStack getItem(int i) {
        int n = a.getContainerSize();
        return i < n ? a.getItem(i) : b.getItem(i - n);
    }

    @Override
    public void setItem(int i, ItemStack st) {
        int n = a.getContainerSize();
        if (i < n) {
            a.setItem(i, st);
        } else {
            b.setItem(i - n, st);
        }
    }

    @Override
    public void setChanged() {
        a.setChanged();
        b.setChanged();
    }

    @Override
    public boolean stillValid(Player p) {
        return a.stillValid(p) && b.stillValid(p);
    }

    @Override
    public void alAbrir() {
        a.alAbrir();
        b.asomar(1);
    }

    @Override
    public void alCerrar() {
        a.alCerrar();
        b.asomar(-1);
    }
}
