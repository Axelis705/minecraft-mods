package com.renacer.cliente;

import com.renacer.Renacer;
import com.renacer.altar.AltarTile;
import com.renacer.altar.Ritual;
import com.renacer.cuerpo.CuerpoEntity;
import com.renacer.datos.Alma;
import com.renacer.reliquia.ReliquiaItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.settings.PointOfView;
import net.minecraft.item.Items;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * (Cliente, solo en la nube) La prueba con fotos: con {@code -Drenacer.autotest=fotos} (o {@code video}) el juego, ya conectado al servidor de
 * prueba, hace todo solo: un alma de muestra con su cuerpo, recoger la reliquia, el ritual completo foto por foto, morir de verdad, verse
 * como fantasma y renacer con la cámara de cine. Con {@code fantasmas}: cómo ve un vivo a un alma (el fantasma de prueba, de noche y de
 * día) y comprar un alma en el altar con un tótem. Escribe RENACER_AUTOTEST ok/FALLO y al final cierra el juego.
 */
public final class PruebaCliente {
    private PruebaCliente() {
    }

    private interface Paso {
        boolean hacer(Minecraft mc);
    }

    private static final List<Paso> PASOS = new ArrayList<>();
    private static final List<String> NOMBRES = new ArrayList<>();
    private static int i, espera, intentos, fotos, fallos, sinJugador;
    private static final BlockPos ALTAR = new BlockPos(0, 4, 6);
    private static final BlockPos CUERPO = new BlockPos(6, 4, -2);

    public static void init() {
        String esc = System.getProperty("renacer.autotest", "");
        if (esc.isEmpty()) {
            return;
        }
        if (esc.equals("video")) {
            video();
        } else if (esc.equals("fantasmas")) {
            fantasmas();
        } else {
            fotos();
        }
        MinecraftForge.EVENT_BUS.addListener(PruebaCliente::tick);
        Renacer.LOGGER.info("RENACER_AUTOTEST escenario {} con {} pasos", esc, PASOS.size());
    }

    // ------------------------------------------------------------------ escenarios

    private static void fotos() {
        entrar();
        preparar();
        // en modo manual, para probar el Registro de almas: nadie tiene la misión y se toma desde ahí
        cmd("renacer modo manual");
        cmd("renacer dev cuerpo " + CUERPO.getX() + " " + CUERPO.getY() + " " + CUERPO.getZ());
        esperar("cuerpo", 30);
        hasta("llega el alma de muestra", 100, () -> DatosCliente.almas().size() == 1);
        ir(2.5, 5.4, -6.5, CUERPO.getX() + 0.5, 4.4, CUERPO.getZ() + 0.5);
        paso("abre el registro", mc -> {
            mc.setScreen(new RegistroAlmas());
            return true;
        });
        esperar("registro", 30);
        foto("r00a_registro");
        paso("toma la misión desde el registro", mc -> {
            check(mc.screen instanceof RegistroAlmas, "se abrió el Registro de almas");
            boolean boton = false;
            for (net.minecraft.client.gui.IGuiEventListener g : mc.screen.children()) {
                if (g instanceof Widget && ((Widget) g).active && ((Widget) g).getMessage().getString().toLowerCase(java.util.Locale.ROOT).contains("mis")) {
                    ((Widget) g).onClick(((Widget) g).x + 2, ((Widget) g).y + 2);
                    boton = true;
                    break;
                }
            }
            check(boton, "hay botón para tomar la misión");
            return true;
        });
        hasta("la misión es mía", 80, () -> !DatosCliente.almas().isEmpty() && DatosCliente.almas().get(0).mia);
        esperar("registro2", 10);
        foto("r00b_registro_mision_tomada");
        paso("cierra el registro", mc -> {
            mc.setScreen(null);
            return true;
        });
        cmd("renacer modo todos");
        ir(2.5, 5.4, -6.5, CUERPO.getX() + 0.5, 4.4, CUERPO.getZ() + 0.5);
        esperar("ver", 40);
        foto("r01_cuerpo_y_mision");
        ir(-22.5, 9, -24.5, CUERPO.getX() + 0.5, 12, CUERPO.getZ() + 0.5);
        esperar("lejos", 50);
        foto("r02_rayo_de_lejos");
        ir(6.5, 4.0, 0.2, CUERPO.getX() + 0.5, 4.2, CUERPO.getZ() + 0.5);
        esperar("cerca", 30);
        paso("saca la reliquia", mc -> {
            CuerpoEntity c = cuerpo(mc);
            if (c == null) {
                fallo("no se ve el cuerpo");
                return true;
            }
            mc.gameMode.interact(mc.player, c, Hand.MAIN_HAND);
            return true;
        });
        hasta("trae la reliquia", 60, () -> ReliquiaItem.esReliquia(Minecraft.getInstance().player.getMainHandItem()));
        esperar("reliquia", 20);
        foto("r03_reliquia_en_mano");
        ir(0.5, 5.5, -1.2, ALTAR.getX() + 0.5, 5.0, ALTAR.getZ() + 0.5);
        esperar("altar", 30);
        foto("r04_altar");
        paso("pone la reliquia en el altar", mc -> {
            mc.gameMode.useItemOn(mc.player, mc.level, Hand.MAIN_HAND,
                    new BlockRayTraceResult(new Vector3d(ALTAR.getX() + 0.5, ALTAR.getY() + 0.9, ALTAR.getZ() + 0.5), Direction.UP, ALTAR, false));
            return true;
        });
        hasta("empieza el ritual", 60, () -> tiempo() >= 0);
        int[] tiempos = {12, 40, 70, 100, 124, 142, 157, 172, 192, 212, 230, Ritual.RENACE + 1, 250, 280};
        String[] nombres = {"runas", "circulo", "almas", "rayo", "se_agrieta", "grieta_abierta", "alma_entra", "sale_de_la_grieta", "se_acerca",
                "piel", "se_cierra", "renace", "despues", "fin"};
        for (int k = 0; k < tiempos.length; k++) {
            int tt = tiempos[k];
            hasta("ritual t=" + tt, 400, () -> tiempo() >= tt || tiempo() < 0);
            foto(String.format("r%02d_t%03d_%s", 5 + k, tt, nombres[k]));
            if (tt == 157) {
                // una toma de cerca, de frente a la grieta
                paso("acerca", mc -> {
                    mc.player.chat(String.format(java.util.Locale.ROOT, "/tp @s %.2f %.2f %.2f %.1f %.1f", 0.5, 5.0, 1.8, 0F, -8F));
                    return true;
                });
            }
        }
        hasta("termina el ritual", 200, () -> tiempo() < 0);
        hasta("la misión se cumplió", 60, () -> DatosCliente.almas().isEmpty());
        // ahora muere de verdad
        cmd("gamemode survival");
        cmd("clear @s");
        cmd("give @s minecraft:diamond 3");
        cmd("xp add @s 7 levels");
        cmd("tp @s 2.5 4 2.5");
        esperar("antes de morir", 40);
        cmd("kill @s");
        hasta("pantalla de muerte", 100, () -> Minecraft.getInstance().screen instanceof PantallaMuerte || Minecraft.getInstance().screen instanceof DeathScreen);
        paso("es la del Renacer", mc -> {
            check(mc.screen instanceof PantallaMuerte, "sale la pantalla de muerte del Renacer");
            return true;
        });
        esperar("muerte", 50);
        foto("r20_pantalla_muerte");
        paso("botón de alma", mc -> {
            boolean ok = false;
            for (net.minecraft.client.gui.IGuiEventListener g : mc.screen.children()) {
                if (g instanceof Widget && (((Widget) g).getMessage().getString().contains("alma") || ((Widget) g).getMessage().getString().contains("soul"))) {
                    ok = true;
                }
            }
            check(ok, "el botón dice 'Continuar como alma'");
            mc.player.respawn();
            mc.setScreen(null);
            return true;
        });
        hasta("queda como alma", 120, () -> Minecraft.getInstance().player != null && Minecraft.getInstance().player.isSpectator());
        esperar("alma", 40);
        paso("revisa", mc -> {
            check(DatosCliente.esAlma(mc.player.getUUID()), "el servidor dice que es alma");
            check(mc.player.inventory.countItem(Items.DIAMOND) == 0, "no trae nada encima (se guardó)");
            return true;
        });
        foto("r21_alma_hud");
        paso("tercera persona", mc -> {
            mc.options.setCameraType(PointOfView.THIRD_PERSON_BACK);
            return true;
        });
        cmd("tp @s 2.5 5 -1.5 0 25");
        esperar("tercera", 30);
        foto("r22_fantasma_espalda");
        paso("de frente", mc -> {
            mc.options.setCameraType(PointOfView.THIRD_PERSON_FRONT);
            return true;
        });
        esperar("frente", 20);
        foto("r23_fantasma_frente");
        paso("abre el registro siendo alma", mc -> {
            mc.options.setCameraType(PointOfView.FIRST_PERSON);
            mc.setScreen(new RegistroAlmas());
            return true;
        });
        esperar("registro alma", 25);
        foto("r24_registro_alma");
        paso("pide ayuda", mc -> {
            boolean boton = false;
            for (net.minecraft.client.gui.IGuiEventListener g : mc.screen.children()) {
                if (g instanceof Widget && ((Widget) g).getMessage().getString().toLowerCase(java.util.Locale.ROOT).contains("ayuda")
                        || g instanceof Widget && ((Widget) g).getMessage().getString().toLowerCase(java.util.Locale.ROOT).contains("help")) {
                    ((Widget) g).onClick(((Widget) g).x + 2, ((Widget) g).y + 2);
                    boton = true;
                    break;
                }
            }
            check(boton, "el alma tiene botón de pedir ayuda");
            mc.setScreen(null);
            return true;
        });
        paso("primera persona", mc -> {
            mc.options.setCameraType(PointOfView.FIRST_PERSON);
            return true;
        });
        // lo rescatan
        cmd("renacer dev rescatar Dev " + ALTAR.getX() + " " + ALTAR.getY() + " " + ALTAR.getZ());
        hasta("su ritual empieza", 80, () -> tiempo() >= 0);
        hasta("cámara t=100", 200, () -> tiempo() >= 100);
        foto("r25_camara_alma_t100");
        hasta("cámara t=145", 200, () -> tiempo() >= 145);
        foto("r26_camara_alma_t145");
        hasta("cámara t=185", 200, () -> tiempo() >= 185);
        foto("r27_camara_alma_t185");
        hasta("cámara t=222", 200, () -> tiempo() >= 222);
        foto("r28_camara_alma_t222");
        hasta("renace", 200, () -> Minecraft.getInstance().player != null && !Minecraft.getInstance().player.isSpectator());
        esperar("renació", 6);
        foto("r29_renacio");
        esperar("después", 40);
        paso("revisa al renacer", mc -> {
            check(mc.gameMode.getPlayerMode() == GameType.SURVIVAL, "vuelve a survival");
            check(mc.player.inventory.countItem(Items.DIAMOND) == 3, "recupera su inventario (3 diamantes: " + mc.player.inventory.countItem(Items.DIAMOND) + ")");
            check(mc.player.experienceLevel == 0, "sin experiencia (nivel " + mc.player.experienceLevel + ")");
            check(mc.player.blockPosition().distSqr(ALTAR.above()) <= 3, "aparece sobre el altar");
            check(!DatosCliente.esAlma(mc.player.getUUID()), "ya no es alma");
            return true;
        });
        foto("r30_despues");
        // los comandos de prueba: /renacer probar cuerpo (un alma de prueba con tu piel) y el rescate completo
        ir(0.5, 4, 0.5, 0.5, 4.2, -4.5);
        esperar("mira", 10);
        cmd("clear @s");
        paso("mano 1", mc -> {
            mc.player.inventory.selected = 0;
            return true;
        });
        cmd("renacer probar cuerpo");
        hasta("aparece el alma de prueba", 100, () -> DatosCliente.almas().size() == 1 && "Alma_Demo".equals(DatosCliente.almas().get(0).nombre));
        esperar("alma de prueba", 30);
        foto("r31_probar_cuerpo");
        paso("le quita la reliquia", mc -> {
            List<CuerpoEntity> l = mc.level.getEntitiesOfClass(CuerpoEntity.class, mc.player.getBoundingBox().inflate(8), e -> true);
            check(!l.isEmpty(), "el cuerpo de prueba está frente a él");
            if (!l.isEmpty()) {
                mc.gameMode.interact(mc.player, l.get(0), Hand.MAIN_HAND);
            }
            return true;
        });
        hasta("trae la reliquia de prueba", 60, () -> ReliquiaItem.esReliquia(Minecraft.getInstance().player.getMainHandItem()));
        ir(0.5, 4, 3.5, ALTAR.getX() + 0.5, 4.9, ALTAR.getZ() + 0.5);
        esperar("al altar", 15);
        paso("la pone en el altar", mc -> {
            mc.gameMode.useItemOn(mc.player, mc.level, Hand.MAIN_HAND,
                    new BlockRayTraceResult(new Vector3d(ALTAR.getX() + 0.5, ALTAR.getY() + 0.9, ALTAR.getZ() + 0.5), Direction.UP, ALTAR, false));
            return true;
        });
        hasta("empieza su ritual", 60, () -> tiempo() >= 0);
        hasta("termina su ritual", 400, () -> tiempo() < 0);
        hasta("el alma de prueba se olvida", 60, () -> DatosCliente.almas().isEmpty());
        // /renacer probar pelicula: lo ves como el que renace y vuelves a tu modo de juego
        cmd("gamemode creative");
        ir(0.5, 4, 2.5, ALTAR.getX() + 0.5, 4.9, ALTAR.getZ() + 0.5);
        esperar("antes de la película", 10);
        cmd("renacer probar pelicula");
        hasta("película: queda de espectador", 60, () -> Minecraft.getInstance().player.isSpectator());
        hasta("película t=175", 300, () -> tiempo() >= 175);
        foto("r32_pelicula_t175");
        hasta("película: vuelve", 300, () -> !Minecraft.getInstance().player.isSpectator());
        esperar("vuelve", 8);
        foto("r33_pelicula_fin");
        paso("revisa la película", mc -> {
            check(mc.gameMode.getPlayerMode() == GameType.CREATIVE, "después de la película vuelve a creativo");
            check(mc.player.blockPosition().distSqr(ALTAR.above()) <= 3, "aparece sobre el altar al final de la película");
            return true;
        });
        fin();
    }

    /** Cómo ve un vivo a un alma (el fantasma de prueba con su piel) y comprar un alma en el altar con un tótem. */
    private static void fantasmas() {
        entrar();
        preparar();
        cmd("gamemode survival");
        cmd("clear @s");
        // 1) el fantasma: así ven los vivos a un alma (Minecraft no les manda a los que están en espectador)
        ir(0.5, 4, -3.5, 0.5, 5.0, 1.5);
        esperar("quieto", 20);
        cmd("renacer probar fantasma");
        hasta("llega el fantasma", 100, () -> Fantasmas.cuantos() >= 1);
        esperar("aparece", 40);
        paso("lo ve", mc -> {
            check(Fantasmas.veo(mc.player.getScoreboardName()), "el vivo ve al fantasma (" + Fantasmas.cuantos() + ")");
            return true;
        });
        foto("f01_fantasma_de_noche");
        esperar("se mueve", 50);
        foto("f02_fantasma_se_mueve");
        cmd("time set 6000");
        esperar("de día", 40);
        foto("f03_fantasma_de_dia");
        cmd("time set 18000");
        // 2) un alma muere muy lejos (a 700 bloques): los vivos aprenden la receta del altar y su rastreador sugiere comprarla
        cmd("forceload add 696 -4 704 4");
        esperar("lejos cargado", 40);
        cmd("renacer dev cuerpo 700 4 0");
        hasta("aparece el alma lejana", 120, () -> DatosCliente.almas().size() == 1);
        esperar("rastreador", 30);
        paso("aprende la receta", mc -> {
            check(mc.player.getRecipeBook().contains(new net.minecraft.util.ResourceLocation("renacer", "altar")),
                    "al morir alguien, aprende la receta del Altar del Renacer");
            return true;
        });
        foto("f04_rastreador_muy_lejos");
        // 3) comprar su alma: con un tótem en la mano, clic derecho al altar
        cmd("give @s minecraft:totem_of_undying");
        paso("mano 1", mc -> {
            mc.player.inventory.selected = 0;
            return true;
        });
        ir(0.5, 4, 3.0, ALTAR.getX() + 0.5, 4.9, ALTAR.getZ() + 0.5);
        esperar("al altar", 25);
        paso("trae el tótem", mc -> {
            check(mc.player.getMainHandItem().getItem() == Items.TOTEM_OF_UNDYING, "trae el tótem en la mano");
            return true;
        });
        paso("clic al altar con el tótem", mc -> {
            mc.gameMode.useItemOn(mc.player, mc.level, Hand.MAIN_HAND,
                    new BlockRayTraceResult(new Vector3d(ALTAR.getX() + 0.5, ALTAR.getY() + 0.9, ALTAR.getZ() + 0.5), Direction.UP, ALTAR, false));
            return true;
        });
        hasta("se abre para comprar", 40, () -> Minecraft.getInstance().screen instanceof RegistroAlmas && ((RegistroAlmas) Minecraft.getInstance().screen).compra());
        esperar("ventana", 15);
        foto("f05_comprar_alma");
        paso("compra", mc -> {
            boolean boton = false;
            if (mc.screen != null) {
                for (net.minecraft.client.gui.IGuiEventListener g : mc.screen.children()) {
                    String t = g instanceof Widget ? ((Widget) g).getMessage().getString().toLowerCase(java.util.Locale.ROOT) : "";
                    if (g instanceof Widget && ((Widget) g).active && (t.contains("comprar") || t.contains("buy"))) {
                        ((Widget) g).onClick(((Widget) g).x + 2, ((Widget) g).y + 2);
                        boton = true;
                        break;
                    }
                }
            }
            check(boton, "hay botón para comprar el alma");
            return true;
        });
        // la ofrenda: el tótem vuela de la mano al altar, brilla, se agrieta y se rompe
        hasta("empieza la ofrenda", 60, () -> ofrenda() >= 0);
        hasta("ofrenda o=8", 100, () -> ofrenda() >= 8);
        foto("f06_ofrenda_el_totem_vuela");
        hasta("ofrenda o=27", 100, () -> ofrenda() >= 27);
        foto("f07_ofrenda_el_totem_brilla");
        hasta("ofrenda o=35", 100, () -> ofrenda() >= Ritual.OFRENDA_ROMPE + 1);
        foto("f08_ofrenda_el_totem_se_rompe");
        paso("revisa la compra", mc -> {
            check(mc.player.inventory.countItem(Items.TOTEM_OF_UNDYING) == 0, "se gastó el tótem");
            check(DatosCliente.almas().size() == 1 && DatosCliente.almas().get(0).estado == Alma.RITUAL, "el alma comprada está en su ritual");
            check(mc.screen == null, "la ventana se cierra al comprar");
            TileEntity te = mc.level.getBlockEntity(ALTAR);
            check(te instanceof AltarTile && ((AltarTile) te).comprada, "el altar sabe que el alma se compró");
            return true;
        });
        // su reliquia llega volando del cielo: primero se mira hacia arriba y luego al altar
        ir(0.5, 4, -5, 0.5, 22, 6.5);
        hasta("ritual t=12", 200, () -> tiempo() >= 12);
        foto("f09_reliquia_baja_del_cielo");
        hasta("ritual t=20", 200, () -> tiempo() >= 20);
        foto("f10_reliquia_casi_llega");
        ir(0.5, 4, -1.0, 0.5, 5.2, 6.5);
        hasta("ritual t=llega", 200, () -> tiempo() >= Ritual.LLEGA + 2);
        foto("f11_reliquia_llega");
        hasta("ritual t=150", 300, () -> tiempo() >= 150);
        foto("f12_ritual_del_alma_comprada");
        hasta("termina su ritual", 400, () -> tiempo() < 0);
        hasta("el alma de prueba se olvida", 60, () -> DatosCliente.almas().isEmpty());
        // 4) los logros de la pestaña Renacer
        paso("abre los logros", mc -> {
            net.minecraft.client.multiplayer.ClientAdvancementManager am = mc.player.connection.getAdvancements();
            net.minecraft.advancements.Advancement raiz = am.getAdvancements().get(new net.minecraft.util.ResourceLocation("renacer", "raiz"));
            check(raiz != null, "llega la pestaña de logros de Renacer");
            if (raiz != null) {
                am.setSelectedTab(raiz, true);
            }
            mc.setScreen(new net.minecraft.client.gui.advancements.AdvancementsScreen(am));
            return true;
        });
        esperar("logros", 20);
        foto("f13_logros");
        paso("cierra los logros", mc -> {
            mc.setScreen(null);
            return true;
        });
        fin();
    }

    /** El ritual de muestra para el video: la cámara da vueltas al altar de noche, sin interfaz. */
    private static void video() {
        entrar();
        preparar();
        cmd("gamemode spectator");
        cmd("tp @s 6.5 7 0 45 20");
        esperar("listo", 60);
        paso("sin interfaz", mc -> {
            mc.options.hideGui = true;
            Renacer.LOGGER.info("RENACER_VIDEO empieza t={}", System.currentTimeMillis());
            return true;
        });
        esperar("toma", 40);
        cmd("renacer probar " + ALTAR.getX() + " " + ALTAR.getY() + " " + ALTAR.getZ());
        hasta("empieza el ritual", 60, () -> tiempo() >= 0);
        paso("cámara", mc -> {
            TileEntity te = mc.level.getBlockEntity(ALTAR);
            if (te instanceof AltarTile) {
                CamaraRitual.empezar(ALTAR, ((AltarTile) te).inicio, Ritual.FIN);
            }
            return true;
        });
        hasta("termina", 500, () -> tiempo() < 0);
        esperar("final", 30);
        paso("fin del video", mc -> {
            Renacer.LOGGER.info("RENACER_VIDEO termina t={}", System.currentTimeMillis());
            return true;
        });
        fin();
    }

    // ------------------------------------------------------------------ piezas

    private static void entrar() {
        // en 1.16.5 de desarrollo "--server" no siempre conecta: desde el menú se abre la conexión al servidor de prueba
        paso("conectar", mc -> {
            if (mc.player != null) {
                return true;
            }
            if (mc.screen instanceof net.minecraft.client.gui.screen.MainMenuScreen) {
                Renacer.LOGGER.info("RENACER_AUTOTEST conectando a 127.0.0.1:25565");
                mc.setScreen(new net.minecraft.client.gui.screen.ConnectingScreen(new net.minecraft.client.gui.screen.MainMenuScreen(), mc, "127.0.0.1", 25565));
                return true;
            }
            return false;
        });
        hasta("entra al mundo", 2400, () -> Minecraft.getInstance().player != null && Minecraft.getInstance().level != null);
        esperar("carga", 100);
    }

    private static void preparar() {
        // el punto de aparición del mundo plano puede quedar lejos: primero se va al centro y se dejan cargados los chunks
        cmd("gamemode creative");
        cmd("tp @s 0.5 5 0.5");
        cmd("forceload add -32 -32 32 32");
        esperar("chunks", 60);
        cmd("gamerule doDaylightCycle false");
        cmd("gamerule doMobSpawning false");
        cmd("time set 18000");
        cmd("weather clear");
        cmd("gamemode creative");
        cmd("renacer modo todos");
        cmd("fill -16 4 -16 16 16 16 air");
        cmd("fill -16 3 -16 16 3 16 grass_block");
        cmd("setblock " + ALTAR.getX() + " " + ALTAR.getY() + " " + ALTAR.getZ() + " renacer:altar");
        cmd("setblock 4 4 4 lantern");
        esperar("preparar", 20);
    }

    private static float tiempo() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return -1;
        }
        TileEntity te = mc.level.getBlockEntity(ALTAR);
        return te instanceof AltarTile ? ((AltarTile) te).tiempo(0) : -1;
    }

    /** En qué va la ofrenda del tótem (0..40, y más de 40 ya en el ritual); -1 si no hay alma comprada en el altar. */
    private static float ofrenda() {
        Minecraft mc = Minecraft.getInstance();
        TileEntity te = mc.level == null ? null : mc.level.getBlockEntity(ALTAR);
        if (!(te instanceof AltarTile) || !((AltarTile) te).enRitual() || !((AltarTile) te).comprada) {
            return -1;
        }
        return ((AltarTile) te).tiempo(0) + Ritual.OFRENDA;
    }

    private static CuerpoEntity cuerpo(Minecraft mc) {
        List<CuerpoEntity> l = mc.level.getEntitiesOfClass(CuerpoEntity.class, new AxisAlignedBB(CUERPO).inflate(4), e -> true);
        return l.isEmpty() ? null : l.get(0);
    }

    private static void paso(String nombre, Paso p) {
        NOMBRES.add(nombre);
        PASOS.add(p);
    }

    private static void cmd(String c) {
        paso("/" + c, mc -> {
            mc.player.chat("/" + c);
            espera = 4;
            return true;
        });
    }

    private static void esperar(String nombre, int ticks) {
        paso("esperar " + nombre, mc -> {
            espera = ticks;
            return true;
        });
    }

    /** Pone la cámara (al jugador) en un lugar mirando a un punto. */
    private static void ir(double x, double y, double z, double mx, double my, double mz) {
        double dx = mx - x, dy = my - (y + 1.62), dz = mz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90F;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        cmd(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    private static void hasta(String nombre, int max, BooleanSupplier cond) {
        paso(nombre, mc -> {
            if (cond.getAsBoolean()) {
                intentos = 0;
                return true;
            }
            if (++intentos > max) {
                intentos = 0;
                fallo("no pasó a tiempo: " + nombre);
                return true;
            }
            return false;
        });
    }

    private static void foto(String nombre) {
        paso("foto " + nombre, mc -> {
            ScreenShotHelper.grab(mc.gameDirectory, nombre + ".png", mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.getMainRenderTarget(),
                    t -> { });
            fotos++;
            Renacer.LOGGER.info("RENACER_AUTOTEST foto {}", nombre);
            espera = 3;
            return true;
        });
    }

    private static void check(boolean ok, String que) {
        if (ok) {
            Renacer.LOGGER.info("RENACER_AUTOTEST ok {}", que);
        } else {
            fallo(que);
        }
    }

    private static void fallo(String que) {
        fallos++;
        Renacer.LOGGER.info("RENACER_AUTOTEST FALLO {}", que);
    }

    private static void fin() {
        paso("fin", mc -> {
            Renacer.LOGGER.info("RENACER_AUTOTEST_FIN fotos={} fallos={}", fotos, fallos);
            espera = 20;
            return true;
        });
        paso("cerrar", mc -> {
            mc.stop();
            return true;
        });
    }

    private static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || i >= PASOS.size()) {
            return;
        }
        if (espera > 0) {
            espera--;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean necesitaJugador = i > 2;
        if (necesitaJugador && mc.player == null) {
            // sin jugador mucho tiempo (se desconectó o no entró): se termina la prueba
            if (++sinJugador > 1200) {
                Renacer.LOGGER.info("RENACER_AUTOTEST FALLO sin jugador en el paso '{}'", NOMBRES.get(i));
                Renacer.LOGGER.info("RENACER_AUTOTEST_FIN fotos={} fallos={}", fotos, fallos + 1);
                i = PASOS.size();
                mc.stop();
            }
            return;
        }
        sinJugador = 0;
        try {
            if (PASOS.get(i).hacer(mc)) {
                i++;
            }
        } catch (RuntimeException ex) {
            Renacer.LOGGER.error("RENACER_AUTOTEST FALLO excepción en '{}'", NOMBRES.get(i), ex);
            fallos++;
            i++;
        }
    }
}
