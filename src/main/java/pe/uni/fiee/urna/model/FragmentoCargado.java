package pe.uni.fiee.urna.model;

import java.math.BigInteger;

/**
 * Fragmento .uev que un custodio entregó para el escrutinio, ya validado contra el hash
 * guardado en urna.custodio. Vive solo en memoria mientras dura la pantalla de escrutinio.
 */
public record FragmentoCargado(String archivo, int cuentaId, String codigoUni, String custodio,
                               int x, BigInteger y) {
    @Override
    public String toString() {
        return "✔ Fragmento " + x + " → " + codigoUni + "  " + custodio + "   (" + archivo + ")";
    }
}
