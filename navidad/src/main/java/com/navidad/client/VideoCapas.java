package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Camarografo;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Grabadora.Toma;
import com.axeliscore.video.client.Protagonista;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.navidad.Navidad;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Video "4 capas gratis" (noticia del evento de guerra de bolas de nieve de Bedrock). Solo las tomas, sin editar: P1 = Axelis (el jugador,
 * con su skin) en una aldea nevada al atardecer, con jugadores de Minecraft (actores) que se lanzan bolas de nieve, allays, zorros de
 * nieve, strays, figuras que flotan y fuegos artificiales. Las capas son diseños propios (zorros, allays, escarcha y campeones), no las
 * oficiales. Escenario {@code navidad_capas} (flujo "Grabar tomas": bioma snowy_plains, piso snow_block, comandos no).
 */
final class VideoCapas {
    private VideoCapas() {
    }

    static final ResourceLocation ZORROS = cape("zorros"), ALLAYS = cape("allays"), ESCARCHA = cape("escarcha"), CAMPEONES = cape("campeones");
    private static final Supplier<Entity> YO = Protagonista::entidadJugador;
    private static final Map<String, Actor> ACTORES = new HashMap<>();
    private static final double Y = -60;

    private static ResourceLocation cape(String n) {
        return new ResourceLocation(Navidad.MODID, "textures/capas/" + n + ".png");
    }

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    static Vec3 s(double x, double z) {
        return new Vec3(x, Y, z);
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_capas", VideoCapas::grabar);
        MinecraftForge.EVENT_BUS.addListener(VideoCapas::tickServidor);
    }

    // ================================================================== ayudantes

    private static Toma toma(String nombre, float seg, Grabadora.Camara cam, boolean conJugador) {
        Toma t = new Toma(nombre, seg, cam).sinDestellos().sinAvisos().fov(62F);
        return conJugador ? t.conJugador() : t;
    }

    /** Graba la toma en sus dos intentos (A y B), cada uno con su preparación. */
    private static void ab(ClientTest.Script t, String numero, IntConsumer preparar, long esperar, Function<Integer, Toma> toma) {
        for (int i = 0; i < 2; i++) {
            final int k = i;
            String n = numero + (k == 0 ? "A" : "B");
            if (!Grabadora.quiere(n)) {
                continue;
            }
            t.add("preparar " + n, esperar, () -> preparar.accept(k));
            Grabadora.grabar(t, toma.apply(k));
            t.add("soltar " + n, 400, () -> {
                Grabadora.soltar();
                Protagonista.get().cortar();
                for (Actor a : ACTORES.values()) {
                    a.cortar().pararGesto();
                }
                limpiarServidor();
            });
        }
    }

    /** Un jugador de Minecraft (actor) con su skin (null = la de Minecraft) y su capa. */
    private static Actor actor(String nombre, String piel, Vec3 donde, float mirando, ResourceLocation capa) {
        Actor a = ACTORES.get(nombre);
        if (a == null || a.entidad() == null) {
            a = Actor.crear(nombre, piel, donde, mirando);
            ACTORES.put(nombre, a);
        }
        return a.cortar().pararGesto().ponerEn(donde, mirando).mirarAdelante().sostener(ItemStack.EMPTY).agacharse(false).capa(capa);
    }

    private static void sinActores() {
        Actor.quitarTodos();
        ACTORES.clear();
    }

    /** P1 (el jugador) en un lugar, viendo hacia {@code mirando}, con su capa (o sin capa). */
    private static Protagonista p1(ClientTest.Script t, Vec3 donde, float mirando, ResourceLocation capa) {
        t.cmd(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f 0", donde.x, donde.y, donde.z, mirando));
        t.cmd("item replace entity @a weapon.mainhand with minecraft:air");
        capaJugador(capa);
        return Protagonista.get().cortar().pararGesto().ponerEn(donde, mirando).mirarAdelante().agacharse(false);
    }

    private static Field mapaTexturas;

    /** La capa del jugador propio: se mete en sus texturas (las de la lista de jugadores), como su skin. */
    static void capaJugador(ResourceLocation capa) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.player == null || mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
        if (info == null) {
            return;
        }
        try {
            if (mapaTexturas == null) {
                for (Field f : PlayerInfo.class.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) && Map.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        mapaTexturas = f;
                    }
                }
            }
            info.getSkinLocation();
            @SuppressWarnings("unchecked")
            Map<MinecraftProfileTexture.Type, ResourceLocation> m = (Map<MinecraftProfileTexture.Type, ResourceLocation>) mapaTexturas.get(info);
            if (capa == null) {
                m.remove(MinecraftProfileTexture.Type.CAPE);
            } else {
                m.put(MinecraftProfileTexture.Type.CAPE, capa);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Navidad.LOGGER.warn("NAVIDAD_GRABAR no se pudo poner la capa: {}", e.toString());
        }
    }

    private static ItemStack bola() {
        return new ItemStack(Items.SNOWBALL);
    }

    /** Un actor lanza una bola de nieve hacia {@code a} (con su arco: la bola cae con la distancia). */
    private static void lanzar(Actor quien, Vec3 a) {
        Entity e = quien.entidad();
        if (e == null) {
            return;
        }
        Vec3 desde = e.getEyePosition().add(Vec3.directionFromRotation(0, e.getYRot()).scale(0.5)).add(0, -0.15, 0);
        bolaDe(desde, a, 1.5F);
    }

    /** Una bola de nieve (en el servidor) de {@code desde} hacia {@code a}, apuntando un poco arriba para que llegue. */
    static void bolaDe(Vec3 desde, Vec3 a, float vel) {
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            Vec3 d = a.subtract(desde);
            double h = Math.sqrt(d.x * d.x + d.z * d.z);
            double t = h / vel;
            Vec3 dir = new Vec3(d.x, d.y + 0.5 * 0.03 * t * t, d.z);
            Snowball b = new Snowball(l, desde.x, desde.y, desde.z);
            b.setItem(bola());
            b.shoot(dir.x, dir.y, dir.z, vel, 0.6F);
            l.addFreshEntity(b);
            l.playSound(null, desde.x, desde.y, desde.z, SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.5F,
                    0.4F / (l.random.nextFloat() * 0.4F + 0.8F));
        });
    }

    /** Que un actor lance varias bolas: de {@code desde} segundo en adelante, una cada {@code cada} s, a los blancos que toquen. */
    private static Toma rafaga(Toma tm, String quien, float desde, float hasta, float cada, Vec3... blancos) {
        int i = 0;
        for (float s = desde; s < hasta; s += cada, i++) {
            Vec3 b = blancos[i % blancos.length];
            tm.en(s, () -> {
                Actor a = ACTORES.get(quien);
                if (a != null) {
                    a.mirar(b.add(0, 1.2, 0)).esperar(0.25F).golpear().hacer(() -> lanzar(a, b.add(0, 1.0, 0)));
                }
            });
        }
        return tm;
    }

    private static String uuidNbt() {
        UUID u = Minecraft.getInstance().player.getUUID();
        int[] a = UUIDUtil.uuidToIntArray(u);
        return "[I;" + a[0] + "," + a[1] + "," + a[2] + "," + a[3] + "]";
    }

    /** Un zorro de nieve que confía en el jugador (no huye). {@code quieto}: sin IA (sentado o parado). */
    private static void zorro(ClientTest.Script t, Vec3 p, float giro, boolean quieto, boolean sentado) {
        t.cmd(String.format(Locale.ROOT, "summon minecraft:fox %.2f %.2f %.2f {Type:\"snow\",Tags:[\"capas\"],PersistenceRequired:1b,"
                        + "Rotation:[%.1ff,0f],Trusted:[%s]%s%s}", p.x, p.y, p.z, giro, uuidNbt(), quieto ? ",NoAI:1b" : "",
                sentado ? ",Sitting:1b" : ""));
    }

    // ------------------------------------------------------------------ lo que se mueve en el servidor (cada tick)

    /** Allays que dan vueltas alrededor del jugador: radio, altura, vueltas por segundo y desfase. */
    record Vuelta(UUID id, double radio, double alto, double vel, double fase) {
    }

    /** Mobs que siguen al jugador con un desplazamiento fijo (en el mundo), o van a un lugar fijo si {@code fijo}. */
    record Sigue(UUID id, Vec3 desp, boolean fijo, double vel) {
    }

    static final List<Vuelta> VUELTAS = new CopyOnWriteArrayList<>();
    static final List<Sigue> SIGUEN = new CopyOnWriteArrayList<>();
    /** Figuras que flotan (al recogerlas: chispas y el sonido de experiencia) y su última posición. */
    static final Map<UUID, Vec3> FIGURAS = new ConcurrentHashMap<>();
    static final List<UUID> CRISTALES = new CopyOnWriteArrayList<>();
    private static long ticks;
    /** Nieve que cae (copos alrededor del jugador) con el cielo despejado del atardecer. */
    static volatile boolean nevar;

    static void tickServidor(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || (!nevar && COHETES.isEmpty() && VUELTAS.isEmpty() && SIGUEN.isEmpty() && FIGURAS.isEmpty() && CRISTALES.isEmpty())) {
            return;
        }
        var srv = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (srv == null || srv.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
        ServerLevel l = p.serverLevel();
        ticks++;
        double tt = ticks / 20.0;
        if (nevar) {
            for (int i = 0; i < 30; i++) {
                double x = p.getX() + (l.random.nextDouble() - 0.5) * 28, z = p.getZ() + (l.random.nextDouble() - 0.5) * 28;
                l.sendParticles(ParticleTypes.SNOWFLAKE, x, p.getY() + 2 + l.random.nextDouble() * 9, z, 1, 0, 0, 0, 0);
            }
        }
        cohetes(l);
        for (Vuelta v : VUELTAS) {
            Entity en = l.getEntity(v.id());
            if (en == null) {
                continue;
            }
            double a = v.fase() + tt * v.vel() * Math.PI * 2;
            double x = p.getX() + Math.cos(a) * v.radio(), z = p.getZ() + Math.sin(a) * v.radio();
            double y = p.getY() + v.alto() + Math.sin(tt * 2.3 + v.fase()) * 0.25;
            double sg = v.vel() > 0 ? 1 : -1, dx = -Math.sin(a) * sg, dz = Math.cos(a) * sg;
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            en.moveTo(x, y, z, yaw, 0);
            en.setYHeadRot(yaw);
            if (en instanceof Mob m) {
                m.yBodyRot = yaw;
            }
        }
        if (ticks % 4 == 0) {
            for (Sigue s : SIGUEN) {
                if (l.getEntity(s.id()) instanceof Mob m) {
                    Vec3 a = s.fijo() ? s.desp() : p.position().add(s.desp());
                    if (m.position().distanceToSqr(a) > (s.fijo() ? 1.2 : 0.8)) {
                        m.getNavigation().moveTo(a.x, a.y, a.z, s.vel());
                    }
                }
            }
        }
        for (Map.Entry<UUID, Vec3> f : FIGURAS.entrySet()) {
            Entity en = l.getEntity(f.getKey());
            if (en != null && !en.isRemoved()) {
                f.setValue(en.position());
                continue;
            }
            Vec3 q = f.getValue();
            FIGURAS.remove(f.getKey());
            l.sendParticles(ParticleTypes.END_ROD, q.x, q.y + 0.3, q.z, 14, 0.15, 0.15, 0.15, 0.08);
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.x, q.y + 0.3, q.z, 8, 0.25, 0.25, 0.25, 0);
            l.playSound(null, q.x, q.y, q.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.1F + l.random.nextFloat() * 0.3F);
        }
        for (UUID id : CRISTALES) {
            Entity en = l.getEntity(id);
            if (en == null) {
                CRISTALES.remove(id);
                continue;
            }
            if (en.position().add(0, 0.4, 0).distanceTo(p.position()) < 1.6) {
                Vec3 q = en.position().add(0, 1.0, 0);
                en.discard();
                CRISTALES.remove(id);
                l.sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 60, 0.4, 0.5, 0.4, 0.18);
                l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, q.x, q.y, q.z, 40, 0.5, 0.6, 0.5, 0.35);
                l.playSound(null, q.x, q.y, q.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 1F);
                l.playSound(null, q.x, q.y, q.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 1.2F);
            }
        }
    }

    /** Un cohete que sube (chispas) y estalla en una bola de chispas de colores. */
    record Cohete(double x, double y0, double z, double alto, long sale, int color) {
    }

    static final List<Cohete> COHETES = new CopyOnWriteArrayList<>();

    static void cohete(double x, double z, double alto, float enSeg, int color) {
        COHETES.add(new Cohete(x, Y, z, alto, ticks + Math.round(enSeg * 20), color));
    }

    private static void cohetes(ServerLevel l) {
        for (Cohete c : COHETES) {
            long t = ticks - c.sale();
            if (t < 0) {
                continue;
            }
            int sube = 14;
            if (t == 0) {
                l.playSound(null, c.x(), c.y0(), c.z(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.AMBIENT, 3F, 1F);
            }
            if (t <= sube) {
                double y = c.y0() + c.alto() * Math.sin(t / (double) sube * Math.PI / 2);
                l.sendParticles(ParticleTypes.FIREWORK, c.x(), y, c.z(), 2, 0.03, 0.05, 0.03, 0.01);
                l.sendParticles(ParticleTypes.SMOKE, c.x(), y - 0.3, c.z(), 1, 0.02, 0.02, 0.02, 0.0);
            }
            if (t == sube) {
                double y = c.y0() + c.alto();
                float r = ((c.color() >> 16) & 255) / 255F, g = ((c.color() >> 8) & 255) / 255F, b = (c.color() & 255) / 255F;
                var polvo = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(r, g, b), 2.2F);
                for (int i = 0; i < 110; i++) {
                    double u = l.random.nextDouble() * 2 - 1, a = l.random.nextDouble() * Math.PI * 2, k = Math.sqrt(1 - u * u);
                    double dx = k * Math.cos(a), dy = u, dz = k * Math.sin(a);
                    l.sendParticles(ParticleTypes.FIREWORK, c.x(), y, c.z(), 0, dx, dy, dz, 0.32 + l.random.nextDouble() * 0.06);
                    if (i % 2 == 0) {
                        double rr = 1.6 + l.random.nextDouble() * 1.2;
                        l.sendParticles(polvo, c.x() + dx * rr, y + dy * rr, c.z() + dz * rr, 1, 0.05, 0.05, 0.05, 0);
                    }
                }
                l.sendParticles(ParticleTypes.FLASH, c.x(), y, c.z(), 1, 0, 0, 0, 0);
                l.playSound(null, c.x(), y, c.z(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.AMBIENT, 4F, 0.95F + l.random.nextFloat() * 0.1F);
            }
            if (t == sube + 12) {
                l.playSound(null, c.x(), c.y0() + c.alto(), c.z(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.AMBIENT, 3F, 1F);
                COHETES.remove(c);
            }
        }
    }

    /** Quita lo que se movía solo (allays, zorros que siguen, figuras). */
    private static void limpiarServidor() {
        VUELTAS.clear();
        SIGUEN.clear();
        COHETES.clear();
        FIGURAS.clear();
        CRISTALES.clear();
    }

    /** Busca las entidades con esa etiqueta (en el servidor) y las mete a la lista que toque. */
    private static void etiquetadas(String tag, java.util.function.BiConsumer<Integer, Entity> c) {
        Prueba.sv(sp -> {
            List<Entity> l = new java.util.ArrayList<>();
            for (Entity en : sp.serverLevel().getAllEntities()) {
                if (en.getTags().contains(tag)) {
                    l.add(en);
                }
            }
            l.sort(java.util.Comparator.comparingDouble(Entity::getX));
            for (int i = 0; i < l.size(); i++) {
                c.accept(i, l.get(i));
            }
        });
    }

    private static void limpiarMobs(ClientTest.Script t) {
        t.cmd("time set 12400");
        t.cmd("tp @e[type=minecraft:slime] 3000 -60 3000");
        t.cmd("kill @e[type=!minecraft:player]");
        t.cmd("kill @e[type=minecraft:item]");
        t.cmd("kill @e[type=minecraft:arrow]");
        t.cmd("fill -7 -60 -6 7 -55 -6 minecraft:air");
        muros(t, false);
    }

    // ================================================================== el lugar: una aldea nevada al atardecer

    static final String[] CASAS = {"plains_small_house_1", "plains_medium_house_1", "plains_small_house_3", "plains_big_house_1",
            "plains_small_house_5", "plains_medium_house_2", "plains_small_house_6", "plains_butcher_shop_1", "plains_small_house_7",
            "plains_library_1", "plains_small_house_8", "plains_fletcher_house_1"};

    static void preparar(ClientTest.Script t) {
        t.add("preparar", 2500, () -> {
            com.navidad.Fiestas.automatico = false;
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("navidad temporada no");
            t.cmd("navidad krampus visitas no");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("gamerule randomTickSpeed 0");
            t.cmd("gamerule doFireTick false");
            t.cmd("gamerule mobGriefing false");
            t.cmd("gamerule doMobLoot false");
            t.cmd("time set 12400");
            t.cmd("weather clear 999999");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -60 0.5 180 0");
            nevar = true;
        });
        t.add("hud", 6000, () -> t.hud(false));
        // casas de madera alrededor de la plaza (4 filas de 3), con las puertas hacia adentro
        t.add("casas", 3000, () -> {
            int k = 0;
            int[] xs = {-21, -6, 9};
            for (int x : xs) {
                t.cmd("place template minecraft:village/plains/houses/" + CASAS[k++ % CASAS.length] + " " + x + " -61 -30 none");
            }
            for (int x : xs) {
                t.cmd("place template minecraft:village/plains/houses/" + CASAS[k++ % CASAS.length] + " " + (-x) + " -61 30 180");
            }
            for (int z : xs) {
                t.cmd("place template minecraft:village/plains/houses/" + CASAS[k++ % CASAS.length] + " -19 -61 " + z + " clockwise_90");
            }
            for (int z : xs) {
                t.cmd("place template minecraft:village/plains/houses/" + CASAS[k++ % CASAS.length] + " 19 -61 " + (-z) + " counterclockwise_90");
            }
        });
        t.add("nieve en el piso y sin bloques de rompecabezas", 2500, () -> {
            for (int[] r : new int[][]{{-34, -34, 34, -16}, {-34, 16, 34, 34}, {-34, -16, -16, 16}, {16, -16, 34, 16}}) {
                String a = r[0] + " -62 " + r[1] + " " + r[2] + " -50 " + r[3];
                t.cmd("fill " + a + " minecraft:snow_block replace minecraft:jigsaw");
                t.cmd("fill " + a + " minecraft:snow_block replace minecraft:grass_block");
                t.cmd("fill " + a + " minecraft:snow_block replace minecraft:dirt_path");
                t.cmd("fill " + a + " minecraft:air replace minecraft:grass");
                t.cmd("fill " + a + " minecraft:air replace minecraft:tall_grass");
            }
        });
        t.add("pinos y faroles", 2500, () -> {
            int[][] pinos = {{-30, -36}, {-14, -38}, {3, -37}, {20, -36}, {33, -30}, {-33, -22}, {36, -12}, {-37, 4}, {37, 8}, {-35, 22},
                    {34, 25}, {-26, 37}, {-8, 38}, {11, 37}, {27, 36}, {-40, -8}, {40, -24}, {-41, 30}};
            for (int[] p : pinos) {
                t.cmd("place feature minecraft:spruce " + p[0] + " -60 " + p[1]);
            }
            int[][] faroles = {{-9, -9}, {9, -9}, {-9, 9}, {9, 9}, {0, -12}, {0, 12}, {-12, 0}, {12, 0}};
            for (int[] f : faroles) {
                t.cmd("fill " + f[0] + " -60 " + f[1] + " " + f[0] + " -59 " + f[1] + " minecraft:spruce_fence");
                t.cmd("setblock " + f[0] + " -58 " + f[1] + " minecraft:lantern");
            }
        });
        t.add("cargar", 4000, () -> t.cmd("tp @a 0.5 -60 6.5 180 0"));
    }

    /** Muros de nieve de la guerra (dos líneas frente a frente, con huecos). */
    private static void muros(ClientTest.Script t, boolean si) {
        String b = si ? "minecraft:snow_block" : "minecraft:air";
        for (int z : new int[]{-4, 4}) {
            t.cmd("fill -6 -60 " + z + " -3 -60 " + z + " " + b);
            t.cmd("fill -1 -60 " + z + " 1 -60 " + z + " " + b);
            t.cmd("fill 3 -60 " + z + " 6 -60 " + z + " " + b);
            t.cmd("fill -6 -59 " + z + " -6 -59 " + z + " " + b);
            t.cmd("fill 6 -59 " + z + " 6 -59 " + z + " " + b);
        }
    }

    // ================================================================== las tomas

    static void grabar(ClientTest.Script t) {
        preparar(t);
        String[] gente = {"Odette", "Rafa", null, null, null, null, null, null};
        ResourceLocation[] capasA = {ZORROS, ZORROS, ZORROS, ZORROS}, capasB = {ALLAYS, ALLAYS, ESCARCHA, ESCARCHA};

        // T-01 · P1 de espaldas con su capa de zorros, viendo la aldea; la cámara le da la vuelta despacio y termina de frente
        ab(t, "T-01", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 6.5), 180F, ZORROS);
        }, 1800, k -> toma("T-01" + (k == 0 ? "A" : "B"), 6F,
                Camarografo.orbita(YO, k == 0 ? 26F : -26F).angulo(k == 0 ? 200 : 160).distancia(3.4F).altura(1.7F).mira(1.35F).suave(0.6F), true)
                .en(0.3F, () -> Protagonista.get().volteo(70).mirar(v(0.5, -52, -20)))
                .en(4.2F, () -> Protagonista.get().mirarCamara()));

        // T-02 · la guerra de bolas de nieve: zorros (abajo, z+) contra allays y escarcha (arriba, z-), detrás de muros de nieve
        ab(t, "T-02", q -> {
            limpiarMobs(t);
            sinActores();
            muros(t, true);
            p1(t, s(0.5, 7.0), 180F, ZORROS);
            t.cmd("item replace entity @p weapon.mainhand with minecraft:snowball 16");
            double[] xs = {-4.5, -2.0, 2.5, 5.0};
            for (int i = 0; i < 4; i++) {
                actor("A" + i, i == 0 ? "Rafa" : null, s(xs[i], 6.0 + (i % 2) * 0.6), 180F, capasA[i]).sostener(bola());
                actor("B" + i, i == 1 ? "Odette" : null, s(xs[i] + 0.5, -6.0 - (i % 2) * 0.6), 0F, capasB[i]).sostener(bola());
            }
        }, 2500, k -> {
            Toma tm = toma("T-02" + (k == 0 ? "A" : "B"), 8F,
                    k == 0 ? Grabadora.mover(v(2.4, -56.9, 11.6), v(1.2, -57.2, 10.0), v(0.0, -59.0, -6.0), v(0.0, -59.1, -6.0), 8F)
                            : Grabadora.mover(v(11.5, -55.6, 3.0), v(11.0, -55.9, -3.0), v(0, -59.3, 1.0), v(0, -59.3, -1.0), 8F), true);
            Vec3[] arriba = {s(-4, -6), s(-1.5, -6.5), s(2, -6), s(5, -6.4)}, abajo = {s(-4, 6), s(-2, 6.5), s(0.5, 7), s(3, 6.2), s(5, 6)};
            for (int i = 0; i < 4; i++) {
                rafaga(tm, "A" + i, 0.3F + i * 0.35F, 7.6F, 1.5F + i * 0.15F, arriba[i], arriba[(i + 2) % 4]);
                rafaga(tm, "B" + i, 0.8F + i * 0.3F, 7.6F, 1.6F + i * 0.12F, abajo[i], abajo[(i + 3) % 5]);
            }
            tm.en(1.0F, () -> Protagonista.get().mirar(v(-1.5, -58.5, -6)).esperar(0.4F).usar().esperar(1.4F).mirar(v(2, -58.5, -6))
                    .esperar(0.4F).usar().esperar(1.6F).mirar(v(-4, -58.5, -6)).esperar(0.4F).usar());
            tm.en(2.5F, () -> ACTORES.get("A1").caminar(s(-1.0, 6.0)));
            tm.en(4.5F, () -> ACTORES.get("B2").agacharse(true).esperar(0.8F).agacharse(false));
            return tm;
        });

        // T-03 · un montón de jugadores corren hacia la cámara entre bolas de nieve (la cámara va para atrás)
        ab(t, "T-03", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, -12.0), 0F, ZORROS);
            ResourceLocation[] cs = {ALLAYS, ESCARCHA, ZORROS, ALLAYS, CAMPEONES, ESCARCHA};
            double[][] pos = {{-2.2, -13.0}, {2.6, -12.6}, {-4.4, -15.0}, {4.4, -15.4}, {-0.9, -16.2}, {1.8, -17.0}};
            for (int i = 0; i < 6; i++) {
                actor("C" + i, i < 2 ? gente[i] : null, s(pos[i][0], pos[i][1]), 0F, cs[i]).sostener(bola());
            }
        }, 2500, k -> {
            Toma tm = toma("T-03" + (k == 0 ? "A" : "B"), 6F,
                    k == 0 ? Grabadora.mover(v(0.5, -58.6, -1.0), v(0.5, -58.3, 7.0), v(0.5, -58.8, -12.0), v(0.5, -58.9, -3.0), 6F)
                            : Grabadora.mover(v(5.5, -59.0, 1.0), v(4.5, -58.8, 7.5), v(0.5, -58.6, -12.0), v(0.0, -58.8, -3.0), 6F), true);
            tm.en(0.2F, () -> Protagonista.get().correr(s(0.5, 0.0)));
            double[][] fin = {{-2.2, -1.0}, {2.6, -0.6}, {-4.4, -2.5}, {4.4, -3.0}, {-0.9, -4.0}, {1.8, -4.6}};
            for (int i = 0; i < 6; i++) {
                int ii = i;
                tm.en(0.1F + i * 0.12F, () -> ACTORES.get("C" + ii).correrYSaltar(s(fin[ii][0], fin[ii][1]), 1.2F + ii * 0.3F));
            }
            for (int i = 0; i < 7; i++) {
                double x = -5 + i * 1.7;
                tm.en(0.4F + i * 0.6F, () -> bolaDe(v(x - 6, -58, -22), v(x + 2, -59, 4), 1.4F));
            }
            return tm;
        });

        // T-04 · "al entrar eliges equipo": P1 (sin capa) camina hacia la cámara, se para, mira a los lados y piensa
        ab(t, "T-04", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, -7.0), 0F, null);
        }, 1800, k -> toma("T-04" + (k == 0 ? "A" : "B"), 6F,
                k == 0 ? Grabadora.fija(v(0.5, -58.45, 1.2), v(0.5, -58.6, -4.0))
                        : Grabadora.fija(v(2.4, -59.0, 1.0), v(0.5, -58.4, -3.5)), true)
                .en(0.2F, () -> Protagonista.get().caminar(s(0.5, -2.2)))
                .en(2.6F, () -> Protagonista.get().gesto(Gestos.MIRAR_LADOS))
                .en(4.4F, () -> Protagonista.get().mirarCamara().gesto(Gestos.PENSAR)));

        // T-05 · allays dando vueltas alrededor de P1, que los mira y festeja
        ab(t, "T-05", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 2.5), 180F, null);
            for (int i = 0; i < 5; i++) {
                t.cmd("summon minecraft:allay 0.5 -58 " + (1.5 + i * 0.3) + " {NoAI:1b,Tags:[\"vuelta\"],PersistenceRequired:1b}");
            }
            etiquetadas("vuelta", (i, en) -> VUELTAS.add(new Vuelta(en.getUUID(), 1.5 + (i % 2) * 0.6, 1.3 + (i % 3) * 0.45,
                    i % 2 == 0 ? 0.22 : -0.18, i * 1.26)));
        }, 2200, k -> toma("T-05" + (k == 0 ? "A" : "B"), 6F,
                k == 0 ? Camarografo.frente(YO).distancia(4.4F).altura(1.9F).mira(1.6F).suave(0.7F).rumboFijo()
                        : Camarografo.orbita(YO, 12F).angulo(-30).distancia(4.8F).altura(1.2F).mira(1.8F).suave(0.7F), true)
                .en(0.3F, () -> Protagonista.get().volteo(140).mirar(v(1.8, -58.2, 2.0)).esperar(1.0F).mirar(v(-1.0, -58.0, 2.8)))
                .en(3.4F, () -> Protagonista.get().mirarCamara().gesto(Gestos.FESTEJAR)));

        // T-06 · zorros de nieve en la plaza (A: solos, cámara baja que se acerca; B: P1 con capa de zorros agachado entre ellos)
        ab(t, "T-06", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, q == 0 ? s(0.5, -14.0) : s(0.5, 1.2), 0F, ZORROS);
            Vec3[] zs = {s(-1.3, 0.8), s(1.6, 0.4), s(0.2, 2.1), s(-2.4, 2.4), s(2.6, 2.6)};
            for (int i = 0; i < zs.length; i++) {
                zorro(t, zs[i], i * 47F % 360, i >= 3, i == 3);
            }
            etiquetadas("capas", (i, en) -> SIGUEN.add(new Sigue(en.getUUID(), en.position(), true, 0.6)));
        }, 2500, k -> toma("T-06" + (k == 0 ? "A" : "B"), 5F,
                k == 0 ? Grabadora.mover(v(0.5, -59.45, 5.2), v(0.5, -59.5, 3.9), v(0.3, -59.6, 1.0), v(0.3, -59.6, 1.2), 5F)
                        : Grabadora.mover(v(0.8, -59.0, 5.2), v(0.6, -59.0, 4.4), v(0.4, -59.2, 1.4), v(0.4, -59.1, 1.4), 5F), k == 1)
                .en(0.2F, () -> {
                    if (k == 1) {
                        Protagonista.get().agacharse(true).mirar(v(1.6, -59.6, 0.4)).esperar(1.6F).mirarCamara().agacharse(false)
                                .gesto(Gestos.SALUDAR);
                    }
                }));

        // T-07 · strays al anochecer (Frostbite): un grupo quieto viendo a la cámara entre la nieve
        ab(t, "T-07", q -> {
            limpiarMobs(t);
            sinActores();
            t.cmd("time set 13100");
            p1(t, s(0.5, 16.0), 180F, null);
            double[][] p = {{0.5, -2.0}, {-1.4, -3.0}, {2.4, -3.0}, {-3.2, -4.4}, {4.2, -4.2}};
            for (double[] e : p) {
                t.cmd(String.format(Locale.ROOT, "summon minecraft:stray %.1f -60 %.1f {NoAI:1b,PersistenceRequired:1b,Rotation:[%.1ff,0f],"
                        + "HandItems:[{id:\"minecraft:bow\",Count:1b},{}]}", e[0], e[1], (float) (e[0] * -6)));
            }
        }, 2500, k -> toma("T-07" + (k == 0 ? "A" : "B"), 5F,
                k == 0 ? Grabadora.mover(v(0.5, -59.0, 5.0), v(0.5, -59.0, 3.4), v(0.5, -58.6, -3.0), v(0.5, -58.5, -3.0), 5F)
                        : Grabadora.mover(v(-3.5, -58.0, 4.0), v(4.0, -58.2, 4.2), v(0.0, -58.7, -3.0), v(1.0, -58.7, -3.0), 5F), false)
                .en(4.9F, () -> t.cmd("time set 12400")));

        // T-08 · "ya no lo puedes cambiar": P1 cruza la puerta de un muro de hielo y la puerta se cierra detrás de él
        ab(t, "T-08", q -> {
            limpiarMobs(t);
            sinActores();
            t.cmd("fill -6 -60 -6 6 -56 -6 minecraft:packed_ice");
            t.cmd("fill -6 -55 -6 6 -55 -6 minecraft:blue_ice");
            t.cmd("fill -7 -60 -6 -7 -55 -6 minecraft:blue_ice");
            t.cmd("fill 7 -60 -6 7 -55 -6 minecraft:blue_ice");
            t.cmd("fill 0 -60 -6 0 -59 -6 minecraft:air");
            p1(t, s(0.5, 1.0), 180F, ZORROS);
        }, 2200, k -> toma("T-08" + (k == 0 ? "A" : "B"), 7F,
                k == 0 ? Grabadora.mover(v(0.5, -58.0, 5.0), v(0.5, -58.3, 1.8), v(0.5, -58.8, -3.0), v(0.5, -58.9, -6.0), 7F)
                        : Grabadora.mover(v(3.5, -58.3, 3.5), v(2.6, -58.3, 2.0), v(0.5, -59.0, -2.0), v(0.5, -58.6, -6.0), 7F), true)
                .en(0.3F, () -> Protagonista.get().caminar(s(0.5, -10.0)))
                .en(4.3F, () -> {
                    t.cmd("setblock 0 -60 -6 minecraft:packed_ice");
                    t.cmd("playsound minecraft:block.glass.place block @a 0.5 -60 -6 1 0.8");
                })
                .en(4.6F, () -> {
                    t.cmd("setblock 0 -59 -6 minecraft:packed_ice");
                    t.cmd("playsound minecraft:block.glass.place block @a 0.5 -59 -6 1 0.7");
                    t.cmd("particle minecraft:snowflake 0.5 -59 -5.4 0.5 0.8 0.1 0.02 40");
                }));

        // T-09 · tu clase decide cuántas bolas tienes: tres jugadores en fila levantan sus bolas y las lanzan, uno tras otro
        ab(t, "T-09", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, -2.0), 0F, ZORROS);
            t.cmd("item replace entity @p weapon.mainhand with minecraft:snowball 16");
            actor("D0", "Odette", s(-0.7, -2.5), 0F, ALLAYS).sostener(bola());
            actor("D1", "Rafa", s(1.7, -2.5), 0F, ESCARCHA).sostener(bola());
        }, 2200, k -> {
            Toma tm = toma("T-09" + (k == 0 ? "A" : "B"), 6F,
                    k == 0 ? Grabadora.mover(v(0.5, -58.9, 1.6), v(0.5, -58.9, 1.2), v(0.5, -58.5, -2.4), v(0.5, -58.5, -2.4), 6F)
                            : Grabadora.mover(v(3.6, -58.6, 0.6), v(3.2, -58.6, 0.2), v(0.3, -58.6, -2.4), v(0.5, -58.6, -2.4), 6F), true);
            tm.en(0.4F, () -> ACTORES.get("D0").gesto(Gestos.SENALAR_ARRIBA));
            tm.en(1.4F, () -> lanzarActor("D0", s(-4, 12)));
            tm.en(2.2F, () -> Protagonista.get().mirar(v(0.5, -56.5, 10)).esperar(0.4F).usar());
            tm.en(3.1F, () -> lanzarActor("D1", s(5, 12)));
            tm.en(3.8F, () -> Protagonista.get().esperar(0.2F).usar());
            tm.en(4.4F, () -> lanzarActor("D0", s(-2, 12)));
            tm.en(5.0F, () -> Protagonista.get().mirarCamara());
            return tm;
        });

        // T-10 · figuras que flotan: P1 camina con su bola y va recogiendo cuadros (cristal azul) y triángulos (fragmentos)
        ab(t, "T-10", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, -8.0), 0F, ZORROS);
            t.cmd("item replace entity @p weapon.mainhand with minecraft:snowball 16");
            String[] cosas = {"light_blue_stained_glass", "light_blue_stained_glass", "prismarine_shard", "light_blue_stained_glass", "prismarine_shard"};
            double[][] p = {{0.2, -6.0}, {1.0, -4.2}, {0.1, -2.4}, {0.9, -0.7}, {0.3, 1.0}};
            for (int i = 0; i < 5; i++) {
                t.cmd(String.format(Locale.ROOT, "summon minecraft:item %.1f -58.9 %.1f {Item:{id:\"minecraft:%s\",Count:1b},NoGravity:1b,"
                        + "PickupDelay:0,Age:-32768,Glowing:1b,Tags:[\"figura\"]}", p[i][0], p[i][1], cosas[i]));
            }
            etiquetadas("figura", (i, en) -> FIGURAS.put(en.getUUID(), en.position()));
        }, 2200, k -> toma("T-10" + (k == 0 ? "A" : "B"), 7F,
                k == 0 ? Camarografo.frente(YO).distancia(3.8F).altura(1.4F).mira(1.2F).suave(0.6F).rumboFijo()
                        : Camarografo.lado(YO).distancia(4.2F).altura(1.5F).mira(1.1F).adelante(1.2F).suave(0.6F).rumboFijo(), true)
                .en(0.3F, () -> Protagonista.get().ir(s(0.5, 3.0), 1.7F)));

        // T-11 · el cristal grande (+100): P1 llega y lo toma (se deshace en chispas y sube de nivel); festeja
        ab(t, "T-11", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 3.5), 180F, ZORROS);
            t.cmd("summon minecraft:end_crystal 0.5 -60.2 -0.5 {ShowBottom:0b,Tags:[\"cristal\"]}");
            etiquetadas("cristal", (i, en) -> CRISTALES.add(en.getUUID()));
        }, 2200, k -> toma("T-11" + (k == 0 ? "A" : "B"), 6F,
                k == 0 ? Camarografo.lado(YO).angulo(-60).distancia(4.4F).altura(1.6F).mira(1.5F).adelante(1.2F).suave(0.7F).rumboFijo()
                        : Grabadora.mover(v(-2.5, -59.4, -4.0), v(-1.8, -59.2, -3.6), v(0.5, -58.6, 1.0), v(0.5, -58.8, 0.5), 6F), true)
                .en(0.3F, () -> Protagonista.get().mirar(v(0.5, -58.6, -0.5)).esperar(0.6F).caminar(s(0.5, 0.6)))
                .en(3.6F, () -> Protagonista.get().mirarCamara().gesto(Gestos.FESTEJAR)));

        // T-12 · si te pegan mucho pierdes la mitad: a P1 le llueven bolas de nieve de todos lados
        ab(t, "T-12", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 0.5), 0F, ZORROS);
            double[][] p = {{-4.5, -3.5}, {5.0, -3.0}, {-5.5, 2.0}, {6.0, 2.5}};
            for (int i = 0; i < 4; i++) {
                actor("E" + i, i < 2 ? gente[i] : null, s(p[i][0], p[i][1]), 0F, i % 2 == 0 ? ALLAYS : ESCARCHA).sostener(bola());
            }
        }, 2200, k -> {
            Toma tm = toma("T-12" + (k == 0 ? "A" : "B"), 6F,
                    k == 0 ? Grabadora.fija(v(0.8, -58.45, 4.4), v(0.5, -58.8, 0.5))
                            : Grabadora.mover(v(-3.0, -56.6, 5.5), v(-2.0, -56.8, 6.0), v(0.5, -59.2, 0.0), v(0.5, -59.2, 0.0), 6F), true);
            Vec3 yo = s(0.5, 0.5);
            for (int i = 0; i < 4; i++) {
                rafaga(tm, "E" + i, 0.3F + i * 0.25F, 5.6F, 0.9F + i * 0.1F, yo);
            }
            tm.en(1.3F, () -> Protagonista.get().gesto(Gestos.SORPRESA));
            tm.en(3.0F, () -> Protagonista.get().agacharse(true).esperar(1.2F).agacharse(false).gesto(Gestos.TRISTE));
            return tm;
        });

        // T-13 · cada día son más: un grupo grande de jugadores con capas camina por la aldea hacia la cámara
        ab(t, "T-13", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, -12.0), 0F, ZORROS);
            ResourceLocation[] cs = {ALLAYS, ESCARCHA, ZORROS, CAMPEONES, ALLAYS, ESCARCHA, ZORROS, ALLAYS};
            for (int i = 0; i < 8; i++) {
                double x = -4.0 + (i % 4) * 2.6 + (i / 4) * 1.2, z = -13.5 - (i / 4) * 2.2 - (i % 2) * 0.6;
                actor("F" + i, i < 2 ? gente[i] : null, s(x, z), 0F, cs[i]);
            }
        }, 2500, k -> {
            Toma tm = toma("T-13" + (k == 0 ? "A" : "B"), 6F,
                    k == 0 ? Grabadora.mover(v(0.5, -59.1, 2.0), v(0.5, -58.9, 1.0), v(0.5, -58.4, -12.0), v(0.5, -58.5, -6.0), 6F)
                            : Grabadora.mover(v(-6.0, -56.0, 0.0), v(-5.0, -56.4, 1.5), v(0.5, -59.0, -12.0), v(0.5, -59.0, -6.0), 6F), true);
            tm.en(0.2F, () -> Protagonista.get().caminar(s(0.5, -4.0)));
            for (int i = 0; i < 8; i++) {
                int ii = i;
                double x = -4.0 + (i % 4) * 2.6 + (i / 4) * 1.2;
                tm.en(0.1F + i * 0.15F, () -> ACTORES.get("F" + ii).caminar(s(x * 0.8, -4.5 - (ii / 4) * 2.0)));
            }
            tm.en(3.6F, () -> ACTORES.get("F1").gesto(Gestos.SALUDAR));
            return tm;
        });

        // T-14 · la cuarta capa es para el equipo que gane: P1, Odette y Rafa (capas de campeones) festejan con fuegos artificiales y zorros
        ab(t, "T-14", q -> {
            limpiarMobs(t);
            sinActores();
            t.cmd("time set 13300");
            nevar = false;
            p1(t, s(0.5, 0.5), 180F, CAMPEONES);
            actor("G0", "Odette", s(-1.0, 0.9), 180F, CAMPEONES);
            actor("G1", "Rafa", s(2.0, 0.9), 180F, CAMPEONES);
            Vec3[] zs = {s(-2.4, -0.6), s(3.4, -0.4), s(0.6, -1.4)};
            for (Vec3 z : zs) {
                zorro(t, z, 0F, false, false);
            }
            etiquetadas("capas", (i, en) -> SIGUEN.add(new Sigue(en.getUUID(), en.position(), true, 0.6)));
        }, 2500, k -> {
            Toma tm = toma("T-14" + (k == 0 ? "A" : "B"), 8F,
                    k == 0 ? Grabadora.mover(v(0.5, -59.0, 5.6), v(0.5, -59.1, 4.6), v(0.5, -55.0, -6.0), v(0.5, -54.6, -6.0), 8F)
                            : Grabadora.mover(v(6.5, -59.3, 2.6), v(6.0, -59.3, 3.4), v(-0.5, -56.0, -4.0), v(-0.5, -55.6, -4.0), 8F), true);
            Vec3 cielo = v(0.5, -50.0, -8.0);
            tm.en(0.2F, () -> {
                Protagonista.get().mirar(cielo).esperar(0.6F).saltar(2).gesto(Gestos.FESTEJAR);
                ACTORES.get("G0").mirar(cielo).esperar(0.4F).gesto(Gestos.APLAUDIR);
                ACTORES.get("G1").mirar(cielo).esperar(0.8F).saltar().gesto(Gestos.SENALAR_ARRIBA);
            });
            tm.en(0.1F, () -> {
                int[] col = {0xFFD700, 0xFF5555, 0x55DDFF, 0xFFFFFF, 0xAA66FF, 0x66FF88};
                for (int i = 0; i < 9; i++) {
                    double x = -6 + (i * 5.3) % 13;
                    cohete(x, -8.0 - (i % 3), 7.5 + (i % 4) * 1.2, 0.3F + i * 0.8F, col[i % col.length]);
                }
            });
            tm.en(3.6F, () -> {
                Protagonista.get().gesto(Gestos.BAILAR);
                ACTORES.get("G1").gesto(Gestos.SALUDAR_DOS);
            });
            tm.en(5.4F, () -> ACTORES.get("G0").saltar().gesto(Gestos.FESTEJAR));
            tm.en(7.9F, () -> {
                t.cmd("time set 12400");
                nevar = true;
            });
            return tm;
        });

        // T-15 · la capa se ve de cerca: P1 camina alejándose (capa de campeones al viento); B: la cámara le da la vuelta mientras ve al cielo
        ab(t, "T-15", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 5.0), 180F, CAMPEONES);
        }, 1800, k -> toma("T-15" + (k == 0 ? "A" : "B"), 6F,
                k == 0 ? Grabadora.mover(v(0.5, -58.9, 7.6), v(0.5, -58.9, -1.4), v(0.5, -59.0, 3.0), v(0.5, -59.0, -6.0), 6F)
                        : Camarografo.orbita(YO, -24F).angulo(170).distancia(2.8F).altura(1.3F).mira(1.25F).suave(0.6F), true)
                .en(0.3F, () -> {
                    if (k == 0) {
                        Protagonista.get().ir(s(0.5, -4.0), 1.5F);
                    } else {
                        Protagonista.get().mirar(v(0.5, -50, -20));
                    }
                }));

        // T-16 · un grupo de amigos camina junto hacia la cámara, platicando (para lo de las transmisiones y los premios)
        ab(t, "T-16", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, -9.0), 0F, ZORROS);
            actor("H0", "Odette", s(-0.9, -9.3), 0F, ALLAYS);
            actor("H1", "Rafa", s(1.9, -9.5), 0F, ESCARCHA);
        }, 2200, k -> {
            Toma tm = toma("T-16" + (k == 0 ? "A" : "B"), 6F,
                    k == 0 ? Grabadora.mover(v(0.5, -58.5, -4.6), v(0.5, -58.5, 4.2), v(0.5, -58.7, -9.0), v(0.5, -58.7, 0.0), 6F)
                            : Grabadora.mover(v(4.2, -58.3, -4.8), v(4.2, -58.3, 3.8), v(0.5, -58.8, -9.0), v(0.5, -58.8, 0.0), 6F), true);
            tm.en(0.2F, () -> {
                Protagonista.get().ir(s(0.5, 0.0), 1.5F);
                ACTORES.get("H0").ir(s(-0.9, -0.3), 1.5F);
                ACTORES.get("H1").ir(s(1.9, -0.5), 1.5F);
            });
            tm.en(1.8F, () -> ACTORES.get("H0").mirar(YO).gesto(Gestos.SENALAR));
            tm.en(3.0F, () -> Protagonista.get().mirar(() -> {
                Actor a = ACTORES.get("H1");
                return a == null ? null : a.entidad();
            }).gesto(Gestos.ASENTIR));
            tm.en(4.4F, () -> ACTORES.get("H1").mirarCamara().gesto(Gestos.SALUDAR));
            return tm;
        });

        // T-17 · P1 camina con sus zorros de nieve, que lo siguen (toma amplia de lado)
        ab(t, "T-17", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(-7.5, 1.0), -90F, ZORROS);
            Vec3[] zs = {s(-8.7, 1.8), s(-9.1, 0.3), s(-10.1, 1.2)};
            for (Vec3 z : zs) {
                zorro(t, z, -90F, false, false);
            }
            Vec3[] desp = {v(-1.2, 0, 0.8), v(-1.6, 0, -0.7), v(-2.6, 0, 0.2)};
            etiquetadas("capas", (i, en) -> SIGUEN.add(new Sigue(en.getUUID(), desp[i % 3], false, 1.8)));
        }, 2500, k -> toma("T-17" + (k == 0 ? "A" : "B"), 7F,
                k == 0 ? Grabadora.mover(v(-7.0, -58.7, 7.6), v(3.6, -58.7, 7.6), v(-7.5, -59.3, 1.0), v(3.8, -59.3, 1.0), 7F)
                        : Grabadora.mover(v(-11.5, -56.6, 5.5), v(-0.5, -56.6, 5.5), v(-7.0, -59.6, 1.0), v(3.5, -59.6, 1.0), 7F), true)
                .en(0.4F, () -> Protagonista.get().ir(s(4.5, 1.0), 1.7F)));

        // T-18 · "yo voy con los zorros": P1 entre sus zorros, de frente, asiente y saluda
        ab(t, "T-18", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 0.5), 0F, ZORROS);
            Vec3[] zs = {s(-0.9, -0.2), s(2.0, -0.1), s(0.5, -1.4)};
            for (int i = 0; i < zs.length; i++) {
                zorro(t, zs[i], i * 25F, i == 2, i == 2);
            }
            etiquetadas("capas", (i, en) -> SIGUEN.add(new Sigue(en.getUUID(), en.position(), true, 0.6)));
        }, 2500, k -> toma("T-18" + (k == 0 ? "A" : "B"), 5F,
                k == 0 ? Camarografo.frente(YO).distancia(3.4F).altura(1.3F).mira(1.1F).suave(0.6F).rumboFijo()
                        : Camarografo.frente(YO).angulo(-25).distancia(2.6F).altura(1.6F).mira(1.4F).suave(0.6F).rumboFijo(), true)
                .en(0.2F, () -> Protagonista.get().mirar(v(2.0, -59.6, -0.1)))
                .en(1.2F, () -> Protagonista.get().mirarCamara().gesto(Gestos.ASENTIR))
                .en(2.8F, () -> Protagonista.get().gesto(Gestos.SALUDAR)));

        // T-19 · "¿tú a qué equipo entras?": P1 señala a la cámara y luego se queda pensando
        ab(t, "T-19", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 0.5), 0F, ZORROS);
        }, 1800, k -> toma("T-19" + (k == 0 ? "A" : "B"), 5F,
                k == 0 ? Camarografo.frente(YO).distancia(2.6F).altura(1.6F).mira(1.5F).suave(0.6F).rumboFijo()
                        : Camarografo.frente(YO).angulo(20).distancia(3.4F).altura(1.2F).mira(1.5F).suave(0.6F).rumboFijo(), true)
                .en(0.3F, () -> Protagonista.get().mirarCamara().gesto(Gestos.SENALAR))
                .en(2.4F, () -> Protagonista.get().gesto(k == 0 ? Gestos.PENSAR : Gestos.ENCOGERSE)));

        // T-20 · "y acuérdate…": P1 le lanza una bola de nieve a la cámara y luego saluda
        ab(t, "T-20", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 0.5), 0F, ZORROS);
            t.cmd("item replace entity @p weapon.mainhand with minecraft:snowball 16");
        }, 1800, k -> toma("T-20" + (k == 0 ? "A" : "B"), 5F,
                k == 0 ? Grabadora.fija(v(0.5, -58.5, 3.2), v(0.5, -58.6, 0.5)) : Grabadora.fija(v(1.4, -58.9, 3.5), v(0.5, -58.5, 0.5)), true)
                .en(0.3F, () -> Protagonista.get().mirarCamara())
                .en(1.2F, () -> Protagonista.get().golpear().hacer(() -> bolaDe(v(0.25, -58.55, 0.95),
                        k == 0 ? v(0.5, -58.5, 3.2) : v(1.4, -58.9, 3.5), 0.75F)))
                .en(2.6F, () -> Protagonista.get().mirarCamara().gesto(Gestos.SALUDAR)));

        // T-99 · prueba de partículas lejos (no es del video)
        ab(t, "T-99", q -> {
            limpiarMobs(t);
            sinActores();
            p1(t, s(0.5, 0.5), 0F, null);
        }, 1500, k -> toma("T-99" + (k == 0 ? "A" : "B"), 4F, Grabadora.fija(v(0.5, -58.4, 8.0), v(0.5, -55.0, -3.0)), true)
                .en(0.05F, () -> {
                    if (k == 1) {
                        Protagonista.get().mirar(v(0.5, -55, -8));
                    }
                })
                .en(0.1F, () -> {
                    cohete(-2.5, -1.0, 3.0, 0.1F, 0xFF5555);
                    cohete(2.5, -6.0, 8.0, 0.6F, 0x55DDFF);
                    cohete(0.5, -12.0, 12.0, 1.2F, 0xFFD700);
                })
                .en(2.0F, () -> Prueba.sv(sp -> {
                    for (int i = 0; i < 40; i++) {
                        sp.serverLevel().sendParticles(ParticleTypes.END_ROD, 0.5 + i * 0.3 - 6, -55, -8, 1, 0, 0, 0, 0);
                        sp.serverLevel().sendParticles(sp, ParticleTypes.FIREWORK, true, 0.5 + i * 0.3 - 6, -53, -8, 1, 0, 0, 0, 0);
                    }
                })));

        t.add("fin", 800, () -> {
            sinActores();
            limpiarServidor();
            Protagonista.soltar();
        });
    }

    private static void lanzarActor(String quien, Vec3 a) {
        Actor ac = ACTORES.get(quien);
        if (ac != null) {
            ac.mirar(a.add(0, 3, 0)).esperar(0.3F).golpear().hacer(() -> lanzar(ac, a));
        }
    }
}
