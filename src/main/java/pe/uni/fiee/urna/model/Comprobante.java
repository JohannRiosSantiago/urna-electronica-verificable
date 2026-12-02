package pe.uni.fiee.urna.model;

/** Lo que recibe el votante al emitir su voto (no contiene su elección ni su identidad). */
public record Comprobante(int eleccionId, String eleccion, String codigoSeguimiento, int secuencia, String hashBloque) {
}
