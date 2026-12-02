package pe.uni.fiee.urna.service;

import org.junit.jupiter.api.Test;
import pe.uni.fiee.urna.model.Estamento;
import pe.uni.fiee.urna.model.NuevaEleccion;

import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Validaciones del formulario de elección (no necesitan base de datos). */
class EleccionServiceValidacionTest {
    private static final LocalDateTime T = LocalDateTime.of(2026, 12, 10, 8, 0);

    private static NuevaEleccion e(String nombre, LocalDateTime fin, int k, int n, Set<Estamento> est) {
        return new NuevaEleccion(nombre, null, T, fin, k, n, est, true);
    }

    @Test
    void aceptaUnaEleccionValida() {
        assertDoesNotThrow(() -> EleccionService.validar(e("Elección estudiantil", T.plusHours(9), 2, 3, Set.of(Estamento.PREGRADO))));
    }

    @Test
    void rechazaDatosInvalidos() {
        assertThrows(ServicioException.class, () -> EleccionService.validar(e("abc", T.plusHours(9), 2, 3, Set.of(Estamento.PREGRADO))));
        assertThrows(ServicioException.class, () -> EleccionService.validar(e("Elección X", T.minusHours(1), 2, 3, Set.of(Estamento.PREGRADO))));
        assertThrows(ServicioException.class, () -> EleccionService.validar(e("Elección X", T.plusHours(9), 1, 3, Set.of(Estamento.PREGRADO))));
        assertThrows(ServicioException.class, () -> EleccionService.validar(e("Elección X", T.plusHours(9), 4, 3, Set.of(Estamento.PREGRADO))));
        assertThrows(ServicioException.class, () -> EleccionService.validar(e("Elección X", T.plusHours(9), 2, 3, Set.of())));
    }
}
