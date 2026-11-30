/* =====================================================================
   02_permisos.sql : usuario de MÍNIMO PRIVILEGIO para la aplicación
   (OWASP: la app no se conecta como "sa" ni como administrador)

   IMPORTANTE: cambia la contraseña de abajo SOLO en tu copia local y
   ponla en db.properties (que está en .gitignore). No la subas a GitHub.
   ===================================================================== */

USE master;
GO
IF SUSER_ID(N'app_urna') IS NULL
    CREATE LOGIN app_urna WITH PASSWORD = N'CAMBIAR_esta_clave_2026!',
        DEFAULT_DATABASE = UrnaElectronica, CHECK_POLICY = ON;
GO

USE UrnaElectronica;
GO
IF USER_ID(N'app_urna') IS NULL
    CREATE USER app_urna FOR LOGIN app_urna;
GO
IF DATABASE_PRINCIPAL_ID(N'rol_app_urna') IS NULL
    CREATE ROLE rol_app_urna;
GO
ALTER ROLE rol_app_urna ADD MEMBER app_urna;
GO

/* --- Esquema padron --- */
GRANT SELECT                 ON padron.rol              TO rol_app_urna;
GRANT SELECT                 ON padron.facultad          TO rol_app_urna;
GRANT SELECT                 ON padron.especialidad      TO rol_app_urna;
GRANT SELECT, INSERT         ON padron.programa_posgrado TO rol_app_urna;
GRANT SELECT, INSERT, UPDATE ON padron.persona          TO rol_app_urna;
GRANT SELECT, INSERT, UPDATE ON padron.docente          TO rol_app_urna;
GRANT SELECT, INSERT, UPDATE ON padron.estudiante_pregrado TO rol_app_urna;
GRANT SELECT, INSERT, UPDATE ON padron.estudiante_posgrado TO rol_app_urna;
GRANT SELECT                 ON padron.v_persona_estamento TO rol_app_urna;
GRANT SELECT, INSERT, UPDATE ON padron.cuenta           TO rol_app_urna;
GRANT SELECT, INSERT, DELETE ON padron.cuenta_rol       TO rol_app_urna;
GRANT SELECT, INSERT         ON padron.carga_padron     TO rol_app_urna;
GRANT SELECT, INSERT         ON padron.empadronado      TO rol_app_urna;
GRANT UPDATE (estado)        ON padron.empadronado      TO rol_app_urna;  -- solo la columna estado
GRANT SELECT, INSERT         ON padron.evento_seguridad TO rol_app_urna;  -- registro: solo agregar

/* --- Esquema urna --- */
GRANT SELECT, INSERT, UPDATE         ON urna.eleccion   TO rol_app_urna;
GRANT SELECT, INSERT, UPDATE, DELETE ON urna.opcion     TO rol_app_urna;
GRANT SELECT, INSERT                 ON urna.custodio   TO rol_app_urna;
GRANT SELECT, INSERT                 ON urna.credencial TO rol_app_urna;
GRANT UPDATE (usada)                 ON urna.credencial TO rol_app_urna;
GRANT SELECT, INSERT                 ON urna.tablon     TO rol_app_urna;  -- solo agregar: sin UPDATE/DELETE
GRANT SELECT, INSERT                 ON urna.escrutinio TO rol_app_urna;
GRANT SELECT, INSERT                 ON urna.escrutinio_participante TO rol_app_urna;
GRANT SELECT, INSERT                 ON urna.resultado  TO rol_app_urna;
GRANT SELECT ON urna.v_tablon_publico    TO rol_app_urna;
GRANT SELECT ON urna.v_resultado_publico TO rol_app_urna;
GO

/* Comprobación rápida (debe FALLAR con error de permisos):
   EXECUTE AS USER = 'app_urna';
   DELETE FROM urna.tablon;      -- 229: permiso DELETE denegado
   REVERT;
*/
