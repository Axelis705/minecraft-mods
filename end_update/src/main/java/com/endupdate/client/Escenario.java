package com.endupdate.client;

import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Combate;
import com.axeliscore.plat.Plat;
import com.axeliscore.test.ClientTest;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Campana;
import com.endupdate.dragon.Guardian;
import com.endupdate.dragon.Pelea;
import com.endupdate.dragon.Torres;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * La pelea entera en el juego de verdad (para el CI), con una foto de cada momento. "end_update": la campana, la entrada, la cadena (el
 * jugador corre con sus teclas alrededor de una torre) y el suelo. "end_update_dos": las fases, la Supernova, la muerte y revivirlo.
 */
public final class Escenario {
    private Escenario() {
    }

    private static final Minecraft MC = Minecraft.getInstance();
    /** Una cámara suelta: solo existe en el cliente, nunca entra al mundo. */
    private static ArmorStand camara;

    static void registrar() {
        ClientTest.scenario(EndUpdate.MODID, Escenario::pelea);
        ClientTest.scenario("end_update_dos", Escenario::fases);
        ClientTest.scenario("end_update_ultra", Escenario::ultra);
        ClientTest.scenario("end_update_peligros", t -> peligros(t, false));
        ClientTest.scenario("end_update_peligros_ultra", t -> peligros(t, true));
        ClientTest.scenario("end_update_nuevo", t -> nuevo(t, false));
        ClientTest.scenario("end_update_nuevo_ultra", t -> nuevo(t, true));
        ClientTest.scenario("end_update_reglas", Escenario::reglas);
        ClientTest.scenario("end_update_espectador", Escenario::espectador);
        ClientTest.scenario("end_update_faro", Escenario::faro);
        ClientTest.scenario("end_update_detalles", Escenario::detalles);
        ClientTest.scenario("end_update_objetos", t -> objetos(t, new String[] {"", "_brasa", "_escarcha", "_tormenta"}));
        ClientTest.scenario("end_update_hielo", t -> objetos(t, new String[] {"_escarcha"}));
        ClientTest.scenario("end_update_alas", Escenario::alas);
        ClientTest.scenario("end_update_mano", Escenario::mano);
        ClientTest.scenario("end_update_completa", t -> completa(t, 1));
        ClientTest.scenario("end_update_completa_dos", t -> completa(t, 0.745F));
        ClientTest.scenario("end_update_completa_tres", t -> completa(t, 0.495F));
        ClientTest.scenario("end_update_completa_cuatro", t -> completa(t, 0.245F));
    }

    // ------------------------------------------------------------------ ayudas

    private static ServerLevel fin() {
        return MC.getSingleplayerServer().getLevel(Level.END);
    }

    private static Guardian g() {
        return Pelea.vivo(fin());
    }

    private static ServerPlayer yo() {
        return MC.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private static void sv(Consumer<Guardian> c) {
        MC.getSingleplayerServer().execute(() -> {
            Guardian d = g();
            if (d != null) {
                c.accept(d);
            }
        });
    }

    /** La cámara en un punto, mirando a otro. */
    private static void ver(Vec3 desde, Vec3 hacia) {
        if (camara == null || camara.level() != MC.level) {
            camara = new ArmorStand(MC.level, 0, 0, 0);
            camara.setInvisible(true);
        }
        Vec3 d = hacia.subtract(desde);
        float y = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), x = (float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance()));
        camara.moveTo(desde.x, desde.y - camara.getEyeHeight(), desde.z, y, x);
        camara.setYHeadRot(y);
        camara.yHeadRotO = y;
        camara.setOldPosAndRot();
        MC.setCameraEntity(camara);
    }

    private static void ojos() {
        MC.setCameraEntity(MC.player);
    }

    private static void mirar(Vec3 q) {
        Vec3 d = q.subtract(MC.player.getEyePosition());
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        MC.player.setXRot((float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance())));
    }

    static Guardian cliente() {
        for (var e : MC.level.entitiesForRendering()) {
            if (e instanceof Guardian d) {
                return d;
            }
        }
        return null;
    }

    private static void verDragon(double frente, double lado, double alto, double miraAlto) {
        Guardian d = cliente();
        if (d == null) {
            throw new AssertionError("no veo al dragón");
        }
        Vec3 a = Combate.adelante(d.yBodyRot), l = new Vec3(-a.z, 0, a.x);
        ver(d.position().add(a.scale(frente)).add(l.scale(lado)).add(0, alto, 0), d.position().add(0, miraAlto, 0));
    }

    /** Sigue al dragón un rato y toma la foto. */
    private static void foto(ClientTest.Script t, String n, long antes, double frente, double lado, double alto, double mira) {
        long[] fin = {0};
        t.waitFor("cámara " + n, antes + 6000, () -> {
            if (fin[0] == 0) {
                fin[0] = System.currentTimeMillis() + antes;
            }
            verDragon(frente, lado, alto, mira);
            return System.currentTimeMillis() > fin[0];
        });
        t.add(n, 150, () -> t.shot(n));
    }

    /** De pie en el piso, cerca del centro (si estaba volando, lo baja). */
    private static void enPie(Guardian d) {
        int y = fin().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 14, 12);
        if (d.momento() != Guardian.SUELO || Math.abs(d.getY() - y) > 6) {
            d.setPos(14.5, y, 12.5);
        }
        d.forzar("suelo");
    }

    private static void ataque(ClientTest.Script t, String id, long ms, double frente, double lado, double alto, double mira) {
        t.add("frente a él", 400, () -> sv(d -> {
            enPie(d);
            frenteA(d, 11);
        }));
        t.add("ataque " + id, 0, () -> sv(d -> {
            Ataque a = d.buscarAtaque(id);
            d.empezar(a, yo());
        }));
        foto(t, "s_" + id, ms, frente, lado, alto, mira);
        t.add("espera", 1500, () -> {
        });
    }

    private static void frenteA(Guardian d, double lejos) {
        Vec3 p = d.position().add(Combate.adelante(d.getYRot()).scale(lejos));
        p = Combate.alSuelo(fin(), p.add(0, 6, 0));
        Ver.llevar(yo(), fin(), p.x, p.y + 0.1, p.z, d.getYRot() + 180, 0);
    }

    private static void teclas(boolean camina, boolean corre, boolean agacha, boolean salta) {
        MC.options.keyUp.setDown(camina);
        MC.options.keySprint.setDown(corre);
        MC.options.keyShift.setDown(agacha);
        MC.options.keyJump.setDown(salta);
    }

    private static void alEnd(ClientTest.Script t) {
        //#if MC >= 1.21 && MC < 26.1
        //$$ t.add("recargar", 6000, () -> t.cmd("reload"));
        //#endif
        t.add("al End", 6000, () -> {
            t.hud(false);
            MC.options.gamma().set(0.8);
            t.cmd("difficulty normal");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule spawn_mobs false");
            t.cmd("gamerule doImmediateRespawn true");
            t.cmd("execute in minecraft:the_end run forceload add -80 -80 80 80");
            t.cmd("execute in minecraft:the_end run tp @a 0 90 20");
        });
        t.waitFor("aparece la campana", 90000, () -> Pelea.campana(fin()) != null);
        t.waitFor("las torres cambian de aspecto", 60000, Torres::listas);
        t.add("jugador", 1500, () -> {
            t.check(g() == null, "el dragón todavía no existe");
            t.check(fin().getDragons().isEmpty(), "el de Minecraft no está");
            t.cmd("gamemode survival @a");
            t.cmd("effect give @a minecraft:resistance infinite 4 true");
            t.cmd("effect give @a minecraft:saturation infinite 1 true");
        });
    }

    private static Vec3 piso(double x, double z) {
        return new Vec3(x, fin().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)), z);
    }

    private static Vec3 centro() {
        return Pelea.campana(fin()).position();
    }

    // ------------------------------------------------------------------ primera parte

    private static void pelea(ClientTest.Script t) {
        alEnd(t);
        t.add("frente a la campana", 1500, () -> {
            Vec3 c = centro();
            Vec3 p = piso(7, 9);
            t.log("campana en " + c + ", piso " + p.y);
            Ver.llevar(yo(), fin(), 7, p.y + 0.1, 9, 142, -12);
        });
        t.photo("0_campana", 1200, () -> {
            Vec3 c = centro();
            ver(c.add(5.2, -0.6, 8.2), c.add(0, 1.0, 0));
        });
        t.photo("0_campana_cerca", 600, () -> {
            Vec3 c = centro();
            ver(c.add(-2.6, 1.6, 4.4), c.add(0, 2.1, 0));
        });
        t.photo("0_patio", 1600, () -> {
            Vec3 c = centro();
            ver(c.add(14, 34, 34), c.add(0, -6, 2));
        });
        t.photo("0_patio_cerca", 700, () -> {
            Vec3 c = centro();
            ver(c.add(-10, 0.5, 17), c.add(3, -4, 2));
        });
        t.photo("0_torres", 900, () -> {
            var s = Ver.torres(fin()).get(0);
            double k = 1 - 26 / Math.hypot(s.x(), s.z());
            double y = Math.max(s.alto() - 20, piso(s.x() * k + 4, s.z() * k - 4).y + 5);
            ver(new Vec3(s.x() * k + 4, y, s.z() * k - 4), new Vec3(s.x(), y + 4, s.z()));
        });
        t.photo("0_torre_abajo", 900, () -> {
            var s = Ver.torres(fin()).get(3);
            Vec3 p = piso(s.x() * 0.72, s.z() * 0.72);
            ver(p.add(2, 2.4, 2), new Vec3(s.x(), p.y + 11, s.z()));
        });
        for (int i = 1; i <= 3; i++) {
            int n = i;
            t.add("toque " + i, i == 1 ? 100 : 1950, () -> {
                ojos();
                if (n == 2) {
                    Vec3 c = centro();
                    ver(c.add(4.6, -1.4, 6.6), c.add(0, 1.4, 0));
                }
            });
            long[] otra = {0};
            t.waitFor("sonó " + i, 15000, () -> {
                // (si el servidor va lento, todavía no la deja sonar: le vuelve a pegar)
                if (Pelea.campana(fin()).toques() < n && System.currentTimeMillis() > otra[0]) {
                    otra[0] = System.currentTimeMillis() + 700;
                    MC.getSingleplayerServer().execute(() -> yo().attack(Pelea.campana(fin())));
                }
                return Pelea.campana(fin()).toques() >= n;
            });
            if (i == 2) {
                t.add("toque foto", 420, () -> t.shot("0_toque"));
            }
        }
        t.add("ojos", 0, Escenario::ojos);
        t.waitFor("lo llamó", 9000, () -> g() != null);
        t.waitFor("lo veo", 20000, () -> cliente() != null);
        entrada(t);
        t.add("se rompió la campana", 0, () -> t.check(Pelea.campana(fin()) == null, "la campana se hizo pedazos con el rugido"));
        t.add("vuela", 0, () -> sv(d -> d.forzar("vuela")));
        foto(t, "1_vuela", 1500, 26, 18, 6, 4);
        foto(t, "1_vuela_abajo", 300, 20, -6, -10, 4);
        t.add("ojos", 500, () -> {
            ojos();
            mirar(cliente().position());
        });
        t.add("con barra", 200, () -> t.hud(true));
        t.add("con barra foto", 200, () -> t.shot("1_barra"));
        t.add("sin barra", 100, () -> t.hud(false));
        // lo que hace desde el aire
        t.add("rayo", 0, () -> sv(d -> d.forzar("rayo")));
        t.waitFor("dispara el rayo", 20000, () -> g().momento() == Guardian.RAYO && g().etapa() == 1);
        t.add("rayo", 2300, () -> {
            Vec3 a = cliente().position(), b = MC.player.position(), m = a.lerp(b, 0.55), l = new Vec3(-(b.z - a.z), 0, b.x - a.x).normalize();
            ver(m.add(l.scale(26)).add(0, 6, 0), m.add(0, 3, 0));
        });
        t.add("rayo foto", 150, () -> t.shot("1_rayo"));
        t.add("picada", 0, () -> sv(d -> d.forzar("picado")));
        t.waitFor("se lanza", 20000, () -> g().momento() == Guardian.PICADO && g().etapa() == 2);
        t.waitFor("pasa rozando", 5000, () -> {
            Guardian d = cliente();
            Vec3 b = MC.player.position();
            ver(b.add(Combate.adelante(d.yBodyRot + 118).scale(17)).add(0, 5, 0), d.position().lerp(b, 0.4).add(0, 3, 0));
            return d.position().distanceTo(b) < 17;
        });
        t.add("picada foto", 0, () -> t.shot("1_picada"));
        cadena(t);
        t.waitFor("cae", 8000, () -> g().momento() == Guardian.CAE);
        foto(t, "5_cae", 250, 20, 16, 4, 2);
        t.waitFor("derribado", 8000, () -> g().momento() == Guardian.DERRIBADO);
        foto(t, "6_estrella", 150, 20, 17, 8, 3);
        t.add("espada", 0, () -> sv(d -> yo().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD))));
        foto(t, "6_derribado", 1700, 18, 15, 6, 3);
        t.add("torre", 500, () -> {
            var d = cliente().position();
            ver(new Vec3(-d.x * 0.6, d.y + 24, -d.z * 0.6), new Vec3(d.x * 1.6, d.y + 3, d.z * 1.6));
        });
        t.add("torre foto", 100, () -> t.shot("6_torre"));
        t.add("pegarle", 300, () -> sv(d -> {
            float v = d.getHealth();
            // con una espada, al cristal del pecho, como lo haría el juego
            Vec3 c = d.cristal(0), u = Combate.adelante(d.getYRot());
            Ver.llevar(yo(), fin(), c.x + u.x * 2.2, Math.max(d.getY(), c.y - 1.6), c.z + u.z * 2.2, d.getYRot() + 180, 0);
            yo().attack(d.getParts()[2]);
            t.log("golpe de " + (v - d.getHealth()) + " estando derribado");
            t.check(v - d.getHealth() > 2, "derribado le duele la espada");
            float a = d.getHealth(), m = d.getMaxHealth();
            for (int i = 0; i < 40; i++) {
                com.axeliscore.plat.Plat.sinInvulnerable(d);
                d.hurt(fin().damageSources().playerAttack(yo()), 60);
            }
            t.log("le pegué 40 veces con 60: quitó " + String.format("%.3f", (a - d.getHealth()) / m) + " de la vida; " + d.resumen());
            t.check((v - d.getHealth()) / m < 0.16, "en una caída no se le va media vida");
        }));
        t.add("levanta", 300, () -> sv(d -> d.forzar("levanta")));
        foto(t, "7_levanta", 900, 19, 15, 6, 5);
        t.waitFor("en el suelo", 8000, () -> g().momento() == Guardian.SUELO);
        t.add("frente a él", 600, () -> sv(d -> frenteA(d, 12)));
        foto(t, "8_suelo", 900, 18, 15, 5, 5);
        foto(t, "8_cara", 200, 17, 3, 5, 7);
        foto(t, "8_lomo", 200, -12, 13, 15, 5);
        t.add("ojos suelo", 500, () -> {
            ojos();
            mirar(cliente().position().add(0, 6, 0));
        });
        t.add("ojos suelo foto", 100, () -> t.shot("8_ojos"));
        ataque(t, "zarpazo", 420, 19, 12, 6, 4);
        ataque(t, "mordida", 620, 19, 14, 6, 4);
        ataque(t, "coletazo", 800, 16, 18, 10, 3);
        ataque(t, "aletazo", 700, 22, 14, 7, 5);
        ataque(t, "llamarada", 1700, 24, 20, 10, 3);
        ataque(t, "espinas", 1500, 24, 20, 13, 2);
        t.add("fin", 100, Escenario::ojos);
    }

    /** Su entrada, con la cámara del juego. */
    private static void entrada(ClientTest.Script t) {
        t.waitFor("la cámara lo sigue", 9000, () -> com.axeliscore.cine.client.CamaraCine.activa());
        for (int i = 0; i < 12; i++) {
            int n = i;
            t.add("entra " + i, i < 5 ? 60 : 380, () -> t.shot("0_entra_" + (char) ('a' + n)));
        }
        t.waitFor("ruge", 9000, () -> g().listo());
        t.add("ruge foto", 650, () -> t.hud(true));
        t.add("ruge foto", 100, () -> t.shot("0_entra_z"));
        t.waitFor("termina la entrada", 12000, () -> g().momento() != Guardian.ENTRA && !com.axeliscore.cine.client.CamaraCine.activa());
        t.add("sin barra", 100, () -> t.hud(false));
    }

    /** Baja con la cadena colgando; el jugador la toma, corre a una torre y le da vueltas, agachándose en los tirones. */
    private static void cadena(ClientTest.Script t) {
        t.add("baja", 0, () -> sv(d -> d.forzar("baja")));
        t.waitFor("llegó a flotar", 20000, () -> g().momento() == Guardian.FLOTA);
        t.waitFor("la cadena llega cerca", 12000, () -> g().cadena() != null && g().cadena().distanceTo(yo()) < 13);
        foto(t, "2_flota", 700, 21, 14, 3, 6);
        t.add("a tomarla", 100, Escenario::ojos);
        t.waitFor("corre a la cadena y la toma", 20000, () -> {
            Cadena c = cliente() == null ? null : cliente().cadena();
            if (c != null && c.portador() != null) {
                teclas(false, false, false, false);
                return true;
            }
            if (c != null) {
                mirar(c.position().add(0, 1, 0));
                double k = Math.hypot(c.getX() - MC.player.getX(), c.getZ() - MC.player.getZ());
                teclas(k > 0.8, k > 4, false, k < 4 || MC.player.horizontalCollision);
            }
            return false;
        });
        t.add("la lleva", 300, () -> t.hud(true));
        long[] desde = {0};
        int[] cual = {-1}, sentido = {1}, fotos = {0};
        double[] mejor = {0};
        long[] cuando = {0};
        t.waitFor("la enreda en una torre corriendo", 60000, () -> {
            if (desde[0] == 0) {
                desde[0] = System.currentTimeMillis();
            }
            Guardian d = g();
            Cadena c = cliente() == null ? null : cliente().cadena();
            if (d == null || d.momento() == Guardian.TIRON || d.momento() == Guardian.CAE) {
                teclas(false, false, false, false);
                return true;
            }
            if (d.momento() != Guardian.FORCEJEO || c == null) {
                teclas(false, false, false, false);
                throw new AssertionError("se le fue la cadena: " + d.resumen());
            }
            var torres = Ver.torres(fin());
            Vec3 p = MC.player.position();
            if (cual[0] < 0) {
                double m = 1e9;
                for (int i = 0; i < torres.size(); i++) {
                    double k = Math.hypot(torres.get(i).x() + 0.5 - p.x, torres.get(i).z() + 0.5 - p.z);
                    if (k < m) {
                        m = k;
                        cual[0] = i;
                    }
                }
            }
            var s = torres.get(cual[0]);
            double x = p.x - s.x() - 0.5, z = p.z - s.z() - 0.5, r = Math.hypot(x, z), quiere = s.radio() + 4.6, a = Math.atan2(z, x);
            // de lejos va derecho hacia un costado; ya cerca, camina por la tangente
            double b = a + sentido[0] * (r > quiere + 5 ? 0.35 : 0.62), k = r > quiere + 5 ? quiere : quiere + (r < quiere ? 1.2 : 0);
            Vec3 m = new Vec3(s.x() + 0.5 + Math.cos(b) * k, p.y, s.z() + 0.5 + Math.sin(b) * k);
            MC.player.setYRot((float) Math.toDegrees(Math.atan2(-(m.x - p.x), m.z - p.z)));
            MC.player.setXRot(4);
            boolean agacha = c.tensa() > 0;
            teclas(true, !agacha, agacha, !agacha && MC.player.horizontalCollision);
            if (c.avance() > mejor[0] + 0.02) {
                mejor[0] = c.avance();
                cuando[0] = System.currentTimeMillis();
            }
            if (fotos[0] == 0 && agacha) {
                fotos[0] = 1;
                t.shot("3_tiron_agachado");
            }
            if (fotos[0] <= 1 && c.avance() > 0.45F) {
                fotos[0] = 2;
                t.shot("3_vueltas_ojos");
            }
            return false;
        });
        t.add("tardó", 0, () -> {
            t.log("la enredó en " + (System.currentTimeMillis() - desde[0]) / 1000.0 + " s, avance " + mejor[0]);
            t.hud(false);
            teclas(false, false, false, false);
        });
        t.add("tirón", 250, () -> {
            Guardian d = cliente();
            Vec3 p = d.position();
            ver(new Vec3(p.x * 0.45, p.y + 5, p.z * 0.45), p.add(0, 3, 0));
        });
        t.add("tirón foto", 100, () -> t.shot("4_tiron"));
    }

    // ------------------------------------------------------------------ segunda parte

    private static void fases(ClientTest.Script t) {
        alEnd(t);
        t.add("lo llama el comando", 500, () -> t.cmd("end_update dragon"));
        t.waitFor("lo veo", 40000, () -> cliente() != null);
        t.waitFor("termina la entrada", 40000, () -> g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        String[] musica = {"end_update:musica.dragon_1", "end_update:musica.dragon_1", "end_update:musica.dragon_2", "end_update:musica.dragon_3"};
        t.add("música", 0, () -> t.check(musica[0].equals(g().musica()), "suena la música de la fase 1: " + g().musica()));
        for (int f = 1; f <= 3; f++) {
            int n = f;
            t.add("a la marca " + (f + 1), 300, () -> sv(d -> {
                enPie(d);
                d.setHealth(d.getMaxHealth() * (1.004F - n * 0.25F));
                frenteA(d, 14);
            }));
            t.add("golpe enorme", 300, () -> sv(d -> {
                com.axeliscore.plat.Plat.sinInvulnerable(d);
                d.hurt(fin().damageSources().playerAttack(yo()), 5000);
                t.check(d.getHealth() >= d.getMaxHealth() * (1 - n * 0.25F) - 1, "se detiene en la marca: " + d.resumen());
            }));
            t.waitFor("cambió a la fase " + (f + 1), 20000, () -> g().fase() == n);
            t.add("barra", 0, () -> t.hud(true));
            foto(t, "f" + (f + 1), 1300, 21, 10, 5, 6);
            t.waitFor("terminó de rugir", 9000, () -> !g().entrando());
            t.add("sin barra", 0, () -> {
                t.hud(false);
                t.check(musica[n].equals(g().musica()), "música de la fase " + (n + 1) + ": " + g().musica());
            });
            if (f == 1) {
                ataque(t, "latigazo", 1000, 22, 18, 9, 4);
            } else if (f == 2) {
                ataque(t, "rugido", 1500, 24, 20, 11, 4);
                novas(t);
            }
        }
        t.add("despega", 0, () -> sv(d -> d.forzar("despega")));
        foto(t, "g_despega", 900, 22, 16, 4, 5);
        t.waitFor("vuelve a volar", 8000, () -> g().momento() == Guardian.VUELA);
        foto(t, "g_vuela_furia", 900, 22, -16, -5, 5);
        t.add("morir", 0, () -> sv(d -> {
            d.forzar("suelo");
            d.setPos(18, fin().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 18, 12), 12);
            d.hurt(fin().damageSources().genericKill(), 100000);
        }));
        foto(t, "h_muere", 2600, 20, 16, 7, 3);
        foto(t, "h_muere2", 1700, 20, -16, 7, 3);
        t.waitFor("murió y se abrió el portal", 25000, () -> g() == null && portal());
        t.photo("i_portal", 2500, () -> ver(new Vec3(9, 74, 11), new Vec3(0, 64, 0)));
        t.add("fin", 200, () -> {
            t.check(fin().getDragonFight().hasPreviouslyKilledDragon(), "la pelea de Minecraft sabe que murió");
            ojos();
        });
        // revivirlo como en Minecraft: cuatro cristales en el portal
        t.add("cristales", 1000, () -> {
            int y = altoPortal();
            for (int[] c : new int[][] {{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) {
                t.cmd("execute in minecraft:the_end run summon minecraft:end_crystal " + (c[0] + 0.5) + " " + (y + 1) + " " + (c[1] + 0.5));
            }
            t.cmd("execute in minecraft:the_end run tp @a 30 80 30");
        });
        t.add("revivir", 500, () -> MC.getSingleplayerServer().execute(() -> fin().getDragonFight().tryRespawn()));
        t.waitFor("revive el dragón nuevo", 90000, () -> g() != null);
        t.waitFor("lo veo otra vez", 20000, () -> cliente() != null);
        t.add("revivido", 1500, () -> {
            t.check(fin().getDragons().isEmpty(), "el de Minecraft tampoco esta vez");
            t.log(g().resumen());
        });
    }

    /** La Supernova tres veces: detrás de una torre, detrás de una pared puesta por el jugador, y a la vista (gasta el tótem). */
    private static void novas(ClientTest.Script t) {
        for (int i = 0; i < 3; i++) {
            int n = i;
            t.add("sitio nova " + i, 400, () -> MC.getSingleplayerServer().execute(() -> {
                ServerPlayer p = yo();
                p.setHealth(p.getMaxHealth());
                p.setItemInHand(InteractionHand.OFF_HAND, n == 2 ? new ItemStack(Items.TOTEM_OF_UNDYING) : ItemStack.EMPTY);
                p.removeAllEffects();
                p.fallDistance = 0;
                Vec3 q;
                if (n == 0) {
                    var s = Ver.torres(fin()).get(2);
                    double k = 1 + (s.radio() + 3.2) / Math.hypot(s.x(), s.z());
                    q = piso((s.x() + 0.5) * k, (s.z() + 0.5) * k);
                } else {
                    q = piso(n == 1 ? 20.5 : -20.5, 16.5);
                }
                if (n == 1) {
                    // tres de ancho por tres de alto, entre él y el centro
                    Vec3 u = new Vec3(-q.x, 0, -q.z).normalize(), l = new Vec3(-u.z, 0, u.x);
                    for (int a = -2; a <= 2; a++) {
                        for (int b = 0; b < 4; b++) {
                            for (double w = 1.4; w < 2.6; w += 0.5) {
                                fin().setBlockAndUpdate(BlockPos.containing(q.x + u.x * w + l.x * a * 0.8, q.y + b, q.z + u.z * w + l.z * a * 0.8), Blocks.COBBLESTONE.defaultBlockState());
                            }
                        }
                    }
                }
                Ver.llevar(p, fin(), q.x, q.y + 0.1, q.z, 0, 0);
                g().forzar("nova");
            }));
            t.waitFor("la carga " + i, 25000, () -> g().momento() == Guardian.NOVA && g().etapa() == 1);
            t.add("mira", 3200, () -> {
                t.hud(true);
                ojos();
                mirar(new Vec3(0, MC.player.getY() + 6, 0));
            });
            t.add("foto aviso", 300, () -> t.shot("n_aviso_" + n));
            if (i == 2) {
                t.add("de lejos", 300, () -> {
                    t.hud(false);
                    ver(new Vec3(24, MC.player.getY() + 9, -22), new Vec3(0, MC.player.getY() + 6, 0));
                });
                t.add("de lejos foto", 200, () -> t.shot("n_estrella"));
            }
            t.waitFor("estalla " + i, 20000, () -> g().momento() != Guardian.NOVA);
            t.add("estalla foto", 2600, () -> t.shot("n_estalla_" + n));
            t.add("quién quedó", 300, () -> {
                ServerPlayer p = yo();
                boolean totem = !p.getItemInHand(InteractionHand.OFF_HAND).isEmpty();
                t.log("nova " + n + ": vida " + p.getHealth() + ", tótem " + totem + ", vivo " + p.isAlive());
                if (n < 2) {
                    t.check(p.isAlive() && p.getHealth() > 15, "a cubierto no le pasa nada (" + n + ")");
                } else {
                    t.check(!totem, "a la vista es muerte segura (gastó el tótem)");
                }
                t.hud(false);
                t.cmd("effect give @a minecraft:resistance infinite 4 true");
            });
            foto(t, "n_agotado_" + n, 1500, 19, 15, 7, 3);
            t.waitFor("quedó sin fuerzas", 9000, () -> g().momento() == Guardian.AGOTADO);
        }
    }

    // ------------------------------------------------------------------ lo que deja

    /** El Colmillo y los corazones: en la mano, en el inventario, su cuadro y sus poderes contra unos zombis. */
    private static void objetos(ClientTest.Script t, String[] cuales) {
        //#if MC >= 1.21 && MC < 26.1
        //$$ t.add("recargar", 6000, () -> t.cmd("reload"));
        //#endif
        t.add("preparar", 6000, () -> {
            t.hud(false);
            t.cmd("difficulty normal");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule spawn_mobs false");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule advance_time false");
            t.cmd("time set 14000");
            t.cmd("kill @e[type=!player]");
            t.cmd("gamemode creative @a");
            t.cmd("tp @a 0.5 ~ 0.5 0 0");
        });
        String[] v = {"", "_brasa", "_escarcha", "_tormenta"};
        for (String q : cuales) {
            String n = q.isEmpty() ? "normal" : q.substring(1);
            t.add("dar " + n, 600, () -> {
                t.cmd("clear @a");
                t.cmd("give @a end_update:colmillo" + q);
            });
            t.add("en primera", 700, () -> {
                ojos();
                MC.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                MC.player.setYRot(0);
                MC.player.setXRot(4);
                t.hud(false);
            });
            t.add("con mano", 100, () -> t.hud(true));
            t.add("primera foto", 500, () -> t.shot("o_" + n + "_mano"));
            t.add("sin mano", 100, () -> t.hud(false));
            t.photo("o_" + n + "_tercera", 500, () -> {
                Vec3 p = MC.player.position();
                ver(p.add(2.0, 1.7, 2.4), p.add(0, 1.05, 0));
            });
            t.add("zombis", 100, () -> {
                t.cmd("kill @e[type=minecraft:zombie]");
                for (int i = 0; i < 5; i++) {
                    t.cmd("execute at @p run summon minecraft:zombie ~ ~ ~" + (4 + i * 2.5) + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:20f}");
                }
            });
            t.add("camara", 600, () -> {
                Vec3 p = MC.player.position();
                ver(p.add(11, 5.5, 3), p.add(0, 1.2, 8));
            });
            float[] antes = {0};
            t.add("clava", 200, () -> MC.getSingleplayerServer().execute(() -> {
                antes[0] = vidaZombis();
                usar(4);
            }));
            t.add("espinas foto", 420, () -> t.shot("o_" + n + "_espinas"));
            if (n.equals("escarcha")) {
                t.add("espinas foto 2", 900, () -> t.shot("o_" + n + "_espinas2"));
                t.add("espinas foto 3", 1500, () -> {
                    Vec3 p = MC.player.position();
                    ver(p.add(4.2, 2.3, 3), p.add(0, 1.0, 5.5));
                });
                t.add("espinas foto 4", 100, () -> t.shot("o_" + n + "_cerca"));
                t.waitFor("revientan", 9000, () -> vidaZombis() < antes[0] - 50);
                t.add("espinas foto 5", 60, () -> t.shot("o_" + n + "_revienta"));
            }
            t.add("pegó", 900, () -> {
                float d = vidaZombis();
                t.log(n + ": hilera, vida de los zombis " + antes[0] + " -> " + d);
                t.check(antes[0] - d > 25, "la hilera les pega (" + n + ")");
                antes[0] = d;
                t.cmd("kill @e[type=minecraft:zombie]");
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    t.cmd("execute at @p run summon minecraft:zombie ~" + String.format(java.util.Locale.ROOT, "%.2f", Math.cos(a) * 5) + " ~ ~" + String.format(java.util.Locale.ROOT, "%.2f", Math.sin(a) * 5)
                            + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:20f}");
                }
            });
            t.add("camara 2", 500, () -> {
                Vec3 p = MC.player.position();
                ver(p.add(10, 7, -11), p.add(0, 1.0, 0));
            });
            t.add("estalla", 300, () -> MC.getSingleplayerServer().execute(() -> {
                antes[0] = vidaZombis();
                usar(30);
            }));
            t.add("estallido foto", 260, () -> t.shot("o_" + n + "_estrella"));
            t.add("estallido foto 2", n.equals("escarcha") ? 900 : 2800, () -> t.shot("o_" + n + "_estrella2"));
            t.add("estallido foto 3", n.equals("escarcha") ? 2300 : 0, () -> {
                if (n.equals("escarcha")) {
                    t.shot("o_" + n + "_estrella3");
                }
            });
            t.add("pegó 2", 2600, () -> {
                float d = vidaZombis();
                t.log(n + ": estallido, vida de los zombis " + antes[0] + " -> " + d);
                t.check(antes[0] - d > (n.equals("normal") ? 15 : 60), "el segundo poder les pega (" + n + ")");
                ojos();
            });
        }
        // cargándolo con el clic, como un jugador
        t.add("uno descansado", 300, () -> {
            t.cmd("clear @a");
            t.cmd("give @a end_update:colmillo");
            MC.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
        t.waitFor("ya descansó", 16000, () -> MC.player.getMainHandItem().getItem() instanceof com.endupdate.objeto.ColmilloItem c && !enfriando(c));
        t.add("golpe", 300, () -> {
            t.hud(true);
            MC.player.setXRot(6);
            net.minecraft.client.KeyMapping.click(MC.options.keyAttack.getKey());
        });
        t.add("golpe foto", 130, () -> t.shot("o_tajo"));
        t.add("golpe foto 2", 120, () -> t.shot("o_tajo2"));
        t.add("cargar", 900, () -> {
            t.hud(true);
            MC.player.setXRot(6);
            MC.options.keyUse.setDown(true);
        });
        t.add("cargando foto", 700, () -> t.shot("o_cargando"));
        t.add("listo foto", 1100, () -> t.shot("o_listo"));
        t.add("soltar", 100, () -> MC.options.keyUse.setDown(false));
        t.add("soltado foto", 250, () -> t.shot("o_soltado"));
        t.add("todo", 900, () -> {
            t.cmd("clear @a");
            t.cmd("give @a end_update:daga");
            t.cmd("give @a end_update:fragmento");
            for (String q : v) {
                t.cmd("give @a end_update:colmillo" + q);
            }
            for (int i = 1; i < 4; i++) {
                t.cmd("give @a end_update:corazon" + v[i]);
            }
            t.cmd("gamemode survival @a");
        });
        t.add("inventario", 900, () -> com.axeliscore.plat.client.Screens.open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(MC.player)));
        t.add("inventario foto", 700, () -> t.shot("o_inventario"));
        t.add("cerrar", 100, () -> com.axeliscore.plat.client.Screens.close());
        t.add("corazones al piso", 300, () -> {
            t.cmd("clear @a");
            for (int i = 1; i < 4; i++) {
                t.cmd("execute at @p run summon minecraft:item ~" + (i - 2) * 1.3 + " ~0.3 ~3 {PickupDelay:32000s,Item:{id:\"end_update:corazon" + v[i] + "\",Count:1b,count:1}}");
            }
        });
        t.photo("o_corazones", 900, () -> {
            Vec3 p = MC.player.position();
            ver(p.add(0, 1.0, 0.4), p.add(0, 0.5, 3));
        });
        t.add("herrería", 100, () -> MC.getSingleplayerServer().execute(() -> {
            int n = 0;
            for (var x : MC.getSingleplayerServer().getRecipeManager().getRecipes()) {
                //#if MC >= 1.20.2
                //$$ n += x.id().toString().contains("end_update") ? 1 : 0;
                //#else
                n += x.getId().getNamespace().equals("end_update") ? 1 : 0;
                //#endif
            }
            t.log("mis recetas: " + n);
            t.check(n >= 3, "están las recetas de la herrería");
        }));
        t.add("fin", 300, Escenario::ojos);
    }

    /** Lo que no tiene movimiento propio en la mano (escama, corazón, alas): que se vea en primera persona. */
    private static void mano(ClientTest.Script t) {
        t.add("preparar", 6000, () -> {
            t.cmd("time set 1500");
            t.cmd("gamemode survival @a");
            t.cmd("tp @a 0.5 ~ 0.5 0 0");
            t.hud(true);
        });
        for (String q : new String[] {"minecraft:diamond", "end_update:escama", "end_update:corazon_brasa", "end_update:alas", "end_update:colmillo", "axelis_core:sombrero_demo"}) {
            String n = q.substring(q.indexOf(':') + 1);
            t.add("dar " + n, 2500, () -> t.cmd("item replace entity @a weapon.mainhand with " + q));
            t.add("foto " + n, 300, () -> {
                t.log(n + ": mano " + MC.player.getMainHandItem() + ", fuerza " + MC.player.getAttackStrengthScale(1F) + ", tick " + MC.player.tickCount);
                t.shot("m_" + n);
            });
        }
        t.add("fin", 100, () -> {
        });
    }

    /** La pelea entera, con un jugador de mentira bien equipado ({@link Bot}). */
    private static void completa(ClientTest.Script t, float vida) {
        alEnd(t);
        t.add("equipo", 1500, () -> Bot.equipar(t));
        t.add("llamarlo", 500, () -> t.cmd("end_update dragon"));
        t.waitFor("lo veo", 40000, () -> cliente() != null);
        t.waitFor("termina la entrada", 40000, () -> g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        t.add("a pelear", 200, () -> {
            ojos();
            t.hud(true);
        });
        if (vida < 1) {
            t.add("empieza en otra fase", 300, () -> sv(d -> d.probarFase(vida)));
        }
        Bot b = new Bot(t);
        long[] foto = {System.currentTimeMillis(), 0};
        t.waitFor("le gana", vida < 1 ? 780000 : 1260000, () -> {
            long ya = System.currentTimeMillis();
            if (ya - foto[0] > 45000 && foto[1] < 24) {
                foto[0] = ya;
                t.shot("c_" + String.format("%02d", foto[1]++));
            }
            return b.paso();
        });
        t.add("cuentas", 0, () -> {
            Bot.teclas(false, false, false, false);
            b.resumen();
        });
        t.add("premios", 2000, () -> {
            if (!b.gano) {
                t.log("no le ganó: sin premios que revisar");
                return;
            }
            var inv = yo().getInventory();
            StringBuilder q = new StringBuilder();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (!inv.getItem(i).isEmpty()) {
                    q.append(inv.getItem(i)).append(", ");
                }
            }
            t.log("inventario: " + q);
            t.check(inv.contains(new ItemStack(com.endupdate.objeto.Objetos.FRAGMENTO.get())), "me dio el fragmento de colmillo");
            t.check(inv.contains(new ItemStack(com.endupdate.objeto.Objetos.ESCAMA.get())), "me dio escamas");
            for (String q2 : b.cadenas() > 0 ? new String[] {"cadena", "guardian"} : new String[] {"guardian"}) {
                t.check(com.axeliscore.data.Logros.tiene(yo(), com.axeliscore.plat.Ids.rl(EndUpdate.MODID, q2)), "logro " + q2);
            }
        });
        t.add("premio foto", 500, () -> t.shot("c_premio"));
    }

    /** Las Alas del Guardián: puestas, volando, el aletazo, en picada y las cuatro versiones. */
    private static void alas(ClientTest.Script t) {
        t.add("preparar", 6000, () -> {
            t.hud(false);
            t.cmd("difficulty peaceful");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule advance_time false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule advance_weather false");
            t.cmd("time set 1500");
            t.cmd("weather clear");
            t.cmd("gamemode survival @a");
            t.cmd("tp @a 0.5 ~ 0.5 0 0");
        });
        String[] v = {"", "_brasa", "_escarcha", "_tormenta"};
        for (String q : v) {
            String n = q.isEmpty() ? "normal" : q.substring(1);
            t.add("poner " + n, 900, () -> t.cmd("item replace entity @a armor.chest with end_update:alas" + q));
            t.add("espalda", 500, () -> {
                MC.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                MC.player.setYRot(20);
                MC.player.setXRot(8);
            });
            t.add("espalda foto", 700, () -> t.shot("a_" + n + "_espalda"));
            if (q.isEmpty()) {
                t.add("frente", 200, () -> MC.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
                t.add("frente foto", 700, () -> t.shot("a_" + n + "_frente"));
                t.add("caminar", 100, () -> {
                    MC.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                    MC.options.keyUp.setDown(true);
                    MC.options.keySprint.setDown(true);
                });
                t.add("caminar foto", 1200, () -> t.shot("a_" + n + "_corre"));
                t.add("parar", 100, () -> {
                    MC.options.keyUp.setDown(false);
                    MC.options.keySprint.setDown(false);
                });
            }
            t.add("arriba", 100, () -> t.cmd("tp @a ~ ~70 ~ 20 6"));
            t.add("abre", 700, () -> MC.getSingleplayerServer().execute(() -> yo().startFallFlying()));
            t.waitFor("vuela", 5000, () -> MC.player.isFallFlying());
            t.add("planeo foto", 900, () -> t.shot("a_" + n + "_planeo"));
            // de lado y desde arriba, volando junto a él
            for (int c = 0; c < 2; c++) {
                int lado = c;
                long[] hasta = {0};
                t.waitFor("junto a él " + c, 6000, () -> {
                    if (hasta[0] == 0) {
                        hasta[0] = System.currentTimeMillis() + 700;
                    }
                    Vec3 p = MC.player.getPosition(1F), d = Combate.adelante(MC.player.getYRot()), l = new Vec3(-d.z, 0, d.x);
                    ver(lado == 0 ? p.add(d.scale(-2.6)).add(l.scale(2.8)).add(0, 3.0, 0) : p.add(d.scale(3.4)).add(l.scale(-3.0)).add(0, -0.9, 0), p.add(0, 0.3, 0));
                    return System.currentTimeMillis() > hasta[0];
                });
                t.add("junto a él foto", 0, () -> t.shot("a_" + n + (lado == 0 ? "_arriba" : "_abajo")));
            }
            t.add("ojos", 50, Escenario::ojos);
            float[] antes = {0, 0};
            t.add("salta", 0, () -> {
                antes[0] = AlasCliente.quedan();
                antes[1] = (float) MC.player.getDeltaMovement().y;
                MC.options.keyJump.setDown(true);
            });
            t.waitFor("aleteó", 4000, () -> AlasCliente.quedan() < antes[0] - 0.5F);
            t.add("aleteo foto 1", 60, () -> t.shot("a_" + n + "_aleteo1"));
            t.add("aleteo foto 2", 140, () -> t.shot("a_" + n + "_aleteo2"));
            t.add("subió", 60, () -> {
                MC.options.keyJump.setDown(false);
                t.log(n + ": quedan " + antes[0] + " -> " + AlasCliente.quedan() + ", vy " + antes[1] + " -> " + MC.player.getDeltaMovement().y + ", va a " + MC.player.getDeltaMovement().length());
                t.check(MC.player.getDeltaMovement().y > antes[1] + 0.1, "el aletazo lo empuja hacia arriba");
            });
            if (q.isEmpty()) {
                t.add("picada", 100, () -> MC.player.setXRot(62));
                t.add("picada foto", 900, () -> t.shot("a_" + n + "_picada"));
                t.add("frena", 50, () -> MC.player.setXRot(-32));
                t.add("frena foto", 700, () -> t.shot("a_" + n + "_freno"));
                t.add("primera", 100, () -> {
                    t.hud(true);
                    MC.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                    MC.player.setXRot(4);
                    MC.options.keyJump.setDown(true);
                });
                t.add("primera foto", 350, () -> t.shot("a_" + n + "_medidor"));
                t.add("soltar", 50, () -> {
                    MC.options.keyJump.setDown(false);
                    t.hud(false);
                });
            }
            t.add("bajar", 300, () -> {
                t.cmd("tp @a 0.5 200 0.5");
                t.cmd("effect give @a minecraft:slow_falling 3 1 true");
                t.cmd("execute at @a run tp @a 0.5 -60 0.5");
                t.cmd("spreadplayers 0 0 0 1 false @a");
            });
            t.add("calma", 900, () -> t.log("en el suelo " + MC.player.onGround()));
        }
        t.add("soporte", 300, () -> {
            for (int i = 0; i < 4; i++) {
                t.cmd("execute at @p run summon minecraft:armor_stand ~" + (i * 2 - 3) + " ~ ~4 {ShowArms:1b,Rotation:[" + (i % 2 == 0 ? 180 : 0) + "f,0f],Tags:[\"alas" + i + "\"]}");
                t.cmd("item replace entity @e[tag=alas" + i + "] armor.chest with end_update:alas" + v[i]);
            }
        });
        t.photo("a_soportes", 1500, () -> {
            Vec3 p = MC.player.position();
            ver(p.add(0, 2.2, -0.5), p.add(0, 1.0, 4));
        });
        t.add("dar", 300, () -> {
            ojos();
            for (String q : v) {
                t.cmd("give @a end_update:alas" + q);
            }
            t.cmd("give @a end_update:escama 5");
            t.hud(true);
        });
        t.add("inventario", 800, () -> com.axeliscore.plat.client.Screens.open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(MC.player)));
        t.add("inventario foto", 800, () -> t.shot("a_inventario"));
        t.add("cerrar", 100, com.axeliscore.plat.client.Screens::close);
        t.add("logros", 300, () -> {
            for (String q : new String[] {"alas", "aletazo"}) {
                t.check(com.axeliscore.data.Logros.tiene(yo(), com.axeliscore.plat.Ids.rl(EndUpdate.MODID, q)), "logro " + q);
            }
            for (String q : new String[] {"raiz", "campana", "cadena", "cubierto", "guardian", "nadie_cayo"}) {
                EndUpdate.logro(yo(), q);
            }
        });
        t.add("pantalla de logros", 900, () -> com.axeliscore.plat.client.Screens.open(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(MC.player.connection.getAdvancements())));
        t.add("logros foto", 1500, () -> t.shot("a_logros"));
        t.add("cerrar logros", 100, com.axeliscore.plat.client.Screens::close);
        t.add("escama en la mano", 2200, () -> {
            t.cmd("clear @a");
            t.cmd("give @a end_update:escama 5");
            MC.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
        t.add("escama foto", 2200, () -> t.shot("a_escama"));
        t.add("alas en la mano", 2200, () -> t.cmd("item replace entity @a weapon.mainhand with end_update:alas"));
        t.add("alas foto", 2200, () -> t.shot("a_en_mano"));
        t.add("fin", 200, Escenario::ojos);
    }

    private static boolean enfriando(net.minecraft.world.item.Item it) {
        //#if MC >= 26.1
        //$$ return MC.player.getCooldowns().isOnCooldown(new ItemStack(it));
        //#else
        return MC.player.getCooldowns().isOnCooldown(it);
        //#endif
    }

    private static float vidaZombis() {
        float s = 0;
        for (var z : MC.getSingleplayerServer().overworld().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.monster.Monster.class), x -> x.isAlive())) {
            s += z.getHealth();
        }
        return s;
    }

    /** Lo usa como si lo hubiera tenido apretado tantos ticks. */
    private static void usar(int ticks) {
        ServerPlayer p = yo();
        ItemStack st = p.getMainHandItem();
        st.getItem().releaseUsing(st, p.level(), p, 72000 - ticks);
    }

    // ------------------------------------------------------------------ con los shaders

    /** El dragón con los shaders en ultra: que se vea, que brille lo que debe y que la cadena salga bien. */
    private static void ultra(ClientTest.Script t) {
        alEnd(t);
        t.add("shaders", 5000, () -> {
            com.axeliscore.shaders.client.ShadersCore.calidad(com.axeliscore.shaders.client.ShadersCore.ULTRA);
            com.axeliscore.shaders.client.ShadersCore.prender(true);
        });
        t.photo("u_campana", 2500, () -> {
            Vec3 c = centro();
            ver(c.add(5.2, -0.6, 8.2), c.add(0, 1.0, 0));
        });
        t.photo("u_patio", 1600, () -> {
            Vec3 c = centro();
            ver(c.add(14, 34, 34), c.add(0, -6, 2));
        });
        t.photo("u_patio_cerca", 700, () -> {
            Vec3 c = centro();
            ver(c.add(-10, 0.5, 17), c.add(3, -4, 2));
        });
        t.add("lo llama el comando", 100, () -> {
            ojos();
            t.cmd("end_update dragon");
        });
        t.waitFor("lo veo", 40000, () -> cliente() != null);
        entrada(t);
        t.add("vuela", 0, () -> sv(d -> d.forzar("vuela")));
        foto(t, "u_vuela", 1500, 26, 18, 6, 4);
        t.add("baja", 0, () -> sv(d -> d.forzar("flota")));
        t.waitFor("la cadena llega cerca", 15000, () -> g().cadena() != null && g().cadena().distanceTo(yo()) < 14);
        foto(t, "u_flota", 700, 21, 14, 3, 6);
        t.add("suelo", 0, () -> sv(d -> {
            d.setPos(20, fin().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 20, 8), 8);
            d.forzar("suelo");
        }));
        t.add("frente a él", 600, () -> sv(d -> frenteA(d, 12)));
        foto(t, "u_suelo", 900, 18, 15, 5, 5);
        foto(t, "u_cara", 200, 17, 3, 5, 7);
        ataque(t, "coletazo", 800, 16, 18, 10, 3);
        ataque(t, "llamarada", 1700, 24, 20, 10, 3);
        ataque(t, "espinas", 1500, 24, 20, 13, 2);
        t.add("fin", 200, () -> {
            t.check(com.axeliscore.shaders.client.ShadersCore.aviso() == null, "los shaders siguen bien");
            ojos();
        });
    }

    /** Lo que pidió Axelis el 25 de diciembre: cristales que salen de las alas, varios rayos, pinchos, grietas, y la onda de la Supernova. */
    private static void peligros(ClientTest.Script t, boolean ultra) {
        alEnd(t);
        if (ultra) {
            t.add("shaders", 5000, () -> {
                com.axeliscore.shaders.client.ShadersCore.calidad(com.axeliscore.shaders.client.ShadersCore.ULTRA);
                com.axeliscore.shaders.client.ShadersCore.prender(true);
            });
        }
        t.add("lo llama el comando", 500, () -> t.cmd("end_update dragon"));
        t.waitFor("lo veo", 40000, () -> cliente() != null);
        t.waitFor("termina la entrada", 40000, () -> g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        // el daño por porcentaje: con armadura normal, exagerada y con mucha vida
        for (double[] q : new double[][] {{0, 0, 20}, {20, 12, 20}, {100, 100, 20}, {1000, 1000, 200}}) {
            t.add("armadura " + (int) q[0], 300, () -> MC.getSingleplayerServer().execute(() -> {
                ServerPlayer p = yo();
                p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(q[2]);
                p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(q[0]);
                p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(q[1]);
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.setHealth(p.getMaxHealth());
                float antes = p.getHealth();
                g().probarGolpe(p, 10);
                float parte = (antes - p.getHealth()) / p.getMaxHealth();
                t.log("golpe de 10 con armadura " + p.getArmorValue() + " y vida " + p.getMaxHealth() + ": quita " + Math.round(parte * 100) + " %");
                t.check(parte > 0.2F, "la armadura no lo vuelve intocable (" + parte + ")");
                p.setHealth(p.getMaxHealth());
            }));
        }
        t.add("como antes", 300, () -> MC.getSingleplayerServer().execute(() -> {
            ServerPlayer p = yo();
            p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(20);
            p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
            p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            aguanta(p);
            Vec3 q = piso(18, 14);
            Ver.llevar(p, fin(), q.x, q.y + 0.1, q.z, 0, 0);
        }));
        // los cristales: le crecen en las alas, salen y se clavan
        t.add("vuela", 1500, () -> sv(d -> d.forzar("flota")));
        t.waitFor("llegó", 15000, () -> g().cadena() != null && g().position().distanceTo(yo().position()) < 26);
        t.add("agujas", 0, () -> sv(d -> d.probarAgujas()));
        for (int i = 0; i < 7; i++) {
            int n = i;
            t.add("agujas " + i, 330, () -> {
                verDragon(20, 17, 3, 5);
                t.shot("p_agujas_" + n);
            });
        }
        for (int f = 1; f <= 3; f++) {
            int n = f;
            t.add("fase " + (f + 1), 700, () -> sv(d -> {
                d.probarFase(0.99F - n * 0.25F);
                d.forzar("rayo");
            }));
            t.waitFor("se planta " + f, 15000, () -> g().momento() == Guardian.RAYO && g().etapa() == 1);
            t.add("dispara", 2600, () -> {
            });
            t.add("rayos", 100, () -> {
                t.log("fase " + (n + 1) + ": " + g().resumenRayos());
                t.check(g().resumenRayos().startsWith(new int[] {1, 2, 3, 5}[n] + " rayos"), "los rayos de la fase " + (n + 1));
                Vec3 c = MC.player.position(), d = cliente().position(), l = new Vec3(-(d.z - c.z), 0, d.x - c.x).normalize();
                ver(c.add(l.scale(26)).add(0, 11, 0), c.lerp(d, 0.35));
            });
            t.add("rayos foto", 120, () -> t.shot("p_rayos_" + (n + 1)));
            t.waitFor("acaba " + f, 15000, () -> g().momento() != Guardian.RAYO);
            t.add("quedó", 300, () -> t.log("después: " + g().resumenRayos()));
        }
        t.add("pinchos", 0, () -> MC.getSingleplayerServer().execute(() -> {
            g().brotar(fin());
            g().probarGrieta(yo().getX() + 6, yo().getZ() + 2);
            g().probarGrieta(yo().getX() - 2, yo().getZ() + 9);
        }));
        t.add("pinchos avisan", 700, () -> {
            Vec3 c = MC.player.position();
            ver(c.add(-7, 7, -10), c.add(1, 0, 2));
        });
        t.add("pinchos aviso foto", 120, () -> t.shot("p_pinchos_aviso"));
        t.add("pinchos salen", 2300, () -> {
        });
        t.add("pinchos foto", 120, () -> t.shot("p_pinchos"));
        t.add("cerca", 200, () -> {
            Vec3 c = MC.player.position();
            ver(c.add(9.5, 2.2, 6), c.add(5, 0.6, 1.5));
        });
        t.add("grieta foto", 120, () -> t.shot("p_grieta"));
        // la Supernova, detrás de una torre
        t.add("detrás de la torre", 500, () -> MC.getSingleplayerServer().execute(() -> {
            ServerPlayer p = yo();
            var s = Ver.torres(fin()).get(2);
            double k = 1 + (s.radio() + 3.2) / Math.hypot(s.x(), s.z());
            Vec3 q = piso((s.x() + 0.5) * k, (s.z() + 0.5) * k);
            Ver.llevar(p, fin(), q.x, q.y + 0.1, q.z, 0, 0);
            normal(p);
            g().forzar("nova");
        }));
        t.add("avisa desde que sale", 900, () -> {
            t.hud(true);
            ojos();
            mirar(new Vec3(0, MC.player.getY() + 6, 0));
            t.check(cliente().cuenta() > 0, "avisa desde que vuela al centro");
        });
        t.add("aviso foto", 120, () -> t.shot("p_nova_avisa"));
        t.waitFor("la carga", 25000, () -> g().etapa() == 1);
        t.waitFor("estalla", 30000, () -> g().momento() != Guardian.NOVA);
        for (int i = 0; i < 8; i++) {
            int n = i;
            t.add("onda " + i, 130, () -> {
                // desde atrás y arriba: se ve la torre, a quien se cubre y la onda que pasa por los dos lados
                t.hud(false);
                Vec3 c = MC.player.position(), u = new Vec3(c.x, 0, c.z).normalize();
                ver(c.add(u.scale(15)).add(-u.z * 5, 9, u.x * 5), c.subtract(u.scale(6)).add(0, 2, 0));
                t.shot("p_onda_" + n);
            });
        }
        t.add("se salvó", 1500, () -> t.check(yo().isAlive() && yo().getHealth() > 10, "cubierto no le pasa nada: " + yo().getHealth()));
        t.add("a la vista", 500, () -> MC.getSingleplayerServer().execute(() -> {
            Vec3 q = piso(-14, 7);
            Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 0, 0);
            yo().setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            g().forzar("nova");
        }));
        t.waitFor("la carga 2", 25000, () -> g().momento() == Guardian.NOVA && g().etapa() == 1);
        t.waitFor("estalla 2", 30000, () -> g().momento() != Guardian.NOVA);
        t.add("llega la onda", 4000, () -> {
        });
        t.add("lo mató", 300, () -> t.check(yo().getItemInHand(InteractionHand.OFF_HAND).isEmpty(), "sin cubrirse gastó el tótem"));
        t.add("fin", 200, Escenario::ojos);
    }

    /** Un jugador de mentira, parado ahí: para probar lo que cambia cuando hay más gente. */
    private static ServerPlayer falso(String n, double x, double z) {
        var quien = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(n.getBytes()), n);
        //#if MC >= 26.1
        //$$ ServerPlayer p = new ServerPlayer(MC.getSingleplayerServer(), fin(), quien, net.minecraft.server.level.ClientInformation.createDefault());
        //$$ new net.minecraft.server.network.ServerGamePacketListenerImpl(MC.getSingleplayerServer(), new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), p,
        //$$         net.minecraft.server.network.CommonListenerCookie.createInitial(quien, false)) {
        //$$     @Override
        //$$     public void send(net.minecraft.network.protocol.Packet<?> q) {
        //$$     }
        //$$ };
        //#else
        ServerPlayer p = net.minecraftforge.common.util.FakePlayerFactory.get(fin(), quien);
        //#endif
        Vec3 q = piso(x, z);
        p.setPos(q.x, q.y, q.z);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        return p;
    }

    private static final List<ServerPlayer> FALSOS = new java.util.ArrayList<>();

    private static net.minecraft.world.InteractionResult poner(ServerPlayer p, ItemStack st, BlockPos sobre) {
        p.setItemInHand(InteractionHand.MAIN_HAND, st);
        return p.gameMode.useItemOn(p, p.level(), st, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(sobre).add(0, 0.5, 0), net.minecraft.core.Direction.UP, sobre, false));
    }

    /** Lo que pidió Axelis después de ganarle: la entrada desde el cielo, no construir, no volver a entrar, turnos, cristales por jugador, daño por jugador y tiempo de regresar a pegarle. */
    private static void reglas(ClientTest.Script t) {
        alEnd(t);
        BlockPos[] obra = {null};
        t.add("antes de la pelea", 600, () -> MC.getSingleplayerServer().execute(() -> {
            Vec3 q = piso(16.5, 6.5);
            Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 0, 0);
        }));
        t.add("construir antes", 700, () -> MC.getSingleplayerServer().execute(() -> {
            obra[0] = BlockPos.containing(piso(18.5, 6.5)).below();
            poner(yo(), new ItemStack(Items.COBBLESTONE, 8), obra[0]);
            t.check(fin().getBlockState(obra[0].above()).is(Blocks.COBBLESTONE), "antes de la pelea se puede construir");
            yo().gameMode.destroyBlock(obra[0].above());
            t.check(fin().getBlockState(obra[0].above()).isAir(), "y romper");
        }));
        for (int i = 1; i <= 3; i++) {
            int n = i;
            long[] otra = {0};
            t.waitFor("sonó " + i, 15000, () -> {
                if (Pelea.campana(fin()).toques() < n && System.currentTimeMillis() > otra[0]) {
                    otra[0] = System.currentTimeMillis() + 700;
                    MC.getSingleplayerServer().execute(() -> yo().attack(Pelea.campana(fin())));
                }
                return Pelea.campana(fin()).toques() >= n;
            });
            if (i == 1) {
                t.add("aviso", 900, () -> {
                    t.hud(true);
                    ojos();
                });
                t.add("aviso foto", 1300, () -> t.shot("r_aviso"));
            }
        }
        t.waitFor("lo veo", 40000, () -> cliente() != null);
        // la entrada, medida tick por tick: ni pisos, ni torres, ni de lado
        double[] mide = {99, 99, 0, 0};
        Vec3[] antes = {null};
        t.waitFor("entra", 40000, () -> {
            Guardian d = g();
            if (d == null) {
                return false;
            }
            Vec3 p = d.position();
            if (d.momento() == Guardian.ENTRA && d.etapa() >= 1) {
                for (var s : Ver.torres(fin())) {
                    if (p.y < s.alto() + 7) {
                        mide[0] = Math.min(mide[0], Math.hypot(p.x - s.x() - 0.5, p.z - s.z() - 0.5) - s.radio());
                    }
                }
                mide[1] = Math.min(mide[1], p.y - piso(12, 0).y);
                if (antes[0] != null && d.etapa() < 3 && p.subtract(antes[0]).horizontalDistance() > 1) {
                    Vec3 v = p.subtract(antes[0]);
                    float va = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
                    mide[2] = Math.max(mide[2], Math.abs(net.minecraft.util.Mth.wrapDegrees(va - d.getYRot())));
                }
                antes[0] = p;
                mide[3]++;
            }
            return d.momento() != Guardian.ENTRA && d.listo() && !com.axeliscore.cine.client.CamaraCine.activa();
        });
        t.add("cómo entró", 0, () -> {
            t.log(String.format(java.util.Locale.ROOT, "entrada: lo más cerca de una torre %.1f, lo más bajo %.1f, lo más de lado %.0f grados (%d medidas)", mide[0], mide[1], mide[2], (int) mide[3]));
            t.check(mide[0] > 6 && mide[1] > 5 && mide[2] < 25, "no cruza torres ni el piso, y vuela de frente");
        });
        t.add("construir en la pelea", 500, () -> MC.getSingleplayerServer().execute(() -> {
            poner(yo(), new ItemStack(Items.COBBLESTONE, 8), obra[0]);
            t.check(fin().getBlockState(obra[0].above()).isAir(), "en la pelea no se puede construir");
            t.check(yo().getMainHandItem().getCount() == 8, "ni se gastan los bloques");
            yo().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
            yo().gameMode.useItem(yo(), fin(), yo().getMainHandItem(), InteractionHand.MAIN_HAND);
            t.check(yo().getMainHandItem().is(Items.LAVA_BUCKET), "ni vaciar cubetas");
            yo().gameMode.destroyBlock(obra[0]);
            t.check(!fin().getBlockState(obra[0]).isAir(), "ni romper");
            yo().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }));
        t.add("no se construye foto", 100, () -> t.shot("r_no_construir"));
        // con más gente
        t.add("llegan cuatro", 200, () -> MC.getSingleplayerServer().execute(() -> {
            aguanta(yo());
            FALSOS.clear();
            FALSOS.add(falso("Ana", -20, 8));
            FALSOS.add(falso("Beto", 6, -24));
            FALSOS.add(falso("Caro", -10, 25));
            FALSOS.add(falso("Dani", 27, -12));
            fin().players().addAll(FALSOS);
            java.util.Map<String, Integer> veces = new java.util.TreeMap<>();
            String antes2 = "";
            int seguidas = 0;
            StringBuilder orden = new StringBuilder();
            for (int i = 0; i < 50; i++) {
                String n = g().probarTurno().getName().getString();
                veces.merge(n, 1, Integer::sum);
                seguidas += n.equals(antes2) ? 1 : 0;
                antes2 = n;
                orden.append(n.charAt(0));
            }
            t.log("turnos: " + veces + " " + orden);
            t.check(veces.size() == 5 && seguidas == 0 && veces.values().stream().allMatch(v -> v >= 5), "ataca a todos, sin repetir dos veces seguidas");
            float[] quita = new float[2];
            for (int i = 0; i < 2; i++) {
                g().probarJugadores(i == 0 ? 1 : 10);
                yo().setHealth(1000);
                g().probarGolpe(yo(), 6);
                quita[i] = 1000 - yo().getHealth();
            }
            t.log("golpe solo " + quita[0] + ", con diez " + quita[1]);
            t.check(quita[1] > quita[0] * 1.5F, "con más jugadores pega más");
            g().probarJugadores(5);
            g().probarFase(0.70F);
            g().forzar("cura");
        }));
        t.waitFor("manda los cristales", 25000, () -> !curas().isEmpty());
        t.add("cuántos", 1500, () -> MC.getSingleplayerServer().execute(() -> {
            StringBuilder b = new StringBuilder();
            boolean todos = true;
            List<ServerPlayer> gente = new java.util.ArrayList<>(FALSOS);
            gente.add(yo());
            for (ServerPlayer p : gente) {
                int c = 0;
                for (var e : curas()) {
                    c += Math.hypot(e.getX() - p.getX(), e.getZ() - p.getZ()) < 22 ? 1 : 0;
                }
                b.append(p.getName().getString()).append(' ').append(c).append(", ");
                todos &= c >= 2;
            }
            t.log("cristales: " + curas().size() + "; cerca de cada quien: " + b);
            t.check(curas().size() == 15 && todos, "tres por jugador, y a todos les tocan cerca");
        }));
        t.add("cristales vista", 700, () -> ver(piso(0, 0).add(34, 44, 34), piso(0, 0).add(0, 10, 0)));
        t.add("cristales foto", 200, () -> t.shot("r_cristales"));
        t.add("los rompen", 500, () -> MC.getSingleplayerServer().execute(() -> {
            fin().players().removeAll(FALSOS);
            curas().forEach(e -> Plat.hurt(e, fin().damageSources().playerAttack(yo()), 1));
        }));
        // detrás de una torre, estalla, y corre a pegarle
        t.waitFor("se cansó", 20000, () -> g().momento() == Guardian.AGOTADO || g().momento() == Guardian.LEVANTA || g().momento() == Guardian.SUELO);
        t.add("detrás de la torre", 500, () -> MC.getSingleplayerServer().execute(() -> {
            var s = Ver.torres(fin()).get(2);
            double k = 1 + (s.radio() + 2.6) / Math.hypot(s.x(), s.z());
            Vec3 q = piso((s.x() + 0.5) * k, (s.z() + 0.5) * k);
            normal(yo());
            Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 0, 0);
            ojos();
            g().forzar("nova");
        }));
        t.waitFor("carga", 25000, () -> g().momento() == Guardian.NOVA && g().etapa() == 1);
        t.waitFor("estalla", 30000, () -> g().momento() != Guardian.NOVA);
        t.add("pasa la onda", 1700, () -> {
        });
        long[] corre = {0, 0};
        int[] lado = {1};
        t.waitFor("llega con él", 20000, () -> {
            Guardian d = cliente();
            if (corre[0] == 0) {
                corre[0] = System.currentTimeMillis();
                t.check(yo().isAlive(), "la torre lo tapó");
            }
            Vec3 p = MC.player.position(), q = d.position();
            // rodea la torre y luego derecho
            for (var s : Ver.torres(fin())) {
                double x = p.x - s.x() - 0.5, z = p.z - s.z() - 0.5, r0 = Math.hypot(x, z);
                if (r0 < s.radio() + 7 && (q.x - p.x) * x + (q.z - p.z) * z < 0) {
                    double a = Math.atan2(z, x) + 0.7;
                    q = new Vec3(s.x() + 0.5 + Math.cos(a) * (s.radio() + 7), p.y, s.z() + 0.5 + Math.sin(a) * (s.radio() + 7));
                }
            }
            MC.player.setYRot((float) Math.toDegrees(Math.atan2(-(q.x - p.x), q.z - p.z)));
            MC.player.setXRot(0);
            teclas(true, true, false, MC.player.horizontalCollision);
            if (Math.hypot(d.getX() - p.x, d.getZ() - p.z) < 8) {
                teclas(false, false, false, false);
                corre[1] = System.currentTimeMillis();
                return true;
            }
            return false;
        });
        t.add("llegó", 0, () -> {
            t.log("tardó " + (corre[1] - corre[0]) / 1000.0 + " s en llegar; el dragón: " + g().resumen());
            t.check(g().momento() == Guardian.AGOTADO, "todavía está tirado");
            mirar(cliente().position().add(0, 2, 0));
        });
        t.add("llegó foto", 200, () -> t.shot("r_llego"));
        t.waitFor("se levanta", 20000, () -> g().momento() != Guardian.AGOTADO);
        t.add("le quedó", 0, () -> {
            double seg = (System.currentTimeMillis() - corre[1]) / 1000.0;
            t.log("tuvo " + seg + " s para pegarle");
            t.check(seg > 4.5, "da tiempo de pegarle");
        });
        // y mientras esté tirado le duele hasta el tope; al llegar ahí se levanta (nunca se queda tirado sin que le duela)
        t.add("otra supernova", 300, () -> MC.getSingleplayerServer().execute(() -> {
            var s = Ver.torres(fin()).get(2);
            double k = 1 + (s.radio() + 2.6) / Math.hypot(s.x(), s.z());
            Vec3 q = piso((s.x() + 0.5) * k, (s.z() + 0.5) * k);
            aguanta(yo());
            Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 0, 0);
            g().probarFase(0.49F);
            g().forzar("nova");
        }));
        t.waitFor("carga otra", 25000, () -> g().momento() == Guardian.NOVA && g().etapa() == 1);
        t.waitFor("cae otra", 30000, () -> g().momento() == Guardian.AGOTADO);
        float[] vida = {0};
        t.add("le pega", 200, () -> vida[0] = g().getHealth());
        t.waitFor("se levanta de tanto golpe", 12000, () -> {
            if (g().momento() == Guardian.AGOTADO) {
                MC.getSingleplayerServer().execute(() -> {
                    Plat.sinInvulnerable(g());
                    Plat.hurt(g(), fin().damageSources().playerAttack(yo()), 40);
                });
                return false;
            }
            return true;
        });
        t.add("cuánto le quitó", 0, () -> {
            float q = (vida[0] - g().getHealth()) / g().getMaxHealth();
            t.log("después de la supernova se le puede quitar " + q);
            t.check(q > 0.08F && q < 0.12F, "le duele hasta que se levanta");
        });
        // el portal
        BlockPos portal = new BlockPos(8, 100, 8);
        t.add("afuera", 1500, () -> MC.getSingleplayerServer().execute(() -> {
            ServerLevel casa = MC.getSingleplayerServer().overworld();
            aguanta(yo());
            FALSOS.clear();
            FALSOS.add(falso("Eva", 16, -14));
            FALSOS.get(0).setPos(150, 64, 150);
            fin().players().addAll(FALSOS);
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    BlockPos q = portal.offset(x, 0, z);
                    boolean hueco = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                    for (int y = 1; y < 6; y++) {
                        casa.setBlockAndUpdate(q.above(y), Blocks.AIR.defaultBlockState());
                    }
                    casa.setBlock(q.below(2), Blocks.STONE.defaultBlockState(), 2);
                    casa.setBlock(q.below(), hueco ? Blocks.LAVA.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
                    casa.setBlock(q, hueco ? Blocks.END_PORTAL.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState(), 2);
                }
            }
            Ver.llevar(yo(), casa, 8.5, 103, 13.5, 180, 30);
        }));
        t.add("al portal", 1200, () -> MC.getSingleplayerServer().execute(() -> Ver.llevar(yo(), MC.getSingleplayerServer().overworld(), 8.5, 102.5, 8.5, 180, 30)));
        t.add("rechazado", 300, () -> {
            ojos();
            t.shot("r_portal");
            Vec3 p = yo().position();
            t.log("quedó en " + p + " " + yo().level().dimension());
            t.check(yo().level() != fin(), "el portal no lo deja entrar mientras hay pelea");
            t.check(p.y > 100.5 && Math.hypot(p.x - 8.5, p.z - 8.5) > 1.4, "y lo deja en tierra firme");
        });
        t.add("ya no queda nadie", 3500, () -> MC.getSingleplayerServer().execute(() -> {
            fin().players().removeAll(FALSOS);
            Ver.llevar(yo(), MC.getSingleplayerServer().overworld(), 8.5, 102.5, 8.5, 180, 30);
        }));
        t.waitFor("ahora sí entra", 20000, () -> yo().level() == fin() && MC.level != null && MC.level.dimension() == Level.END);
        t.add("la pelea vuelve a empezar", 1500, () -> t.check(g() == null && Pelea.campana(fin()) != null, "sin nadie adentro, la pelea vuelve a la campana"));
    }

    /** Lo que quedó donde murió: su cuerpo, su lápida o sus cosas en el piso (según los mods que haya). */
    private static String restos(Vec3 q) {
        java.util.Map<String, Integer> m = new java.util.TreeMap<>();
        for (var e : fin().getAllEntities()) {
            if (!(e instanceof ServerPlayer) && e.position().distanceTo(q) < 9 && !(e instanceof com.endupdate.dragon.Efecto) && !(e instanceof Guardian) && !(e instanceof Cadena)) {
                m.merge(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())), 1, Integer::sum);
            }
        }
        for (int cx = -7; cx <= 7; cx++) {
            for (int cz = -7; cz <= 7; cz++) {
                // (algunas lápidas se ponen lejos de donde cayó)
                for (var b : fin().getChunk(cx, cz).getBlockEntities().entrySet()) {
                    m.merge("bloque " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b.getValue().getBlockState().getBlock()) + " a " + Math.round(Math.sqrt(b.getKey().distToCenterSqr(q))), 1, Integer::sum);
                }
            }
        }
        return m.toString();
    }

    /** Cae de verdad en la pelea, con cosas encima, y con alguien más todavía en pie. */
    private static void cae(ClientTest.Script t, String n, Vec3[] donde, long[] cuando) {
        t.add("llega otro " + n, 800, () -> MC.getSingleplayerServer().execute(() -> {
            FALSOS.clear();
            FALSOS.add(falso("Ana", 16, -14));
            FALSOS.get(0).setPos(150, 64, 150);         // (lejos: que nada la tumbe a media prueba)
            fin().players().addAll(FALSOS);
            Vec3 q = piso(-15.5, 12.5);
            normal(yo());
            yo().removeAllEffects();
            Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 0, 0);
            yo().getInventory().clearContent();
            yo().getInventory().add(new ItemStack(Items.DIAMOND, 5));
            yo().getInventory().add(new ItemStack(Items.NETHERITE_SWORD));
            donde[0] = q;
        }));
        t.add("cae " + n, 300, () -> MC.getSingleplayerServer().execute(() -> {
            cuando[0] = System.currentTimeMillis();
            Plat.sinInvulnerable(yo());
            yo().setHealth(1);
            Plat.hurt(yo(), Combate.fuente(fin(), g()), 1.0E6F);
            if (!yo().isDeadOrDying()) {
                Plat.sinInvulnerable(yo());
                Plat.hurt(yo(), fin().damageSources().genericKill(), 1.0E9F);
            }
            t.log(n + ": murió=" + yo().isDeadOrDying() + " en " + donde[0]);
        }));
    }

    /** Aprieta «Reaparecer», como lo haría el jugador. */
    private static boolean reaparecer() {
        if (MC.player != null && MC.player.isDeadOrDying() && MC.player.deathTime > 15) {
            MC.player.respawn();
            return false;
        }
        return true;
    }

    private static int cosas(ServerPlayer p) {
        return p.getInventory().countItem(Items.DIAMOND);
    }

    /** Quien cae mira el resto como espectador, sin tocar lo que hagan los mods de cuerpos y lápidas (se corre solo y junto a los más conocidos). */
    private static void espectador(ClientTest.Script t) {
        alEnd(t);
        Vec3[] donde = {null};
        long[] cuando = {0};
        String[] antes = {""};
        t.add("activar", 300, () -> t.cmd("end_update espectador activar"));
        t.add("lo llama el comando", 500, () -> t.cmd("end_update dragon"));
        t.waitFor("lo veo", 40000, () -> cliente() != null);
        t.waitFor("termina la entrada", 40000, () -> g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        cae(t, "uno", donde, cuando);
        // (con los mods que dejan a la gente tirada antes de morir, puede tardar un par de minutos)
        t.waitFor("mira como espectador", 200000, () -> reaparecer() && yo().isSpectator() && yo().level() == fin() && MC.player.isSpectator());
        t.add("mirando", 1500, () -> {
            antes[0] = restos(donde[0]);
            t.log("a los " + (System.currentTimeMillis() - cuando[0]) / 1000.0 + " s ya mira. Donde cayó quedó: " + antes[0] + "; trae " + cosas(yo()) + " diamantes");
            t.check(!antes[0].equals("{}") || cosas(yo()) == 5, "sus cosas no se perdieron");
            t.hud(true);
        });
        t.add("mirando foto", 200, () -> t.shot("e_mira"));
        t.add("su cuerpo", 700, () -> ver(donde[0].add(4, 3, 5), donde[0].add(0, 0.5, 0)));
        t.add("su cuerpo foto", 200, () -> t.shot("e_cuerpo"));
        t.add("ganan", 100, () -> {
            ojos();
            sv(d -> Plat.hurt(d, fin().damageSources().genericKill(), 1.0E9F));
        });
        t.waitFor("murió el dragón", 60000, () -> g() == null);
        t.waitFor("regresa a la vida", 60000, () -> !yo().isSpectator());
        t.add("regresó", 1500, () -> {
            t.log("regresó a " + yo().position() + " " + yo().gameMode.getGameModeForPlayer() + "; donde cayó: " + restos(donde[0]));
            t.check(yo().level() == fin() && yo().isAlive() && yo().gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SURVIVAL, "ganaron: regresa vivo a la arena, en supervivencia");
            t.check(Math.hypot(yo().getX(), yo().getZ()) < 30 && !yo().isInWall(), "cerca del centro y en un lugar libre");
            t.check(antes[0].contains("minecraft:item") || antes[0].equals("{}") || !restos(donde[0]).equals("{}"), "su cuerpo sigue ahí");
        });
        t.add("regresó foto", 200, () -> t.shot("e_regresa"));
        // ahora pierden
        t.add("otra vez", 1500, () -> MC.getSingleplayerServer().execute(() -> {
            fin().players().removeAll(FALSOS);
            Pelea.aparecer(fin());
        }));
        t.waitFor("lo veo 2", 40000, () -> cliente() != null);
        t.waitFor("termina la entrada 2", 40000, () -> g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        cae(t, "dos", donde, cuando);
        t.waitFor("mira otra vez", 200000, () -> reaparecer() && yo().isSpectator() && yo().level() == fin());
        t.add("cae el último", 500, () -> MC.getSingleplayerServer().execute(() -> fin().players().removeAll(FALSOS)));
        t.waitFor("lo regresa a casa", 60000, () -> !yo().isSpectator());
        t.add("en casa", 1500, () -> {
            t.log("quedó en " + yo().position() + " " + yo().level().dimension());
            t.check(yo().level() != fin() && yo().isAlive() && yo().gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SURVIVAL, "perdieron: regresa donde había reaparecido");
        });
        // apagado: como siempre
        t.add("desactivar", 500, () -> {
            t.cmd("end_update espectador desactivar");
            MC.getSingleplayerServer().execute(() -> {
                Vec3 q = piso(4.5, 18.5);
                Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 180, 0);
            });
        });
        t.add("la tercera", 2500, () -> MC.getSingleplayerServer().execute(() -> {
            if (Pelea.campana(fin()) != null) {
                Pelea.campana(fin()).discard();
            }
            Pelea.aparecer(fin());
        }));
        t.waitFor("lo veo 3", 40000, () -> cliente() != null);
        t.waitFor("termina la entrada 3", 40000, () -> g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        cae(t, "tres", donde, cuando);
        t.waitFor("reaparece", 200000, () -> reaparecer() && yo().isAlive() && yo().level() != fin());
        t.add("no mira", 3000, () -> {
        });
        t.add("sigue normal", 100, () -> t.check(!yo().isSpectator() && yo().level() != fin(), "desactivado: reaparece como siempre"));
        t.add("limpia", 100, () -> MC.getSingleplayerServer().execute(() -> fin().players().removeAll(FALSOS)));
    }

    /** El Faro y su Reflejo, generado por el mundo: que haya, que esté completo, y cómo se ve de lejos y de cerca. */
    private static void faro(ClientTest.Script t) {
        t.add("al End", 4000, () -> {
            t.hud(false);
            MC.options.gamma().set(0.5);
            MC.options.renderDistance().set(12);
            t.cmd("gamemode creative @a");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule spawn_mobs false");
            t.cmd("execute in minecraft:the_end run tp @a 1100 150 0");
        });
        com.endupdate.faro.FaroPieza[] f = {null};
        t.add("buscar varios", 500, () -> MC.getSingleplayerServer().execute(() -> {
            java.util.Set<BlockPos> hay = new java.util.LinkedHashSet<>();
            long a = System.currentTimeMillis();
            for (int[] q : new int[][] {{1500, 0}, {0, 1500}, {-1500, 0}, {0, -1500}, {3000, 3000}, {-3000, 3000}}) {
                BlockPos b = com.endupdate.faro.Faros.cercano(fin(), new BlockPos(q[0], 128, q[1]));
                if (b != null) {
                    hay.add(b);
                    t.log("desde " + q[0] + "," + q[1] + " el más cercano está a " + Math.round(Math.hypot(b.getX() - q[0], b.getZ() - q[1])));
                }
            }
            t.log("faros distintos: " + hay.size() + " " + hay + " en " + (System.currentTimeMillis() - a) + " ms");
            t.check(hay.size() >= 2, "hay faros en el End");
            long b = System.currentTimeMillis();
            BlockPos c = com.endupdate.faro.Faros.llevar(yo(), fin());
            t.log("centro " + c + " en " + (System.currentTimeMillis() - b) + " ms");
            f[0] = com.endupdate.faro.Faros.en(fin(), c);
            yo().getAbilities().flying = true;
            yo().onUpdateAbilities();
            Ver.llevar(yo(), fin(), c.getX() + 0.5, 129.2, c.getZ() + 40, 0, 0);
        }));
        t.waitFor("llegué", 60000, () -> f[0] != null && MC.player.level().dimension() == Level.END && MC.player.position().distanceTo(Vec3.atCenterOf(f[0].centro())) < 80);
        // completo: se compara con el plano, bloque por bloque
        t.waitFor("se generó todo", 240000, () -> {
            BlockPos c = f[0].centro();
            for (int x = -96; x <= 96; x += 16) {
                for (int z = -96; z <= 96; z += 16) {
                    if (!MC.level.getChunkSource().hasChunk(c.getX() + x >> 4, c.getZ() + z >> 4)) {
                        return false;
                    }
                }
            }
            return true;
        });
        t.add("revisar", 1500, () -> MC.getSingleplayerServer().execute(() -> {
            var p = com.endupdate.faro.Plano.leer();
            BlockPos c = f[0].centro(), malo = null;
            int bien = 0, mal = 0;
            for (int x = -100; x <= 100; x += 3) {
                for (int z = -100; z <= 100; z += 3) {
                    for (int y = 1; y < 256; y++) {
                        int q = p.que(x, y, z, f[0].giro());
                        if (q > 1) {
                            if (fin().getBlockState(new BlockPos(c.getX() + x, y, c.getZ() + z)).getBlock() == p.bloque(q, f[0].giro()).getBlock()) {
                                bien++;
                            } else {
                                mal++;
                                malo = malo == null ? new BlockPos(c.getX() + x, y, c.getZ() + z) : malo;
                            }
                        }
                    }
                }
            }
            t.log("bloques revisados: " + bien + " bien, " + mal + " mal " + (malo == null ? "" : malo + " " + fin().getBlockState(malo)));
            t.check(bien > 15000 && mal < bien / 200, "el faro está completo");
            int luces = 0;
            for (var e : fin().getAllEntities()) {
                luces += e instanceof com.endupdate.faro.Luz ? 1 : 0;
            }
            t.check(luces == 1, "tiene su luz: " + luces);
        }));
        double[][] tomas = {{40, 62, 175, 0, 6, 0}, {28, 6, 76, 0, 30, 10}, {-70, 2, 78, 0, 22, 0}, {30, -34, 118, 0, -30, 0}, {66, 96, 92, 0, 78, 0}, {0, 3, 60, 0, 16, 20}, {-40, 4, -52, 0, 26, 0}, {20, 9, 88, 0, 4, 40}, {0, -100, 90, 0, -40, 0}};
        for (int i = 0; i < tomas.length; i++) {
            double[] q = tomas[i];
            int n = i;
            t.add("toma " + i, 2600, () -> {
                BlockPos c = f[0].centro();
                int[] a = com.endupdate.faro.Plano.girar((int) q[0], (int) q[2], f[0].giro()), b = com.endupdate.faro.Plano.girar((int) q[3], (int) q[5], f[0].giro());
                ver(new Vec3(c.getX() + a[0] + 0.5, 128 + q[1], c.getZ() + a[1] + 0.5), new Vec3(c.getX() + b[0] + 0.5, 128 + q[4], c.getZ() + b[1] + 0.5));
            });
            t.add("toma foto " + i, 200, () -> t.shot("faro_" + n));
        }
        t.add("fps", 100, () -> t.log("FPS con el faro enfrente: " + MC.getFps()));
        t.add("ojos", 500, Escenario::ojos);
    }

    /** Pelea de verdad (el dragón lo persigue), pero sin morirse. */
    private static void aguanta(ServerPlayer p) {
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(30);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(20);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100000, 6, false, false));
        p.setHealth(1000);
    }

    private static void normal(ServerPlayer p) {
        p.removeEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(20);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setHealth(20);
    }

    /** Qué tan lejos queda cada cristal que cree el servidor del que se dibuja. */
    private static void medirCristales(ClientTest.Script t, String n) {
        Guardian d = cliente();
        StringBuilder b = new StringBuilder();
        double peor = 0;
        Vec3 a = Combate.adelante(d.yBodyRot), l = new Vec3(a.z, 0, -a.x);
        for (int i = 0; i < Guardian.cristales(); i++) {
            Vec3 v = d.cristalCliente(i, 1);
            if (v == null) {
                continue;
            }
            Vec3 q = v.subtract(d.position());
            double lejos = v.distanceTo(d.cristal(i));
            peor = Math.max(peor, lejos);
            b.append(String.format(java.util.Locale.ROOT, " {%.1f,%.1f,%.1f}~%.1f", q.dot(a), q.dot(l), q.y, lejos));
        }
        t.log("cristales " + n + ":" + b + " | peor " + String.format(java.util.Locale.ROOT, "%.2f", peor));
    }

    private static List<com.endupdate.dragon.Efecto> curas() {
        List<com.endupdate.dragon.Efecto> l = new java.util.ArrayList<>();
        for (var e : fin().getAllEntities()) {
            if (e instanceof com.endupdate.dragon.Efecto f && f.tipo() == com.endupdate.dragon.Efecto.CURA && f.isAlive()) {
                l.add(f);
            }
        }
        return l;
    }

    /** Lo del 25 de diciembre en la noche: la señal de la cadena, los cristales que lo curan, los de su cuerpo, las heridas, el letrero y los golpes con más detalle. */
    private static void nuevo(ClientTest.Script t, boolean ultra) {
        alEnd(t);
        if (ultra) {
            t.add("shaders", 5000, () -> {
                com.axeliscore.shaders.client.ShadersCore.calidad(com.axeliscore.shaders.client.ShadersCore.ULTRA);
                com.axeliscore.shaders.client.ShadersCore.prender(true);
            });
        }
        t.add("lo llama el comando", 500, () -> t.cmd("end_update dragon"));
        t.waitFor("lo veo", 40000, () -> cliente() != null);
        t.waitFor("termina la entrada", 40000, () -> g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        t.add("a pelear", 300, () -> MC.getSingleplayerServer().execute(() -> {
            aguanta(yo());
            Vec3 q = piso(18, 14);
            Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 0, 0);
            g().forzar("flota");
        }));
        t.add("volando", 700, () -> medirCristales(t, "volando"));
        t.waitFor("cuelga la cadena", 25000, () -> g().cadena() != null && g().cadena().position().distanceTo(yo().position()) < 18);
        t.add("mira la cadena", 900, () -> {
            t.hud(true);
            ojos();
            mirar(cliente().cadena().position().add(0, 2, 0));
        });
        t.add("señal", 100, () -> {
            medirCristales(t, "flota");
            t.shot("n_cadena");
        });
        t.add("le da la espalda", 500, () -> MC.player.setYRot(MC.player.getYRot() + 130));
        t.add("señal afuera", 100, () -> t.shot("n_cadena_atras"));
        // los que lo curan
        float[] vida = {0};
        t.add("herido", 300, () -> sv(d -> {
            d.probarFase(0.60F);
            d.forzar("cura");
        }));
        t.waitFor("sube los cristales", 20000, () -> g().momento() == Guardian.CURA && g().etapa() == 1);
        t.add("mira al cielo", 2600, () -> {
            ojos();
            vida[0] = g().getHealth();
            mirar(cliente().position().add(0, 6, 0));
        });
        t.add("cielo foto", 100, () -> t.shot("n_cura"));
        t.add("de cerca", 300, () -> {
            t.hud(false);
            var e = curas().get(0);
            ver(e.position().add(7, 1, 7), e.position().add(0, 1.8, 0));
        });
        t.add("de cerca foto", 100, () -> t.shot("n_cura_cerca"));
        t.add("lejos", 300, () -> {
            Vec3 c = MC.player.position();
            ver(c.add(34, 16, 26), c.add(-8, 14, -6));
        });
        t.add("lejos foto", 100, () -> t.shot("n_cura_lejos"));
        t.add("se curó", 2500, () -> {
            t.log("se cura: " + vida[0] + " -> " + g().getHealth() + " con " + curas().size() + " cristales");
            t.check(g().getHealth() > vida[0], "mientras estén enteros lo curan");
        });
        t.add("flecha", 300, () -> MC.getSingleplayerServer().execute(() -> {
            // una flecha de verdad, desde el jugador
            var e = curas().get(0);
            int antes = curas().size();
            var f = (net.minecraft.world.entity.projectile.Projectile) Plat.create(Plat.tipo("minecraft:snowball"), fin());
            Vec3 o = e.position().add(0, 1.8, 6);
            f.setPos(o.x, o.y, o.z);
            f.setOwner(yo());
            f.setDeltaMovement(0, 0, -1.4);
            fin().addFreshEntity(f);
            vida[0] = antes;
        }));
        t.add("uno menos", 900, () -> t.check(curas().size() == vida[0] - 1, "un proyectil rompe un cristal: quedan " + curas().size()));
        t.add("todos", 300, () -> MC.getSingleplayerServer().execute(() -> curas().forEach(e -> Plat.hurt(e, fin().damageSources().playerAttack(yo()), 1))));
        t.waitFor("se cae", 6000, () -> g().momento() == Guardian.AGOTADO);
        for (int i = 1; i <= 3; i++) {
            int n = i;
            t.add("tirado", 900, () -> medirCristales(t, "tirado " + n + " (" + g().momento() + ")"));
        }
        // solo en los cristales le duele
        for (int i : new int[] {0, 4, 5, 2}) {
            t.add("golpe en el cristal " + i, 700, () -> MC.getSingleplayerServer().execute(() -> {
                Guardian d = g();
                Vec3 c = d.cristal(i), fuera = new Vec3(c.x - d.getX(), 0, c.z - d.getZ()).normalize();
                Ver.llevar(yo(), fin(), c.x + fuera.x * 2.2, Math.max(d.getY(), c.y - 1.6), c.z + fuera.z * 2.2, 0, 0);
                Vec3 v = c.subtract(yo().getEyePosition());
                yo().setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
                yo().setXRot((float) Math.toDegrees(-Math.atan2(v.y, v.horizontalDistance())));
                yo().yHeadRot = yo().getYRot();
                Plat.sinInvulnerable(d);
                float a = d.getHealth();
                Plat.hurt(d.getParts()[2], fin().damageSources().playerAttack(yo()), 10);
                float en = a - d.getHealth();
                yo().setYRot(yo().getYRot() + 180);         // le da la espalda
                yo().setXRot(-10);
                Plat.sinInvulnerable(d);
                a = d.getHealth();
                Plat.hurt(d.getParts()[2], fin().damageSources().playerAttack(yo()), 10);
                float fuera_ = a - d.getHealth();
                Vec3 e = yo().getEyePosition().subtract(d.position());
                t.log("ojo " + e + " mira " + yo().getLookAngle() + " momento " + d.momento() + " toca " + d.probarCristal(fin().damageSources().playerAttack(yo())) + " cristal " + c.subtract(d.position()));
                t.log("cristal " + i + ": " + en + "; en las placas: " + fuera_);
                t.check(en > fuera_ * 4 && en > 3, "le duele en el cristal " + i);
            }));
        }
        t.add("tirado mira", 400, () -> {
            t.hud(false);
            verDragon(9, 12, 6, 1.5);
        });
        t.add("tirado foto", 100, () -> t.shot("n_tirado"));
        t.add("letrero", 300, () -> {
            t.hud(true);
            ojos();
            mirar(cliente().position().add(0, 2, 0));
        });
        t.add("letrero foto", 100, () -> t.shot("n_letrero"));
        // las heridas de cada fase
        for (int f = 0; f < 4; f++) {
            int n = f;
            t.add("fase " + (f + 1), 700, () -> sv(d -> {
                Vec3 q = piso(-20, 6);
                Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 0, 0);
                if (n > 0) {
                    d.probarFase(0.99F - n * 0.25F);
                }
                d.forzar("agotado");
            }));
            t.add("de pie", 1600, () -> sv(d -> d.forzar("levanta")));
            t.waitFor("de pie " + f, 9000, () -> g().momento() == Guardian.SUELO);
            t.add("herida lado", 500, () -> {
                t.hud(false);
                medirCristales(t, "de pie");
                verDragon(13, -13, 7, 5);
            });
            t.add("herida foto", 100, () -> t.shot("n_herida_" + (n + 1) + "_a"));
            t.add("herida otro lado", 200, () -> verDragon(12, 14, 8, 5));
            t.add("herida foto 2", 100, () -> t.shot("n_herida_" + (n + 1) + "_b"));
            t.add("cabeza", 200, () -> {
                Vec3 q = cliente().bocaCliente(1);
                Vec3 a = Combate.adelante(cliente().yBodyRot), l = new Vec3(-a.z, 0, a.x);
                ver(q.add(l.scale(4.2)).add(a.scale(2.2)).add(0, 1.5, 0), q.subtract(a.scale(1.6)).add(0, 0.6, 0));
            });
            t.add("cabeza foto", 100, () -> t.shot("n_herida_" + (n + 1) + "_cara"));
        }
        // los golpes
        String[] golpes = {"zarpazo", "mordida", "coletazo", "latigazo", "espinas"};
        int[] cuando = {620, 860, 1000, 1330, 1050};
        for (int i = 0; i < golpes.length; i++) {
            int k = i;
            t.add("prepara " + golpes[i], 2500, () -> sv(d -> {
                Vec3 a = Combate.adelante(d.yBodyRot), q = d.position().add(a.scale(9));
                Ver.llevar(yo(), fin(), q.x, d.getY() + 0.1, q.z, 0, 0);
                d.forzar("suelo");
            }));
            t.add("lanza " + golpes[i], 0, () -> {
                verDragon(20, k == 2 ? 15 : 12, 9, 2);
                sv(d -> d.empezar(d.buscarAtaque(golpes[k]), yo()));
            });
            t.add("golpe " + golpes[i], cuando[i], () -> {
            });
            for (int f = 0; f < 3; f++) {
                int n = f;
                t.add("golpe foto " + f, 110, () -> t.shot("n_golpe_" + golpes[k] + "_" + n));
            }
        }
        t.add("fin", 200, Escenario::ojos);
    }

    /** Para revisar con lupa: la daga y el fragmento en la mano, el ala rota al volar, y su muerte con los premios. */
    private static void detalles(ClientTest.Script t) {
        alEnd(t);
        for (String q : new String[] {"daga", "fragmento", "colmillo"}) {
            t.add("dar " + q, 900, () -> {
                t.cmd("clear @a");
                t.cmd("give @a end_update:" + q);
                ojos();
                MC.player.setYRot(0);
                MC.player.setXRot(6);
            });
            t.add("con mano", 300, () -> t.hud(true));
            t.add("en primera", 300, () -> t.shot("d_" + q + "_mano"));
            t.add("de lado", 700, () -> {
                t.hud(false);
                Vec3 p = MC.player.position();
                ver(p.add(1.7, 1.5, 1.9), p.add(0, 1.0, 0));
            });
            t.add("en tercera", 200, () -> t.shot("d_" + q + "_tercera"));
        }
        t.add("lo llama el comando", 500, () -> t.cmd("end_update dragon"));
        t.waitFor("lo veo", 40000, () -> cliente() != null);
        t.waitFor("termina la entrada", 40000, () -> g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        for (String v : new String[] {"normal"}) {
            t.add("herido " + v, 900, () -> sv(d -> {
                d.probarFase(0.24F);
                d.forzar("vuela");
            }));
            for (int i = 0; i < 2; i++) {
                int n = i;
                t.add("volando " + v + i, 500, () -> verDragon(13, n == 0 ? 15 : -15, 9, 3));
                t.add("volando foto", 120, () -> t.shot("d_vuela_" + v + "_" + n));
            }
        }
        t.add("al suelo", 2500, () -> sv(d -> {
            Vec3 q = piso(16, 10);
            Ver.llevar(yo(), fin(), q.x, q.y + 0.1, q.z, 0, 0);
            d.forzar("agotado");
        }));
        t.add("muere", 1200, () -> sv(d -> Plat.hurt(d, fin().damageSources().genericKill(), 1.0E9F)));
        for (int i = 0; i < 9; i++) {
            int n = i;
            t.add("muere mira", 760, () -> {
                if (cliente() != null) {
                    verDragon(24, 20, 11, 4);
                }
            });
            t.add("muere foto", 100, () -> t.shot("d_muere_" + n));
        }
        t.waitFor("se fue", 20000, () -> g() == null || g().isRemoved());
        t.add("premios", 600, () -> {
            ojos();
            t.hud(true);
        });
        t.add("premios foto", 500, () -> t.shot("d_premios"));
        t.add("premios 2", 3000, () -> t.shot("d_premios_2"));
        t.add("premios 3", 1500, () -> t.shot("d_premios_3"));
        t.add("premios 4", 300, () -> t.shot("d_premios_4"));
        t.add("fin", 200, Escenario::ojos);
    }

    private static int altoPortal() {
        for (int y = 55; y < 80; y++) {
            if (fin().getBlockState(new BlockPos(1, y, 0)).is(Blocks.END_PORTAL)) {
                return y;
            }
        }
        return 62;
    }

    static boolean portal() {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 55; y < 80; y++) {
                    if (fin().getBlockState(new BlockPos(x, y, z)).is(Blocks.END_PORTAL)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
