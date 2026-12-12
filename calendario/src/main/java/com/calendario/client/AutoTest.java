package com.calendario.client;

import com.calendario.Cumples;
import com.calendario.Datos;
import com.calendario.Red;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

import java.time.LocalDate;
import java.util.UUID;

import static com.calendario.client.Fotos.check;
import static com.calendario.client.Fotos.cmd;
import static com.calendario.client.Fotos.foto;
import static com.calendario.client.Fotos.fotoSinHud;
import static com.calendario.client.Fotos.paso;
import static com.calendario.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60;

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        LocalDate hoy = LocalDate.now();
        paso("preparar", 2500, () -> {
            Fotos.reglas();
            // sin ticks al azar: si no, algunos calendarios de la pared se pasan solos al mes de hoy (así funcionan) y la foto
            // de los doce meses sale con meses repetidos
            srv((l, p) -> {
                //#if MC >= 26.3
                //$$ l.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED, 0, l.getServer());
                //#else
                l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(0, l.getServer());
                //#endif
            });
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("time set 6000");
            cmd("weather clear");
            cmd("gamemode survival @p");
            cmd("clear @p");
            cmd("kill @e[type=!player]");
            cmd("fill -6 " + Y + " -8 6 " + (Y + 5) + " 4 air");
            cmd("fill -4 " + Y + " -4 3 " + (Y + 3) + " -4 oak_planks");
            for (int i = 0; i < 12; i++) {
                int x = -3 + i % 6, y = Y + 2 - i / 6;
                cmd("setblock " + x + " " + y + " -3 calendario:calendario[facing=south,mes=" + (i + 1) + "]");
            }
            cmd("tp @p 0.0 " + Y + " 0.2 180 8");
        });
        // (al entrar sin cumpleaños se abre la pregunta; para las primeras fotos se cierra y se pregunta otra vez más adelante)
        fotoSinHud("01_calendarios_pared", 1500, () -> Cliente.abrir(null));
        // de cerca: octubre y noviembre (fila de abajo)
        fotoSinHud("02_calendario_cerca", 900, () -> {
            Cliente.abrir(null);
            cmd("tp @p 1.0 " + Y + " -0.9 180 6");
        });
        // los cumpleaños de algunos amigos (uno hoy, uno mañana)
        paso("cumples", 600, () -> srv((l, p) -> {
            var s = l.getServer();
            LocalDate m = hoy.plusDays(1), o = hoy.plusDays(5);
            Datos.ponerCumple(s, UUID.fromString("00000000-0000-0000-0000-0000000000a1"), "Odette", hoy.getDayOfMonth(), hoy.getMonthValue());
            Datos.ponerCumple(s, UUID.fromString("00000000-0000-0000-0000-0000000000a2"), "Sofizy", m.getDayOfMonth(), m.getMonthValue());
            Datos.ponerCumple(s, UUID.fromString("00000000-0000-0000-0000-0000000000a3"), "Mateo", o.getDayOfMonth(), o.getMonthValue());
            Datos.ponerCumple(s, UUID.fromString("00000000-0000-0000-0000-0000000000a4"), "Luna", 2, 11);
            Datos.ponerCumple(s, UUID.fromString("00000000-0000-0000-0000-0000000000a5"), "Diego", 25, 3);
            Datos.agregarEvento(s, new com.calendario.Fechas.Evento(hoy.plusDays(3).getDayOfMonth(), hoy.plusDays(3).getMonthValue(), "Torneo de pesca"));
            Cumples.abrir(p);
        }));
        // el ratón sobre el día del torneo: su letrerito
        foto("03_calendario", 1400, () -> {
            if (Cliente.pantalla() instanceof PantallaCalendario pc) {
                PantallaCalendario.raton = pc.centroDe(hoy.plusDays(3));
            }
        });
        paso("revisar abierto", 200, () -> check(Cliente.pantalla() instanceof PantallaCalendario && Cliente.cumples.size() >= 5,
                "el calendario se abrió con los cumpleaños (" + Cliente.cumples.size() + ")"));
        foto("04_dia_elegido", 900, () -> {
            PantallaCalendario.raton = new int[]{-1000, -1000}; // sin letrero tapando
            if (Cliente.pantalla() instanceof PantallaCalendario pc) {
                pc.ir(hoy.getYear(), hoy.getMonthValue(), hoy);
            }
        });
        foto("05_noviembre", 900, () -> {
            if (Cliente.pantalla() instanceof PantallaCalendario pc) {
                pc.ir(hoy.getYear(), 11, LocalDate.of(hoy.getYear(), 11, 2));
            }
        });
        foto("06_octubre", 900, () -> {
            if (Cliente.pantalla() instanceof PantallaCalendario pc) {
                pc.ir(hoy.getYear(), 10, null);
            }
        });
        foto("07_mayo", 900, () -> {
            if (Cliente.pantalla() instanceof PantallaCalendario pc) {
                pc.ir(hoy.getYear(), 5, LocalDate.of(hoy.getYear(), 5, 10));
            }
        });
        // la pregunta del cumpleaños (como al entrar por primera vez)
        paso("preguntar", 900, () -> {
            PantallaCalendario.raton = null;
            srv((l, p) -> Cumples.preguntar(p));
        });
        foto("08_pregunta", 700, () -> {
            if (Cliente.pantalla() instanceof PantallaCumple pc) {
                pc.poner(15, 9);
            }
        });
        // Escape (o cualquier intento de cerrarla) no la quita: hay que elegir o decir que no
        paso("escape", 300, () -> {
            if (Cliente.pantalla() instanceof PantallaCumple pc) {
                pc.onClose();
            }
        });
        paso("revisar escape", 100, () -> check(Cliente.pantalla() instanceof PantallaCumple pc && !pc.shouldCloseOnEsc(),
                "la pregunta del cumpleaños no se quita con Escape"));
        paso("guardar", 900, () -> {
            Red.NET.toServer(new Red.MiCumple(15, 9));
            Cliente.abrir(null);
        });
        paso("revisar guardado", 300, () -> srv((l, p) -> {
            var c = Datos.cumple(l.getServer(), p.getUUID());
            check(c != null && c.dia() == 15 && c.mes() == 9, "se guardó el cumpleaños elegido en la ventanita");
        }));
        // ¡la fiesta!
        paso("fiesta", 1600, () -> {
            cmd("tp @p 0.5 " + Y + " 1.5 180 -20");
            srv((l, p) -> Cumples.festejar(p));
        });
        foto("09_fiesta", 1200, () -> {
        });
        paso("revisar regalos", 400, () -> srv((l, p) -> {
            boolean pastel = false;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                pastel |= p.getInventory().getItem(i).is(net.minecraft.world.item.Items.CAKE);
            }
            check(pastel, "llegó el pastel de regalo");
        }));
        fotoSinHud("10_gorro", 1200, () -> {
            cmd("item replace entity @p armor.head with calendario:gorro_fiesta_rosa");
            cmd("tp @p 0.5 " + Y + " 1.5 0 10");
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        fotoSinHud("11_gorro_lado", 900, () -> mc.player.setYRot(60F));
        paso("camara", 300, () -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        Fotos.fin();
    }
}
