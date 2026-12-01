package com.axeliscocktails.client;

import com.axeliscocktails.bar.EstacionBlock;
import com.axeliscocktails.cultivo.VidBlock;
import com.axeliscocktails.proceso.AlambiqueBlock;
import com.axeliscocktails.proceso.TinaBlock;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscore.anim.client.PosesJugadorCliente;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.juego.client.Aguja;
import com.axeliscore.juego.client.BarraPunto;
import com.axeliscore.juego.client.Minijuego;
import com.axeliscore.juego.client.Ritmo;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Nbt;
import com.axeliscore.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * (Cliente) Los minijuegos de habilidad del bar, con los de Axelis Core: el servidor pide uno (vendimia, pisar, agitar, destilar), se
 * juega aquí y al final se manda el resultado (las estrellas). Mientras se juega, el jugador se mueve: brinca al pisar, agita al ritmo.
 */
public final class MinijuegosCliente {
    /** Tema de los minijuegos del bar: madera oscura con dorado. */
    public static final Theme TEMA = Theme.MADERA;
    private static final net.minecraft.resources.ResourceLocation ANIM = Ids.rl("axelis_cocktails", "animations/jugador.animation.json");
    private static long ultimo;

    private MinijuegosCliente() {
    }

    public static void init() {
        ClientData.listen(VidBlock.KEY_VENDIMIA, MinijuegosCliente::vendimia);
        ClientData.listen(TinaBlock.KEY_PISAR, MinijuegosCliente::pisar);
        ClientData.listen(EstacionBlock.KEY_AGITAR, MinijuegosCliente::agitar);
        ClientData.listen(AlambiqueBlock.KEY_DESTILAR, MinijuegosCliente::destilar);
    }

    /** El mismo pedido no se abre dos veces (por si llega repetido). */
    private static boolean nuevo(CompoundTag t) {
        long n = Nbt.l(t, "n") ^ (long) Nbt.i(t, "x") * 31 ^ (long) Nbt.i(t, "z") * 17;
        if (n == ultimo || Minijuego.abierto()) {
            return false;
        }
        ultimo = n;
        return true;
    }

    private static CompoundTag pos(CompoundTag t) {
        CompoundTag d = new CompoundTag();
        d.putInt("x", Nbt.i(t, "x"));
        d.putInt("y", Nbt.i(t, "y"));
        d.putInt("z", Nbt.i(t, "z"));
        return d;
    }

    private static void enviar(String key, CompoundTag base, Minijuego.Resultado r) {
        CompoundTag d = base.copy();
        d.putBoolean("cancelado", r.cancelado());
        d.putInt("estrellas", r.estrellas());
        d.putFloat("puntaje", r.puntaje());
        ClientData.send(key, d);
    }

    private static int yo() {
        return Minecraft.getInstance().player == null ? -1 : Minecraft.getInstance().player.getId();
    }

    private static void vendimia(CompoundTag t) {
        if (!nuevo(t)) {
            return;
        }
        CompoundTag base = pos(t);
        ItemStack uva = ModRegistry.stack(Nbt.s(t, "fruto"));
        Minijuego.abrir(new BarraPunto().intentos(3).velocidad(Nbt.f(t, "vel")).zonas(Nbt.f(t, "bien"), Nbt.f(t, "perfecta"))
                .semilla(Nbt.l(t, "n")).<BarraPunto>tema(TEMA).<BarraPunto>icono(uva)
                .<BarraPunto>nombre(Component.translatable("axelis_cocktails.juego.vendimia"))
                .<BarraPunto>ayuda(Component.translatable("axelis_cocktails.juego.vendimia.ayuda"))
                .<BarraPunto>alEvento(e -> {
                    if (!e.tipo().equals("fallo") || e.tecla() >= -2) {
                        sonar(ModSounds.TIJERAS.get(), e.tipo().equals("perfecto") ? 1.2F : 1F);
                        PosesJugadorCliente.tocar(yo(), ANIM, "cortar", 1.4F);
                    }
                })
                .alTerminar(r -> enviar(VidBlock.KEY_VENDIMIA, base, r)));
    }

    private static void pisar(CompoundTag t) {
        if (!nuevo(t)) {
            return;
        }
        CompoundTag base = pos(t);
        int golpes = Math.max(6, Nbt.i(t, "golpes"));
        String fruta = Nbt.s(t, "fruta");
        ItemStack icono = fruta.equals("manzana") ? new ItemStack(Items.APPLE) : fruta.equals("cana") ? new ItemStack(Items.SUGAR_CANE)
                : ModRegistry.stack(fruta.equals("uva_mezcla") ? "uva_roja" : fruta);
        Minijuego.abrir(new Ritmo().bpm(96).golpes(golpes).patron(1, 1, 1, 0.5F, 0.5F, 1, 1, 1).ventanas(0.07F, 0.16F)
                .<Ritmo>tema(TEMA).<Ritmo>icono(icono).<Ritmo>nombre(Component.translatable("axelis_cocktails.juego.pisar"))
                .<Ritmo>ayuda(Component.translatable("axelis_cocktails.juego.pisar.ayuda"))
                .<Ritmo>alEvento(e -> {
                    if (e.tipo().equals("perfecto") || e.tipo().equals("bien")) {
                        // brinca de verdad (lo ven todos) y avisa al servidor para que suene y salpique
                        var p = Minecraft.getInstance().player;
                        if (p != null && p.onGround()) {
                            p.setDeltaMovement(p.getDeltaMovement().x, 0.42, p.getDeltaMovement().z);
                        }
                        CompoundTag g = base.copy();
                        g.putBoolean("golpe", true);
                        g.putBoolean("bien", e.tipo().equals("perfecto"));
                        ClientData.send(TinaBlock.KEY_PISAR, g);
                    }
                })
                .alTerminar(r -> enviar(TinaBlock.KEY_PISAR, base, r)));
    }

    private static void agitar(CompoundTag t) {
        if (!nuevo(t)) {
            return;
        }
        CompoundTag base = pos(t);
        int n = Math.max(3, Nbt.i(t, "n"));
        PosesJugadorCliente.tocar(yo(), ANIM, "agitar", 1F);
        Minijuego.abrir(new Ritmo().bpm(132).golpes(8 + n).patron(1, 1, 0.5F, 0.5F, 1, 0.5F, 0.5F, 1).ventanas(0.06F, 0.13F)
                .<Ritmo>tema(TEMA).<Ritmo>icono(ModRegistry.stack("coctelera")).<Ritmo>nombre(Component.translatable("axelis_cocktails.juego.agitar"))
                .<Ritmo>ayuda(Component.translatable("axelis_cocktails.juego.agitar.ayuda"))
                .<Ritmo>alEvento(e -> {
                    if (e.tipo().equals("perfecto") || e.tipo().equals("bien")) {
                        sonar(ModSounds.AGITAR.get(), 0.9F + (float) Math.random() * 0.25F);
                        PosesJugadorCliente.tocar(yo(), ANIM, "agitar", 1F);
                    }
                })
                .alTerminar(r -> {
                    PosesJugadorCliente.parar(yo());
                    enviar(EstacionBlock.KEY_AGITAR, base, r);
                }));
    }

    private static void destilar(CompoundTag t) {
        if (!nuevo(t)) {
            return;
        }
        CompoundTag base = pos(t);
        Minijuego.abrir(new Aguja().duracion(14).zona(0.26F).cortes(4F, 10.5F).ventanaCorte(0.7F).semilla(Nbt.l(t, "n"))
                .etiquetas(Component.translatable("axelis_cocktails.juego.frio").getString(),
                        Component.translatable("axelis_cocktails.juego.hirviendo").getString())
                .<Aguja>tema(TEMA).<Aguja>icono(ModRegistry.stack("alambique")).<Aguja>nombre(Component.translatable("axelis_cocktails.juego.destilar"))
                .<Aguja>ayuda(Component.translatable("axelis_cocktails.juego.destilar.ayuda"))
                .<Aguja>alEvento(e -> {
                    if (e.tipo().equals("corte")) {
                        CompoundTag g = base.copy();
                        g.putBoolean("corte", true);
                        ClientData.send(AlambiqueBlock.KEY_DESTILAR, g);
                    }
                })
                .alTerminar(r -> enviar(AlambiqueBlock.KEY_DESTILAR, base, r)));
    }

    static void sonar(net.minecraft.sounds.SoundEvent s, float tono) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, tono, 0.8F));
    }
}
