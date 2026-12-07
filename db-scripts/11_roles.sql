/* =====================================================================
   11_roles.sql — Gestión de roles desde la app (CIB-24)
   Ejecutar después de 10. Se puede correr más de una vez (idempotente).

   - Agrega los eventos ROL_ASIGNADO y ROL_QUITADO al registro de seguridad.
   - La app ya tiene SELECT, INSERT y DELETE sobre padron.cuenta_rol (02_permisos).
     Las reglas (no quitar el último administrador, no dejar una urna sin
     custodio) se verifican dentro de la misma sentencia DELETE.
   ===================================================================== */
USE UrnaElectronica;
GO

IF OBJECT_ID('padron.CK_evento_tipo') IS NOT NULL
    ALTER TABLE padron.evento_seguridad DROP CONSTRAINT CK_evento_tipo;
GO
ALTER TABLE padron.evento_seguridad ADD CONSTRAINT CK_evento_tipo CHECK (tipo IN (
    'LOGIN_FALLIDO', 'CUENTA_BLOQUEADA', 'LOGIN_ADMIN', 'LOGIN_CUSTODIO',
    'ACCESO_DENEGADO', 'CUENTA_REGISTRADA', 'TOTP_ACTIVADO',
    'PADRON_CARGADO', 'ELECCION_CREADA', 'ELECCION_ELIMINADA', 'CLAVES_GENERADAS',
    'ELECCION_ABIERTA', 'ELECCION_CERRADA',
    'ESCRUTINIO_INICIADO', 'ESCRUTINIO_FALLIDO', 'ESCRUTINIO_COMPLETADO',
    'CADENA_VERIFICADA', 'CADENA_INVALIDA',
    'ROL_ASIGNADO', 'ROL_QUITADO'));
GO

/* ---- Comprobación: cuentas con roles especiales ---- */
SELECT p.codigo_uni, p.nombres + N' ' + p.apellido_paterno AS nombre, r.nombre AS rol
FROM padron.cuenta_rol cr
JOIN padron.rol r     ON r.rol_id = cr.rol_id
JOIN padron.cuenta c  ON c.cuenta_id = cr.cuenta_id
JOIN padron.persona p ON p.persona_id = c.persona_id
WHERE cr.rol_id IN (2, 3)
ORDER BY r.rol_id, p.codigo_uni;
GO
