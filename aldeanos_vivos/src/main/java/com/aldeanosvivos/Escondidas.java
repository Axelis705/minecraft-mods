package com.aldeanosvivos;

import com.aldeanosvivos.plat.Nbt;
import com.aldeanosvivos.plat.Plat;
import com.aldeanosvivos.plat.Tipos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Las escondidas de los niños aldeanos. Uno cuenta hasta diez tapándose los ojos contra una pared (con globitos: "1... 2... 3...") y
 * los demás corren a esconderse donde no los vea: detrás de las casas, entre las flores, junto a los árboles. Luego los busca; al que
 * encuentra se ríe y vuelve a la base. Tú también puedes jugar: agachado y con la mano vacía, clic derecho a un niño. Entonces tú
 * cuentas y tú buscas; si los encuentras a todos te regalan algo (la primera vez del día, una corona de flores).
 */
public final class Escondidas {
    /** Cuánto dura cada parte (en ticks; las pruebas los acortan). */
    public static int contar = 200, buscarNino = 1400, buscarJugador = 2400;
    /** Para las pruebas. */
    public static int empezados, encontradosTotal, terminados, ganados;
    /** El último niño encontrado y el último que dio un regalo (su número de entidad; para las fotos de la prueba). */
    public static volatile int ultimoEncontrado = -1, ultimoRegalo = -1;

    enum Fase { CONTANDO, BUSCANDO }

    static final class Escondido {
        final UUID id;
        BlockPos lugar;
        /** 0 = corre a esconderse, 1 = escondido, 2 = encontrado (vuelve a la base), 3 = en la base. */
        int estado;

        Escondido(UUID id, BlockPos lugar) {
            this.id = id;
            this.lugar = lugar;
        }
    }

    static final class Juego {
        final ServerLevel level;
        final BlockPos base;
        final Direction pared;
        final UUID buscador, jugador;
        /** El jugador que busca (se guarda el objeto: los jugadores de prueba no están en la lista de jugadores). */
        ServerPlayer jugadorObj;
        final List<Escondido> escondidos = new ArrayList<>();
        Fase fase = Fase.CONTANDO;
        final long inicio;
        long fin;
        int cuenta;
        Escondido objetivo;
        Vec3 paso;
        long pasoHasta;
        /** Recién encontró a alguien: hasta este tick se queda festejando (mirándolo), para que se lea su "¡Te encontré!". */
        long festejo;
        UUID festejado;

        Juego(ServerLevel level, BlockPos base, Direction pared, UUID buscador, UUID jugador) {
            this.level = level;
            this.base = base;
            this.pared = pared;
            this.buscador = buscador;
            this.jugador = jugador;
            this.inicio = level.getGameTime();
        }

        boolean conJugador() {
            return jugador != null;
        }

        int encontrados() {
            int n = 0;
            for (Escondido e : escondidos) {
                if (e.estado >= 2) {
                    n++;
                }
            }
            return n;
        }
    }

    private static final List<Juego> JUEGOS = new ArrayList<>();
    private static final Map<UUID, Juego> QUIEN = new HashMap<>();

    private Escondidas() {
    }

    static void limpiar() {
        JUEGOS.clear();
        QUIEN.clear();
    }

    public static boolean jugando(Entity e) {
        return QUIEN.containsKey(e.getUUID());
    }

    /** ¿Está escondido ahorita (en un juego, todavía sin que lo encuentren)? */
    public static boolean escondido(Entity e) {
        Juego j = QUIEN.get(e.getUUID());
        if (j == null) {
            return false;
        }
        for (Escondido x : j.escondidos) {
            if (x.id.equals(e.getUUID())) {
                return x.estado == 1;
            }
        }
        return false;
    }

    public static int juegos() {
        return JUEGOS.size();
    }

    /** Para las pruebas: cuántos lleva encontrados el jugador en su juego (-1 si no está jugando). */
    public static int encontradosDelJugador() {
        for (Juego j : new ArrayList<>(JUEGOS)) {
            if (j.jugador != null) {
                return j.encontrados();
            }
        }
        return -1;
    }

    static boolean esNino(Entity e) {
        return e.getType() == Tipos.VILLAGER && e instanceof Mob m && m.isBaby() && e.isAlive();
    }

    /** ¿Puede jugar? (es un niño aldeano libre, de día) */
    static boolean libre(Mob m) {
        return esNino(m) && !jugando(m) && !m.isPassenger() && !m.isSleeping() && !Horizonte.ocupado(m) && !Golem.jugando(m) && m.hurtTime == 0;
    }

    // ------------------------------------------------------------------ empezar

    /** Cada 5 segundos: a veces un grupo de niños se pone a jugar solo. */
    static void empezarSolos(ServerLevel l) {
        if (Pruebas.activa || !Config.escondidas || !Hora.deDia(l) || l.isRaining() || Hora.delDia(l) > Hora.TARDE) {
            return;
        }
        RandomSource r = l.getRandom();
        for (Entity e : l.getEntities(Tipos.VILLAGER, x -> x instanceof Mob m && m.isBaby())) {
            if (!(e instanceof Mob nino) || !libre(nino) || r.nextInt(40) != 0) {
                continue;
            }
            List<Mob> otros = new ArrayList<>();
            for (Mob o : l.getEntitiesOfClass(Mob.class, nino.getBoundingBox().inflate(10, 3, 10), x -> x != nino && libre(x))) {
                if (otros.size() < 5) {
                    otros.add(o);
                }
            }
            if (otros.size() >= 2) {
                empezar(l, nino, otros, null);
                return; // uno por vez
            }
        }
    }

    /** Empieza un juego. {@code buscador} es el niño que cuenta (o null si cuenta el jugador). */
    public static boolean empezar(ServerLevel l, Mob buscador, List<Mob> escondidos, ServerPlayer jugador) {
        Entity quienCuenta = buscador != null ? buscador : jugador;
        if (quienCuenta == null || escondidos.isEmpty()) {
            return false;
        }
        BlockPos base = quienCuenta.blockPosition();
        Vec3 ojo = Vec3.atBottomCenterOf(base).add(0, buscador != null ? 0.85 : 1.62, 0);
        List<BlockPos> lugares = lugares(l, base, ojo, escondidos.size(), escondidos.get(0));
        if (lugares.isEmpty()) {
            return false;
        }
        Juego j = new Juego(l, base, pared(l, base, quienCuenta), buscador != null ? buscador.getUUID() : null,
                jugador != null ? jugador.getUUID() : null);
        j.jugadorObj = jugador;
        for (int i = 0; i < escondidos.size(); i++) {
            Mob m = escondidos.get(i);
            // si no hubo lugar para todos, los que sobran se esconden "como puedan" (cerca: los encuentran rápido)
            BlockPos lu = i < lugares.size() ? lugares.get(i) : lugares.get(i % lugares.size()).offset(1, 0, 1);
            j.escondidos.add(new Escondido(m.getUUID(), lu));
            QUIEN.put(m.getUUID(), j);
            Cerebro.ir(m, lu, 0.8F, 0);
            l.playSound(null, m.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.5F, 1.7F + l.getRandom().nextFloat() * 0.3F);
        }
        if (buscador != null) {
            QUIEN.put(buscador.getUUID(), j);
            Cerebro.ir(buscador, base, 0.5F, 0);
        }
        JUEGOS.add(j);
        empezados++;
        return true;
    }

    /** Hacia dónde mira el que cuenta: a la pared o al árbol más cercano (para "taparse los ojos"). */
    private static Direction pared(ServerLevel l, BlockPos base, Entity e) {
        for (int k = 1; k <= 3; k++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (!Horizonte.pasable(l, base.relative(d, k)) || !Horizonte.pasable(l, base.relative(d, k).above())) {
                    return d;
                }
            }
        }
        return e.getDirection();
    }

    // ------------------------------------------------------------------ dónde esconderse

    /** Lugares para esconderse: donde el que cuenta no los ve desde la base, mejor si hay paredes, flores u hojas alrededor. */
    static List<BlockPos> lugares(ServerLevel l, BlockPos base, Vec3 ojo, int cuantos, Mob muestra) {
        record Cand(BlockPos p, double pts) {
        }
        RandomSource r = l.getRandom();
        List<Cand> cands = new ArrayList<>();
        for (int i = 0; i < 360; i++) {
            double ang = r.nextDouble() * Math.PI * 2, dist = 4 + r.nextDouble() * 10;
            int x = base.getX() + (int) Math.round(Math.cos(ang) * dist), z = base.getZ() + (int) Math.round(Math.sin(ang) * dist);
            for (int dy = 3; dy >= -3; dy--) {
                BlockPos p = new BlockPos(x, base.getY() + dy, z);
                if (!Horizonte.pasable(l, p) || !Horizonte.piso(l, p.below()) || !l.getFluidState(p).isEmpty()) {
                    continue;
                }
                if (visible(l, ojo, Vec3.atBottomCenterOf(p).add(0, 0.75, 0), muestra)) {
                    break;
                }
                double pts = 2.0 - Math.abs(dist - 8) * 0.2 + r.nextDouble();
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockState n = l.getBlockState(p.relative(d));
                    if (!Horizonte.pasable(l, p.relative(d))) {
                        pts += 0.8;
                    }
                    if (n.is(BlockTags.LEAVES)) {
                        pts += 0.7;
                    }
                }
                BlockState aqui = l.getBlockState(p);
                if (!aqui.isAir() && aqui.canBeReplaced()) {
                    pts += 1.5; // entre el pasto alto o las flores
                }
                cands.add(new Cand(p.immutable(), pts));
                break;
            }
        }
        cands.sort((a, b) -> Double.compare(b.pts, a.pts));
        List<BlockPos> out = new ArrayList<>();
        int probados = 0;
        for (Cand c : cands) {
            if (out.size() >= cuantos || probados > 24) {
                break;
            }
            if (out.stream().anyMatch(o -> o.distSqr(c.p) < 9)) {
                continue;
            }
            probados++;
            if (!muestra.onGround()) {
                out.add(c.p); // (en el aire no se puede calcular el camino: se confía en el lugar)
                continue;
            }
            Path path = muestra.getNavigation().createPath(c.p, 0);
            if (path != null && path.canReach()) {
                out.add(c.p);
            }
        }
        return out;
    }

    /** ¿Se ve de a hasta b? ({@code quien} solo sirve para el choque con los bloques; en 26.x no se puede pasar null) */
    static boolean visible(ServerLevel l, Vec3 a, Vec3 b, Entity quien) {
        return l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, quien)).getType() == HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------ cada 5 ticks

    static void tick(ServerLevel l) {
        for (int i = JUEGOS.size() - 1; i >= 0; i--) {
            Juego j = JUEGOS.get(i);
            if (j.level == l) {
                try {
                    paso(j);
                } catch (RuntimeException e) {
                    AldeanosVivos.LOGGER.error("Aldeanos con vida: falló un juego de escondidas", e);
                    terminar(j, false);
                }
            }
        }
    }

    /** El jugador que busca, si sigue ahí (vivo, conectado y en el mismo mundo). */
    private static ServerPlayer jugador(Juego j) {
        ServerPlayer p = j.jugadorObj;
        return p != null && !p.isRemoved() && p.isAlive() && p.level() == j.level ? p : null;
    }

    private static Mob mob(Juego j, UUID id) {
        return id != null && j.level.getEntity(id) instanceof Mob m && m.isAlive() ? m : null;
    }

    private static void paso(Juego j) {
        ServerLevel l = j.level;
        long ahora = l.getGameTime();
        Mob buscador = mob(j, j.buscador);
        ServerPlayer jugador = jugador(j);
        if (j.buscador != null && buscador == null || j.jugador != null && (jugador == null || jugador.distanceToSqr(Vec3.atCenterOf(j.base)) > 64 * 64)
                || !Hora.deDia(l)) {
            terminar(j, false);
            return;
        }
        // los que ya no están (o los lastimaron) salen del juego
        j.escondidos.removeIf(e -> {
            Mob m = mob(j, e.id);
            if (m == null || m.hurtTime > 0) {
                QUIEN.remove(e.id);
                if (m != null) {
                    Cerebro.soltar(m);
                }
                return true;
            }
            return false;
        });
        if (j.escondidos.isEmpty()) {
            terminar(j, false);
            return;
        }
        if (j.fase == Fase.CONTANDO) {
            contando(j, buscador, jugador, ahora);
        } else {
            buscando(j, buscador, jugador, ahora);
        }
    }

    private static void contando(Juego j, Mob buscador, ServerPlayer jugador, long ahora) {
        ServerLevel l = j.level;
        long pasado = ahora - j.inicio;
        int n = (int) Math.min(10, pasado * 10 / Math.max(1, contar) + 1);
        if (n > j.cuenta) {
            j.cuenta = n;
            if (buscador != null) {
                Globos.decirTal(buscador, Math.max(10, contar / 10), n + "…");
                l.playSound(null, buscador.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.NEUTRAL, 0.35F, 0.8F + n * 0.08F);
            } else if (jugador != null) {
                Plat.msg(jugador, Component.translatable(AldeanosVivos.MODID + ".escondidas.cuenta", n).withStyle(ChatFormatting.GOLD), true);
            }
        }
        if (buscador != null) {
            Cerebro.ir(buscador, j.base, 0.5F, 0);
            Cerebro.mirar(buscador, Vec3.atCenterOf(j.base.relative(j.pared, 2)).add(0, -0.2, 0));
        }
        for (Escondido e : j.escondidos) {
            Mob m = mob(j, e.id);
            if (e.estado == 0 && Cerebro.llego(m, e.lugar, 0.6)) {
                e.estado = 1;
                Cerebro.quieto(m);
            }
            if (e.estado == 0) {
                Cerebro.ir(m, e.lugar, 0.8F, 0);
            } else {
                quedarse(m, e, j);
            }
        }
        if (pasado >= contar) {
            j.fase = Fase.BUSCANDO;
            j.fin = ahora + (j.conJugador() ? buscarJugador : buscarNino);
            for (Escondido e : j.escondidos) {
                if (e.estado == 0) {
                    e.estado = 1; // no llegó a tiempo: se queda donde quedó
                    e.lugar = mob(j, e.id).blockPosition();
                }
            }
            if (buscador != null) {
                Globos.decir(buscador, 50, AldeanosVivos.MODID + ".escondidas.listos");
                l.playSound(null, buscador.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.6F, 1.6F);
            } else if (jugador != null) {
                Plat.msg(jugador, Component.translatable(AldeanosVivos.MODID + ".escondidas.a_buscar").withStyle(ChatFormatting.GOLD), true);
                l.playSound(null, jugador.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
            }
        }
    }

    /** Escondido: se queda en su lugar y de vez en cuando se asoma hacia la base. */
    private static void quedarse(Mob m, Escondido e, Juego j) {
        if (!Cerebro.llego(m, e.lugar, 0.9)) {
            Cerebro.ir(m, e.lugar, 0.6F, 0);
        } else {
            Cerebro.quieto(m);
        }
        if (j.level.getRandom().nextInt(12) == 0) {
            Cerebro.mirar(m, Vec3.atCenterOf(j.base));
        }
    }

    private static void buscando(Juego j, Mob buscador, ServerPlayer jugador, long ahora) {
        ServerLevel l = j.level;
        for (Escondido e : j.escondidos) {
            Mob m = mob(j, e.id);
            if (e.estado == 1) {
                quedarse(m, e, j);
                boolean visto = buscador != null ? buscador.distanceToSqr(m) < 9 && buscador.hasLineOfSight(m)
                        : jugador.distanceToSqr(m) < 3.4 * 3.4 && jugador.hasLineOfSight(m);
                if (visto) {
                    encontrado(j, e, m, buscador);
                }
            } else if (e.estado == 2) {
                if (Cerebro.llego(m, j.base, 2.2)) {
                    e.estado = 3;
                    Cerebro.quieto(m);
                } else {
                    Cerebro.ir(m, j.base, 0.7F, 1);
                }
            } else if (e.estado == 3) {
                Cerebro.mirar(m, buscador != null ? buscador : jugador);
            }
        }
        if (buscador != null) {
            buscar(j, buscador, ahora);
        } else if (jugador != null && (ahora / 5) % 4 == 0) { // (se llama cada 5 ticks: así, una vez por segundo)
            marcador(j, jugador, ahora);
        }
        if (j.encontrados() >= j.escondidos.size()) {
            terminar(j, true);
        } else if (ahora >= j.fin) {
            terminar(j, false);
        }
    }

    /** El niño que busca: va hacia donde está alguno (dando una vuelta antes, para que no sea tan fácil) y mira alrededor. */
    private static void buscar(Juego j, Mob b, long ahora) {
        if (ahora < j.festejo) {
            Cerebro.quieto(b);
            Entity f = j.festejado != null ? j.level.getEntity(j.festejado) : null;
            if (f != null) {
                Cerebro.mirar(b, f);
            }
            return;
        }
        RandomSource r = j.level.getRandom();
        if (j.objetivo == null || j.objetivo.estado >= 2) {
            j.objetivo = null;
            double mejor = Double.MAX_VALUE;
            for (Escondido e : j.escondidos) {
                if (e.estado == 1 && e.lugar.distSqr(b.blockPosition()) < mejor) {
                    mejor = e.lugar.distSqr(b.blockPosition());
                    j.objetivo = e;
                }
            }
            if (j.objetivo == null) {
                return;
            }
            Vec3 o = Vec3.atBottomCenterOf(j.objetivo.lugar), d = o.subtract(b.position());
            j.paso = b.position().add(d.scale(0.5)).add(r.nextGaussian() * 3, 0, r.nextGaussian() * 3);
            j.pasoHasta = ahora + 100;
        }
        if (j.paso != null && (ahora > j.pasoHasta || b.position().distanceToSqr(j.paso.x, b.getY(), j.paso.z) < 2.0)) {
            j.paso = null;
            Globos.decir(b, 30, AldeanosVivos.MODID + ".escondidas.donde");
        }
        if (j.paso != null) {
            Cerebro.ir(b, j.paso, 0.55F, 1);
            if (r.nextInt(6) == 0) {
                Cerebro.mirar(b, b.getEyePosition().add(r.nextGaussian() * 6, 0, r.nextGaussian() * 6));
            }
        } else {
            Cerebro.ir(b, j.objetivo.lugar, 0.6F, 1);
        }
    }

    /** Abajo en la pantalla del que busca: cuántos lleva y cuánto tiempo le queda. */
    private static void marcador(Juego j, ServerPlayer jugador, long ahora) {
        long queda = Math.max(0, (j.fin - ahora) / 20);
        Plat.msg(jugador, Component.translatable(AldeanosVivos.MODID + ".escondidas.marcador", j.encontrados(), j.escondidos.size(),
                String.format(java.util.Locale.ROOT, "%d:%02d", queda / 60, queda % 60)).withStyle(ChatFormatting.YELLOW), true);
    }

    /** ¡Lo encontraron! Se ríe, da un saltito y vuelve a la base. */
    static void encontrado(Juego j, Escondido e, Mob m, Mob buscador) {
        ServerLevel l = j.level;
        e.estado = 2;
        encontradosTotal++;
        ultimoEncontrado = m.getId();
        Globos.decir(m, 45, AldeanosVivos.MODID + ".escondidas.me_encontraste");
        if (buscador != null) {
            Globos.decir(buscador, 45, AldeanosVivos.MODID + ".escondidas.te_encontre");
            j.objetivo = null;
            j.festejo = l.getGameTime() + 30;
            j.festejado = m.getUUID();
        }
        l.playSound(null, m.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.7F, 1.8F + l.getRandom().nextFloat() * 0.2F);
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + 0.8, m.getZ(), 8, 0.3, 0.3, 0.3, 0.0);
        ServerPlayer jugador = buscador == null ? jugador(j) : null;
        if (jugador != null && j.encontrados() < j.escondidos.size()) {
            marcador(j, jugador, l.getGameTime()); // (al momento, no hasta el siguiente segundo)
        }
        if (m.onGround()) {
            m.setDeltaMovement(m.getDeltaMovement().add(0, 0.38, 0));
        }
    }

    /** Clic derecho a un niño: agachado y con la mano vacía, te invita a jugar; si ya están jugando contigo y está escondido, lo encontraste. */
    static boolean clic(Player p, Entity target, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !esNino(target)) {
            return false;
        }
        if (p.level().isClientSide()) {
            return p.isShiftKeyDown() && p.getMainHandItem().isEmpty() && Config.jugarConJugador;
        }
        Juego j = QUIEN.get(target.getUUID());
        if (j != null && p.getUUID().equals(j.jugador)) {
            for (Escondido e : j.escondidos) {
                if (e.id.equals(target.getUUID()) && e.estado == 1 && j.fase == Fase.BUSCANDO) {
                    encontrado(j, e, (Mob) target, null);
                    return true;
                }
            }
            return false;
        }
        if (!p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !Config.jugarConJugador || !(p instanceof ServerPlayer sp)) {
            return false;
        }
        Mob nino = (Mob) target;
        ServerLevel l = (ServerLevel) p.level();
        if (!libre(nino)) {
            Globos.decir(nino, 40, AldeanosVivos.MODID + ".escondidas.ocupado");
            return true;
        }
        if (!Hora.deDia(l)) {
            Globos.decir(nino, 40, AldeanosVivos.MODID + ".escondidas.de_noche");
            return true;
        }
        List<Mob> ninos = new ArrayList<>();
        ninos.add(nino);
        for (Mob o : l.getEntitiesOfClass(Mob.class, nino.getBoundingBox().inflate(12, 4, 12), x -> x != nino && libre(x))) {
            if (ninos.size() < 5) {
                ninos.add(o);
            }
        }
        if (!empezar(l, null, ninos, sp)) {
            Globos.decir(nino, 40, AldeanosVivos.MODID + ".escondidas.sin_lugar");
            return true;
        }
        Globos.decir(nino, 60, AldeanosVivos.MODID + ".escondidas.tu_cuentas");
        return true;
    }

    // ------------------------------------------------------------------ fin

    static void terminar(Juego j, boolean gano) {
        ServerLevel l = j.level;
        JUEGOS.remove(j);
        terminados++;
        Mob buscador = mob(j, j.buscador);
        ServerPlayer jugador = jugador(j);
        if (buscador != null) {
            QUIEN.remove(buscador.getUUID());
            Cerebro.soltar(buscador);
            if (gano) {
                Globos.decir(buscador, 60, AldeanosVivos.MODID + ".escondidas.todos");
                l.playSound(null, buscador.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.7F, 1.7F);
            }
        }
        Mob cercano = null;
        for (Escondido e : j.escondidos) {
            QUIEN.remove(e.id);
            Mob m = mob(j, e.id);
            if (m == null) {
                continue;
            }
            Cerebro.soltar(m);
            if (!gano && e.estado == 1) {
                Globos.decir(m, 60, AldeanosVivos.MODID + (jugador != null ? ".escondidas.no_nos_encontraste" : ".escondidas.aqui_estaba"));
            }
            if (m.onGround()) {
                m.setDeltaMovement(m.getDeltaMovement().add(0, 0.32, 0));
            }
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + 0.8, m.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
            if (jugador != null && (cercano == null || m.distanceToSqr(jugador) < cercano.distanceToSqr(jugador))) {
                cercano = m;
            }
        }
        if (jugador != null) {
            if (gano) {
                ganados++;
                Plat.msg(jugador, Component.translatable(AldeanosVivos.MODID + ".escondidas.ganaste").withStyle(ChatFormatting.GREEN), true);
                l.playSound(null, jugador.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
                if (cercano != null) {
                    regalo(l, cercano, jugador);
                }
            } else {
                Plat.msg(jugador, Component.translatable(AldeanosVivos.MODID + ".escondidas.perdiste").withStyle(ChatFormatting.GRAY), true);
            }
        }
    }

    /** El regalo por encontrarlos a todos: la primera vez del día, una corona de flores; si no, galletas, una flor o (a veces) una esmeralda. */
    static void regalo(ServerLevel l, Mob nino, ServerPlayer p) {
        var datos = p.getPersistentData();
        long dia = l.getGameTime() / 24000L;
        ItemStack cosa;
        if (Nbt.l(datos, AldeanosVivos.MODID + "_corona") != dia + 1) {
            datos.putLong(AldeanosVivos.MODID + "_corona", dia + 1);
            cosa = new ItemStack(Registro.CORONA.get());
        } else {
            int r = l.getRandom().nextInt(10);
            cosa = r == 0 ? new ItemStack(Items.EMERALD) : r < 6 ? new ItemStack(Items.COOKIE, 2 + l.getRandom().nextInt(3))
                    : new ItemStack(r < 8 ? Items.POPPY : Items.DANDELION);
        }
        Globos.decir(nino, 60, AldeanosVivos.MODID + ".escondidas.para_ti");
        ultimoRegalo = nino.getId();
        Vec3 d = p.position().subtract(nino.position());
        d = d.lengthSqr() > 0.01 ? d.normalize() : Vec3.ZERO;
        ItemEntity ie = new ItemEntity(l, nino.getX(), nino.getEyeY() - 0.2, nino.getZ(), cosa);
        ie.setDeltaMovement(d.x * 0.25, 0.28, d.z * 0.25);
        ie.setDefaultPickUpDelay();
        l.addFreshEntity(ie);
        l.playSound(null, nino.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.7F, 1.8F);
    }
}
