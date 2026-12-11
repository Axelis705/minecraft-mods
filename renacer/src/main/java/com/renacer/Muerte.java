package com.renacer;

import com.mojang.authlib.properties.Property;
import com.renacer.altar.AltarTile;
import com.renacer.altar.Ritual;
import com.renacer.cuerpo.CuerpoEntity;
import com.renacer.datos.Alma;
import com.renacer.datos.Almas;
import com.renacer.red.MsgAlmas;
import com.renacer.red.MsgDestello;
import com.renacer.red.MsgRitual;
import com.renacer.red.Red;
import com.renacer.reliquia.ReliquiaItem;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.ListNBT;
import net.minecraft.network.play.server.STitlePacket;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Todo lo que pasa en el servidor: al morir en survival el jugador queda como alma (espectador), su inventario se guarda, su experiencia
 * se pierde y su cuerpo con la reliquia se queda donde cayó; la misión de rescatarlo le sale a todos (o a quien toque); quien lleva la
 * reliquia a un Altar del Renacer lo hace renacer.
 */
public final class Muerte {
    private Muerte() {
    }

    /** Última posición segura de cada jugador (para dejar el cuerpo si cae al vacío). */
    private static final Map<UUID, Object[]> SEGURO = new HashMap<>();
    /** Cuántos segundos han pasado juntos dos jugadores (para el modo "cercanía"). */
    private static final Map<String, Float> JUNTOS = new HashMap<>();
    /** Para la prueba automática: también cuenta a los jugadores de mentira. */
    public static boolean pruebas;
    /** Cuántas revisiones seguidas falta el cuerpo de cada alma estando cargado su lugar (a la tercera se pone otro). */
    private static final Map<UUID, Integer> SIN_CUERPO = new HashMap<>();

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, Muerte::alMorir);
        MinecraftForge.EVENT_BUS.addListener(Muerte::alReaparecer);
        MinecraftForge.EVENT_BUS.addListener(Muerte::alEntrar);
        MinecraftForge.EVENT_BUS.addListener(Muerte::alSalir);
        MinecraftForge.EVENT_BUS.addListener(Muerte::alTick);
    }

    // ------------------------------------------------------------------ morir

    private static void alMorir(LivingDeathEvent e) {
        if (!(e.getEntityLiving() instanceof ServerPlayerEntity) || e.getEntityLiving() instanceof FakePlayer) {
            return;
        }
        morir((ServerPlayerEntity) e.getEntityLiving());
    }

    /** El jugador acaba de morir: se convierte en alma. Devuelve el alma (o null si no aplica: creativo, espectador, ya muerto). */
    public static Alma morir(ServerPlayerEntity p) {
        MinecraftServer s = p.getServer();
        if (s == null || p.isCreative() || p.isSpectator()) {
            return null;
        }
        Almas almas = Almas.get(s);
        if (almas.muerto(p.getUUID())) {
            return null;
        }
        ServerWorld w = p.getLevel();
        Alma a = new Alma(p.getUUID(), p.getScoreboardName());
        a.muerte = w.getGameTime();
        String[] piel = piel(p);
        a.piel = piel[0];
        a.firma = piel[1];
        // las reliquias de otros que traía se quedan junto a su cuerpo (no se pierde lo que llevaba rescatando)
        List<ItemStack> ajenas = new ArrayList<>();
        for (int i = 0; i < p.inventory.getContainerSize(); i++) {
            ItemStack st = p.inventory.getItem(i);
            if (ReliquiaItem.esReliquia(st)) {
                ajenas.add(st.copy());
                p.inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        // no pierde el inventario: se guarda y se le regresa al renacer
        a.inventario = p.inventory.save(new ListNBT());
        p.inventory.clearContent();
        // la experiencia sí se pierde (y no suelta bolitas)
        p.experienceLevel = 0;
        p.experienceProgress = 0F;
        p.totalExperience = 0;
        // dónde queda el cuerpo
        Object[] lugar = lugarDelCuerpo(p);
        ServerWorld cw = (ServerWorld) lugar[0];
        Vector3d v = (Vector3d) lugar[1];
        a.dim = cw.dimension().location().toString();
        a.x = v.x;
        a.y = v.y;
        a.z = v.z;
        CuerpoEntity c = CuerpoEntity.crear(cw, a.id, a.nombre, a.piel, v.x, v.y, v.z, p.yRot);
        cw.addFreshEntity(c);
        a.cuerpo = c.getUUID();
        for (ItemStack st : ajenas) {
            ItemEntity ie = new ItemEntity(cw, v.x, v.y + 0.6, v.z, st);
            ie.setDefaultPickUpDelay();
            cw.addFreshEntity(ie);
        }
        // a quién le toca la misión
        a.todos = true;
        if (Almas.CERCANIA.equals(almas.modo)) {
            ServerPlayerEntity amigo = companero(s, almas, p);
            if (amigo != null) {
                a.todos = false;
                a.asignados.add(amigo.getUUID());
                a.asignadosNombres.add(amigo.getScoreboardName());
            }
        } else if (Almas.MANUAL.equals(almas.modo)) {
            a.todos = false;
        }
        almas.almas.put(a.id, a);
        almas.setDirty();
        Renacer.LOGGER.info("RENACER_MUERTE {} en {} {} {} {} modo={} asignados={}", a.nombre, a.dim, (int) a.x, (int) a.y, (int) a.z, almas.modo,
                a.todos ? "todos" : String.join(",", a.asignadosNombres));
        // avisos
        cw.playSound(null, v.x, v.y, v.z, Registros.SONIDO_ALMA.get(), SoundCategory.PLAYERS, 2.0F, 1.0F);
        cw.playSound(null, v.x, v.y, v.z, SoundEvents.SOUL_ESCAPE, SoundCategory.PLAYERS, 1.5F, 0.6F);
        cw.playSound(null, v.x, v.y, v.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE, SoundCategory.PLAYERS, 1.0F, 0.7F);
        cw.sendParticles(ParticleTypes.SOUL, v.x, v.y + 0.5, v.z, 30, 0.6, 0.4, 0.6, 0.04);
        todos(s, new TranslationTextComponent("renacer.chat.murio", a.nombre, (int) a.x, (int) a.y, (int) a.z, dimNombre(a.dim))
                .withStyle(TextFormatting.DARK_AQUA));
        avisarMision(s, a, true);
        // todos aprenden la receta del Altar del Renacer (les sale el aviso de "receta nueva")
        for (ServerPlayerEntity o : s.getPlayerList().getPlayers()) {
            Logros.receta(o);
        }
        sync(s);
        return a;
    }

    /** Dónde dejar el cuerpo: en el suelo bajo donde murió, arriba de la lava, fuera de los bloques y, si cayó al vacío, donde pisó por última vez. */
    private static Object[] lugarDelCuerpo(ServerPlayerEntity p) {
        ServerWorld w = p.getLevel();
        // getX/Y/Z y no position(): los jugadores de mentira de Forge dicen estar en 0,0,0
        Vector3d v = new Vector3d(p.getX(), p.getY(), p.getZ());
        if (v.y < 1) {
            Object[] s = SEGURO.get(p.getUUID());
            if (s != null && p.getServer() != null) {
                ServerWorld sw = mundo(p.getServer(), (String) s[0]);
                if (sw != null) {
                    return new Object[] {sw, s[1]};
                }
            }
            BlockPos sp = w.getSharedSpawnPos();
            return new Object[] {w, new Vector3d(sp.getX() + 0.5, w.getHeight(net.minecraft.world.gen.Heightmap.Type.MOTION_BLOCKING, sp.getX(), sp.getZ()), sp.getZ() + 0.5)};
        }
        BlockPos b = new BlockPos(v);
        int i = 0;
        while (i < 64 && b.getY() < 255 && w.getFluidState(b).is(FluidTags.LAVA)) {
            b = b.above();
            i++;
        }
        while (i < 96 && b.getY() < 255 && !w.getBlockState(b).getCollisionShape(w, b).isEmpty()) {
            b = b.above();
            i++;
        }
        BlockPos s = b;
        int j = 0;
        while (j < 80 && s.getY() > 1 && w.getBlockState(s.below()).getCollisionShape(w, s.below()).isEmpty() && w.getFluidState(s.below()).isEmpty()) {
            s = s.below();
            j++;
        }
        if (j >= 80 || s.getY() <= 1) {
            Object[] g = SEGURO.get(p.getUUID());
            if (g != null && p.getServer() != null && w.dimension().location().toString().equals(g[0])) {
                return new Object[] {w, g[1]};
            }
            s = b;
        }
        double y = s.getY();
        BlockPos abajo = s.below();
        net.minecraft.util.math.shapes.VoxelShape forma = w.getBlockState(abajo).getCollisionShape(w, abajo);
        if (!forma.isEmpty()) {
            y = abajo.getY() + forma.max(net.minecraft.util.Direction.Axis.Y);
        }
        return new Object[] {w, new Vector3d(s.getX() + 0.5, y + 0.01, s.getZ() + 0.5)};
    }

    /** Quien más tiempo ha estado cerca de él últimamente (y sigue vivo y conectado). */
    private static ServerPlayerEntity companero(MinecraftServer s, Almas almas, ServerPlayerEntity muerto) {
        ServerPlayerEntity mejor = null;
        float max = 20F;
        for (ServerPlayerEntity o : s.getPlayerList().getPlayers()) {
            if (o == muerto || almas.muerto(o.getUUID()) || o.isSpectator()) {
                continue;
            }
            Float f = JUNTOS.get(par(muerto.getUUID(), o.getUUID()));
            if (f != null && f > max) {
                max = f;
                mejor = o;
            }
        }
        return mejor;
    }

    private static String par(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    /** La propiedad "textures" de su perfil (para que su cuerpo se vea con su piel aunque no esté conectado). */
    private static String[] piel(ServerPlayerEntity p) {
        for (Property pr : p.getGameProfile().getProperties().get("textures")) {
            return new String[] {pr.getValue(), pr.getSignature() == null ? "" : pr.getSignature()};
        }
        return new String[] {"", ""};
    }

    // ------------------------------------------------------------------ como alma

    private static void alReaparecer(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayerEntity) || e.isEndConquered()) {
            return;
        }
        ServerPlayerEntity p = (ServerPlayerEntity) e.getPlayer();
        Almas almas = Almas.get(p.getServer());
        Alma a = almas.de(p.getUUID());
        if (a == null || a.estado == Alma.PENDIENTE) {
            return;
        }
        hacerAlma(p, a, true);
    }

    /** Lo vuelve alma: espectador, junto a su cuerpo (si recién murió) y con su aviso. */
    private static void hacerAlma(ServerPlayerEntity p, Alma a, boolean irAlCuerpo) {
        p.setGameMode(GameType.SPECTATOR);
        Logros.dar(p, Logros.ALMA);
        if (irAlCuerpo) {
            ServerWorld w = mundo(p.getServer(), a.dim);
            if (w != null) {
                p.teleportTo(w, a.x, a.y + 1.6, a.z, p.yRot, 35F);
            }
        }
        titulo(p, new TranslationTextComponent("renacer.titulo.alma").withStyle(TextFormatting.AQUA),
                new TranslationTextComponent("renacer.titulo.alma2").withStyle(TextFormatting.GRAY));
        p.displayClientMessage(new TranslationTextComponent("renacer.chat.eres_alma").withStyle(TextFormatting.AQUA), false);
        Red.a(p, new MsgDestello(30, 0xFF7FE8FF));
    }

    private static void alEntrar(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayerEntity)) {
            return;
        }
        ServerPlayerEntity p = (ServerPlayerEntity) e.getPlayer();
        entrar(p);
        // la primera vez que entra: qué es Renacer y dónde ver cómo funciona (se guarda aunque muera)
        net.minecraft.nbt.CompoundNBT guardado = p.getPersistentData().getCompound(PlayerEntity.PERSISTED_NBT_TAG);
        if (!guardado.getBoolean("renacer_bienvenida")) {
            guardado.putBoolean("renacer_bienvenida", true);
            p.getPersistentData().put(PlayerEntity.PERSISTED_NBT_TAG, guardado);
            p.displayClientMessage(new TranslationTextComponent("renacer.chat.bienvenida").withStyle(TextFormatting.AQUA), false);
        }
    }

    /** Un jugador entra al servidor: si renació mientras no estaba, aparece en el altar; si sigue muerto, es alma. */
    public static void entrar(ServerPlayerEntity p) {
        Almas almas = Almas.get(p.getServer());
        Alma a = almas.de(p.getUUID());
        if (a != null) {
            if (a.estado == Alma.PENDIENTE) {
                // renació mientras no estaba: aparece en el altar
                ServerWorld w = mundo(p.getServer(), a.altarDim);
                BlockPos pos = a.altar;
                almas.almas.remove(a.id);
                almas.setDirty();
                if (w != null && pos != null) {
                    aplicarRenacer(p, w, sobre(pos), a);
                }
            } else if (p.isAlive() && !p.isSpectator() && !p.isCreative()) {
                hacerAlma(p, a, false);
            }
        }
        sync(p.getServer());
    }

    private static void alSalir(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getPlayer().getServer() != null) {
            SEGURO.remove(e.getPlayer().getUUID());
            if (e.getPlayer() instanceof ServerPlayerEntity) {
                terminarPelicula((ServerPlayerEntity) e.getPlayer(), null, null);
            }
        }
    }

    private static int reloj;

    private static void alTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer s = net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer();
        if (s == null || ++reloj % 20 != 0) {
            return;
        }
        Almas almas = Almas.get(s);
        List<ServerPlayerEntity> ps = s.getPlayerList().getPlayers();
        for (ServerPlayerEntity p : ps) {
            boolean muerto = almas.muerto(p.getUUID());
            if (muerto && p.isAlive() && !p.isSpectator() && !p.isCreative()) {
                // un alma no puede volver sola a survival (por ejemplo con /gamemode): solo renaciendo
                p.setGameMode(GameType.SPECTATOR);
            }
            if (!muerto && p.isAlive() && p.isOnGround() && !p.isSpectator() && !p.isInLava() && p.getY() > 1) {
                SEGURO.put(p.getUUID(), new Object[] {p.getLevel().dimension().location().toString(), new Vector3d(p.getX(), p.getY(), p.getZ())});
            }
        }
        // cuánto tiempo pasan juntos (modo cercanía)
        for (int i = 0; i < ps.size(); i++) {
            for (int k = i + 1; k < ps.size(); k++) {
                ServerPlayerEntity a = ps.get(i), b = ps.get(k);
                if (a.level == b.level && !a.isSpectator() && !b.isSpectator() && a.distanceToSqr(b) < 24 * 24) {
                    JUNTOS.merge(par(a.getUUID(), b.getUUID()), 1F, Float::sum);
                }
            }
        }
        if (reloj % 1200 == 0) {
            JUNTOS.replaceAll((k, v) -> v * 0.95F);
            JUNTOS.values().removeIf(v -> v < 1F);
        }
        revisarCuerpos(s, almas);
        sync(s);
    }

    /**
     * Si el cuerpo de alguien que todavía tiene su reliquia desapareció (un comando o un mod que borra entidades) y su lugar está cargado,
     * a los 3 segundos se pone otro ahí mismo: si no, su reliquia se perdería.
     */
    public static void revisarCuerpos(MinecraftServer s, Almas almas) {
        SIN_CUERPO.keySet().removeIf(id -> {
            Alma a = almas.de(id);
            return a == null || a.estado != Alma.CUERPO;
        });
        for (Alma a : almas.almas.values()) {
            if (a.estado != Alma.CUERPO) {
                continue;
            }
            ServerWorld w = mundo(s, a.dim);
            BlockPos b = new BlockPos(a.x, a.y, a.z);
            if (w == null || !w.isLoaded(b)) {
                SIN_CUERPO.remove(a.id);
                continue;
            }
            Entity c = a.cuerpo == null ? null : w.getEntity(a.cuerpo);
            if (c instanceof CuerpoEntity && c.isAlive()) {
                SIN_CUERPO.remove(a.id);
                continue;
            }
            if (SIN_CUERPO.merge(a.id, 1, Integer::sum) < 3) {
                continue;
            }
            SIN_CUERPO.remove(a.id);
            CuerpoEntity nuevo = CuerpoEntity.crear(w, a.id, a.nombre, a.piel, a.x, a.y, a.z, 0F);
            w.addFreshEntity(nuevo);
            a.cuerpo = nuevo.getUUID();
            almas.setDirty();
            w.sendParticles(ParticleTypes.SOUL, a.x, a.y + 0.6, a.z, 20, 0.4, 0.4, 0.4, 0.03);
            Renacer.LOGGER.info("RENACER_CUERPO_NUEVO el cuerpo de {} se habia perdido: se puso otro en {} {} {}", a.nombre, (int) a.x, (int) a.y, (int) a.z);
        }
    }

    // ------------------------------------------------------------------ la reliquia

    /** Alguien le saca la reliquia al cuerpo. */
    public static void sacarReliquia(ServerPlayerEntity p, CuerpoEntity c) {
        MinecraftServer s = p.getServer();
        Almas almas = Almas.get(s);
        UUID d = c.dueno();
        Alma a = d == null ? null : almas.de(d);
        if (a == null || a.estado != Alma.CUERPO) {
            c.ponerReliquia(false);
            return;
        }
        ItemStack r = ReliquiaItem.crear(a.id, a.nombre);
        if (!p.inventory.add(r)) {
            p.drop(r, false);
        }
        c.ponerReliquia(false);
        a.estado = Alma.LLEVADA;
        reliquiaCon(almas, a, p);
        almas.setDirty();
        ServerWorld w = p.getLevel();
        w.playSound(null, c.getX(), c.getY(), c.getZ(), SoundEvents.SOUL_ESCAPE, SoundCategory.PLAYERS, 1.5F, 1.2F);
        w.playSound(null, c.getX(), c.getY(), c.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundCategory.PLAYERS, 1.0F, 1.4F);
        w.sendParticles(ParticleTypes.SOUL, c.getX(), c.getY() + 0.6, c.getZ(), 24, 0.4, 0.4, 0.4, 0.05);
        w.sendParticles(ParticleTypes.END_ROD, c.getX(), c.getY() + 0.8, c.getZ(), 12, 0.2, 0.3, 0.2, 0.05);
        Renacer.LOGGER.info("RENACER_RELIQUIA {} recogio la de {}", p.getScoreboardName(), a.nombre);
        Logros.dar(p, Logros.RELIQUIA);
        todos(s, new TranslationTextComponent("renacer.chat.recogio", p.getScoreboardName(), a.nombre).withStyle(TextFormatting.AQUA));
        titulo(p, new TranslationTextComponent("renacer.titulo.reliquia", a.nombre).withStyle(TextFormatting.AQUA),
                new TranslationTextComponent("renacer.titulo.reliquia2").withStyle(TextFormatting.GRAY));
        ServerPlayerEntity muerto = s.getPlayerList().getPlayer(a.id);
        if (muerto != null) {
            muerto.displayClientMessage(new TranslationTextComponent("renacer.chat.tu_reliquia", p.getScoreboardName()).withStyle(TextFormatting.AQUA), false);
        }
        sync(s);
    }

    /** La reliquia va en el inventario de alguien. */
    public static void reliquiaCon(Almas almas, Alma a, PlayerEntity p) {
        if (a.estado == Alma.RITUAL || a.estado == Alma.PENDIENTE) {
            return;
        }
        a.estado = Alma.LLEVADA;
        a.portador = p.getUUID();
        a.portadorNombre = p.getScoreboardName();
        a.visto = p.level.getGameTime();
        a.rdim = p.level.dimension().location().toString();
        a.rx = p.getX();
        a.ry = p.getY();
        a.rz = p.getZ();
        almas.setDirty();
    }

    /**
     * Quién trae la reliquia de verdad ahora mismo: un jugador conectado en cuyo inventario se vio hace menos de 3 segundos (la reliquia se
     * reporta cada segundo). Si la dejó en un cofre, un marco o algo así, ya nadie la trae: null.
     */
    public static ServerPlayerEntity laTrae(MinecraftServer s, Alma a) {
        if (a.estado != Alma.LLEVADA || a.portador == null) {
            return null;
        }
        ServerPlayerEntity q = s.getPlayerList().getPlayer(a.portador);
        return q != null && Math.abs(q.level.getGameTime() - a.visto) <= 60 ? q : null;
    }

    /** La reliquia quedó tirada en el suelo. */
    public static void reliquiaEnSuelo(Almas almas, Alma a, ItemEntity e) {
        if (a.estado == Alma.RITUAL || a.estado == Alma.PENDIENTE) {
            return;
        }
        a.estado = Alma.LLEVADA;
        a.portador = null;
        a.portadorNombre = "";
        a.rdim = e.level.dimension().location().toString();
        a.rx = e.getX();
        a.ry = e.getY();
        a.rz = e.getZ();
        almas.setDirty();
    }

    /** La reliquia se perdió (cayó al vacío): regresa a su cuerpo, donde murió. */
    public static void regresarAlCuerpo(MinecraftServer s, Almas almas, Alma a) {
        ServerWorld w = mundo(s, a.dim);
        if (w == null) {
            return;
        }
        Entity e = a.cuerpo == null ? null : w.getEntity(a.cuerpo);
        if (e instanceof CuerpoEntity) {
            ((CuerpoEntity) e).ponerReliquia(true);
        } else {
            CuerpoEntity c = CuerpoEntity.crear(w, a.id, a.nombre, a.piel, a.x, a.y, a.z, 0F);
            w.addFreshEntity(c);
            a.cuerpo = c.getUUID();
        }
        a.estado = Alma.CUERPO;
        a.portador = null;
        a.portadorNombre = "";
        almas.setDirty();
        Renacer.LOGGER.info("RENACER_REGRESO la reliquia de {} regreso a su cuerpo", a.nombre);
        todos(s, new TranslationTextComponent("renacer.chat.regreso", a.nombre).withStyle(TextFormatting.GRAY));
        sync(s);
    }

    // ------------------------------------------------------------------ el altar

    /** Alguien pone una reliquia en el altar: empieza el ritual. */
    public static void usarAltar(ServerPlayerEntity p, AltarTile altar, ItemStack st) {
        MinecraftServer s = p.getServer();
        Almas almas = Almas.get(s);
        UUID d = ReliquiaItem.dueno(st);
        Alma a = d == null ? null : almas.de(d);
        if (a == null || a.estado == Alma.PENDIENTE) {
            p.displayClientMessage(new TranslationTextComponent("renacer.altar.vacia"), true);
            st.shrink(1);
            return;
        }
        if (a.estado == Alma.RITUAL) {
            p.displayClientMessage(new TranslationTextComponent("renacer.altar.ocupado"), true);
            return;
        }
        if (!hayEspacio(altar)) {
            p.displayClientMessage(new TranslationTextComponent("renacer.altar.espacio"), true);
            return;
        }
        st.shrink(1);
        empezarRitual(p, altar, a, new TranslationTextComponent("renacer.chat.ritual", p.getScoreboardName(), a.nombre), false);
        Logros.dar(p, Logros.SALVADOR);
        Renacer.LOGGER.info("RENACER_RITUAL {} pone la reliquia de {} en {} {} {}", p.getScoreboardName(), a.nombre, altar.getBlockPos().getX(),
                altar.getBlockPos().getY(), altar.getBlockPos().getZ());
    }

    /** ¿Hay lugar sobre el altar? (ahí aparece el que renace). */
    private static boolean hayEspacio(AltarTile altar) {
        World w = altar.getLevel();
        BlockPos pos = altar.getBlockPos();
        for (int i = 1; i <= 2; i++) {
            BlockPos q = pos.above(i);
            if (w == null || !w.getBlockState(q).getCollisionShape(w, q).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Empieza el ritual de {@code a} en el altar: lo trajo {@code p} (con su reliquia o, si {@code comprada}, comprando su alma). */
    private static void empezarRitual(ServerPlayerEntity p, AltarTile altar, Alma a, TranslationTextComponent aviso, boolean comprada) {
        MinecraftServer s = p.getServer();
        Almas almas = Almas.get(s);
        World w = altar.getLevel();
        BlockPos pos = altar.getBlockPos();
        a.estado = Alma.RITUAL;
        a.altarDim = w.dimension().location().toString();
        a.altar = pos;
        a.portador = null;
        a.portadorNombre = p.getScoreboardName();
        almas.setDirty();
        altar.empezar(a.id, a.nombre, a.piel, false, comprada);
        todos(s, aviso.withStyle(TextFormatting.LIGHT_PURPLE));
        // el alma va al altar a ver su ritual
        ServerPlayerEntity muerto = s.getPlayerList().getPlayer(a.id);
        if (muerto != null && muerto.isSpectator() && w instanceof ServerWorld) {
            muerto.setCamera(muerto);
            muerto.teleportTo((ServerWorld) w, pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 5.0, 180F, 20F);
            Red.a(muerto, new MsgRitual(pos, altar.inicio));
            titulo(muerto, new TranslationTextComponent("renacer.titulo.ritual").withStyle(TextFormatting.LIGHT_PURPLE),
                    new TranslationTextComponent("renacer.titulo.ritual2", p.getScoreboardName()).withStyle(TextFormatting.GRAY));
        }
        sync(s);
    }

    // ------------------------------------------------------------------ comprar un alma (por si murió muy lejos)

    /** Cuánto se acerca uno al altar para comprar (bloques). */
    public static final double CERCA_ALTAR = 8;

    /**
     * Comprar un alma: {@code p}, junto a un Altar del Renacer, paga el precio (tótems de la inmortalidad y, si se puso, niveles de
     * experiencia) y el alma de {@code id} empieza su ritual ahí mismo, sin que nadie vaya por su reliquia. Su reliquia se va de donde
     * estaba (el cuerpo se queda sin ella). Devuelve "ok" o por qué no se pudo (y se lo dice al jugador).
     */
    public static String comprar(ServerPlayerEntity p, UUID id, BlockPos pos) {
        MinecraftServer s = p.getServer();
        Almas almas = Almas.get(s);
        Alma a = id == null ? null : almas.de(id);
        String no = puedeComprar(p, almas, a, pos);
        if (!"ok".equals(no)) {
            TranslationTextComponent m;
            switch (no) {
                case "la_trae":
                    m = new TranslationTextComponent("renacer.compra.la_trae", a.portadorNombre, a.nombre);
                    break;
                case "ritual":
                    m = new TranslationTextComponent("renacer.compra.ritual", a.nombre);
                    break;
                case "totems":
                case "niveles":
                    m = new TranslationTextComponent("renacer.compra.falta", precio(almas.precioTotems, almas.precioNiveles));
                    break;
                case "ocupado":
                    m = new TranslationTextComponent("renacer.altar.ocupado");
                    break;
                case "espacio":
                    m = new TranslationTextComponent("renacer.altar.espacio");
                    break;
                default:
                    m = new TranslationTextComponent("renacer.compra." + no);
                    break;
            }
            p.displayClientMessage(m.withStyle(TextFormatting.RED), true);
            Renacer.LOGGER.info("RENACER_COMPRA_NO {} {} ({})", p.getScoreboardName(), a == null ? "?" : a.nombre, no);
            return no;
        }
        AltarTile altar = (AltarTile) p.level.getBlockEntity(pos);
        // paga: los tótems (primero los de las manos) y los niveles; en creativo no paga
        if (!p.isCreative()) {
            quitarTotems(p, almas.precioTotems);
            if (almas.precioNiveles > 0) {
                p.giveExperienceLevels(-almas.precioNiveles);
            }
        }
        // el tótem se rompe como cuando te salva de morir (lo ven todos los que estén cerca; a él le sale en la pantalla)
        p.level.broadcastEntityEvent(p, (byte) 35);
        // su reliquia se va de donde estaba
        ServerWorld cw = mundo(s, a.dim);
        if (a.estado == Alma.CUERPO) {
            Entity c = cw == null || a.cuerpo == null ? null : cw.getEntity(a.cuerpo);
            if (c instanceof CuerpoEntity) {
                ((CuerpoEntity) c).ponerReliquia(false);
                cw.sendParticles(ParticleTypes.SOUL, c.getX(), c.getY() + 0.6, c.getZ(), 30, 0.3, 0.6, 0.3, 0.06);
                cw.sendParticles(ParticleTypes.END_ROD, c.getX(), c.getY() + 0.8, c.getZ(), 16, 0.15, 1.2, 0.15, 0.08);
                cw.playSound(null, c.getX(), c.getY(), c.getZ(), SoundEvents.SOUL_ESCAPE, SoundCategory.PLAYERS, 1.5F, 0.8F);
            }
        } else if (a.estado == Alma.LLEVADA && a.rdim != null) {
            // tirada en el suelo (o en el inventario de alguien que no está): si está cargada, se deshace; si no, se deshace sola al renacer
            ServerWorld rw = mundo(s, a.rdim);
            if (rw != null) {
                net.minecraft.util.math.AxisAlignedBB caja = new net.minecraft.util.math.AxisAlignedBB(a.rx - 3, a.ry - 3, a.rz - 3, a.rx + 3, a.ry + 3, a.rz + 3);
                for (ItemEntity ie : rw.getEntitiesOfClass(ItemEntity.class, caja,
                        e -> ReliquiaItem.esReliquia(e.getItem()) && a.id.equals(ReliquiaItem.dueno(e.getItem())))) {
                    rw.sendParticles(ParticleTypes.SOUL, ie.getX(), ie.getY() + 0.3, ie.getZ(), 20, 0.2, 0.4, 0.2, 0.05);
                    ie.remove();
                }
            }
        }
        // el alma llega al altar
        ServerWorld w = p.getLevel();
        w.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 60, 0.3, 0.5, 0.3, 0.5);
        w.playSound(null, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, Registros.SONIDO_ALMA.get(), SoundCategory.PLAYERS, 1.5F, 1.2F);
        Renacer.LOGGER.info("RENACER_COMPRA {} compra el alma de {} en {} {} {} ({} totems, {} niveles)", p.getScoreboardName(), a.nombre, pos.getX(),
                pos.getY(), pos.getZ(), p.isCreative() ? 0 : almas.precioTotems, p.isCreative() ? 0 : almas.precioNiveles);
        empezarRitual(p, altar, a, new TranslationTextComponent("renacer.chat.compro", p.getScoreboardName(), a.nombre,
                precio(almas.precioTotems, almas.precioNiveles)), true);
        Logros.dar(p, Logros.TRATO);
        Logros.dar(p, Logros.SALVADOR);
        return "ok";
    }

    /** Si {@code p} puede comprar el alma {@code a} en el altar de {@code pos}: "ok" o por qué no. */
    private static String puedeComprar(ServerPlayerEntity p, Almas almas, Alma a, BlockPos pos) {
        if (!almas.comprar) {
            return "apagado";
        }
        if (!p.isAlive() || p.isSpectator() || almas.muerto(p.getUUID())) {
            return "alma";
        }
        if (a == null || a.estado == Alma.PENDIENTE || a.id.equals(p.getUUID())) {
            return "nadie";
        }
        if (a.estado == Alma.RITUAL) {
            return "ritual";
        }
        ServerPlayerEntity trae = laTrae(p.getServer(), a);
        if (trae != null) {
            return trae == p ? "la_tienes" : "la_trae";
        }
        if (pos == null || !(p.level.getBlockEntity(pos) instanceof AltarTile)
                || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > CERCA_ALTAR * CERCA_ALTAR) {
            return "lejos";
        }
        AltarTile altar = (AltarTile) p.level.getBlockEntity(pos);
        if (altar.enRitual()) {
            return "ocupado";
        }
        if (!hayEspacio(altar)) {
            return "espacio";
        }
        if (!p.isCreative()) {
            if (p.inventory.countItem(Items.TOTEM_OF_UNDYING) < almas.precioTotems) {
                return "totems";
            }
            if (p.experienceLevel < almas.precioNiveles) {
                return "niveles";
            }
        }
        return "ok";
    }

    /** Quita {@code n} tótems: primero el de la mano, luego el de la otra mano y luego los del inventario. */
    private static void quitarTotems(ServerPlayerEntity p, int n) {
        int falta = n;
        ItemStack[] manos = {p.getMainHandItem(), p.getOffhandItem()};
        for (ItemStack st : manos) {
            if (falta > 0 && st.getItem() == Items.TOTEM_OF_UNDYING) {
                int k = Math.min(falta, st.getCount());
                st.shrink(k);
                falta -= k;
            }
        }
        for (int i = 0; i < p.inventory.getContainerSize() && falta > 0; i++) {
            ItemStack st = p.inventory.getItem(i);
            if (st.getItem() == Items.TOTEM_OF_UNDYING) {
                int k = Math.min(falta, st.getCount());
                st.shrink(k);
                falta -= k;
            }
        }
        p.inventory.setChanged();
    }

    /** El precio en palabras: "1 tótem", "2 tótems y 10 niveles", "gratis". */
    public static ITextComponent precio(int totems, int niveles) {
        ITextComponent t = totems <= 0 ? null
                : totems == 1 ? new TranslationTextComponent("renacer.precio.totem") : new TranslationTextComponent("renacer.precio.totems", totems);
        ITextComponent n = niveles <= 0 ? null
                : niveles == 1 ? new TranslationTextComponent("renacer.precio.nivel") : new TranslationTextComponent("renacer.precio.niveles", niveles);
        if (t == null && n == null) {
            return new TranslationTextComponent("renacer.precio.gratis");
        }
        if (t == null) {
            return n;
        }
        return n == null ? t : new TranslationTextComponent("renacer.precio.y", t, n);
    }

    /** Se rompió el altar antes de renacer: la reliquia cae ahí mismo. */
    public static void ritualInterrumpido(ServerWorld w, BlockPos pos, UUID dueno) {
        Almas almas = Almas.get(w.getServer());
        Alma a = dueno == null ? null : almas.de(dueno);
        if (a == null || a.estado != Alma.RITUAL) {
            return;
        }
        a.estado = Alma.LLEVADA;
        ItemEntity ie = new ItemEntity(w, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ReliquiaItem.crear(a.id, a.nombre));
        w.addFreshEntity(ie);
        reliquiaEnSuelo(almas, a, ie);
        todos(w.getServer(), new TranslationTextComponent("renacer.chat.interrumpido", a.nombre).withStyle(TextFormatting.RED));
        sync(w.getServer());
    }

    /** ¡Renace! (lo llama el altar en el momento justo del ritual). */
    public static void renacer(ServerWorld w, BlockPos altar, UUID dueno) {
        MinecraftServer s = w.getServer();
        Almas almas = Almas.get(s);
        Alma a = dueno == null ? null : almas.de(dueno);
        if (a == null) {
            return;
        }
        // su cuerpo se deshace en almas
        ServerWorld cw = mundo(s, a.dim);
        Entity c = cw == null || a.cuerpo == null ? null : cw.getEntity(a.cuerpo);
        if (c instanceof CuerpoEntity) {
            ((CuerpoEntity) c).deshacerse();
        }
        ServerPlayerEntity p = s.getPlayerList().getPlayer(dueno);
        if (p != null && !(p instanceof FakePlayer)) {
            almas.almas.remove(dueno);
            aplicarRenacer(p, w, sobre(altar), a);
        } else if (Herramientas.DEMO.equals(dueno)) {
            // el alma de prueba (/renacer probar cuerpo) no es nadie: se olvida
            almas.almas.remove(dueno);
        } else {
            a.estado = Alma.PENDIENTE;
            a.altarDim = w.dimension().location().toString();
            a.altar = altar;
        }
        almas.setDirty();
        Renacer.LOGGER.info("RENACER_RENACE {} en {} {} {} ({})", a.nombre, altar.getX(), altar.getY(), altar.getZ(), p != null ? "conectado" : "al entrar");
        todos(s, new TranslationTextComponent("renacer.chat.renacio", a.nombre).withStyle(TextFormatting.GOLD, TextFormatting.BOLD));
        for (ServerPlayerEntity o : w.players()) {
            if (o != p && o.distanceToSqr(altar.getX() + 0.5, altar.getY(), altar.getZ() + 0.5) < 48 * 48) {
                titulo(o, new TranslationTextComponent("renacer.titulo.renacio", a.nombre).withStyle(TextFormatting.GOLD), new TranslationTextComponent(""));
            }
        }
        sync(s);
    }

    /** Lo que le pasa al jugador al renacer: aparece sobre el altar con su inventario, media vida y un respiro. */
    private static Vector3d sobre(BlockPos altar) {
        return new Vector3d(altar.getX() + 0.5, altar.getY() + 0.95, altar.getZ() + 0.5);
    }

    private static void aplicarRenacer(ServerPlayerEntity p, ServerWorld w, Vector3d donde, Alma a) {
        p.setCamera(p);
        Logros.dar(p, Logros.RENACIDO);
        if (p instanceof FakePlayer) {
            p.moveTo(donde.x, donde.y, donde.z, p.yRot, 0F);
        } else {
            p.teleportTo(w, donde.x, donde.y, donde.z, p.yRot, 0F);
        }
        GameType modo = p.getServer().getDefaultGameType();
        p.setGameMode(modo == GameType.ADVENTURE ? GameType.ADVENTURE : GameType.SURVIVAL);
        p.inventory.clearContent();
        p.inventory.load(a.inventario);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth() * 0.5F);
        p.fallDistance = 0F;
        p.addEffect(new EffectInstance(Effects.REGENERATION, 200, 1));
        p.addEffect(new EffectInstance(Effects.DAMAGE_RESISTANCE, 100, 3));
        p.addEffect(new EffectInstance(Effects.SLOW_FALLING, 80, 0, false, false));
        p.addEffect(new EffectInstance(Effects.GLOWING, 100, 0, false, false));
        Red.a(p, new MsgDestello(40, 0xFFFFFFFF));
        titulo(p, new TranslationTextComponent("renacer.titulo.renaciste").withStyle(TextFormatting.GOLD),
                a.portadorNombre.isEmpty() ? new TranslationTextComponent("")
                        : new TranslationTextComponent("renacer.titulo.renaciste2", a.portadorNombre).withStyle(TextFormatting.GRAY));
    }

    /** El ritual de muestra (/renacer probar) llegó al final: un aviso (y si lo veía como película, aparece sobre el altar). */
    public static void renacerDemo(ServerWorld w, BlockPos altar, UUID dueno, String nombre) {
        Renacer.LOGGER.info("RENACER_DEMO fin en {} {} {}", altar.getX(), altar.getY(), altar.getZ());
        ServerPlayerEntity p = dueno == null ? null : w.getServer().getPlayerList().getPlayer(dueno);
        if (p != null) {
            if (PELICULAS.containsKey(p.getUUID())) {
                terminarPelicula(p, w, altar);
            } else {
                p.displayClientMessage(new TranslationTextComponent("renacer.chat.demo_fin").withStyle(TextFormatting.GOLD), true);
            }
        }
    }

    // ------------------------------------------------------------------ Registro de almas (lo que piden los jugadores)

    /** Cuándo pidió ayuda cada alma por última vez (para que no llene el chat). */
    private static final Map<UUID, Long> AYUDA = new HashMap<>();

    /** Lo que pide un jugador desde el Registro de almas. */
    public static void accion(ServerPlayerEntity p, int accion, UUID id) {
        MinecraftServer s = p.getServer();
        Almas almas = Almas.get(s);
        Alma a = id == null ? null : almas.de(id);
        if (a == null || a.estado == Alma.PENDIENTE) {
            return;
        }
        boolean soyYo = a.id.equals(p.getUUID());
        switch (accion) {
            case com.renacer.red.MsgAccion.TOMAR:
                if (soyYo || a.todos || a.asignados.contains(p.getUUID()) || almas.de(p.getUUID()) != null) {
                    return;
                }
                a.asignados.add(p.getUUID());
                a.asignadosNombres.add(p.getScoreboardName());
                almas.setDirty();
                Renacer.LOGGER.info("RENACER_ACCION {} toma la mision de {}", p.getScoreboardName(), a.nombre);
                p.displayClientMessage(new TranslationTextComponent("renacer.accion.tomaste", a.nombre).withStyle(TextFormatting.GOLD), false);
                ServerPlayerEntity muerto = s.getPlayerList().getPlayer(a.id);
                if (muerto != null) {
                    muerto.displayClientMessage(new TranslationTextComponent("renacer.accion.tomo", p.getScoreboardName()).withStyle(TextFormatting.AQUA), false);
                }
                titulo(p, new TranslationTextComponent("renacer.titulo.mision").withStyle(TextFormatting.AQUA),
                        new TranslationTextComponent("renacer.titulo.mision2", a.nombre).withStyle(TextFormatting.GRAY));
                break;
            case com.renacer.red.MsgAccion.TODOS:
                if (a.todos) {
                    return;
                }
                asignar(s, a, java.util.Collections.emptyList(), true);
                Renacer.LOGGER.info("RENACER_ACCION {} da a todos la mision de {}", p.getScoreboardName(), a.nombre);
                break;
            case com.renacer.red.MsgAccion.AYUDA:
                if (!soyYo) {
                    return;
                }
                long ahora = p.getLevel().getGameTime();
                Long antes = AYUDA.get(a.id);
                if (antes != null && ahora - antes < 600 && ahora >= antes) {
                    p.displayClientMessage(new TranslationTextComponent("renacer.accion.espera").withStyle(TextFormatting.GRAY), true);
                    return;
                }
                AYUDA.put(a.id, ahora);
                double x = a.estado == Alma.CUERPO ? a.x : a.rx, y = a.estado == Alma.CUERPO ? a.y : a.ry, z = a.estado == Alma.CUERPO ? a.z : a.rz;
                String dim = a.estado == Alma.CUERPO || a.rdim == null ? a.dim : a.rdim;
                todos(s, new TranslationTextComponent("renacer.accion.ayuda", a.nombre, (int) x, (int) y, (int) z, dimNombre(dim))
                        .withStyle(TextFormatting.LIGHT_PURPLE));
                for (ServerPlayerEntity o : s.getPlayerList().getPlayers()) {
                    if (o != p && (a.todos || a.asignados.contains(o.getUUID()))) {
                        o.playNotifySound(Registros.SONIDO_ALMA.get(), SoundCategory.PLAYERS, 0.8F, 1.2F);
                    }
                }
                Renacer.LOGGER.info("RENACER_ACCION {} pide ayuda", a.nombre);
                break;
            default:
                return;
        }
        sync(s);
    }

    // ------------------------------------------------------------------ /renacer probar pelicula

    /** Quiénes están viendo el ritual de muestra como si fueran el alma (y en qué modo de juego estaban). */
    private static final Map<UUID, GameType> PELICULAS = new HashMap<>();

    /** El jugador ve el ritual de muestra como lo vería el que renace: queda de espectador y su cámara da vueltas al altar. */
    public static void empezarPelicula(ServerPlayerEntity p, AltarTile altar) {
        if (!PELICULAS.containsKey(p.getUUID())) {
            PELICULAS.put(p.getUUID(), p.gameMode.getGameModeForPlayer());
        }
        BlockPos pos = altar.getBlockPos();
        p.setGameMode(GameType.SPECTATOR);
        p.teleportTo(p.getLevel(), pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 5.0, 180F, 20F);
        Red.a(p, new MsgDestello(30, 0xE0204060));
        Red.a(p, new MsgRitual(pos, altar.inicio));
        titulo(p, new TranslationTextComponent("renacer.titulo.ritual").withStyle(TextFormatting.LIGHT_PURPLE),
                new TranslationTextComponent("renacer.titulo.pelicula").withStyle(TextFormatting.GRAY));
    }

    /** Termina la película: vuelve a su modo de juego; si se da el altar, aparece sobre él con el destello, como al renacer de verdad. */
    public static void terminarPelicula(ServerPlayerEntity p, ServerWorld w, BlockPos altar) {
        GameType antes = PELICULAS.remove(p.getUUID());
        if (antes == null) {
            return;
        }
        p.setCamera(p);
        if (altar != null && w != null) {
            Vector3d v = sobre(altar);
            p.teleportTo(w, v.x, v.y, v.z, p.yRot, 0F);
        }
        p.setGameMode(antes == GameType.NOT_SET ? GameType.SURVIVAL : antes);
        p.fallDistance = 0F;
        if (altar != null) {
            p.addEffect(new EffectInstance(Effects.SLOW_FALLING, 60, 0, false, false));
            Red.a(p, new MsgDestello(40, 0xFFFFFFFF));
            titulo(p, new TranslationTextComponent("renacer.titulo.renaciste").withStyle(TextFormatting.GOLD),
                    new TranslationTextComponent("renacer.titulo.demo").withStyle(TextFormatting.GRAY));
        }
        Renacer.LOGGER.info("RENACER_PELICULA fin {} modo={}", p.getScoreboardName(), p.gameMode.getGameModeForPlayer());
    }

    /** Si el altar de una película se rompe o el jugador se va, que no se quede de espectador. */
    public static void cortarPelicula(MinecraftServer s, UUID quien) {
        ServerPlayerEntity p = quien == null || s == null ? null : s.getPlayerList().getPlayer(quien);
        if (p != null) {
            terminarPelicula(p, null, null);
        }
    }

    // ------------------------------------------------------------------ misiones

    /** Da la misión de rescatar a {@code a}: a todos (lista vacía y todos=true) o a ciertos jugadores. */
    public static void asignar(MinecraftServer s, Alma a, Collection<ServerPlayerEntity> quienes, boolean todos) {
        Almas almas = Almas.get(s);
        a.asignados.clear();
        a.asignadosNombres.clear();
        a.todos = todos;
        if (!todos) {
            for (ServerPlayerEntity q : quienes) {
                if (!q.getUUID().equals(a.id)) {
                    a.asignados.add(q.getUUID());
                    a.asignadosNombres.add(q.getScoreboardName());
                }
            }
        }
        almas.setDirty();
        Renacer.LOGGER.info("RENACER_MISION {} -> {}", a.nombre, a.todos ? "todos" : String.join(",", a.asignadosNombres));
        avisarMision(s, a, false);
        sync(s);
    }

    private static void avisarMision(MinecraftServer s, Alma a, boolean alMorir) {
        for (ServerPlayerEntity o : s.getPlayerList().getPlayers()) {
            if (o.getUUID().equals(a.id)) {
                continue;
            }
            if (a.asignadoA(o.getUUID())) {
                titulo(o, new TranslationTextComponent("renacer.titulo.mision").withStyle(TextFormatting.AQUA),
                        new TranslationTextComponent("renacer.titulo.mision2", a.nombre).withStyle(TextFormatting.GRAY));
                o.playNotifySound(SoundEvents.ELDER_GUARDIAN_CURSE, SoundCategory.PLAYERS, 0.35F, 1.4F);
            }
        }
        if (!a.todos) {
            ITextComponent txt = a.asignadosNombres.isEmpty()
                    ? new TranslationTextComponent("renacer.chat.mision_nadie", a.nombre, a.nombre)
                    : new TranslationTextComponent("renacer.chat.mision_a", a.nombre, String.join(", ", a.asignadosNombres));
            todos(s, ((TranslationTextComponent) txt).withStyle(TextFormatting.AQUA));
        } else if (!alMorir) {
            todos(s, new TranslationTextComponent("renacer.chat.mision_todos", a.nombre).withStyle(TextFormatting.AQUA));
        }
    }

    /** Revive a alguien al instante (comando de los administradores): aparece donde está su cuerpo o su reliquia. */
    public static boolean revivirYa(MinecraftServer s, Alma a) {
        Almas almas = Almas.get(s);
        ServerPlayerEntity p = s.getPlayerList().getPlayer(a.id);
        if (p == null) {
            return false;
        }
        ServerWorld w = mundo(s, a.estado == Alma.CUERPO || a.rdim == null ? a.dim : a.rdim);
        if (w == null) {
            w = s.overworld();
        }
        Vector3d pos = a.estado == Alma.CUERPO || a.rdim == null ? new Vector3d(a.x, a.y, a.z) : new Vector3d(a.rx, a.ry, a.rz);
        ServerWorld cw = mundo(s, a.dim);
        Entity c = cw == null || a.cuerpo == null ? null : cw.getEntity(a.cuerpo);
        if (c instanceof CuerpoEntity) {
            ((CuerpoEntity) c).deshacerse();
        }
        almas.almas.remove(a.id);
        almas.setDirty();
        aplicarRenacer(p, w, pos, a);
        w.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 80, 0.4, 0.8, 0.4, 0.6);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TOTEM_USE, SoundCategory.PLAYERS, 1F, 1F);
        todos(s, new TranslationTextComponent("renacer.chat.renacio", a.nombre).withStyle(TextFormatting.GOLD, TextFormatting.BOLD));
        Renacer.LOGGER.info("RENACER_REVIVIR {}", a.nombre);
        sync(s);
        return true;
    }

    // ------------------------------------------------------------------ mandar a los clientes

    /** A cada jugador: las almas que vagan y cuáles misiones son suyas. */
    public static void sync(MinecraftServer s) {
        if (s == null) {
            return;
        }
        Almas almas = Almas.get(s);
        for (ServerPlayerEntity p : s.getPlayerList().getPlayers()) {
            List<MsgAlmas.Entrada> l = new ArrayList<>();
            for (Alma a : almas.almas.values()) {
                if (a.estado == Alma.PENDIENTE) {
                    continue;
                }
                MsgAlmas.Entrada e = new MsgAlmas.Entrada();
                e.id = a.id;
                e.nombre = a.nombre;
                e.estado = a.estado;
                if (a.estado == Alma.RITUAL && a.altar != null) {
                    e.dim = a.altarDim;
                    e.x = a.altar.getX() + 0.5;
                    e.y = a.altar.getY() + 1;
                    e.z = a.altar.getZ() + 0.5;
                } else if (a.estado == Alma.LLEVADA && a.rdim != null) {
                    ServerPlayerEntity q = laTrae(s, a);
                    if (q != null) {
                        e.dim = q.level.dimension().location().toString();
                        e.x = q.getX();
                        e.y = q.getY() + 1;
                        e.z = q.getZ();
                    } else {
                        e.dim = a.rdim;
                        e.x = a.rx;
                        e.y = a.ry;
                        e.z = a.rz;
                    }
                } else {
                    e.dim = a.dim;
                    e.x = a.x;
                    e.y = a.y;
                    e.z = a.z;
                }
                e.portador = laTrae(s, a) != null ? a.portadorNombre : "";
                e.mia = !a.id.equals(p.getUUID()) && a.asignadoA(p.getUUID());
                e.todos = a.todos;
                e.asignados = String.join(", ", a.asignadosNombres);
                l.add(e);
            }
            Red.a(p, new MsgAlmas(l, almas.modo).precio(almas.comprar, almas.precioTotems, almas.precioNiveles));
        }
    }

    // ------------------------------------------------------------------ ayudas

    public static ServerWorld mundo(MinecraftServer s, String dim) {
        if (dim == null || dim.isEmpty()) {
            return null;
        }
        return s.getLevel(RegistryKey.create(Registry.DIMENSION_REGISTRY, new ResourceLocation(dim)));
    }

    public static ITextComponent dimNombre(String dim) {
        String k = "renacer.dim." + dim.replace(':', '.');
        if (dim.equals("minecraft:overworld") || dim.equals("minecraft:the_nether") || dim.equals("minecraft:the_end")) {
            return new TranslationTextComponent(k);
        }
        return new net.minecraft.util.text.StringTextComponent(dim);
    }

    public static void todos(MinecraftServer s, ITextComponent t) {
        s.getPlayerList().broadcastMessage(t, ChatType.SYSTEM, Util.NIL_UUID);
    }

    public static void titulo(ServerPlayerEntity p, ITextComponent arriba, ITextComponent abajo) {
        if (p.connection == null) {
            return;
        }
        p.connection.send(new STitlePacket(8, 60, 20));
        p.connection.send(new STitlePacket(STitlePacket.Type.SUBTITLE, abajo));
        p.connection.send(new STitlePacket(STitlePacket.Type.TITLE, arriba));
    }

    /** Para que el ritual sepa en qué tiempo va (usado por la prueba). */
    public static int duracionRitual() {
        return Ritual.FIN;
    }
}
