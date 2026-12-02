/* =====================================================================
   08_tipos_y_ponderacion.sql : tipo de elección, ámbito por facultad y
   voto ponderado (Ley Universitaria 30220). Ejecutar después de 01–07.
   Se puede repetir sin error.

   Ponderación (Ley 30220, rector y decano): el voto de los docentes pesa 2/3 y el
   de los estudiantes 1/3. Se guarda como pesos enteros relativos (2 y 1).
   - Cada empadronado tiene un GRUPO de voto (DOCENTE o ESTUDIANTE), fijado al crear
     la elección. Si una persona es docente y estudiante, vota como DOCENTE.
   - En elecciones ponderadas, cada voto del tablón guarda su grupo (nunca la
     identidad del votante): así el escrutinio cuenta por separado y pondera.
   ===================================================================== */
USE UrnaElectronica;
GO

/* ---- urna.eleccion: tipo, facultad y pesos ---- */
IF COL_LENGTH('urna.eleccion', 'tipo') IS NULL
    ALTER TABLE urna.eleccion ADD tipo VARCHAR(20) NOT NULL
        CONSTRAINT DF_eleccion_tipo DEFAULT 'OTRA'
        CONSTRAINT CK_eleccion_tipo CHECK (tipo IN
            ('RECTOR', 'DECANO', 'TERCIO_UNIVERSITARIO', 'TERCIO_FACULTAD', 'OTRA'));
GO
IF COL_LENGTH('urna.eleccion', 'facultad_id') IS NULL
    ALTER TABLE urna.eleccion ADD facultad_id TINYINT NULL
        CONSTRAINT FK_eleccion_facultad REFERENCES padron.facultad (facultad_id);
GO
IF COL_LENGTH('urna.eleccion', 'peso_docentes') IS NULL
    ALTER TABLE urna.eleccion ADD peso_docentes TINYINT NULL, peso_estudiantes TINYINT NULL;
GO
IF OBJECT_ID('urna.CK_eleccion_pesos') IS NULL
    ALTER TABLE urna.eleccion ADD CONSTRAINT CK_eleccion_pesos CHECK (
        (peso_docentes IS NULL AND peso_estudiantes IS NULL)
        OR (peso_docentes BETWEEN 1 AND 9 AND peso_estudiantes BETWEEN 1 AND 9));
GO
IF OBJECT_ID('urna.CK_eleccion_ambito') IS NULL
    ALTER TABLE urna.eleccion ADD CONSTRAINT CK_eleccion_ambito CHECK (
        tipo NOT IN ('DECANO', 'TERCIO_FACULTAD') OR facultad_id IS NOT NULL);
GO

/* ---- padron.empadronado: grupo de voto ---- */
IF COL_LENGTH('padron.empadronado', 'grupo') IS NULL
    ALTER TABLE padron.empadronado ADD grupo VARCHAR(10) NOT NULL
        CONSTRAINT DF_empadronado_grupo DEFAULT 'ESTUDIANTE'
        CONSTRAINT CK_empadronado_grupo CHECK (grupo IN ('DOCENTE', 'ESTUDIANTE'));
GO
-- Corrige los padrones ya creados: los docentes votan como DOCENTE
UPDATE x SET grupo = 'DOCENTE'
FROM padron.empadronado x
WHERE x.grupo <> 'DOCENTE'
  AND EXISTS (SELECT 1 FROM padron.docente d WHERE d.persona_id = x.persona_id);
GO

/* ---- urna.tablon: grupo del voto (solo en elecciones ponderadas) ---- */
IF COL_LENGTH('urna.tablon', 'grupo') IS NULL
    ALTER TABLE urna.tablon ADD grupo VARCHAR(10) NULL
        CONSTRAINT CK_tablon_grupo CHECK (grupo IS NULL OR grupo IN ('DOCENTE', 'ESTUDIANTE'));
GO

/* ---- Clasifica las elecciones del script 07 ---- */
UPDATE urna.eleccion SET tipo = 'RECTOR', peso_docentes = 2, peso_estudiantes = 1
WHERE nombre = N'Elección de Rector UNI 2026' AND tipo = 'OTRA';

UPDATE urna.eleccion SET tipo = 'TERCIO_UNIVERSITARIO'
WHERE nombre = N'Elección del Tercio Estudiantil Universitario (TEUNI) 2026' AND tipo = 'OTRA';

UPDATE e SET tipo = 'TERCIO_FACULTAD', facultad_id = f.facultad_id
FROM urna.eleccion e
JOIN padron.facultad f ON e.nombre = N'Tercio Estudiantil de Facultad ' + f.sigla + N' 2026'
WHERE e.tipo = 'OTRA';
GO

/* ---- Opcional: números de ID seguidos (evita saltos de 1000 al reiniciar) ---- */
ALTER DATABASE SCOPED CONFIGURATION SET IDENTITY_CACHE = OFF;
GO

/* Verificación */
SELECT e.eleccion_id, e.nombre, e.tipo, f.sigla AS facultad,
       CASE WHEN e.peso_docentes IS NULL THEN 'no'
            ELSE CONCAT(e.peso_docentes, ':', e.peso_estudiantes) END AS ponderacion,
       (SELECT COUNT(*) FROM padron.empadronado x WHERE x.eleccion_id = e.eleccion_id AND x.grupo = 'DOCENTE') AS docentes,
       (SELECT COUNT(*) FROM padron.empadronado x WHERE x.eleccion_id = e.eleccion_id AND x.grupo = 'ESTUDIANTE') AS estudiantes
FROM urna.eleccion e
LEFT JOIN padron.facultad f ON f.facultad_id = e.facultad_id
ORDER BY e.eleccion_id;
GO
