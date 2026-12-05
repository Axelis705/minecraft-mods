package com.axeliscore.fx.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.fx.Mareo;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ViewportEvent;

/**
 * (Cliente) Lo que se ve y se siente del {@link Mareo}: la cámara se mece y se ladea, la vista se va sola, el campo de visión respira, al
 * caminar uno se va de lado, con más mareo los controles se invierten por ratos (izquierda/derecha y luego adelante/atrás) y en 1.20.1 y
 * 1.21.1 la pantalla se ve doble y ondulada (efecto de pantalla propio). Los bordes se oscurecen. El desmayo ladea la vista y se va a
 * negro. Todo depende de cuánto mareo hay y cambia suave.
 */
public final class MareoCliente {
    private static float objetivo, nivel;
    private static long ultimoMs;
    private static long hipoMs;
    private static long desmayoIni, desmayoFin;
    private static boolean pantalla = true, controles = true;
    private static boolean leida;

    private MareoCliente() {
    }

    public static void init() {
        ClientData.listen(Mareo.KEY, t -> {
            String tipo = com.axeliscore.plat.Nbt.s(t, "tipo");
            switch (tipo) {
                case "hipo" -> hipoMs = com.axeliscore.plat.Reloj.ms();
                case "desmayo" -> {
                    desmayoIni = com.axeliscore.plat.Reloj.ms();
                    desmayoFin = desmayoIni + com.axeliscore.plat.Nbt.i(t, "t") * 50L;
                }
                default -> objetivo = com.axeliscore.plat.Nbt.f(t, "n");
            }
        });
        Hud.add(MareoCliente::hud);
        //#if MC >= 26.1
        //$$ MovementInputUpdateEvent.BUS.addListener(MareoCliente::movimiento);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(MareoCliente::movimiento);
        //#endif
    }

    /** Qué tan mareado se ve ahora (0..1, ya suavizado). */
    public static float nivel() {
        return nivel;
    }

    /** Para probar sin servidor (o para un efecto del propio cliente). */
    public static void poner(float n) {
        objetivo = Math.max(0, Math.min(1, n));
    }

    /** ¿Está desmayado ahora? */
    public static boolean desmayado() {
        return com.axeliscore.plat.Reloj.ms() < desmayoFin;
    }

    private static void opciones() {
        if (!leida) {
            leida = true;
            com.axeliscore.data.Config c = com.axeliscore.data.Config.of(com.axeliscore.AxelisCore.MODID);
            pantalla = c.bool("mareo_pantalla", true, "Con mareo (por ejemplo, al tomar en Axelis Cocktails) la pantalla se ve doble y ondulada");
            controles = c.bool("mareo_controles", true, "Con mucho mareo los controles se invierten por ratos y se camina chueco");
        }
    }

    private static double seg() {
        return (com.axeliscore.plat.Reloj.ms() % 3_600_000L) / 1000.0;
    }

    /** Cada cuadro: el nivel se acerca suave al pedido y la vista se va sola un poco. */
    private static void cuadro() {
        long ahora = com.axeliscore.plat.Reloj.ms();
        float dt = ultimoMs == 0 ? 0 : Math.min(0.1F, (ahora - ultimoMs) / 1000F);
        ultimoMs = ahora;
        opciones();
        // sube rápido y baja despacio
        float vel = objetivo > nivel ? 0.6F : 0.15F;
        nivel += (objetivo - nivel) * Math.min(1, dt * vel * 3);
        if (Math.abs(objetivo - nivel) < 0.002F) {
            nivel = objetivo;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) {
            nivel = objetivo = 0;
            return;
        }
        shader();
        if (nivel < 0.2F || dt <= 0 || com.axeliscore.plat.client.Screens.current() != null) {
            return;
        }
        // la vista se va sola (como cuando uno no logra fijar la mirada)
        double t = seg();
        float n = nivel;
        float dyaw = (float) (Math.sin(t * 0.41) * 0.7 + Math.sin(t * 1.13 + 2) * 0.3) * 16F * n * n * dt;
        float dpitch = (float) (Math.sin(t * 0.53 + 1) * 0.6 + Math.sin(t * 1.7) * 0.4) * 5F * n * n * dt;
        // Entity.turn multiplica por 0.15 (lo del mouse)
        p.turn(dyaw / 0.15, dpitch / 0.15);
    }

    /** El giro de la cámara (lo llama {@code CoreClientEvents.onCamera} cada cuadro). */
    public static void camara(ViewportEvent.ComputeCameraAngles e) {
        cuadro();
        double t = seg();
        long ahora = com.axeliscore.plat.Reloj.ms();
        float n = nivel;
        if (n > 0.01F) {
            float roll = (float) (Math.sin(t * 0.9) * 0.75 + Math.sin(t * 2.3 + 1) * 0.25) * 14F * (float) Math.pow(n, 1.2);
            float yaw = (float) Math.sin(t * 0.6 + 0.5) * 4F * n;
            float pitch = (float) Math.sin(t * 0.75 + 1.7) * 3F * n;
            e.setRoll(e.getRoll() + roll);
            e.setYaw(e.getYaw() + yaw);
            e.setPitch(e.getPitch() + pitch);
        }
        // hipo: un brinquito de la cámara
        float h = (ahora - hipoMs) / 260F;
        if (h >= 0 && h < 1) {
            float k = (float) Math.sin(h * Math.PI);
            e.setPitch(e.getPitch() - 7F * k);
            e.setRoll(e.getRoll() + 3F * k);
        }
        // desmayo: la vista cae de lado
        if (ahora < desmayoFin + 800) {
            float caer = Math.min(1, (ahora - desmayoIni) / 900F);
            float levantar = ahora > desmayoFin ? Math.min(1, (ahora - desmayoFin) / 800F) : 0;
            float k = Ui.ease(caer) * (1 - Ui.ease(levantar));
            e.setRoll(e.getRoll() + 75F * k);
            e.setPitch(e.getPitch() + 25F * k);
        }
    }

    /** El campo de visión respira un poco. */
    public static void fov(ViewportEvent.ComputeFov e) {
        if (nivel > 0.05F && e.usedConfiguredFov()) {
            double t = seg();
            e.setFOV((float) (e.getFOV() * (1 + Math.sin(t * 1.4) * 0.07 * nivel)));
        }
    }

    /** Caminar chueco, moverse solo y controles invertidos por ratos. */
    private static void movimiento(MovementInputUpdateEvent e) {
        float n = nivel;
        boolean fuera = desmayado();
        if (n < 0.15F && !fuera) {
            return;
        }
        //#if MC >= 26.1
        //$$ net.minecraft.client.player.ClientInput in = e.getInput();
        //$$ float lado = in.moveVector.x, frente = in.moveVector.y;
        //#else
        net.minecraft.client.player.Input in = e.getInput();
        float lado = in.leftImpulse, frente = in.forwardImpulse;
        //#endif
        if (fuera) {
            lado = 0;
            frente = 0;
        } else {
            double t = seg();
            boolean seMueve = Math.abs(lado) > 0.01F || Math.abs(frente) > 0.01F;
            if (controles) {
                // izquierda/derecha al revés por ratos (más seguido con más mareo)
                if (n > 0.5F && Math.sin(t * 0.23 + 1.3) > 1.1 - n) {
                    lado = -lado;
                }
                // adelante/atrás al revés, solo muy mareado
                if (n > 0.78F && Math.sin(t * 0.17 + 0.4) > 1.55 - n) {
                    frente = -frente;
                }
            }
            // se va de lado al caminar
            if (seMueve) {
                lado += (float) (Math.sin(t * 0.7) * 0.75 + Math.sin(t * 1.9 + 3) * 0.25) * 0.55F * n;
                frente *= 1 - 0.25F * n * (float) Math.abs(Math.sin(t * 0.5));
            } else if (n > 0.45F && controles) {
                // se mueve solo (se tambalea)
                float k = (n - 0.45F) * 0.9F;
                lado += (float) Math.sin(t * 0.8) * 0.35F * k;
                frente += (float) Math.sin(t * 0.37 + 1) * 0.3F * k;
            }
            lado = Math.max(-1, Math.min(1, lado));
            frente = Math.max(-1, Math.min(1, frente));
        }
        //#if MC >= 26.1
        //$$ in.moveVector = new net.minecraft.world.phys.Vec2(lado, frente);
        //$$ if (fuera) {
        //$$     in.keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
        //$$ }
        //#else
        in.leftImpulse = lado;
        in.forwardImpulse = frente;
        if (fuera) {
            in.jumping = false;
            in.shiftKeyDown = false;
            in.up = in.down = in.left = in.right = false;
        }
        //#endif
    }

    /** Bordes oscuros que respiran y el negro del desmayo. */
    private static void hud(G g, int w, int h) {
        long ahora = com.axeliscore.plat.Reloj.ms();
        float n = nivel;
        if (n > 0.25F) {
            double t = seg();
            float k = (n - 0.25F) / 0.75F * (0.75F + 0.25F * (float) Math.sin(t * 1.2));
            int band = (int) (Math.max(w, h) * (0.12F + 0.18F * k));
            int c = Ui.alpha(0xFF100608, Math.min(0.85F, k * 0.9F));
            g.fillGradient(0, 0, w, band, c, c & 0xFFFFFF);
            g.fillGradient(0, h - band, w, h, c & 0xFFFFFF, c);
            for (int i = 0; i < band; i += 3) {
                int a = Ui.alpha(c, 1 - i / (float) band);
                g.fill(i, 0, i + 3, h, a);
                g.fill(w - i - 3, 0, w - i, h, a);
            }
            //#if MC >= 1.21.2
            //$$ // sin efecto de pantalla en estas versiones: un velo que late para que se note
            //$$ if (n > 0.55F) {
            //$$     g.fill(0, 0, w, h, Ui.alpha(0xFF2A0A18, (n - 0.55F) * 0.35F * (0.6F + 0.4F * (float) Math.sin(t * 2.1))));
            //$$ }
            //#endif
        }
        if (ahora < desmayoFin + 800 && desmayoIni > 0) {
            float entrar = Math.min(1, (ahora - desmayoIni - 400) / 700F);
            float salir = ahora > desmayoFin ? Math.min(1, (ahora - desmayoFin) / 800F) : 0;
            float a = Math.max(0, Ui.ease(entrar)) * (1 - Ui.ease(salir));
            if (a > 0) {
                g.fill(0, 0, w, h, Ui.alpha(0xFF000000, a));
            }
        }
    }

    //#if MC < 1.21.2
    private static net.minecraft.resources.ResourceLocation puesto;
    private static boolean fallo;

    /** El efecto de pantalla (ver doble y ondulado) según el mareo; se quita solo al bajar. */
    private static void shader() {
        Minecraft mc = Minecraft.getInstance();
        int banda = !pantalla || fallo ? 0 : nivel >= 0.8F ? 3 : nivel >= 0.55F ? 2 : nivel >= 0.3F ? 1 : 0;
        net.minecraft.resources.ResourceLocation quiere = banda == 0 ? null : com.axeliscore.plat.Ids.core("shaders/post/mareo_" + banda + ".json");
        net.minecraft.client.renderer.PostChain actual = mc.gameRenderer.currentEffect();
        if (quiere == null) {
            if (puesto != null) {
                if (actual != null && actual.getName().equals(puesto.toString())) {
                    mc.gameRenderer.shutdownEffect();
                }
                puesto = null;
            }
            return;
        }
        if (quiere.equals(puesto) && actual != null && actual.getName().equals(quiere.toString())) {
            return;
        }
        // si hay otro efecto de Minecraft (por ejemplo, viendo como espectador), no se toca
        if (actual != null && (puesto == null || !actual.getName().equals(puesto.toString()))) {
            return;
        }
        mc.gameRenderer.loadEffect(quiere);
        if (mc.gameRenderer.currentEffect() == null) {
            fallo = true;
            com.axeliscore.AxelisCore.LOGGER.warn("Axelis Core: no se pudo cargar el efecto de mareo {}", quiere);
            puesto = null;
        } else {
            puesto = quiere;
        }
    }
    //#else
    //$$ private static void shader() {
    //$$ }
    //#endif
}
