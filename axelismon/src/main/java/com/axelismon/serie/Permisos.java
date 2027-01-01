package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Banco;
import com.axelismon.Config;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Arrays;
import java.util.stream.Collectors;

/** Los tres permisos para montarse en los Pokémon propios: por tierra, por agua y volando. Se compran en el ayuntamiento de Pueblo Raíz o los da un administrador. */
public enum Permisos {
    TIERRA("tierra", "Permiso de tierra", "Ya puedes montarte en los Pokémon que corren"),
    AGUA("agua", "Permiso de agua", "Ya puedes montarte en los Pokémon que nadan"),
    VUELO("vuelo", "Permiso de vuelo", "Ya puedes montarte en los Pokémon que vuelan");

    public final String clave;
    public final String nombre;
    private final String listo;
    /** En el cliente: cuáles le faltan al jugador de esta computadora (un bit por permiso; lo dice el servidor). */
    public static volatile int clienteFaltan;

    Permisos(String clave, String nombre, String listo) {
        this.clave = clave;
        this.nombre = nombre;
        this.listo = listo;
    }

    public int bit() {
        return 1 << ordinal();
    }

    public long precio() {
        return switch (this) {
            case TIERRA -> Config.actual.precioPermisoTierra;
            case AGUA -> Config.actual.precioPermisoAgua;
            case VUELO -> Config.actual.precioPermisoVuelo;
        };
    }

    /** Si en este servidor hace falta. */
    public boolean sePide() {
        return switch (this) {
            case TIERRA -> Config.actual.pedirPermisoTierra;
            case AGUA -> Config.actual.pedirPermisoAgua;
            case VUELO -> Config.actual.pedirPermisoVuelo;
        };
    }

    private boolean comprado(Datos.Jugador j) {
        return switch (this) {
            case TIERRA -> j.permisoTierra;
            case AGUA -> j.permisoAgua;
            case VUELO -> j.permisoVuelo;
        };
    }

    private void poner(Datos.Jugador j, boolean si) {
        switch (this) {
            case TIERRA -> j.permisoTierra = si;
            case AGUA -> j.permisoAgua = si;
            case VUELO -> j.permisoVuelo = si;
        }
    }

    /** ¿Lo tiene (o no le hace falta)? En creativo también cuenta: así se puede probar como lo van a vivir los jugadores. Lo preguntan el servidor y el cliente de quien maneja. */
    public boolean tiene(LivingEntity e) {
        if (!(e instanceof Player p) || p.isSpectator()) {
            return true;
        }
        if (p.level().isClientSide) {
            return !p.isLocalPlayer() || (clienteFaltan & bit()) == 0;
        }
        return !sePide() || !Torres.es() || comprado(Datos.jugador(p.getUUID()));
    }

    static int comprados(Datos.Jugador j) {
        return Arrays.stream(values()).filter(x -> x.comprado(j)).mapToInt(Permisos::bit).sum();
    }

    static int pedidos() {
        return Arrays.stream(values()).filter(Permisos::sePide).mapToInt(Permisos::bit).sum();
    }

    static long[] precios() {
        return Arrays.stream(values()).mapToLong(Permisos::precio).toArray();
    }

    static Permisos de(String clave) {
        return Arrays.stream(values()).filter(x -> x.clave.equals(clave)).findFirst().orElse(null);
    }

    /** Abre la ventanilla del ayuntamiento, si está frente a quien atiende. */
    static void ventanilla(ServerPlayer p) {
        if (Lideres.frente(p, "permisos")) {
            Vuelos.mandar(p, -1);
        }
    }

    public static boolean comprar(ServerPlayer p, Permisos x) {
        Datos.Jugador j = Datos.jugador(p.getUUID());
        if (x == null || x.comprado(j) || !Lideres.frente(p, "permisos")) {
            return false;
        }
        if (!Banco.retirar(p.getUUID(), x.precio())) {
            Aviso.no(p, "permiso", "No te alcanza", "El " + x.nombre.toLowerCase(java.util.Locale.ROOT) + " cuesta " + Config.formatear(x.precio()));
            return false;
        }
        x.poner(j, true);
        Datos.cambio();
        Datos.guardar(true);
        Aviso.mandar(p, "", Aviso.Icono.PLUMA, Aviso.ORO, "¡" + x.nombre + "!", x.listo, "medalla");
        Vuelos.mandar(p, 0);
        return true;
    }

    // ------------------------------------------------------------------ /permiso <jugador> dar|quitar|ver tierra|agua|vuelo|todos

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        var jugador = Commands.argument("jugador", EntityArgument.player());
        for (boolean si : new boolean[]{true, false}) {
            var accion = Commands.literal(si ? "dar" : "quitar");
            for (Permisos x : values()) {
                accion.then(Commands.literal(x.clave).executes(c -> cambiar(c, si, x)));
            }
            jugador.then(accion.then(Commands.literal("todos").executes(c -> cambiar(c, si, values()))));
        }
        jugador.then(Commands.literal("ver").executes(c -> cambiar(c, true)));
        d.register(Commands.literal("permiso").requires(x -> x.hasPermission(2)).then(jugador));
    }

    static int cambiar(CommandContext<CommandSourceStack> c, boolean si, Permisos... cuales) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
        Datos.Jugador j = Datos.jugador(p.getUUID());
        for (Permisos x : cuales) {
            x.poner(j, si);
        }
        if (cuales.length > 0) {
            Datos.cambio();
            Vuelos.mandar(p, 0);
        }
        String tiene = Arrays.stream(values()).filter(x -> x.comprado(j)).map(x -> x.clave).collect(Collectors.joining(", "));
        return Parcelas.di(c.getSource(), p.getGameProfile().getName() + (tiene.isEmpty() ? " no tiene ningún permiso para montar." : " tiene permiso de: " + tiene + "."), comprados(j));
    }
}
