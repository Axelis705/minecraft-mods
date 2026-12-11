package com.axeliscore.vida;

import com.axeliscore.AxelisCore;
import com.axeliscore.cofre.Cofres;
import com.axeliscore.data.Actions;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calidad de vida para el jugador (Core 2.0.1, API 21-22), sin bloques ni objetos nuevos:
 * <ul>
 * <li><b>Rellenar la mano</b>: al gastar lo último que llevabas en la mano (el último bloque, la última comida) o romperse tu
 * herramienta, pasa a tu mano otro igual de tu inventario.</li>
 * <li><b>Avisos</b>: cuando a tu herramienta o a una pieza de tu armadura le queda poco para romperse, y cuando el inventario se
 * llena.</li>
 * <li><b>Dónde moriste</b>: al morir te dice las coordenadas en el chat.</li>
 * <li><b>Brújula y reloj</b>: con una brújula en la mano ves tus coordenadas; con un reloj, el día y la hora.</li>
 * <li><b>Puertas dobles</b>: al abrir o cerrar una puerta, su pareja de al lado hace lo mismo.</li>
 * <li><b>Hojas que caen pronto</b>: al talar un árbol, sus hojas se deshacen en segundos (y sueltan lo de siempre).</li>
 * <li><b>Sentarse</b>: clic derecho con la mano vacía en una escalera o una losa para sentarte; Shift para levantarte.</li>
 * <li><b>Cosechar con clic</b>: clic derecho en un cultivo maduro lo cosecha y lo deja resembrado.</li>
 * <li><b>Mascotas a salvo</b>: no puedes lastimar sin querer a tus mascotas (agachado sí).</li>
 * <li><b>Tus cosas te esperan</b>: lo que sueltas al morir no desaparece en una hora, no se quema y brilla para encontrarlo.</li>
 * </ul>
 * Cada jugador las prende o apaga en sus ajustes (F8): su juego le manda al servidor lo que eligió ({@link #PREF}); mientras no
 * llegue nada, están prendidas. El acercamiento con tecla va solo en el cliente ({@code vida/client/VidaCliente}).
 */
public final class Vida {
    /** Lo que el cliente manda con sus preferencias: una clave por comodidad (sí o no). Las que falten cuentan como prendidas. */
    public static final String PREF = AxelisCore.MODID + ":vida";
    public static final String[] CLAVES = {"relleno", "aviso", "muerte", "brujula", "puertas", "hojas", "sentarse", "cosecha", "mascotas", "tumba", "losa",
            "soportes", "pisar", "atraves"};
    private static final int RELLENO = 0, AVISO = 1, MUERTE = 2, BRUJULA = 3, PUERTAS = 4, HOJAS = 5, SENTARSE = 6, COSECHA = 7, MASCOTAS = 8,
            TUMBA = 9, LOSA = 10, SOPORTES = 11, PISAR = 12, ATRAVES = 13;
    private static final EquipmentSlot[] ARMADURA = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Lo que había en una mano el tick pasado (y cuántos de eso llevaba el jugador en total). */
    private record Mano(Item objeto, int cuantos, int usos, int espacio, int total) {
    }

    /** Lo que se recuerda de un jugador de un tick a otro. */
    private static final class Estado {
        final Mano[] manos = new Mano[2];
        final int[] armadura = {-1, -1, -1, -1};
        boolean lleno, llenoVisto;
        /** Hasta este tick no se pisa lo que dice arriba de la barra (acaba de salir un aviso). */
        long calla;
    }

    /** Una puerta a la que le hicieron clic: en el tick siguiente, si cambió, su pareja la sigue. */
    private record Puerta(ServerLevel level, BlockPos pos, boolean abierta) {
    }

    /** Un árbol recién talado: alrededor de ahí, las hojas que ya no tocan tronco se deshacen pronto. */
    private static final class Tala {
        final ServerLevel level;
        final BlockPos centro;
        int edad, sinHojas;

        Tala(ServerLevel level, BlockPos centro) {
            this.level = level;
            this.centro = centro;
        }
    }

    private static final List<Tala> TALAS = new ArrayList<>();
    private static final Map<UUID, boolean[]> PREFS = new ConcurrentHashMap<>();
    private static final Map<UUID, Estado> ESTADOS = new ConcurrentHashMap<>();
    private static final List<Puerta> PUERTAS_PENDIENTES = new ArrayList<>();
    /** La tecla de acercar la vista (la usa el cliente; se guarda aquí para no cargar clases del cliente en un servidor). */
    public static com.axeliscore.ui.Teclas.Tecla teclaAcercar;
    /** (Pruebas) Cuántas veces ha pasado cada cosa. */
    public static int rellenos, avisos, muertes, llenos, brujulas, puertas, hojas, sentadas, cosechas, protegidas, guardadas, losas, poses, pisadas;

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
        AxelisCore.onBreak(Vida::alRomper);
        //#if MC >= 26.1
        //$$ PlayerInteractEvent.RightClickBlock.BUS.addListener(Vida::alClicBloque);
        //$$ PlayerInteractEvent.RightClickBlock.BUS.addListener(
        //$$         (java.util.function.Predicate<PlayerInteractEvent.RightClickBlock>) Vida::atravesLetrero);
        //$$ PlayerInteractEvent.EntityInteract.BUS.addListener(
        //$$         (java.util.function.Predicate<PlayerInteractEvent.EntityInteract>) e -> atravesMarco(e.getEntity(), e.getTarget(), e.getHand()));
        //$$ net.minecraftforge.event.level.BlockEvent.FarmlandTrampleEvent.BUS.addListener(
        //$$         (java.util.function.Predicate<net.minecraftforge.event.level.BlockEvent.FarmlandTrampleEvent>) e -> noPisa(e.getEntity()));
        //$$ PlayerInteractEvent.EntityInteractSpecific.BUS.addListener(
        //$$         (java.util.function.Predicate<PlayerInteractEvent.EntityInteractSpecific>) e -> posar(e.getEntity(), e.getTarget(), e.getHand()));
        //$$ net.minecraftforge.event.entity.living.LivingAttackEvent.BUS.addListener(
        //$$         (java.util.function.Predicate<net.minecraftforge.event.entity.living.LivingAttackEvent>) e -> protege(e.getEntity(), e.getSource()));
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Vida::alClicBloque);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (atravesLetrero(e)) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (atravesMarco(e.getEntity(), e.getTarget(), e.getHand())) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.BlockEvent.FarmlandTrampleEvent e) -> {
            if (noPisa(e.getEntity())) {
                e.setCanceled(true);
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> {
            if (posar(e.getEntity(), e.getTarget(), e.getHand())) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingAttackEvent e) -> {
            if (protege(e.getEntity(), e.getSource())) {
                e.setCanceled(true);
            }
        });
        //#endif
    }

    private static boolean quiere(ServerPlayer p, int cual) {
        boolean[] v = PREFS.get(p.getUUID());
        return v == null || cual >= v.length || v[cual];
    }

    private static int espacioElegido(Inventory inv) {
        //#if MC >= 1.21.5
        //$$ return inv.getSelectedSlot();
        //#else
        return inv.selected;
        //#endif
    }

    /** Cuántos usos le quedan a una herramienta o armadura (0 si no se gasta). */
    private static int usos(ItemStack st) {
        return st.isDamageableItem() ? st.getMaxDamage() - st.getDamageValue() : 0;
    }

    /** Cuántos de ese objeto lleva el jugador, contando lo que trae agarrado con el mouse. */
    private static int total(ServerPlayer p, Item objeto) {
        ItemStack mouse = p.containerMenu.getCarried();
        return p.getInventory().countItem(objeto) + (mouse.getItem() == objeto ? mouse.getCount() : 0);
    }

    private static void tick(MinecraftServer s) {
        puertasPendientes();
        talas();
        tumbas();
        losas();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            try {
                jugador(p, s.getTickCount());
            } catch (RuntimeException e) {
                AxelisCore.LOGGER.error("Axelis Core: falló la calidad de vida de {}", p.getGameProfile().getName(), e);
            }
        }
        if (ESTADOS.size() > s.getPlayerList().getPlayerCount() + 8) {
            ESTADOS.keySet().removeIf(u -> s.getPlayerList().getPlayer(u) == null);
        }
    }

    private static void jugador(ServerPlayer p, long ahora) {
        Estado e = ESTADOS.computeIfAbsent(p.getUUID(), u -> new Estado());
        boolean libre = p.isAlive() && !p.isSpectator() && p.containerMenu == p.inventoryMenu;
        int elegido = espacioElegido(p.getInventory());
        for (int m = 0; m < 2; m++) {
            InteractionHand mano = m == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            ItemStack st = p.getItemInHand(mano);
            Mano a = e.manos[m];
            int espacio = m == 0 ? elegido : -1;
            if (libre && a != null && a.espacio == espacio) {
                if (st.isEmpty() && quiere(p, RELLENO) && seGasto(a) && total(p, a.objeto) < a.total) {
                    st = rellenar(p, mano, a.objeto);
                } else if (m == 0 && !st.isEmpty() && st.getItem() == a.objeto && quiere(p, AVISO) && porRomperse(st, a.usos)) {
                    avisar(p, e, ahora, st);
                }
            }
            e.manos[m] = new Mano(st.getItem(), st.getCount(), usos(st), espacio, st.isEmpty() ? 0 : total(p, st.getItem()));
        }
        if (ahora % 10 != p.getId() % 10 || !p.isAlive() || p.isSpectator()) {
            return;
        }
        // dos veces por segundo: armadura, inventario lleno, brújula y reloj
        boolean avisos = quiere(p, AVISO);
        for (int i = 0; i < ARMADURA.length; i++) {
            ItemStack st = p.getItemBySlot(ARMADURA[i]);
            int u = st.isEmpty() ? -1 : usos(st);
            if (avisos && u > 0 && e.armadura[i] > 0 && porRomperse(st, e.armadura[i])) {
                avisar(p, e, ahora, st);
            }
            e.armadura[i] = u;
        }
        boolean lleno = p.getInventory().getFreeSlot() < 0 && !p.getAbilities().instabuild;
        if (lleno && !e.lleno && e.llenoVisto && avisos) {
            Plat.msg(p, Component.translatable("axelis_core.vida.lleno").withStyle(ChatFormatting.RED), true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 0.5F);
            e.calla = ahora + 50;
            llenos++;
        }
        e.lleno = lleno;
        e.llenoVisto = true;
        if (quiere(p, BRUJULA) && ahora >= e.calla) {
            brujulaYReloj(p);
        }
    }

    /**
     * ¿Lo de la mano se acabó usándolo? Quedaba uno solo (el último bloque, la última comida) o era una herramienta casi rota. Además
     * (se revisa aparte) el jugador tiene que llevar menos que antes: si solo lo movió a otro espacio o a la otra mano, no cuenta.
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

    /** ¿Acaba de llegar a "le queda poco"? (la décima parte de sus usos, 12 como mucho). Solo es cierto una vez por bajada. */
    private static boolean porRomperse(ItemStack st, int usosAntes) {
        int quedan = usos(st);
        int poco = Math.max(2, Math.min(12, st.getMaxDamage() / 10));
        return quedan > 0 && quedan <= poco && usosAntes > poco;
    }

    private static void avisar(ServerPlayer p, Estado e, long ahora, ItemStack st) {
        Plat.msg(p, Component.translatable("axelis_core.vida.aviso", st.getHoverName(), usos(st)).withStyle(ChatFormatting.GOLD), true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.35F, 0.6F);
        e.calla = ahora + 50;
        avisos++;
    }

    /** Con una brújula en la mano: coordenadas. Con un reloj: día y hora. Con los dos: todo. Arriba de la barra, mientras se lleven. */
    private static void brujulaYReloj(ServerPlayer p) {
        boolean brujula = false, reloj = false;
        for (InteractionHand h : InteractionHand.values()) {
            Item it = p.getItemInHand(h).getItem();
            brujula |= it == Items.COMPASS;
            reloj |= it == Items.CLOCK;
        }
        if (!brujula && !reloj) {
            return;
        }
        Component coords = Component.translatable("axelis_core.vida.coords", p.blockPosition().getX(), p.blockPosition().getY(), p.blockPosition().getZ());
        long t = Plat.dayTime(p.level());
        long delDia = ((t % 24000) + 24000) % 24000;
        Component hora = Component.translatable("axelis_core.vida.hora", t / 24000 + 1,
                String.format(java.util.Locale.ROOT, "%02d:%02d", (delDia / 1000 + 6) % 24, delDia % 1000 * 60 / 1000));
        Component c = brujula && reloj ? Component.translatable("axelis_core.vida.coords_hora", coords, hora) : brujula ? coords : hora;
        Plat.msg(p, c, true);
        brujulas++;
    }

    // ---- puertas dobles

    /** Un jugador hizo clic derecho en un bloque: si es una puerta que se abre a mano, se apunta para ver en el tick siguiente si cambió. */
    private static void alClicBloque(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockState st = level.getBlockState(e.getPos());
        if (e.getHand() == InteractionHand.MAIN_HAND && quiere(p, SENTARSE) && sentarse(p, level, e.getPos(), st)) {
            return;
        }
        if (e.getHand() == InteractionHand.MAIN_HAND && quiere(p, COSECHA) && cosechar(p, level, e.getPos().immutable(), st)) {
            return;
        }
        if (quiere(p, PUERTAS) && st.getBlock() instanceof DoorBlock d && d.type().canOpenByHand()) {
            BlockPos pos = e.getPos().immutable();
            for (Puerta q : PUERTAS_PENDIENTES) {
                if (q.level == level && q.pos.equals(pos)) {
                    return;
                }
            }
            PUERTAS_PENDIENTES.add(new Puerta(level, pos, st.getValue(DoorBlock.OPEN)));
        }
    }

    private static void puertasPendientes() {
        if (PUERTAS_PENDIENTES.isEmpty()) {
            return;
        }
        for (Iterator<Puerta> it = PUERTAS_PENDIENTES.iterator(); it.hasNext(); ) {
            Puerta q = it.next();
            it.remove();
            if (!q.level.isLoaded(q.pos)) {
                continue;
            }
            BlockState st = q.level.getBlockState(q.pos);
            if (!(st.getBlock() instanceof DoorBlock) || st.getValue(DoorBlock.OPEN) == q.abierta) {
                continue;
            }
            // la pareja: la puerta de al lado, igual de orientada y con la bisagra del otro lado (las manijas quedan juntas)
            Direction f = st.getValue(DoorBlock.FACING);
            boolean derecha = st.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT;
            BlockPos otra = q.pos.relative(derecha ? f.getCounterClockWise() : f.getClockWise());
            BlockState o = q.level.getBlockState(otra);
            if (o.getBlock() instanceof DoorBlock od && od.type().canOpenByHand() && o.getValue(DoorBlock.FACING) == f
                    && o.getValue(DoorBlock.HINGE) != st.getValue(DoorBlock.HINGE) && o.getValue(DoorBlock.HALF) == st.getValue(DoorBlock.HALF)
                    && o.getValue(DoorBlock.OPEN) != st.getValue(DoorBlock.OPEN)) {
                // 2 = avisar a los clientes, 8 = redibujar ya; la otra mitad de esa puerta se entera sola
                q.level.setBlock(otra, o.setValue(DoorBlock.OPEN, st.getValue(DoorBlock.OPEN)), 10);
                puertas++;
            }
        }
    }

    // ---- cosechar con clic derecho

    /**
     * Clic derecho (sin agacharse) en un cultivo maduro: suelta su cosecha y queda resembrado, gastando una de sus semillas. Sirve con
     * trigo, zanahorias, papas, remolachas (y los cultivos de otros mods hechos igual), verrugas del Nether y cacao. La herramienta de
     * la mano cuenta (fortuna).
     */
    private static boolean cosechar(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState st) {
        if (p.isShiftKeyDown() || p.isSpectator()) {
            return false;
        }
        BlockState nuevo;
        if (st.getBlock() instanceof net.minecraft.world.level.block.CropBlock c) {
            if (!c.isMaxAge(st)) {
                return false;
            }
            nuevo = c.getStateForAge(0);
        } else if (st.getBlock() instanceof net.minecraft.world.level.block.NetherWartBlock
                && st.getValue(net.minecraft.world.level.block.NetherWartBlock.AGE) >= 3) {
            nuevo = st.setValue(net.minecraft.world.level.block.NetherWartBlock.AGE, 0);
        } else if (st.getBlock() instanceof net.minecraft.world.level.block.CocoaBlock
                && st.getValue(net.minecraft.world.level.block.CocoaBlock.AGE) >= 2) {
            nuevo = st.setValue(net.minecraft.world.level.block.CocoaBlock.AGE, 0);
        } else {
            return false;
        }
        List<ItemStack> cosecha = net.minecraft.world.level.block.Block.getDrops(st, level, pos, null, p, p.getMainHandItem());
        // una semilla se queda sembrada
        for (ItemStack c : cosecha) {
            if (c.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() == st.getBlock() && !c.isEmpty()) {
                c.shrink(1);
                break;
            }
        }
        // 2001 = el ruido y las partículas de romper ese bloque
        level.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(st));
        level.setBlock(pos, nuevo, 3);
        for (ItemStack c : cosecha) {
            if (!c.isEmpty()) {
                net.minecraft.world.level.block.Block.popResource(level, pos, c);
            }
        }
        Plat.swing(p);
        cosechas++;
        return true;
    }

    // ---- mascotas a salvo

    /** ¿Ese golpe no debe pasar? El dueño le pega a su propia mascota sin agacharse (agachado sí puede, por si de verdad quiere). */
    private static boolean protege(net.minecraft.world.entity.LivingEntity quien, net.minecraft.world.damagesource.DamageSource golpe) {
        if (quien instanceof net.minecraft.world.entity.TamableAnimal mascota && golpe.getEntity() instanceof ServerPlayer p
                && mascota.isOwnedBy(p) && !p.isShiftKeyDown() && quiere(p, MASCOTAS)) {
            protegidas++;
            return true;
        }
        return false;
    }

    // ---- a través de letreros y marcos: clic derecho en el letrero o el marco pegado a un cofre abre el cofre

    /** (Para las pruebas) Cuántas veces se abrió algo a través de un letrero o un marco. */
    public static int atravesados;

    /** ¿Ese bloque guarda cosas (cofre, barril, caja de shulker, horno, tolva, cofre de ender...)? */
    private static boolean guarda(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && (level.getBlockEntity(pos) instanceof net.minecraft.world.Container
                || level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.EnderChestBlock);
    }

    /** Usa (con la mano vacía, como un clic derecho) el bloque que está detrás. */
    private static void abrirDetras(ServerPlayer p, ServerLevel level, BlockPos detras, Direction cara) {
        atravesados++;
        p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(detras), cara, detras, false));
    }

    /**
     * ¿Ese clic derecho en un letrero de pared va para lo que guarda cosas detrás? (Sin agacharse; agachado, o con un tinte, tinta o
     * panal en la mano, es para el letrero, como siempre.) Si sí, se abre lo de atrás y el letrero no se edita.
     */
    private static boolean atravesLetrero(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level) || p.isShiftKeyDown() || !quiere(p, ATRAVES)) {
            return false;
        }
        BlockState st = level.getBlockState(e.getPos());
        if (!(st.getBlock() instanceof net.minecraft.world.level.block.WallSignBlock)
                || p.getItemInHand(e.getHand()).getItem() instanceof net.minecraft.world.item.SignApplicator) {
            return false;
        }
        Direction f = st.getValue(net.minecraft.world.level.block.WallSignBlock.FACING);
        BlockPos detras = e.getPos().relative(f.getOpposite());
        if (!guarda(level, detras)) {
            return false;
        }
        if (e.getHand() == InteractionHand.MAIN_HAND) {
            abrirDetras(p, level, detras, f);
        }
        return true;
    }

    /** Lo mismo con un marco que ya tiene su objeto (uno vacío recibe el objeto como siempre; agachado, se gira como siempre). */
    private static boolean atravesMarco(net.minecraft.world.entity.player.Player quien, net.minecraft.world.entity.Entity cual, InteractionHand mano) {
        if (!(quien instanceof ServerPlayer p) || p.isShiftKeyDown() || !quiere(p, ATRAVES) || !(p.level() instanceof ServerLevel level)
                || !(cual instanceof net.minecraft.world.entity.decoration.ItemFrame marco) || marco.getItem().isEmpty()) {
            return false;
        }
        Direction f = marco.getDirection();
        BlockPos detras = marco.blockPosition().relative(f.getOpposite());
        if (!guarda(level, detras)) {
            return false;
        }
        if (mano == InteractionHand.MAIN_HAND) {
            abrirDetras(p, level, detras, f);
        }
        return true;
    }

    // ---- no pisotear los cultivos

    /** ¿Ese que cayó sobre tierra de cultivo NO la estropea? Los jugadores que lo quieran así, y las mascotas de alguien. */
    private static boolean noPisa(net.minecraft.world.entity.Entity quien) {
        boolean no = quien instanceof ServerPlayer p && quiere(p, PISAR)
                || quien instanceof net.minecraft.world.entity.TamableAnimal mascota && mascota.isTame();
        if (no) {
            pisadas++;
        }
        return no;
    }

    // ---- media losa

    /** Una losa doble recién rota: dónde y qué mitad se queda. */
    private record Losa(ServerLevel level, BlockPos pos, BlockState resto) {
    }

    private static final List<Losa> LOSAS = new ArrayList<>();

    private static void losas() {
        if (LOSAS.isEmpty()) {
            return;
        }
        for (Losa q : new ArrayList<>(LOSAS)) {
            LOSAS.remove(q);
            if (!q.level.isLoaded(q.pos) || !q.level.getBlockState(q.pos).isAir()) {
                // no se rompió al final (otro mod lo impidió) o ya hay otra cosa
                continue;
            }
            q.level.setBlock(q.pos, q.resto, 3);
            // la losa doble suelta dos: una se queda puesta, así que sobra una
            Item losa = q.resto.getBlock().asItem();
            for (net.minecraft.world.entity.item.ItemEntity ie : q.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(net.minecraft.world.phys.Vec3.atCenterOf(q.pos), net.minecraft.world.phys.Vec3.atCenterOf(q.pos)).inflate(2.0),
                    x -> x.isAlive() && x.getAge() < 5 && x.getItem().getItem() == losa)) {
                ItemStack st = ie.getItem().copy();
                st.shrink(1);
                if (st.isEmpty()) {
                    ie.discard();
                } else {
                    ie.setItem(st);
                }
                break;
            }
            losas++;
        }
    }

    // ---- soportes de armadura con poses

    /** Cabeza, cuerpo, brazo izquierdo, brazo derecho, pierna izquierda, pierna derecha (x, y, z en grados) de cada pose. */
    private static final float[][][] POSES = {
        {{0, 0, 0}, {0, 0, 0}, {-10, 0, -10}, {-15, 0, 10}, {-1, 0, -1}, {1, 0, 1}},            // de pie, con brazos
        {{0, 20, 0}, {0, 0, 0}, {-10, 0, -10}, {-110, 0, 30}, {-1, 0, -1}, {1, 0, 1}},          // saludando
        {{-10, 0, 0}, {0, 0, 0}, {-150, 0, -25}, {-150, 0, 25}, {-1, 0, -1}, {1, 0, 1}},        // brazos arriba
        {{0, 0, 0}, {0, 0, 0}, {25, 0, -8}, {-30, 0, 8}, {-25, 0, -1}, {25, 0, 1}},             // caminando
        {{0, -15, 0}, {0, -10, 0}, {-10, 0, -10}, {-90, -20, 0}, {-1, 0, -1}, {1, 0, 1}},       // apuntando
        {{15, 0, 0}, {0, 0, 0}, {-60, 20, 0}, {-60, -20, 0}, {-1, 0, -1}, {1, 0, 1}},           // pensando, manos al frente
        {{0, 0, 0}, {0, 0, 0}, {-10, 0, -10}, {-15, 0, 10}, {-90, 12, 0}, {-90, -12, 0}},       // sentado
        {{20, 0, 0}, {12, 0, 0}, {-20, 0, -10}, {-20, 0, 10}, {-1, 0, -1}, {1, 0, 1}},          // reverencia
    };
    private static final Map<UUID, Integer> POSE_DE = new ConcurrentHashMap<>();

    /**
     * Agachado y con la mano vacía, clic derecho a un soporte de armadura: le salen los brazos y cambia de pose (ocho; la novena
     * vuelta lo deja como estaba, sin brazos). true si lo hizo (y entonces el clic no hace nada más).
     */
    public static boolean posar(net.minecraft.world.entity.player.Player quien, net.minecraft.world.entity.Entity cual, InteractionHand mano) {
        if (!(quien instanceof ServerPlayer p) || !(cual instanceof net.minecraft.world.entity.decoration.ArmorStand a) || mano != InteractionHand.MAIN_HAND
                || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || a.isMarker() || !quiere(p, SOPORTES)) {
            return false;
        }
        int i = POSE_DE.merge(a.getUUID(), 1, Integer::sum) - 1;
        if (i >= POSES.length) {
            POSE_DE.remove(a.getUUID());
            a.setShowArms(false);
            i = 0;
        } else {
            a.setShowArms(true);
        }
        float[][] q = POSES[i];
        a.setHeadPose(new net.minecraft.core.Rotations(q[0][0], q[0][1], q[0][2]));
        a.setBodyPose(new net.minecraft.core.Rotations(q[1][0], q[1][1], q[1][2]));
        a.setLeftArmPose(new net.minecraft.core.Rotations(q[2][0], q[2][1], q[2][2]));
        a.setRightArmPose(new net.minecraft.core.Rotations(q[3][0], q[3][1], q[3][2]));
        a.setLeftLegPose(new net.minecraft.core.Rotations(q[4][0], q[4][1], q[4][2]));
        a.setRightLegPose(new net.minecraft.core.Rotations(q[5][0], q[5][1], q[5][2]));
        com.axeliscore.combat.Combate.sonido(p.level(), a.position(), "minecraft:entity.armor_stand.hit", 0.6F, 1.3F);
        poses++;
        return true;
    }

    // ---- tus cosas te esperan

    /**
     * Lo que suelta un jugador al morir: no desaparece en una hora (en vez de 5 minutos), no lo destruyen el fuego, la lava, los
     * cactus ni las explosiones, y brilla para verlo de lejos y a través de las paredes.
     */
    private static void tumbas() {
        if (TUMBAS.isEmpty()) {
            return;
        }
        for (Tumba t : new ArrayList<>(TUMBAS)) {
            TUMBAS.remove(t);
            // lo recién soltado alrededor de donde murió (los objetos que ya estaban tirados tienen más edad y no se tocan)
            for (net.minecraft.world.entity.item.ItemEntity ie : t.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(t.pos, t.pos).inflate(3.5), x -> x.isAlive() && x.getAge() < 5)) {
                aSalvo(t.p, ie);
            }
        }
    }

    /** Una muerte reciente: quién, en qué mundo y dónde (al tick siguiente se dejan a salvo sus cosas). */
    private record Tumba(ServerPlayer p, ServerLevel level, net.minecraft.world.phys.Vec3 pos) {
    }

    private static final List<Tumba> TUMBAS = new ArrayList<>();

    /** Deja a salvo un objeto que soltó al morir y le avisa al jugador (una vez por muerte). */
    private static void aSalvo(ServerPlayer p, net.minecraft.world.entity.item.ItemEntity ie) {
        ie.lifespan = 72000;
        Plat.invulnerable(ie);
        ie.setGlowingTag(true);
        guardadas++;
        long ahora = p.level().getGameTime();
        Long antes = AVISO_TUMBA.put(p.getUUID(), ahora);
        if (antes == null || ahora - antes > 40 || ahora < antes) {
            Plat.msg(p, Component.translatable("axelis_core.vida.tumba").withStyle(ChatFormatting.GRAY), false);
        }
    }

    private static final Map<UUID, Long> AVISO_TUMBA = new ConcurrentHashMap<>();

    // ---- sentarse en escaleras y losas

    /**
     * Clic derecho con las dos manos vacías, sin agacharse, en una escalera derecha o una losa de abajo que tenga aire encima: el
     * jugador se sienta ahí (se levanta con Shift). Con algo en la mano no pasa nada, para no estorbar al construir.
     */
    private static boolean sentarse(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState st) {
        if (!p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty() || p.isShiftKeyDown() || p.isPassenger() || p.isSpectator()) {
            return false;
        }
        boolean escalera = st.getBlock() instanceof net.minecraft.world.level.block.StairBlock
                && st.getValue(net.minecraft.world.level.block.StairBlock.HALF) == net.minecraft.world.level.block.state.properties.Half.BOTTOM;
        boolean losa = st.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                && st.getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM;
        if (!escalera && !losa) {
            return false;
        }
        if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 9.0) {
            return false;
        }
        if (com.axeliscore.mundo.Asientos.sentar(p, pos.immutable(), 0.5)) {
            sentadas++;
            return true;
        }
        return false;
    }

    // ---- hojas que caen pronto

    /** Un jugador rompió un bloque: si era un tronco, se apunta el lugar para deshacer pronto las hojas que queden sueltas. */
    private static void alRomper(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState st) {
        if (st.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                && st.getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE
                && !p.isShiftKeyDown() && quiere(p, LOSA) && LOSAS.size() < 64) {
            // losa doble: solo se rompe la mitad que estás mirando (agachado, las dos). La otra mitad se repone un tick después.
            boolean arriba = true;
            if (p.pick(6.0, 1F, false) instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(pos)) {
                arriba = hit.getLocation().y - pos.getY() >= 0.5;
            }
            LOSAS.add(new Losa(level, pos.immutable(), st.setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                    arriba ? net.minecraft.world.level.block.state.properties.SlabType.BOTTOM : net.minecraft.world.level.block.state.properties.SlabType.TOP)));
            return;
        }
        if (!st.is(net.minecraft.tags.BlockTags.LOGS) || !quiere(p, HOJAS)) {
            return;
        }
        for (Tala t : TALAS) {
            if (t.level == level && t.centro.distManhattan(pos) <= 4) {
                // el mismo árbol: se le da más tiempo
                t.edad = Math.min(t.edad, 20);
                t.sinHojas = 0;
                return;
            }
        }
        if (TALAS.size() < 32) {
            TALAS.add(new Tala(level, pos.immutable()));
        }
    }

    /**
     * Cada 4 ticks, alrededor de cada tala: a las hojas que ya no tocan tronco (las que Minecraft desharía solo, pero en minutos) se
     * les adelanta su turno, unas cuantas cada vez para que se vea cómo se van. Sueltan lo de siempre. Las hojas que puso un jugador
     * no se tocan. Termina cuando ya no quedan o a los 15 segundos.
     */
    private static void talas() {
        if (TALAS.isEmpty()) {
            return;
        }
        for (Iterator<Tala> it = TALAS.iterator(); it.hasNext(); ) {
            Tala t = it.next();
            t.edad++;
            if (t.edad > 300 || t.sinHojas > 10 || !t.level.isLoaded(t.centro)) {
                it.remove();
                continue;
            }
            if (t.edad < 8 || t.edad % 4 != 0) {
                continue;
            }
            int caen = 0, quedan = 0;
            for (BlockPos q : BlockPos.betweenClosed(t.centro.offset(-6, -3, -6), t.centro.offset(6, 12, 6))) {
                BlockState h = t.level.getBlockState(q);
                if (h.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                        && !h.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                        && h.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) >= 7) {
                    quedan++;
                    if (caen < 10 && t.level.getRandom().nextInt(3) == 0) {
                        h.randomTick(t.level, q.immutable(), t.level.getRandom());
                        caen++;
                        hojas++;
                    }
                }
            }
            t.sinHojas = quedan == 0 ? t.sinHojas + 1 : 0;
        }
    }

    /** (Core) Murió un jugador: le deja en el chat dónde fue. */
    public static void alMorir(ServerPlayer p) {
        if (quiere(p, TUMBA) && p.level() instanceof ServerLevel l) {
            // sus cosas salen justo después de este aviso: al tick siguiente se dejan a salvo
            TUMBAS.add(new Tumba(p, l, p.position()));
        }
        if (!quiere(p, MUERTE)) {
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

    /** Lo que el cliente manda al servidor con las preferencias del jugador (una por cada clave de {@link #CLAVES}, en orden). */
    public static CompoundTag paquete(boolean... prendidas) {
        CompoundTag t = new CompoundTag();
        for (int i = 0; i < CLAVES.length && i < prendidas.length; i++) {
            t.putBoolean(CLAVES[i], prendidas[i]);
        }
        return t;
    }
}
