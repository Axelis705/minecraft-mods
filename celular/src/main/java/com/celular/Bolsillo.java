package com.celular;

import com.celular.net.BolsilloNet;
import com.celular.plat.Ids;
import com.celular.plat.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * El bolsillo: un lugar del inventario que es solo para el celular (arriba del de la mano izquierda). Con el celular ahí, la K lo abre y
 * todo funciona igual, sin ocupar la barra ni la mochila. Se guarda con el jugador y no se pierde al morir.
 */
public final class Bolsillo {
    private static final String CLAVE = "celular_bolsillo", PERSISTE = "PlayerPersisted";
    /** Lo que trae cada jugador conectado (servidor). */
    private static final Map<UUID, ItemStack> DE = new HashMap<>();
    /** En el cliente: el mío. */
    public static ItemStack mio = ItemStack.EMPTY;

    private Bolsillo() {
    }

    public static boolean celular(ItemStack s) {
        return s.getItem() instanceof PhoneItem;
    }

    /** El celular del bolsillo de este jugador (vacío si no trae). En el cliente solo se sabe el mío. */
    public static ItemStack de(Player p) {
        if (p instanceof ServerPlayer sp) {
            return DE.computeIfAbsent(sp.getUUID(), k -> leer(sp));
        }
        return p.isLocalPlayer() ? mio : ItemStack.EMPTY;
    }

    public static void poner(ServerPlayer p, ItemStack s) {
        DE.put(p.getUUID(), s);
        CompoundTag d = datos(p), q = compuesto(d, PERSISTE);
        if (s.isEmpty()) {
            q.remove(CLAVE);
        } else {
            CompoundTag t = guardar(p, s);
            if (t != null) {
                q.put(CLAVE, t);
            }
        }
        d.put(PERSISTE, q);
        mandar(p);
    }

    /** Cambió algo del celular (la funda, por ejemplo): se guarda y se avisa. */
    public static void cambio(ServerPlayer p) {
        poner(p, de(p));
    }

    public static void mandar(ServerPlayer p) {
        Net.toPlayer(p, new BolsilloNet.Datos(de(p)));
    }

    public static void entrar(ServerPlayer p) {
        DE.remove(p.getUUID());
        mandar(p);
    }

    public static void salir(ServerPlayer p) {
        DE.remove(p.getUUID());
    }

    public static void clic(BolsilloNet.Pide m, ServerPlayer p) {
        if (p == null || p.isSpectator() || p.containerMenu != p.inventoryMenu) {
            return;
        }
        if (m.creativo) {
            //#if MC >= 26.1
            //$$ boolean crea = p.hasInfiniteMaterials();
            //#else
            boolean crea = p.getAbilities().instabuild;
            //#endif
            if (crea) {
                poner(p, crear(m.celular));
            }
            return;
        }
        ItemStack lleva = p.containerMenu.getCarried();
        if (lleva.isEmpty() || celular(lleva)) {
            ItemStack antes = de(p);
            if (celular(lleva)) {
                PhoneUse.put(lleva, 0);
            }
            poner(p, lleva);
            p.containerMenu.setCarried(antes);
            p.containerMenu.broadcastChanges();
        }
    }

    // ------------------------------------------------------------------ guardar

    /** Los datos del mod que se guardan con el jugador (en Fabric, una nota pegada al jugador que no se pierde al morir). */
    private static CompoundTag datos(ServerPlayer p) {
        //#if FABRIC
        //$$ return com.celular.fab.Guardado.de(p);
        //#else
        return p.getPersistentData();
        //#endif
    }

    private static CompoundTag compuesto(CompoundTag t, String k) {
        //#if MC >= 1.21.5
        //$$ return t.getCompoundOrEmpty(k);
        //#else
        return t.getCompound(k);
        //#endif
    }

    private static CompoundTag guardar(ServerPlayer p, ItemStack s) {
        //#if MC >= 1.20.5
        //$$ return ItemStack.CODEC.encodeStart(p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), s).result()
        //$$         .map(t -> (CompoundTag) t).orElse(null);
        //#else
        return s.save(new CompoundTag());
        //#endif
    }

    private static ItemStack leer(ServerPlayer p) {
        CompoundTag t = compuesto(compuesto(datos(p), PERSISTE), CLAVE);
        if (t.isEmpty()) {
            return ItemStack.EMPTY;
        }
        //#if MC >= 1.20.5
        //$$ ItemStack s = ItemStack.CODEC.parse(p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), t).result().orElse(ItemStack.EMPTY);
        //#else
        ItemStack s = ItemStack.of(t);
        //#endif
        return celular(s) ? s : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ por la red

    /** "celular:phone|funda|color|color" ("" = nada). */
    public static String texto(ItemStack s) {
        if (!celular(s)) {
            return "";
        }
        int[] c = Fundas.colores(s);
        return ForgeRegistries.ITEMS.getKey(s.getItem()) + "|" + Fundas.numero(s) / 100 + "|" + c[0] + "|" + c[1];
    }

    public static ItemStack crear(String t) {
        try {
            String[] q = t.split("\\|");
            if (q.length == 4 && q[0].startsWith("celular:")) {
                ItemStack s = new ItemStack(ForgeRegistries.ITEMS.getValue(Ids.rl("celular", q[0].substring(8))));
                if (celular(s)) {
                    int f = Integer.parseInt(q[1]);
                    if (f > 0) {
                        Fundas.poner(s, f, Integer.parseInt(q[2]), Integer.parseInt(q[3]));
                    }
                    return s;
                }
            }
        } catch (RuntimeException ignored) {
            // texto raro: como si no hubiera nada
        }
        return ItemStack.EMPTY;
    }
}
