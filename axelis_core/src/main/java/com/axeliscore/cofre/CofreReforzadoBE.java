package com.axeliscore.cofre;

import com.axeliscore.block.CoreBlockEntity;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Ser;
import com.axeliscore.registry.CoreBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Una mitad (o un cofre sencillo) de cofre reforzado: guarda sus objetos, su nombre si se lo pusieron, su etiqueta (lo que más
 * guarda, que se ve en el frente) y cuántos lo tienen abierto (para la tapa). El tamaño sale del nivel de su placa; al subir de placa crece sin perder nada.
 */
public class CofreReforzadoBE extends CoreBlockEntity implements Contenedor {
    private NonNullList<ItemStack> objetos = NonNullList.create();
    /** Cuántos lo tienen abierto ahora (no se guarda con el mundo; se manda a los clientes para mover la tapa). */
    public int abiertos;
    /** El nombre que traía el cofre (de un yunque), o null. */
    public Component nombre;
    /** La etiqueta del frente: lo que más guarda esta mitad (vacío = sin etiqueta). Se actualiza al cerrarlo. */
    public ItemStack etiqueta = ItemStack.EMPTY;
    /** (Cliente) Cuánto está abierta la tapa (0 a 1) y cuándo se calculó por última vez. */
    public float tapa;
    public float tapaCuando = -1;

    public CofreReforzadoBE(BlockPos pos, BlockState state) {
        super(CoreBlocks.COFRE_REFORZADO_BE.get(), pos, state);
    }

    private NonNullList<ItemStack> lista() {
        int n = CofreReforzadoBlock.filas(getBlockState()) * 9;
        if (objetos.size() < n) {
            NonNullList<ItemStack> mas = NonNullList.withSize(n, ItemStack.EMPTY);
            for (int i = 0; i < objetos.size(); i++) {
                mas.set(i, objetos.get(i));
            }
            objetos = mas;
        }
        return objetos;
    }

    @Override
    public int getContainerSize() {
        return lista().size();
    }

    @Override
    public ItemStack getItem(int i) {
        NonNullList<ItemStack> l = lista();
        return i >= 0 && i < l.size() ? l.get(i) : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int i, ItemStack st) {
        NonNullList<ItemStack> l = lista();
        if (i >= 0 && i < l.size()) {
            l.set(i, st);
            setChanged();
        }
    }

    @Override
    public boolean stillValid(Player p) {
        return level != null && level.getBlockEntity(worldPosition) == this
                && p.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void alAbrir() {
        if (abiertos <= 0 && level != null) {
            level.playSound(null, worldPosition, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, level.getRandom().nextFloat() * 0.1F + 0.8F);
        }
        asomar(1);
    }

    @Override
    public void alCerrar() {
        asomar(-1);
        if (abiertos <= 0 && level != null) {
            level.playSound(null, worldPosition, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, level.getRandom().nextFloat() * 0.1F + 0.8F);
        }
    }

    /** Sube o baja la cuenta de quienes lo tienen abierto, sin sonido (la tapa se mueve sola en los clientes). */
    public void asomar(int cuanto) {
        abiertos = Math.max(0, abiertos + cuanto);
        if (abiertos == 0 && cuanto < 0) {
            etiquetar();
        }
        if (level != null && !level.isClientSide()) {
            BlockState st = getBlockState();
            level.sendBlockUpdated(worldPosition, st, st, 2);
        }
    }

    /** Decide la etiqueta: el objeto del que más hay aquí (si hay empate, el que está primero). Devuelve true si cambió. */
    public boolean etiquetar() {
        java.util.Map<net.minecraft.world.item.Item, Integer> cuenta = new java.util.LinkedHashMap<>();
        for (ItemStack st : lista()) {
            if (!st.isEmpty()) {
                cuenta.merge(st.getItem(), st.getCount(), Integer::sum);
            }
        }
        net.minecraft.world.item.Item mas = null;
        int n = 0;
        for (java.util.Map.Entry<net.minecraft.world.item.Item, Integer> e : cuenta.entrySet()) {
            if (e.getValue() > n) {
                n = e.getValue();
                mas = e.getKey();
            }
        }
        boolean igual = mas == null ? etiqueta.isEmpty() : !etiqueta.isEmpty() && etiqueta.getItem() == mas;
        if (igual) {
            return false;
        }
        etiqueta = mas == null ? ItemStack.EMPTY : new ItemStack(mas);
        setChanged();
        return true;
    }

    /** Lo rompió un jugador en creativo: solo cae lo que guarda (como con los cofres de Minecraft), no el cofre ni la placa. */
    public boolean sinPiezas;

    /**
     * Al quitar el bloque (romperlo, una explosión, un comando): cae lo que guarda, un cofre normal y su placa. Se hace aquí y no con
     * una tabla de botín para que nunca se pierda nada, pase lo que pase.
     */
    public void soltar(net.minecraft.world.level.Level l, BlockPos pos, BlockState state) {
        net.minecraft.world.Containers.dropContents(l, pos, this);
        if (!sinPiezas && state.getBlock() instanceof CofreReforzadoBlock) {
            double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
            net.minecraft.world.Containers.dropItemStack(l, x, y, z, new ItemStack(net.minecraft.world.item.Items.CHEST));
            net.minecraft.world.Containers.dropItemStack(l, x, y, z,
                    new ItemStack(com.axeliscore.registry.CoreItems.placa(state.getValue(CofreReforzadoBlock.NIVEL))));
        }
    }

    //#if MC >= 1.21.5
    //$$ @Override
    //$$ public void preRemoveSideEffects(BlockPos pos, BlockState state) {
    //$$     if (level != null) {
    //$$         soltar(level, pos, state);
    //$$     }
    //$$ }
    //#endif

    @Override
    protected void writeData(CompoundTag tag) {
        ListTag l = new ListTag();
        NonNullList<ItemStack> o = lista();
        for (int i = 0; i < o.size(); i++) {
            if (!o.get(i).isEmpty()) {
                CompoundTag t = new CompoundTag();
                t.putInt("espacio", i);
                t.put("objeto", Ser.item(o.get(i)));
                l.add(t);
            }
        }
        tag.put("objetos", l);
        if (nombre != null) {
            tag.put("nombre", Ser.text(nombre));
        }
        if (!etiqueta.isEmpty()) {
            tag.put("etiqueta", Ser.item(etiqueta));
        }
    }

    @Override
    protected void readData(CompoundTag tag) {
        if (Nbt.has(tag, "abiertos")) {
            // lo que llega a los clientes: la tapa y la etiqueta
            abiertos = Nbt.i(tag, "abiertos");
            etiqueta = Nbt.has(tag, "etiqueta") ? Ser.item(tag.get("etiqueta")) : ItemStack.EMPTY;
            return;
        }
        etiqueta = Nbt.has(tag, "etiqueta") ? Ser.item(tag.get("etiqueta")) : ItemStack.EMPTY;
        NonNullList<ItemStack> o = lista();
        for (int i = 0; i < o.size(); i++) {
            o.set(i, ItemStack.EMPTY);
        }
        ListTag l = Nbt.list(tag, "objetos");
        for (int k = 0; k < l.size(); k++) {
            CompoundTag t = Nbt.at(l, k);
            int i = Nbt.i(t, "espacio");
            if (i >= o.size()) {
                // se guardó con una placa más grande que la del bloque: no se pierde nada
                NonNullList<ItemStack> mas = NonNullList.withSize((i / 9 + 1) * 9, ItemStack.EMPTY);
                for (int j = 0; j < o.size(); j++) {
                    mas.set(j, o.get(j));
                }
                objetos = mas;
                o = mas;
            }
            if (i >= 0) {
                o.set(i, Ser.item(t.get("objeto")));
            }
        }
        nombre = Nbt.has(tag, "nombre") ? Ser.text(tag.get("nombre")) : null;
    }

    /** A los clientes no se les mandan los objetos (los ven al abrirlo): solo cuántos lo tienen abierto y la etiqueta. */
    @Override
    protected CompoundTag syncTag(CompoundTag full) {
        CompoundTag t = new CompoundTag();
        t.putInt("abiertos", abiertos);
        if (!etiqueta.isEmpty()) {
            t.put("etiqueta", Ser.item(etiqueta));
        }
        return t;
    }

    @Override
    protected AABB renderBox() {
        // un cofre doble se dibuja desde una mitad y ocupa la de al lado; la tapa abierta sube
        return new AABB(worldPosition.getX() - 1, worldPosition.getY(), worldPosition.getZ() - 1, worldPosition.getX() + 2, worldPosition.getY() + 2,
                worldPosition.getZ() + 2);
    }
}
