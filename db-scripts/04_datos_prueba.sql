/* =====================================================================
   04_datos_prueba.sql : cuentas de personal de PRUEBA y elecciones de prueba
   Ejecutar DESPUÉS de 03_datos_padron.sql.

   Cuentas de prueba, personas FICTICIAS (contraseña de todas: Prueba#2026)
     - 20990001A  administrador   carla.mendoza.r@uni.pe
     - 20990002B  custodio        luis.paredes.s@uni.pe
     - 20990003C  custodio        rosa.huaman.q@uni.pe
     - 20990004D  custodio        jorge.castillo.v@uni.pe
   Hash: PBKDF2-HMAC-SHA256, 600000 iteraciones, 32 bytes, contraseña en UTF-8
   (compatible con SecretKeyFactory "PBKDF2WithHmacSHA256" de Java).
   El TOTP queda desactivado: la app debe pedir activarlo en el primer ingreso.
   ===================================================================== */

USE UrnaElectronica;
GO
SET NOCOUNT ON;

BEGIN TRANSACTION;

/* --- Personal de prueba (no son docentes ni alumnos: no van a ningún subtipo) --- */
INSERT INTO padron.persona (codigo_uni, apellido_paterno, apellido_materno, nombres, correo) VALUES
 ('20990001A', N'MENDOZA',  N'RIOS',   N'CARLA', 'carla.mendoza.r@uni.pe'),
 ('20990002B', N'PAREDES',  N'SOTO',   N'LUIS',  'luis.paredes.s@uni.pe'),
 ('20990003C', N'HUAMAN',   N'QUISPE', N'ROSA',  'rosa.huaman.q@uni.pe'),
 ('20990004D', N'CASTILLO', N'VEGA',   N'JORGE', 'jorge.castillo.v@uni.pe');

INSERT INTO padron.cuenta (persona_id, password_hash, password_sal, password_iteraciones)
SELECT p.persona_id, v.hash, v.sal, 600000
FROM (VALUES
 ('20990001A', 0xBA85F0C429C3AAF04EA95CB980A6242C90F6DB1ACE4D4DD332185E68004D7DAD, 0x05CD422E0A0DFFE5614967E382876292),
 ('20990002B', 0x1AC33F1933CE6330176DF954B6A37FB9B95DC8B4F772F424DCA84BA4F3873B08, 0x219121208BA0BD520937E48D6B4D5EF5),
 ('20990003C', 0x9DD80AD97D89369BB18FA318680F099F031CE1AD477DBFDE32FDCD6AAFD895CE, 0xDDFFD0013E57F100036293B8CB23B797),
 ('20990004D', 0x3B49A2525FFFF5065DBDBF7E3EB211054DFFCCD06B3B5C9F653A10878C3E9FE5, 0xA0F8BB5E7F95C321A1FDEB841E35602E)
) AS v(codigo, hash, sal)
JOIN padron.persona p ON p.codigo_uni = v.codigo;

INSERT INTO padron.cuenta_rol (cuenta_id, rol_id)
SELECT c.cuenta_id, CASE WHEN p.codigo_uni = '20990001A' THEN 2 ELSE 3 END
FROM padron.cuenta c JOIN padron.persona p ON p.persona_id = c.persona_id
WHERE p.codigo_uni LIKE '2099%';

DECLARE @admin INT = (SELECT c.cuenta_id FROM padron.cuenta c
                      JOIN padron.persona p ON p.persona_id = c.persona_id
                      WHERE p.codigo_uni = '20990001A');

/* --- Elección 1: representantes estudiantiles (pregrado + posgrado) --- */
INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
VALUES (N'Elección de prueba — Representantes estudiantiles 2026',
        N'Elección ficticia para desarrollo y pruebas. Votan pregrado y posgrado.',
        '2026-12-10T08:00:00', '2026-12-10T17:00:00', 2, 3, @admin);
DECLARE @e1 INT = SCOPE_IDENTITY();

INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
 (@e1, 1, N'Lista 1 — Unidad UNI',        N'Lista ficticia de prueba', 0),
 (@e1, 2, N'Lista 2 — Ingeniería Viva',   N'Lista ficticia de prueba', 0),
 (@e1, 3, N'Voto en blanco',              NULL,                        1);

INSERT INTO padron.empadronado (eleccion_id, persona_id)
SELECT @e1, persona_id FROM padron.estudiante_pregrado
UNION
SELECT @e1, persona_id FROM padron.estudiante_posgrado;

/* --- Elección 2: representantes docentes --- */
INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
VALUES (N'Elección de prueba — Representantes docentes 2026',
        N'Elección ficticia para desarrollo y pruebas. Votan los docentes ordinarios.',
        '2026-12-11T08:00:00', '2026-12-11T17:00:00', 2, 3, @admin);
DECLARE @e2 INT = SCOPE_IDENTITY();

INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
 (@e2, 1, N'Lista A — Docencia e Investigación', N'Lista ficticia de prueba', 0),
 (@e2, 2, N'Lista B — UNI Siglo XXI',             N'Lista ficticia de prueba', 0),
 (@e2, 3, N'Voto en blanco',                       NULL,                        1);

-- Todos los docentes del listado. Si el reglamento excluye a los docentes con licencia,
-- agreguen:  WHERE licencia IS NULL
INSERT INTO padron.empadronado (eleccion_id, persona_id)
SELECT @e2, persona_id FROM padron.docente;

COMMIT TRANSACTION;
GO

/* Verificación */
SELECT e.eleccion_id, e.nombre, e.estado,
       (SELECT COUNT(*) FROM padron.empadronado x WHERE x.eleccion_id = e.eleccion_id) AS empadronados
FROM urna.eleccion e;

SELECT p.codigo_uni, p.correo, r.nombre AS rol
FROM padron.persona p
JOIN padron.cuenta c      ON c.persona_id = p.persona_id
JOIN padron.cuenta_rol cr ON cr.cuenta_id = c.cuenta_id
JOIN padron.rol r         ON r.rol_id = cr.rol_id;
GO
