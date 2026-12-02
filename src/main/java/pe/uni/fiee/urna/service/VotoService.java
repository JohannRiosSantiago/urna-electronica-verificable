package pe.uni.fiee.urna.service;

import pe.uni.fiee.urna.crypto.Aleatorio;
import pe.uni.fiee.urna.crypto.Boleta;
import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.crypto.Rsa;
import pe.uni.fiee.urna.dao.EleccionDAO;
import pe.uni.fiee.urna.dao.VotoDAO;
import pe.uni.fiee.urna.model.Comprobante;
import pe.uni.fiee.urna.model.EleccionVotante;
import pe.uni.fiee.urna.model.Opcion;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.model.UsuarioSesion;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Módulo M3: emisión del voto.
 * - Al abrir la papeleta se emite una credencial de un solo uso: el token vive solo en
 *   memoria y la BD guarda su SHA-256, sin el nombre del votante.
 * - Al votar, la boleta se cifra (Boleta) y se registra en una sola transacción (VotoDAO).
 */
public class VotoService {
    private static final String MSJ_BD = "No se pudo completar la operación en la base de datos.";

    private final VotoDAO dao;
    private final EleccionDAO elecciones;
    /** eleccionId → token de la credencial (solo en memoria, se borra al votar o salir). */
    private final Map<Integer, byte[]> credenciales = new HashMap<>();

    public VotoService() {
        this(new VotoDAO(), new EleccionDAO());
    }

    public VotoService(VotoDAO dao, EleccionDAO elecciones) {
        this.dao = dao;
        this.elecciones = elecciones;
    }

    public List<EleccionVotante> misElecciones() throws ServicioException {
        UsuarioSesion u = Autorizador.requiere(Rol.VOTANTE);
        try { return dao.misElecciones(u.persona().id()); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    /** Busca la elección entre las del votante (así nadie abre una papeleta ajena). */
    public EleccionVotante miEleccion(int eleccionId) throws ServicioException {
        return misElecciones().stream().filter(e -> e.eleccionId() == eleccionId).findFirst()
                .orElseThrow(() -> new ServicioException("No estás empadronado en esta elección."));
    }

    /** Abre la papeleta: emite la credencial y devuelve las opciones. */
    public synchronized List<Opcion> abrirPapeleta(int eleccionId) throws ServicioException {
        UsuarioSesion u = Autorizador.requiere(Rol.VOTANTE);
        EleccionVotante e = miEleccion(eleccionId);
        if (e.yaVoto()) throw new ServicioException("Ya votaste en esta elección.");
        if (!e.puedeVotar()) throw new ServicioException("La votación no está abierta.");
        byte[] token = Aleatorio.bytes(32);
        try {
            if (!dao.emitirCredencial(eleccionId, u.persona().id(), sha256(token)))
                throw new ServicioException("No se pudo emitir tu credencial: la votación cambió de estado.");
            olvidar(eleccionId);
            credenciales.put(eleccionId, token);
            return elecciones.opciones(eleccionId);
        } catch (SQLException ex) { throw new ServicioException(MSJ_BD, ex); }
    }

    /** Emite el voto. Devuelve el comprobante con el código de seguimiento. */
    public synchronized Comprobante votar(int eleccionId, Opcion opcion) throws ServicioException {
        UsuarioSesion u = Autorizador.requiere(Rol.VOTANTE);
        if (opcion == null) throw new ServicioException("Marca una opción antes de votar.");
        if (opcion.eleccionId() != eleccionId) throw new ServicioException("La opción no pertenece a esta elección.");
        byte[] token = credenciales.get(eleccionId);
        if (token == null) throw new ServicioException("Tu papeleta expiró. Vuelve a abrirla.");
        EleccionVotante e = miEleccion(eleccionId);
        try {
            PublicKey publica = Rsa.publicaDe(dao.clavePublica(eleccionId)
                    .orElseThrow(() -> new ServicioException("La votación ya no está abierta.")));
            String grupoTablon = e.ponderada() ? e.grupo().name() : null;
            Boleta.Cifrada boleta = Boleta.cifrar(publica, eleccionId, opcion.id(), grupoTablon);
            String codigo = CadenaVotos.nuevoCodigo();
            VotoDAO.VotoRegistrado r = dao.registrarVoto(eleccionId, u.persona().id(), sha256(token), opcion.id(),
                    e.grupo(), grupoTablon, codigo, boleta);
            olvidar(eleccionId);
            // No se registra un evento de seguridad del voto: su hora, junto al orden del
            // tablón, permitiría saber quién votó qué.
            return new Comprobante(eleccionId, e.nombre(), CadenaVotos.legible(codigo), r.secuencia(),
                    CadenaVotos.hex(r.hashBloque()));
        } catch (VotoDAO.VotoRechazado ex) {
            olvidar(eleccionId);
            throw new ServicioException(ex.getMessage());
        } catch (SQLException ex) {
            throw new ServicioException(MSJ_BD, ex);
        }
    }

    /** Borra de la memoria la credencial de una elección. */
    public synchronized void olvidar(int eleccionId) {
        byte[] t = credenciales.remove(eleccionId);
        if (t != null) Arrays.fill(t, (byte) 0);
    }

    /** Al cerrar sesión: no queda ninguna credencial en memoria. */
    public synchronized void olvidarTodo() {
        credenciales.values().forEach(t -> Arrays.fill(t, (byte) 0));
        credenciales.clear();
    }

    static byte[] sha256(byte[] b) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(b);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
