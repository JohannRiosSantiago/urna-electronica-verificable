/* =====================================================================
   09_m4_escrutinio.sql — Módulo M4: escrutinio k de n
   Ejecutar después de 08. Se puede correr más de una vez (idempotente).

   - urna.resultado guarda, además del total, los votos por estamento (solo en
     elecciones ponderadas) y el porcentaje sobre los votos válidos (ponderado
     según la Ley 30220 cuando corresponde).
   - urna.escrutinio guarda cuántos votos fueron en blanco y cuántas boletas
     se rechazaron (no se pudieron descifrar o no eran válidas).
   - La vista pública de resultados muestra esas columnas.
   ===================================================================== */
USE UrnaElectronica;
GO

/* ---- urna.resultado ---- */
IF COL_LENGTH('urna.resultado', 'votos_docentes') IS NULL
    ALTER TABLE urna.resultado ADD votos_docentes INT NULL;
IF COL_LENGTH('urna.resultado', 'votos_estudiantes') IS NULL
    ALTER TABLE urna.resultado ADD votos_estudiantes INT NULL;
IF COL_LENGTH('urna.resultado', 'porcentaje') IS NULL
    ALTER TABLE urna.resultado ADD porcentaje DECIMAL(7,4) NULL;   -- NULL para el voto en blanco
GO

IF OBJECT_ID('urna.CK_resultado_estamentos') IS NULL
    ALTER TABLE urna.resultado ADD CONSTRAINT CK_resultado_estamentos CHECK (
        (votos_docentes IS NULL AND votos_estudiantes IS NULL)
        OR (votos_docentes >= 0 AND votos_estudiantes >= 0 AND votos_docentes + votos_estudiantes = votos));
IF OBJECT_ID('urna.CK_resultado_porcentaje') IS NULL
    ALTER TABLE urna.resultado ADD CONSTRAINT CK_resultado_porcentaje CHECK (
        porcentaje IS NULL OR (porcentaje >= 0 AND porcentaje <= 100));
GO

/* ---- urna.escrutinio ---- */
IF COL_LENGTH('urna.escrutinio', 'votos_blanco') IS NULL
    ALTER TABLE urna.escrutinio ADD votos_blanco INT NOT NULL
        CONSTRAINT DF_escrutinio_blanco DEFAULT 0;
IF COL_LENGTH('urna.escrutinio', 'votos_rechazados') IS NULL
    ALTER TABLE urna.escrutinio ADD votos_rechazados INT NOT NULL
        CONSTRAINT DF_escrutinio_rechazados DEFAULT 0;
GO

IF OBJECT_ID('urna.CK_escrutinio_conteos') IS NULL
    ALTER TABLE urna.escrutinio ADD CONSTRAINT CK_escrutinio_conteos CHECK (
        votos_blanco >= 0 AND votos_rechazados >= 0 AND votos_blanco + votos_rechazados <= total_votos);
GO

/* ---- Vista pública de resultados (solo elecciones ESCRUTADAS) ---- */
CREATE OR ALTER VIEW urna.v_resultado_publico AS
SELECT  e.eleccion_id, e.nombre AS eleccion, o.numero, o.nombre AS opcion, o.es_voto_blanco,
        r.votos, r.votos_docentes, r.votos_estudiantes, r.porcentaje
FROM    urna.resultado r
JOIN    urna.opcion   o ON o.opcion_id   = r.opcion_id
JOIN    urna.eleccion e ON e.eleccion_id = r.eleccion_id
WHERE   e.estado = 'ESCRUTADA';
GO

/* ---- Comprobación ---- */
SELECT c.name AS columna, t.name AS tipo, c.is_nullable
FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
WHERE c.object_id IN (OBJECT_ID('urna.resultado'), OBJECT_ID('urna.escrutinio'))
  AND c.name IN ('votos_docentes', 'votos_estudiantes', 'porcentaje', 'votos_blanco', 'votos_rechazados');
GO
