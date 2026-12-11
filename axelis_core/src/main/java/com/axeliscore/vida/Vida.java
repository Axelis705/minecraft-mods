package com.axeliscore.vida;

import com.axeliscore.AxelisCore;
import com.axeliscore.cofre.Cofres;
import com.axeliscore.data.Actions;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calidad de vida para el jugador (Core 2.0.1, API 21), sin bloques ni objetos nuevos:
 * <ul>
 * <li><b>Relleno de la mano</b>: al gastar lo último que llevabas en la mano (el último bloque, la última comida) o romperse tu
 * herramienta, pasa a tu mano otro igual de tu inventario.</li>
 * <li><b>Aviso de herramienta</b>: un aviso corto cuando a lo que llevas en la mano le queda poco para romperse.</li>
 * <li><b>Dónde moriste</b>: al morir te dice las coordenadas en el chat.</li>
 * </ul>
 * Cada jugador las prende o apaga en sus ajustes (F8): su juego le manda al servidor lo que eligió ({@link #PREF}); mientras no
 * llegue nada, están prendidas. El acercamiento con tecla va solo en el cliente ({@code vida/client/VidaCliente}).
 */
public final class Vida {
    /** Lo que el cliente manda con sus preferencias: {@code relleno}, {@code aviso} y {@code muerte} (sí o no). */
    public static final String PREF = AxelisCore.MODID + ":vida";
    public static final String[] CLAVES = {"relleno", "aviso", "muerte"};

    /** Lo que había en una mano el tick pasado. */
    private record Mano(Item objeto, int cuantos, int usos, int espacio) {
    }

    private static final Map<UUID, boolean[]> PREFS = new ConcurrentHashMap<>();
    private static final Map<UUID, Mano[]> MANOS = new ConcurrentHashMap<>();
    /** La tecla de acercar la vista (la usa el cliente; se guarda aquí para no cargar clases del cliente en un servidor). */
    public static com.axeliscore.ui.Teclas.Tecla teclaAcercar;
    /** (Pruebas) Cuántos rellenos, avisos y mensajes de muerte se han dado. */
    public static int rellenos, avisos, muertes;

    private Vida() {
    }

    /** (Core) Al arrancar. */
    public static void init() {
        Actions.on(PREF, (p, data) -> {
            boolean[] v = new boolean[CLAVES.length];
            for (int i = 0; i < CLAVES.length; i++) {
                v[i] = !Nbt.has(data, CLAVES[i]) || Nbt.b(data, CLAVES[i]);
            }
            PREFS.put(p.getUUID(), v);
        });
        AxelisCore.onServerTick(Vida::tick);
    }

    /** ¿Este jugador tiene prendida esa comodidad? (0 relleno, 1 aviso, 2 muerte). */
    private static boolean quiere(ServerPlayer p, int cual) {
        boolean[] v = PREFS.get(p.getUUID());
        return v == null || v[cual];
    }

    private static int espacioElegido(Inventory inv) {
        //#if MC >= 1.21.5
        //$$ return inv.getSelectedSlot();
        //#else
        return inv.selected;
        //#endif
    }

    /** Cuántos usos le quedan a una herramienta (0 si no se gasta). */
    private static int usos(ItemStack st) {
        return st.isDamageableItem() ? st.getMaxDamage() - st.getDamageValue() : 0;
    }

    private static void tick(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            try {
                jugador(p);
            } catch (RuntimeException e) {
                AxelisCore.LOGGER.error("Axelis Core: falló la calidad de vida de {}", p.getGameProfile().getName(), e);
            }
        }
        if (MANOS.size() > s.getPlayerList().getPlayerCount() + 8) {
            MANOS.keySet().removeIf(u -> s.getPlayerList().getPlayer(u) == null);
        }
    }

    private static void jugador(ServerPlayer p) {
        Mano[] antes = MANOS.computeIfAbsent(p.getUUID(), u -> new Mano[2]);
        boolean libre = p.isAlive() && !p.isSpectator() && p.containerMenu == p.inventoryMenu;
        int elegido = espacioElegido(p.getInventory());
        for (int m = 0; m < 2; m++) {
            InteractionHand mano = m == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            ItemStack st = p.getItemInHand(mano);
            Mano a = antes[m];
            int espacio = m == 0 ? elegido : -1;
            if (libre && a != null && a.espacio == espacio) {
                // con F la cosa pasa a la otra mano: eso no es gastarla
                ItemStack otra = p.getItemInHand(m == 0 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                Mano otraAntes = antes[1 - m];
                boolean cambioDeMano = !otra.isEmpty() && otra.getItem() == a.objeto && (otraAntes == null || otraAntes.objeto != a.objeto);
                if (st.isEmpty() && quiere(p, 0) && seGasto(a) && !cambioDeMano) {
                    st = rellenar(p, mano, a.objeto);
                } else if (m == 0 && !st.isEmpty() && st.getItem() == a.objeto && quiere(p, 1)) {
                    avisar(p, st, a.usos);
                }
            }
            antes[m] = new Mano(st.getItem(), st.getCount(), usos(st), espacio);
        }
    }

    /**
     * ¿Lo de la mano se acabó usándolo? Quedaba uno solo (el último bloque, la última comida) o era una herramienta casi rota. Así no
     * se confunde con cambiar de espacio ni con guardar una pila completa en otro lado.
     */
    private static boolean seGasto(Mano a) {
        return a.cuantos == 1 && (a.usos == 0 || a.usos <= 3);
    }

    /** Pasa a la mano otro igual del inventario (de los 27 espacios de arriba, sin los bloqueados). Devuelve lo que quedó en la mano. */
    private static ItemStack rellenar(ServerPlayer p, InteractionHand mano, Item objeto) {
        Inventory inv = p.getInventory();
        long candados = Cofres.candados(p);
        for (int i = 9; i < 36; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && st.getItem() == objeto && !Cofres.bloqueado(candados, i)) {
                inv.setItem(i, ItemStack.EMPTY);
                p.setItemInHand(mano, st);
                p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.25F, 1.7F);
                rellenos++;
                return st;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Avisa una vez, justo cuando a la herramienta le queda la décima parte (o 12 usos, lo que sea menos). */
    private static void avisar(ServerPlayer p, ItemStack st, int usosAntes) {
        int quedan = usos(st);
        if (quedan <= 0) {
            return;
        }
        int poco = Math.max(2, Math.min(12, st.getMaxDamage() / 10));
        if (quedan <= poco && usosAntes > poco) {
            Plat.msg(p, Component.translatable("axelis_core.vida.aviso", st.getHoverName(), quedan).withStyle(ChatFormatting.GOLD), true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.35F, 0.6F);
            avisos++;
        }
    }

    /** (Core) Murió un jugador: le deja en el chat dónde fue. */
    public static void alMorir(ServerPlayer p) {
        if (!quiere(p, 2)) {
            return;
        }
        // "ResourceKey[minecraft:dimension / minecraft:the_nether]" -> "the_nether" (el nombre del mundo no se lee igual en todas las versiones)
        String d = String.valueOf(p.level().dimension());
        int a = Math.max(d.lastIndexOf('/'), d.lastIndexOf(' ')) + 1, b = d.lastIndexOf(']');
        String mundo = d.substring(Math.min(a, d.length()), b > a ? b : d.length()).trim();
        int dos = mundo.indexOf(':');
        boolean conocido = mundo.equals("minecraft:overworld") || mundo.equals("minecraft:the_nether") || mundo.equals("minecraft:the_end");
        Component donde = conocido ? Component.translatable("axelis_core.vida.mundo." + mundo.substring(dos + 1)) : Component.literal(mundo);
        Plat.msg(p, Component.translatable("axelis_core.vida.muerte", p.blockPosition().getX(), p.blockPosition().getY(), p.blockPosition().getZ(), donde)
                .withStyle(ChatFormatting.GRAY), false);
        muertes++;
    }

    /** Lo que el cliente manda al servidor con las preferencias del jugador. */
    public static CompoundTag paquete(boolean relleno, boolean aviso, boolean muerte) {
        CompoundTag t = new CompoundTag();
        t.putBoolean(CLAVES[0], relleno);
        t.putBoolean(CLAVES[1], aviso);
        t.putBoolean(CLAVES[2], muerte);
        return t;
    }
}
