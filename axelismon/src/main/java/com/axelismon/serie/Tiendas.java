package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.axelismon.MapaIsla;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Lo que venden los tenderos que trae la isla: en la zona 1, de Poké Balls solo la normal, y ahí mismo el celular y los aparatos para buscar Pokémon. */
public final class Tiendas {
    private Tiendas() {
    }

    static void registrar() {
        ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
            if (w.dimension() == Level.OVERWORLD && Datos.get().cupulas.containsKey("zona2") && MapaIsla.zona(e.getBlockX(), e.getBlockZ()) == 1
                    && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("cobbledollars:cobble_merchant")) {
                w.getServer().execute(() -> revisar(e));
            }
        });
    }

    static boolean revisar(Entity e) {
        CompoundTag t = e.saveWithoutId(new CompoundTag());
        int n = filtrar(t);
        boolean tec = tecnologia(t);
        if (n > 0 || tec) {
            e.load(t);
            Axelismon.LOG.info("[Axelismon] Tienda de la zona 1: se quitaron {} Poké Balls especiales{}", n, tec ? " y se puso la tecnología" : "");
        }
        return n > 0 || tec;
    }

    /**
     * El celular y los aparatos para buscar Pokémon, en una categoría nueva de la tienda que vende Poké Balls. Se copia la forma de lo que ya vende, para
     * escribirlo como lo escribe CobbleDollars. Si cambian los precios en la config, se vuelve a hacer. Devuelve si cambió algo.
     */
    public static boolean tecnologia(CompoundTag t) {
        ListTag cat = t.getCompound("CobbleDollars").getCompound("Shop").getList("shop", Tag.TAG_COMPOUND);
        CompoundTag molde = null;
        CompoundTag nombre = null;
        CompoundTag vieja = null;
        for (Tag c : cat) {
            CompoundTag q = (CompoundTag) c;
            if (q.getString("name").equals(TECNOLOGIA)) {
                vieja = q;
                continue;
            }
            for (Tag o : q.getList("offers", Tag.TAG_COMPOUND)) {
                if (((CompoundTag) o).getString("item").equals("cobblemon:poke_ball")) {
                    molde = (CompoundTag) o;
                    nombre = q;
                }
            }
        }
        if (molde == null) {
            return false;
        }
        ListTag ofertas = new ListTag();
        for (String k : ORDEN) {
            int precio = com.axelismon.Config.actual.tecnologia.getOrDefault(k, 0);
            if (precio > 0 && BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(k))) {
                CompoundTag o = molde.copy();
                o.putString("item", k);
                switch (o.get("price")) {
                    case net.minecraft.nbt.StringTag s -> o.putString("price", String.valueOf(precio));
                    case net.minecraft.nbt.LongTag s -> o.putLong("price", precio);
                    case null, default -> o.putInt("price", precio);
                }
                ofertas.add(o);
            }
        }
        if (ofertas.isEmpty() || vieja != null && vieja.getList("offers", Tag.TAG_COMPOUND).equals(ofertas)) {
            return false;
        }
        if (vieja != null) {
            vieja.put("offers", ofertas);
            return true;
        }
        CompoundTag nueva = nombre.copy();
        nueva.putString("name", TECNOLOGIA);
        nueva.put("offers", ofertas);
        cat.add(nueva);
        return true;
    }

    private static final String TECNOLOGIA = "Tecnología";
    private static final java.util.List<String> ORDEN = java.util.List.of("celular:phone", "cobblenav:pokenav_item_base", "cobblenav:pokefinder_item_red");

    /** Quita de la tienda las Poké Balls que no son la normal. Devuelve cuántas quitó. */
    public static int filtrar(CompoundTag t) {
        int n = 0;
        for (Tag c : t.getCompound("CobbleDollars").getCompound("Shop").getList("shop", Tag.TAG_COMPOUND)) {
            ListTag l = ((CompoundTag) c).getList("offers", Tag.TAG_COMPOUND);
            for (int i = l.size() - 1; i >= 0; i--) {
                String k = l.getCompound(i).getString("item");
                if (k.endsWith("_ball") && !k.equals("cobblemon:poke_ball")) {
                    l.remove(i);
                    n++;
                }
            }
        }
        return n;
    }

    /** Las algas con las que Axel señaló el banco: x, y, z. */
    private static final int[][] ALGAS = {{118, 69, 1004}, {119, 69, 1004}, {120, 69, 1004}, {120, 69, 1005}, {120, 69, 1006}, {122, 69, 1006}, {122, 72, 1005},
            {123, 73, 1007}, {123, 74, 1007}, {124, 74, 1008}, {124, 75, 1009}, {124, 76, 1009}, {122, 78, 1011}};

    static void segundo(MinecraftServer s) {
        Datos d = Datos.get();
        if (d.sinAlgas || !d.cupulas.containsKey("zona2")) {
            return;
        }
        var w = s.overworld();
        for (int[] q : ALGAS) {
            if (w.getChunkSource().getChunkNow(q[0] >> 4, q[2] >> 4) == null) {
                return;
            }
        }
        for (int[] q : ALGAS) {
            BlockPos p = new BlockPos(q[0], q[1], q[2]);
            if (w.getBlockState(p).is(Blocks.DRIED_KELP_BLOCK)) {
                w.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
        }
        d.sinAlgas = true;
        Datos.cambio();
    }
}
