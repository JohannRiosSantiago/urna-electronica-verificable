package pe.uni.fiee.urna.dao;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** La lista de administradores y custodios salía vacía porque el SQL quedaba "c.cuenta_idWHERE". */
class RolDAOSqlTest {

    @Test
    void laConsultaDeRolesSeparaElWhere() {
        String sql = RolDAO.SQL_CON_ROLES;
        assertTrue(sql.contains("= c.cuenta_id WHERE"), sql);
        assertFalse(sql.matches("(?s).*[A-Za-z0-9_)]WHERE.*"), sql);
        assertTrue(sql.contains(" ORDER BY p.codigo_uni"), sql);
    }
}
