package com.endupdate.client;

import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Combate;
import com.axeliscore.test.ClientTest;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Guardian;
import com.endupdate.dragon.Pelea;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/** La pelea entera en el juego de verdad (para el CI), con una foto de cada momento. El jugador se cuelga y se balancea con sus teclas. */
public final class Escenario {
    private Escenario() {
    }

    private static final Minecraft MC = Minecraft.getInstance();
    /** Una cámara suelta: solo existe en el cliente, nunca entra al mundo. */
    private static ArmorStand camara;

    static void registrar() {
        ClientTest.scenario(EndUpdate.MODID, Escenario::pelea);
        ClientTest.scenario("end_update_ultra", Escenario::ultra);
    }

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

    /** La cámara, contada desde un punto y mirando a otro. */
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

    private static void verDragon(double frente, double lado, double alto, double miraAlto) {
        Guardian d = cliente();
        if (d == null) {
            throw new AssertionError("no veo al dragón");
        }
        Vec3 a = Combate.adelante(d.getYRot()), l = new Vec3(-a.z, 0, a.x);
        ver(d.position().add(a.scale(frente)).add(l.scale(lado)).add(0, alto, 0), d.position().add(0, miraAlto, 0));
    }

    private static Guardian cliente() {
        for (var e : MC.level.entitiesForRendering()) {
            if (e instanceof Guardian d) {
                return d;
            }
        }
        return null;
    }

    private static void ojos() {
        MC.setCameraEntity(MC.player);
    }

    /** Sigue al dragón un rato y toma la foto. */
    private static void foto(ClientTest.Script t, String n, long antes, double frente, double lado, double alto, double mira) {
        t.waitFor("cámara " + n, antes + 4000, siguiendo(antes, frente, lado, alto, mira));
        t.add(n, 200, () -> t.shot(n));
    }

    private static java.util.function.BooleanSupplier siguiendo(long ms, double frente, double lado, double alto, double mira) {
        long[] fin = {0};
        return () -> {
            if (fin[0] == 0) {
                fin[0] = System.currentTimeMillis() + ms;
            }
            verDragon(frente, lado, alto, mira);
            return System.currentTimeMillis() > fin[0];
        };
    }

    private static void ataque(ClientTest.Script t, String id, long ms, double frente, double lado, double alto, double mira) {
        t.add("ataque " + id, 0, () -> sv(d -> {
            Ataque a = d.buscarAtaque(id);
            d.empezar(a, yo());
        }));
        foto(t, "suelo_" + id, ms, frente, lado, alto, mira);
        t.add("espera", 1800, () -> {
        });
    }

    /** Lo que haría un jugador: mira hacia la torre en pie más cercana y camina hacia ella. */
    private static boolean balancear() {
        Guardian d = g();
        if (d == null || d.momento() != Guardian.ARRASTRA || !(MC.player.getVehicle() instanceof Cadena c)) {
            MC.options.keyUp.setDown(false);
            return d != null && d.momento() == Guardian.TIRON;
        }
        Ver.Torre m = null;
        double mejor = 1e9;
        for (var s : Ver.torres(fin())) {
            double k = Math.hypot(s.x() - c.getX(), s.z() - c.getZ());
            if (k < mejor) {
                mejor = k;
                m = s;
            }
        }
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-(m.x() - c.getX()), m.z() - c.getZ())));
        MC.player.setXRot(5);
        MC.options.keyUp.setDown(true);
        return false;
    }

    private static void pelea(ClientTest.Script t) {
        //#if MC >= 1.21 && MC < 26.1
        //$$ t.add("recargar", 6000, () -> t.cmd("reload"));
        //#endif
        t.add("al End", 6000, () -> {
            t.hud(false);
            MC.options.gamma().set(0.8);
            t.cmd("difficulty normal");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule spawn_mobs false");
            t.cmd("execute in minecraft:the_end run forceload add -80 -80 80 80");
            t.cmd("execute in minecraft:the_end run tp @a 0 90 20");
        });
        t.waitFor("aparece el dragón nuevo él solo", 90000, () -> g() != null);
        t.waitFor("lo veo", 60000, () -> cliente() != null);
        t.add("jugador", 50, () -> {
            t.check(fin().getDragons().isEmpty(), "el de Minecraft no está");
            t.cmd("execute in minecraft:the_end run spreadplayers 0 24 1 6 under 75 false @a");
            t.cmd("gamemode survival @a");
            t.cmd("effect give @a minecraft:resistance infinite 4 true");
            t.cmd("effect give @a minecraft:saturation infinite 1 true");
        });
        entrada(t, false);
        t.add("vuela", 0, () -> sv(d -> d.forzar("vuela")));
        foto(t, "1_vuela", 1500, 20, 16, 4, 3);
        foto(t, "1_vuela_abajo", 300, 16, -4, -9, 3);
        t.add("ojos", 800, () -> {
            ojos();
            Vec3 d = cliente().position().subtract(MC.player.getEyePosition());
            MC.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            MC.player.setXRot((float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance())));
        });
        t.add("con barra", 300, () -> t.hud(true));
        t.add("con barra foto", 300, () -> t.shot("1_barra"));
        t.add("sin barra", 100, () -> t.hud(false));

        t.add("baja", 0, () -> sv(d -> d.forzar("baja")));
        t.waitFor("llegó a flotar", 20000, () -> g().momento() == Guardian.FLOTA);
        t.waitFor("la cadena llega al lado del jugador", 12000, () -> g().cadena() != null && g().cadena().distanceTo(yo()) < 8);
        foto(t, "2_flota", 900, 20, 12, 3, 5);
        t.add("cadena", 300, () -> {
            Cadena c = g().cadena();
            t.log("cadena a " + String.format("%.1f", c.distanceTo(yo())) + " bloques del jugador, altura sobre él " + String.format("%.1f", c.getY() - yo().getY()));
            Vec3 p = c.position();
            ver(p.add(6, 2.5, 6), p.add(0, 2, 0));
        });
        t.add("cadena foto", 200, () -> t.shot("2_cadena"));
        t.add("agarrar", 200, () -> {
            ojos();
        });
        // corre hacia ella y salta, con sus teclas, como un jugador
        t.waitFor("corre a la cadena, salta y se cuelga", 15000, () -> {
            var c = cliente() == null ? null : cliente().cadena();
            boolean ya = MC.player.getVehicle() instanceof Cadena;
            if (c != null && !ya) {
                MC.player.setYRot((float) Math.toDegrees(Math.atan2(-(c.getX() - MC.player.getX()), c.getZ() - MC.player.getZ())));
            }
            MC.options.keyUp.setDown(!ya);
            MC.options.keySprint.setDown(!ya);
            MC.options.keyJump.setDown(!ya && c != null && Math.hypot(c.getX() - MC.player.getX(), c.getZ() - MC.player.getZ()) < 5);
            return ya;
        });
        t.add("sueltas las teclas", 50, () -> {
            MC.options.keyUp.setDown(false);
            MC.options.keyJump.setDown(false);
            MC.options.keySprint.setDown(false);
        });
        t.add("colgado", 1300, () -> {
        });
        t.add("colgado foto", 100, () -> t.hud(true));
        t.add("colgado foto", 100, () -> t.shot("3_colgado_ojos"));
        t.add("sin barra", 50, () -> t.hud(false));
        foto(t, "3_colgado", 700, 16, 14, -2, -3);
        long[] hasta = {0};
        t.waitFor("de cerca", 3000, () -> {
            if (hasta[0] == 0) {
                hasta[0] = System.currentTimeMillis() + 400;
            }
            // un poco por delante: la cámara se pone y la foto sale unos ticks después
            Vec3 v = MC.player.position().subtract(MC.player.xo, MC.player.yo, MC.player.zo).scale(2), p = MC.player.position().add(v);
            ver(p.add(4.5, 2.4, 4.5), p.add(0, 2, 0));
            return System.currentTimeMillis() > hasta[0];
        });
        t.add("de cerca foto", 100, () -> t.shot("3_colgado_cerca"));
        t.add("a balancearse", 0, Escenario::ojos);
        t.waitFor("enredó la cadena balanceándose", 25000, Escenario::balancear);
        t.add("soltar tecla", 0, () -> MC.options.keyUp.setDown(false));
        t.add("tirón", 450, () -> {
            Guardian d = cliente();
            Vec3 p = d.cadena() == null ? d.position() : d.cadena().position();
            ver(new Vec3(p.x * 0.25, p.y + 7, p.z * 0.25), p);
        });
        t.add("tirón foto", 100, () -> t.shot("4_tiron"));
        t.waitFor("cae", 8000, () -> g().momento() >= Guardian.CAE);
        foto(t, "5_cae", 250, 18, 14, 3, 1);
        t.waitFor("derribado", 8000, () -> g().momento() == Guardian.DERRIBADO);
        foto(t, "6_estrella", 150, 17, 15, 7, 2);
        t.add("torre cayendo", 500, () -> {
            var d = cliente().position();
            ver(new Vec3(-d.x * 0.5, d.y + 20, -d.z * 0.5), new Vec3(d.x * 1.7, d.y + 14, d.z * 1.7));
        });
        t.add("torre cayendo foto", 100, () -> t.shot("6_torre_cae"));
        t.add("espada", 0, () -> sv(d -> {
            yo().setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
        }));
        foto(t, "6_derribado", 1800, 15, 13, 5, 2);
        t.add("torre", 600, () -> {
            var d = cliente().position();
            ver(new Vec3(-d.x * 0.6, d.y + 24, -d.z * 0.6), new Vec3(d.x * 1.6, d.y + 3, d.z * 1.6));
        });
        t.add("torre foto", 100, () -> t.shot("6_torre"));
        t.add("resumen", 100, () -> t.log(g().resumen()));
        t.add("pegarle", 300, () -> sv(d -> {
            float v = d.getHealth();
            // con una espada, a la parte del pecho, como lo haría el juego
            yo().attack(d.getParts()[2]);
            t.log("golpe de " + (v - d.getHealth()) + " estando derribado");
            t.check(v - d.getHealth() > 5, "derribado le duele la espada");
        }));
        t.add("levanta", 0, () -> sv(d -> d.forzar("levanta")));
        foto(t, "7_levanta", 900, 17, 13, 5, 4);
        t.waitFor("en el suelo", 8000, () -> g().momento() == Guardian.SUELO);
        t.add("frente a él", 600, () -> sv(d -> frenteA(d, 11)));
        foto(t, "8_suelo", 900, 16, 15, 6, 4);
        t.add("ojos suelo", 700, () -> {
            ojos();
            mirar();
        });
        t.add("ojos suelo foto", 100, () -> t.shot("8_ojos"));
        for (String a : new String[] {"mordida", "coletazo", "aletazo", "aliento"}) {
            t.add("sitio", 300, () -> sv(d -> frenteA(d, 10)));
            ataque(t, a, a.equals("mordida") ? 430 : a.equals("aliento") ? 1700 : 650, 17, 14, 8, 3);
        }
        t.add("fase 2", 0, () -> {
            t.hud(true);
            sv(d -> {
                d.forzar("suelo");
                d.setHealth(d.getMaxHealth() * 0.5F);
            });
        });
        t.waitFor("cambió a la fase 2", 15000, () -> g().fase() == 1);
        foto(t, "9_fase2", 900, 19, 10, 5, 5);
        t.waitFor("terminó de rugir", 8000, () -> !g().entrando());
        t.add("sin barra", 100, () -> t.hud(false));
        ataque(t, "latigazo", 700, 18, 14, 8, 3);
        t.add("fase 3", 0, () -> sv(d -> {
            d.forzar("suelo");
            d.setHealth(d.getMaxHealth() * 0.2F);
        }));
        t.waitFor("cambió a la fase 3", 15000, () -> g().fase() == 2);
        t.waitFor("terminó de rugir", 8000, () -> !g().entrando());
        ataque(t, "rugido", 1300, 18, 14, 9, 3);
        t.add("despega", 0, () -> sv(d -> d.forzar("despega")));
        foto(t, "a_despega", 800, 18, 14, 3, 4);
        t.waitFor("vuelve a volar", 8000, () -> g().momento() == Guardian.VUELA);
        t.add("morir", 0, () -> sv(d -> {
            d.forzar("suelo");
            d.setPos(18, fin().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 18, 12), 12);
            d.hurt(fin().damageSources().genericKill(), 100000);
        }));
        foto(t, "b_muere", 2600, 17, 14, 6, 2);
        foto(t, "b_muere2", 1700, 17, -14, 6, 2);
        t.waitFor("murió y se abrió el portal", 20000, () -> g() == null && portal());
        t.photo("c_portal", 2500, () -> ver(new Vec3(9, 74, 11), new Vec3(0, 64, 0)));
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

    /** Su entrada, con la cámara del juego. */
    private static void entrada(ClientTest.Script t, boolean forzar) {
        if (forzar) {
            t.waitFor("no está entrando ya", 20000, () -> g().momento() != Guardian.ENTRA && !com.axeliscore.cine.client.CamaraCine.activa());
            t.add("entra", 0, () -> {
                ojos();
                sv(d -> d.forzar("entra"));
            });
        }
        t.waitFor("la cámara lo sigue", 6000, () -> com.axeliscore.cine.client.CamaraCine.activa());
        t.add("sube", 1100, () -> {
        });
        t.add("sube foto", 1200, () -> t.shot("0_entra_a"));
        t.add("sube foto", 1500, () -> t.shot("0_entra_b"));
        t.add("cruza foto", 900, () -> t.shot("0_entra_c"));
        t.waitFor("ruge", 5000, () -> g().resumen().contains("entra") && g().getDeltaMovement() != null && Math.hypot(g().getX(), g().getZ()) < 5);
        t.add("ruge foto", 700, () -> t.hud(true));
        t.add("ruge foto", 100, () -> t.shot("0_entra_d"));
        t.waitFor("termina la entrada", 9000, () -> g().momento() == Guardian.VUELA && !com.axeliscore.cine.client.CamaraCine.activa());
        t.add("sin barra", 100, () -> t.hud(false));
    }

    private static int altoPortal() {
        for (int y = 55; y < 80; y++) {
            if (fin().getBlockState(new net.minecraft.core.BlockPos(1, y, 0)).is(Blocks.END_PORTAL)) {
                return y;
            }
        }
        return 62;
    }

    /** El dragón con los shaders en ultra: que se vea, que brille lo que debe y que la cadena salga bien. */
    private static void ultra(ClientTest.Script t) {
        //#if MC >= 1.21 && MC < 26.1
        //$$ t.add("recargar", 6000, () -> t.cmd("reload"));
        //#endif
        t.add("al End", 6000, () -> {
            t.hud(false);
            t.cmd("difficulty normal");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule spawn_mobs false");
            t.cmd("execute in minecraft:the_end run forceload add -80 -80 80 80");
            t.cmd("execute in minecraft:the_end run tp @a 0 90 20");
        });
        t.waitFor("aparece", 90000, () -> g() != null);
        t.waitFor("lo veo", 60000, () -> cliente() != null);
        t.add("jugador", 1500, () -> {
            t.cmd("gamemode survival @a");
            t.cmd("effect give @a minecraft:resistance infinite 4 true");
            t.cmd("execute in minecraft:the_end run spreadplayers 0 24 1 6 under 75 false @a");
        });
        t.add("shaders", 5000, () -> {
            com.axeliscore.shaders.client.ShadersCore.calidad(com.axeliscore.shaders.client.ShadersCore.ULTRA);
            com.axeliscore.shaders.client.ShadersCore.prender(true);
        });
        entrada(t, true);
        t.add("vuela", 0, () -> sv(d -> d.forzar("vuela")));
        foto(t, "vuela", 1500, 20, 16, 4, 3);
        t.add("baja", 0, () -> sv(d -> d.forzar("flota")));
        t.waitFor("la cadena llega al lado del jugador", 15000, () -> g().cadena() != null && g().cadena().distanceTo(yo()) < 8);
        foto(t, "flota", 700, 20, 12, 3, 5);
        t.add("derribado", 0, () -> sv(d -> {
            d.setPos(20, fin().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 20, 8), 8);
            d.forzar("derribado");
        }));
        foto(t, "derribado", 1500, 17, 15, 7, 2);
        t.add("suelo", 0, () -> sv(d -> d.forzar("suelo")));
        t.add("frente a él", 600, () -> sv(d -> frenteA(d, 11)));
        foto(t, "suelo", 900, 16, 15, 6, 4);
        ataque(t, "aliento", 1700, 17, 14, 8, 3);
        t.add("fin", 200, () -> {
            t.check(com.axeliscore.shaders.client.ShadersCore.aviso() == null, "los shaders siguen bien");
            ojos();
        });
    }

    private static void mirar() {
        Vec3 d = cliente().position().add(0, 4, 0).subtract(MC.player.getEyePosition());
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        MC.player.setXRot((float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance())));
    }

    private static void frenteA(Guardian d, double lejos) {
        Vec3 p = d.position().add(Combate.adelante(d.getYRot()).scale(lejos));
        p = Combate.alSuelo(fin(), p.add(0, 6, 0));
        Ver.llevar(yo(), fin(), p.x, p.y + 0.1, p.z, d.getYRot() + 180, 0);
    }

    private static boolean portal() {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 55; y < 80; y++) {
                    if (fin().getBlockState(new net.minecraft.core.BlockPos(x, y, z)).is(Blocks.END_PORTAL)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
