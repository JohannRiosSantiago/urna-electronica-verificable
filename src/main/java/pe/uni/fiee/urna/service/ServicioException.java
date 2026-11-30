package pe.uni.fiee.urna.service;

/** Error con un mensaje apto para mostrar al usuario (sin detalles internos). */
public class ServicioException extends Exception {
    public ServicioException(String mensajeUsuario) { super(mensajeUsuario); }
    public ServicioException(String mensajeUsuario, Throwable causa) { super(mensajeUsuario, causa); }
}
