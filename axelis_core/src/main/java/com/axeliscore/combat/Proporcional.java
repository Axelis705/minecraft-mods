package com.axeliscore.combat;

/**
 * Daño PROPORCIONAL de un jefe ({@link Jefe#proporcional()}): para que el jefe siga siendo un reto aunque el jugador venga de otros
 * mods con armadura exagerada o miles de corazones.
 * <ul>
 *     <li><b>Lo que el jefe quita:</b> cada ataque tiene su daño de siempre (por ejemplo 14). Ese número se lee como una PARTE de la
 *     vida del jugador: 14 de 20 = el 70 %. La armadura la baja, pero con un tope: con la mejor armadura posible se quita como mucho
 *     el 70 % de esa parte (el 70 % pasa a 21 %). Y nunca quita MENOS que eso, tenga el jugador 20 de vida o un millón: es un piso.
 *     Con equipo normal de Minecraft se siente casi igual que siempre; el piso solo se nota con equipo exagerado.</li>
 *     <li><b>Lo que el jefe recibe:</b> un solo golpe no le quita más de una parte de su vida ({@link #maxGolpe}): una espada de otro
 *     mod que pega un millón no lo mata de un golpe.</li>
 * </ul>
 * Solo cuentan la armadura y la dureza (son números que tienen todas las armaduras, de cualquier mod); los encantamientos y pociones
 * de resistencia no bajan el piso. El escudo y esquivar siguen sirviendo: si el golpe no entra, no hay piso.
 */
public final class Proporcional {
    /** La vida "normal" con la que se lee el daño de un ataque (20 = los 10 corazones de Minecraft). */
    public float referencia = 20F;
    /** Lo más que un solo ataque puede quitar de la vida del jugador (0.9 = nunca mata de un golpe con la vida llena). */
    public float tope = 0.9F;
    /** Lo más que protege el equipo (0.7 = con la mejor armadura se recibe el 30 % del golpe). */
    public float maxProteccion = 0.7F;
    /** Cuánto protege la armadura llena (20 puntos, como la de diamante) y cuánto la dureza llena (12, como la de netherita). */
    public float porArmadura = 0.6F, porDureza = 0.1F;
    /** Lo más que un solo golpe le quita al jefe, como parte de su vida (0.1 = el 10 %; 0 = sin límite). */
    public float maxGolpe = 0.1F;

    public Proporcional tope(float t) {
        this.tope = t;
        return this;
    }

    public Proporcional proteccion(float max, float porArmadura, float porDureza) {
        this.maxProteccion = max;
        this.porArmadura = porArmadura;
        this.porDureza = porDureza;
        return this;
    }

    public Proporcional maxGolpe(float parte) {
        this.maxGolpe = parte;
        return this;
    }

    /** Cuánto protege un equipo con esa armadura y dureza (0 = nada, {@link #maxProteccion} = lo más). */
    public float proteccion(float armadura, float dureza) {
        float a = Math.max(0F, Math.min(20F, armadura)) / 20F, d = Math.max(0F, Math.min(12F, dureza)) / 12F;
        return Math.min(maxProteccion, porArmadura * a + porDureza * d);
    }

    /** La parte de su vida (0..1) que un ataque de daño {@code base} le quita, como mínimo, a alguien con esa armadura y dureza. */
    public float parte(float base, float armadura, float dureza) {
        return Math.min(tope, Math.max(0F, base) / referencia) * (1F - proteccion(armadura, dureza));
    }
}
