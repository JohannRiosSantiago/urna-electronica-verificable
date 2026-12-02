package pe.uni.fiee.urna.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Una elección vista por un votante empadronado en ella. */
public record EleccionVotante(int eleccionId, String nombre, TipoEleccion tipo, String facultadSigla,
                              LocalDateTime inicio, LocalDateTime fin, EstadoEleccion estadoEleccion,
                              String estadoVotante, GrupoVoto grupo, boolean ponderada) {

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public boolean yaVoto() { return "VOTO".equals(estadoVotante); }

    public boolean puedeVotar() { return estadoEleccion == EstadoEleccion.ABIERTA && !yaVoto(); }

    public String situacion() {
        if (yaVoto()) return "Ya votaste";
        return switch (estadoEleccion) {
            case ABIERTA -> "Votación abierta";
            case BORRADOR -> "Aún no se abre";
            case CERRADA, ESCRUTADA -> "Votación cerrada (no votaste)";
        };
    }

    public String periodo() { return F.format(inicio) + " – " + F.format(fin); }

    @Override
    public String toString() { return nombre + "  —  " + situacion(); }
}
