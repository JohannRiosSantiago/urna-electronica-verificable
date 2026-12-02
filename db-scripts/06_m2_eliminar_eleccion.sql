/* =====================================================================
   06_m2_eliminar_eleccion.sql : eliminar elecciones en BORRADOR (módulo M2)
   Ejecutar después de 05. Se puede repetir sin error.

   Mínimo privilegio: la app NO recibe permiso DELETE sobre urna.eleccion,
   padron.empadronado ni urna.custodio. Solo puede ejecutar este procedimiento,
   que verifica dentro de la BD que la elección siga en BORRADOR y sin votos.
   Aunque alguien tome control de la app, no puede borrar una elección abierta.
   ===================================================================== */
USE UrnaElectronica;
GO

/* Nuevo tipo de evento de seguridad */
IF OBJECT_ID('padron.CK_evento_tipo') IS NOT NULL
    ALTER TABLE padron.evento_seguridad DROP CONSTRAINT CK_evento_tipo;
GO
ALTER TABLE padron.evento_seguridad ADD CONSTRAINT CK_evento_tipo CHECK (tipo IN (
    'LOGIN_FALLIDO', 'CUENTA_BLOQUEADA', 'LOGIN_ADMIN', 'LOGIN_CUSTODIO',
    'ACCESO_DENEGADO', 'CUENTA_REGISTRADA', 'TOTP_ACTIVADO',
    'PADRON_CARGADO', 'ELECCION_CREADA', 'ELECCION_ELIMINADA', 'CLAVES_GENERADAS',
    'ELECCION_ABIERTA', 'ELECCION_CERRADA',
    'ESCRUTINIO_INICIADO', 'ESCRUTINIO_FALLIDO', 'ESCRUTINIO_COMPLETADO',
    'CADENA_VERIFICADA', 'CADENA_INVALIDA'));
GO

CREATE OR ALTER PROCEDURE urna.sp_eliminar_eleccion_borrador
    @eleccion_id INT
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;   -- ante cualquier error, se deshace todo

    BEGIN TRANSACTION;

    -- Bloquea la fila para que nadie la abra mientras se elimina
    IF NOT EXISTS (SELECT 1 FROM urna.eleccion WITH (UPDLOCK, HOLDLOCK)
                   WHERE eleccion_id = @eleccion_id AND estado = 'BORRADOR')
       OR EXISTS (SELECT 1 FROM urna.tablon WHERE eleccion_id = @eleccion_id)
       OR EXISTS (SELECT 1 FROM urna.credencial WHERE eleccion_id = @eleccion_id)
    BEGIN
        ROLLBACK TRANSACTION;
        SELECT CAST(0 AS BIT) AS eliminada;
        RETURN;
    END

    DELETE FROM padron.empadronado  WHERE eleccion_id = @eleccion_id;
    DELETE FROM padron.carga_padron WHERE eleccion_id = @eleccion_id;
    DELETE FROM urna.custodio       WHERE eleccion_id = @eleccion_id;
    DELETE FROM urna.opcion         WHERE eleccion_id = @eleccion_id;
    DELETE FROM urna.eleccion       WHERE eleccion_id = @eleccion_id;

    COMMIT TRANSACTION;
    SELECT CAST(1 AS BIT) AS eliminada;
END
GO

GRANT EXECUTE ON urna.sp_eliminar_eleccion_borrador TO rol_app_urna;
GO

/* Verificación: debe listar el procedimiento */
SELECT SCHEMA_NAME(schema_id) + '.' + name AS procedimiento FROM sys.procedures
WHERE name = 'sp_eliminar_eleccion_borrador';
GO
