package pe.uni.fiee.urna.service;

import pe.uni.fiee.urna.crypto.AesGcm;
import pe.uni.fiee.urna.crypto.ArchivoFragmento;
import pe.uni.fiee.urna.crypto.Rsa;
import pe.uni.fiee.urna.crypto.Shamir;
import pe.uni.fiee.urna.dao.EleccionDAO;
import pe.uni.fiee.urna.dao.EventoDAO;
import pe.uni.fiee.urna.model.CuentaCustodio;
import pe.uni.fiee.urna.model.Eleccion;
import pe.uni.fiee.urna.model.Estamento;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.Facultad;
import pe.uni.fiee.urna.model.NuevaEleccion;
import pe.uni.fiee.urna.model.Opcion;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.model.UsuarioSesion;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Módulo M2: administración de elecciones. Todas las operaciones exigen el rol
 * ADMINISTRADOR (Autorizador) y validan el estado de la elección.
 */
public class EleccionService {

    public static final int MIN_OPCIONES = 2;
    private static final String MSJ_BD = "No se pudo completar la operación en la base de datos.";

    private final EleccionDAO dao;
    private final EventoDAO eventos;

    public EleccionService() {
        this(new EleccionDAO(), new EventoDAO());
    }

    public EleccionService(EleccionDAO dao, EventoDAO eventos) {
        this.dao = dao;
        this.eventos = eventos;
    }

    // ------------------------------------------------------------- consultas
    public List<Eleccion> listar() throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try { return dao.listar(); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public Eleccion buscar(int id) throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try {
            return dao.buscar(id).orElseThrow(() -> new ServicioException("La elección ya no existe."));
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public List<Opcion> opciones(int eleccionId) throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try { return dao.opciones(eleccionId); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public List<CuentaCustodio> cuentasCustodio() throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try { return dao.cuentasCustodio(); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public List<CuentaCustodio> custodiosAsignados(int eleccionId) throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try { return dao.custodiosAsignados(eleccionId); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    // -------------------------------------------------------------- creación
    public int crear(NuevaEleccion d) throws ServicioException {
        UsuarioSesion admin = Autorizador.requiere(Rol.ADMINISTRADOR);
        validar(d);
        try {
            int disponibles = dao.cuentasCustodio().size();
            if (d.n() > disponibles)
                throw new ServicioException("Solo hay " + disponibles + " cuentas con rol de custodio: n no puede ser mayor.");
            int[] padron = dao.contarPadron(d.estamentos(), d.facultadId());
            if (padron[0] + padron[1] == 0) throw new ServicioException("Con esos filtros nadie quedaría habilitado para votar.");
            if (d.ponderada() && (padron[0] == 0 || padron[1] == 0))
                throw new ServicioException("El voto ponderado necesita docentes y estudiantes en el padrón.");
            int id = dao.crear(d, admin.cuentaId());
            eventos.registrar(EventoDAO.Tipo.ELECCION_CREADA, admin.cuentaId(), "Elección " + id + ": " + d.nombre());
            return id;
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    static void validar(NuevaEleccion d) throws ServicioException {
        String nombre = d.nombre() == null ? "" : d.nombre().trim();
        if (nombre.length() < 5 || nombre.length() > 120)
            throw new ServicioException("El nombre debe tener entre 5 y 120 caracteres.");
        if (d.descripcion() != null && d.descripcion().length() > 400)
            throw new ServicioException("La descripción no puede pasar de 400 caracteres.");
        if (d.inicio() == null || d.fin() == null)
            throw new ServicioException("Indica la fecha y hora de inicio y de fin.");
        if (!d.fin().isAfter(d.inicio()))
            throw new ServicioException("La fecha de fin debe ser posterior a la de inicio.");
        if (d.k() < 2 || d.k() > d.n() || d.n() > 10)
            throw new ServicioException("El umbral debe cumplir 2 ≤ k ≤ n ≤ 10.");
        if (d.tipo() == null) throw new ServicioException("Elige el tipo de elección.");
        if (d.estamentos() == null || d.estamentos().isEmpty())
            throw new ServicioException("Elige al menos un estamento que vota.");
        if (d.tipo().porFacultad() && d.facultadId() == null)
            throw new ServicioException("Una elección de tipo «" + d.tipo() + "» debe ser de una facultad.");
        if ((d.pesoDocentes() == null) != (d.pesoEstudiantes() == null))
            throw new ServicioException("Indica los dos pesos de la ponderación o ninguno.");
        if (d.ponderada()) {
            if (d.pesoDocentes() < 1 || d.pesoDocentes() > 9 || d.pesoEstudiantes() < 1 || d.pesoEstudiantes() > 9)
                throw new ServicioException("Los pesos deben estar entre 1 y 9.");
            if (!d.estamentos().contains(Estamento.DOCENTE)
                    || !(d.estamentos().contains(Estamento.PREGRADO) || d.estamentos().contains(Estamento.POSGRADO)))
                throw new ServicioException("El voto ponderado necesita que voten docentes y estudiantes.");
        }
    }

    public List<Facultad> facultades() throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try { return dao.facultades(); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    /** Vista previa: {docentes, estudiantes} que quedarían en el padrón. */
    public int[] contarPadron(Set<Estamento> estamentos, Integer facultadId) throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try { return dao.contarPadron(estamentos, facultadId); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    // --------------------------------------------------------------- opciones
    public void agregarOpcion(int eleccionId, String nombre, String descripcion) throws ServicioException {
        UsuarioSesion admin = Autorizador.requiere(Rol.ADMINISTRADOR);
        String n = nombre == null ? "" : nombre.trim();
        if (n.length() < 2 || n.length() > 120) throw new ServicioException("El nombre de la lista debe tener entre 2 y 120 caracteres.");
        try {
            exigirEditable(dao.buscar(eleccionId).orElse(null));
            boolean repetida = dao.opciones(eleccionId).stream().anyMatch(o -> o.nombre().equalsIgnoreCase(n));
            if (repetida) throw new ServicioException("Ya existe una opción con ese nombre.");
            if (!dao.agregarOpcion(eleccionId, n, descripcion))
                throw new ServicioException("No se pudo agregar: la elección ya no está en borrador.");
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public void eliminarOpcion(int eleccionId, int opcionId) throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try {
            exigirEditable(dao.buscar(eleccionId).orElse(null));
            if (!dao.eliminarOpcion(eleccionId, opcionId))
                throw new ServicioException("No se pudo quitar la opción.");
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    private static void exigirEditable(Eleccion e) throws ServicioException {
        if (e == null) throw new ServicioException("La elección ya no existe.");
        if (e.estado() != EstadoEleccion.BORRADOR || e.tieneClaves())
            throw new ServicioException("Las opciones solo se pueden cambiar en borrador y antes de generar las claves.");
    }

    // ---------------------------------------------------- claves y fragmentos
    /**
     * Genera el par RSA-3072, cifra la privada con una clave AES aleatoria K, reparte K con
     * Shamir (k de n) y escribe un archivo .uev por custodio en la carpeta indicada.
     * La BD recibe solo la pública, la privada cifrada y el hash de cada fragmento.
     * @return rutas de los archivos generados.
     */
    public List<Path> generarClaves(int eleccionId, List<Integer> custodiosCuentaIds, Path carpeta)
            throws ServicioException {
        UsuarioSesion admin = Autorizador.requiere(Rol.ADMINISTRADOR);
        byte[] k = null, privada = null;
        List<Path> escritos = new ArrayList<>();
        try {
            Eleccion e = dao.buscar(eleccionId).orElseThrow(() -> new ServicioException("La elección ya no existe."));
            exigirEditable(e);
            if (dao.opciones(eleccionId).size() < MIN_OPCIONES)
                throw new ServicioException("Agrega al menos " + MIN_OPCIONES + " opciones antes de generar las claves.");
            if (e.empadronados() == 0) throw new ServicioException("La elección no tiene empadronados.");
            if (custodiosCuentaIds == null || custodiosCuentaIds.size() != e.n()
                    || new HashSet<>(custodiosCuentaIds).size() != e.n())
                throw new ServicioException("Elige exactamente " + e.n() + " custodios distintos.");
            Map<Integer, CuentaCustodio> validos = dao.cuentasCustodio().stream()
                    .collect(Collectors.toMap(CuentaCustodio::cuentaId, Function.identity()));
            if (!validos.keySet().containsAll(custodiosCuentaIds))
                throw new ServicioException("Alguno de los elegidos no tiene el rol de custodio.");
            if (carpeta == null || !Files.isDirectory(carpeta))
                throw new ServicioException("Elige una carpeta válida para guardar los fragmentos.");

            // 1. Claves
            KeyPair par = Rsa.generar();
            privada = par.getPrivate().getEncoded();
            k = AesGcm.nuevaClave();
            byte[] privadaCifrada = AesGcm.cifrar(k, privada, aad(eleccionId));
            List<Shamir.Fragmento> frags = Shamir.dividir(k, e.k(), e.n());

            // 2. Archivos (primero los archivos: si falla la BD, se borran)
            List<EleccionDAO.AsignacionCustodio> asignaciones = new ArrayList<>();
            for (int i = 0; i < e.n(); i++) {
                CuentaCustodio c = validos.get(custodiosCuentaIds.get(i));
                Shamir.Fragmento f = frags.get(i);
                String contenido = ArchivoFragmento.contenido(eleccionId, e.nombre(), e.k(), e.n(),
                        c.codigoUni() + " " + c.nombre(), f);
                Path archivo = carpeta.resolve("fragmento_E" + eleccionId + "_" + c.codigoUni() + ".uev");
                if (Files.exists(archivo)) throw new ServicioException("Ya existe " + archivo.getFileName() + " en esa carpeta.");
                Files.writeString(archivo, contenido, StandardCharsets.UTF_8);
                escritos.add(archivo);
                asignaciones.add(new EleccionDAO.AsignacionCustodio(c.cuentaId(), f.x(),
                        ArchivoFragmento.hash(ArchivoFragmento.lineaDatos(eleccionId, e.k(), f))));
            }

            // 3. Base de datos (transacción)
            dao.guardarClaves(eleccionId, par.getPublic().getEncoded(), privadaCifrada, asignaciones);
            eventos.registrar(EventoDAO.Tipo.CLAVES_GENERADAS, admin.cuentaId(),
                    "Elección " + eleccionId + ", umbral " + e.k() + " de " + e.n());
            return escritos;
        } catch (SQLException | IOException ex) {
            borrar(escritos);
            throw new ServicioException(ex instanceof IOException
                    ? "No se pudieron escribir los archivos de los fragmentos." : MSJ_BD, ex);
        } catch (ServicioException ex) {
            borrar(escritos);
            throw ex;
        } finally {
            if (k != null) Arrays.fill(k, (byte) 0);          // la clave K no queda en memoria
            if (privada != null) Arrays.fill(privada, (byte) 0);
        }
    }

    /** Datos asociados de AES-GCM: atan la clave privada cifrada a su elección. */
    public static byte[] aad(int eleccionId) {
        return ByteBuffer.allocate(4).putInt(eleccionId).array();
    }

    private static void borrar(List<Path> archivos) {
        for (Path p : archivos) {
            try { Files.deleteIfExists(p); } catch (IOException ignorada) { /* se intenta con los demás */ }
        }
    }

    // ----------------------------------------------------------- eliminar
    /**
     * Elimina una elección que sigue en BORRADOR (nunca una abierta, cerrada o escrutada:
     * esas se conservan para la auditoría).
     * @return true si la elección ya tenía fragmentos generados (hay que borrar los .uev).
     */
    public boolean eliminar(int eleccionId) throws ServicioException {
        UsuarioSesion admin = Autorizador.requiere(Rol.ADMINISTRADOR);
        try {
            Eleccion e = dao.buscar(eleccionId).orElseThrow(() -> new ServicioException("La elección ya no existe."));
            if (e.estado() != EstadoEleccion.BORRADOR)
                throw new ServicioException("Solo se pueden eliminar elecciones en borrador. Una elección que ya se "
                        + "abrió se conserva para la auditoría.");
            if (!dao.eliminarBorrador(eleccionId))
                throw new ServicioException("No se pudo eliminar: la elección cambió de estado. Actualiza la lista.");
            eventos.registrar(EventoDAO.Tipo.ELECCION_ELIMINADA, admin.cuentaId(),
                    "Elección " + eleccionId + ": " + e.nombre());
            return e.tieneClaves();
        } catch (SQLException ex) { throw new ServicioException(MSJ_BD, ex); }
    }

    // ------------------------------------------------------------ estados
    public void abrir(int eleccionId) throws ServicioException {
        UsuarioSesion admin = Autorizador.requiere(Rol.ADMINISTRADOR);
        try {
            Eleccion e = dao.buscar(eleccionId).orElseThrow(() -> new ServicioException("La elección ya no existe."));
            if (e.estado() != EstadoEleccion.BORRADOR) throw new ServicioException("Solo se puede abrir una elección en borrador.");
            if (!e.tieneClaves()) throw new ServicioException("Primero genera las claves y reparte los fragmentos.");
            if (!dao.cambiarEstado(eleccionId, EstadoEleccion.BORRADOR, EstadoEleccion.ABIERTA))
                throw new ServicioException("La elección cambió de estado. Actualiza la lista.");
            eventos.registrar(EventoDAO.Tipo.ELECCION_ABIERTA, admin.cuentaId(), "Elección " + eleccionId);
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public void cerrar(int eleccionId) throws ServicioException {
        UsuarioSesion admin = Autorizador.requiere(Rol.ADMINISTRADOR);
        try {
            if (!dao.cambiarEstado(eleccionId, EstadoEleccion.ABIERTA, EstadoEleccion.CERRADA))
                throw new ServicioException("Solo se puede cerrar una elección abierta.");
            eventos.registrar(EventoDAO.Tipo.ELECCION_CERRADA, admin.cuentaId(), "Elección " + eleccionId);
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }
}
