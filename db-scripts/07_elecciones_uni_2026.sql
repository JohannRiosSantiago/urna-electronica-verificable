/* =====================================================================
   07_elecciones_uni_2026.sql : elecciones de PRUEBA de la UNI (13 en total)
   Ejecutar después de 01–06. Si una elección con el mismo nombre ya existe, se omite.

   - Rector: votan docentes + pregrado + posgrado. 3 listas numeradas del 1 al 10.
   - TEUNI (Tercio Estudiantil Universitario): votan pregrado + posgrado. 4 listas.
   - Tercio Estudiantil de Facultad (una por cada una de las 11 facultades): votan solo
     los estudiantes de PREGRADO de esa facultad. 2 o 3 listas.
   Todas las listas son ficticias ("Lista N", N < 100) y llevan "Voto en blanco" (número 99).
   Quedan en BORRADOR y sin claves: el administrador genera las claves y los fragmentos
   desde la app (Administración → Generar claves y fragmentos) y luego abre la votación.
   ===================================================================== */
USE UrnaElectronica;
GO
SET NOCOUNT ON;
SET XACT_ABORT ON;

DECLARE @admin INT = (SELECT c.cuenta_id FROM padron.cuenta c
                      JOIN padron.persona p ON p.persona_id = c.persona_id
                      WHERE p.codigo_uni = '20990001A');
IF @admin IS NULL THROW 50001, 'Falta la cuenta administradora 20990001A: ejecuta primero 04_datos_prueba.sql', 1;

DECLARE @id INT;

/* ---------------------------------------------------------------- Elección de Rector UNI 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Elección de Rector UNI 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Elección de Rector UNI 2026', N'Votan docentes, estudiantes de pregrado y de posgrado.', '2026-12-15T08:00:00', '2026-12-15T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 2, N'Lista 2', N'Lista ficticia de prueba', 0),
         (@id, 6, N'Lista 6', N'Lista ficticia de prueba', 0),
         (@id, 10, N'Lista 10', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT persona_id FROM padron.docente
        UNION SELECT persona_id FROM padron.estudiante_pregrado
        UNION SELECT persona_id FROM padron.estudiante_posgrado
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Elección del Tercio Estudiantil Universitario (TEUNI) 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Elección del Tercio Estudiantil Universitario (TEUNI) 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Elección del Tercio Estudiantil Universitario (TEUNI) 2026', N'Votan los estudiantes de pregrado y de posgrado de toda la UNI.', '2026-12-16T08:00:00', '2026-12-16T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 39, N'Lista 39', N'Lista ficticia de prueba', 0),
         (@id, 82, N'Lista 82', N'Lista ficticia de prueba', 0),
         (@id, 87, N'Lista 87', N'Lista ficticia de prueba', 0),
         (@id, 90, N'Lista 90', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT persona_id FROM padron.estudiante_pregrado
        UNION SELECT persona_id FROM padron.estudiante_posgrado
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FAUA 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FAUA 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FAUA 2026', N'Votan los estudiantes de pregrado de la FAUA.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 73, N'Lista 73', N'Lista ficticia de prueba', 0),
         (@id, 81, N'Lista 81', N'Lista ficticia de prueba', 0),
         (@id, 84, N'Lista 84', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FAUA'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FC 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FC 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FC 2026', N'Votan los estudiantes de pregrado de la FC.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 11, N'Lista 11', N'Lista ficticia de prueba', 0),
         (@id, 41, N'Lista 41', N'Lista ficticia de prueba', 0),
         (@id, 89, N'Lista 89', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FC'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIA 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIA 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIA 2026', N'Votan los estudiantes de pregrado de la FIA.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 25, N'Lista 25', N'Lista ficticia de prueba', 0),
         (@id, 47, N'Lista 47', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIA'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIC 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIC 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIC 2026', N'Votan los estudiantes de pregrado de la FIC.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 12, N'Lista 12', N'Lista ficticia de prueba', 0),
         (@id, 68, N'Lista 68', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIC'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIEE 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIEE 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIEE 2026', N'Votan los estudiantes de pregrado de la FIEE.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 37, N'Lista 37', N'Lista ficticia de prueba', 0),
         (@id, 51, N'Lista 51', N'Lista ficticia de prueba', 0),
         (@id, 97, N'Lista 97', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIEE'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIEECS 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIEECS 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIEECS 2026', N'Votan los estudiantes de pregrado de la FIEECS.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 43, N'Lista 43', N'Lista ficticia de prueba', 0),
         (@id, 55, N'Lista 55', N'Lista ficticia de prueba', 0),
         (@id, 56, N'Lista 56', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIEECS'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIGMM 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIGMM 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIGMM 2026', N'Votan los estudiantes de pregrado de la FIGMM.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 20, N'Lista 20', N'Lista ficticia de prueba', 0),
         (@id, 76, N'Lista 76', N'Lista ficticia de prueba', 0),
         (@id, 92, N'Lista 92', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIGMM'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIIS 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIIS 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIIS 2026', N'Votan los estudiantes de pregrado de la FIIS.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 22, N'Lista 22', N'Lista ficticia de prueba', 0),
         (@id, 79, N'Lista 79', N'Lista ficticia de prueba', 0),
         (@id, 82, N'Lista 82', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIIS'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIM 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIM 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIM 2026', N'Votan los estudiantes de pregrado de la FIM.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 29, N'Lista 29', N'Lista ficticia de prueba', 0),
         (@id, 47, N'Lista 47', N'Lista ficticia de prueba', 0),
         (@id, 69, N'Lista 69', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIM'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIPGNP 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIPGNP 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIPGNP 2026', N'Votan los estudiantes de pregrado de la FIPGNP.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 14, N'Lista 14', N'Lista ficticia de prueba', 0),
         (@id, 57, N'Lista 57', N'Lista ficticia de prueba', 0),
         (@id, 58, N'Lista 58', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIPGNP'
    ) AS t;
    COMMIT TRANSACTION;
END

/* ---------------------------------------------------------------- Tercio Estudiantil de Facultad FIQT 2026 */
IF NOT EXISTS (SELECT 1 FROM urna.eleccion WHERE nombre = N'Tercio Estudiantil de Facultad FIQT 2026')
BEGIN
    BEGIN TRANSACTION;
    INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k, total_custodios_n, creada_por)
    VALUES (N'Tercio Estudiantil de Facultad FIQT 2026', N'Votan los estudiantes de pregrado de la FIQT.', '2026-12-17T08:00:00', '2026-12-17T17:00:00', 2, 3, @admin);
    SET @id = SCOPE_IDENTITY();

    INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco) VALUES
         (@id, 22, N'Lista 22', N'Lista ficticia de prueba', 0),
         (@id, 62, N'Lista 62', N'Lista ficticia de prueba', 0),
         (@id, 65, N'Lista 65', N'Lista ficticia de prueba', 0),
         (@id, 99, N'Voto en blanco', NULL, 1);

    INSERT INTO padron.empadronado (eleccion_id, persona_id)
    SELECT @id, persona_id FROM (
        SELECT ep.persona_id FROM padron.estudiante_pregrado ep
              JOIN padron.especialidad es ON es.codigo = ep.especialidad_codigo
              JOIN padron.facultad f ON f.facultad_id = es.facultad_id
              WHERE f.sigla = 'FIQT'
    ) AS t;
    COMMIT TRANSACTION;
END

GO

/* Verificación */
SELECT e.eleccion_id, e.nombre, e.estado,
       (SELECT COUNT(*) FROM urna.opcion o WHERE o.eleccion_id = e.eleccion_id AND o.es_voto_blanco = 0) AS listas,
       (SELECT STRING_AGG(o.nombre, ', ') WITHIN GROUP (ORDER BY o.numero)
          FROM urna.opcion o WHERE o.eleccion_id = e.eleccion_id AND o.es_voto_blanco = 0) AS listas_detalle,
       (SELECT COUNT(*) FROM padron.empadronado x WHERE x.eleccion_id = e.eleccion_id) AS empadronados
FROM urna.eleccion e
WHERE e.nombre LIKE N'%2026' AND (e.nombre LIKE N'Elección de Rector%' OR e.nombre LIKE N'%Tercio%')
ORDER BY e.eleccion_id;
GO
