# Urna Electrónica Verificable — UNI

Sistema de votación electrónica de escritorio con autenticación en dos pasos (contraseña + TOTP),
voto cifrado (AES-256-GCM + RSA-OAEP), apertura de la urna k de n (Shamir) y tablón público
encadenado con SHA-256.

Curso: Ingeniería de Software (CIB02) — UNI.

## Integrantes
| Rol | Integrante |
|---|---|
| P1 — Product Owner | Bruss |
| P2 — Desarrollo | Engels |
| P3 — Scrum Master (autenticación, backend y pruebas) | Johann |

## Tecnologías
- Java 21 (JDK 21) + JavaFX 21 (patrón MVC con FXML)
- Microsoft SQL Server + driver JDBC `mssql-jdbc`
- Maven
- IntelliJ IDEA 2025.3.6.1
- JUnit 5

## Estructura
```
src/main/java/pe/uni/fiee/urna/
├── Launcher.java / App.java   punto de entrada
├── model/        Persona, Cuenta, Rol, UsuarioSesion
├── dao/          PersonaDAO, CuentaDAO, EventoDAO (JDBC + PreparedStatement)
├── service/      AuthService, Autorizador (reglas de negocio y control de acceso)
├── crypto/       Totp, PasswordHasher (PBKDF2), AesGcm, Base32
├── controller/   controladores de las vistas FXML
└── util/         Config, ConexionBD, Sesion, Navegador
src/main/resources/pe/uni/fiee/urna/view/   vistas .fxml y estilos.css
db-scripts/       scripts SQL de la base de datos
```

## Puesta en marcha

### 1. SQL Server
1. En **SQL Server Configuration Manager** → *Protocolos de MSSQLSERVER* → habilita **TCP/IP**
   (puerto 1433) y reinicia el servicio.
2. En SSMS → clic derecho en el servidor → *Propiedades* → *Seguridad* → marca
   **Modo de autenticación de SQL Server y Windows** y reinicia el servicio.
3. Ejecuta en SSMS, en este orden:
   1. `db-scripts/01_crear_bd.sql`
   2. `db-scripts/02_permisos.sql` (cambia antes la contraseña de `app_urna`, solo en tu copia)
   3. `db-scripts/03_datos_padron.sql` (padrón real; no está en el repositorio)
   4. `db-scripts/04_datos_prueba.sql`
   5. `db-scripts/05_m2_claves_eleccion.sql`
   6. `db-scripts/06_m2_eliminar_eleccion.sql`
   7. `db-scripts/07_elecciones_uni_2026.sql` (elecciones de prueba: Rector, TEUNI y tercios de facultad)
   8. `db-scripts/08_tipos_y_ponderacion.sql` (tipo de elección, ámbito por facultad y voto ponderado)
   9. `db-scripts/09_m4_escrutinio.sql` (escrutinio k de n: votos por estamento, blancos y rechazados)
  10. `db-scripts/10_m5_tablon_publico.sql` (vistas públicas del tablón para la auditoría)
  11. `db-scripts/11_roles.sql` (eventos de asignación de roles)

### 2. Configuración
1. Copia `db.properties.example` como `db.properties` en la raíz del proyecto.
2. Pon la contraseña de `app_urna`.
3. Ejecuta la clase `pe.uni.fiee.urna.crypto.GenerarClave` y pega el resultado en `totp.clave`.

### 3. Ejecutar
- IntelliJ: abre la carpeta del proyecto (detecta el `pom.xml`), usa el JDK 21 y ejecuta
  `Launcher` (botón ▶), o en el panel Maven: *Plugins → javafx → javafx:run*.
- Terminal: `mvn javafx:run`

Cuentas de prueba (contraseña `Prueba#2026`): `20990001A` administrador; `20990002B`,
`20990003C` y `20990004D` custodios. En el primer ingreso la app pide activar el TOTP con
Google Authenticator o Microsoft Authenticator.

### 4. Pruebas y empaquetado
- `mvn test` → pruebas JUnit (vectores oficiales de la RFC 6238, PBKDF2, AES-GCM, validaciones).
- `mvn package` → `target/urna-electronica-0.1.0.jar`, que se ejecuta con `java -jar`.

## Backup de la base de datos
El archivo `UrnaElectronica.bak` contiene datos personales reales del padrón, por eso **no se
sube** a este repositorio público (Ley 29733). El enlace de descarga, con acceso restringido al
docente, está en [`db-backup/RUTA.txt`](db-backup/RUTA.txt).

Restaurar en SSMS: *Bases de datos → Restaurar base de datos → Dispositivo →* seleccionar el `.bak`.

## Seguridad aplicada (OWASP)
- Contraseñas con PBKDF2-HMAC-SHA256 (600 000 iteraciones, sal aleatoria), comparación en tiempo constante.
- Mensaje de error genérico y bloqueo de 15 minutos tras 5 intentos fallidos.
- TOTP (RFC 6238); el secreto se guarda cifrado con AES-256-GCM, atado a su cuenta.
- Sesión en memoria, con expiración por inactividad (10 min) y absoluta (30 min).
- Control de acceso centralizado (`Autorizador`) y "denegar por defecto".
- Solo `PreparedStatement`; validación por lista blanca del código UNI.
- Usuario de BD con mínimo privilegio; el tablón no admite UPDATE ni DELETE.
- Registro de eventos de seguridad sin contraseñas, códigos ni votos.
