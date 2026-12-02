package pe.uni.fiee.urna.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Tipos de elección de la UNI, con su plantilla por defecto (quién vota, si es por
 * facultad y si el voto es ponderado según la Ley Universitaria 30220).
 */
public enum TipoEleccion {
    RECTOR("Rector", false, EnumSet.allOf(Estamento.class), true),
    DECANO("Decano", true, EnumSet.allOf(Estamento.class), true),
    TERCIO_UNIVERSITARIO("Tercio estudiantil universitario (TEUNI)", false,
            EnumSet.of(Estamento.PREGRADO, Estamento.POSGRADO), false),
    TERCIO_FACULTAD("Tercio estudiantil de facultad", true, EnumSet.of(Estamento.PREGRADO), false),
    OTRA("Otra (personalizada)", false, EnumSet.noneOf(Estamento.class), false);

    /** Pesos de la Ley 30220: docentes 2/3, estudiantes 1/3. */
    public static final int PESO_LEY_DOCENTES = 2;
    public static final int PESO_LEY_ESTUDIANTES = 1;

    private final String etiqueta;
    private final boolean porFacultad;
    private final Set<Estamento> estamentos;
    private final boolean ponderado;

    TipoEleccion(String etiqueta, boolean porFacultad, Set<Estamento> estamentos, boolean ponderado) {
        this.etiqueta = etiqueta;
        this.porFacultad = porFacultad;
        this.estamentos = estamentos;
        this.ponderado = ponderado;
    }

    public boolean porFacultad() { return porFacultad; }
    public Set<Estamento> estamentos() {
        return estamentos.isEmpty() ? EnumSet.noneOf(Estamento.class) : EnumSet.copyOf(estamentos);
    }
    public boolean ponderado() { return ponderado; }

    @Override
    public String toString() { return etiqueta; }
}
