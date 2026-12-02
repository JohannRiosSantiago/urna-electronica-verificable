package pe.uni.fiee.urna.model;

import java.time.LocalDateTime;
import java.util.List;

/** Resultado completo del escrutinio de una elección (módulo M4). */
public record ResultadoEscrutinio(int eleccionId, LocalDateTime fecha, int totalVotos, int votosBlanco,
                                  int votosRechazados, boolean cadenaValida, byte[] hashUltimoBloque,
                                  boolean ponderada, List<FilaResultado> filas, List<String> custodios,
                                  String veredicto) {

    /** Votos que cuentan para los porcentajes: todos menos blancos y rechazados. */
    public int votosValidos() { return totalVotos - votosBlanco - votosRechazados; }
}
