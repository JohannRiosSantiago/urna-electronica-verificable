package pe.uni.fiee.urna.model;

import java.util.Locale;

/**
 * Resultado de una opción de la papeleta.
 * - votosDocentes / votosEstudiantes: solo en elecciones ponderadas (null en las demás).
 * - porcentaje: sobre los votos válidos (sin blancos); en las ponderadas es el porcentaje
 *   ponderado de la Ley 30220. Null para el voto en blanco.
 */
public record FilaResultado(int opcionId, int numero, String nombre, boolean votoBlanco, int votos,
                            Integer votosDocentes, Integer votosEstudiantes, Double porcentaje) {

    public String opcionTexto() { return votoBlanco ? nombre : numero + ". " + nombre; }

    public String porcentajeTexto() {
        return porcentaje == null ? "—" : String.format(Locale.ROOT, "%.2f %%", porcentaje);
    }
}
