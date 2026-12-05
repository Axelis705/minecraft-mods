package com.navidad;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.WorldStore;
import com.navidad.bloque.CajaRegalo;
import com.navidad.bloque.deco.Deco;
import com.navidad.entidad.DuendeLadron;
import com.navidad.objeto.Premios;
import com.navidad.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Tu árbol de Navidad. El último árbol que pones (de Navidad, nevado, dorado o pino en maceta) queda como <b>tu árbol</b>, y cada mañana
 * de la temporada Santa te deja regalos debajo (cajas de regalo "De: Santa, Para: ti"). Entre más adornos navideños tenga alrededor
 * (luces, esferas, guirnaldas, regalos de adorno, coronas... a 5 bloques), más y mejores regalos; el 25 de diciembre, un regalo extra y
 * uno épico. Si mientras tanto lastimaste aldeanos, gólems, gatos o renos, solo carbón. Si ya hay 4 regalos sin abrir bajo el árbol,
 * Santa espera a que los abras. Con clic derecho (mano vacía) en tu árbol ves cuántos adornos tiene. Algunas noches, si hay regalos sin
 * abrir, llega el {@link DuendeLadron} a robarse uno.
 */
public final class ArbolSanta {
    private static final String[] ARBOLES = {"arbol_navidad", "arbol_nevado", "arbol_dorado", "pino_maceta"};
    /** Cuántas veces Santa dejó regalos (para la prueba con fotos). */
    public static int entregas;

    private ArbolSanta() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(ArbolSanta::alPoner);
        MinecraftForge.EVENT_BUS.addListener(ArbolSanta::alRomper);
        MinecraftForge.EVENT_BUS.addListener(ArbolSanta::alTocar);
        AxelisCore.onServerTick(s -> {
            if (s.getTickCount() % 40 == 13 && Fiestas.automatico) {
                manana(s, false);
            }
            if (s.getTickCount() % 200 == 77 && Fiestas.automatico) {
                ladron(s);
            }
        });
    }

    public static boolean esArbol(Block b) {
        if (b == ModRegistry.PINO_NAVIDAD.get()) {
            return true;
        }
        for (String id : ARBOLES) {
            if (Deco.block(id) == b) {
                return true;
            }
        }
        return false;
    }

    private static ListTag lista(MinecraftServer s) {
        WorldStore w = WorldStore.get(s, Navidad.MODID);
        if (!w.global().contains("arboles")) {
            w.global().put("arboles", new ListTag());
        }
        return w.global().getList("arboles", Tag.TAG_COMPOUND);
    }

    private static BlockPos pos(CompoundTag c) {
        return new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z"));
    }

    private static ServerLevel nivel(MinecraftServer s, CompoundTag c) {
        return s.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(c.getString("mundo"))));
    }

    // ------------------------------------------------------------------ poner, quitar y revisar tu árbol

    static void alPoner(BlockEvent.EntityPlaceEvent e) {
        if (!esArbol(e.getPlacedBlock().getBlock()) || !(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof Level l)) {
            return;
        }
        ListTag ls = lista(p.server);
        for (int i = ls.size() - 1; i >= 0; i--) {
            if (ls.getCompound(i).getUUID("quien").equals(p.getUUID())) {
                ls.remove(i);
            }
        }
        CompoundTag c = new CompoundTag();
        c.putUUID("quien", p.getUUID());
        c.putString("nombre", p.getGameProfile().getName());
        c.putString("mundo", l.dimension().location().toString());
        c.putInt("x", e.getPos().getX());
        c.putInt("y", e.getPos().getY());
        c.putInt("z", e.getPos().getZ());
        // Santa le deja regalos en la próxima Nochebuena (si ya pasó la de esta noche, en la siguiente)
        c.putInt("nb", Ciclo.yaPasoSanta(p.server) ? Ciclo.numero(p.server) : Ciclo.numero(p.server) - 1);
        c.putInt("malos", Cartas.malos(p));
        ls.add(c);
        WorldStore.get(p.server, Navidad.MODID).dirty();
        p.sendSystemMessage(Component.translatable("navidad.arbol.tuyo").withStyle(ChatFormatting.GOLD));
        com.navidad.libro.Libro.evento(p, "arbol_puesto", 1);
        if (l instanceof ServerLevel sl) {
            recordar(p, e.getPos(), com.navidad.arbol.NivelArbol.de(sl, e.getPos()));
        }
        Navidad.LOGGER.info("NAVIDAD_ARBOL {} puso su árbol en {}", p.getGameProfile().getName(), e.getPos().toShortString());
    }

    static void alRomper(BlockEvent.BreakEvent e) {
        if (!esArbol(e.getState().getBlock()) || !(e.getLevel() instanceof Level l) || l.isClientSide()) {
            return;
        }
        MinecraftServer s = l.getServer();
        ListTag ls = lista(s);
        for (int i = ls.size() - 1; i >= 0; i--) {
            CompoundTag c = ls.getCompound(i);
            BlockPos p = pos(c);
            if (c.getString("mundo").equals(l.dimension().location().toString()) && Math.abs(p.getX() - e.getPos().getX()) <= 0
                    && Math.abs(p.getZ() - e.getPos().getZ()) <= 0 && Math.abs(p.getY() - e.getPos().getY()) <= 1) {
                ls.remove(i);
                WorldStore.get(s, Navidad.MODID).dirty();
            }
        }
    }

    static void alTocar(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getEntity().getMainHandItem().isEmpty() || e.getEntity().isSecondaryUseActive()
                || !(e.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        BlockState st = e.getLevel().getBlockState(e.getPos());
        if (!esArbol(st.getBlock()) || st.is(ModRegistry.PINO_NAVIDAD.get())) {
            return;
        }
        com.navidad.arbol.NivelArbol.Estado es = com.navidad.arbol.NivelArbol.de(p.serverLevel(), e.getPos());
        p.displayClientMessage(com.navidad.arbol.NivelArbol.resumen(es), true);
        recordar(p, e.getPos(), es);
        e.setCanceled(true);
    }

    /** Cuántos adornos navideños hay alrededor del árbol (a 5 bloques a los lados, de 1 abajo a 5 arriba). */
    public static int adornos(ServerLevel l, BlockPos arbol) {
        int n = 0;
        Block caja = ModRegistry.CAJA_REGALO.get();
        for (BlockPos q : BlockPos.betweenClosed(arbol.offset(-5, -1, -5), arbol.offset(5, 5, 5))) {
            BlockState b = l.getBlockState(q);
            if (b.isAir() || b.is(caja) || esArbol(b.getBlock())) {
                continue;
            }
            ResourceLocation id = ForgeRegistries.BLOCKS.getKey(b.getBlock());
            if (id != null && Navidad.MODID.equals(id.getNamespace())) {
                n++;
            }
        }
        return n;
    }

    /** 0 = sencillo, 1 = adornado, 2 = muy adornado, 3 = espectacular. */
    public static int nivel(int adornos) {
        return adornos >= 15 ? 3 : adornos >= 8 ? 2 : adornos >= 3 ? 1 : 0;
    }

    // ------------------------------------------------------------------ cada mañana: los regalos de Santa

    /** Revisa los árboles y deja los regalos de hoy. Con {@code ya}, a todos de una vez (comando de prueba). Devuelve cuántos árboles. */
    public static int manana(MinecraftServer s, boolean ya) {
        if (!Temporada.activa(s) && !ya) {
            return 0;
        }
        ListTag ls = lista(s);
        int hechos = 0;
        for (int i = 0; i < ls.size(); i++) {
            CompoundTag c = ls.getCompound(i);
            ServerLevel l = nivel(s, c);
            if (l == null) {
                continue;
            }
            BlockPos arbol = pos(c);
            // una vez por Nochebuena, después de la medianoche (ver Ciclo)
            boolean toca = ya || Ciclo.yaPasoSanta(s) && c.getInt("nb") < Ciclo.numero(s);
            if (!toca || !l.isLoaded(arbol)) {
                continue;
            }
            if (!esArbol(l.getBlockState(arbol).getBlock())) {
                continue;
            }
            c.putInt("nb", Ciclo.numero(s));
            entregar(s, l, arbol, c);
            hechos++;
        }
        if (hechos > 0) {
            WorldStore.get(s, Navidad.MODID).dirty();
        }
        return hechos;
    }

    private static void entregar(MinecraftServer s, ServerLevel l, BlockPos arbol, CompoundTag c) {
        RandomSource r = l.random;
        List<BlockPos> sinAbrir = cajasCerca(l, arbol);
        String nombre = c.getString("nombre");
        UUID quien = c.getUUID("quien");
        ServerPlayer p = s.getPlayerList().getPlayer(quien);
        if (sinAbrir.size() >= 4) {
            if (p != null) {
                p.sendSystemMessage(Component.translatable("navidad.arbol.lleno").withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        // ¿se portó mal desde la última visita?
        boolean malo = false;
        if (p != null) {
            int m = Cartas.malos(p);
            malo = m > c.getInt("malos");
            c.putInt("malos", m);
        }
        com.navidad.arbol.NivelArbol.Estado es = com.navidad.arbol.NivelArbol.de(l, arbol);
        int nv = es.nivel(), n = es.total();
        if (p != null) {
            recordar(p, arbol, es);
        }
        // llegan cada Nochebuena (no diario): siempre con el de más y el épico de Navidad
        boolean navidad = true;
        List<ItemStack> regalos = new ArrayList<>();
        if (malo) {
            regalos.add(new ItemStack(Items.COAL, 2 + r.nextInt(3)));
        } else {
            regalos.addAll(regalosDeNivel(nv, navidad, r));
        }
        // los lugares alrededor del árbol (primero los más cercanos)
        List<BlockPos> lugares = new ArrayList<>();
        for (int rad = 1; rad <= 3; rad++) {
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != rad) {
                        continue;
                    }
                    for (int dy = -1; dy <= 1; dy++) {
                        lugares.add(arbol.offset(dx, dy, dz));
                    }
                }
            }
        }
        int puestos = 0;
        for (ItemStack st : regalos) {
            for (BlockPos q : lugares) {
                Direction mira = Direction.Plane.HORIZONTAL.getRandomDirection(r);
                if (CajaRegalo.poner(l, q, mira, st, "Santa", nombre)) {
                    com.axeliscore.fx.Efectos.lanzar(l, Navidad.MODID + ":regalo_santa", net.minecraft.world.phys.Vec3.atBottomCenterOf(q));
                    puestos++;
                    break;
                }
            }
        }
        l.playSound(null, arbol, ModRegistry.CASCABELES.get(), SoundSource.BLOCKS, 1F, 1F);
        entregas++;
        if (p != null) {
            p.sendSystemMessage(Component.translatable(malo ? "navidad.arbol.carbon" : "navidad.arbol.regalos", puestos)
                    .withStyle(malo ? ChatFormatting.DARK_GRAY : ChatFormatting.GOLD, ChatFormatting.BOLD));
            if (!malo && puestos > 0) {
                Logros.dar(p, "arbol");
                com.axeliscore.npc.Misiones.evento(p, Navidad.MODID + ":regalos_arbol", 1);
            }
        }
        Navidad.LOGGER.info("NAVIDAD_ARBOL regalos para {}: {} (puntos={}, nivel={}, malo={})", nombre, puestos, n, nv, malo);
    }

    /**
     * Lo que deja Santa según el nivel del árbol (1 a 6): más regalos y más seguido raros y épicos; desde el nivel 4, adornos para seguir
     * adornando (del 5 en adelante, siempre uno, y en el 6 casi siempre raro). El 25 de diciembre, uno épico de más.
     */
    public static List<ItemStack> regalosDeNivel(int nv, boolean navidad, RandomSource r) {
        int k = Math.max(1, Math.min(6, nv)) - 1;
        int cuantos = new int[]{1, 1 + r.nextInt(2), 2, 2 + r.nextInt(2), 3, 3 + r.nextInt(2)}[k] + (navidad ? 1 : 0);
        float raro = new float[]{0.10F, 0.20F, 0.30F, 0.40F, 0.45F, 0.50F}[k], epico = new float[]{0F, 0.02F, 0.04F, 0.07F, 0.10F, 0.15F}[k];
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < cuantos; i++) {
            float x = r.nextFloat();
            Premios.Rareza rz = navidad && i == 0 ? Premios.Rareza.EPICO : x < epico ? Premios.Rareza.EPICO : x < epico + raro
                    ? Premios.Rareza.RARO : Premios.Rareza.COMUN;
            out.add(Premios.sacar(rz, r));
        }
        float adorno = new float[]{0F, 0F, 0.1F, 0.3F, 1F, 1F}[k];
        if (r.nextFloat() < adorno) {
            com.navidad.arbol.Adornos.Rareza rz = k >= 5 ? (r.nextFloat() < 0.75F ? com.navidad.arbol.Adornos.Rareza.RARO
                    : com.navidad.arbol.Adornos.Rareza.BONITO) : k == 4 ? (r.nextBoolean() ? com.navidad.arbol.Adornos.Rareza.RARO
                    : com.navidad.arbol.Adornos.Rareza.BONITO) : com.navidad.arbol.Adornos.Rareza.BONITO;
            List<String> ids = new ArrayList<>();
            for (com.navidad.arbol.Adornos.Def d : com.navidad.arbol.Adornos.TODOS.values()) {
                if (d.rareza() == rz && d.tipo() != com.navidad.arbol.Adornos.Tipo.PUNTA) {
                    ids.add(d.id());
                }
            }
            if (!ids.isEmpty()) {
                out.add(new ItemStack(com.navidad.arbol.Adornos.item(ids.get(r.nextInt(ids.size()))), rz == com.navidad.arbol.Adornos.Rareza.BONITO ? 2 : 1));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ lo que sabe el libro de tu árbol

    /** Guarda cómo está el árbol de alguien (para el libro, aunque el árbol esté lejos y no cargado). */
    public static void recordar(ServerPlayer p, BlockPos arbol, com.navidad.arbol.NivelArbol.Estado e) {
        ListTag ls = lista(p.server);
        for (int i = 0; i < ls.size(); i++) {
            CompoundTag c = ls.getCompound(i);
            if (c.getUUID("quien").equals(p.getUUID()) && pos(c).equals(arbol)) {
                c.put("estado", e.tag());
                WorldStore.get(p.server, Navidad.MODID).dirty();
                com.navidad.libro.Libro.maximo(p, "variedad", e.variedad());
                com.navidad.libro.Libro.nivelArbol(p, e.nivel());
                return;
            }
        }
    }

    /** Lo último que se supo del árbol de alguien (null si no tiene árbol). */
    public static CompoundTag estadoGuardado(ServerPlayer p) {
        ListTag ls = lista(p.server);
        for (int i = 0; i < ls.size(); i++) {
            CompoundTag c = ls.getCompound(i);
            if (c.getUUID("quien").equals(p.getUUID())) {
                CompoundTag e = c.contains("estado") ? c.getCompound("estado").copy() : new CompoundTag();
                e.putBoolean("tiene", true);
                e.putString("mundo", c.getString("mundo"));
                e.putInt("x", c.getInt("x"));
                e.putInt("y", c.getInt("y"));
                e.putInt("z", c.getInt("z"));
                return e;
            }
        }
        return null;
    }

    /** Si el árbol de alguien está cargado, vuelve a contar sus puntos (al abrir el libro). */
    public static void revisarDe(ServerPlayer p) {
        ListTag ls = lista(p.server);
        for (int i = 0; i < ls.size(); i++) {
            CompoundTag c = ls.getCompound(i);
            if (!c.getUUID("quien").equals(p.getUUID())) {
                continue;
            }
            ServerLevel l = nivel(p.server, c);
            BlockPos b = pos(c);
            if (l != null && l.isLoaded(b) && esArbol(l.getBlockState(b).getBlock())) {
                CompoundTag e = com.navidad.arbol.NivelArbol.de(l, b).tag();
                c.put("estado", e);
                WorldStore.get(p.server, Navidad.MODID).dirty();
            }
        }
    }

    /** Las cajas de regalo llenas alrededor de un árbol. */
    public static List<BlockPos> cajasCerca(ServerLevel l, BlockPos arbol) {
        List<BlockPos> out = new ArrayList<>();
        Block caja = ModRegistry.CAJA_REGALO.get();
        for (BlockPos q : BlockPos.betweenClosed(arbol.offset(-4, -2, -4), arbol.offset(4, 2, 4))) {
            BlockState b = l.getBlockState(q);
            if (b.is(caja) && b.getValue(CajaRegalo.LLENA)) {
                out.add(q.immutable());
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ el duende ladrón

    /** Algunas noches, si hay regalos sin abrir bajo tu árbol y estás cerca (para que lo veas), llega el duende ladrón. */
    static void ladron(MinecraftServer s) {
        if (!Temporada.activa(s)) {
            return;
        }
        ListTag ls = lista(s);
        for (int i = 0; i < ls.size(); i++) {
            CompoundTag c = ls.getCompound(i);
            ServerLevel l = nivel(s, c);
            BlockPos arbol = pos(c);
            if (l == null || !l.isLoaded(arbol)) {
                continue;
            }
            long dia = l.getDayTime() / 24000L, hora = l.getDayTime() % 24000L;
            // de noche, nunca en Nochebuena y a lo más una vez por ciclo
            if (hora < 13500 || hora > 22000 || c.getLong("ladronDia") == dia || Ciclo.nochebuena(s) || c.getInt("ladronNb") > Ciclo.numero(s)) {
                continue;
            }
            ServerPlayer p = s.getPlayerList().getPlayer(c.getUUID("quien"));
            if (p == null || p.level() != l || p.distanceToSqr(arbol.getX(), arbol.getY(), arbol.getZ()) > 40 * 40) {
                continue;
            }
            c.putLong("ladronDia", dia);
            WorldStore.get(s, Navidad.MODID).dirty();
            if (l.random.nextInt(3) != 0) {
                continue;
            }
            c.putInt("ladronNb", Ciclo.numero(s) + 1);
            List<BlockPos> cajas = cajasCerca(l, arbol);
            if (cajas.isEmpty()) {
                continue;
            }
            DuendeLadron.llegar(l, arbol, cajas.get(l.random.nextInt(cajas.size())), p);
        }
    }

    /** El árbol de {@code p} en su mundo que tenga cajas de regalo llenas alrededor (null si no hay): para los krampusillos. */
    public static BlockPos arbolConRegalos(ServerPlayer p) {
        ListTag ls = lista(p.server);
        for (int i = 0; i < ls.size(); i++) {
            CompoundTag c = ls.getCompound(i);
            ServerLevel l = nivel(p.server, c);
            if (l != p.serverLevel() || !c.getUUID("quien").equals(p.getUUID()) || !l.isLoaded(pos(c))) {
                continue;
            }
            if (p.distanceToSqr(pos(c).getX(), pos(c).getY(), pos(c).getZ()) < 64 * 64 && !cajasCerca(l, pos(c)).isEmpty()) {
                return pos(c);
            }
        }
        return null;
    }

    /** (Comando de prueba) Manda al duende ladrón ya, si hay regalos bajo el árbol de alguien. */
    public static boolean ladronYa(ServerPlayer p) {
        ListTag ls = lista(p.server);
        for (int i = 0; i < ls.size(); i++) {
            CompoundTag c = ls.getCompound(i);
            ServerLevel l = nivel(p.server, c);
            if (l == null || !c.getUUID("quien").equals(p.getUUID())) {
                continue;
            }
            List<BlockPos> cajas = cajasCerca(l, pos(c));
            if (!cajas.isEmpty()) {
                DuendeLadron.llegar(l, pos(c), cajas.get(0), p);
                return true;
            }
        }
        return false;
    }
}
