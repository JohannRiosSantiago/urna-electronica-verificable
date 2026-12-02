/* =====================================================================
   10_m5_tablon_publico.sql — Módulo M5: tablón público y auditoría
   Ejecutar después de 09. Se puede correr más de una vez (idempotente).

   Lo que puede ver cualquiera, sin iniciar sesión:
   - v_eleccion_publica: elecciones ya abiertas, con cuántos votos tiene su tablón y,
     si ya se escrutaron, el hash del último bloque que se contó.
   - v_tablon_publico: TODOS los campos de cada bloque, para que un auditor pueda
     recalcular cada hash y comprobar la cadena por su cuenta.
   Ninguna de las dos vistas expone claves, custodios ni datos de votantes.
   ===================================================================== */
USE UrnaElectronica;
GO

CREATE OR ALTER VIEW urna.v_eleccion_publica AS
SELECT  e.eleccion_id, e.nombre, e.estado, e.tipo, f.sigla AS facultad_sigla,
        e.peso_docentes, e.peso_estudiantes,
        (SELECT COUNT(*) FROM urna.tablon t WHERE t.eleccion_id = e.eleccion_id) AS total_bloques,
        s.total_votos        AS votos_escrutados,
        s.hash_ultimo_bloque AS hash_escrutado
FROM    urna.eleccion e
LEFT JOIN padron.facultad f ON f.facultad_id = e.facultad_id
LEFT JOIN urna.escrutinio s ON s.eleccion_id = e.eleccion_id
WHERE   e.estado <> 'BORRADOR';
GO

CREATE OR ALTER VIEW urna.v_tablon_publico AS
SELECT  t.eleccion_id, e.nombre AS eleccion, t.secuencia, t.codigo_seguimiento,
        t.iv, t.voto_cifrado, t.clave_cifrada, t.grupo, t.hash_anterior, t.hash_bloque
FROM    urna.tablon t
JOIN    urna.eleccion e ON e.eleccion_id = t.eleccion_id
WHERE   e.estado <> 'BORRADOR';
GO

GRANT SELECT ON urna.v_eleccion_publica TO rol_app_urna;
GRANT SELECT ON urna.v_tablon_publico   TO rol_app_urna;
GO

/* ---- Comprobación ---- */
SELECT eleccion_id, nombre, estado, total_bloques, votos_escrutados
FROM urna.v_eleccion_publica
ORDER BY eleccion_id;
GO
