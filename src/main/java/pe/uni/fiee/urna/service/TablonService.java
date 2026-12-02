package pe.uni.fiee.urna.service;

import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.dao.TablonDAO;
import pe.uni.fiee.urna.model.EleccionPublica;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.FilaResultado;
import pe.uni.fiee.urna.model.UbicacionVoto;
import pe.uni.fiee.urna.model.VerificacionCadena;

import java.security.MessageDigest;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

/**
 * Módulo M5: tablón público. Es de SOLO LECTURA y no pide sesión: cualquiera (votante,
 * personero, auditor) puede comprobar que su voto está en la cadena y que nadie la alteró.
 * Solo usa las vistas públicas; nunca toca claves ni datos de votantes.
 */
public class TablonService {

    private static final String MSJ_BD = "No se pudo consultar el tablón.";
    private static final Pattern CODIGO = Pattern.compile("[ABCDEFGHJKLMNPQRSTUVWXYZ2-9]{12}");

    private final TablonDAO dao;

    public TablonService() { this(new TablonDAO()); }

    public TablonService(TablonDAO dao) { this.dao = dao; }

    public List<EleccionPublica> elecciones() throws ServicioException {
        try { return dao.elecciones(); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public List<CadenaVotos.Bloque> bloques(int eleccionId) throws ServicioException {
        try { return dao.bloques(eleccionId); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public List<FilaResultado> resultados(int eleccionId) throws ServicioException {
        try { return dao.resultados(eleccionId); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    /** Busca un código de seguimiento (acepta guiones, espacios y minúsculas). */
    public Optional<UbicacionVoto> buscar(String codigo) throws ServicioException {
        String c = CadenaVotos.normalizar(codigo);
        if (!CODIGO.matcher(c).matches())
            throw new ServicioException("El código tiene 12 caracteres, por ejemplo ABCD-EFGH-JKLM.");
        try { return dao.buscarCodigo(c); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    /** Recalcula toda la cadena de la elección y la compara con lo que se escrutó. */
    public VerificacionCadena verificar(int eleccionId) throws ServicioException {
        try {
            EleccionPublica e = dao.eleccion(eleccionId)
                    .orElseThrow(() -> new ServicioException("La elección no está publicada."));
            return verificar(eleccionId, dao.bloques(eleccionId),
                    e.estado() == EstadoEleccion.ESCRUTADA ? e.votosEscrutados() : null, e.hashEscrutado());
        } catch (SQLException ex) { throw new ServicioException(MSJ_BD, ex); }
    }

    /**
     * Lógica pura de la auditoría (probada con JUnit).
     * @param votosEscrutados null si la elección aún no se escrutó.
     */
    public static VerificacionCadena verificar(int eleccionId, List<CadenaVotos.Bloque> bloques,
                                               Integer votosEscrutados, byte[] hashEscrutado) {
        OptionalInt malo = CadenaVotos.primerBloqueInvalido(eleccionId, bloques);
        Boolean coincide = null;
        int despues = 0;
        if (votosEscrutados != null) {
            int n = votosEscrutados;
            despues = Math.max(0, bloques.size() - n);
            if (n == 0) coincide = hashEscrutado == null && bloques.isEmpty();
            else coincide = n <= bloques.size() && hashEscrutado != null
                    && MessageDigest.isEqual(bloques.get(n - 1).hashBloque(), hashEscrutado) && despues == 0;
        }
        byte[] ultimo = bloques.isEmpty() ? null : bloques.get(bloques.size() - 1).hashBloque();
        return new VerificacionCadena(eleccionId, bloques.size(), malo.isPresent() ? malo.getAsInt() : null,
                coincide, despues, ultimo);
    }
}
