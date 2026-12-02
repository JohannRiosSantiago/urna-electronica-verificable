package pe.uni.fiee.urna.service;

import org.junit.jupiter.api.Test;
import pe.uni.fiee.urna.model.Estamento;
import pe.uni.fiee.urna.model.NuevaEleccion;
import pe.uni.fiee.urna.model.TipoEleccion;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Validaciones del formulario de elección (no necesitan base de datos). */
class EleccionServiceValidacionTest {
    private static final LocalDateTime T = LocalDateTime.of(2026, 12, 10, 8, 0);
    private static final Set<Estamento> TODOS = EnumSet.allOf(Estamento.class);

    private static NuevaEleccion e(String nombre, LocalDateTime fin, int k, int n, TipoEleccion tipo,
                                   Integer facultad, Set<Estamento> est, Integer pd, Integer pe) {
        return new NuevaEleccion(nombre, null, T, fin, k, n, tipo, facultad, est, pd, pe, true);
    }

    @Test
    void aceptaRectorPonderadoYTercioDeFacultad() {
        assertDoesNotThrow(() -> EleccionService.validar(
                e("Elección de Rector", T.plusHours(9), 2, 3, TipoEleccion.RECTOR, null, TODOS, 2, 1)));
        assertDoesNotThrow(() -> EleccionService.validar(
                e("Tercio FIEE 2026", T.plusHours(9), 2, 3, TipoEleccion.TERCIO_FACULTAD, 5,
                        EnumSet.of(Estamento.PREGRADO), null, null)));
    }

    @Test
    void rechazaDatosBasicosInvalidos() {
        assertThrows(ServicioException.class, () -> EleccionService.validar(
                e("abc", T.plusHours(9), 2, 3, TipoEleccion.OTRA, null, TODOS, null, null)));
        assertThrows(ServicioException.class, () -> EleccionService.validar(
                e("Elección X", T.minusHours(1), 2, 3, TipoEleccion.OTRA, null, TODOS, null, null)));
        assertThrows(ServicioException.class, () -> EleccionService.validar(
                e("Elección X", T.plusHours(9), 4, 3, TipoEleccion.OTRA, null, TODOS, null, null)));
        assertThrows(ServicioException.class, () -> EleccionService.validar(
                e("Elección X", T.plusHours(9), 2, 3, TipoEleccion.OTRA, null, Set.of(), null, null)));
    }

    @Test
    void decanoYTercioDeFacultadExigenFacultad() {
        assertThrows(ServicioException.class, () -> EleccionService.validar(
                e("Decano FIEE", T.plusHours(9), 2, 3, TipoEleccion.DECANO, null, TODOS, 2, 1)));
    }

    @Test
    void ponderacionValida() {
        // solo un peso
        assertThrows(ServicioException.class, () -> EleccionService.validar(
                e("Elección X", T.plusHours(9), 2, 3, TipoEleccion.OTRA, null, TODOS, 2, null)));
        // ponderado sin docentes
        assertThrows(ServicioException.class, () -> EleccionService.validar(
                e("Elección X", T.plusHours(9), 2, 3, TipoEleccion.OTRA, null,
                        EnumSet.of(Estamento.PREGRADO), 2, 1)));
        // peso fuera de rango
        assertThrows(ServicioException.class, () -> EleccionService.validar(
                e("Elección X", T.plusHours(9), 2, 3, TipoEleccion.OTRA, null, TODOS, 0, 1)));
    }
}
