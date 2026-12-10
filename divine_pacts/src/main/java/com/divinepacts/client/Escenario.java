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

    /** En 1.20.1 la prueba pone el juego en español (en 26.3 se queda en inglés: así se ven los dos idiomas). */
    private static void espanol() {
        //#if MC < 1.20.5
        Minecraft mc = Minecraft.getInstance();
        mc.getLanguageManager().setSelected("es_mx");
        mc.options.languageCode = "es_mx";
        mc.reloadResourcePacks();
        //#endif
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
                espanol();
            });
            // la ventana, dios por dios (en 1.20.1 en español, que es donde los textos salen más largos): nada se sale ni se encima
            t.add("idioma", 6000, () -> {
            });
            t.photo("1_elegir_" + Dioses.TODOS.get(0).id, 1200, () -> com.axeliscore.ui.ScreenRegistry.open(Pactos.PANTALLA));
            t.add("sin pacto", 200, () -> t.check(Screens.current() instanceof PactoScreen && dato("dios").isEmpty() && !PactoScreen.desborde,
                    "sin pacto se abre la ventana para elegir y todo cabe"));
            t.add("sin escape", 100, () -> t.check(Screens.current() instanceof PactoScreen p && !p.shouldCloseOnEsc(),
                    "sin pacto la ventana no se cierra con Esc"));
            for (int i = 1; i < Dioses.TODOS.size(); i++) {
                int k = i;
                t.photo("1_elegir_" + Dioses.TODOS.get(i).id, 500, () -> ((PactoScreen) Screens.current()).ver(k));
                t.add("cabe " + i, 100, () -> t.check(!PactoScreen.desborde, "las tarjetas de " + Dioses.TODOS.get(k).id + " caben en la ventana"));
            }
            // si algo la cierra sin haber elegido, vuelve a abrirse sola
            t.add("cerrar sin elegir", 2800, Screens::close);
            t.add("vuelve", 100, () -> t.check(Screens.current() instanceof PactoScreen, "sin pacto la ventana vuelve a abrirse sola"));
            // el botón de sellar hay que mantenerlo: un toque no sella, dos segundos sí
            t.add("toque", 700, () -> {
                BotonMantener b = ((PactoScreen) Screens.current()).sellar;
                com.axeliscore.ui.UiScreen.fakeMouse = new int[] {b.x + b.w / 2, b.y + b.h / 2};
                b.click(b.x + b.w / 2, b.y + b.h / 2, 0);
                b.release(b.x + b.w / 2, b.y + b.h / 2, 0);
            });
            t.add("no sella", 100, () -> t.check(Screens.current() instanceof PactoScreen && dato("dios").isEmpty(), "un toque al botón no sella el pacto"));
            t.photo("1_mantener", 1100, () -> {
                BotonMantener b = ((PactoScreen) Screens.current()).sellar;
                b.click(b.x + b.w / 2, b.y + b.h / 2, 0);
            });
            t.add("mantener", 1800, () -> {
            });
            t.add("sella", 100, () -> {
                com.axeliscore.ui.UiScreen.fakeMouse = null;
                t.check(!dato("dios").isEmpty() && !(Screens.current() instanceof PactoScreen), "mantener el botón dos segundos sella el pacto");
            });
            t.add("elegir", 700, () -> t.cmd(DivinePacts.MODID + " dios " + Dioses.TODOS.get(0).id));
            t.add("cerrar", 300, Screens::close);
            for (Dios d : Dioses.TODOS) {
                t.add(d.id + ": pacto", 4200, () -> {
                    t.cmd("kill @e[type=!player]");
                    t.cmd("weather clear");
                    t.cmd("time set 6000");
                    // sin los efectos del dios anterior (el Yelmo de Hades deja invisible al jugador unos segundos)
                    t.cmd("effect clear @a");
                    // de vuelta al punto de partida (el Vuelo y el Impulso se llevan al jugador lejos del blanco)
                    t.lookFrom(0.5, -60, 0.5, 0.5, -58.4, 8.5);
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
                if (com.divinepacts.poder.Poderes.tiene(d.id)) {
                    t.add(d.id + ": modelo", 50, () -> {
                        boolean hay = false;
                        for (net.minecraft.world.entity.Entity x : Minecraft.getInstance().level.entitiesForRendering()) {
                            // (su modelo, o uno de los suyos: "ferrox_garra", "nulo_llegada"...)
                            hay |= x instanceof com.divinepacts.poder.Aparicion a && (a.tipo().equals(d.id) || a.tipo().startsWith(d.id + "_"));
                        }
                        t.check(hay, "al usar el poder de " + d.id + " aparece su modelo animado");
                    });
                }
                t.add(d.id + ": espera", 1200, () -> t.check(Nbt.l(ClientData.player(Pactos.M), "cd") > 0, "el poder de " + d.id + " se usó y dejó su espera"));
            }
            // con armadura puesta, la marca de esa parte se esconde (casco: cabeza; peto: cuerpo y brazos)
            t.add("armadura", 800, () -> {
                t.cmd("kill @e[type=!player]");
                t.cmd("item replace entity @a armor.head with minecraft:iron_helmet");
                t.cmd("item replace entity @a armor.chest with minecraft:iron_chestplate");
                camara(CameraType.THIRD_PERSON_FRONT);
            });
            t.photo("3_con_armadura", 600, () -> {
            });
            t.add("sin armadura", 300, () -> t.cmd("clear @a"));
            t.add("primera persona", 300, () -> camara(CameraType.FIRST_PERSON));
            t.photo("4_mi_pacto", 1200, () -> com.axeliscore.ui.ScreenRegistry.open(Pactos.PANTALLA));
            t.add("con escape", 100, () -> t.check(Screens.current() instanceof PactoScreen p && p.shouldCloseOnEsc(),
                    "con pacto la ventana sí se cierra con Esc"));
            // el botoncito del inventario (supervivencia)
            t.add("supervivencia", 600, () -> {
                Screens.close();
                t.cmd("gamemode survival @a");
            });
            t.photo("5_inventario", 900, () -> Screens.open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player)));
            t.add("boton", 100, () -> t.check(Screens.current() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                    && BotonPacto.ultimo != null && Screens.current().children().contains(BotonPacto.ultimo),
                    "el inventario trae el botón del pacto"));
            t.photo("5_boton_abre", 900, BotonPacto.ABRIR::run);
            t.add("abre", 100, () -> t.check(Screens.current() instanceof PactoScreen, "el botón del inventario abre la ventana del pacto"));
            t.add("fin", 300, () -> {
                Screens.close();
                t.cmd("kill @e[type=!player]");
            });
        });
    }
}
