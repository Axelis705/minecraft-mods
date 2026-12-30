package net.cnpccobblemon.pokemon.economy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Copia del registro de economías de CNPC Cobblemon Trainers 1.0.3 (MIT): gana la de mayor prioridad. */
public final class Economy {
    private static final List<Entry> PROVIDERS = new ArrayList<>();

    private Economy() {
    }

    public static synchronized void register(EconomyProvider provider, int priority) {
        PROVIDERS.removeIf(e -> e.provider().id().equals(provider.id()));
        PROVIDERS.add(new Entry(priority, provider));
        PROVIDERS.sort(Comparator.comparingInt(Entry::priority).reversed());
    }

    public static synchronized Optional<EconomyProvider> get() {
        return PROVIDERS.isEmpty() ? Optional.empty() : Optional.of(PROVIDERS.get(0).provider());
    }

    public static boolean isAvailable() {
        return get().isPresent();
    }

    private record Entry(int priority, EconomyProvider provider) {
    }
}
