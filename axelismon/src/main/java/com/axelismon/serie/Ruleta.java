package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.axelismon.Banco;
import com.axelismon.Config;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** La ruleta diaria: un giro gratis al día. El premio se decide y se anota antes de girar: cerrar la ventana no lo cambia ni lo pierde. */
public final class Ruleta {
    private Ruleta() {
    }

    /** Un premio de la config: dinero (si es mayor a 0) o un objeto. */
    public static final class Premio {
        public String nombre = "";
        public String objeto = "minecraft:sunflower";
        public int cantidad = 1;
        public long dinero;
        public int peso = 1;

        public Premio() {
        }

        public Premio(String nombre, String objeto, int cantidad, long dinero, int peso) {
            this.nombre = nombre;
            this.objeto = objeto;
            this.cantidad = cantidad;
            this.dinero = dinero;
            this.peso = peso;
        }
    }

    private static final class Giro {
        final SimpleContainer caja = new SimpleContainer(27);
        final List<Premio> tira = new ArrayList<>();
        Premio premio;
        int paso;
        int espera;
    }

    private static final int PASOS = 34;
    private static final Map<UUID, Giro> GIROS = new HashMap<>();

    private static final class Menu extends ChestMenu {
        Menu(int id, Inventory inv, SimpleContainer c) {
            super(MenuType.GENERIC_9x3, id, inv, c, 3);
        }

        @Override
        public void clicked(int casilla, int boton, ClickType tipo, Player p) {
            // nada se puede tomar ni mover
        }

        @Override
        public ItemStack quickMoveStack(Player p, int i) {
            return ItemStack.EMPTY;
        }
    }

    private static ItemStack dibujo(Premio p) {
        ResourceLocation id = ResourceLocation.tryParse(p.objeto);
        Item it = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        ItemStack s = new ItemStack(it == Items.AIR ? Items.SUNFLOWER : it, Math.max(1, Math.min(64, p.cantidad)));
        s.set(DataComponents.CUSTOM_NAME, Component.literal(p.dinero > 0 ? Config.formatear(p.dinero) : p.nombre)
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GOLD)));
        return s;
    }

    private static Premio azar(ServerPlayer p) {
        List<Premio> l = Config.actual.ruletaPremios;
        int total = l.stream().mapToInt(x -> Math.max(0, x.peso)).sum();
        int r = total > 0 ? p.getRandom().nextInt(total) : 0;
        for (Premio x : l) {
            r -= Math.max(0, x.peso);
            if (r < 0) {
                return x;
            }
        }
        return l.get(0);
    }

    public static int girar(ServerPlayer p) {
        if (GIROS.containsKey(p.getUUID()) || Config.actual.ruletaPremios.isEmpty()) {
            return 0;
        }
        Datos.Jugador j = Datos.jugador(p.getUUID());
        String hoy = Serie.hoy().toString();
        if (!hoy.equals(j.ultimoGiro)) {
            j.ultimoGiro = hoy;
        } else if (j.girosExtra > 0) {
            j.girosExtra--;
        } else {
            p.sendSystemMessage(Component.literal("Ya giraste hoy. Vuelve mañana desde las " + Config.actual.horaCambio + ":00.").withStyle(ChatFormatting.RED));
            return 0;
        }
        Datos.cambio();
        Giro g = new Giro();
        for (int i = 0; i < PASOS + 9; i++) {
            g.tira.add(azar(p));
        }
        // la casilla de en medio (la 5.ª) al terminar es la número PASOS + 4
        g.premio = g.tira.get(PASOS + 4);
        j.pendiente = g.premio;
        Datos.guardar(true);
        pintar(g);
        GIROS.put(p.getUUID(), g);
        p.openMenu(new SimpleMenuProvider((id, inv, x) -> new Menu(id, inv, g.caja), Component.literal("Ruleta diaria")));
        return 1;
    }

    /** Entrega el premio anotado, si hay (al terminar el giro, o al volver a entrar si se salió a la mitad). */
    static void entregar(ServerPlayer p) {
        Datos.Jugador j = Datos.jugador(p.getUUID());
        Premio x = j.pendiente;
        if (x == null) {
            return;
        }
        j.pendiente = null;
        Datos.guardar(true);
        if (x.dinero > 0) {
            Banco.depositar(p.getUUID(), x.dinero);
        } else {
            ItemStack s = dibujo(x);
            s.remove(DataComponents.CUSTOM_NAME);
            if (!p.getInventory().add(s) || !s.isEmpty()) {
                p.drop(s, false);
            }
        }
        Axelismon.LOG.info("[Axelismon] Ruleta: {} ganó {}", p.getGameProfile().getName(), x.dinero > 0 ? x.dinero : x.nombre);
    }

    private static void pintar(Giro g) {
        ItemStack marco = new ItemStack(Items.PURPLE_STAINED_GLASS_PANE);
        marco.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
        ItemStack flecha = new ItemStack(Items.YELLOW_STAINED_GLASS_PANE);
        flecha.set(DataComponents.CUSTOM_NAME, Component.literal("Tu premio").withStyle(ChatFormatting.YELLOW));
        for (int i = 0; i < 9; i++) {
            g.caja.setItem(i, (i == 4 ? flecha : marco).copy());
            g.caja.setItem(18 + i, (i == 4 ? flecha : marco).copy());
            g.caja.setItem(9 + i, dibujo(g.tira.get(g.paso + i)));
        }
    }

    static void tick(MinecraftServer s) {
        for (Iterator<Map.Entry<UUID, Giro>> it = GIROS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Giro> e = it.next();
            Giro g = e.getValue();
            if (g.espera-- > 0) {
                continue;
            }
            ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            if (g.paso < PASOS) {
                g.paso++;
                pintar(g);
                p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.MASTER, 0.5f, 1f + g.paso / 40f);
                // empieza rápido y frena
                g.espera = g.paso < 18 ? 0 : g.paso < 26 ? 2 : g.paso < 31 ? 5 : 9;
                continue;
            }
            it.remove();
            entregar(p);
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.8f, 1.2f);
            p.sendSystemMessage(Component.literal("¡Ganaste ").withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal(g.premio.dinero > 0 ? Config.formatear(g.premio.dinero) : g.premio.nombre).withStyle(ChatFormatting.GOLD))
                    .append(Component.literal(" en la ruleta!").withStyle(ChatFormatting.YELLOW)));
        }
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("ruleta").executes(c -> girar(c.getSource().getPlayerOrException()))
                .then(Commands.literal("dar").requires(x -> x.hasPermission(2))
                        .then(Commands.argument("jugadores", EntityArgument.players())
                                .then(Commands.argument("giros", IntegerArgumentType.integer(1, 100)).executes(c -> {
                                    int n = IntegerArgumentType.getInteger(c, "giros");
                                    var l = EntityArgument.getPlayers(c, "jugadores");
                                    for (ServerPlayer p : l) {
                                        Datos.jugador(p.getUUID()).girosExtra += n;
                                        p.sendSystemMessage(Component.literal("Te regalaron " + n + " giro(s) de ruleta. Usa /ruleta").withStyle(ChatFormatting.GREEN));
                                    }
                                    Datos.cambio();
                                    return l.size();
                                }))))
                .then(Commands.literal("abrir").requires(x -> x.hasPermission(2))
                        .then(Commands.argument("jugador", EntityArgument.player()).executes(c -> girar(EntityArgument.getPlayer(c, "jugador"))))));
    }
}
