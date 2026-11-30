package pe.uni.fiee.urna.service;

import pe.uni.fiee.urna.dao.EventoDAO;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.model.UsuarioSesion;
import pe.uni.fiee.urna.util.Sesion;

import java.util.Arrays;
import java.util.Optional;

/**
 * Control de acceso CENTRALIZADO y "denegar por defecto" (OWASP A01).
 * Todo servicio protegido llama a requiere(...) antes de hacer algo; ocultar un
 * botón en la vista no es suficiente.
 */
public final class Autorizador {
    private static final EventoDAO EVENTOS = new EventoDAO();

    private Autorizador() { }

    public static UsuarioSesion requiere(Rol... permitidos) {
        Optional<UsuarioSesion> u = Sesion.actual();
        if (u.isPresent() && Arrays.stream(permitidos).anyMatch(r -> u.get().roles().contains(r))) {
            return u.get();
        }
        EVENTOS.registrar(EventoDAO.Tipo.ACCESO_DENEGADO, u.map(UsuarioSesion::cuentaId).orElse(null),
                "Requiere " + Arrays.toString(permitidos));
        throw new AccesoDenegadoException();
    }
}
