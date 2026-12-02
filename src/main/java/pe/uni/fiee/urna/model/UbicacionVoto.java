package pe.uni.fiee.urna.model;

/** Dónde está un código de seguimiento en el tablón. No dice nada del contenido del voto. */
public record UbicacionVoto(int eleccionId, String eleccion, int secuencia, byte[] hashBloque) { }
