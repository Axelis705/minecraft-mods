package com.celular.fab;

import java.util.function.Supplier;

public record RegistryObject<T>(T valor) implements Supplier<T> {
    @Override
    public T get() {
        return valor;
    }
}
