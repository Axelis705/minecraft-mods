package com.coleccionista.prueba;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Actions;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Plat;
import com.coleccionista.Coleccionista;
import com.coleccionista.bot.PiezaBot;
import com.coleccionista.evento.Anuncio;
import com.coleccionista.evento.Apagon;
import com.coleccionista.evento.Cabina;
import com.coleccionista.evento.CajaSorpresa;
import com.coleccionista.evento.Complejo;
import com.coleccionista.evento.Cuerpos;
import com.coleccionista.evento.Evento;
import com.coleccionista.evento.Objetivo;
import com.coleccionista.evento.Pantallas;
import com.coleccionista.evento.Pieza;
import com.coleccionista.evento.Silla;
import com.coleccionista.mapa.Pasaje;
import com.coleccionista.mapa.SalaSorpresa;
import com.coleccionista.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Capítulo 4 · La caja sorpresa. Del salón de la caja de música pasan (por el pasillo de servicio) al teatrito de Resortes. El
 * Coleccionista explica y, en un apagón, aparecen sentados en las gradas, mirando al centro. Por turnos (en el sentido del reloj, desde
 * uno al azar) a cada quien se le gira la silla hacia el escenario y se le sueltan las correas: baja, sube los escalones y le da a la
 * manivela de la caja 1, 2 o 3 vueltas (las que quiera; pero quien da 1, la próxima vez que le toque está obligado a dar 3). La caja salta en una
 * vuelta secreta: Resortes sale (con su cabeza gigante), agarra a quien le dio cuerda, se lo come (sangre y todo) y escupe sus zapatos,
 * que quedan en fila al frente del escenario. Luego se vuelve a meter, se le da cuerda con un número secreto nuevo y sigue el que sigue.
 * Se acaba cuando Resortes ya se comió a los que puso el organizador ({@code /evento sorpresa comer <n>}; si no, el 40% de los vivos).
 */
public final class Sorpresa {
    private static final String MOD = Coleccionista.MODID;
    public static final String KEY = MOD + ":sorpresa";
    public static final String KEY_MIO = MOD + ":sorpresa_mio";
    public static final String ACCION = MOD + ":sorpresa_accion";
    public static final String PRUEBA = "La caja sorpresa";
    /** Ajustes (los cambia el organizador con /evento sorpresa ...). */
    public static int comer = 0, segundosIr = 45, segundosElegir = 20, segundosVolver = 40;
    /** Tiempo máximo de la caja (segundos, desde que todos están sentados; 0 = sin límite): al acabarse, termina el turno que va y se acaba. */
    public static int segundosMax = 900;
    private static long limiteEn = -1;
    public static int esperaPasillo = 1800, esperaSalon = 900;
    /** Los segundos para mirar el salón antes de que empiece (Pruebas.explorar). */
    private static final Pruebas.Explorar explorar = new Pruebas.Explorar();
    /** Al terminar la caja de música, pasan solos a la caja sorpresa. */
    public static boolean encadenar = true;
    /** Para las pruebas: el número secreto de la siguiente caja (0: al azar) y quién va primero. */
    public static int secretoFijo = 0;
    public static UUID primero;
    /** Para las pruebas: la caja siempre salta en la vuelta 2 y los bots van y vuelven al instante. */
    public static boolean rapido;

    public enum Fase {
        NADA, PASILLO, LLEGANDO, HABLANDO, SIENTAN, PRESENTA, SENTANDO, IR, ELIGE, GIRANDO, VOLVER, SALTO, AGARRA, LANZA, MUERDE, ESCUPE,
        GUARDA, FIN
    }

    private static Fase fase = Fase.NADA;
    /** Si esta vez se llega caminando hacia adelante (por el pasillo de la sala anterior a la puerta de atrás del de servicio). */
    private static boolean adelante;
    private static long t, desde, apagonFin;
    private static final Random R = new Random();

    /** Las sillas de cada pieza y el orden de los turnos (en el sentido del reloj). */
    private static final Map<UUID, Silla> sillas = new LinkedHashMap<>();
    /**
     * (2-dic, Axelis: "no quiero que los TPs directamente a la silla; que ellos se sienten") las sillas de las gradas mientras cada quien
     * escoge la suya (clic derecho), en el orden de la herradura; y cuánto se espera antes de sentar a los que falten.
     */
    private static final List<Silla> libres = new ArrayList<>();
    public static int segundosSentarse = 60;
    /** Desde cuándo se sube el telón de enfrente (-1: no se está subiendo). */
    private static long telonDesde = -1;
    private static boolean telonSubio;
    private static final List<UUID> orden = new ArrayList<>();
    private static final Map<UUID, Float> yawCentro = new HashMap<>();
    private static int idx = -1;
    private static UUID turno;
    private static String turnoNombre = "";
    /** La caja: su número secreto y cuántas vueltas lleva. */
    private static int secreto, cuenta, quiere, dadas, comidos, cuota, zapatosK, nota;
    /** Hasta cuántos comidos ya se decidió seguir (el organizador o el juego); y quién fue el último. */
    private static int decididos, cuotaAuto;
    private static String ultimoComido = "";
    /** Quienes dieron solo 1 vuelta: la próxima vez que les toque están obligados a dar 3 (aunque ya sea otra caja). */
    private static final Set<UUID> deben = new HashSet<>();
    /** Si al que tiene el turno ahora le toca dar 3. */
    private static boolean obligadoAhora;
    private static CajaSorpresa caja;
    private static Silla agarre;
    private static BlockPos foco;
    private static final List<BlockPos> puestos = new ArrayList<>();
    private static boolean lucesBajas;
    private static int sustos;
    /** Cuándo se llama al capítulo 5 (el salón de té) después de que habló el Coleccionista (0: no). */
    private static long aTe;

    private Sorpresa() {
    }

    public static void init() {
        AxelisCore.onServerTick(Sorpresa::tick);
        AxelisCore.onLogin(p -> {
            PlayerStore.Sync.toPlayer(p, KEY, estado());
            mio(Plat.server(p), p);
        });
        Actions.on(ACCION, Sorpresa::accion);
        // aquí nadie se lastima: solo se muere en la boca de Resortes
        MinecraftForge.EVENT_BUS.addListener((LivingHurtEvent e) -> {
            if (fase != Fase.NADA && fase != Fase.PASILLO && e.getEntity() instanceof ServerPlayer) {
                e.setCanceled(true);
            }
        });
        // al volver, basta con darle clic derecho a su silla
        MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (fase == Fase.VOLVER && !e.getLevel().isClientSide() && e.getEntity() instanceof ServerPlayer sp && sp.getUUID().equals(turno)
                    && e.getTarget() == sillas.get(turno)) {
                e.setCanceled(true);
                sentar(sp.server, sp, sillas.get(turno));
            }
        });
    }

    public static Fase fase() {
        return fase;
    }

    public static boolean abierta() {
        return fase != Fase.NADA;
    }

    /** ¿Puede sentarse en esa silla? Solo el que tiene turno, en la suya, al volver. */
    public static boolean puedeSentarse(ServerPlayer sp, Silla si) {
        if (fase == Fase.SIENTAN) {
            Pieza p = Evento.get(sp.server).pieza(sp);
            return p != null && p.vivo() && libres.contains(si);
        }
        return fase == Fase.VOLVER && sp.getUUID().equals(turno) && sillas.get(turno) == si;
    }

    // ------------------------------------------------------------------ del salón de la caja de música al teatrito

    /** Al terminar la caja de música: se abren las puertas de su pasillo y el Coleccionista los llama. */
    public static Component llamar(MinecraftServer s) {
        // (2-dic-2026) las parejas o equipos de la sala anterior ya no cuentan aquí (si no, siguen saliendo en la tarjeta)
        Evento.get(s).sinEquipos(s);
        if (!Complejo.construido(s, "sorpresa")) {
            return Component.translatable(MOD + ".sor.sin_mapa");
        }
        if (!Complejo.construido(s, "caja")) {
            return llegar(s);
        }
        Pruebas.cerrarOtras(s, "sorpresa");
        limpiarTodo(s);
        adelante = Adelante.hay(s, "sorpresa");
        if (adelante) {
            Adelante.abrir(s, "sorpresa", "pas_sor", true);
        } else {
            puertas(s, "pas_caj", true);
        }
        fase = Fase.PASILLO;
        desde = t;
        Evento ev = Evento.get(s);
        ev.prueba(s, Component.translatable(MOD + (adelante ? ".adelante.prueba" : ".caja.prueba_pasillo")).getString());
        ev.reloj(s, 0);
        Anuncio.titulo(s, Component.empty(), Component.translatable(MOD + (adelante ? ".adelante.titulo" : ".caja.al_pasillo")));
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA llamar");
        return null;
    }

    /** Los vivos pasan (sin que se note) del pasillo de la caja de música al del teatrito y se abren las puertas al salón. */
    public static Component llegar(MinecraftServer s) {
        // (6-dic-2026) "Llegar ya" es para la llegada: con el juego ya empezado no lo vuelve a empezar (en el ensayo un "llegar" a destiempo
        // reinició la sorpresa a medias y se saltó la decisión del organizador)
        if (fase != Fase.NADA && fase != Fase.PASILLO && fase != Fase.LLEGANDO) {
            return Component.translatable(MOD + ".sor.cmd.no");
        }
        // (2-dic-2026) las parejas o equipos de la sala anterior ya no cuentan aquí (si no, siguen saliendo en la tarjeta)
        Evento.get(s).sinEquipos(s);
        if (!Complejo.construido(s, "sorpresa")) {
            return Component.translatable(MOD + ".sor.sin_mapa");
        }
        if (fase == Fase.NADA) {
            Pruebas.cerrarOtras(s, "sorpresa");
            limpiarTodo(s);
        }
        Evento ev = Evento.get(s);
        boolean ad = Adelante.hay(s, "sorpresa");
        List<Entity> enPasillo = new ArrayList<>(), fuera = new ArrayList<>();
        for (Pieza p : ev.vivos()) {
            Entity e = Evento.entidad(s, p);
            if (e == null) {
                continue;
            }
            if (ad && Cabina.dentro(s, "pas_sor", e, Pasaje.ANCHO, Pasaje.ALTO, Pasaje.LARGO)) {
                continue; // ya llegó caminando
            }
            if (Complejo.construido(s, "caja") && Cabina.dentro(s, "pas_caj", e, Pasaje.ANCHO, Pasaje.ALTO, Pasaje.LARGO)) {
                enPasillo.add(e);
            } else {
                fuera.add(e);
            }
        }
        if (!enPasillo.isEmpty()) {
            Cabina.trasladar(s, "pas_caj", "pas_sor", enPasillo, List.of());
        }
        BlockPos c = Complejo.pos(s, "pas_sor.centro");
        int n = 0;
        for (Entity e : fuera) {
            if (c == null) {
                break;
            }
            ir(s, e, c.getX() + 0.5 - 1.5 + (n % 3) * 1.5, c.getY(), c.getZ() + 0.5 - 1 + (n / 3 % 4), 270F);
            n++;
        }
        puertas(s, "pas_caj", false);
        puertas(s, "pas_sor", true);
        fase = Fase.LLEGANDO;
        desde = t;
        ev.prueba(s, Component.translatable(MOD + ".sor.prueba").getString());
        ev.reloj(s, 0);
        Pantallas.modo(s, "apagada", "");
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA llegan pasillo={} fuera={}", enPasillo.size(), fuera.size());
        return null;
    }

    private static void puertas(MinecraftServer s, String pasillo, boolean abrir) {
        for (String lado : new String[] {".izq", ".der"}) {
            for (String h : new String[] {".a", ".b"}) {
                BlockPos p = Complejo.pos(s, pasillo + lado + h);
                if (p == null) {
                    continue;
                }
                for (BlockPos q : new BlockPos[] {p, p.above()}) {
                    BlockState st = s.overworld().getBlockState(q);
                    if (st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                            && st.getValue(net.minecraft.world.level.block.DoorBlock.OPEN) != abrir) {
                        s.overworld().setBlock(q, st.setValue(net.minecraft.world.level.block.DoorBlock.OPEN, abrir), 2 | 16);
                    }
                }
            }
        }
    }

    private static boolean enSalon(MinecraftServer s, Entity e) {
        BlockPos o = Complejo.origen(s, "sorpresa");
        if (o == null) {
            return false;
        }
        double x = e.getX() - o.getX(), z = e.getZ() - o.getZ();
        return x >= SalaSorpresa.HX0 && x <= SalaSorpresa.HX1 + 1 && z >= SalaSorpresa.HZ0 && z <= SalaSorpresa.HZ1 + 1;
    }

    // ------------------------------------------------------------------ el discurso y a las gradas

    private static void hablar(MinecraftServer s) {
        fase = Fase.HABLANDO;
        desde = t;
        BlockPos c = Complejo.pos(s, "sor.entrada");
        for (Pieza p : Evento.get(s).vivos()) {
            Entity e = Evento.entidad(s, p);
            if (e != null && c != null && !enSalon(s, e)) {
                ir(s, e, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 270F);
            }
        }
        puertas(s, "pas_sor", false);
        crearCaja(s);
        Escena.presentacion(s, "V", MOD + ".sor.titulo", MOD + ".sor.lema");
        Pantallas.soloGrande(s, true);
        // primero solo la bienvenida y que se sienten; a Resortes lo presenta ya con todos sentados (y se sube el telón)
        telon(s, true);
        Pantallas.hablar(s, "sorpresa_1", () -> sentar(s));
        Evento.get(s).prueba(s, PRUEBA);
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA habla");
    }

    private static void crearCaja(MinecraftServer s) {
        if (caja != null && caja.isAlive()) {
            return;
        }
        BlockPos b = Complejo.pos(s, "sor.caja");
        CajaSorpresa c = b == null ? null : ModRegistry.CAJA_SORPRESA.get().create(s.overworld());
        if (c != null) {
            c.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, Complejo.yaw("sor.caja"), 0F);
            c.setYHeadRot(c.getYRot());
            s.overworld().addFreshEntity(c);
            caja = c;
        }
    }

    /**
     * Se acabó la bienvenida: aparecen las sillas en las gradas y cada quien se sienta en la que quiera (clic derecho; al sentarse lo atan).
     * Los bots se sientan solos; a los que no se sienten en {@link #segundosSentarse} los sienta la caja.
     */
    public static void sentar(MinecraftServer s) {
        if (fase != Fase.HABLANDO && fase != Fase.LLEGANDO) {
            return;
        }
        if (fase == Fase.HABLANDO) {
            Pantallas.callar(s);
        }
        fase = Fase.SIENTAN;
        desde = t;
        crearCaja(s);
        telon(s, true);
        ponerSillas(s);
        Pantallas.modo(s, "texto", Component.translatable(MOD + ".sor.pantalla.sientense").getString());
        Anuncio.titulo(s, Component.empty(), Component.translatable(MOD + ".sor.sientense").withStyle(ChatFormatting.GOLD));
        Evento.get(s).reloj(s, segundosSentarse);
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA sientense sillas={}", libres.size());
    }

    /** Las sillas de las gradas (sin atar), repartidas por la herradura: una por cada pieza viva. */
    private static void ponerSillas(MinecraftServer s) {
        ServerLevel l = s.overworld();
        for (Silla si : libres) {
            si.discard();
        }
        libres.clear();
        List<Integer> usar = lugaresRepartidos(s, Evento.get(s).vivos().size());
        for (int k : usar) {
            BlockPos b = Complejo.pos(s, "sor.silla." + k);
            Silla si = b == null ? null : ModRegistry.SILLA.get().create(l);
            if (si == null) {
                continue;
            }
            float yaw = Complejo.yaw("sor.silla." + k);
            si.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, yaw, 0F);
            si.setYHeadRot(yaw);
            si.grupo = "sorpresa";
            l.addFreshEntity(si);
            libres.add(si);
        }
    }

    /** Qué sillas de la herradura se usan para {@code n} piezas (de preferencia repartidas, no todas juntas). */
    private static List<Integer> lugaresRepartidos(MinecraftServer s, int n) {
        int total = 0;
        while (Complejo.pos(s, "sor.silla." + total) != null && total < 200) {
            total++;
        }
        List<Integer> usar = new ArrayList<>();
        n = Math.min(n, total);
        if (n >= total) {
            for (int k = 0; k < total; k++) {
                usar.add(k);
            }
        } else {
            double paso = total / (double) n;
            for (int i = 0; i < n; i++) {
                usar.add((int) Math.floor(i * paso));
            }
        }
        return usar;
    }

    /** ¿Ya va sentado en una de las sillas de las gradas? */
    private static Silla sillaDe(Entity e) {
        return e != null && e.getVehicle() instanceof Silla si && libres.contains(si) ? si : null;
    }

    /** Mientras se sientan: los bots buscan silla, se ata a quien ya se sentó y, cuando ya están todos (o se acabó el tiempo), se presenta. */
    private static void sientanTick(MinecraftServer s, long dt) {
        if (t % 10 != 0) {
            return;
        }
        Evento ev = Evento.get(s);
        boolean todos = true;
        int botN = 0;
        for (Pieza p : ev.vivos()) {
            Entity e = Evento.entidad(s, p);
            if (e == null) {
                continue;
            }
            Silla si = sillaDe(e);
            if (si != null) {
                if (!si.cerrada()) {
                    si.cerrar(true, true);
                }
                continue;
            }
            todos = false;
            // los bots, uno cada medio segundo, a la silla libre más cercana
            if (p.bot && dt >= 40 + 10L * botN++) {
                Silla libre = sillaLibre(e);
                if (libre != null) {
                    sentar(s, e, libre);
                    libre.cerrar(true, false);
                }
            }
        }
        if (todos || dt >= segundosSentarse * 20L) {
            sentarTodos(s);
            presentar(s);
        }
    }

    private static Silla sillaLibre(Entity e) {
        Silla mejor = null;
        double dm = Double.MAX_VALUE;
        for (Silla si : libres) {
            if (si.isAlive() && !si.isVehicle() && si.distanceToSqr(e) < dm) {
                dm = si.distanceToSqr(e);
                mejor = si;
            }
        }
        return mejor;
    }

    /** A los que siguen parados los sienta la caja (en la silla libre más cercana) y se arma el orden de los turnos. */
    private static void sentarTodos(MinecraftServer s) {
        Evento ev = Evento.get(s);
        for (Pieza p : ev.vivos()) {
            Entity e = Evento.entidad(s, p);
            if (e != null && sillaDe(e) == null) {
                Silla libre = sillaLibre(e);
                if (libre != null) {
                    sentar(s, e, libre);
                }
            }
        }
        sillas.clear();
        orden.clear();
        yawCentro.clear();
        // el orden de los turnos es el de la herradura (el de las sillas), no el de quién se sentó primero
        for (Silla si : libres) {
            si.cerrar(true, false);
            for (Entity e : si.getPassengers()) {
                Pieza p = ev.pieza(e.getUUID());
                if (p != null && p.vivo() && !sillas.containsKey(p.id)) {
                    sillas.put(p.id, si);
                    orden.add(p.id);
                    yawCentro.put(p.id, si.getYRot());
                }
            }
        }
        // las que quedaron vacías se quitan
        for (Silla si : libres) {
            if (!si.isVehicle()) {
                si.discard();
            }
        }
        libres.clear();
        ev.reloj(s, 0);
    }

    /** Todos sentados: el Coleccionista presenta a Resortes y se sube el telón; luego explica y empiezan los turnos. */
    private static void presentar(MinecraftServer s) {
        fase = Fase.PRESENTA;
        desde = t;
        telonDesde = -1;
        telonSubio = false;
        Pantallas.hablar(s, "sorpresa_2", () -> empezar(s));
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA presenta sentados={}", orden.size());
    }

    /** Pone (cerrado) o quita de una vez el telón de enfrente del escenario. */
    private static void telon(MinecraftServer s, boolean cerrado) {
        BlockPos o = Complejo.origen(s, "sorpresa");
        if (o == null) {
            return;
        }
        ServerLevel l = s.overworld();
        BlockState tela = Complejo.estado(MOD + ":telon"), borde = Complejo.estado(MOD + ":telon_borde");
        for (int y = 3; y <= SalaSorpresa.TELON_ARRIBA; y++) {
            for (int z = SalaSorpresa.TELON_Z0; z <= SalaSorpresa.TELON_Z1; z++) {
                BlockPos q = o.offset(SalaSorpresa.TELON_X, y, z);
                BlockState st = !cerrado ? Blocks.AIR.defaultBlockState() : y == 3 ? borde : tela;
                if (st != null && l.getBlockState(q) != st) {
                    l.setBlock(q, st, 2);
                }
            }
        }
        if (cerrado) {
            telonDesde = -1;
        }
    }

    /** El telón se sube de abajo hacia arriba, una fila cada 5 ticks, con su sonido de tela. */
    private static void subirTelon(MinecraftServer s) {
        BlockPos o = Complejo.origen(s, "sorpresa");
        long dt = t - telonDesde;
        if (o == null || dt % 5 != 0) {
            return;
        }
        int y = 3 + (int) (dt / 5);
        if (y > SalaSorpresa.TELON_ARRIBA) {
            telonDesde = -1;
            return;
        }
        ServerLevel l = s.overworld();
        for (int z = SalaSorpresa.TELON_Z0; z <= SalaSorpresa.TELON_Z1; z++) {
            l.setBlock(o.offset(SalaSorpresa.TELON_X, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        l.playSound(null, o.offset(SalaSorpresa.TELON_X, y, SalaSorpresa.BZ), SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 2F, 0.7F);
    }

    /** Ya explicó: empiezan los turnos. */
    private static void empezar(MinecraftServer s) {
        if (fase != Fase.PRESENTA) {
            return;
        }
        telon(s, false);
        comidos = 0;
        // (30-nov-2026: después de cada muerte decide el organizador; esto es solo si decide el juego: 3 si son 16 o más, 2 si 8 o más)
        cuota = comer > 0 ? comer : com.coleccionista.evento.Decision.objetivoAuto(orden.size());
        cuotaAuto = cuota;
        decididos = 0;
        cuota = Math.max(1, Math.min(cuota, orden.size() - 1));
        nuevaCaja();
        idx = R.nextInt(Math.max(1, orden.size())) - 1;
        if (primero != null && orden.contains(primero)) {
            idx = orden.indexOf(primero) - 1;
        }
        primero = null;
        luces(s, true);
        limiteEn = segundosMax > 0 ? s.overworld().getGameTime() + segundosMax * 20L : -1;
        fase = Fase.SENTANDO;
        desde = t;
        apagonFin = t + 20;
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA sentados={} cuota={} secreto={} maximo={}", orden.size(), cuota, secreto, segundosMax);
    }

    /** {@code /evento sorpresa secreto <n>}: la caja salta en la vuelta n (la de ahora, si todavía no pasa de ahí, y la siguiente). */
    public static void secreto(int n) {
        secretoFijo = n;
        if (fase != Fase.NADA && n > cuenta) {
            secreto = n;
        }
    }

    private static void nuevaCaja() {
        secreto = rapido ? 2 : secretoFijo > 0 ? secretoFijo : 3 + R.nextInt(10);
        secretoFijo = 0;
        cuenta = 0;
    }

    // ------------------------------------------------------------------ los turnos

    /** Al siguiente vivo de la herradura: su silla gira hacia el escenario y se le sueltan las correas. */
    private static void siguiente(MinecraftServer s) {
        Evento ev = Evento.get(s);
        boolean tiempo = limiteEn > 0 && s.overworld().getGameTime() >= limiteEn;
        if (com.coleccionista.evento.Decision.pendiente("sorpresa")) {
            return;
        }
        // cayó alguien desde la última vez: ¿que caiga otro o ya? (el organizador; si no hay, el juego)
        if (comidos > decididos && ev.vivos().size() > 1 && !tiempo) {
            decididos = comidos;
            int vivosAqui = 0;
            for (UUID id : orden) {
                Pieza q = ev.pieza(id);
                vivosAqui += q != null && q.vivo() ? 1 : 0;
            }
            com.coleccionista.evento.Decision.tras(s, "sorpresa", ultimoComido, comidos, vivosAqui, cuotaAuto, () -> {
                cuota = Integer.MAX_VALUE;
                // (2-dic, Axelis: le dio "seguir" y aun así se acabó) si el organizador pide otro, ya no cuenta el límite de tiempo
                limiteEn = -1;
                siguiente(s);
            }, () -> {
                cuota = comidos;
                siguiente(s);
            });
            return;
        }
        if (comidos >= cuota || ev.vivos().size() <= 1 || tiempo) {
            if (tiempo && comidos < cuota) {
                Anuncio.todos(s, Anuncio.coleccionista(Component.translatable(MOD + ".sor.chat.tiempo")));
                Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA se_acabo_el_tiempo comidos={}/{}", comidos, cuota);
            }
            limiteEn = -1;
            terminar(s);
            return;
        }
        UUID id = null;
        for (int k = 0; k < orden.size(); k++) {
            idx = (idx + 1) % orden.size();
            Pieza p = ev.pieza(orden.get(idx));
            if (p != null && p.vivo() && Evento.entidad(s, p) != null) {
                id = p.id;
                break;
            }
        }
        if (id == null) {
            terminar(s);
            return;
        }
        turno = id;
        Pieza pt = ev.pieza(id);
        turnoNombre = pt == null ? "" : pt.nombre;
        obligadoAhora = deben.contains(id);
        quiere = 0;
        dadas = 0;
        fase = Fase.IR;
        desde = t;
        Silla si = sillas.get(id);
        BlockPos sub = Complejo.pos(s, "sor.subida");
        if (si != null && sub != null) {
            float yaw = (float) Math.toDegrees(Math.atan2(-(sub.getX() + 0.5 - si.getX()), sub.getZ() + 0.5 - si.getZ()));
            si.girarA(yaw, 4F);
            si.cerrar(false, true);
        }
        Entity e = Evento.entidad(s, ev.pieza(id));
        foco(s, si);
        Pieza p = ev.pieza(id);
        ev.reloj(s, segundosIr);
        Pantallas.modo(s, "texto", Component.translatable(MOD + ".sor.pantalla.turno", p == null ? "?" : p.nombre).getString());
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            sp.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.get(), SoundSource.MASTER, 0.7F, sp.getUUID().equals(id) ? 0.5F : 0.8F);
            mio(s, sp);
        }
        if (e instanceof ServerPlayer sp) {
            sp.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.MASTER, 1F, 1F);
        }
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA turno {} obligado={}", p == null ? id : p.nombre, obligadoAhora);
    }

    /** Llegó a la manivela: se queda parado ahí, mirando la caja, y elige (los bots solos). */
    private static void llegoACaja(MinecraftServer s, Entity e) {
        BlockPos m = Complejo.pos(s, "sor.manivela");
        if (m != null) {
            ir(s, e, m.getX() + 0.5, m.getY(), m.getZ() + 0.5, Complejo.yaw("sor.manivela"));
        }
        fase = Fase.ELIGE;
        desde = t;
        Evento.get(s).reloj(s, segundosElegir);
        if (e instanceof ServerPlayer sp) {
            mio(s, sp);
        }
        enviar(s);
    }

    /** Cuántas vueltas le da (1, 2 o 3; si está obligado, 3). */
    public static boolean elegir(MinecraftServer s, int n) {
        if (fase != Fase.ELIGE || n < 1 || n > 3 || obligadoAhora && n != 3) {
            return false;
        }
        quiere = n;
        dadas = 0;
        fase = Fase.GIRANDO;
        desde = t;
        Evento.get(s).reloj(s, 0);
        Pieza p = Evento.get(s).pieza(turno);
        Anuncio.todos(s, Component.translatable(MOD + ".sor.chat.vueltas", p == null ? "?" : p.nombre, n).withStyle(ChatFormatting.GOLD));
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            mio(s, sp);
        }
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA vueltas {} {} (cuenta={} secreto={})", p == null ? turno : p.nombre, n, cuenta, secreto);
        return true;
    }

    /** Una vuelta de la manivela (cada {@link CajaSorpresa#TICKS_VUELTA} ticks), con la música; si llega al número secreto, ¡salta! */
    private static void vuelta(MinecraftServer s) {
        if (caja != null) {
            caja.vuelta();
        }
        cuenta++;
        dadas++;
        sonidoCaja(s, SoundEvents.LEVER_CLICK, 1.2F, 0.6F);
        if (cuenta >= secreto) {
            salta(s);
            return;
        }
        if (dadas >= quiere) {
            // listo: a su silla (y si dio 1, la próxima vez que le toque da 3; si ya dio 3, queda libre)
            if (quiere == 1) {
                deben.add(turno);
            } else {
                deben.remove(turno);
            }
            fase = Fase.VOLVER;
            desde = t;
            Evento.get(s).reloj(s, segundosVolver);
            for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
                mio(s, sp);
            }
            enviar(s);
            Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA se_salva cuenta={} debe_tres={}", cuenta, quiere == 1);
        }
    }

    /** La música de la caja: una melodía de feria, lenta y desafinada, nota por nota mientras gira la manivela. */
    private static final int[] MELODIA = {12, 15, 19, 15, 12, 15, 19, 22, 20, 19, 15, 12, 11, 14, 17, 14, 11, 14, 17, 20, 19, 17, 14, 11};

    private static void musica(MinecraftServer s) {
        int n = MELODIA[nota++ % MELODIA.length];
        float tono = (float) Math.pow(2, (n - 12) / 12.0) * (0.97F + R.nextFloat() * 0.04F);
        sonidoCaja(s, SoundEvents.NOTE_BLOCK_CHIME.get(), 1.4F, tono);
        sonidoCaja(s, SoundEvents.NOTE_BLOCK_BELL.get(), 0.5F, tono * 0.5F);
    }

    private static void sonidoCaja(MinecraftServer s, SoundEvent e, float vol, float tono) {
        if (caja != null) {
            s.overworld().playSound(null, caja.getX(), caja.getY() + 1.5, caja.getZ(), e, SoundSource.HOSTILE, vol, tono);
        }
    }

    private static SoundEvent propio(String id) {
        return SoundEvent.createVariableRangeEvent(new ResourceLocation(MOD, id));
    }

    // ------------------------------------------------------------------ ¡sorpresa!

    private static void salta(MinecraftServer s) {
        fase = Fase.SALTO;
        desde = t;
        if (caja != null) {
            caja.estado(CajaSorpresa.SALTO);
        }
        Evento ev = Evento.get(s);
        Pieza p = ev.pieza(turno);
        Entity e = p == null ? null : Evento.entidad(s, p);
        sonidoCaja(s, SoundEvents.PISTON_EXTEND, 3F, 0.5F);
        sonidoCaja(s, propio("sor_salta"), 4F, 1F);
        sonidoCaja(s, SoundEvents.WITCH_CELEBRATE, 3F, 0.6F);
        sonidoCaja(s, SoundEvents.EVOKER_PREPARE_ATTACK, 3F, 0.7F);
        sonidoCaja(s, propio("caja_compuerta"), 2F, 1.6F);
        if (caja != null) {
            s.overworld().sendParticles(ParticleTypes.POOF, caja.getX(), caja.getY() + 2.6, caja.getZ(), 30, 0.8, 0.4, 0.8, 0.05);
        }
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            Fx.shake(sp, 0.8F, 10);
            sp.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.MASTER, 1F, 1.4F);
        }
        // quien le dio cuerda se queda tieso (ya no se puede ir)
        if (e != null) {
            Silla si = ModRegistry.SILLA.get().create(s.overworld());
            if (si != null) {
                si.moveTo(e.getX(), e.getY() - 0.1, e.getZ(), Complejo.yaw("sor.manivela"), 0F);
                si.oculta(true);
                si.grupo = "sorpresa";
                s.overworld().addFreshEntity(si);
                sentar(s, e, si);
                si.cerrar(true, false);
                agarre = si;
            }
        }
        Anuncio.titulo(s, Component.translatable(MOD + ".sor.sorpresa").withStyle(ChatFormatting.DARK_RED), Component.empty());
        Pantallas.modo(s, "estatica", "");
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA salta {} en_vuelta={}", p == null ? turno : p.nombre, cuenta);
    }

    private static void sangre(MinecraftServer s, Vec3 c, int cuanta, double abre) {
        ServerLevel l = s.overworld();
        DustParticleOptions rojo = new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.03F), 1.8F);
        DustParticleOptions oscuro = new DustParticleOptions(new Vector3f(0.3F, 0.0F, 0.02F), 2.4F);
        l.sendParticles(rojo, c.x, c.y, c.z, cuanta, abre, abre, abre, 0.08);
        l.sendParticles(oscuro, c.x, c.y - 0.3, c.z, cuanta / 2, abre * 1.3, abre, abre * 1.3, 0.03);
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), c.x, c.y, c.z, cuanta, abre * 0.8,
                abre * 0.5, abre * 0.8, 0.35);
    }

    /** Manchas de sangre en el escenario, enfrente de la caja. */
    private static void mancharEscenario(MinecraftServer s, int cuantas) {
        ServerLevel l = s.overworld();
        BlockPos m = Complejo.pos(s, "sor.manivela");
        if (m == null) {
            return;
        }
        for (int i = 0; i < cuantas; i++) {
            BlockPos q = m.offset(R.nextInt(5) - 1, 0, R.nextInt(5) - 2);
            BlockState st = Complejo.estado("coleccionista:sangre[facing=" + new String[] {"north", "east", "south", "west"}[R.nextInt(4)] + "]");
            if (st != null && l.getBlockState(q).isAir() && l.getBlockState(q.below()).isSolidRender(l, q.below())) {
                l.setBlock(q, st, 2);
                puestos.add(q);
            }
        }
    }

    // ------------------------------------------------------------------ cada tick

    private static void tick(MinecraftServer s) {
        if (fase == Fase.NADA) {
            return;
        }
        Evento ev = Evento.get(s);
        if (ev.fase() == Evento.Fase.PAUSA) {
            return;
        }
        t++;
        long dt = t - desde;
        switch (fase) {
            case PASILLO -> {
                String pas = adelante ? "pas_sor" : "pas_caj";
                if (t % 10 == 0) {
                    boolean todos = true;
                    int n = 0;
                    for (Pieza p : ev.vivos()) {
                        Entity e = Evento.entidad(s, p);
                        if (e == null) {
                            continue;
                        }
                        n++;
                        boolean dentro = Cabina.dentro(s, pas, e, Pasaje.ANCHO, Pasaje.ALTO, Pasaje.LARGO);
                        if (p.bot && !dentro && dt >= 60) {
                            BlockPos c = Complejo.pos(s, pas + ".centro");
                            if (c != null) {
                                ir(s, e, c.getX() + 0.5 + R.nextInt(3) - 1, c.getY(), c.getZ() + 0.5 + R.nextInt(3) - 1, 90F);
                                dentro = true;
                            }
                        }
                        todos &= dentro;
                    }
                    if (n > 0 && todos || dt >= esperaPasillo) {
                        BlockPos c = Complejo.pos(s, pas + ".centro");
                        for (Pieza p : ev.vivos()) {
                            Entity e = Evento.entidad(s, p);
                            if (e != null && c != null && !Cabina.dentro(s, pas, e, Pasaje.ANCHO, Pasaje.ALTO, Pasaje.LARGO)) {
                                ir(s, e, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 90F);
                            }
                        }
                        if (adelante) {
                            Adelante.abrir(s, "sorpresa", "pas_sor", false);
                        } else {
                            puertas(s, pas, false);
                        }
                        fase = Fase.LLEGANDO;
                        desde = t + 1000000;
                        apagonFin = t + (adelante ? 30 : 50);
                    }
                }
            }
            case LLEGANDO -> {
                if (desde > t && t >= apagonFin) {
                    desde = t + 2000000;
                    apagonFin = Long.MAX_VALUE;
                    if (adelante) {
                        llegar(s);
                    } else {
                        Apagon.hacer(s, s.getPlayerList().getPlayers(), 60, () -> llegar(s));
                    }
                    break;
                }
                if (desde <= t && t % 10 == 0) {
                    boolean todos = true;
                    int n = 0;
                    for (Pieza p : ev.vivos()) {
                        Entity e = Evento.entidad(s, p);
                        if (e == null) {
                            continue;
                        }
                        n++;
                        if (p.bot && !enSalon(s, e) && dt >= 60) {
                            BlockPos c = Complejo.pos(s, "sor.entrada");
                            if (c != null) {
                                ir(s, e, c.getX() + 0.5 + R.nextInt(3), c.getY(), c.getZ() + 0.5 - 2 + R.nextInt(5), 270F);
                            }
                        }
                        todos &= enSalon(s, e);
                    }
                    if (explorar.listo(s, n > 0 && todos, dt >= esperaSalon, t)) {
                        hablar(s);
                    }
                }
            }
            case SENTANDO -> {
                if (t >= apagonFin) {
                    siguiente(s);
                }
            }
            case SIENTAN -> sientanTick(s, dt);
            case PRESENTA -> {
                // "Les presento a mi amigo más viejo…": se sube el telón
                if (!telonSubio && Pantallas.clave().endsWith(".sorpresa.amigo")) {
                    telonSubio = true;
                    telonDesde = t;
                    sonidoCaja(s, SoundEvents.WOOL_PLACE, 3F, 0.5F);
                }
                if (telonDesde >= 0) {
                    subirTelon(s);
                }
            }
            case IR -> irTick(s, dt);
            case ELIGE -> {
                quieto(s);
                Pieza p = ev.pieza(turno);
                if (p != null && p.bot && dt == 40) {
                    elegir(s, obligadoAhora ? 3 : eleccionBot());
                } else if (dt >= segundosElegir * 20L) {
                    elegir(s, obligadoAhora ? 3 : 1);
                }
            }
            case GIRANDO -> {
                quieto(s);
                if (dt % CajaSorpresa.TICKS_VUELTA == 0) {
                    vuelta(s);
                }
                if (fase == Fase.GIRANDO && dt % 8 == 2) {
                    musica(s);
                }
            }
            case VOLVER -> volverTick(s, dt);
            case SALTO -> {
                if (dt == 8 && caja != null) {
                    sonidoCaja(s, SoundEvents.GOAT_SCREAMING_PREPARE_RAM, 3F, 0.5F);
                }
                if (dt >= CajaSorpresa.T_SALTO) {
                    fase = Fase.AGARRA;
                    desde = t;
                    if (caja != null) {
                        caja.estado(CajaSorpresa.AGARRA);
                        sonidoCaja(s, SoundEvents.ZOMBIE_INFECT, 3F, 0.5F);
                    }
                    enviar(s);
                }
            }
            case AGARRA -> {
                // (2-dic: ya sin manos) la cabeza se lanza y lo atrapa con los dientes: lo jala hasta su boca
                if (dt == 10 && agarre != null && caja != null) {
                    Vec3 b = caja.boca();
                    agarre.irA(new Vec3(b.x, b.y - 1.3, b.z), 0.3);
                    for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
                        if (sp.getUUID().equals(turno)) {
                            sp.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.MASTER, 1F, 1.8F);
                            Fx.shake(sp, 1.4F, 20);
                        }
                    }
                    sonidoCaja(s, SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, 2F, 0.5F);
                }
                if (dt >= CajaSorpresa.T_AGARRA) {
                    fase = Fase.LANZA;
                    desde = t;
                    if (caja != null) {
                        caja.estado(CajaSorpresa.LANZA);
                    }
                    enviar(s);
                }
            }
            case LANZA -> {
                // lo avienta para arriba... y lo cacha con la boca abierta
                if (dt == 5 && agarre != null && caja != null) {
                    Vec3 b = caja.boca();
                    agarre.irA(new Vec3(b.x, b.y + 3.2, b.z), 0.55);
                    sonidoCaja(s, SoundEvents.PLAYER_ATTACK_SWEEP, 3F, 0.5F);
                    sonidoCaja(s, SoundEvents.WITCH_CELEBRATE, 2.5F, 0.5F);
                }
                if (dt == 18 && agarre != null && caja != null) {
                    Vec3 b = caja.boca();
                    agarre.irA(new Vec3(b.x, b.y - 1.0, b.z), 0.45);
                }
                if (dt >= CajaSorpresa.T_LANZA) {
                    morder(s);
                }
            }
            case MUERDE -> {
                // mastica: crujidos y sangre que escurre de la boca
                if (dt > 4 && dt % 9 == 2 && caja != null) {
                    if (dt % 27 == 2) {
                        sonidoCaja(s, propio("sor_mordida"), 2.5F, 0.85F + R.nextFloat() * 0.3F);
                    }
                    sonidoCaja(s, SoundEvents.GENERIC_EAT, 3F, 0.5F + R.nextFloat() * 0.2F);
                    sonidoCaja(s, SoundEvents.SKELETON_HURT, 1.6F, 0.4F);
                    sonidoCaja(s, SoundEvents.SLIME_SQUISH, 2F, 0.5F);
                    Vec3 b = caja.boca();
                    sangre(s, b.add(0, -0.4, 0), 18, 0.35);
                }
                if (dt == 30 || dt == 55) {
                    mancharEscenario(s, 2);
                }
                if (dt >= CajaSorpresa.T_MUERDE) {
                    fase = Fase.ESCUPE;
                    desde = t;
                    BlockPos z = Complejo.pos(s, "sor.zapatos." + zapatosK);
                    if (caja != null) {
                        if (z != null) {
                            caja.zapatosA(new Vec3(z.getX() + 0.5, z.getY(), z.getZ() + 0.5));
                        }
                        caja.estado(CajaSorpresa.ESCUPE);
                    }
                    enviar(s);
                }
            }
            case ESCUPE -> {
                if (dt == 8) {
                    sonidoCaja(s, SoundEvents.LLAMA_SPIT, 3F, 0.5F);
                    sonidoCaja(s, SoundEvents.PLAYER_BURP, 2.5F, 0.5F);
                    if (caja != null) {
                        sangre(s, caja.boca(), 25, 0.3);
                    }
                }
                if (dt == 22) {
                    // los zapatos caen en su lugar, al frente del escenario
                    BlockPos z = Complejo.pos(s, "sor.zapatos." + zapatosK);
                    String[] lados = {"south", "west", "north", "east"};
                    BlockState st = Complejo.estado("coleccionista:zapatos[facing="
                            + lados[Math.floorMod(Math.round(Complejo.yaw("sor.zapatos." + zapatosK) / 90F), 4)] + "]");
                    if (z != null && st != null && s.overworld().getBlockState(z).isAir()) {
                        s.overworld().setBlock(z, st, 2);
                        puestos.add(z);
                        s.overworld().playSound(null, z, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.HOSTILE, 2F, 0.7F);
                        s.overworld().playSound(null, z, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 2F, 0.6F);
                        BlockState mancha = Complejo.estado("coleccionista:sangre[facing=north]");
                        for (BlockPos q : new BlockPos[] {z.east(), z.south()}) {
                            if (mancha != null && s.overworld().getBlockState(q).isAir()
                                    && s.overworld().getBlockState(q.below()).isSolidRender(s.overworld(), q.below())) {
                                s.overworld().setBlock(q, mancha, 2);
                                puestos.add(q);
                            }
                        }
                        s.overworld().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                                z.getX() + 0.5, z.getY() + 0.2, z.getZ() + 0.5, 12, 0.2, 0.1, 0.2, 0.1);
                    }
                    zapatosK++;
                }
                if (dt >= CajaSorpresa.T_ESCUPE) {
                    fase = Fase.GUARDA;
                    desde = t;
                    if (caja != null) {
                        caja.estado(CajaSorpresa.GUARDA);
                    }
                    enviar(s);
                }
            }
            case FIN -> {
                if (aTe > 0 && t >= aTe) {
                    aTe = 0;
                    // primero se suelta a todos de sus sillas, luego llama el salón de té
                    for (Silla si : sillas.values()) {
                        si.soltar();
                    }
                    Piano.llamar(s);
                    return;
                }
            }
            case GUARDA -> {
                if (dt == 22) {
                    sonidoCaja(s, SoundEvents.CHEST_CLOSE, 3F, 0.5F);
                    sonidoCaja(s, SoundEvents.ANVIL_LAND, 1F, 0.6F);
                }
                if (dt >= CajaSorpresa.T_GUARDA) {
                    if (caja != null) {
                        caja.estado(CajaSorpresa.CERRADA);
                    }
                    nuevaCaja();
                    Pantallas.modo(s, "apagada", "");
                    siguiente(s);
                }
            }
            default -> {
            }
        }
        if (t % 20 == 0 && sillas.size() > 0) {
            vigilarSillas(s);
        }
        if (t % 40 == 0) {
            enviar(s);
        }
    }

    /** ¡Ñam! Se lo come: la mordida, la sangre, y la pieza queda eliminada (no deja cuerpo: solo sus zapatos). */
    private static void morder(MinecraftServer s) {
        fase = Fase.MUERDE;
        desde = t;
        if (caja != null) {
            caja.estado(CajaSorpresa.MUERDE);
        }
        Evento ev = Evento.get(s);
        Pieza p = ev.pieza(turno);
        Entity e = p == null ? null : Evento.entidad(s, p);
        sonidoCaja(s, SoundEvents.EVOKER_FANGS_ATTACK, 3F, 0.5F);
        sonidoCaja(s, propio("sor_mordida"), 4F, 1F);
        sonidoCaja(s, SoundEvents.PLAYER_ATTACK_CRIT, 3F, 0.5F);
        // ¡pam!: el que se come ve la cara de Resortes de golpe en toda la pantalla (el screamer). Los demás se llevan el susto sin
        // dejar de ver cómo se lo come: el golpe de sonido, la sacudida y un destello rojo en las orillas de la pantalla.
        sustos++;
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            boolean victima = sp.getUUID().equals(turno);
            CompoundTag su = new CompoundTag();
            su.putInt("n", sustos);
            su.putLong("en", s.overworld().getGameTime());
            su.putBoolean("cara", victima);
            PlayerStore.Sync.toPlayer(sp, KEY + "_susto", su);
            sp.playNotifySound(propio("sor_susto"), SoundSource.MASTER, victima ? 1.4F : 0.8F, 1F);
        }
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA susto cara={}", turno);
        sonidoCaja(s, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.5F, 0.6F);
        if (caja != null) {
            sangre(s, caja.boca(), 90, 0.6);
        }
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            Fx.shake(sp, 1.3F, 14);
            if (e != null && sp.distanceToSqr(e) < 40 * 40) {
                Fx.flash(sp, 0x60A00010, 4);
            }
        }
        mancharEscenario(s, 4);
        if (p != null) {
            Cuerpos.SIN_CUERPO.add(p.id);
            String motivo = Component.translatable(MOD + ".sor.motivo").getString();
            if (ev.eliminarEnPrueba(s, p, motivo)) {
                comidos++;
                ultimoComido = p.nombre;
                Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA come {} {} comidos={}/{}", p.etiqueta(), p.nombre, comidos, cuota);
            } else {
                Cuerpos.SIN_CUERPO.remove(p.id);
                Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA perdona {}", p.nombre);
            }
        }
        if (agarre != null) {
            agarre.soltar();
            agarre.discard();
            agarre = null;
        }
        // si no se lo comió (la regla de los pocos), regresa a su silla
        if (p != null && p.vivo() && e != null) {
            sentar(s, e, sillas.get(p.id));
        }
        Silla si = p == null ? null : sillas.get(p.id);
        if (si != null && (p == null || !p.vivo())) {
            si.soltar();
            si.cerrar(false, false);
        }
        foco(s, null);
        enviar(s);
    }

    private static int eleccionBot() {
        float x = R.nextFloat();
        return x < 0.4F ? 1 : x < 0.75F ? 2 : 3;
    }

    /** Camino a la caja: los bots bajan y suben solos; a los que no llegan, al acabarse el tiempo la caja los lleva. */
    private static void irTick(MinecraftServer s, long dt) {
        Evento ev = Evento.get(s);
        Pieza p = ev.pieza(turno);
        Entity e = p == null || !p.vivo() ? null : Evento.entidad(s, p);
        if (e == null) {
            siguiente(s);
            return;
        }
        BlockPos m = Complejo.pos(s, "sor.manivela"), sub = Complejo.pos(s, "sor.subida");
        if (m == null) {
            return;
        }
        double dx = e.getX() - (m.getX() + 0.5), dz = e.getZ() - (m.getZ() + 0.5);
        boolean ahi = dx * dx + dz * dz < 1.6 * 1.6 && e.getY() > m.getY() - 0.6;
        if (ahi) {
            llegoACaja(s, e);
            return;
        }
        // cuando la silla ya giró hacia el escenario, lo levanta (a todos: personas y bots); queda parado frente a ella
        if (dt == 30) {
            Silla si = sillas.get(p.id);
            if (si != null && e.getVehicle() == si) {
                si.soltar();
                Vec3 f = Vec3.directionFromRotation(0, si.getYRot()).scale(0.9);
                BlockPos q = BlockPos.containing(si.getX() + f.x, si.getY() + 0.1, si.getZ() + f.z);
                if (s.overworld().getBlockState(q).getCollisionShape(s.overworld(), q).isEmpty()
                        && s.overworld().getBlockState(q.above()).getCollisionShape(s.overworld(), q.above()).isEmpty()) {
                    ir(s, e, si.getX() + f.x, si.getY(), si.getZ() + f.z, si.getYRot());
                }
                s.overworld().playSound(null, si.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.8F, 0.8F);
            }
        }
        if (p.bot) {
            if (dt > 30 && e instanceof PiezaBot b && dt % 20 == 10) {
                BlockPos a = dt < 120 && sub != null ? sub : m;
                b.getNavigation().moveTo(a.getX() + 0.5, a.getY(), a.getZ() + 0.5, 1.0);
            }
            if (dt >= (rapido ? 20 : 260)) {
                llegoACaja(s, e);
            }
            return;
        }
        if (dt >= segundosIr * 20L) {
            llegoACaja(s, e);
        }
    }

    /** De regreso a su silla: se sienta solo (clic derecho, o al llegar junto a ella); si no, al acabarse el tiempo la caja lo sienta. */
    private static void volverTick(MinecraftServer s, long dt) {
        Evento ev = Evento.get(s);
        Pieza p = ev.pieza(turno);
        Entity e = p == null || !p.vivo() ? null : Evento.entidad(s, p);
        Silla si = p == null ? null : sillas.get(p.id);
        if (e == null || si == null) {
            siguiente(s);
            return;
        }
        if (e.getVehicle() == si) {
            sentado(s, si);
            return;
        }
        double d = e.distanceToSqr(si);
        if (p.bot && e instanceof PiezaBot b && dt % 20 == 10) {
            BlockPos sub = Complejo.pos(s, "sor.subida");
            if (dt < 60 && sub != null) {
                b.getNavigation().moveTo(sub.getX() + 0.5, sub.getY(), sub.getZ() + 0.5, 1.0);
            } else {
                b.getNavigation().moveTo(si.getX(), si.getY(), si.getZ(), 1.0);
            }
        }
        if (d < 1.3 * 1.3 || dt >= (p.bot ? (rapido ? 20 : 240) : segundosVolver * 20L)) {
            sentar(s, e, si);
            sentado(s, si);
        }
    }

    /** Ya volvió: se cierran las correas, la silla vuelve a mirar al centro y sigue el siguiente. */
    private static void sentado(MinecraftServer s, Silla si) {
        si.cerrar(true, true);
        Float y = yawCentro.get(turno);
        if (y != null) {
            si.girarA(y, 4F);
        }
        foco(s, null);
        fase = Fase.SENTANDO;
        desde = t;
        apagonFin = t + 40;
        Evento.get(s).reloj(s, 0);
        enviar(s);
    }

    /** Mientras le da cuerda, no se mueve de la manivela. */
    private static void quieto(MinecraftServer s) {
        Pieza p = Evento.get(s).pieza(turno);
        Entity e = p == null ? null : Evento.entidad(s, p);
        BlockPos m = Complejo.pos(s, "sor.manivela");
        if (e == null || m == null || e.getVehicle() != null) {
            return;
        }
        double dx = e.getX() - (m.getX() + 0.5), dz = e.getZ() - (m.getZ() + 0.5);
        if (dx * dx + dz * dz > 0.8 * 0.8) {
            ir(s, e, m.getX() + 0.5, m.getY(), m.getZ() + 0.5, Complejo.yaw("sor.manivela"));
        }
    }

    /** Nadie se levanta de su silla (menos el que tiene turno), y quien se reconecta vuelve a su lugar. */
    private static void vigilarSillas(MinecraftServer s) {
        Evento ev = Evento.get(s);
        for (Map.Entry<UUID, Silla> e : sillas.entrySet()) {
            if (e.getKey().equals(turno) && fase != Fase.SENTANDO) {
                continue;
            }
            Pieza p = ev.pieza(e.getKey());
            Entity ent = p == null || !p.vivo() ? null : Evento.entidad(s, p);
            Silla si = e.getValue();
            if (ent != null && si.isAlive() && ent.getVehicle() != si && fase != Fase.NADA && fase != Fase.FIN && fase != Fase.HABLANDO
                    && fase != Fase.LLEGANDO && fase != Fase.PASILLO) {
                sentar(s, ent, si);
                si.cerrar(true, false);
            }
        }
    }

    // ------------------------------------------------------------------ luces

    private static void luces(MinecraftServer s, boolean bajas) {
        if (lucesBajas == bajas) {
            return;
        }
        lucesBajas = bajas;
        ServerLevel l = s.overworld();
        for (int i = 0; i < 400; i++) {
            BlockPos p = Complejo.pos(s, "sor.luz." + i);
            if (p == null) {
                break;
            }
            int nivel = Math.round(Complejo.yaw("sor.luz." + i));
            // la luz fuerte de arriba de la caja (13) no se baja: la caja siempre se ve
            int n = bajas && nivel < 13 ? Math.max(2, nivel / 3) : nivel;
            BlockState st = l.getBlockState(p);
            if (st.isAir() || st.is(Blocks.LIGHT)) {
                l.setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, n), 2);
            }
        }
    }

    private static void foco(MinecraftServer s, Entity silla) {
        ServerLevel l = s.overworld();
        if (foco != null && l.getBlockState(foco).is(Blocks.LIGHT)) {
            l.setBlock(foco, Blocks.AIR.defaultBlockState(), 2);
        }
        foco = null;
        if (silla == null) {
            return;
        }
        BlockPos p = BlockPos.containing(silla.getX(), silla.getY() + 3, silla.getZ());
        if (l.getBlockState(p).isAir()) {
            l.setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15), 2);
            foco = p;
        }
    }

    // ------------------------------------------------------------------ el final

    public static boolean terminar(MinecraftServer s) {
        if (fase == Fase.NADA || fase == Fase.FIN) {
            return false;
        }
        Pantallas.callar(s);
        fase = Fase.FIN;
        desde = t;
        turno = null;
        Evento ev = Evento.get(s);
        ev.reloj(s, 0);
        for (Silla si : sillas.values()) {
            si.cerrar(false);
        }
        foco(s, null);
        luces(s, false);
        if (caja != null && caja.estado() != CajaSorpresa.CERRADA) {
            caja.estado(CajaSorpresa.CERRADA);
        }
        Pantallas.hablar(s, "sorpresa_fin", () -> {
            Evento.get(s).prueba(s, Component.translatable(MOD + ".sor.fin_capitulo").getString());
            Coleccionista.LOGGER.info("COLECCIONISTA_CAPITULO4 fin vivos={}", Evento.get(s).vivos().size());
            // "los que siguen enteros…": el capítulo 5 (30-nov-2026: el piano antes que el té; se abre el pasillo hacia el salón de baile)
            if (Piano.encadenar && Complejo.construido(s, "piano") && fase == Fase.FIN) {
                aTe = t + 60;
            }
        });
        Anuncio.titulo(s, Component.translatable(MOD + ".sor.fin.titulo"), Component.translatable(MOD + ".sor.fin.sub", comidos));
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            mio(s, sp);
        }
        enviar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_SORPRESA fin comidos={} vivos={}", comidos, ev.vivos().size());
        return true;
    }

    // ------------------------------------------------------------------ lo que mandan los clientes

    private static void accion(ServerPlayer p, CompoundTag d) {
        MinecraftServer s = p.server;
        String que = d.getString("que");
        if ("vueltas".equals(que) && p.getUUID().equals(turno)) {
            elegir(s, d.getInt("n"));
        }
    }

    // ------------------------------------------------------------------ el estado para los clientes

    public static CompoundTag estado() {
        CompoundTag e = new CompoundTag();
        e.putString("fase", fase.name());
        e.putInt("comidos", comidos);
        // (si el organizador dijo "que caiga otro", ya no hay un total: solo cuántos van)
        e.putInt("cuota", cuota == Integer.MAX_VALUE ? -1 : cuota);
        e.putBoolean("obligado", (fase == Fase.IR || fase == Fase.ELIGE) && obligadoAhora);
        if (turno != null) {
            e.putUUID("turno", turno);
            e.putString("nombre", turnoNombre);
        }
        if (fase == Fase.GIRANDO) {
            e.putInt("quiere", quiere);
            e.putInt("dadas", dadas);
        }
        return e;
    }

    private static void enviar(MinecraftServer s) {
        PlayerStore.Sync.toAll(s, KEY, estado());
    }

    /** Lo de cada pieza: si le toca, a dónde va y si tiene que elegir (y si está obligado a dar 3). */
    private static void mio(MinecraftServer s, ServerPlayer sp) {
        CompoundTag d = new CompoundTag();
        if (fase != Fase.NADA && sp.getUUID().equals(turno)) {
            d.putBoolean("turno", true);
            d.putBoolean("elige", fase == Fase.ELIGE);
            d.putBoolean("obligado", obligadoAhora);
            d.putInt("segundos", segundosElegir);
        }
        PlayerStore.Sync.toPlayer(sp, KEY_MIO, d);
    }

    public static String resumen() {
        return fase.name() + " comidos=" + comidos + "/" + cuota + " cuenta=" + cuenta + " secreto=" + secreto + " deben_tres=" + deben.size();
    }

    /** A dónde ir: al pasillo, al salón, a la caja (si te toca) o de regreso a tu silla. */
    public static Objetivo.Meta objetivo(MinecraftServer s, ServerPlayer sp) {
        if (fase == Fase.PASILLO && adelante) {
            Objetivo.Meta m = Adelante.meta(s, sp, "sorpresa", "pas_sor");
            if (m != null) {
                return m;
            }
        } else if (fase == Fase.PASILLO && !Cabina.dentro(s, "pas_caj", sp, Pasaje.ANCHO, Pasaje.ALTO, Pasaje.LARGO)) {
            return Objetivo.Meta.en(Complejo.pos(s, "pas_caj.centro"), 1.5, MOD + ".obj.pasillo");
        }
        if (fase == Fase.LLEGANDO && desde <= t && !enSalon(s, sp)) {
            return Objetivo.Meta.en(Complejo.pos(s, "sor.entrada"), 1.5, MOD + ".obj.teatro");
        }
        if (fase == Fase.SIENTAN && sillaDe(sp) == null) {
            Silla libre = sillaLibre(sp);
            if (libre != null) {
                return Objetivo.Meta.en(libre.blockPosition(), 1.0, MOD + ".obj.silla");
            }
        }
        if (sp.getUUID().equals(turno)) {
            if (fase == Fase.IR) {
                return Objetivo.Meta.en(Complejo.pos(s, "sor.manivela"), 1.2, MOD + ".obj.manivela");
            }
            Silla si = sillas.get(turno);
            if (fase == Fase.VOLVER && si != null) {
                return Objetivo.Meta.en(si.blockPosition(), 1.0, MOD + ".obj.tu_silla");
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ utilidades

    private static void ir(MinecraftServer s, Entity e, double x, double y, double z, float yaw) {
        e.stopRiding();
        e.fallDistance = 0;
        if (e instanceof ServerPlayer sp) {
            sp.teleportTo(s.overworld(), x, y, z, yaw, 0F);
        } else {
            if (e instanceof PiezaBot b) {
                b.getNavigation().stop();
            }
            e.moveTo(x, y, z, yaw, 0F);
        }
    }

    private static void sentar(MinecraftServer s, Entity e, Silla si) {
        if (si == null || !si.isAlive() || e.getVehicle() == si) {
            return;
        }
        if (e.getVehicle() instanceof Silla vieja) {
            vieja.soltar();
        }
        e.stopRiding();
        e.fallDistance = 0;
        if (e instanceof ServerPlayer sp) {
            sp.teleportTo(s.overworld(), si.getX(), si.getY() + 0.3, si.getZ(), si.getYRot(), 0F);
        } else {
            if (e instanceof PiezaBot b) {
                b.getNavigation().stop();
            }
            e.moveTo(si.getX(), si.getY() + 0.3, si.getZ(), si.getYRot(), 0F);
        }
        e.startRiding(si, true);
    }

    /** Quita todo: sillas, la caja, los zapatos, la sangre y el foco; vuelve la luz. */
    private static void limpiarTodo(MinecraftServer s) {
        ServerLevel l = s.overworld();
        for (Silla si : libres) {
            si.soltar();
            si.discard();
        }
        libres.clear();
        telon(s, true);
        for (Silla si : sillas.values()) {
            si.soltar();
            si.discard();
        }
        sillas.clear();
        if (agarre != null) {
            agarre.soltar();
            agarre.discard();
            agarre = null;
        }
        BlockPos o = Complejo.origen(s, "sorpresa");
        if (o != null) {
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(o.getX(), o.getY() - 2, o.getZ() - 2, o.getX() + 66, o.getY() + 18,
                    o.getZ() + 46);
            for (Silla si : l.getEntitiesOfClass(Silla.class, box, x -> "sorpresa".equals(x.grupo))) {
                si.soltar();
                si.discard();
            }
            for (CajaSorpresa c : l.getEntitiesOfClass(CajaSorpresa.class, box)) {
                c.discard();
            }
        }
        if (caja != null) {
            caja.discard();
            caja = null;
        }
        for (BlockPos q : puestos) {
            if (!l.getBlockState(q).isAir()) {
                l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        puestos.clear();
        foco(s, null);
        if (o != null) {
            lucesBajas = true;
            luces(s, false);
        }
        orden.clear();
        yawCentro.clear();
        turno = null;
        aTe = 0;
        idx = -1;
        comidos = 0;
        cuota = 0;
        zapatosK = 0;
        cuenta = 0;
        deben.clear();
        obligadoAhora = false;
    }

    public static void reiniciar(MinecraftServer s) {
        if (fase == Fase.HABLANDO || fase == Fase.PRESENTA || fase == Fase.FIN) {
            Pantallas.callar(s);
        }
        if (fase != Fase.NADA) {
            Pantallas.modo(s, "apagada", "");
        }
        limpiarTodo(s);
        fase = Fase.NADA;
        enviar(s);
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            PlayerStore.Sync.toPlayer(sp, KEY_MIO, new CompoundTag());
        }
    }

    /** Para el organizador: salta al siguiente paso. */
    public static boolean saltar(MinecraftServer s) {
        switch (fase) {
            case PASILLO -> {
                llegar(s);
                return true;
            }
            case LLEGANDO -> {
                hablar(s);
                return true;
            }
            case HABLANDO -> {
                sentar(s);
                return true;
            }
            case SIENTAN -> {
                sentarTodos(s);
                presentar(s);
                return true;
            }
            case PRESENTA -> {
                Pantallas.callar(s);
                empezar(s);
                return true;
            }
            case IR -> {
                Pieza p = Evento.get(s).pieza(turno);
                Entity e = p == null ? null : Evento.entidad(s, p);
                if (e != null) {
                    llegoACaja(s, e);
                }
                return true;
            }
            case ELIGE -> {
                return elegir(s, obligadoAhora ? 3 : 1);
            }
            case VOLVER -> {
                Pieza p = Evento.get(s).pieza(turno);
                Entity e = p == null ? null : Evento.entidad(s, p);
                Silla si = sillas.get(turno);
                if (e != null && si != null) {
                    sentar(s, e, si);
                    sentado(s, si);
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    public static boolean alAcabarReloj(MinecraftServer s) {
        return fase == Fase.IR || fase == Fase.ELIGE || fase == Fase.VOLVER;
    }
}
