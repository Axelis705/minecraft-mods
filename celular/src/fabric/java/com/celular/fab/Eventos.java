package com.celular.fab;

import com.celular.CelularEvents;
import com.celular.mascota.MascotaEvents;
import com.celular.xcraft.XcraftEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.world.entity.player.Player;

/** Conecta los eventos de Fabric con los del mod. Los que Fabric no tiene (sembrar, pescar, criar, comer, logros) salen de los mixins. */
public final class Eventos {
    private Eventos() {
    }

    public static void registrar() {
        ServerLifecycleEvents.SERVER_STARTING.register(s -> ServerLifecycleHooks.actual = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> ServerLifecycleHooks.actual = null);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> CelularEvents.onStopping(new ServerStoppingEvent(s)));
        ServerTickEvents.END_SERVER_TICK.register(s -> MascotaEvents.onServerTick(new TickEvent.ServerTickEvent.Post(s)));
        CommandRegistrationCallback.EVENT.register((d, ctx, env) -> CelularEvents.onCommands(new RegisterCommandsEvent(d)));

        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            var e = new PlayerEvent.PlayerLoggedInEvent(h.player);
            CelularEvents.onLogin(e);
            XcraftEvents.onLogin(e);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> CelularEvents.onLogout(new PlayerEvent.PlayerLoggedOutEvent(h.player)));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, a, b) -> CelularEvents.onDimension(new PlayerEvent.PlayerChangedDimensionEvent(p)));
        // Fabric pasa los datos guardados al jugador nuevo en este mismo evento: hay que ir después, o el bolsillo se ve vacío al revivir
        var tarde = com.celular.plat.Ids.mod("tarde");
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, tarde);
        ServerPlayerEvents.AFTER_RESPAWN.register(tarde, (viejo, nuevo, vivo) -> CelularEvents.onRespawn(new PlayerEvent.PlayerRespawnEvent(nuevo)));

        PlayerBlockBreakEvents.AFTER.register((w, p, pos, st, be) -> MascotaEvents.onBreak(new BlockEvent.BreakEvent(p, st)));
        ServerLivingEntityEvents.AFTER_DEATH.register((quien, src) -> {
            var e = new LivingDeathEvent(quien, src);
            MascotaEvents.onDeath(e);
            XcraftEvents.onDeath(e);
        });
        EntitySleepEvents.STOP_SLEEPING.register((e, pos) -> {
            if (e instanceof Player p) {
                MascotaEvents.onWake(new PlayerWakeUpEvent(p));
            }
        });
    }
}
