package com.celular;

import com.celular.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Lo que los demás ven cuando usas el celular: la pantalla se enciende con la app que tienes abierta (el número va en el
 * "custom_model_data" del celular que tienes en la mano, así cualquier versión lo dibuja con su modelo) y el brazo se pone en pose
 * de escribir. Con la linterna, el brazo apunta hacia adelante y el servidor pone una luz invisible donde apuntas.
 */
public final class PhoneUse {
    // pantallas (el mismo orden que SCREENS en herramientas/assets.py)
    public static final int OFF = 0, HOME = 1, INSTA = 2, CAMERA = 3, GALLERY = 4, CALL = 5, PATREON = 6, SETTINGS = 7, MUSIC = 8,
            WEATHER = 9, COMPASS = 10, CALC = 11, MESSAGES = 12, NOTES = 13, MAP = 14, WALLET = 15, FLASH = 16, JAM = 17, EAR = 18,
            ACTIVITY = 19, SHOP = 20, PET = 21, GAME = 22;
    public static final int COUNT = 23;
    /** Hasta dónde llega la luz de la linterna. */
    private static final double FLASH_RANGE = 28.0;

    /** Pantalla que pidió cada jugador (lo que esté usando ahora). */
    private static final Map<UUID, Integer> ACTIVE = new HashMap<>();

    /** Una luz de linterna: dónde quedó. */
    private record Light(ResourceKey<Level> dim, BlockPos pos) {
    }

    /** Las luces de la linterna de cada jugador (la cadena y, al final, la de donde pega). */
    private static final Map<UUID, Light[]> LIGHTS = new HashMap<>();
    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Celular Pantallas");
        t.setDaemon(true);
        return t;
    });
    private static ScheduledFuture<?> ticking;
    private static MinecraftServer server;

    private PhoneUse() {
    }

    // ------------------------------------------------------------------ el número en el celular

    /** La pantalla que muestra este celular (0 = apagada). */
    public static int get(ItemStack s) {
        return Fundas.numero(s) % 100;
    }

    /** Cambia la pantalla sin quitarle la funda. */
    public static void put(ItemStack s, int v) {
        int n = Fundas.numero(s);
        if (n % 100 != v) {
            Fundas.numero(s, n / 100 * 100 + v, Fundas.colores(s));
        }
    }

    /** El celular que tiene en la mano (primero la derecha), o null. */
    static ItemStack inHand(ServerPlayer p) {
        if (p.getMainHandItem().getItem() instanceof PhoneItem) {
            return p.getMainHandItem();
        }
        if (p.getOffhandItem().getItem() instanceof PhoneItem) {
            return p.getOffhandItem();
        }
        return null;
    }

    // ------------------------------------------------------------------ lo que pide el celular

    /** El celular de {@code p} dice qué está usando (0 = lo guardó). */
    public static void set(ServerPlayer p, int screen) {
        if (screen < 0 || screen >= COUNT) {
            return;
        }
        MinecraftServer s = Plat.server(p);
        if (screen == OFF) {
            ACTIVE.remove(p.getUUID());
            lightOff(s, p.getUUID());
        } else {
            ACTIVE.put(p.getUUID(), screen);
            if (screen != FLASH) {
                lightOff(s, p.getUUID());
            }
            startTimer(s);
        }
        sync(p);
    }

    /** Pone la pantalla correcta en el celular de la mano y apaga los demás celulares del inventario. */
    private static void sync(ServerPlayer p) {
        Integer want = ACTIVE.get(p.getUUID());
        ItemStack hand = inHand(p);
        for (ItemStack st : Plat.mainAndOffhand(p.getInventory())) {
            if (st.getItem() instanceof PhoneItem && st != hand && get(st) != 0) {
                put(st, 0);
            }
        }
        if (hand != null) {
            put(hand, want == null ? 0 : want);
        }
        ensenar(p, hand == null && want != null ? want : OFF);
    }

    // ------------------------------------------------------------------ usarlo sin tenerlo en la mano

    /** El celular que trae aunque no esté en la mano: el del bolsillo o el primero del inventario; null si no trae. */
    static ItemStack deDonde(ServerPlayer p) {
        ItemStack b = Bolsillo.de(p);
        if (!b.isEmpty()) {
            return b;
        }
        for (ItemStack st : Plat.mainAndOffhand(p.getInventory())) {
            if (st.getItem() instanceof PhoneItem) {
                return st;
            }
        }
        return null;
    }

    /** A quiénes se les está enseñando un celular que no está en la mano, y en cuál mano. */
    private static final Map<UUID, EquipmentSlot> ENSENA = new HashMap<>();
    private static final Map<UUID, Integer> PANTALLA = new HashMap<>();
    private static int vuelta;

    /**
     * Los demás lo ven en la mano aunque esté guardado (nada se mueve de lugar): en la izquierda si está libre; si las dos están ocupadas,
     * en la derecha, pero solo mientras ve la pantalla (en llamada o con la linterna sigue usando sus cosas).
     */
    private static void ensenar(ServerPlayer p, int pantalla) {
        ItemStack c = pantalla == OFF || p.isSpectator() ? null : deDonde(p);
        EquipmentSlot en = null;
        if (c != null) {
            boolean suelto = pantalla == EAR || pantalla == FLASH;
            en = p.getMainHandItem().isEmpty() ? EquipmentSlot.MAINHAND : p.getOffhandItem().isEmpty() ? EquipmentSlot.OFFHAND : suelto ? null : EquipmentSlot.MAINHAND;
        }
        EquipmentSlot antes = ENSENA.get(p.getUUID());
        if (antes != null && antes != en) {
            equipo(p, antes, p.getItemBySlot(antes));
        }
        if (en == null) {
            ENSENA.remove(p.getUUID());
            return;
        }
        if (antes == en && vuelta % 5 != 0 && PANTALLA.getOrDefault(p.getUUID(), -1) == pantalla) {
            return;                                        // cada medio segundo (por si alguien acaba de llegar) o cuando cambia
        }
        ENSENA.put(p.getUUID(), en);
        PANTALLA.put(p.getUUID(), pantalla);
        ItemStack v = c.copy();
        put(v, pantalla);
        equipo(p, en, v);
    }

    private static void equipo(ServerPlayer p, EquipmentSlot en, ItemStack s) {
        var m = new net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket(p.getId(), List.of(com.mojang.datafixers.util.Pair.of(en, s.copy())));
        MinecraftServer sv = Plat.server(p);
        for (ServerPlayer o : sv == null ? List.<ServerPlayer>of() : sv.getPlayerList().getPlayers()) {
            if (o != p && o.level() == p.level() && o.distanceToSqr(p) < 160 * 160) {
                o.connection.send(m);
            }
        }
    }

    // ------------------------------------------------------------------ reloj (10 veces por segundo)

    private static void startTimer(MinecraftServer s) {
        server = s;
        if (ticking == null) {
            ticking = TIMER.scheduleAtFixedRate(() -> {
                MinecraftServer sv = server;
                if (sv != null) {
                    sv.execute(PhoneUse::tick);
                }
            }, 100, 100, TimeUnit.MILLISECONDS);
        }
    }

    private static void tick() {
        MinecraftServer s = server;
        if (s == null) {
            return;
        }
        vuelta++;
        for (UUID id : new ArrayList<>(ACTIVE.keySet())) {
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (p == null) {
                ACTIVE.remove(id);
                lightOff(s, id);
                continue;
            }
            sync(p);
            if (ACTIVE.get(id) == FLASH) {
                if (inHand(p) == null && deDonde(p) == null || p.isSpectator()) {
                    lightOff(s, id);                       // sin celular no hay linterna
                } else {
                    flash(s, p);
                }
            }
        }
        if (ACTIVE.isEmpty() && LIGHTS.isEmpty() && ticking != null) {
            ticking.cancel(false);
            ticking = null;
        }
    }

    // ------------------------------------------------------------------ linterna

    /** ¿Esta luz la está usando alguna linterna? (las que no, se borran solas). */
    public static boolean lightInUse(Level level, BlockPos pos) {
        for (Light[] m : LIGHTS.values()) {
            for (Light l : m) {
                if (l != null && l.pos.equals(pos) && l.dim == level.dimension()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Para la prueba: cuántas luces de linterna hay puestas. */
    public static int luces() {
        int n = 0;
        for (Light[] m : LIGHTS.values()) {
            for (Light l : m) {
                n += l == null ? 0 : 1;
            }
        }
        return n;
    }

    private static boolean esLuz(BlockState st) {
        return st.getBlock() == CelularReg.FLASH_LIGHT.get() || st.getBlock() == CelularReg.FLASH_GLOW.get();
    }

    /** A qué distancia del celular va cada luz de la cadena y su fuerza: mucha junto a ti y cada vez menos (como un cono que se abre). */
    private static final double[] PASO = {1.6, 5, 9, 13.5, 18.5, 24};
    private static final int[] FUERZA = {12, 14, 13, 12, 10, 8};

    /**
     * La luz sale del celular hacia afuera: una cadena de luces invisibles desde tu mano hasta lo que alumbras (o hasta que se pierde),
     * más fuerte cerca y más débil lejos. Una luz solo se mueve cuando ya quedó lejos de donde debería estar (así no parpadea ni cansa
     * al juego al girar la cabeza).
     */
    private static void flash(MinecraftServer s, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        HitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(FLASH_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double dist = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(eye) : FLASH_RANGE + 9;
        Light[] mias = LIGHTS.computeIfAbsent(p.getUUID(), k -> new Light[PASO.length + 1]);
        for (int i = 0; i < PASO.length; i++) {
            BlockPos want = null;
            if (PASO[i] < dist - 1.8 || i == 0) {
                Vec3 at = eye.add(look.scale(Math.min(PASO[i], Math.max(0.3, dist - 0.6)))).add(0, -0.2, 0);
                Light old = mias[i];
                double deja = 1.0 + PASO[i] * 0.09;
                if (old != null && old.dim == level.dimension() && Vec3.atCenterOf(old.pos).distanceToSqr(at) < deja * deja) {
                    want = old.pos;
                } else {
                    want = libre(level, BlockPos.containing(at), look, 3);
                }
            }
            place(s, level, mias, i, want, luz(FUERZA[i]));
        }
        // donde pega: el bloque de aire justo delante, también más débil entre más lejos
        BlockPos spot = null;
        if (hit.getType() == HitResult.Type.BLOCK && dist > 3) {
            BlockHitResult bh = (BlockHitResult) hit;
            spot = libre(level, bh.getBlockPos().relative(bh.getDirection()), look, 4);
        }
        place(s, level, mias, PASO.length, spot, luz(Math.max(7, 14 - (int) (dist / 4))));
    }

    private static BlockState luz(int nivel) {
        return CelularReg.FLASH_LIGHT.get().defaultBlockState().setValue(FlashLightBlock.NIVEL, nivel);
    }

    /** Un bloque libre (aire o ya una luz) en {@code b} o un poco más cerca del jugador; null si no hay. */
    private static BlockPos libre(ServerLevel level, BlockPos b, Vec3 look, int tries) {
        Vec3 at = Vec3.atCenterOf(b);
        for (int k = 0; k < tries; k++) {
            BlockPos c = BlockPos.containing(at.add(look.scale(-k)));
            BlockState st = level.getBlockState(c);
            if (st.isAir() || esLuz(st)) {
                return c;
            }
        }
        return null;
    }

    /** Pone (o mueve) la luz número {@code i} de esta linterna; {@code want} null = apagarla. */
    private static void place(MinecraftServer s, ServerLevel level, Light[] mias, int i, BlockPos want, BlockState luz) {
        Light old = mias[i];
        boolean mismo = old != null && want != null && old.pos.equals(want) && old.dim == level.dimension();
        if (!mismo) {
            mias[i] = null;
            if (old != null) {
                remove(s, old);
            }
            if (want == null) {
                return;
            }
            mias[i] = new Light(level.dimension(), want);
        }
        BlockState now = level.getBlockState(want);
        // si en ese lugar ya hay una luz más fuerte (de otra linterna o de esta cadena), se queda la más fuerte
        if (now.isAir() || esLuz(now) && now != luz && (mismo && !compartida(old) || nivel(now) < nivel(luz))) {
            level.setBlock(want, luz, 2);
        }
    }

    private static int nivel(BlockState st) {
        return st.hasProperty(FlashLightBlock.NIVEL) ? st.getValue(FlashLightBlock.NIVEL) : 0;
    }

    /** ¿Hay más de una luz de linterna en ese mismo lugar? */
    private static boolean compartida(Light l) {
        int n = 0;
        for (Light[] m : LIGHTS.values()) {
            for (Light o : m) {
                n += l.equals(o) ? 1 : 0;
            }
        }
        return n > 1;
    }

    private static void lightOff(MinecraftServer s, UUID id) {
        Light[] m = LIGHTS.remove(id);
        for (int i = 0; m != null && i < m.length; i++) {
            if (m[i] != null) {
                remove(s, m[i]);
            }
        }
    }

    private static void remove(MinecraftServer s, Light l) {
        ServerLevel level = s.getLevel(l.dim);
        if (level == null || !level.isLoaded(l.pos)) {
            return;                                        // si no está cargado, se borrará sola cuando vuelva a cargarse
        }
        if (!lightInUse(level, l.pos) && esLuz(level.getBlockState(l.pos))) {
            level.setBlock(l.pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
    }

    // ------------------------------------------------------------------ entrar, salir, apagar

    public static void logout(ServerPlayer p) {
        ACTIVE.remove(p.getUUID());
        lightOff(Plat.server(p), p.getUUID());
        sync(p);
    }

    /** Al entrar: ningún celular del inventario se queda encendido de antes. */
    public static void login(ServerPlayer p) {
        ACTIVE.remove(p.getUUID());
        sync(p);
    }

    public static void clear(MinecraftServer s) {
        for (UUID id : new ArrayList<>(LIGHTS.keySet())) {
            lightOff(s, id);
        }
        ACTIVE.clear();
        if (ticking != null) {
            ticking.cancel(false);
            ticking = null;
        }
        server = null;
    }
}
