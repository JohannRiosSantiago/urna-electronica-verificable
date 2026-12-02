package pe.uni.fiee.urna.model;

import java.time.LocalDateTime;
import java.util.Set;

/** Datos del formulario "Nueva elección". */
public record NuevaEleccion(String nombre, String descripcion, LocalDateTime inicio, LocalDateTime fin,
                            int k, int n, Set<Estamento> estamentos, boolean incluirVotoBlanco) {
}
