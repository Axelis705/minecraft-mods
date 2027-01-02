package com.campanero.client;

import com.axeliscore.combat.Combate;
import com.axeliscore.test.ClientTest;
import com.campanero.Campanero;
import com.campanero.Kit;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** (Pruebas, CI) "campanero_varios": la pelea con cuatro jugadores. Tres son muñecos: jugadores de verdad para el servidor, pero sin nadie que los mueva. */
final class Varios {
    private static final List<ServerPlayer> MUNECOS = new ArrayList<>();

    private Varios() {
    }

    private static final class Mudo extends ServerGamePacketListenerImpl {
        Mudo(ServerLevel l, ServerPlayer p) {
            super(l.getServer(), new Connection(PacketFlow.SERVERBOUND), p);
        }

        @Override
        public void send(Packet<?> p) {
        }

        @Override
        public void send(Packet<?> p, PacketSendListener l) {
        }
    }

    private static ServerPlayer muneco(ServerLevel l, String nombre, Vec3 p) {
        ServerPlayer q = new ServerPlayer(l.getServer(), l, new GameProfile(UUID.nameUUIDFromBytes(nombre.getBytes()), nombre));
        new Mudo(l, q);
        q.moveTo(p.x, p.y, p.z, 180, 0);
        q.setGameMode(GameType.SURVIVAL);
        Escenario.yo().connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(q)));
        l.addNewPlayer(q);
        q.setHealth(20);
        MUNECOS.add(q);
        return q;
    }

    private static void quitar(ServerLevel l) {
        MUNECOS.forEach(q -> l.removePlayerImmediately(q, Entity.RemovalReason.DISCARDED));
        MUNECOS.clear();
    }

    private static void enServidor(Runnable r) {
        Escenario.mundo().getServer().execute(r);
    }

    static void varios(ClientTest.Script t) {
        Escenario.preparar(t);
        Vec3 c = Escenario.CENTRO;
        // 1. matar a alguien con armadura de Irrompibilidad (lo que congelaba el servidor 14 segundos)
        Escenario.nuevo(t, "remate", false, 0, 0, 1500);
        long[] ms = {-1};
        AtomicReference<String> como = new AtomicReference<>("");
        t.add("muñeco con armadura", 5000, () -> enServidor(() -> Kit.dar(muneco(Escenario.mundo(), "Ana", c.add(6, 0, 6)))));
        t.add("remate", 1500, () -> enServidor(() -> {
            ServerPlayer q = MUNECOS.get(0);
            q.setHealth(2.2F);
            q.invulnerableTime = 0;
            long a = System.nanoTime();
            boolean si = Combate.danar(q, Combate.fuente(Escenario.mundo(), Escenario.jefe()), 7);
            ms[0] = (System.nanoTime() - a) / 1_000_000;
            como.set("entró=" + si + " vivo=" + q.isAlive() + " armadura=" + q.getArmorValue() + " peto gastado=" + q.getItemBySlot(EquipmentSlot.CHEST).getDamageValue());
        }));
        t.add("remate sin trabón", 300, () -> {
            t.check(!MUNECOS.get(0).isAlive(), "el golpe de remate mata a quien trae armadura de Irrompibilidad (" + como.get() + ")");
            t.check(ms[0] >= 0 && ms[0] < 400, "y el servidor no se traba (tardó " + ms[0] + " ms; antes, 14000)");
            t.check(!Escenario.jefe().retiene(MUNECOS.get(0).getUUID()), "el que muere ya no queda atrapado en la arena");
        });
        t.add("quitar muñeco", 1000, () -> enServidor(() -> quitar(Escenario.mundo())));
        // 2. si el servidor se traba por lo que sea, nadie recibe daño al regresar
        float[] vida = {0, 0, 0};
        t.add("en supervivencia", 2500, () -> {
            t.cmd("gamemode survival @a");
            t.cmd("effect clear @a");
            t.cmd("effect give @a minecraft:instant_health 1 10 true");
            t.cmd("tp @a 0.5 -60 12.5 180 0");
        });
        t.add("trabar el servidor", 2200, () -> enServidor(() -> {
            vida[0] = Escenario.yo().getHealth();
            try {
                Thread.sleep(1600);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }));
        t.add("golpe recién destrabado", 200, () -> Escenario.sv(j -> {
            Escenario.yo().invulnerableTime = 0;
            Combate.danar(Escenario.yo(), Combate.fuente(j.level(), j), 7);
            vida[1] = Escenario.yo().getHealth();
        }));
        t.add("esperar", 3500, () -> {
        });
        t.add("golpe normal", 600, () -> Escenario.sv(j -> {
            Escenario.yo().invulnerableTime = 0;
            Combate.danar(Escenario.yo(), Combate.fuente(j.level(), j), 7);
            vida[2] = Escenario.yo().getHealth();
        }));
        t.add("gracia", 300, () -> t.check(vida[1] >= vida[0] && vida[2] < vida[1], "recién destrabado no pega; dos segundos después, sí (" + vida[0] + " → " + vida[1] + " → " + vida[2] + ")"));
        // 3. cuatro jugadores: a todos les toca
        t.add("cuatro", 2500, () -> {
            t.cmd("effect give @a minecraft:resistance 900 4 true");
            t.cmd("effect give @a minecraft:regeneration 900 4 true");
            t.cmd("tp @a 0.5 -60 14.5 180 0");
            enServidor(() -> {
                ServerLevel l = Escenario.mundo();
                Vec3[] v = {c.add(-12, 0, 3), c.add(11, 0, -2), c.add(1, 0, -13)};
                String[] n = {"Ana", "Beto", "Caro"};
                for (int i = 0; i < 3; i++) {
                    ServerPlayer q = muneco(l, n[i], v[i]);
                    Kit.dar(q);
                    q.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 99999, 4, true, false));
                }
                l.getEntitiesOfClass(Campanero.class, new net.minecraft.world.phys.AABB(net.minecraft.core.BlockPos.containing(c)).inflate(90)).forEach(Entity::discard);
                Campanero.invocar(l, c, 0, false).forzarFase(1);
            });
        });
        long[] fin = {0};
        java.util.Set<String> vistos = new java.util.TreeSet<>();
        t.add("a pelear", 0, () -> fin[0] = System.currentTimeMillis() + 120000);
        t.waitFor("dos minutos contra cuatro", 140000, () -> {
            Campanero j = Escenario.jefe();
            if (j != null && j.ataqueActual() != null) {
                vistos.add(j.ataqueActual().id);
            }
            return System.currentTimeMillis() > fin[0];
        });
        t.shot2("varios");
        t.add("repartido", 300, () -> {
            Campanero j = Escenario.jefe();
            List<String> l = new ArrayList<>();
            int min = 999, max = 0;
            List<ServerPlayer> todos = new ArrayList<>(MUNECOS);
            todos.add(Escenario.yo());
            for (ServerPlayer q : todos) {
                int n = j.turnos().veces(q.getUUID());
                min = Math.min(min, n);
                max = Math.max(max, n);
                l.add(q.getGameProfile().getName() + "=" + n);
            }
            t.check(min >= 3 && max <= min * 2.2F + 1, "a los cuatro les toca parecido: " + l + " con " + vistos);
        });
        t.add("vida por persona", 300, () -> t.check(Escenario.jefe().personas() == 4, "cuenta a los cuatro para su vida: " + Escenario.jefe().personas()));
        for (String a : new String[] {"clavar", "pendulo", "requiem", "engranes", "estocada"}) {
            t.add("para la foto " + a, 7000, () -> Escenario.sv(j -> {
                j.conIA = false;
                j.targetSelector.removeAllGoals(g -> true);
                j.setTarget(null);
            }));
            t.add("lugar " + a, 400, () -> t.cmd("tp @a 0.5 -60 19.5 180 -8"));
            t.add("foto " + a, a.equals("pendulo") ? 2100 : a.equals("requiem") ? 2700 : a.equals("engranes") ? 2600 : 1250, () -> Escenario.sv(j -> j.empezar(j.buscarAtaque(a), Escenario.yo())));
            t.shot2("varios_" + a);
            t.add("sigue " + a, a.equals("pendulo") ? 1500 : 600, () -> {
            });
            t.shot2("varios_" + a + "_2");
        }
        // 4. un jefe cualquiera del Core, sin nada propio para varios jugadores: también reparte
        com.axeliscore.combat.Jefe[] otro = {null};
        t.add("el Coloso", 1500, () -> enServidor(() -> {
            ServerLevel l = Escenario.mundo();
            l.getEntitiesOfClass(Campanero.class, new net.minecraft.world.phys.AABB(net.minecraft.core.BlockPos.containing(c)).inflate(90)).forEach(Entity::discard);
            Vec3[] v = {c.add(-7, 0, 2), c.add(7, 0, -1), c.add(1, 0, -8)};
            for (int i = 0; i < 3; i++) {
                MUNECOS.get(i).moveTo(v[i].x, v[i].y, v[i].z, 180, 0);
                MUNECOS.get(i).setHealth(20);
            }
            var e = net.minecraft.world.entity.EntityType.byString("axelis_core:coloso").map(x -> x.create(l)).orElse(null);
            if (e instanceof com.axeliscore.combat.Jefe j) {
                j.moveTo(c.x, c.y, c.z, 0, 0);
                j.dormir(false);
                l.addFreshEntity(j);
                otro[0] = j;
            }
            Escenario.yo().teleportTo(c.x, c.y, c.z + 8);
        }));
        t.add("contra el Coloso", 0, () -> fin[0] = System.currentTimeMillis() + 90000);
        t.waitFor("minuto y medio contra cuatro", 110000, () -> System.currentTimeMillis() > fin[0]);
        t.shot2("coloso");
        t.add("el Coloso reparte", 300, () -> {
            if (otro[0] == null) {
                t.log("sin Coloso (los ejemplos del Core están apagados)");
                return;
            }
            List<String> l = new ArrayList<>();
            int min = 999;
            List<ServerPlayer> todos = new ArrayList<>(MUNECOS);
            todos.add(Escenario.yo());
            for (ServerPlayer q : todos) {
                int n = otro[0].turnos().veces(q.getUUID());
                min = Math.min(min, n);
                l.add(q.getGameProfile().getName() + "=" + n);
            }
            t.check(min >= 2, "el Coloso, un jefe normal del Core, también ataca a los cuatro: " + l);
        });
        t.add("quitar al Coloso", 500, () -> enServidor(() -> {
            if (otro[0] != null) {
                otro[0].discard();
            }
        }));
        t.add("fin", 500, () -> enServidor(() -> quitar(Escenario.mundo())));
    }
}
