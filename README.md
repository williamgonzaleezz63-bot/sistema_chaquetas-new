# Derosoft — sistema de chaquetas

Aplicación Java basada en Spring Boot 4.1.2, Java 21 y Maven. La interfaz se sirve con Spring MVC y Thymeleaf, Bootstrap 5.3.2 y Bootstrap Icons 1.11.3; los datos se guardan en la base MySQL existente, sin migrar su esquema. Bootstrap e iconos se cargan del CDN, igual que en las vistas PHP.

## Requisitos

- JDK 21 o superior
- Maven 3.9 o superior
- MySQL compatible con el esquema actual

## Base de datos

Configure la conexión por variables de entorno antes de iniciar la aplicación. Para conectarse a la misma instancia usada por PHP, use el host, usuario y contraseña configurados allí; no se almacenan credenciales en el código:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/sistema_chaquetas?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = ""
```

Los scripts `sistema_chaquetas.sql`, `sistema_chaquetas2.sql` y `seed.sql` se conservan como archivos SQL. **`sistema_chaquetas.sql` elimina y vuelve a crear la base de datos**, así que haga una copia de seguridad antes de ejecutarlo en un entorno con datos.

El comentario del usuario administrador inicial indica una contraseña predeterminada, pero el hash que contiene actualmente el SQL no coincide con ese valor. No se modificaron credenciales existentes; verifique o restablezca una contraseña de administrador antes de usar esa cuenta.

Para restablecerla sin exponer una contraseña fija en el código, configure `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` y `ADMIN_RESET_PASSWORD`, y ejecute:

```powershell
$secure = Read-Host "Nueva contraseña del administrador" -AsSecureString
$env:ADMIN_RESET_PASSWORD = [System.Net.NetworkCredential]::new("", $secure).Password
java -jar target\derosoft-0.0.1-SNAPSHOT.jar --app.reset-admin=true --spring.main.web-application-type=none
Remove-Item Env:\ADMIN_RESET_PASSWORD
```

El restablecimiento solo se ejecuta al pasar explícitamente `--app.reset-admin=true`; el programa no muestra la contraseña.

## Ejecutar y probar

```powershell
mvn test
mvn spring-boot:run
```

La aplicación, implementada íntegramente en Java/Spring Boot, queda disponible en `http://localhost:8080`. Las vistas y formularios son atendidos por controladores Java en rutas como `/app?action=login` y `/app?action=dashboard`.

Las pruebas unitarias y de vistas no requieren MySQL. Para validar operaciones reales, configure una instancia accesible y ejecute las pruebas funcionales contra la base de datos existente.
