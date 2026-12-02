package pe.uni.fiee.urna.service;

import pe.uni.fiee.urna.crypto.ArchivoFragmento;
import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.crypto.Shamir;
import pe.uni.fiee.urna.dao.EleccionDAO;
import pe.uni.fiee.urna.dao.EscrutinioDAO;
import pe.uni.fiee.urna.dao.EventoDAO;
import pe.uni.fiee.urna.model.Eleccion;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.FilaResultado;
import pe.uni.fiee.urna.model.FragmentoCargado;
import pe.uni.fiee.urna.model.Opcion;
import pe.uni.fiee.urna.model.ResultadoEscrutinio;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.model.UsuarioSesion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Módulo M4: escrutinio k de n. Lo pueden ejecutar el administrador o un custodio, pero
 * nadie puede abrir la urna solo: hacen falta k archivos .uev de custodios distintos,
 * cada uno validado contra el hash guardado en urna.custodio.
 *
 * Pasos: validar fragmentos → verificar la cadena del tablón → comprobar que hay tantos
 * bloques como votantes → reconstruir la clave privada → descifrar y contar → guardar
 * (CERRADA → ESCRUTADA) en una transacción.
 */
public class EscrutinioService {

    private static final String MSJ_BD = "No se pudo completar la operación en la base de datos.";
    private static final long MAX_BYTES_FRAGMENTO = 8 * 1024;

    private final EscrutinioDAO dao;
    private final EleccionDAO elecciones;
    private final EventoDAO eventos;

    public EscrutinioService() {
        this(new EscrutinioDAO(), new EleccionDAO(), new EventoDAO());
    }

    public EscrutinioService(EscrutinioDAO dao, EleccionDAO elecciones, EventoDAO eventos) {
        this.dao = dao;
        this.elecciones = elecciones;
        this.eventos = eventos;
    }

    // ------------------------------------------------------------ consultas
    /** Elecciones cerradas (listas para escrutar) o ya escrutadas (para ver resultados). */
    public List<Eleccion> elecciones() throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR, Rol.CUSTODIO);
        try {
            return elecciones.listar().stream()
                    .filter(e -> e.estado() == EstadoEleccion.CERRADA || e.estado() == EstadoEleccion.ESCRUTADA)
                    .toList();
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public Eleccion buscar(int eleccionId) throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR, Rol.CUSTODIO);
        try {
            return elecciones.buscar(eleccionId).orElseThrow(() -> new ServicioException("La elección ya no existe."));
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    /** Resultado guardado de una elección ESCRUTADA. */
    public ResultadoEscrutinio resultado(int eleccionId) throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR, Rol.CUSTODIO);
        try {
            Eleccion e = buscar(eleccionId);
            ResultadoEscrutinio r = dao.resultado(eleccionId)
                    .orElseThrow(() -> new ServicioException("Esta elección todavía no tiene escrutinio."));
            return conVeredicto(r, e);
        } catch (SQLException ex) { throw new ServicioException(MSJ_BD, ex); }
    }

    // ------------------------------------------------------------ fragmentos
    /**
     * Lee un archivo .uev y lo valida: que sea de esta elección, que su hash coincida con el
     * de un custodio asignado y que ese custodio no haya entregado ya su fragmento.
     */
    public FragmentoCargado cargarFragmento(int eleccionId, Path archivo, List<FragmentoCargado> yaCargados)
            throws ServicioException {
        UsuarioSesion u = Autorizador.requiere(Rol.ADMINISTRADOR, Rol.CUSTODIO);
        String nombre = archivo.getFileName().toString();
        String contenido;
        try {
            if (!Files.isRegularFile(archivo) || Files.size(archivo) > MAX_BYTES_FRAGMENTO)
                throw new ServicioException("«" + nombre + "» no es un archivo de fragmento válido.");
            contenido = Files.readString(archivo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ServicioException("No se pudo leer «" + nombre + "».", e);
        }
        try {
            ArchivoFragmento.Datos d;
            try {
                d = ArchivoFragmento.leer(contenido);
            } catch (IllegalArgumentException e) {
                throw new ServicioException("«" + nombre + "» no es un archivo de fragmento válido.");
            }
            if (d.eleccionId() != eleccionId)
                throw new ServicioException("«" + nombre + "» es de la elección #" + d.eleccionId()
                        + ", no de la elección #" + eleccionId + ".");
            EscrutinioDAO.CustodioFragmento c = custodioDe(eleccionId, d);
            if (c == null) {
                eventos.registrar(EventoDAO.Tipo.ESCRUTINIO_FALLIDO, u.cuentaId(),
                        "Elección " + eleccionId + ": fragmento no reconocido (" + nombre + ")");
                throw new ServicioException("«" + nombre + "» no coincide con ningún fragmento entregado para esta "
                        + "elección. Puede estar alterado o ser de otra generación de claves.");
            }
            if (yaCargados.stream().anyMatch(f -> f.cuentaId() == c.cuentaId()))
                throw new ServicioException("El fragmento de " + c.codigoUni() + " ya está cargado.");
            return new FragmentoCargado(nombre, c.cuentaId(), c.codigoUni(), c.nombre(),
                    d.fragmento().x(), d.fragmento().y());
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    /** Custodio cuyo hash coincide con el del fragmento (y con el mismo índice x), o null. */
    private EscrutinioDAO.CustodioFragmento custodioDe(int eleccionId, ArchivoFragmento.Datos d) throws SQLException {
        byte[] hash = ArchivoFragmento.hash(ArchivoFragmento.lineaDatos(d.eleccionId(), d.k(), d.fragmento()));
        return dao.custodios(eleccionId).stream()
                .filter(c -> c.indiceX() == d.fragmento().x() && MessageDigest.isEqual(c.hashFragmento(), hash))
                .findFirst().orElse(null);
    }

    // ------------------------------------------------------------- escrutinio
    public ResultadoEscrutinio escrutar(int eleccionId, List<FragmentoCargado> fragmentos) throws ServicioException {
        UsuarioSesion u = Autorizador.requiere(Rol.ADMINISTRADOR, Rol.CUSTODIO);
        try {
            Eleccion e = buscar(eleccionId);
            if (e.estado() != EstadoEleccion.CERRADA)
                throw new ServicioException("Solo se puede escrutar una elección CERRADA (está " + e.estado() + ").");

            // 1. Fragmentos: se vuelven a validar contra la BD (no se confía en la pantalla)
            List<Shamir.Fragmento> frags = validarFragmentos(e, fragmentos);
            eventos.registrar(EventoDAO.Tipo.ESCRUTINIO_INICIADO, u.cuentaId(),
                    "Elección " + eleccionId + " con " + frags.size() + " fragmentos");

            // 2. Cadena del tablón
            List<CadenaVotos.Bloque> bloques = dao.bloques(eleccionId);
            OptionalInt malo = CadenaVotos.primerBloqueInvalido(eleccionId, bloques);
            if (malo.isPresent()) {
                eventos.registrar(EventoDAO.Tipo.CADENA_INVALIDA, u.cuentaId(),
                        "Elección " + eleccionId + ": falla el bloque " + malo.getAsInt());
                throw new ServicioException("El tablón fue alterado: la cadena se rompe en el bloque n.º "
                        + malo.getAsInt() + ". No se publica ningún resultado.");
            }
            eventos.registrar(EventoDAO.Tipo.CADENA_VERIFICADA, u.cuentaId(),
                    "Elección " + eleccionId + ": " + bloques.size() + " bloques");

            // 3. Tantos votos como votantes (nadie agregó ni quitó boletas)
            int votantes = dao.votantes(eleccionId);
            if (votantes != bloques.size()) {
                eventos.registrar(EventoDAO.Tipo.ESCRUTINIO_FALLIDO, u.cuentaId(), "Elección " + eleccionId
                        + ": " + bloques.size() + " bloques y " + votantes + " votantes");
                throw new ServicioException("El tablón tiene " + bloques.size() + " votos pero el padrón registra "
                        + votantes + " votantes. No se publica ningún resultado.");
            }

            // 4. Clave privada y 5. conteo
            byte[] privadaCifrada = dao.clavePrivadaCifrada(eleccionId)
                    .orElseThrow(() -> new ServicioException("La elección no tiene clave privada guardada."));
            PrivateKey privada;
            try {
                privada = Escrutador.abrirClavePrivada(eleccionId, privadaCifrada, frags);
            } catch (SecurityException | IllegalArgumentException ex) {
                eventos.registrar(EventoDAO.Tipo.ESCRUTINIO_FALLIDO, u.cuentaId(),
                        "Elección " + eleccionId + ": no se pudo reconstruir la clave");
                throw new ServicioException("Con estos fragmentos no se pudo reconstruir la clave de la urna.");
            }
            List<Opcion> opciones = elecciones.opciones(eleccionId);
            Set<Integer> ids = opciones.stream().map(Opcion::id).collect(Collectors.toSet());
            Escrutador.Conteo conteo = Escrutador.contar(privada, eleccionId, e.ponderada(), bloques, ids);
            List<FilaResultado> filas = Escrutador.calcular(opciones, conteo, e.pesoDocentes(), e.pesoEstudiantes());
            int blancos = filas.stream().filter(FilaResultado::votoBlanco).mapToInt(FilaResultado::votos).sum();

            ResultadoEscrutinio r = new ResultadoEscrutinio(eleccionId, LocalDateTime.now(), conteo.total(), blancos,
                    conteo.rechazados(), true, bloques.isEmpty() ? null : bloques.get(bloques.size() - 1).hashBloque(),
                    e.ponderada(), filas,
                    fragmentos.stream().map(f -> f.codigoUni() + "  " + f.custodio()).toList(), null);

            // 6. Guardar (CERRADA → ESCRUTADA)
            List<Integer> participantes = fragmentos.stream().map(FragmentoCargado::cuentaId).toList();
            if (!dao.guardar(r, u.cuentaId(), participantes))
                throw new ServicioException("La elección cambió de estado (¿ya fue escrutada?). Actualiza la lista.");
            eventos.registrar(EventoDAO.Tipo.ESCRUTINIO_COMPLETADO, u.cuentaId(), "Elección " + eleccionId + ": "
                    + r.totalVotos() + " votos, " + r.votosRechazados() + " rechazados");
            return conVeredicto(r, e);
        } catch (SQLException ex) { throw new ServicioException(MSJ_BD, ex); }
    }

    private List<Shamir.Fragmento> validarFragmentos(Eleccion e, List<FragmentoCargado> cargados)
            throws ServicioException, SQLException {
        if (cargados == null || cargados.size() < e.k())
            throw new ServicioException("Se necesitan los fragmentos de al menos " + e.k() + " custodios distintos.");
        List<EscrutinioDAO.CustodioFragmento> custodios = dao.custodios(e.id());
        Set<Integer> cuentas = new HashSet<>();
        for (FragmentoCargado f : cargados) {
            Shamir.Fragmento sf = new Shamir.Fragmento(f.x(), f.y());
            byte[] hash = ArchivoFragmento.hash(ArchivoFragmento.lineaDatos(e.id(), e.k(), sf));
            boolean ok = custodios.stream().anyMatch(c -> c.cuentaId() == f.cuentaId() && c.indiceX() == f.x()
                    && MessageDigest.isEqual(c.hashFragmento(), hash));
            if (!ok || !cuentas.add(f.cuentaId()))
                throw new ServicioException("El fragmento de " + f.codigoUni() + " no es válido para esta elección.");
        }
        return cargados.stream().map(f -> new Shamir.Fragmento(f.x(), f.y())).toList();
    }

    private ResultadoEscrutinio conVeredicto(ResultadoEscrutinio r, Eleccion e) {
        return new ResultadoEscrutinio(r.eleccionId(), r.fecha(), r.totalVotos(), r.votosBlanco(), r.votosRechazados(),
                r.cadenaValida(), r.hashUltimoBloque(), r.ponderada(), r.filas(), r.custodios(),
                Escrutador.veredicto(e.tipo(), r.filas(), r.votosValidos()));
    }
}
