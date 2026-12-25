package com.celular.client;

import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Protagonista;
import com.celular.CelularReg;
import com.celular.PhoneUse;
import com.celular.net.MascotaNet;
import com.celular.net.MobdexNet;
import com.celular.plat.Net;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Supplier;

import static com.celular.client.Nuevas.*;
import static com.celular.client.NuevasLetras.AQUI;
import static com.celular.client.NuevasLetras.aqui;
import static com.celular.client.NuevasLetras.bloque;
import static com.celular.client.NuevasLetras.p;
import static com.celular.client.NuevasLetras.rel;

/** Las tomas del celular: N-06 (lo saca), N-07 (se desbloquea), N-08 (Petcraft), N-09 (Mobdex), N-10 (Boom! en la cabaña), N-11 (linterna). */
final class NuevasCelular {
    private NuevasCelular() {
    }

    static void todas() {
        n06();
        n07();
        n08();
        n09();
        n10();
        n11();
    }

    // ---------------------------------------------------------------- N-06 · P1 saca el celular y lo levanta hacia la cámara

    static void n06() {
        double[] claro = Escenas.Donde.CLARO;
        ab("N-06", "AB", k -> {
            limpio(6000);
            ir(claro, 0);
            t.add("podar", 1500, () -> mc().getSingleplayerServer().execute(() -> poda(10)));
            aqui(claro);
            t.add("sin celular en la mano", 600, () -> {
                t.cmd("item replace entity @a hotbar.1 with minecraft:air");
                mc().player.getInventory().selected = 1;
            });
        }, (k, n) -> {
            Grabadora.Camara cam = k == 0
                    ? rel(p(2.7, 0, 1.45), p(2.3, 0, 1.45), p(0, 0, 1.35), p(0, 0, 1.4), 6F)
                    : rel(p(2.5, -1.5, 1.1), p(2.1, -1.3, 1.15), p(0, 0, 1.35), p(0, 0, 1.45), 6F);
            return libre(n, 6, cam, true)
                    .en(0.3F, () -> Protagonista.get().mirarCamara())
                    .en((float) S, () -> {
                        mc().player.getInventory().selected = 0;
                        sonido(SoundEvents.ARMOR_EQUIP_GENERIC, al(AQUI, 0, 0, 1), 0.5F, 1.4F);
                    })
                    .en((float) S + 0.6F, () -> AutoTest.myScreen(PhoneUse.CAMERA));
        });
    }

    // ---------------------------------------------------------------- N-07 · pantalla de cerca: se desbloquea y se ven las apps

    static void n07() {
        double[] cerezos = {576, -224, 270};
        ab("N-07", "AB", k -> {
            limpio(6000);
            ir(cerezos, 2);
            t.add("bloqueo", 500, () -> {
                Prefs.lockScreen = true;
                if (k == 1) {
                    ClientHooks.openPhone(0);
                }
            });
        }, (k, n) -> pantalla(n, 6).en(0F, () -> {
            if (k == 0) {
                Raton.espera(0.8);
                Raton.haz(() -> ClientHooks.openPhone(0));
                Raton.espera(1.0);
                Raton.toca(Raton.cel(0.55, 190), 0.6);
                Raton.espera(1.2);
                Raton.ve(Raton.cel(0.7, 100), 0.7);
                Raton.espera(0.6);
                Raton.ve(Raton.cel(0.3, 160), 0.7);
            } else {
                Raton.espera(1.0);
                Raton.toca(Raton.cel(0.5, 190), 0.5);
                Raton.espera(1.0);
                Raton.rueda(-1);
                Raton.espera(1.0);
                Raton.rueda(1);
                Raton.espera(0.5);
                Raton.ve(Raton.cel(1.35, 200), 0.6);
            }
        }));
    }

    // ---------------------------------------------------------------- N-08 · Petcraft: el huevo se rompe y nace la mascota

    static Object llamar(String clase, String metodo, Object... args) {
        try {
            for (Method m : Class.forName(clase).getDeclaredMethods()) {
                if (m.getName().equals(metodo) && m.getParameterCount() == args.length) {
                    m.setAccessible(true);
                    return m.invoke(null, args);
                }
            }
        } catch (ReflectiveOperationException e) {
            t.log("REFLEXION " + metodo + " " + e);
        }
        return null;
    }

    /** Al huevo le faltan {@code faltan} segundos para nacer. */
    static void huevo(ServerPlayer sp, int faltan) {
        Object team = llamar("com.celular.mascota.Mascotas", "teamOf", sp);
        if (team instanceof JsonObject tm && tm.has("pet")) {
            JsonObject pet = tm.getAsJsonObject("pet");
            pet.addProperty("stage", 0);
            pet.addProperty("age", com.celular.mascota.Mascotas.HATCH_SECONDS - faltan);
            llamar("com.celular.mascota.Mascotas", "live", (MinecraftServer) sp.getServer(), tm, 0);
        }
    }

    /** Pasan unos segundos: el huevo nace (con su aviso de siempre). */
    static void nace(ServerPlayer sp) {
        Object team = llamar("com.celular.mascota.Mascotas", "teamOf", sp);
        if (team instanceof JsonObject tm) {
            llamar("com.celular.mascota.Mascotas", "live", (MinecraftServer) sp.getServer(), tm, 5);
        }
    }

    static void n08() {
        double[] cerezos = {576, -224, 270};
        ab("N-08", "AB", k -> {
            limpio(6000);
            ir(cerezos, 2);
            t.add("huevo", 2500, () -> {
                Mascota.send(MascotaNet.Pide.LEAVE, "", 0);
                Mascota.send(MascotaNet.Pide.CREATE, "{\"name\":\"Nube\",\"color\":" + (k == 0 ? 2 : 5) + "}", k == 0 ? 2 : 5);
            });
            t.add("casi", 1500, () -> AutoTest.onServer(sp -> huevo(sp, 4)));
            t.add("abrir", 2000, () -> ClientHooks.open(new PhoneScreen(0, "pet")));
        }, (k, n) -> pantalla(n, 8)
                .en(0F, () -> Raton.ve(Raton.cel(0.75, 150), 0.6))
                .en((float) S + 1.6F, () -> AutoTest.onServer(NuevasCelular::nace)));
    }

    // ---------------------------------------------------------------- N-09 · foto a un zorro y queda en la Mobdex

    /** Borra al zorro de mi Mobdex (para que salga «¡NUEVA!» en cada toma). */
    static void olvidaZorro(ServerPlayer sp) {
        try {
            Field f = com.celular.mobdex.Mobdex.class.getDeclaredField("data");
            f.setAccessible(true);
            JsonObject d = (JsonObject) f.get(null);
            if (d.has(sp.getUUID().toString())) {
                d.getAsJsonObject(sp.getUUID().toString()).getAsJsonObject("caught").remove("minecraft:fox");
            }
            com.celular.mobdex.Mobdex.send(sp);
        } catch (ReflectiveOperationException e) {
            t.log("REFLEXION zorro " + e);
        }
    }

    static Fox zorro() {
        return mc().level == null ? null : mc().level.getEntitiesOfClass(Fox.class, mc().player.getBoundingBox().inflate(20)).stream().findFirst().orElse(null);
    }

    static void n09() {
        double[] bosque = {501, -242, 90};
        ab("N-09", "AB", k -> {
            limpio(6000);
            ir(bosque, k == 1 ? 14 : 0);
            t.add("podar", 1500, () -> mc().getSingleplayerServer().execute(() -> poda(10)));
            aqui(bosque);
            t.add("zorro", 2000, () -> {
                AutoTest.onServer(NuevasCelular::olvidaZorro);
                Vec3 f = al(AQUI, 4.2, 0.3, 0);
                t.cmd("summon minecraft:fox " + f.x + " " + (y + 0.0) + " " + f.z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[" + (AQUI[2] + 160) + "f,0f]}");
                MobdexDex.ask();
            });
            if (k == 1) {
                t.add("camara", 1500, () -> ClientHooks.open(new CameraScreen(0)));
            }
        }, (k, n) -> {
            if (k == 1) {
                // B: la pantalla de la cámara: «¡NUEVA! Zorro», foto, y se abre la Mobdex con el zorro
                return pantalla(n, 8)
                        .en(0F, () -> Raton.ve(Raton.cel(0.8, 220), 0.5))
                        .en((float) S + 1.5F, () -> ((CameraScreen) mc().screen).pruebaFoto())
                        .en((float) S + 3.0F, () -> ClientHooks.open(new PhoneScreen(0, "mobdex")));
            }
            // A: tercera persona por encima del hombro: levanta el celular, foto y aviso de la Mobdex
            return libre(n, 8, rel(p(-2.5, -1.7, 1.75), p(-2.2, -1.55, 1.7), p(4.2, 0.3, 0.4), p(4.2, 0.3, 0.5), 8F), true)
                    .en(0.3F, () -> Protagonista.get().mirar(al(AQUI, 4.2, 0.3, 0.4)))
                    .en((float) S, () -> AutoTest.myScreen(PhoneUse.CAMERA))
                    .en((float) S + 1.6F, () -> {
                        sonido(CelularReg.SHUTTER.get(), al(AQUI, 0.4, 0, 1.4), 1F, 0.8F);
                        Fox fx = zorro();
                        if (fx != null) {
                            Net.toServer(new MobdexNet.Pide(MobdexNet.Pide.CAPTURE, "minecraft:fox", fx.getId()));
                        }
                    })
                    .en((float) S + 3.2F, () -> AutoTest.myScreen(PhoneUse.HOME));
        });
    }

    // ---------------------------------------------------------------- N-10 · Boom! en la cabaña: P1 gana y Rafa se queda viendo a la cámara

    /** La cabaña: un cuarto de 9 x 9 con piso, troncos, ventanas, techo y faroles; en medio un barril de mesa y cuatro sillas. */
    static final double[] CABANA = {560, -150, 0};
    static int cx, cz, piso;

    static void cabana() {
        mc().getSingleplayerServer().execute(() -> {
            cx = (int) CABANA[0];
            cz = (int) CABANA[1];
            piso = TomasCelular.suelo(cx, cz);
            String f = "fill ";
            t.cmd(f + (cx - 6) + " " + (piso - 1) + " " + (cz - 6) + " " + (cx + 6) + " " + (piso + 8) + " " + (cz + 6) + " minecraft:air");
            t.cmd(f + (cx - 6) + " " + (piso - 3) + " " + (cz - 6) + " " + (cx + 6) + " " + (piso - 2) + " " + (cz + 6) + " minecraft:dirt");
            t.cmd(f + (cx - 5) + " " + (piso - 1) + " " + (cz - 5) + " " + (cx + 5) + " " + (piso - 1) + " " + (cz + 5) + " minecraft:spruce_planks");
            // paredes
            t.cmd(f + (cx - 5) + " " + piso + " " + (cz - 5) + " " + (cx + 5) + " " + (piso + 4) + " " + (cz + 5) + " minecraft:stripped_spruce_log");
            t.cmd(f + (cx - 4) + " " + piso + " " + (cz - 4) + " " + (cx + 4) + " " + (piso + 4) + " " + (cz + 4) + " minecraft:air");
            t.cmd(f + (cx - 5) + " " + (piso + 5) + " " + (cz - 5) + " " + (cx + 5) + " " + (piso + 5) + " " + (cz + 5) + " minecraft:dark_oak_planks");
            for (int d = -2; d <= 2; d += 4) {
                t.cmd("setblock " + (cx + d) + " " + (piso + 2) + " " + (cz - 5) + " minecraft:glass_pane");
                t.cmd("setblock " + (cx + d) + " " + (piso + 2) + " " + (cz + 5) + " minecraft:glass_pane");
                t.cmd("setblock " + (cx - 5) + " " + (piso + 2) + " " + (cz + d) + " minecraft:glass_pane");
                t.cmd("setblock " + (cx + 5) + " " + (piso + 2) + " " + (cz + d) + " minecraft:glass_pane");
            }
            // alfombra, mesa (barril con farol) y sillas (escaleras con el respaldo hacia afuera)
            t.cmd(f + (cx - 2) + " " + piso + " " + (cz - 2) + " " + (cx + 2) + " " + piso + " " + (cz + 2) + " minecraft:red_carpet");
            t.cmd("setblock " + cx + " " + piso + " " + cz + " minecraft:barrel[facing=up]");
            t.cmd("setblock " + cx + " " + (piso + 1) + " " + cz + " minecraft:lantern");
            t.cmd("setblock " + cx + " " + piso + " " + (cz - 1) + " minecraft:spruce_stairs[facing=north]");
            t.cmd("setblock " + cx + " " + piso + " " + (cz + 1) + " minecraft:spruce_stairs[facing=south]");
            t.cmd("setblock " + (cx - 1) + " " + piso + " " + cz + " minecraft:spruce_stairs[facing=west]");
            t.cmd("setblock " + (cx + 1) + " " + piso + " " + cz + " minecraft:spruce_stairs[facing=east]");
            // faroles en las esquinas y estantes
            for (int[] q : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
                t.cmd("setblock " + (cx + q[0]) + " " + piso + " " + (cz + q[1]) + " minecraft:barrel[facing=up]");
                t.cmd("setblock " + (cx + q[0]) + " " + (piso + 1) + " " + (cz + q[1]) + " minecraft:lantern");
            }
            t.cmd(f + (cx - 4) + " " + piso + " " + (cz - 1) + " " + (cx - 4) + " " + (piso + 1) + " " + (cz + 1) + " minecraft:bookshelf");
            t.log("CABANA " + cx + " " + piso + " " + cz);
        });
    }

    static Vec3 silla(int dx, int dz) {
        return v(cx + dx + 0.5, piso + 0.5, cz + dz + 0.5);
    }

    static Actor odette, rafa, nilo;

    static void n10() {
        if (!quiere("N-10")) {
            return;
        }
        limpio(18000);
        ir(CABANA, 0);
        t.add("cabana", 4000, NuevasCelular::cabana);
        ab("N-10", "ABX", k -> {
            limpio(18000);
            ir(CABANA, 0);
            t.add("sentados", 2500, () -> {
                sinGente();
                odette = gente("P2", "Odette", silla(0, -1), 0F, cel(2, 5, PhoneUse.GAME));
                rafa = gente("P3", "Rafa", silla(1, 0), 90F, cel(3, 2, PhoneUse.GAME));
                nilo = gente("P4", "axelis_core:textures/entity/persona/nilo.png", silla(-1, 0), -90F, cel(4, 7, PhoneUse.GAME));
                sentar(odette, silla(0, -1), 0F);
                sentar(rafa, silla(1, 0), 90F);
                sentar(nilo, silla(-1, 0), -90F);
                sentarP1(silla(0, 1), 180F);
                AutoTest.myScreen(PhoneUse.GAME);
                Protagonista.get().mirar(v(cx + 0.5, piso + 0.8, cz + 1.2));
                for (Actor a : GENTE) {
                    a.mirar(v(cx + 0.5, piso + 0.8, cz + 0.5));
                }
            });
        }, (k, n) -> {
            // (la cabaña se arma al correr el guion: todo lo que depende de ella se calcula en el momento)
            Supplier<Vec3> mesa = () -> v(cx + 0.5, piso + 1.0, cz + 0.5);
            if (k == 2) {
                // X: 4 s de cerca de la cara de Rafa, quieto, viendo a la cámara
                return libre(n, 6, s -> {
                    Entity r = rafa == null ? null : rafa.entidad();
                    Vec3 ojo = r == null ? mesa.get() : r.getEyePosition();
                    Vec3 ojoCam = v(cx + 0.62, piso + 1.62, cz + 0.78);
                    return Grabadora.mover(ojoCam, ojoCam.add(0.06, 0, -0.03), ojo, ojo, 6F).en(s);
                }, true).en(0.2F, () -> {
                    if (rafa != null) {
                        rafa.mirarCamara();
                    }
                });
            }
            Grabadora.Camara cam = k == 0
                    ? s -> Grabadora.mover(v(cx + 3.6, piso + 2.9, cz + 3.4), v(cx + 3.2, piso + 2.7, cz + 3.0), mesa.get(), mesa.get(), 10F).en(s)
                    : s -> Grabadora.mover(v(cx - 3.2, piso + 1.4, cz - 2.6), v(cx - 2.9, piso + 1.45, cz - 2.3), mesa.get().add(0.3, 0, 0.3), mesa.get().add(0.3, 0, 0.3), 10F).en(s);
            return libre(n, 10, cam, true)
                    .en(2.0F, () -> odette.gesto(Gestos.PENSAR))
                    .en(2.9F, () -> nilo.gesto(Gestos.ASENTIR))
                    .en(4.4F, () -> sonido(SoundEvents.PLAYER_LEVELUP, mesa.get(), 0.6F, 1.2F))
                    .en(4.5F, () -> Protagonista.get().gesto(Gestos.FESTEJAR))
                    .en(4.7F, () -> rafa.mirarCamara())
                    .en(4.8F, () -> odette.mirar(Protagonista::entidadJugador).gesto(Gestos.FESTEJAR))
                    .en(5.0F, () -> nilo.mirar(Protagonista::entidadJugador).gesto(Gestos.APLAUDIR))
                    .en(6.8F, () -> Protagonista.get().gesto(Gestos.FESTEJAR));
        });
    }

    // ---------------------------------------------------------------- N-11 · cueva muy oscura: prende la linterna y hay un creeper enfrente

    static final double[] TUNEL = {600, -140, 90};

    static void tunel() {
        mc().getSingleplayerServer().execute(() -> {
            for (int ad = -4; ad <= 16; ad++) {
                for (int la = -3; la <= 3; la++) {
                    for (int alto = -2; alto <= 4; alto++) {
                        boolean dentro = ad > -4 && ad < 16 && Math.abs(la) <= 1 + (ad > 4 && ad < 11 ? 1 : 0) && alto >= 0 && alto <= 2 + (ad > 5 && ad < 10 ? 1 : 0);
                        String b = dentro ? "air" : (ad * 3 + la * 5 + alto) % 7 == 0 ? "tuff" : (ad + la + alto) % 4 == 0 ? "cobbled_deepslate" : (ad * la + alto) % 5 == 0 ? "gravel" : "deepslate";
                        bloque(AQUI, ad, la, alto, b);
                    }
                }
            }
            t.cmd("kill @e[type=item]");
        });
    }

    static void n11() {
        if (!quiere("N-11")) {
            return;
        }
        ab("N-11", "AB", k -> {
            limpio(18000);
            ir(TUNEL, 0);
            aqui(TUNEL);
            t.add("tunel", 3500, NuevasCelular::tunel);
            t.add("creeper", 1500, () -> {
                t.cmd("difficulty easy");
                Vec3 c = al(AQUI, 7.2, 0, 0);
                t.cmd("summon minecraft:creeper " + c.x + " " + y + " " + c.z + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[" + (AQUI[2] + 180) + "f,0f]}");
            });
        }, (k, n) -> {
            Runnable luz = () -> {
                if (!Flash.on) {
                    Flash.toggle();
                }
            };
            Runnable sss = () -> sonido(SoundEvents.CREEPER_PRIMED, al(AQUI, 7, 0, 1), 1F, 1F);
            if (k == 0) {
                return pantalla(n, 8)
                        .en(0F, () -> respira(AQUI[2], 3))
                        .en((float) S + 0.5F, luz)
                        .en((float) S + 2.6F, sss);
            }
            return libre(n, 8, rel(p(-2.8, -0.7, 1.3), p(-2.5, -0.65, 1.3), p(7.2, 0, 1.0), p(7.2, 0, 1.1), 8F), true)
                    .en(0.3F, () -> Protagonista.get().mirar(al(AQUI, 7.2, 0, 1.2)))
                    .en((float) S + 0.5F, luz)
                    .en((float) S + 2.6F, sss);
        });
    }

    static Creeper nada() {
        return null;
    }

    static ItemStack vacio() {
        return ItemStack.EMPTY;
    }
}
