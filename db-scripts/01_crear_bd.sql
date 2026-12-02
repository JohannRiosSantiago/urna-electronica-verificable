/* =====================================================================
   Urna Electrónica Verificable — CIB02 · UNI-FIEE
   01_crear_bd.sql : base de datos, esquemas, tablas, restricciones y vistas
   Motor: Microsoft SQL Server (ejecutar en SSMS como administrador)

   Principios de diseño:
   - Esquema "padron": QUIÉN puede votar (docentes, pregrado, posgrado, cuentas, padrón).
   - Esquema "urna"  : QUÉ se votó (elecciones, votos cifrados, tablón).
   - Ninguna tabla de "urna" guarda el id del votante.
   - Ni el padrón ni la urna guardan la HORA en que alguien votó:
     cruzar horas con el orden del tablón permitiría saber quién votó qué.
   ===================================================================== */

USE master;
GO

IF DB_ID(N'UrnaElectronica') IS NULL
    CREATE DATABASE UrnaElectronica;
GO

USE UrnaElectronica;
GO

IF SCHEMA_ID(N'padron') IS NULL EXEC(N'CREATE SCHEMA padron');
GO
IF SCHEMA_ID(N'urna') IS NULL EXEC(N'CREATE SCHEMA urna');
GO

/* =====================================================================
   ESQUEMA padron — identidades
   ===================================================================== */

-- Catálogos académicos
CREATE TABLE padron.facultad (
    facultad_id  TINYINT IDENTITY(1,1) NOT NULL,
    sigla        VARCHAR(8)     NOT NULL,
    nombre       NVARCHAR(100)  NOT NULL,
    CONSTRAINT PK_facultad PRIMARY KEY (facultad_id),
    CONSTRAINT UQ_facultad_sigla UNIQUE (sigla)
);
GO

CREATE TABLE padron.especialidad (
    codigo       CHAR(2)        NOT NULL,   -- L3, I2, C1...
    facultad_id  TINYINT        NOT NULL,
    nombre       NVARCHAR(100)  NOT NULL,
    CONSTRAINT PK_especialidad PRIMARY KEY (codigo),
    CONSTRAINT FK_especialidad_facultad FOREIGN KEY (facultad_id) REFERENCES padron.facultad (facultad_id)
);
GO

CREATE TABLE padron.programa_posgrado (
    programa_id  SMALLINT IDENTITY(1,1) NOT NULL,
    nombre       NVARCHAR(200)  NOT NULL,
    grado        VARCHAR(10)    NOT NULL,
    unidad       VARCHAR(8)     NOT NULL,   -- EP (Escuela de Posgrado) o unidad de la facultad
    facultad_id  TINYINT        NULL,       -- NULL cuando la unidad es la EP
    CONSTRAINT PK_programa PRIMARY KEY (programa_id),
    CONSTRAINT UQ_programa UNIQUE (nombre, grado, unidad),
    CONSTRAINT FK_programa_facultad FOREIGN KEY (facultad_id) REFERENCES padron.facultad (facultad_id),
    CONSTRAINT CK_programa_grado CHECK (grado IN ('MAESTRIA', 'DOCTORADO'))
);
GO

-- Toda persona conocida por el sistema (supertipo). Lo que la hace docente, alumno de
-- pregrado o de posgrado está en las tablas de subtipo de abajo.
-- Minimización de datos (Ley 29733): sin DNI, dirección, teléfono, créditos ni notas.
CREATE TABLE padron.persona (
    persona_id        INT IDENTITY(1,1) NOT NULL,
    codigo_uni        CHAR(9)        NOT NULL,   -- p. ej. 20234055K
    apellido_paterno  NVARCHAR(60)   NOT NULL,
    apellido_materno  NVARCHAR(60)   NULL,       -- hay personas sin segundo apellido
    nombres           NVARCHAR(80)   NOT NULL,
    correo            VARCHAR(120)   NOT NULL,   -- {nombre}.{paterno}.{inicial materno}@uni.pe
    fecha_registro    DATETIME2(0)   NOT NULL CONSTRAINT DF_persona_fecha DEFAULT SYSDATETIME(),
    CONSTRAINT PK_persona PRIMARY KEY (persona_id),
    CONSTRAINT UQ_persona_codigo UNIQUE (codigo_uni),
    CONSTRAINT UQ_persona_correo UNIQUE (correo),
    -- Lista blanca de formato (8 dígitos + 1 letra)
    CONSTRAINT CK_persona_codigo CHECK (codigo_uni LIKE '[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][A-Z]'),
    CONSTRAINT CK_persona_correo CHECK (correo LIKE '_%@uni.pe' AND correo NOT LIKE '% %')
);
GO

CREATE TABLE padron.docente (
    persona_id   INT           NOT NULL,
    facultad_id  TINYINT       NOT NULL,
    categoria    VARCHAR(10)   NOT NULL,
    regimen      VARCHAR(25)   NOT NULL,
    licencia     NVARCHAR(40)  NULL,       -- SUSPENDIDO, LICENCIA SIN GOCE... (NULL = sin licencia)
    CONSTRAINT PK_docente PRIMARY KEY (persona_id),
    CONSTRAINT FK_docente_persona  FOREIGN KEY (persona_id)  REFERENCES padron.persona (persona_id),
    CONSTRAINT FK_docente_facultad FOREIGN KEY (facultad_id) REFERENCES padron.facultad (facultad_id),
    CONSTRAINT CK_docente_categoria CHECK (categoria IN ('PRINCIPAL', 'ASOCIADO', 'AUXILIAR')),
    CONSTRAINT CK_docente_regimen CHECK (regimen IN ('TIEMPO COMPLETO', 'TIEMPO PARCIAL', 'DEDICACION EXCLUSIVA'))
);
GO

CREATE TABLE padron.estudiante_pregrado (
    persona_id           INT     NOT NULL,
    especialidad_codigo  CHAR(2) NOT NULL,
    CONSTRAINT PK_est_pregrado PRIMARY KEY (persona_id),
    CONSTRAINT FK_est_pregrado_persona FOREIGN KEY (persona_id) REFERENCES padron.persona (persona_id),
    CONSTRAINT FK_est_pregrado_esp     FOREIGN KEY (especialidad_codigo) REFERENCES padron.especialidad (codigo)
);
GO

CREATE TABLE padron.estudiante_posgrado (
    persona_id   INT      NOT NULL,
    programa_id  SMALLINT NOT NULL,
    CONSTRAINT PK_est_posgrado PRIMARY KEY (persona_id),
    CONSTRAINT FK_est_posgrado_persona  FOREIGN KEY (persona_id)  REFERENCES padron.persona (persona_id),
    CONSTRAINT FK_est_posgrado_programa FOREIGN KEY (programa_id) REFERENCES padron.programa_posgrado (programa_id)
);
GO

-- Vista: cada persona con su estamento (una persona podría estar en más de uno)
CREATE VIEW padron.v_persona_estamento AS
SELECT p.persona_id, p.codigo_uni, p.apellido_paterno, p.apellido_materno, p.nombres, p.correo,
       'DOCENTE' AS estamento, f.sigla AS facultad, d.categoria AS detalle
FROM padron.persona p JOIN padron.docente d ON d.persona_id = p.persona_id
JOIN padron.facultad f ON f.facultad_id = d.facultad_id
UNION ALL
SELECT p.persona_id, p.codigo_uni, p.apellido_paterno, p.apellido_materno, p.nombres, p.correo,
       'PREGRADO', f.sigla, e.nombre
FROM padron.persona p JOIN padron.estudiante_pregrado ep ON ep.persona_id = p.persona_id
JOIN padron.especialidad e ON e.codigo = ep.especialidad_codigo
JOIN padron.facultad f ON f.facultad_id = e.facultad_id
UNION ALL
SELECT p.persona_id, p.codigo_uni, p.apellido_paterno, p.apellido_materno, p.nombres, p.correo,
       'POSGRADO', COALESCE(f.sigla, pr.unidad), pr.nombre
FROM padron.persona p JOIN padron.estudiante_posgrado es ON es.persona_id = p.persona_id
JOIN padron.programa_posgrado pr ON pr.programa_id = es.programa_id
LEFT JOIN padron.facultad f ON f.facultad_id = pr.facultad_id;
GO

CREATE TABLE padron.rol (
    rol_id   TINYINT     NOT NULL,
    nombre   VARCHAR(20) NOT NULL,
    CONSTRAINT PK_rol PRIMARY KEY (rol_id),
    CONSTRAINT UQ_rol_nombre UNIQUE (nombre)
);
GO

-- Cuenta de acceso. Se crea cuando el empadronado se registra (o el admin la crea).
CREATE TABLE padron.cuenta (
    cuenta_id             INT IDENTITY(1,1) NOT NULL,
    persona_id            INT            NOT NULL,
    password_hash         VARBINARY(64)  NOT NULL,  -- PBKDF2-HMAC-SHA256, 32 bytes
    password_sal          VARBINARY(32)  NOT NULL,  -- 16 bytes de SecureRandom
    password_iteraciones  INT            NOT NULL,  -- recomendado: 600000
    totp_secreto_cifrado  VARBINARY(128) NULL,      -- secreto TOTP cifrado con AES-GCM (clave fuera de la BD)
    totp_activo           BIT            NOT NULL CONSTRAINT DF_cuenta_totp DEFAULT 0,
    intentos_fallidos     TINYINT        NOT NULL CONSTRAINT DF_cuenta_intentos DEFAULT 0,
    bloqueada_hasta       DATETIME2(0)   NULL,
    activa                BIT            NOT NULL CONSTRAINT DF_cuenta_activa DEFAULT 1,
    fecha_creacion        DATETIME2(0)   NOT NULL CONSTRAINT DF_cuenta_fecha DEFAULT SYSDATETIME(),
    -- No hay columna "ultimo_acceso": revelaría cuándo votó cada estudiante.
    CONSTRAINT PK_cuenta PRIMARY KEY (cuenta_id),
    CONSTRAINT UQ_cuenta_persona UNIQUE (persona_id),
    CONSTRAINT FK_cuenta_persona FOREIGN KEY (persona_id) REFERENCES padron.persona (persona_id),
    CONSTRAINT CK_cuenta_iter CHECK (password_iteraciones >= 100000),
    CONSTRAINT CK_cuenta_totp CHECK (totp_activo = 0 OR totp_secreto_cifrado IS NOT NULL)
);
GO

CREATE TABLE padron.cuenta_rol (
    cuenta_id  INT     NOT NULL,
    rol_id     TINYINT NOT NULL,
    CONSTRAINT PK_cuenta_rol PRIMARY KEY (cuenta_id, rol_id),
    CONSTRAINT FK_cuenta_rol_cuenta FOREIGN KEY (cuenta_id) REFERENCES padron.cuenta (cuenta_id),
    CONSTRAINT FK_cuenta_rol_rol    FOREIGN KEY (rol_id)    REFERENCES padron.rol (rol_id)
);
GO

-- Registro de eventos de seguridad (OWASP: registrar autenticación, accesos denegados,
-- operaciones críticas). La app solo puede INSERTAR y LEER (ver 03_permisos.sql).
-- NUNCA registrar contraseñas, códigos TOTP, tokens ni votos.
-- No se registra el login EXITOSO de votantes (evita correlación con el orden del tablón).
CREATE TABLE padron.evento_seguridad (
    evento_id   BIGINT IDENTITY(1,1) NOT NULL,
    fecha       DATETIME2(0)  NOT NULL CONSTRAINT DF_evento_fecha DEFAULT SYSDATETIME(),
    tipo        VARCHAR(30)   NOT NULL,
    cuenta_id   INT           NULL,
    detalle     NVARCHAR(300) NULL,
    CONSTRAINT PK_evento PRIMARY KEY (evento_id),
    CONSTRAINT FK_evento_cuenta FOREIGN KEY (cuenta_id) REFERENCES padron.cuenta (cuenta_id),
    CONSTRAINT CK_evento_tipo CHECK (tipo IN (
        'LOGIN_FALLIDO', 'CUENTA_BLOQUEADA', 'LOGIN_ADMIN', 'LOGIN_CUSTODIO',
        'ACCESO_DENEGADO', 'CUENTA_REGISTRADA', 'TOTP_ACTIVADO',
        'PADRON_CARGADO', 'ELECCION_CREADA', 'ELECCION_ELIMINADA', 'CLAVES_GENERADAS',
        'ELECCION_ABIERTA', 'ELECCION_CERRADA',
        'ESCRUTINIO_INICIADO', 'ESCRUTINIO_FALLIDO', 'ESCRUTINIO_COMPLETADO',
        'CADENA_VERIFICADA', 'CADENA_INVALIDA'))
);
GO
CREATE INDEX IX_evento_fecha ON padron.evento_seguridad (fecha);
GO

/* =====================================================================
   ESQUEMA urna — elección, votos cifrados, tablón y resultados
   ===================================================================== */

-- Estados = diagrama de estados de la Elección: BORRADOR → ABIERTA → CERRADA → ESCRUTADA
CREATE TABLE urna.eleccion (
    eleccion_id        INT IDENTITY(1,1) NOT NULL,
    nombre             NVARCHAR(120)   NOT NULL,
    descripcion        NVARCHAR(400)   NULL,
    fecha_inicio       DATETIME2(0)    NOT NULL,
    fecha_fin          DATETIME2(0)    NOT NULL,
    estado             VARCHAR(10)     NOT NULL CONSTRAINT DF_eleccion_estado DEFAULT 'BORRADOR',
    umbral_k           TINYINT         NOT NULL,   -- custodios necesarios para abrir la urna
    total_custodios_n  TINYINT         NOT NULL,   -- fragmentos repartidos
    clave_publica      VARBINARY(1024) NULL,       -- RSA-3072 (X.509/DER)
    clave_privada_cifrada VARBINARY(4096) NULL,    -- privada (PKCS#8) cifrada con AES-GCM; la clave AES
                                                   -- se reparte con Shamir entre los custodios (M2)
    creada_por         INT             NOT NULL,
    fecha_creacion     DATETIME2(0)    NOT NULL CONSTRAINT DF_eleccion_fecha DEFAULT SYSDATETIME(),
    CONSTRAINT PK_eleccion PRIMARY KEY (eleccion_id),
    CONSTRAINT FK_eleccion_cuenta FOREIGN KEY (creada_por) REFERENCES padron.cuenta (cuenta_id),
    CONSTRAINT CK_eleccion_estado CHECK (estado IN ('BORRADOR', 'ABIERTA', 'CERRADA', 'ESCRUTADA')),
    CONSTRAINT CK_eleccion_fechas CHECK (fecha_fin > fecha_inicio),
    CONSTRAINT CK_eleccion_kn CHECK (umbral_k >= 2 AND umbral_k <= total_custodios_n),
    -- No se puede abrir una elección sin clave pública generada
    CONSTRAINT CK_eleccion_clave CHECK (estado = 'BORRADOR' OR clave_publica IS NOT NULL),
    CONSTRAINT CK_eleccion_claves_completas CHECK (
        (clave_publica IS NULL AND clave_privada_cifrada IS NULL)
        OR (clave_publica IS NOT NULL AND clave_privada_cifrada IS NOT NULL))
);
GO

CREATE TABLE urna.opcion (
    opcion_id       INT IDENTITY(1,1) NOT NULL,
    eleccion_id     INT           NOT NULL,
    numero          TINYINT       NOT NULL,   -- orden en la papeleta
    nombre          NVARCHAR(120) NOT NULL,   -- lista o candidato
    descripcion     NVARCHAR(300) NULL,
    es_voto_blanco  BIT           NOT NULL CONSTRAINT DF_opcion_blanco DEFAULT 0,
    CONSTRAINT PK_opcion PRIMARY KEY (opcion_id),
    CONSTRAINT FK_opcion_eleccion FOREIGN KEY (eleccion_id) REFERENCES urna.eleccion (eleccion_id),
    CONSTRAINT UQ_opcion_numero UNIQUE (eleccion_id, numero),
    CONSTRAINT UQ_opcion_nombre UNIQUE (eleccion_id, nombre)
);
GO

-- Custodios de la clave. El FRAGMENTO no se guarda aquí (se entrega al custodio en un
-- archivo/USB). Solo se guarda su hash, para validar el fragmento en el escrutinio.
CREATE TABLE urna.custodio (
    eleccion_id     INT          NOT NULL,
    cuenta_id       INT          NOT NULL,
    indice_x        TINYINT      NOT NULL,   -- coordenada x del fragmento de Shamir
    hash_fragmento  BINARY(32)   NOT NULL,   -- SHA-256 del fragmento entregado
    fecha_entrega   DATETIME2(0) NOT NULL CONSTRAINT DF_custodio_fecha DEFAULT SYSDATETIME(),
    CONSTRAINT PK_custodio PRIMARY KEY (eleccion_id, cuenta_id),
    CONSTRAINT UQ_custodio_x UNIQUE (eleccion_id, indice_x),
    CONSTRAINT FK_custodio_eleccion FOREIGN KEY (eleccion_id) REFERENCES urna.eleccion (eleccion_id),
    CONSTRAINT FK_custodio_cuenta   FOREIGN KEY (cuenta_id)   REFERENCES padron.cuenta (cuenta_id),
    CONSTRAINT CK_custodio_x CHECK (indice_x >= 1)
);
GO

/* ---------------------------------------------------------------------
   Padrón por elección (va después de urna.eleccion por la FK)
   --------------------------------------------------------------------- */

-- Cada carga de CSV queda registrada (trazabilidad del padrón).
CREATE TABLE padron.carga_padron (
    carga_id          INT IDENTITY(1,1) NOT NULL,
    eleccion_id       INT           NOT NULL,
    archivo           NVARCHAR(260) NOT NULL,
    hash_archivo      BINARY(32)    NOT NULL,   -- SHA-256 del CSV cargado
    filas_leidas      INT           NOT NULL,
    filas_validas     INT           NOT NULL,
    filas_rechazadas  INT           NOT NULL,
    cargado_por       INT           NOT NULL,
    fecha             DATETIME2(0)  NOT NULL CONSTRAINT DF_carga_fecha DEFAULT SYSDATETIME(),
    CONSTRAINT PK_carga PRIMARY KEY (carga_id),
    CONSTRAINT FK_carga_eleccion FOREIGN KEY (eleccion_id) REFERENCES urna.eleccion (eleccion_id),
    CONSTRAINT FK_carga_cuenta   FOREIGN KEY (cargado_por) REFERENCES padron.cuenta (cuenta_id),
    CONSTRAINT CK_carga_filas CHECK (filas_validas + filas_rechazadas = filas_leidas)
);
GO

-- Quién está habilitado para votar en cada elección y si ya votó.
-- Sin columnas de fecha/hora a propósito.
CREATE TABLE padron.empadronado (
    eleccion_id  INT         NOT NULL,
    persona_id   INT         NOT NULL,
    estado       VARCHAR(20) NOT NULL CONSTRAINT DF_empadronado_estado DEFAULT 'PENDIENTE',
    carga_id     INT         NULL,
    CONSTRAINT PK_empadronado PRIMARY KEY (eleccion_id, persona_id),
    CONSTRAINT FK_empadronado_eleccion FOREIGN KEY (eleccion_id) REFERENCES urna.eleccion (eleccion_id),
    CONSTRAINT FK_empadronado_persona  FOREIGN KEY (persona_id)  REFERENCES padron.persona (persona_id),
    CONSTRAINT FK_empadronado_carga    FOREIGN KEY (carga_id)    REFERENCES padron.carga_padron (carga_id),
    CONSTRAINT CK_empadronado_estado CHECK (estado IN ('PENDIENTE', 'CREDENCIAL_EMITIDA', 'VOTO'))
);
GO
CREATE INDEX IX_empadronado_persona ON padron.empadronado (persona_id);
GO

/* ---------------------------------------------------------------------
   Credenciales, tablón y resultados
   --------------------------------------------------------------------- */

-- Credencial de un solo uso. Se guarda solo el SHA-256 del token (el token vive en memoria
-- de la app durante la sesión de voto). Sin votante, sin fecha, sin IDENTITY: la PK es un
-- hash aleatorio, así que el orden de las filas no revela nada.
CREATE TABLE urna.credencial (
    hash_token   BINARY(32) NOT NULL,
    eleccion_id  INT        NOT NULL,
    usada        BIT        NOT NULL CONSTRAINT DF_credencial_usada DEFAULT 0,
    CONSTRAINT PK_credencial PRIMARY KEY (hash_token),
    CONSTRAINT FK_credencial_eleccion FOREIGN KEY (eleccion_id) REFERENCES urna.eleccion (eleccion_id)
);
GO

-- Tablón público: cada voto cifrado es un bloque encadenado por SHA-256.
-- hash_bloque = SHA-256(eleccion_id || secuencia || codigo_seguimiento || iv ||
--                       voto_cifrado || clave_cifrada || hash_anterior)   (se calcula en Java)
-- La app NO tiene permiso UPDATE/DELETE sobre esta tabla (solo agregar).
CREATE TABLE urna.tablon (
    eleccion_id         INT            NOT NULL,
    secuencia           INT            NOT NULL,
    codigo_seguimiento  CHAR(12)       NOT NULL,   -- aleatorio (Base32), se entrega al votante
    iv                  BINARY(12)     NOT NULL,   -- nonce AES-GCM, único por voto
    voto_cifrado        VARBINARY(256) NOT NULL,   -- AES-256-GCM (texto cifrado + tag)
    clave_cifrada       VARBINARY(512) NOT NULL,   -- clave AES envuelta con RSA-OAEP
    hash_anterior       BINARY(32)     NOT NULL,
    hash_bloque         BINARY(32)     NOT NULL,
    CONSTRAINT PK_tablon PRIMARY KEY (eleccion_id, secuencia),
    CONSTRAINT FK_tablon_eleccion FOREIGN KEY (eleccion_id) REFERENCES urna.eleccion (eleccion_id),
    CONSTRAINT UQ_tablon_codigo UNIQUE (codigo_seguimiento),
    CONSTRAINT UQ_tablon_hash UNIQUE (hash_bloque),
    CONSTRAINT UQ_tablon_anterior UNIQUE (eleccion_id, hash_anterior),   -- impide bifurcar la cadena
    CONSTRAINT UQ_tablon_iv UNIQUE (eleccion_id, iv),                    -- impide reutilizar un IV
    CONSTRAINT CK_tablon_secuencia CHECK (secuencia >= 1),
    -- El primer bloque (génesis) apunta a 32 bytes en cero
    CONSTRAINT CK_tablon_genesis CHECK (
        secuencia > 1 OR hash_anterior = 0x0000000000000000000000000000000000000000000000000000000000000000)
);
GO

CREATE TABLE urna.escrutinio (
    eleccion_id         INT          NOT NULL,
    fecha               DATETIME2(0) NOT NULL CONSTRAINT DF_escrutinio_fecha DEFAULT SYSDATETIME(),
    total_votos         INT          NOT NULL,
    hash_ultimo_bloque  BINARY(32)   NULL,      -- NULL si no hubo votos
    cadena_valida       BIT          NOT NULL,
    ejecutado_por       INT          NOT NULL,
    CONSTRAINT PK_escrutinio PRIMARY KEY (eleccion_id),
    CONSTRAINT FK_escrutinio_eleccion FOREIGN KEY (eleccion_id) REFERENCES urna.eleccion (eleccion_id),
    CONSTRAINT FK_escrutinio_cuenta   FOREIGN KEY (ejecutado_por) REFERENCES padron.cuenta (cuenta_id),
    CONSTRAINT CK_escrutinio_total CHECK (total_votos >= 0)
);
GO

-- Qué custodios aportaron su fragmento (deben ser al menos k; se valida en Java).
CREATE TABLE urna.escrutinio_participante (
    eleccion_id  INT NOT NULL,
    cuenta_id    INT NOT NULL,
    CONSTRAINT PK_escr_participante PRIMARY KEY (eleccion_id, cuenta_id),
    CONSTRAINT FK_escr_part_escrutinio FOREIGN KEY (eleccion_id) REFERENCES urna.escrutinio (eleccion_id),
    CONSTRAINT FK_escr_part_custodio   FOREIGN KEY (eleccion_id, cuenta_id)
        REFERENCES urna.custodio (eleccion_id, cuenta_id)
);
GO

CREATE TABLE urna.resultado (
    eleccion_id  INT NOT NULL,
    opcion_id    INT NOT NULL,
    votos        INT NOT NULL,
    CONSTRAINT PK_resultado PRIMARY KEY (eleccion_id, opcion_id),
    CONSTRAINT FK_resultado_escrutinio FOREIGN KEY (eleccion_id) REFERENCES urna.escrutinio (eleccion_id),
    CONSTRAINT FK_resultado_opcion     FOREIGN KEY (opcion_id)   REFERENCES urna.opcion (opcion_id),
    CONSTRAINT CK_resultado_votos CHECK (votos >= 0)
);
GO

/* =====================================================================
   Vistas públicas (lo que ve el auditor sin iniciar sesión)
   ===================================================================== */

CREATE VIEW urna.v_tablon_publico AS
SELECT  t.eleccion_id, e.nombre AS eleccion, t.secuencia, t.codigo_seguimiento,
        t.voto_cifrado, t.hash_anterior, t.hash_bloque
FROM    urna.tablon t
JOIN    urna.eleccion e ON e.eleccion_id = t.eleccion_id;
GO

CREATE VIEW urna.v_resultado_publico AS
SELECT  e.eleccion_id, e.nombre AS eleccion, o.numero, o.nombre AS opcion, r.votos
FROM    urna.resultado r
JOIN    urna.opcion   o ON o.opcion_id   = r.opcion_id
JOIN    urna.eleccion e ON e.eleccion_id = r.eleccion_id
WHERE   e.estado = 'ESCRUTADA';
GO

/* Catálogo de roles */
INSERT INTO padron.rol (rol_id, nombre) VALUES
    (1, 'VOTANTE'), (2, 'ADMINISTRADOR'), (3, 'CUSTODIO');
GO
