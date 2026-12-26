package com.endupdate.client;

import com.axeliscore.test.ClientTest;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * (Pruebas) Un jugador de mentira que pelea contra el dragón de principio a fin con el mejor equipo de Minecraft: corre, se cubre, enreda
 * la cadena y pega con la espada cuando puede. No es muy listo (no esquiva bien): sirve para ver que la pelea nunca se atora y para medir
 * cuánto dura y cuánto castiga.
 */
final class Bot {
    private static final Minecraft MC = Minecraft.getInstance();
    private final ClientTest.Script t;
    private long falta, empezo, aviso, golpe, comio, enTorre;
    private int totems, manzanas, vueltasCadena, fase = -1, momento = -1;
    private float vidaAntes = -1, recibido;
    private double giro = 0;
    private int cual = -1;
    private double antesX, antesZ;
    /** ¿Lo mató? (si el dragón se fue porque murió el jugador, no) */
    boolean gano;
    private long tomo;
    private double mejor, corrido, aTorre;
    private int tirones, tensaAntes;
    private final java.util.TreeMap<String, float[]> golpes = new java.util.TreeMap<>();
    private final long[] porMomento = new long[Guardian.NOMBRES.length];
    private long marca;

    /** El que está peleando: cada tick del servidor se le repone el tótem (si no, dos golpes seguidos lo sacan de la prueba). */
    private static Bot peleando;

    static {
        com.axeliscore.AxelisCore.onServerTick(s -> {
            Bot b = peleando;
            if (b == null || s.getPlayerList().getPlayers().isEmpty()) {
                return;
            }
            ServerPlayer p = s.getPlayerList().getPlayers().get(0);
            if (p.isAlive() && p.getItemInHand(InteractionHand.OFF_HAND).isEmpty()) {
                b.totems++;
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                p.setHealth(p.getMaxHealth());
            }
        });
    }

    Bot(ClientTest.Script t) {
        this.t = t;
    }

    int cadenas() {
        return vueltasCadena;
    }

    static void equipar(ClientTest.Script t) {
        t.cmd("clear @a");
        t.cmd("effect clear @a");
        String[][] q = {{"armor.head", "netherite_helmet"}, {"armor.chest", "netherite_chestplate"}, {"armor.legs", "netherite_leggings"}, {"armor.feet", "netherite_boots"}, {"weapon.mainhand", "netherite_sword"}};
        for (String[] a : q) {
            String e = a[1].endsWith("sword") ? "sharpness" : "protection", n = e.equals("sharpness") ? "5" : "4";
            //#if MC >= 26.1
            //$$ t.cmd("item replace entity @a " + a[0] + " with minecraft:" + a[1] + "[enchantments={" + e + ":" + n + "}]");
            //#else
            t.cmd("item replace entity @a " + a[0] + " with minecraft:" + a[1] + "{Enchantments:[{id:\"minecraft:" + e + "\",lvl:" + n + "s}]}");
            //#endif
        }
        t.cmd("gamemode survival @a");
    }

    private static ServerLevel fin() {
        return MC.getSingleplayerServer().getLevel(Level.END);
    }

    private static Guardian g() {
        for (var e : fin().getEntities(EndUpdate.GUARDIAN.get(), x -> x.isAlive())) {
            return e;
        }
        return null;
    }

    private static ServerPlayer yo() {
        return MC.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private static void sv(Runnable r) {
        MC.getSingleplayerServer().execute(r);
    }

    static void teclas(boolean camina, boolean corre, boolean agacha, boolean salta) {
        MC.options.keyUp.setDown(camina);
        MC.options.keySprint.setDown(corre);
        MC.options.keyShift.setDown(agacha);
        MC.options.keyJump.setDown(salta);
    }

    private Vec3 donde = Vec3.ZERO;
    private long desde;
    private int atorado;

    /** Corre hacia un punto, rodeando las torres que se atraviesen; si se queda atorado (un hoyo, una esquina), aparece en un claro. */
    private void hacia(Vec3 q, boolean corre) {
        Vec3 p = MC.player.position();
        long ya = System.currentTimeMillis();
        if (Math.hypot(p.x - donde.x, p.z - donde.z) > 2.5) {
            donde = p;
            desde = ya;
        } else if (ya - desde > 5000) {
            desde = ya;
            atorado++;
            double a = Math.atan2(p.z, p.x), r = Math.max(14, Math.hypot(p.x, p.z) - 14);
            int x = (int) Math.floor(Math.cos(a) * r), z = (int) Math.floor(Math.sin(a) * r), y = fin().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
            sv(() -> Ver.llevar(yo(), fin(), x + 0.5, y + 0.1, z + 0.5, 0, 0));
            return;
        }
        double dx = q.x - p.x, dz = q.z - p.z, l = Math.hypot(dx, dz);
        if (l > 0.5) {
            for (var s : Ver.torres(fin())) {
                double tx = s.x() + 0.5 - p.x, tz = s.z() + 0.5 - p.z, k = (tx * dx + tz * dz) / l, fuera = (tx * dz - tz * dx) / l, ancho = s.radio() + 3.4;
                if (k > 0 && k < Math.min(l, 16) && Math.abs(fuera) < ancho) {
                    // se atraviesa: a un lado (por donde quede más cerca)
                    double lado = fuera > 0 ? -1 : 1;
                    q = new Vec3(s.x() + 0.5 + lado * dz / l * (ancho + 1.2), p.y, s.z() + 0.5 - lado * dx / l * (ancho + 1.2));
                    break;
                }
            }
        }
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-(q.x - p.x), q.z - p.z)));
        MC.player.setXRot(4);
        teclas(true, corre, false, MC.player.horizontalCollision);
    }

    private static double lejos(Vec3 q) {
        return Math.hypot(q.x - MC.player.getX(), q.z - MC.player.getZ());
    }

    /** Un cuadro de la pelea. true cuando el dragón murió. */
    boolean paso() {
        long ya = System.currentTimeMillis();
        if (empezo == 0) {
            peleando = this;
            empezo = marca = ya;
        }
        Guardian d = g();
        if (d == null && falta == 0) {
            falta = ya;
        }
        if (d == null && ya - falta < 12000) {
            teclas(false, false, false, false);
            return false;                       // un momento: el portal tarda en abrirse
        }
        if (d == null) {
            teclas(false, false, false, false);
            peleando = null;
            gano = Escenario.portal();
            t.log(String.format(java.util.Locale.ROOT, "BOT " + (gano ? "GANO" : "PERDIO") + " en %.0f s: %d totems, %d manzanas, %d cadenas, daño recibido %.0f; tiempos %s", (ya - empezo) / 1000.0, totems, manzanas, vueltasCadena, recibido,
                    tiempos()));
            resumen();
            return true;
        }
        ServerPlayer p = yo();
        int m = d.momento();
        porMomento[Math.max(0, momento < 0 ? m : momento)] += ya - marca;
        marca = ya;
        if (m != momento) {
            if (momento == Guardian.FORCEJEO) {
                t.log(String.format(java.util.Locale.ROOT, "BOT cadena fase %d: %s tras %.1f s, torre %d, avance %.2f, %d tirones, corrió %.0f, a %.1f de la torre", d.fase() + 1, m == Guardian.TIRON ? "ENREDADA" : "perdida (" + d.perdida + ")",
                        (ya - tomo) / 1000.0, cual, mejor, tirones, corrido, aTorre));
            }
            if (m == Guardian.FORCEJEO) {
                tomo = ya;
                mejor = 0;
                corrido = 0;
                tirones = 0;
            }
            momento = m;
            cual = -1;
            enTorre = 0;
            if (m == Guardian.TIRON) {
                vueltasCadena++;
            }
        }
        if (d.fase() != fase || ya - aviso > 15000) {
            fase = d.fase();
            aviso = ya;
            t.log(String.format(java.util.Locale.ROOT, "BOT %.0f s: %s; yo %.0f de vida, %d totems, %d manzanas, recibí %.0f", (ya - empezo) / 1000.0, d.resumen(), p.getHealth(), totems, manzanas, recibido));
        }
        cuidarse(p, d, ya);
        switch (m) {
            case Guardian.ENTRA -> teclas(false, false, false, false);
            case Guardian.FLOTA -> tomar();
            case Guardian.FORCEJEO -> enredar(d);
            case Guardian.NOVA -> cubrirse();
            case Guardian.CAE, Guardian.DERRIBADO, Guardian.AGOTADO -> pegar(d, p, ya);
            case Guardian.SUELO -> {
                // un poco de todo: unos segundos rodeándolo y otros pegándole
                if (ya / 2500 % 2 == 0) {
                    rodear(d.position(), 11);
                } else {
                    pegar(d, p, ya);
                }
            }
            default -> rodear(Vec3.ZERO, 24);
        }
        return false;
    }

    /** De dónde vino cada golpe: cuántas veces, cuánto quitó en total y el más fuerte. */
    void resumen() {
        StringBuilder b = new StringBuilder();
        golpes.forEach((k, q) -> b.append(String.format(java.util.Locale.ROOT, "%s x%.0f=%.0f(máx %.1f) ", k, q[0], q[1], q[2])));
        t.log("BOT golpes: " + b);
        t.log("BOT tiempos: " + tiempos() + "; atorado " + atorado);
    }

    private String tiempos() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < porMomento.length; i++) {
            if (porMomento[i] > 0) {
                b.append(Guardian.NOMBRES[i]).append('=').append(porMomento[i] / 1000).append("s ");
            }
        }
        return b.toString().trim();
    }

    /** Come manzanas encantadas y siempre trae un tótem en la otra mano (y los cuenta). */
    private void cuidarse(ServerPlayer p, Guardian d, long ya) {
        if (!p.isAlive()) {
            return;
        }
        float v = p.getHealth() + p.getAbsorptionAmount();
        if (vidaAntes >= 0 && v < vidaAntes) {
            recibido += vidaAntes - v;
            float[] q = golpes.computeIfAbsent(Guardian.NOMBRES[d.momento()] + (d.ataqueActual() == null ? "" : ":" + d.ataqueActual().id), k -> new float[3]);
            q[0]++;
            q[1] += vidaAntes - v;
            q[2] = Math.max(q[2], vidaAntes - v);
        }
        vidaAntes = v;
        if (p.getFoodData().getFoodLevel() < 17) {
            sv(() -> {
                p.getFoodData().setFoodLevel(20);           // una zanahoria dorada
                p.getFoodData().setSaturation(12);
            });
        }
        if (p.getHealth() < 11 && ya - comio > 9000) {
            comio = ya;
            manzanas++;
            sv(() -> {
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 400, 1));
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 3));
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6000, 0));
            });
        }
    }

    private void rodear(Vec3 c, double r) {
        Vec3 p = MC.player.position();
        double a = Math.atan2(p.z - c.z, p.x - c.x) + 0.45;
        hacia(new Vec3(c.x + Math.cos(a) * r, p.y, c.z + Math.sin(a) * r), true);
    }

    private void tomar() {
        Guardian x = Escenario.cliente();
        Cadena c = x == null ? null : x.cadena();
        if (c == null) {
            rodear(Vec3.ZERO, 18);
            return;
        }
        double k = lejos(c.position());
        hacia(c.position(), k > 4);
        if (k < 4) {
            MC.options.keyJump.setDown(true);
        }
    }

    private void enredar(Guardian d) {
        Guardian x = Escenario.cliente();
        Cadena c = x == null ? null : x.cadena();
        if (c == null) {
            return;
        }
        mejor = Math.max(mejor, c.avance());
        if (c.tensa() > 0 && tensaAntes <= 0) {
            tirones++;
        }
        tensaAntes = (int) c.tensa();
        var torres = Ver.torres(fin());
        Vec3 p = MC.player.position();
        if (cual < 0) {
            double m = 1e9;
            for (int i = 0; i < torres.size(); i++) {
                double k = Math.hypot(torres.get(i).x() + 0.5 - p.x, torres.get(i).z() + 0.5 - p.z);
                if (k < m && !d.caida(i)) {
                    m = k;
                    cual = i;
                }
            }
            if (cual < 0) {
                return;
            }
        }
        var s = torres.get(cual);
        corrido += Math.min(1, Math.hypot(p.x - antesX, p.z - antesZ));
        antesX = p.x;
        antesZ = p.z;
        aTorre = Math.hypot(p.x - s.x() - 0.5, p.z - s.z() - 0.5);
        double dx = p.x - s.x() - 0.5, dz = p.z - s.z() - 0.5, r = Math.hypot(dx, dz), quiere = s.radio() + 4.6, a = Math.atan2(dz, dx);
        double b = a + (r > quiere + 5 ? 0.35 : 0.62), k = r > quiere + 5 ? quiere : quiere + (r < quiere ? 1.2 : 0);
        Vec3 paso = new Vec3(s.x() + 0.5 + Math.cos(b) * k, p.y, s.z() + 0.5 + Math.sin(b) * k);
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-(paso.x - p.x), paso.z - p.z)));
        MC.player.setXRot(4);
        teclas(true, true, false, MC.player.horizontalCollision);
        if (c.tensa() > 0) {
            teclas(true, false, true, false);
        }
    }

    /** Detrás de la torre más cercana (si a media carga todavía no llega, se le acerca de golpe: aquí se mide otra cosa). */
    private void cubrirse() {
        var torres = Ver.torres(fin());
        Vec3 mejor = null;
        for (var s : torres) {
            double k = 1 + (s.radio() + 2.6) / Math.hypot(s.x(), s.z());
            Vec3 q = new Vec3((s.x() + 0.5) * k, 0, (s.z() + 0.5) * k);
            if (mejor == null || lejos(q) < lejos(mejor)) {
                mejor = q;
            }
        }
        if (mejor == null) {
            return;
        }
        long ya = System.currentTimeMillis();
        if (enTorre == 0) {
            enTorre = ya;
        }
        if (lejos(mejor) < 1.2) {
            teclas(false, false, false, false);
        } else if (ya - enTorre > 3500) {
            enTorre = ya;
            Vec3 q = mejor;
            int y = fin().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(q.x), (int) Math.floor(q.z));
            sv(() -> Ver.llevar(yo(), fin(), q.x, y + 0.1, q.z, 0, 0));
        } else {
            hacia(mejor, true);
        }
    }

    /** Va al cristal que le queda más a la mano y le pega ahí, como haría quien ya entendió dónde le duele. */
    private void pegar(Guardian d, ServerPlayer p, long ya) {
        Vec3 ojo = MC.player.getEyePosition(), c = null;
        int cual = 0;
        for (int i = 0; i < Guardian.cristales(); i++) {
            Vec3 q = d.cristal(i);
            if (q.y - MC.player.getY() < 4.2 && (c == null || q.distanceTo(ojo) < c.distanceTo(ojo))) {
                c = q;
                cual = i;
            }
        }
        if (c == null) {
            c = d.position();
        }
        if (lejos(c) > 2.6) {
            hacia(c, true);
        } else {
            teclas(false, false, false, false);
        }
        Vec3 q = c.subtract(ojo);
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-q.x, q.z)));
        if (ya - golpe > 640 && q.length() < 4.6) {
            golpe = ya;
            int n = 8 + cual;
            sv(() -> {
                Guardian x = g();
                if (x != null) {
                    yo().attack(x.getParts()[n]);
                }
            });
        }
    }
}
