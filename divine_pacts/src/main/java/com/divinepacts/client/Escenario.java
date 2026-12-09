package com.divinepacts.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.test.ClientTest;
import com.divinepacts.DivinePacts;
import com.divinepacts.pacto.Dios;
import com.divinepacts.pacto.Dioses;
import com.divinepacts.pacto.Pactos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/**
 * La prueba con fotos del mod (cliente-core.yml con mod=divine_pacts y escenario=divine_pacts): la ventana para elegir, cada dios en
 * tercera persona con su marca de devoto y de avatar (de frente y de espalda), su poder contra un blanco y la ventana ya con pacto.
 */
final class Escenario {
    private Escenario() {
    }

    private static void camara(CameraType c) {
        Minecraft.getInstance().options.setCameraType(c);
    }

    private static String dato(String k) {
        return Nbt.s(ClientData.player(Pactos.M), k);
    }

    static void registrar() {
        ClientTest.scenario(DivinePacts.MODID, t -> {
            t.add("preparar", 2500, () -> {
                t.cmd("gamemode creative @a");
                t.cmd("time set 6000");
                t.cmd("weather clear");
                t.cmd("kill @e[type=!player]");
                t.cmd(DivinePacts.MODID + " dios ninguno");
                t.lookFrom(0.5, -60, 0.5, 0.5, -58.4, 8.5);
            });
            t.photo("1_elegir", 1200, () -> com.axeliscore.ui.ScreenRegistry.open(Pactos.PANTALLA));
            t.add("sin pacto", 300, () -> {
                t.check(Screens.current() instanceof PactoScreen && dato("dios").isEmpty(), "sin pacto se abre la ventana para elegir");
                Screens.close();
            });
            for (Dios d : Dioses.TODOS) {
                t.add(d.id + ": pacto", 4200, () -> {
                    t.cmd("kill @e[type=!player]");
                    t.cmd(DivinePacts.MODID + " dios " + d.id);
                    camara(CameraType.THIRD_PERSON_FRONT);
                });
                t.photo("2_" + d.id + "_1_devoto", 400, () -> t.check(dato("dios").equals(d.id), "el pacto con " + d.id + " llega al cliente"));
                t.add(d.id + ": avatar", 4200, () -> t.cmd(DivinePacts.MODID + " favor 100"));
                t.photo("2_" + d.id + "_3_avatar", 400, () -> t.check(Pactos.nivel(Nbt.f(ClientData.player(Pactos.M), "favor")) == 3,
                        d.id + " llega a avatar con 100 de favor"));
                t.photo("2_" + d.id + "_3_espalda", 600, () -> camara(CameraType.THIRD_PERSON_BACK));
                t.add(d.id + ": blanco", 900, () -> t.cmd("summon minecraft:husk 0.5 -60 5.5 {NoAI:1b,Rotation:[180f,0f]}"));
                t.photo("3_" + d.id + "_poder", 450, () -> t.cmd(DivinePacts.MODID + " poder"));
                t.add(d.id + ": espera", 1200, () -> t.check(Nbt.l(ClientData.player(Pactos.M), "cd") > 0, "el poder de " + d.id + " se usó y dejó su espera"));
            }
            t.add("primera persona", 300, () -> camara(CameraType.FIRST_PERSON));
            t.photo("4_mi_pacto", 1200, () -> com.axeliscore.ui.ScreenRegistry.open(Pactos.PANTALLA));
            t.add("fin", 300, () -> {
                Screens.close();
                t.cmd("kill @e[type=!player]");
            });
        });
    }
}
