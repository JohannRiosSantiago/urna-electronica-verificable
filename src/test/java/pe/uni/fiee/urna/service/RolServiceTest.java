package pe.uni.fiee.urna.service;

import org.junit.jupiter.api.Test;
import pe.uni.fiee.urna.model.CuentaRoles;
import pe.uni.fiee.urna.model.Rol;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Reglas puras de la pantalla de roles (CIB-24). */
class RolServiceTest {

    private static CuentaRoles cuenta(Rol... roles) {
        return new CuentaRoles(1, "20990001A", "Carla Mendoza", "carla.mendoza.r@uni.pe", true, true, Set.of(roles));
    }

    @Test
    void normalizaYValidaElCodigoUni() throws Exception {
        assertEquals("20234055K", RolService.normalizarCodigo(" 20234055k "));
        assertThrows(ServicioException.class, () -> RolService.normalizarCodigo("2023405K"));
        assertThrows(ServicioException.class, () -> RolService.normalizarCodigo("20234055"));
        assertThrows(ServicioException.class, () -> RolService.normalizarCodigo("' OR 1=1 --"));
        assertThrows(ServicioException.class, () -> RolService.normalizarCodigo(null));
    }

    @Test
    void avisaSeparacionDeFunciones() {
        assertTrue(RolService.advertencia(cuenta(Rol.VOTANTE, Rol.ADMINISTRADOR), Rol.CUSTODIO).isPresent());
        assertTrue(RolService.advertencia(cuenta(Rol.VOTANTE, Rol.CUSTODIO), Rol.ADMINISTRADOR).isPresent());
        assertTrue(RolService.advertencia(cuenta(Rol.VOTANTE), Rol.CUSTODIO).isEmpty());
        assertTrue(RolService.advertencia(cuenta(Rol.VOTANTE), Rol.ADMINISTRADOR).isEmpty());
    }

    @Test
    void textoDeRolesOrdenado() {
        assertEquals("VOTANTE, ADMINISTRADOR, CUSTODIO",
                cuenta(Rol.CUSTODIO, Rol.VOTANTE, Rol.ADMINISTRADOR).rolesTexto());
    }
}
