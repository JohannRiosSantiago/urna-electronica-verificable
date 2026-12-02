package pe.uni.fiee.urna.model;

/**
 * Grupos del padrón que pueden habilitarse para votar. Cada uno sabe armar su parte
 * del SQL de empadronamiento; el texto SQL es fijo (nunca viene del usuario) y el
 * filtro de facultad va como parámetro (?).
 */
public enum Estamento {
    DOCENTE("Docentes", GrupoVoto.DOCENTE,
            "SELECT d.persona_id, 'DOCENTE' AS grupo FROM padron.docente d",
            " WHERE d.facultad_id = ?"),
    PREGRADO("Estudiantes de pregrado", GrupoVoto.ESTUDIANTE,
            "SELECT ep.persona_id, 'ESTUDIANTE' AS grupo FROM padron.estudiante_pregrado ep"
                    + " JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo",
            " WHERE es.facultad_id = ?"),
    POSGRADO("Estudiantes de posgrado", GrupoVoto.ESTUDIANTE,
            "SELECT eg.persona_id, 'ESTUDIANTE' AS grupo FROM padron.estudiante_posgrado eg"
                    + " JOIN padron.programa_posgrado pr ON pr.programa_id = eg.programa_id",
            " WHERE pr.facultad_id = ?");

    private final String etiqueta;
    private final GrupoVoto grupo;
    private final String sqlBase;
    private final String sqlFiltroFacultad;

    Estamento(String etiqueta, GrupoVoto grupo, String sqlBase, String sqlFiltroFacultad) {
        this.etiqueta = etiqueta;
        this.grupo = grupo;
        this.sqlBase = sqlBase;
        this.sqlFiltroFacultad = sqlFiltroFacultad;
    }

    public GrupoVoto grupo() { return grupo; }

    /** Subconsulta (persona_id, grupo); con facultad agrega un parámetro "?". */
    public String sql(boolean porFacultad) { return sqlBase + (porFacultad ? sqlFiltroFacultad : ""); }

    @Override
    public String toString() { return etiqueta; }
}
