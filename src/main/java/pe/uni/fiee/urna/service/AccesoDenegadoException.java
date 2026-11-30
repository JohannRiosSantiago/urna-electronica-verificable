package pe.uni.fiee.urna.service;

public class AccesoDenegadoException extends RuntimeException {
    public AccesoDenegadoException() { super("No tienes permiso para realizar esta acción."); }
}
