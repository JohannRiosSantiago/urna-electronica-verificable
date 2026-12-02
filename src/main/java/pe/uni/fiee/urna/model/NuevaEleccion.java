package pe.uni.fiee.urna.model;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Datos del formulario "Nueva elección".
 * @param facultadId   null = toda la UNI; si no, solo personas de esa facultad
 * @param pesoDocentes null = voto no ponderado (junto con pesoEstudiantes)
 */
public record NuevaEleccion(String nombre, String descripcion, LocalDateTime inicio, LocalDateTime fin,
                            int k, int n, TipoEleccion tipo, Integer facultadId, Set<Estamento> estamentos,
                            Integer pesoDocentes, Integer pesoEstudiantes, boolean incluirVotoBlanco) {

    public boolean ponderada() { return pesoDocentes != null; }
}
