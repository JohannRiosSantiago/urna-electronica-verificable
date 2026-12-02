package pe.uni.fiee.urna.model;

/**
 * Resultado de auditar el tablón de una elección.
 * - primerBloqueInvalido: null si toda la cadena cuadra.
 * - coincideConEscrutinio: null si la elección aún no se escrutó; si no, indica si el
 *   último bloque contado sigue en la cadena y no se agregaron bloques después.
 */
public record VerificacionCadena(int eleccionId, int totalBloques, Integer primerBloqueInvalido,
                                 Boolean coincideConEscrutinio, int bloquesDespuesDelEscrutinio, byte[] hashUltimo) {

    public boolean integra() {
        return primerBloqueInvalido == null && !Boolean.FALSE.equals(coincideConEscrutinio);
    }
}
