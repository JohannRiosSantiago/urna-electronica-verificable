/* =====================================================================
   05_m2_claves_eleccion.sql : cambios de la BD para el módulo M2
   Ejecutar UNA vez sobre una base ya creada con 01–04 (se puede repetir sin error).

   Diseño de claves (envoltura + reparto de secreto):
   - Se genera un par RSA-3072. La clave PÚBLICA se guarda en claro (cierra la urna).
   - La clave PRIVADA se cifra con AES-256-GCM usando una clave aleatoria K, y solo
     ese texto cifrado se guarda (clave_privada_cifrada). Nunca se guarda en claro.
   - K se divide con Shamir en n fragmentos (umbral k). Cada custodio se lleva el suyo
     en un archivo .uev; la BD guarda solo el SHA-256 de cada fragmento.
   - Sin k fragmentos nadie (ni el administrador ni el DBA) puede descifrar los votos.
   ===================================================================== */
USE UrnaElectronica;
GO

IF COL_LENGTH('urna.eleccion', 'clave_privada_cifrada') IS NULL
    ALTER TABLE urna.eleccion ADD clave_privada_cifrada VARBINARY(4096) NULL;
GO

IF OBJECT_ID('urna.CK_eleccion_claves_completas') IS NULL
    ALTER TABLE urna.eleccion ADD CONSTRAINT CK_eleccion_claves_completas
        CHECK ((clave_publica IS NULL AND clave_privada_cifrada IS NULL)
            OR (clave_publica IS NOT NULL AND clave_privada_cifrada IS NOT NULL));
GO

/* Verificación */
SELECT COLUMN_NAME, DATA_TYPE, CHARACTER_MAXIMUM_LENGTH
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = 'urna' AND TABLE_NAME = 'eleccion' AND COLUMN_NAME LIKE 'clave%';
GO
