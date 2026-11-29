package com.coleccionista.evento;

import com.axeliscore.data.Actions;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.data.WorldStore;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.CoreScreens;
import com.coleccionista.Coleccionista;
import com.coleccionista.bloque.FocoBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Las celdas del Ala de celdas: a quién le toca cada una, llevar a cada pieza a la suya (acostada en la cama mientras espera), las luces,
 * las puertas y el acertijo para salir (3 pistas en la celda y un candado con el código).
 */
public final class Celdas {
    private static final String MOD = Coleccionista.MODID;
    /** Al jugador: qué candado está usando (para la ventana del código). */
    public static final String KEY_CANDADO = MOD + ":candado";
    public static final String ACCION_CODIGO = MOD + ":codigo";
    /** La mano toca el candado (gira una rueda o aprieta el botón): los demás ven el brazo moverse y oyen el clic. */
    public static final String ACCION_TOQUE = MOD + ":toque";

    private Celdas() {
    }

    public static void init() {
        Actions.on(ACCION_CODIGO, Celdas::probarCodigo);
        Actions.on(ACCION_TOQUE, Celdas::toque);
        com.axeliscore.AxelisCore.onServerTick(Celdas::vigilarSalida);
        com.axeliscore.AxelisCore.onServerTick(Celdas::tickPorton);
    }

    // ------------------------------------------------------------------ cuando todas salen de su celda

    /** Segundos que deja el reloj cuando ya salió la última pieza (para que no tengan que esperar los 2 minutos completos). */
    public static int segundosUltimo = 10;
    /** Ya se avisó al organizador que todas salieron (una vez por despertar). */
    private static boolean avisado;

    /**
     * Mientras corre el reloj para salir: cuando todas las piezas vivas (las personas conectadas) están fuera de las celdas, el reloj
     * baja a 10 segundos. A quien sale de su celda se le quita la hoja del diario (ya no la usa).
     */
    private static void vigilarSalida(MinecraftServer s) {
        if (s.getTickCount() % 10 != 0 || !Complejo.construido(s)) {
            return;
        }
        Evento ev = Evento.get(s);
        if (candados(s) || datos(s).getBoolean("salida")) {
            for (Pieza p : ev.vivos()) {
                ServerPlayer sp = p.bot ? null : s.getPlayerList().getPlayer(p.id);
                if (sp != null && !enCelda(s, sp.blockPosition())) {
                    quitarDiario(sp);
                }
            }
        }
        if (!Despertar.saliendo() || datos(s).getBoolean("salida")) {
            return;
        }
        if (!todasFuera(s)) {
            avisado = false;
            return;
        }
        if (!avisado) {
            avisado = true;
            Coleccionista.LOGGER.info("COLECCIONISTA_SALIDA todas fuera piezas={}", ev.vivos().size());
            Anuncio.organizadores(s, Component.translatable(MOD + ".salida.aviso").withStyle(ChatFormatting.GOLD));
            if (ev.resta(s) > segundosUltimo) {
                ev.reloj(s, segundosUltimo);
                Anuncio.sonido(s, SoundEvents.NOTE_BLOCK_BELL.get(), 0.8F, 0.7F);
            }
        }
    }

    /** Le quita la hoja del diario (el libro del baúl de su celda) a quien ya salió. */
    public static void quitarDiario(ServerPlayer sp) {
        net.minecraft.world.entity.player.Inventory inv = sp.getInventory();
        boolean quito = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (esDiario(st)) {
                inv.setItem(i, ItemStack.EMPTY);
                quito = true;
            }
        }
        if (esDiario(sp.containerMenu.getCarried())) {
            sp.containerMenu.setCarried(ItemStack.EMPTY);
            quito = true;
        }
        if (quito) {
            sp.containerMenu.broadcastChanges();
            Plat.msg(sp, Component.translatable(MOD + ".diario.quitado").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
        }
    }

    private static boolean esDiario(ItemStack st) {
        return !st.isEmpty() && st.is(Items.WRITTEN_BOOK) && st.hasTag() && (st.getTag().getBoolean(MOD + "_diario")
                || st.getTag().getString("author").startsWith("Pieza 0"));
    }

    /** ¿Ya no queda ninguna pieza viva (de las conectadas) dentro de una celda? */
    public static boolean todasFuera(MinecraftServer s) {
        int personas = 0;
        for (Pieza p : Evento.get(s).vivos()) {
            net.minecraft.server.level.ServerPlayer sp = p.bot ? null : s.getPlayerList().getPlayer(p.id);
            if (sp == null) {
                continue;
            }
            personas++;
            if (enCelda(s, sp.blockPosition())) {
                return false;
            }
        }
        return personas > 0;
    }

    /**
     * Se acabó el reloj para salir (o el organizador lo pide): las celdas que sigan cerradas se abren solas (sin castigo), y sube el portón
     * del patio. Del otro lado, en la sala grande, habla el Coleccionista ({@link Capitulo1}).
     */
    public static void finSalida(MinecraftServer s) {
        // el reloj para salir ya no cuenta (si no, se comería el reloj de la siguiente prueba)
        Despertar.yaSalieron();
        if (datos(s).getBoolean("salida")) {
            return;
        }
        datos(s).putBoolean("salida", true);
        sucio(s);
        Evento ev = Evento.get(s);
        int abiertas = 0;
        for (Pieza p : ev.vivos()) {
            ServerPlayer sp = p.bot ? null : s.getPlayerList().getPlayer(p.id);
            if (sp != null && enCelda(s, sp.blockPosition())) {
                abiertas++;
                Plat.msg(sp, Component.translatable(MOD + ".salida.abierta_sola").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), false);
            }
        }
        puertas(s, 0, true);
        ev.reloj(s, 0);
        porton(s, true);
        Capitulo1.alAbrirPorton(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SALIDA porton abiertas_solas={}", abiertas);
    }

    /** Para el organizador ({@code /evento salida} o la línea de tiempo): termina ya el tiempo de salir. Devuelve si hizo algo. */
    public static boolean hablarSalida(MinecraftServer s) {
        if (datos(s).getBoolean("salida")) {
            return false;
        }
        finSalida(s);
        return true;
    }

    // ------------------------------------------------------------------ el portón del patio

    /** Hacia dónde va el portón (1 sube, -1 baja, 0 quieto) y en qué paso va (0 cerrado .. ALTO abierto). */
    private static int portonDir, portonPaso;
    private static long portonSig;

    /** Sube (abre) o baja (cierra) el portón de barrotes del patio, poco a poco y con ruido de cadenas. */
    public static void porton(MinecraftServer s, boolean abrir) {
        portonDir = abrir ? 1 : -1;
        portonSig = s.overworld().getGameTime();
        datos(s).putBoolean("porton", abrir);
        sucio(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_PORTON {}", abrir ? "sube" : "baja");
    }

    public static boolean portonAbierto(MinecraftServer s) {
        return datos(s).getBoolean("porton");
    }

    /** Cierra el portón de golpe (al preparar la sala de espera). */
    public static void portonCerrado(MinecraftServer s) {
        portonDir = 0;
        portonPaso = 0;
        datos(s).putBoolean("porton", false);
        sucio(s);
        ponerPorton(s, 0);
    }

    private static void tickPorton(MinecraftServer s) {
        if (portonDir == 0 || s.overworld().getGameTime() < portonSig) {
            return;
        }
        portonSig = s.overworld().getGameTime() + 9;
        portonPaso = Math.max(0, Math.min(com.coleccionista.mapa.AlaCeldas.PORTON_ALTO, portonPaso + portonDir));
        ponerPorton(s, portonPaso);
        BlockPos c = Complejo.pos(s, "porton.2");
        if (c != null) {
            ServerLevel l = mundo(s);
            l.playSound(null, c, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.6F, 0.5F);
            l.playSound(null, c, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.9F, 0.5F + 0.05F * portonPaso);
        }
        if (portonPaso == 0 || portonPaso == com.coleccionista.mapa.AlaCeldas.PORTON_ALTO) {
            if (c != null) {
                mundo(s).playSound(null, c, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.8F, 0.5F);
            }
            portonDir = 0;
        }
    }

    /** El portón con {@code paso} bloques subidos: los barrotes de abajo se quitan (el resto queda metido en el muro de arriba). */
    private static void ponerPorton(MinecraftServer s, int paso) {
        ServerLevel l = mundo(s);
        BlockState bar = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation(MOD, "barrotes"))
                .defaultBlockState();
        for (int k = 0; k < 5; k++) {
            BlockPos b = Complejo.pos(s, "porton." + k);
            if (b == null) {
                continue;
            }
            for (int y = 0; y < com.coleccionista.mapa.AlaCeldas.PORTON_ALTO; y++) {
                BlockPos q = b.above(y);
                BlockState want = y < paso ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : bar;
                BlockState have = l.getBlockState(q);
                if (have.getBlock() != want.getBlock()) {
                    l.setBlock(q, want.getBlock() == bar.getBlock() ? net.minecraft.world.level.block.Block.updateFromNeighbourShapes(want, l, q)
                            : want, 3);
                }
            }
        }
    }

    /** ¿Ese punto cae dentro de alguna celda? (el interior de 5 x 5 de cada una, sacado de la marca de su esquina) */
    public static boolean enCelda(MinecraftServer s, BlockPos b) {
        return celdaEn(s, b) > 0;
    }

    /** El número de la celda en la que está ese punto (0 si en ninguna). */
    public static int celdaEn(MinecraftServer s, BlockPos b) {
        for (int n = 1; n <= com.coleccionista.mapa.AlaCeldas.CELDAS; n++) {
            BlockPos e = Complejo.pos(s, "celda." + n + ".esquina");
            if (e == null) {
                continue;
            }
            double r = Math.toRadians(Complejo.yaw("celda." + n + ".esquina"));
            int c = (int) Math.round(Math.cos(r)), sn = (int) Math.round(Math.sin(r));
            // la esquina opuesta del interior (5 a lo ancho, 5 al fondo)
            int x2 = e.getX() + 5 * c - 5 * sn, z2 = e.getZ() + 5 * sn + 5 * c;
            double x = b.getX() + 0.5, z = b.getZ() + 0.5;
            if (x > Math.min(e.getX(), x2) && x < Math.max(e.getX(), x2) && z > Math.min(e.getZ(), z2) && z < Math.max(e.getZ(), z2)
                    && b.getY() >= e.getY() - 1 && b.getY() <= e.getY() + 4) {
                return n;
            }
        }
        return 0;
    }

    private static CompoundTag datos(MinecraftServer s) {
        CompoundTag g = WorldStore.get(s, MOD).global();
        if (!g.contains("celdas")) {
            g.put("celdas", new CompoundTag());
        }
        return g.getCompound("celdas");
    }

    private static void sucio(MinecraftServer s) {
        WorldStore.get(s, MOD).dirty();
    }

    public static ServerLevel mundo(MinecraftServer s) {
        return s.overworld();
    }

    // ------------------------------------------------------------------ a quién le toca cada celda

    /**
     * Le da una celda libre (la más baja) a la pieza, si no tenía. Si ya no hay libres (más piezas que celdas), la mete en la que tenga
     * menos gente: nadie se queda sin celda.
     */
    public static int asignar(MinecraftServer s, Evento ev, Pieza p) {
        if (p.celda > 0) {
            return p.celda;
        }
        int total = com.coleccionista.mapa.AlaCeldas.CELDAS;
        int[] cuantas = new int[total + 1];
        for (Pieza o : ev.piezas()) {
            if (o != p && o.celda > 0 && o.celda <= total) {
                cuantas[o.celda]++;
            }
        }
        int mejor = 1;
        for (int n = 1; n <= total; n++) {
            if (cuantas[n] < cuantas[mejor]) {
                mejor = n;
            }
        }
        p.celda = mejor;
        Coleccionista.LOGGER.info("COLECCIONISTA_CELDA {} {} -> {}{}", p.etiqueta(), p.nombre, mejor,
                cuantas[mejor] > 0 ? " (compartida)" : "");
        return mejor;
    }

    /** Lleva a la pieza a su celda, mirando a su pantalla. Con {@code acostar}, la deja dormida en la cama. */
    public static void llevar(MinecraftServer s, Pieza p, boolean acostar) {
        if (p.celda <= 0 || !Complejo.construido(s)) {
            return;
        }
        Entity e = Evento.entidad(s, p);
        BlockPos at = Complejo.pos(s, "celda." + p.celda);
        if (e == null || at == null) {
            return;
        }
        float yaw = Complejo.yaw("celda." + p.celda);
        ServerLevel l = mundo(s);
        if (e instanceof ServerPlayer sp) {
            if (sp.isSleeping()) {
                sp.stopSleeping();
            }
            BlockPos cama = acostar ? Complejo.pos(s, "celda." + p.celda + ".cama") : null;
            if (cama != null && l.getBlockState(cama).is(net.minecraft.tags.BlockTags.BEDS)) {
                // directo a la cama: si se le manda primero a medio cuarto, al confirmar ese salto el servidor lo regresa ahí y queda
                // "acostado" en el piso, lejos del catre (así no se veía en la cinemática)
                sp.teleportTo(l, cama.getX() + 0.5, cama.getY() + 0.6875, cama.getZ() + 0.5, yaw, 0);
                sp.startSleeping(cama);
            } else {
                sp.teleportTo(l, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
            }
        } else {
            if (e.level() != l) {
                return;
            }
            e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
            if (e instanceof Mob m) {
                m.getNavigation().stop();
                m.setYHeadRot(yaw);
                m.setYBodyRot(yaw);
            }
        }
    }

    // ------------------------------------------------------------------ luces y puertas

    /** Prende o apaga el foco de todas las celdas. */
    public static void luces(MinecraftServer s, boolean on) {
        ServerLevel l = mundo(s);
        for (int n = 1; n <= com.coleccionista.mapa.AlaCeldas.CELDAS; n++) {
            foco(l, Complejo.pos(s, "celda." + n + ".foco"), on);
        }
        // y las lámparas del pasillo
        for (int k = 0; k < 200; k++) {
            BlockPos q = Complejo.pos(s, "ala.luz." + k);
            if (q == null) {
                break;
            }
            BlockState st = l.getBlockState(q);
            if (st.hasProperty(com.coleccionista.bloque.deco.DecoBlock.ENCENDIDA) && st.getValue(com.coleccionista.bloque.deco.DecoBlock.ENCENDIDA) != on) {
                l.setBlock(q, st.setValue(com.coleccionista.bloque.deco.DecoBlock.ENCENDIDA, on), 3);
            }
        }
    }

    static void foco(ServerLevel l, BlockPos p, boolean on) {
        if (p == null) {
            return;
        }
        BlockState st = l.getBlockState(p);
        if (st.getBlock() instanceof FocoBlock && st.getValue(FocoBlock.ENCENDIDO) != on) {
            l.setBlock(p, st.setValue(FocoBlock.ENCENDIDO, on), 3);
        }
    }

    /** Abre o cierra la puerta de una celda (0 = todas). */
    public static void puertas(MinecraftServer s, int celda, boolean abrir) {
        ServerLevel l = mundo(s);
        for (int n = 1; n <= com.coleccionista.mapa.AlaCeldas.CELDAS; n++) {
            if (celda != 0 && n != celda) {
                continue;
            }
            BlockPos p = Complejo.pos(s, "celda." + n + ".puerta");
            if (p == null) {
                continue;
            }
            for (BlockPos q : new BlockPos[] {p, p.above()}) {
                BlockState st = l.getBlockState(q);
                if (st.getBlock() instanceof DoorBlock && st.getValue(DoorBlock.OPEN) != abrir) {
                    l.setBlock(q, st.setValue(DoorBlock.OPEN, abrir), 2 | 16);
                }
            }
            // el sonido de cada reja (pestillo, riel y golpe) lo pone la reja misma al moverse (RejaBE)
        }
        if (celda == 0) {
            Anuncio.sonido(s, abrir ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, 1F, 0.6F);
        }
    }

    // ------------------------------------------------------------------ el acertijo de la celda

    /** ¿Ya se pueden usar los candados? (después de que habla el Coleccionista) */
    public static boolean candados(MinecraftServer s) {
        return datos(s).getBoolean("candados");
    }

    public static void candados(MinecraftServer s, boolean on) {
        datos(s).putBoolean("candados", on);
        sucio(s);
    }

    public static int codigo(MinecraftServer s, int celda) {
        return Nbt.i(datos(s), "codigo" + celda);
    }

    /**
     * Prepara el acertijo de todas las celdas (sala de espera): un código de 3 números distinto en cada celda. Todavía no hay nada que
     * encontrar: el baúl queda vacío y los números no están escritos; salen en el apagón del final de la espera ({@link Pistas}).
     */
    public static void prepararPistas(MinecraftServer s) {
        ServerLevel l = mundo(s);
        Random r = new Random(l.getGameTime() ^ 0x5EEDL);
        CompoundTag d = datos(s);
        d.putBoolean("salida", false);
        avisado = false;
        Set<Integer> usados = new HashSet<>();
        for (int n = 1; n <= com.coleccionista.mapa.AlaCeldas.CELDAS; n++) {
            int cod;
            do {
                cod = 100 + r.nextInt(900);
            } while (!usados.add(cod));
            d.putInt("codigo" + n, cod);
            if (baul(l, Complejo.pos(s, "celda." + n + ".barril")) instanceof net.minecraft.world.Container be) {
                be.clearContent();
                be.setChanged();
            }
            // los rayones con pistas de antes (ya no se usan) se quitan si quedaron en el mundo
            quitarRayon(l, Complejo.pos(s, "celda." + n + ".letrero"));
            quitarRayon(l, Complejo.pos(s, "celda." + n + ".letrero2"));
        }
        d.putBoolean("candados", false);
        sucio(s);
        Pistas.ocultar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_PISTAS listas");
    }

    /** Al volver la luz: en el baúl de cada celda, una hoja del diario de alguna "pieza anterior". */
    public static void llenarBaules(MinecraftServer s) {
        ServerLevel l = mundo(s);
        Random r = new Random(l.getGameTime() ^ 0xD1A10L);
        for (int n = 1; n <= com.coleccionista.mapa.AlaCeldas.CELDAS; n++) {
            if (baul(l, Complejo.pos(s, "celda." + n + ".barril")) instanceof net.minecraft.world.Container be
                    && be.getContainerSize() > 13) {
                be.clearContent();
                be.setItem(13, diario(n, r));
                be.setChanged();
            }
        }
    }

    /** Una página del diario de una "pieza anterior" (hay varias; cada celda tiene una al azar). */
    private static ItemStack diario(int celda, Random r) {
        int i = 1 + r.nextInt(8);
        ItemStack st = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag t = st.getOrCreateTag();
        t.putString("title", Component.translatable(MOD + ".diario.titulo").getString());
        t.putString("author", "Pieza 0" + (r.nextInt(9) + 1));
        ListTag pages = new ListTag();
        pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.translatable(MOD + ".diario." + i))));
        t.put("pages", pages);
        t.putBoolean("resolved", true);
        t.putBoolean(MOD + "_diario", true);
        return st;
    }

    private static BlockEntity baul(ServerLevel l, BlockPos p) {
        return p == null ? null : l.getBlockEntity(p);
    }

    private static void quitarRayon(ServerLevel l, BlockPos p) {
        if (p != null && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).getPath().equals("rayon")) {
            l.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Alguien usó un candado: si ya se puede, se le abre la ventana del código. */
    public static void usarCandado(ServerPlayer p, BlockPos pos) {
        MinecraftServer s = Plat.server(p);
        int celda = 0;
        for (int n = 1; n <= com.coleccionista.mapa.AlaCeldas.CELDAS; n++) {
            if (pos.equals(Complejo.pos(s, "celda." + n + ".candado"))) {
                celda = n;
            }
        }
        if (celda == 0) {
            return;
        }
        if (!candados(s)) {
            Plat.msg(p, Component.translatable(MOD + ".candado.muerto").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
            p.playNotifySound(SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.6F, 0.6F);
            return;
        }
        PlayerStore.Sync.toPlayer(p, KEY_CANDADO, candado(p, celda, pos, ""));
        CoreScreens.open(p, MOD + ":candado");
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
    }

    /** Lo que sabe el cliente del candado que está usando: la celda, dónde está, hacia dónde mira y cómo salió el último intento. */
    private static CompoundTag candado(ServerPlayer p, int celda, BlockPos pos, String res) {
        CompoundTag t = new CompoundTag();
        t.putInt("celda", celda);
        t.putLong("cuando", p.level().getGameTime());
        t.putInt("x", pos.getX());
        t.putInt("y", pos.getY());
        t.putInt("z", pos.getZ());
        BlockState st = p.level().getBlockState(pos);
        t.putString("f", st.hasProperty(com.coleccionista.bloque.CandadoBlock.FACING) ? st.getValue(com.coleccionista.bloque.CandadoBlock.FACING)
                .getName() : "north");
        t.putString("res", res);
        return t;
    }

    /** La mano movió una rueda o apretó el botón: el brazo se mueve para los demás y se oye el clic ahí. */
    private static void toque(ServerPlayer p, CompoundTag d) {
        MinecraftServer s = Plat.server(p);
        int celda = Nbt.i(d, "celda");
        BlockPos c = Complejo.pos(s, "celda." + celda + ".candado");
        long now = p.level().getGameTime();
        if (c == null || p.distanceToSqr(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5) > 36
                || now - p.getPersistentData().getLong(MOD + ":toque") < 2) {
            return;
        }
        p.getPersistentData().putLong(MOD + ":toque", now);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        boolean boton = "boton".equals(d.getString("tipo"));
        p.level().playSound(p, c, boton ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS,
                boton ? 0.7F : 0.35F, boton ? 0.8F : 1.9F);
    }

    private static void probarCodigo(ServerPlayer p, CompoundTag d) {
        MinecraftServer s = Plat.server(p);
        int celda = Nbt.i(d, "celda");
        BlockPos c = Complejo.pos(s, "celda." + celda + ".candado");
        if (c == null || !candados(s) || p.distanceToSqr(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5) > 36) {
            return;
        }
        int puesto = Nbt.i(d, "codigo");
        boolean bueno = puesto == codigo(s, celda);
        PlayerStore.Sync.toPlayer(p, KEY_CANDADO, candado(p, celda, c, bueno ? "ok" : "mal"));
        if (bueno) {
            Coleccionista.LOGGER.info("COLECCIONISTA_CELDA_ABIERTA {} por {}", celda, p.getGameProfile().getName());
            puertas(s, celda, true);
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.6F, 0.7F);
            p.level().playSound(p, c, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.3F);
            Plat.msg(p, Component.translatable(MOD + ".candado.abierto").withStyle(ChatFormatting.GREEN), true);
        } else {
            Coleccionista.LOGGER.info("COLECCIONISTA_CANDADO_MAL celda={} puso={}", celda, puesto);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.get(), SoundSource.MASTER, 1F, 0.5F);
            p.level().playSound(p, c, SoundEvents.NOTE_BLOCK_BASS.get(), SoundSource.BLOCKS, 0.7F, 0.5F);
            Plat.msg(p, Component.translatable(MOD + ".candado.mal").withStyle(ChatFormatting.RED), true);
        }
    }

    /** Para pruebas: abre con el código correcto. */
    public static boolean abrirConCodigo(MinecraftServer s, int celda, int codigo) {
        if (codigo != codigo(s, celda)) {
            return false;
        }
        puertas(s, celda, true);
        return true;
    }

    /** ¿Se sostiene esta entidad de bloque? (para avisar en el registro si el plano no puso algo) */
    static boolean hay(ServerLevel l, BlockPos p, Class<? extends BlockEntity> c) {
        return p != null && c.isInstance(l.getBlockEntity(p));
    }
}
