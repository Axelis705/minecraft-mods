package com.celular.fab;

/** Una pieza de modelo que brilla sola (la pantalla prendida del celular). Forge lo lee del modelo ("forge_data"); Vanilla no. */
public interface Luz {
    int celular$luz();

    void celular$luz(int v);
}
