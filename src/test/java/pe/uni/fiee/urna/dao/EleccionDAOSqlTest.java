package pe.uni.fiee.urna.dao;

import org.junit.jupiter.api.Test;
import pe.uni.fiee.urna.model.Estamento;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

/** El SQL del padrón se arma solo con textos fijos y un "?" por estamento filtrado. */
class EleccionDAOSqlTest {

    private static long parametros(String sql) { return sql.chars().filter(c -> c == '?').count(); }

    @Test
    void sinFacultadNoLlevaParametros() {
        String sql = EleccionDAO.sqlPadron(EnumSet.allOf(Estamento.class), false);
        assertEquals(0L, parametros(sql));
        assertTrue(sql.contains("padron.docente") && sql.contains("padron.estudiante_posgrado"), sql);
    }

    @Test
    void conFacultadUnParametroPorEstamento() {
        assertEquals(3L, parametros(EleccionDAO.sqlPadron(EnumSet.allOf(Estamento.class), true)));
        String sql = EleccionDAO.sqlPadron(EnumSet.of(Estamento.PREGRADO), true);
        assertEquals(1L, parametros(sql));
        assertFalse(sql.contains("padron.docente"), sql);
    }
}
