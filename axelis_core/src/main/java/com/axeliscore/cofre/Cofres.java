package com.axeliscore.cofre;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Actions;
import com.axeliscore.data.Config;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Mejoras para los cofres (Core 2.0, API 19): ordenar, guardar lo que el cofre ya tiene, sacar todo, guardar en los cofres
 * cercanos y bloquear espacios del inventario. Sirven en cofres, cofres dobles, barriles y cajas de shulker, sin cambiar ningún bloque.
 *
 * <p>Todo lo decide el servidor: el cliente solo dice qué botón apretó ({@link #ACCION}) y aquí se revisa el contenedor que ese
 * jugador tiene abierto de verdad. Nunca se crea ni se pierde un objeto: se mueven pilas completas entre casillas que lo permiten, y
 * si algo no cuadra no se toca nada.
 *
 * <p>Otros contenedores (los de un mod) pueden pedir los mismos botones con {@link #permitir}.
 */
public final class Cofres {
    /** La acción que manda el cliente: {@code que} = ordenar, ordenar_inv, guardar, guardar_todo, sacar, cercanos o candado (+ casilla). */
    public static final String ACCION = AxelisCore.MODID + ":cofre";
    /** Los datos de cada jugador (los espacios bloqueados): {@code ClientData.player(Cofres.DATOS)} en el cliente. */
    public static final String DATOS = AxelisCore.MODID + "_cofres";

    /** Lo que el servidor le cuenta al cliente de un cofre recorrible que tiene abierto: ventana, filas en total, las que ve y la primera. */
    public static final String VENTANA = AxelisCore.MODID + ":ventana";

    private static final List<Class<? extends AbstractContainerMenu>> EXTRA = new CopyOnWriteArrayList<>();
    private static final List<Cierre> CIERRES = new ArrayList<>();

    private Cofres() {
    }

    /** (Core) Al arrancar. */
    public static void init() {
        Actions.on(ACCION, Cofres::accion);
        PlayerStore.syncOnLogin(DATOS);
        AxelisCore.onServerTick(Cofres::tick);
    }

    /** Un mod pide los botones de cofre para su propio contenedor (todas sus casillas que no son del jugador se tratan como el cofre). */
    public static void permitir(Class<? extends AbstractContainerMenu> menu) {
        EXTRA.add(menu);
    }

    /** ¿Es un contenedor de guardar cosas (cofre, cofre doble, barril, cofre de ender, caja de shulker o uno que pidió un mod)? */
    public static boolean esAlmacen(AbstractContainerMenu m) {
        if (m instanceof ChestMenu || m instanceof ShulkerBoxMenu) {
            return true;
        }
        for (Class<? extends AbstractContainerMenu> c : EXTRA) {
            if (c.isInstance(m)) {
                return true;
            }
        }
        return false;
    }

    /** ¿Están prendidas las mejoras de cofres? ({@code cofres} en la configuración del Core). */
    public static boolean activo() {
        return Config.of(AxelisCore.MODID).bool("cofres", true, "Mejoras de los cofres: botones para ordenar, guardar y sacar, buscador y espacios bloqueados");
    }

    static int radio() {
        return Config.of(AxelisCore.MODID).num("cofres_radio", 6, 2, 8, "A cuántos bloques llega 'guardar en cofres cercanos'");
    }

    // ---- espacios bloqueados del inventario

    /** Los espacios del inventario (0 a 35) que el jugador bloqueó: un bit por espacio. */
    public static long candados(ServerPlayer p) {
        return Nbt.l(PlayerStore.of(p, DATOS), "candados");
    }

    public static boolean bloqueado(long candados, int espacio) {
        return espacio >= 0 && espacio < 36 && (candados >> espacio & 1L) != 0;
    }

    // ---- lo que pide el cliente

    private static void accion(ServerPlayer p, CompoundTag data) {
        if (!activo() || p.isSpectator() || !p.isAlive()) {
            return;
        }
        String que = Nbt.s(data, "que");
        switch (que) {
            case "ordenar" -> ordenar(p, false);
            case "ordenar_inv" -> ordenar(p, true);
            case "guardar" -> guardar(p, false);
            case "guardar_todo" -> guardar(p, true);
            case "sacar" -> sacar(p);
            case "cercanos" -> cercanos(p);
            case "fila" -> {
                Ventana v = ventana(p);
                if (v != null && v.ir(Nbt.i(data, "fila"))) {
                    // cambió todo lo que se ve: se manda completo de una vez
                    p.containerMenu.sendAllDataToRemote();
                    avisarVentana(p);
                }
            }
            case "candado" -> {
                int n = Nbt.i(data, "espacio");
                if (n >= 0 && n < 36) {
                    CompoundTag t = PlayerStore.of(p, DATOS);
                    t.putLong("candados", Nbt.l(t, "candados") ^ 1L << n);
                    PlayerStore.save(p, DATOS);
                }
            }
            default -> AxelisCore.LOGGER.warn("Cofres: acción desconocida '{}' de {}", que, p.getGameProfile().getName());
        }
    }

    // ---- cofres más grandes que la ventana (los reforzados): cada jugador recorre su vista

    /** La vista recorrible del cofre que el jugador tiene abierto, o null si no es de esos. */
    public static Ventana ventana(Player p) {
        return p.containerMenu instanceof ChestMenu cm && cm.getContainer() instanceof Ventana v ? v : null;
    }

    /** Le cuenta al cliente cómo va la vista del cofre que tiene abierto (para dibujar la barra y saber hasta dónde recorrer). */
    public static void avisarVentana(ServerPlayer p) {
        Ventana v = ventana(p);
        CompoundTag t = new CompoundTag();
        if (v != null) {
            t.putInt("id", p.containerMenu.containerId);
            t.putInt("filas", v.filas());
            t.putInt("vista", v.vista);
            t.putInt("fila", v.fila());
        }
        PlayerStore.Sync.toPlayer(p, VENTANA, t);
    }

    // ---- huecos: una casilla de un menú o un espacio de un contenedor, con las mismas preguntas

    /** Un lugar donde cabe una pila. */
    interface Hueco {
        ItemStack ver();

        void poner(ItemStack st);

        boolean acepta(ItemStack st);

        /** Cuántos de este objeto caben aquí como mucho. */
        int tope(ItemStack st);

        boolean seSaca(Player p);
    }

    private record DeMenu(Slot s) implements Hueco {
        @Override
        public ItemStack ver() {
            return s.getItem();
        }

        @Override
        public void poner(ItemStack st) {
            s.set(st);
        }

        @Override
        public boolean acepta(ItemStack st) {
            return s.mayPlace(st);
        }

        @Override
        public int tope(ItemStack st) {
            return s.getMaxStackSize(st);
        }

        @Override
        public boolean seSaca(Player p) {
            return s.mayPickup(p);
        }
    }

    private record DeContenedor(Container c, int i) implements Hueco {
        @Override
        public ItemStack ver() {
            return c.getItem(i);
        }

        @Override
        public void poner(ItemStack st) {
            c.setItem(i, st);
        }

        @Override
        public boolean acepta(ItemStack st) {
            return c.canPlaceItem(i, st);
        }

        @Override
        public int tope(ItemStack st) {
            return Math.min(c.getMaxStackSize(), st.getMaxStackSize());
        }

        @Override
        public boolean seSaca(Player p) {
            return true;
        }
    }

    /** Los espacios del contenedor abierto que NO son del jugador. */
    private static List<Hueco> delCofre(AbstractContainerMenu m, Player p) {
        List<Hueco> l = new ArrayList<>();
        // un cofre recorrible: cuenta el cofre completo, no solo las filas que se ven
        if (m instanceof ChestMenu cm && cm.getContainer() instanceof Ventana v) {
            for (int i = 0; i < v.base.getContainerSize(); i++) {
                l.add(new DeContenedor(v.base, i));
            }
            return l;
        }
        Inventory inv = p.getInventory();
        for (Slot s : m.slots) {
            if (s.container != inv) {
                l.add(new DeMenu(s));
            }
        }
        return l;
    }

    /** Los espacios del inventario del jugador sin bloquear: la parte de arriba (9 a 35) y, si se pide, después la barra (0 a 8). */
    private static List<Hueco> delJugador(ServerPlayer p, boolean conBarra) {
        Inventory inv = p.getInventory();
        long c = candados(p);
        List<Hueco> l = new ArrayList<>();
        for (int i = 9; i < 36; i++) {
            if (!bloqueado(c, i)) {
                l.add(new DeContenedor(inv, i));
            }
        }
        for (int i = 0; conBarra && i < 9; i++) {
            if (!bloqueado(c, i)) {
                l.add(new DeContenedor(inv, i));
            }
        }
        return l;
    }

    /** ¿Son el mismo objeto con los mismos datos (se pueden juntar en una pila)? */
    public static boolean iguales(ItemStack a, ItemStack b) {
        //#if MC >= 1.20.5
        //$$ return ItemStack.isSameItemSameComponents(a, b);
        //#else
        return ItemStack.isSameItemSameTags(a, b);
        //#endif
    }

    /**
     * Mete una pila en los huecos: primero completa las pilas iguales que ya hay y luego usa los vacíos. Devuelve lo que no cupo
     * (la pila que se pasa se va gastando).
     */
    static ItemStack meter(List<Hueco> destino, ItemStack st) {
        for (Hueco h : destino) {
            if (st.isEmpty()) {
                return ItemStack.EMPTY;
            }
            ItemStack hay = h.ver();
            if (hay.isEmpty() || !iguales(hay, st) || !h.acepta(st)) {
                continue;
            }
            int n = Math.min(h.tope(hay) - hay.getCount(), st.getCount());
            if (n > 0) {
                ItemStack mas = hay.copy();
                mas.grow(n);
                h.poner(mas);
                st.shrink(n);
            }
        }
        for (Hueco h : destino) {
            if (st.isEmpty()) {
                return ItemStack.EMPTY;
            }
            if (h.ver().isEmpty() && h.acepta(st)) {
                int n = Math.min(h.tope(st), st.getCount());
                if (n > 0) {
                    h.poner(st.split(n));
                }
            }
        }
        return st;
    }

    // ---- ordenar

    /** El orden: como salen los objetos en el juego (piedras con piedras, maderas con maderas...), y de un mismo objeto, primero el más nuevo. */
    static final Comparator<ItemStack> ORDEN = Comparator.<ItemStack>comparingInt(s -> BuiltInRegistries.ITEM.getId(s.getItem()))
            .thenComparingInt(ItemStack::getDamageValue)
            .thenComparing(s -> s.getHoverName().getString())
            .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed());

    /** Junta las pilas iguales y las deja en orden. Es solo cuentas: no toca ningún inventario. */
    static List<ItemStack> ordenadas(List<ItemStack> pilas) {
        List<ItemStack> juntas = new ArrayList<>();
        for (ItemStack st : pilas) {
            ItemStack resto = st.copy();
            for (ItemStack j : juntas) {
                if (resto.isEmpty()) {
                    break;
                }
                if (j.getCount() < j.getMaxStackSize() && iguales(j, resto)) {
                    int n = Math.min(j.getMaxStackSize() - j.getCount(), resto.getCount());
                    j.grow(n);
                    resto.shrink(n);
                }
            }
            if (!resto.isEmpty()) {
                juntas.add(resto);
            }
        }
        juntas.sort(ORDEN);
        return juntas;
    }

    private static void ordenar(ServerPlayer p, boolean inventario) {
        AbstractContainerMenu m = p.containerMenu;
        if (!inventario && !esAlmacen(m)) {
            return;
        }
        List<Hueco> todos = inventario ? delJugador(p, false) : delCofre(m, p);
        // solo se acomodan las casillas de las que se puede sacar; las demás se quedan como están
        List<Hueco> huecos = new ArrayList<>();
        List<ItemStack> pilas = new ArrayList<>();
        long antes = 0;
        for (Hueco h : todos) {
            ItemStack st = h.ver();
            if (!st.isEmpty() && !h.seSaca(p)) {
                continue;
            }
            huecos.add(h);
            if (!st.isEmpty()) {
                pilas.add(st);
                antes += st.getCount();
            }
        }
        List<ItemStack> orden = ordenadas(pilas);
        // primero se hace el plan completo; si algo no cabe o no cuadra, no se toca nada
        List<ItemStack> plan = new ArrayList<>();
        Iterator<ItemStack> it = orden.iterator();
        ItemStack sigue = it.hasNext() ? it.next() : ItemStack.EMPTY;
        long despues = 0;
        for (Hueco h : huecos) {
            if (sigue.isEmpty()) {
                plan.add(ItemStack.EMPTY);
                continue;
            }
            if (!h.acepta(sigue)) {
                return;
            }
            int n = Math.min(h.tope(sigue), sigue.getCount());
            if (n <= 0) {
                return;
            }
            ItemStack parte = sigue.split(n);
            plan.add(parte);
            despues += parte.getCount();
            if (sigue.isEmpty()) {
                sigue = it.hasNext() ? it.next() : ItemStack.EMPTY;
            }
        }
        if (!sigue.isEmpty() || it.hasNext() || antes != despues) {
            return;
        }
        for (int i = 0; i < huecos.size(); i++) {
            huecos.get(i).poner(plan.get(i));
        }
        m.broadcastChanges();
        p.inventoryMenu.broadcastChanges();
    }

    // ---- guardar y sacar con el cofre abierto

    /** ¿Se guarda solo? Lo que se apila; las herramientas, armaduras y demás cosas sueltas nunca se van sin que el jugador lo pida. */
    private static boolean seGuardaSolo(ItemStack st) {
        return st.getMaxStackSize() > 1;
    }

    private static Set<Item> tipos(List<Hueco> huecos) {
        Set<Item> s = new HashSet<>();
        for (Hueco h : huecos) {
            ItemStack st = h.ver();
            if (!st.isEmpty()) {
                s.add(st.getItem());
            }
        }
        return s;
    }

    /** Pasa del inventario al cofre abierto: lo que el cofre ya tiene, o todo. La barra de abajo y los espacios bloqueados no se tocan. */
    private static void guardar(ServerPlayer p, boolean todo) {
        AbstractContainerMenu m = p.containerMenu;
        if (!esAlmacen(m)) {
            return;
        }
        List<Hueco> cofre = delCofre(m, p);
        Set<Item> hay = tipos(cofre);
        for (Hueco h : delJugador(p, false)) {
            ItemStack st = h.ver();
            if (st.isEmpty() || !todo && (!hay.contains(st.getItem()) || !seGuardaSolo(st))) {
                continue;
            }
            h.poner(meter(cofre, st.copy()));
        }
        m.broadcastChanges();
    }

    /** Pasa todo lo del cofre abierto al inventario (lo que no quepa se queda en el cofre). */
    private static void sacar(ServerPlayer p) {
        AbstractContainerMenu m = p.containerMenu;
        if (!esAlmacen(m)) {
            return;
        }
        List<Hueco> mio = delJugador(p, true);
        for (Hueco h : delCofre(m, p)) {
            ItemStack st = h.ver();
            if (st.isEmpty() || !h.seSaca(p)) {
                continue;
            }
            h.poner(meter(mio, st.copy()));
        }
        m.broadcastChanges();
    }

    // ---- guardar en los cofres cercanos

    /** Un cofre al alcance: sus espacios, dónde está (para el efecto) y qué tan lejos. */
    private record Cerca(Container c, BlockPos pos, BlockState estado, double dist) {
    }

    /**
     * Reparte lo que se apila del inventario (sin la barra ni lo bloqueado) entre los cofres, barriles y cajas de shulker cercanos que
     * ya tengan ese objeto, del más cercano al más lejano. No abre cofres de botín sin tocar, ni los que el jugador no podría abrir.
     */
    private static void cercanos(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) {
            return;
        }
        int r = radio();
        BlockPos centro = p.blockPosition();
        List<Cerca> cerca = new ArrayList<>();
        Set<BlockPos> vistos = new HashSet<>();
        for (BlockPos q : BlockPos.betweenClosed(centro.offset(-r, -r, -r), centro.offset(r, r, r))) {
            if (vistos.contains(q) || !level.isLoaded(q)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(q);
            if (be == null) {
                continue;
            }
            BlockPos pos = q.immutable();
            Container c = contenedor(level, pos, be, vistos);
            if (c != null && c.stillValid(p)) {
                cerca.add(new Cerca(c, pos, be.getBlockState(), pos.distSqr(centro)));
            }
        }
        cerca.sort(Comparator.comparingDouble(Cerca::dist));
        List<Hueco> mios = delJugador(p, false);
        int objetos = 0, cofres = 0;
        for (Cerca k : cerca) {
            List<Hueco> huecos = new ArrayList<>();
            for (int i = 0; i < k.c.getContainerSize(); i++) {
                huecos.add(new DeContenedor(k.c, i));
            }
            Set<Item> hay = tipos(huecos);
            boolean pregunto = false;
            int aqui = 0;
            for (Hueco h : mios) {
                ItemStack st = h.ver();
                if (st.isEmpty() || !seGuardaSolo(st) || !hay.contains(st.getItem())) {
                    continue;
                }
                // se pregunta una sola vez, y solo si de verdad se va a guardar algo aquí: los mods de protección lo pueden negar
                if (!pregunto) {
                    pregunto = true;
                    if (!sePuedeAbrir(p, k.pos, level.getBlockEntity(k.pos))) {
                        break;
                    }
                }
                int tenia = st.getCount();
                ItemStack resto = meter(huecos, st.copy());
                if (resto.getCount() != tenia) {
                    h.poner(resto);
                    aqui += tenia - resto.getCount();
                }
            }
            if (aqui > 0) {
                k.c.setChanged();
                objetos += aqui;
                cofres++;
                celebrar(level, k);
            }
        }
        p.inventoryMenu.broadcastChanges();
        p.containerMenu.broadcastChanges();
        if (objetos > 0) {
            Plat.msg(p, Component.translatable(cofres == 1 ? "axelis_core.cofres.guardado_uno" : "axelis_core.cofres.guardado", objetos, cofres), true);
        } else {
            Plat.msg(p, Component.translatable(cerca.isEmpty() ? "axelis_core.cofres.sin_cofres" : "axelis_core.cofres.nada"), true);
        }
    }

    /** El contenedor de un bloque si es de guardar cosas (un cofre doble sale completo y una sola vez); null si no cuenta. */
    private static Container contenedor(ServerLevel level, BlockPos pos, BlockEntity be, Set<BlockPos> vistos) {
        if (be instanceof ChestBlockEntity) {
            BlockState st = be.getBlockState();
            if (!(st.getBlock() instanceof ChestBlock cb)) {
                return null;
            }
            if (st.hasProperty(ChestBlock.TYPE) && st.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockPos otra = pos.relative(ChestBlock.getConnectedDirection(st));
                vistos.add(otra);
                if (conBotin(level.getBlockEntity(otra))) {
                    return null;
                }
            }
            // null si el cofre está tapado (un bloque encima o un gato): tampoco se puede abrir a mano
            return conBotin(be) ? null : ChestBlock.getContainer(cb, st, level, pos, false);
        }
        if (be instanceof CofreReforzadoBE) {
            BlockPos otra = CofreReforzadoBlock.otra(level, pos, be.getBlockState());
            if (otra != null) {
                vistos.add(otra);
            }
            return CofreReforzadoBlock.contenedor(level, pos);
        }
        if (be instanceof BarrelBlockEntity || be instanceof ShulkerBoxBlockEntity) {
            return conBotin(be) ? null : (Container) be;
        }
        return null;
    }

    /** ¿Es un cofre de botín que nadie ha abierto? Esos no se tocan: su contenido se crea cuando alguien lo abre. */
    private static boolean conBotin(BlockEntity be) {
        if (!(be instanceof RandomizableContainerBlockEntity r)) {
            return false;
        }
        //#if MC >= 1.21
        //$$ return r.getLootTable() != null;
        //#else
        return r.saveWithoutMetadata().contains("LootTable");
        //#endif
    }

    /** ¿Este jugador podría abrir este cofre a mano? (candado del cofre y mods que protegen terrenos). */
    private static boolean sePuedeAbrir(ServerPlayer p, BlockPos pos, BlockEntity be) {
        if (be instanceof BaseContainerBlockEntity b && !b.canOpen(p)) {
            return false;
        }
        try {
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            PlayerInteractEvent.RightClickBlock e = new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pos, hit);
            //#if MC >= 26.1
            //$$ return !PlayerInteractEvent.RightClickBlock.BUS.post(e);
            //#else
            return !net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(e);
            //#endif
        } catch (RuntimeException ex) {
            AxelisCore.LOGGER.warn("Cofres: no se pudo preguntar si {} puede abrir el cofre de {}", p.getGameProfile().getName(), pos, ex);
            return false;
        }
    }

    // ---- el efecto: el cofre que recibió algo se abre un momento, suena y suelta chispas verdes

    private record Cierre(ServerLevel level, BlockPos pos, long cuando) {
    }

    private static void celebrar(ServerLevel level, Cerca k) {
        BlockPos pos = k.pos;
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.3, 0.15, 0.3, 0.0);
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.35F, 1.3F + level.getRandom().nextFloat() * 0.3F);
        BlockState st = level.getBlockState(pos);
        if (level.getBlockEntity(pos) instanceof CofreReforzadoBE be) {
            be.asomar(1);
            CIERRES.add(new Cierre(level, pos, level.getGameTime() + 12));
        } else if (st.getBlock() instanceof ChestBlock) {
            if (ChestBlockEntity.getOpenCount(level, pos) == 0) {
                level.blockEvent(pos, st.getBlock(), 1, 1);
                CIERRES.add(new Cierre(level, pos, level.getGameTime() + 12));
            }
        } else if (st.getBlock() instanceof BarrelBlock && st.hasProperty(BarrelBlock.OPEN) && !st.getValue(BarrelBlock.OPEN)) {
            level.setBlock(pos, st.setValue(BarrelBlock.OPEN, true), 3);
            CIERRES.add(new Cierre(level, pos, level.getGameTime() + 12));
        }
    }

    private static void tick(MinecraftServer s) {
        if (CIERRES.isEmpty()) {
            return;
        }
        for (Iterator<Cierre> it = CIERRES.iterator(); it.hasNext(); ) {
            Cierre c = it.next();
            if (c.level.getGameTime() < c.cuando) {
                continue;
            }
            it.remove();
            if (c.level.getServer() != s || !c.level.isLoaded(c.pos)) {
                continue;
            }
            BlockState st = c.level.getBlockState(c.pos);
            if (c.level.getBlockEntity(c.pos) instanceof CofreReforzadoBE be) {
                be.asomar(-1);
            } else if (st.getBlock() instanceof ChestBlock) {
                // si alguien lo abrió mientras tanto, se queda abierto
                if (ChestBlockEntity.getOpenCount(c.level, c.pos) == 0) {
                    c.level.blockEvent(c.pos, st.getBlock(), 1, 0);
                }
            } else if (st.getBlock() instanceof BarrelBlock && st.hasProperty(BarrelBlock.OPEN) && st.getValue(BarrelBlock.OPEN)
                    && !alguienLoTieneAbierto(c.level, c.pos)) {
                c.level.setBlock(c.pos, st.setValue(BarrelBlock.OPEN, false), 3);
            }
        }
    }

    private static boolean alguienLoTieneAbierto(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        for (ServerPlayer q : level.players()) {
            if (q.containerMenu instanceof ChestMenu cm && cm.getContainer() == be) {
                return true;
            }
        }
        return false;
    }
}
