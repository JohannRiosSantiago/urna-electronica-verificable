package pe.uni.fiee.urna.model;

/** Cuenta con rol CUSTODIO (para elegir a quién se reparte la clave). */
public record CuentaCustodio(int cuentaId, String codigoUni, String nombre, Integer indiceX) {
    @Override
    public String toString() {
        return (indiceX == null ? "" : "Fragmento " + indiceX + " → ") + codigoUni + "  " + nombre;
    }
}
