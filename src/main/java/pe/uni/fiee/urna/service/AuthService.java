package pe.uni.fiee.urna.service;

import pe.uni.fiee.urna.crypto.AesGcm;
import pe.uni.fiee.urna.crypto.Base32;
import pe.uni.fiee.urna.crypto.PasswordHasher;
import pe.uni.fiee.urna.crypto.Totp;
import pe.uni.fiee.urna.dao.CuentaDAO;
import pe.uni.fiee.urna.dao.EventoDAO;
import pe.uni.fiee.urna.dao.PersonaDAO;
import pe.uni.fiee.urna.model.Cuenta;
import pe.uni.fiee.urna.model.Persona;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.model.UsuarioSesion;
import pe.uni.fiee.urna.util.Config;
import pe.uni.fiee.urna.util.Sesion;

import java.nio.ByteBuffer;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Autenticación en dos pasos: contraseña (PBKDF2) + código TOTP.
 * Reglas OWASP aplicadas: mensaje genérico, bloqueo por intentos, comparación en
 * tiempo constante, secreto TOTP cifrado, registro de eventos sin datos sensibles.
 */
public class AuthService {

    public enum Paso { VERIFICAR_TOTP, ACTIVAR_TOTP }

    public static final int MAX_INTENTOS = 5;
    public static final int MINUTOS_BLOQUEO = 15;
    public static final int MIN_LONGITUD_PASSWORD = 10;
    public static final int MAX_LONGITUD_PASSWORD = 64;
    static final String EMISOR_TOTP = "UNI Urna Electronica";

    private static final Pattern CODIGO_UNI = Pattern.compile("\\d{8}[A-Z]");
    private static final String MSJ_GENERICO = "Código o contraseña incorrectos.";
    private static final String MSJ_BLOQUEADA =
            "Cuenta bloqueada temporalmente por intentos fallidos. Intenta en " + MINUTOS_BLOQUEO + " minutos.";
    private static final String MSJ_BD = "No se pudo conectar con la base de datos. Avisa al administrador.";

    // Hash ficticio: si el código no existe se calcula igual un PBKDF2, para que el
    // tiempo de respuesta no revele qué códigos tienen cuenta.
    private static final byte[] SAL_FICTICIA = new byte[PasswordHasher.BYTES_SAL];
    private static final byte[] HASH_FICTICIO = new byte[PasswordHasher.BYTES_HASH];

    private final CuentaDAO cuentas;
    private final PersonaDAO personas;
    private final EventoDAO eventos;

    /** Cuenta que pasó la contraseña pero aún no el TOTP (no es una sesión). */
    private Cuenta pendiente;
    private byte[] secretoEnActivacion;

    public AuthService() {
        this(new CuentaDAO(), new PersonaDAO(), new EventoDAO());
    }

    public AuthService(CuentaDAO cuentas, PersonaDAO personas, EventoDAO eventos) {
        this.cuentas = cuentas;
        this.personas = personas;
        this.eventos = eventos;
    }

    // ------------------------------------------------------------------ paso 1
    public synchronized Paso iniciarSesion(String codigo, char[] password) throws ServicioException {
        try {
            String cod = normalizarCodigo(codigo);
            if (cod == null || password == null || password.length == 0) throw new ServicioException(MSJ_GENERICO);

            Cuenta c = cuentas.buscarPorCodigo(cod).orElse(null);
            if (c == null || !c.activa()) {
                PasswordHasher.verificar(password, SAL_FICTICIA, PasswordHasher.ITERACIONES, HASH_FICTICIO);
                eventos.registrar(EventoDAO.Tipo.LOGIN_FALLIDO, null, "Código sin cuenta activa: " + cod);
                throw new ServicioException(MSJ_GENERICO);
            }
            if (c.bloqueada()) throw new ServicioException(MSJ_BLOQUEADA);

            if (!PasswordHasher.verificar(password, c.passwordSal(), c.passwordIteraciones(), c.passwordHash())) {
                registrarFallo(c, "Contraseña incorrecta");
                throw new ServicioException(MSJ_GENERICO);
            }
            pendiente = c;
            secretoEnActivacion = null;
            return c.totpActivo() ? Paso.VERIFICAR_TOTP : Paso.ACTIVAR_TOTP;
        } catch (SQLException e) {
            throw new ServicioException(MSJ_BD, e);
        } finally {
            PasswordHasher.limpiar(password);
        }
    }

    // ------------------------------------------------------------------ paso 2
    public synchronized UsuarioSesion verificarTotp(String codigoTotp) throws ServicioException {
        Cuenta c = exigirPendiente();
        try {
            byte[] secreto = descifrarSecreto(c);
            if (!Totp.verificar(secreto, limpiarCodigoTotp(codigoTotp), Instant.now())) {
                registrarFallo(c, "Código TOTP incorrecto");
                throw new ServicioException("Código de verificación incorrecto.");
            }
            return completarLogin(c);
        } catch (SQLException e) {
            throw new ServicioException(MSJ_BD, e);
        }
    }

    // ------------------------------------------------------ activación de TOTP
    /** Genera el secreto que el usuario registrará en su app autenticadora. */
    public synchronized DatosActivacion prepararActivacionTotp() throws ServicioException {
        Cuenta c = exigirPendiente();
        if (c.totpActivo()) throw new ServicioException("La verificación en dos pasos ya está activa.");
        if (secretoEnActivacion == null) secretoEnActivacion = Totp.nuevoSecreto();
        String cuenta = c.persona().correo();
        return new DatosActivacion(agrupar(Base32.codificar(secretoEnActivacion)),
                Totp.uriOtpauth(EMISOR_TOTP, cuenta, secretoEnActivacion), cuenta);
    }

    public synchronized UsuarioSesion confirmarActivacionTotp(String codigoTotp) throws ServicioException {
        Cuenta c = exigirPendiente();
        if (secretoEnActivacion == null) throw new ServicioException("Primero genera el código de activación.");
        try {
            if (!Totp.verificar(secretoEnActivacion, limpiarCodigoTotp(codigoTotp), Instant.now())) {
                throw new ServicioException("El código no coincide. Revisa que la hora de tu celular sea correcta.");
            }
            byte[] cifrado = AesGcm.cifrar(claveTotp(), secretoEnActivacion, aad(c.id()));
            cuentas.activarTotp(c.id(), cifrado);
            eventos.registrar(EventoDAO.Tipo.TOTP_ACTIVADO, c.id(), null);
            secretoEnActivacion = null;
            return completarLogin(c);
        } catch (SQLException e) {
            throw new ServicioException(MSJ_BD, e);
        }
    }

    // ---------------------------------------------------------------- registro
    /** Un empadronado crea su cuenta: el código y el correo deben coincidir con el padrón. */
    public void registrar(String codigo, String correo, char[] password, char[] confirmacion)
            throws ServicioException {
        try {
            String cod = normalizarCodigo(codigo);
            String mail = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
            validarPassword(password, confirmacion, cod);

            Persona p = cod == null ? null : personas.buscarPorCodigo(cod).orElse(null);
            if (p == null || !p.correo().equalsIgnoreCase(mail) || !personas.perteneceAlPadron(p.id())) {
                throw new ServicioException("Los datos no coinciden con el padrón.");
            }
            if (cuentas.existeParaPersona(p.id())) {
                throw new ServicioException("Esta persona ya tiene una cuenta. Inicia sesión.");
            }
            PasswordHasher.Hash h = PasswordHasher.generar(password);
            int id = cuentas.crear(p.id(), h.hash(), h.sal(), h.iteraciones(), Rol.VOTANTE);
            eventos.registrar(EventoDAO.Tipo.CUENTA_REGISTRADA, id, null);
        } catch (SQLException e) {
            throw new ServicioException(MSJ_BD, e);
        } finally {
            PasswordHasher.limpiar(password);
            PasswordHasher.limpiar(confirmacion);
        }
    }

    public synchronized void cancelar() {
        pendiente = null;
        secretoEnActivacion = null;
    }

    public synchronized void cerrarSesion() {
        cancelar();
        Servicios.VOTOS.olvidarTodo();   // ninguna credencial de voto queda en memoria
        Sesion.cerrar();
    }

    // ---------------------------------------------------------------- internos
    private UsuarioSesion completarLogin(Cuenta c) throws SQLException {
        cuentas.reiniciarIntentos(c.id());
        Set<Rol> roles = cuentas.roles(c.id());
        UsuarioSesion u = new UsuarioSesion(c.id(), c.persona(), roles);
        Sesion.iniciar(u);
        pendiente = null;
        // Solo se registran los ingresos del personal; los de votantes no (secreto del voto).
        if (roles.contains(Rol.ADMINISTRADOR)) eventos.registrar(EventoDAO.Tipo.LOGIN_ADMIN, c.id(), null);
        else if (roles.contains(Rol.CUSTODIO)) eventos.registrar(EventoDAO.Tipo.LOGIN_CUSTODIO, c.id(), null);
        return u;
    }

    private void registrarFallo(Cuenta c, String motivo) throws SQLException {
        boolean bloqueada = cuentas.registrarFallo(c.id(), MAX_INTENTOS, MINUTOS_BLOQUEO);
        eventos.registrar(EventoDAO.Tipo.LOGIN_FALLIDO, c.id(), motivo);
        if (bloqueada) {
            eventos.registrar(EventoDAO.Tipo.CUENTA_BLOQUEADA, c.id(), MINUTOS_BLOQUEO + " minutos");
            pendiente = null;
        }
    }

    private Cuenta exigirPendiente() throws ServicioException {
        if (pendiente == null) throw new ServicioException("Tu sesión expiró. Vuelve a ingresar.");
        return pendiente;
    }

    private byte[] descifrarSecreto(Cuenta c) throws ServicioException {
        try {
            return AesGcm.descifrar(claveTotp(), c.totpSecretoCifrado(), aad(c.id()));
        } catch (SecurityException e) {           // falla de forma segura: no se deja pasar
            throw new ServicioException("No se pudo verificar la cuenta. Avisa al administrador.", e);
        }
    }

    private static byte[] claveTotp() throws ServicioException {
        try {
            byte[] k = Base64.getDecoder().decode(Config.get("totp.clave"));
            if (k.length != AesGcm.BYTES_CLAVE) throw new IllegalStateException("totp.clave debe tener 32 bytes");
            return k;
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new ServicioException("Configuración incompleta (totp.clave). Avisa al administrador.", e);
        }
    }

    /** Ata el secreto cifrado a su cuenta: copiarlo a otra fila hace fallar el descifrado. */
    private static byte[] aad(int cuentaId) {
        return ByteBuffer.allocate(4).putInt(cuentaId).array();
    }

    static String normalizarCodigo(String codigo) {
        if (codigo == null) return null;
        String c = codigo.trim().toUpperCase(Locale.ROOT);
        return CODIGO_UNI.matcher(c).matches() ? c : null;   // lista blanca
    }

    private static String limpiarCodigoTotp(String s) {
        return s == null ? null : s.replace(" ", "").trim();
    }

    static void validarPassword(char[] p, char[] conf, String codigo) throws ServicioException {
        if (p == null || p.length < MIN_LONGITUD_PASSWORD)
            throw new ServicioException("La contraseña debe tener al menos " + MIN_LONGITUD_PASSWORD + " caracteres.");
        if (p.length > MAX_LONGITUD_PASSWORD)
            throw new ServicioException("La contraseña no puede pasar de " + MAX_LONGITUD_PASSWORD + " caracteres.");
        if (!java.util.Arrays.equals(p, conf))
            throw new ServicioException("Las contraseñas no coinciden.");
        if (codigo != null && new String(p).toUpperCase(Locale.ROOT).contains(codigo))
            throw new ServicioException("La contraseña no puede contener tu código UNI.");
    }

    private static String agrupar(String s) {
        return s.replaceAll("(.{4})(?!$)", "$1 ");
    }

    /** Lo que se muestra al activar el TOTP. */
    public record DatosActivacion(String secretoLegible, String uriOtpauth, String cuenta) { }
}
