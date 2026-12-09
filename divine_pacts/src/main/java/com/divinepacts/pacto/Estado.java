package com.divinepacts.pacto;

import java.util.HashMap;
import java.util.Map;

/** Lo que el servidor recuerda de un jugador mientras está conectado (no se guarda): contadores y lo último que se le mandó. */
public final class Estado {
    /** Últimos valores vistos de las estadísticas del jugador (para saber cuánto subieron). */
    final Map<String, Integer> vistas = new HashMap<>();
    /** Contadores propios de cada dios (segundos seco, bajo tierra...). */
    public final Map<String, Integer> cuenta = new HashMap<>();
    /** Medidor del dios (0 a 1) o -1 si no tiene. */
    public float medidor = -1F;
    /** La marca que lleva puesta ("" = ninguna) y lo último enviado al cliente. */
    String marca = "";
    int favorEnviado = -1;
    float medidorEnviado = -2F;
    /** Favor que se acumula en pedacitos antes de sumarse. */
    float migajas;

    public int mas(String clave, int n) {
        int v = cuenta.getOrDefault(clave, 0) + n;
        cuenta.put(clave, v);
        return v;
    }

    public int ver(String clave) {
        return cuenta.getOrDefault(clave, 0);
    }

    public void poner(String clave, int v) {
        cuenta.put(clave, v);
    }
}
