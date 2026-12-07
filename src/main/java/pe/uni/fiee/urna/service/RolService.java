package pe.uni.fiee.urna.service;

import pe.uni.fiee.urna.dao.EventoDAO;
import pe.uni.fiee.urna.dao.RolDAO;
import pe.uni.fiee.urna.model.CuentaRoles;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.model.UsuarioSesion;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Gestión de los roles ADMINISTRADOR y CUSTODIO (CIB-24). Solo el administrador.
 * Reglas:
 * - nadie se quita su propio rol de administrador, y siempre queda al menos uno activo;
 * - no se quita CUSTODIO a quien tiene un fragmento de una elección sin escrutar
 *   (sin él, la urna podría no abrirse);
 * - se avisa cuando una misma persona sería administrador y custodio (separación de funciones);
 * - cada cambio queda en evento_seguridad.
 * Los cambios valen desde el próximo inicio de sesión de esa cuenta.
 */
public class RolService {

    private static final String MSJ_BD = "No se pudo completar la operación en la base de datos.";
    private static final Pattern CODIGO = Pattern.compile("\\d{8}[A-Z]");

    private final RolDAO dao;
    private final EventoDAO eventos;

    public RolService() { this(new RolDAO(), new EventoDAO()); }

    public RolService(RolDAO dao, EventoDAO eventos) {
        this.dao = dao;
        this.eventos = eventos;
    }

    public List<CuentaRoles> cuentasConRoles() throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        try { return dao.conRolesEspeciales(); } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public CuentaRoles buscar(String codigoUni) throws ServicioException {
        Autorizador.requiere(Rol.ADMINISTRADOR);
        String c = normalizarCodigo(codigoUni);
        try {
            return dao.buscar(c).orElseThrow(() -> new ServicioException(
                    "No hay una cuenta registrada con el código " + c + ". La persona debe registrarse primero."));
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    static String normalizarCodigo(String codigo) throws ServicioException {
        String c = codigo == null ? "" : codigo.trim().toUpperCase(Locale.ROOT);
        if (!CODIGO.matcher(c).matches())
            throw new ServicioException("El código UNI tiene 8 dígitos y una letra, por ejemplo 20234055K.");
        return c;
    }

    /** Aviso de separación de funciones, o vacío si no hay conflicto. */
    public static Optional<String> advertencia(CuentaRoles c, Rol nuevo) {
        if (nuevo == Rol.CUSTODIO && c.tiene(Rol.ADMINISTRADOR))
            return Optional.of(c.codigoUni() + " ya es ADMINISTRADOR. Si también es custodio, una misma persona "
                    + "organiza la elección y guarda parte de la clave de la urna.");
        if (nuevo == Rol.ADMINISTRADOR && c.tiene(Rol.CUSTODIO))
            return Optional.of(c.codigoUni() + " ya es CUSTODIO. Si también es administrador, una misma persona "
                    + "organiza la elección y guarda parte de la clave de la urna.");
        return Optional.empty();
    }

    public void asignar(String codigoUni, Rol rol) throws ServicioException {
        UsuarioSesion admin = Autorizador.requiere(Rol.ADMINISTRADOR);
        exigirGestionable(rol);
        CuentaRoles c = buscar(codigoUni);
        if (!c.activa()) throw new ServicioException("La cuenta de " + c.codigoUni() + " está desactivada.");
        try {
            if (!dao.asignar(c.cuentaId(), rol))
                throw new ServicioException(c.codigoUni() + " ya tiene el rol " + rol + ".");
            eventos.registrar(EventoDAO.Tipo.ROL_ASIGNADO, admin.cuentaId(), c.codigoUni() + " +" + rol);
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    public void quitar(String codigoUni, Rol rol) throws ServicioException {
        UsuarioSesion admin = Autorizador.requiere(Rol.ADMINISTRADOR);
        exigirGestionable(rol);
        CuentaRoles c = buscar(codigoUni);
        if (!c.tiene(rol)) throw new ServicioException(c.codigoUni() + " no tiene el rol " + rol + ".");
        if (rol == Rol.ADMINISTRADOR && c.cuentaId() == admin.cuentaId())
            throw new ServicioException("No puedes quitarte tu propio rol de administrador. Pídeselo a otro administrador.");
        try {
            if (!dao.quitar(c.cuentaId(), rol)) {
                if (rol == Rol.ADMINISTRADOR)
                    throw new ServicioException("Debe quedar al menos otro administrador activo.");
                int n = dao.fragmentosPendientes(c.cuentaId());
                throw new ServicioException(c.codigoUni() + " guarda un fragmento de " + n + " elección(es) sin "
                        + "escrutar. Sin su fragmento la urna podría no abrirse: quítale el rol después del escrutinio.");
            }
            eventos.registrar(EventoDAO.Tipo.ROL_QUITADO, admin.cuentaId(), c.codigoUni() + " -" + rol);
        } catch (SQLException e) { throw new ServicioException(MSJ_BD, e); }
    }

    private static void exigirGestionable(Rol rol) throws ServicioException {
        if (rol != Rol.ADMINISTRADOR && rol != Rol.CUSTODIO)
            throw new ServicioException("Desde aquí solo se gestionan los roles ADMINISTRADOR y CUSTODIO.");
    }
}
