package pe.uni.fiee.urna.model;

/** Fila de padron.persona. */
public record Persona(int id, String codigoUni, String apellidoPaterno, String apellidoMaterno,
                      String nombres, String correo) {

    public String nombreCompleto() {
        return nombres + " " + apellidoPaterno + (apellidoMaterno == null ? "" : " " + apellidoMaterno);
    }
}
