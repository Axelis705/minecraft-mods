package com.divinepacts.pacto;

import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.axeliscore.vestir.Vestuario;
import com.divinepacts.DivinePacts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Los pactos (servidor): qué dios tiene cada jugador, su favor (0 a 100), la espera de su poder y la marca que lleva puesta.
 * Se guarda con el jugador ({@code PlayerStore} del Core: {@code dios}, {@code favor}, {@code cd}, {@code cdMax}, {@code med}) y el
 * cliente recibe la copia para dibujar la ventana y el HUD.
 */
public final class Pactos {
    public static final String M = DivinePacts.MODID;
    public static final String PANTALLA = M + ":pacto", ELEGIR = M + ":elegir", PODER = M + ":poder", CAMBIAR = M + ":cambiar";
    /** Cambiar de dios: cuesta estos niveles de experiencia, todo el favor, y no se puede repetir en 3 días del juego. */
    public static final int COSTO_NIVELES = 30, ESPERA_CAMBIO = 72000;
    public static final float FAVOR_INICIAL = 12F;
    private static final Map<UUID, Estado> ESTADOS = new HashMap<>();
    private static int reloj;

    private Pactos() {
    }

    // ------------------------------------------------------------------ lectura

    public static Dios dios(ServerPlayer p) {
        return Dioses.de(Nbt.s(PlayerStore.of(p, M), "dios"));
    }

    public static float favor(ServerPlayer p) {
        return Nbt.f(PlayerStore.of(p, M), "favor");
    }

    /** Nivel del pacto según el favor: 1 devoto, 2 elegido, 3 avatar. */
    public static int nivel(float favor) {
        return favor >= 67 ? 3 : favor >= 34 ? 2 : 1;
    }

    public static Estado estado(ServerPlayer p) {
        return ESTADOS.computeIfAbsent(p.getUUID(), k -> new Estado());
    }

    // ------------------------------------------------------------------ cambios

    /** Sella (o cambia) el pacto: dios nuevo, favor inicial, sin espera. */
    public static void elegir(ServerPlayer p, Dios d) {
        CompoundTag t = PlayerStore.of(p, M);
        t.putString("dios", d == null ? "" : d.id);
        t.putFloat("favor", d == null ? 0 : FAVOR_INICIAL);
        t.putLong("cd", 0);
        t.putFloat("med", -1F);
        Estado e = estado(p);
        e.cuenta.clear();
        e.vistas.clear();
        e.medidor = -1F;
        e.migajas = 0;
        marca(p, d, d == null ? 0 : 1);
        vida(p, d == null ? 20 : d.vida);
        guardar(p, e);
        if (d != null) {
            suena(p, M + ":ui.pacto", 1.2F, 1F);
            com.axeliscore.combat.Combate.particulas(p.level(), "totem_of_undying", p.position().add(0, 1, 0), 50, 0.4, 0.8, 0.4, 0.3);
            com.axeliscore.combat.Combate.particulas(p.level(), "enchant", p.position().add(0, 1.6, 0), 60, 0.6, 0.8, 0.6, 0.6);
            Fx.titleAxelis(p, Component.translatable(d.clave()), Component.translatable("divine_pacts.sellado"), d.color);
            Fx.toastAxelis(p, new ItemStack(Plat.item(d.emblema)), Component.translatable("divine_pacts.pacto_con", Component.translatable(d.clave())),
                    Component.translatable("divine_pacts.tecla_ayuda"), d.color);
            DivinePacts.LOGGER.info("DP_PACTO {} {}", p.getGameProfile().getName(), d.id);
        }
    }

    /**
     * Romper el pacto y hacer otro (desde la ventana): cuesta {@link #COSTO_NIVELES} niveles, se pierde todo el favor y hay que esperar
     * {@link #ESPERA_CAMBIO} ticks para volver a cambiar. En creativo no cuesta.
     */
    public static void cambiar(ServerPlayer p, Dios nuevo) {
        Dios d = dios(p);
        if (d == null || nuevo == null || nuevo == d) {
            return;
        }
        CompoundTag t = PlayerStore.of(p, M);
        long ahora = p.level().getGameTime(), hasta = Nbt.l(t, "cambio");
        if (!p.isCreative()) {
            if (ahora < hasta && hasta - ahora <= ESPERA_CAMBIO) {
                Plat.msg(p, Component.translatable("divine_pacts.cambio.espera", (hasta - ahora) / 1200 + 1), true);
                return;
            }
            if (p.experienceLevel < COSTO_NIVELES) {
                Plat.msg(p, Component.translatable("divine_pacts.cambio.falta", COSTO_NIVELES), true);
                return;
            }
            p.giveExperienceLevels(-COSTO_NIVELES);
        }
        t.putLong("cambio", ahora + ESPERA_CAMBIO);
        com.axeliscore.combat.Combate.sonido(p.level(), p.position(), "minecraft:block.end_portal.spawn", 0.5F, 1.4F);
        elegir(p, nuevo);
    }

    /** Suma (o resta) favor. Avisa al subir o bajar de nivel y cambia la marca. */
    public static void favor(ServerPlayer p, float cuanto) {
        Dios d = dios(p);
        if (d == null || cuanto == 0) {
            return;
        }
        CompoundTag t = PlayerStore.of(p, M);
        float antes = Nbt.f(t, "favor"), ahora = Math.max(0, Math.min(100, antes + cuanto));
        if (ahora == antes) {
            return;
        }
        t.putFloat("favor", ahora);
        int n0 = nivel(antes), n1 = nivel(ahora);
        if (n1 != n0) {
            marca(p, d, n1);
            Component nombre = Component.translatable("divine_pacts.nivel." + n1);
            if (n1 > n0) {
                Fx.titleAxelis(p, nombre, Component.translatable("divine_pacts.sube", Component.translatable(d.clave())), d.color);
                com.axeliscore.combat.Combate.sonido(p.level(), p.position(), "minecraft:ui.toast.challenge_complete", 0.8F, 1.1F);
            } else {
                Fx.toastAxelis(p, new ItemStack(Plat.item(d.emblema)), Component.translatable("divine_pacts.baja"), nombre, 0xE06A5A);
            }
            guardar(p, estado(p));
        }
    }

    /** Favor en pedacitos (por segundo): se junta y se suma cuando llega a un punto entero. */
    public static void gota(ServerPlayer p, Estado e, float cuanto) {
        e.migajas += cuanto;
        if (Math.abs(e.migajas) >= 1F) {
            int entero = (int) e.migajas;
            e.migajas -= entero;
            favor(p, entero);
        }
    }

    /** Cuánto subió una estadística general del jugador desde la última vez (0 la primera vez que se mira). */
    public static int subio(ServerPlayer p, Estado e, net.minecraft.resources.ResourceLocation cual) {
        return delta(e, "g:" + cual, p.getStats().getValue(Stats.CUSTOM.get(cual)));
    }

    /** Cuántos de ese tipo ha matado desde la última vez. */
    public static int mato(ServerPlayer p, Estado e, EntityType<?> tipo) {
        return delta(e, "k:" + EntityType.getKey(tipo), p.getStats().getValue(Stats.ENTITY_KILLED.get(tipo)));
    }

    private static int delta(Estado e, String clave, int ahora) {
        Integer antes = e.vistas.put(clave, ahora);
        return antes == null ? 0 : Math.max(0, ahora - antes);
    }

    // ------------------------------------------------------------------ el poder

    /** El jugador pidió su poder (tecla). El servidor comprueba el pacto y la espera. */
    public static void poder(ServerPlayer p) {
        Dios d = dios(p);
        if (d == null || p.isSpectator() || !p.isAlive()) {
            return;
        }
        CompoundTag t = PlayerStore.of(p, M);
        long ahora = p.level().getGameTime(), hasta = Nbt.l(t, "cd");
        if (ahora < hasta && hasta - ahora <= d.espera * 20L) {
            Plat.msg(p, Component.translatable("divine_pacts.espera", (hasta - ahora + 19) / 20), true);
            suena(p, M + ":ui.no", 0.8F, 1F);
            return;
        }
        boolean ok;
        // para los efectos: dónde estaba, hacia dónde miraba y a quién
        net.minecraft.world.phys.Vec3 antes = p.position(), mira = p.getLookAngle();
        net.minecraft.world.entity.LivingEntity blanco = Dioses.mirado(p, 24);
        net.minecraft.world.phys.Vec3 dondeBlanco = blanco == null ? null : blanco.position();
        net.minecraft.world.phys.Vec3 punto = dondeBlanco != null ? dondeBlanco : p.pick(24, 1F, false).getLocation();
        int nivel = nivel(Nbt.f(t, "favor"));
        try {
            ok = d.poder.usar(p, nivel);
        } catch (RuntimeException ex) {
            DivinePacts.LOGGER.error("Divine Pacts: falló el poder de {}", d.id, ex);
            ok = false;
        }
        if (!ok) {
            suena(p, M + ":ui.no", 0.8F, 1F);
        }
        if (ok && !com.divinepacts.poder.Poderes.aTiempo(d.id) && p.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            // el sonido propio del poder y sus efectos: a sus pies, desde sus ojos, sobre a quien miraba y donde quedó si se movió
            suena(p, M + ":poder." + d.id, 1.6F, 1F);
            // el modelo animado del poder y el gesto del jugador
            com.divinepacts.poder.Poderes.mostrar(p, d.id, antes, punto);
            float tam = 0.9F + nivel * 0.1F;
            String id = M + ":" + d.id;
            com.axeliscore.fx.Efectos.lanzar(sl, id, antes, mira, tam);
            com.axeliscore.fx.Efectos.lanzar(sl, id + "_frente", antes.add(0, p.getEyeHeight() * 0.85, 0).add(mira.scale(0.7)), mira, tam);
            if (dondeBlanco != null) {
                com.axeliscore.fx.Efectos.lanzar(sl, id + "_blanco", dondeBlanco, mira, tam);
            }
            if (p.position().distanceToSqr(antes) > 6.25) {
                com.axeliscore.fx.Efectos.lanzar(sl, id + "_llegada", p.position(), mira, tam);
            }
        }
        if (ok) {
            estado(p).poner("avisar", 1);
            t.putLong("cd", ahora + d.espera * 20L);
            t.putInt("cdMax", d.espera * 20);
            PlayerStore.save(p, M);
            DivinePacts.LOGGER.info("DP_PODER {} {}", p.getGameProfile().getName(), d.id);
        }
    }

    // ------------------------------------------------------------------ cada tick

    /** (Mod) Cada tick del servidor: una vez por segundo, el don, la carga y el favor de cada jugador. */
    public static void tick(MinecraftServer s) {
        com.divinepacts.poder.Poderes.tick(s);
        if (++reloj % 20 != 0) {
            return;
        }
        Dioses.limpieza();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Dios d = dios(p);
            if (d == null || p.isSpectator() || !p.isAlive()) {
                continue;
            }
            Estado e = estado(p);
            float f = favor(p);
            vida(p, d.vida);
            String quiere = d.id + "_" + nivel(f);
            if (!e.marca.equals(quiere)) {
                // subir o bajar de nivel suena (al entrar al mundo no: ahí solo se le vuelve a poner la marca)
                if (e.marca.startsWith(d.id + "_")) {
                    boolean sube = nivel(f) > e.marca.charAt(e.marca.length() - 1) - '0';
                    suena(p, M + (sube ? ":ui.nivel" : ":ui.baja"), 1F, 1F);
                    if (sube) {
                        com.axeliscore.combat.Combate.particulas(p.level(), "enchant", p.position().add(0, 1.6, 0), 40, 0.5, 0.8, 0.5, 0.6);
                    }
                }
                marca(p, d, nivel(f));
            }
            // el poder ya volvió: un aviso suave
            if (e.ver("avisar") == 1 && p.level().getGameTime() >= Nbt.l(PlayerStore.of(p, M), "cd")) {
                e.poner("avisar", 0);
                suena(p, M + ":ui.listo", 0.8F, 1F);
                Plat.msg(p, Component.translatable("divine_pacts.poder_listo", Component.translatable(d.clave() + ".poder.nombre")), true);
            }
            try {
                d.cada.segundo(p, nivel(f), e);
            } catch (RuntimeException ex) {
                DivinePacts.LOGGER.error("Divine Pacts: falló el don de {}", d.id, ex);
            }
            // morir ofende a cualquier dios
            int muertes = subio(p, e, Stats.DEATHS);
            if (muertes > 0) {
                favor(p, -5F * muertes);
            }
            int fav = Math.round(favor(p));
            if (fav != e.favorEnviado || Math.abs(e.medidor - e.medidorEnviado) >= 0.04F) {
                guardar(p, e);
            }
        }
    }

    /** La vida máxima que da el pacto (se cambia la base del atributo; sin pacto, 20). */
    private static void vida(ServerPlayer p, int puntos) {
        var a = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (a != null && Math.abs(a.getBaseValue() - puntos) > 0.01) {
            a.setBaseValue(puntos);
            if (p.getHealth() > p.getMaxHealth()) {
                p.setHealth(p.getMaxHealth());
            }
        }
    }

    private static void guardar(ServerPlayer p, Estado e) {
        PlayerStore.of(p, M).putFloat("med", e.medidor);
        e.favorEnviado = Math.round(favor(p));
        e.medidorEnviado = e.medidor;
        PlayerStore.save(p, M);
    }

    /** Le pone la marca de ese nivel (y le quita las demás del mod). Nivel 0 = ninguna. */
    private static void marca(ServerPlayer p, Dios d, int nivel) {
        MinecraftServer s = Plat.server(p);
        if (s == null) {
            return;
        }
        String quiere = d == null || nivel <= 0 ? "" : d.id + "_" + nivel;
        for (Dios x : Dioses.TODOS) {
            for (int n = 1; n <= 3; n++) {
                String id = x.id + "_" + n;
                if (!id.equals(quiere) && Vestuario.tiene(s, p.getUUID(), Ids.rl(M, id))) {
                    Vestuario.quitar(s, p.getUUID(), Ids.rl(M, id));
                }
            }
        }
        if (!quiere.isEmpty() && !Vestuario.tiene(s, p.getUUID(), Ids.rl(M, quiere))) {
            Vestuario.poner(s, p.getUUID(), Ids.rl(M, quiere), new CompoundTag());
        }
        estado(p).marca = quiere;
    }

    /** Al entrar: sin pacto, se abre la ventana para elegir. */
    /** Un sonido del pacto en el jugador (lo oyen también los que estén cerca), en el volumen de «Jugadores». */
    static void suena(ServerPlayer p, String id, float vol, float tono) {
        try {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Ids.parse(id)),
                    net.minecraft.sounds.SoundSource.PLAYERS, vol, tono);
        } catch (RuntimeException ignored) {
            // un nombre mal escrito no debe tirar el juego
        }
    }

    public static void alEntrar(ServerPlayer p) {
        ESTADOS.remove(p.getUUID());
        // si se salió a medio vuelo de Quetzalcóatl, no se queda volando para siempre
        com.divinepacts.poder.Actos.sinVuelo(p);
        PlayerStore.sync(p, M);
        if (dios(p) == null) {
            com.axeliscore.ui.CoreScreens.open(p, PANTALLA);
        }
    }
}
