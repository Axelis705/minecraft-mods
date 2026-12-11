package com.axeliscore.cofre;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Un contenedor de objetos con lo repetitivo ya hecho: quien lo usa solo dice cuántos espacios tiene, qué hay en cada uno y cómo se
 * pone ({@code getContainerSize}, {@code getItem}, {@code setItem}), y si quiere, qué pasa cuando alguien lo abre o lo cierra. Aquí
 * se conecta con la forma de cada versión (desde 26.x abrir y cerrar reciben a "quien usa el contenedor" y no al jugador).
 */
public interface Contenedor extends Container {
    /** Alguien lo abrió. */
    default void alAbrir() {
    }

    /** Alguien lo cerró. */
    default void alCerrar() {
    }

    //#if MC >= 26.1
    //$$ @Override
    //$$ default void startOpen(net.minecraft.world.entity.ContainerUser quien) {
    //$$     alAbrir();
    //$$ }
    //$$
    //$$ @Override
    //$$ default void stopOpen(net.minecraft.world.entity.ContainerUser quien) {
    //$$     alCerrar();
    //$$ }
    //#else
    @Override
    default void startOpen(Player quien) {
        alAbrir();
    }

    @Override
    default void stopOpen(Player quien) {
        alCerrar();
    }
    //#endif

    @Override
    default boolean isEmpty() {
        for (int i = 0; i < getContainerSize(); i++) {
            if (!getItem(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    default ItemStack removeItem(int i, int cuantos) {
        ItemStack st = getItem(i);
        if (st.isEmpty() || cuantos <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack parte = st.split(cuantos);
        if (st.isEmpty()) {
            setItem(i, ItemStack.EMPTY);
        }
        setChanged();
        return parte;
    }

    @Override
    default ItemStack removeItemNoUpdate(int i) {
        ItemStack st = getItem(i);
        setItem(i, ItemStack.EMPTY);
        return st;
    }

    @Override
    default void clearContent() {
        for (int i = 0; i < getContainerSize(); i++) {
            setItem(i, ItemStack.EMPTY);
        }
    }
}
