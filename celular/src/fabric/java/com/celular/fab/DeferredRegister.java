package com.celular.fab;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

/** Registra cosas con la misma forma que en Forge, pero en el momento (así se hace en Fabric). */
public final class DeferredRegister<T> {
    private final Registry<T> reg;
    private final String modid;

    private DeferredRegister(Registry<T> reg, String modid) {
        this.reg = reg;
        this.modid = modid;
    }

    public static <T> DeferredRegister<T> create(ForgeRegistries.Lista<T> r, String modid) {
        return new DeferredRegister<>(r.reg(), modid);
    }

    @SuppressWarnings("unchecked")
    public static <T> DeferredRegister<T> create(ResourceKey<? extends Registry<T>> k, String modid) {
        return new DeferredRegister<>((Registry<T>) BuiltInRegistries.REGISTRY.get(k.location()), modid);
    }

    public <I extends T> RegistryObject<I> register(String name, Supplier<? extends I> s) {
        return new RegistryObject<>(Registry.register(reg, ResourceLocation.fromNamespaceAndPath(modid, name), (I) s.get()));
    }

    /** En Fabric no hace falta: ya quedó registrado. */
    public void register(Object bus) {
    }
}
