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
La contraseña nueva debe cumplir la política indicada abajo.

## Política de contraseñas

Las contraseñas nuevas deben tener al menos 12 caracteres e incluir minúsculas,
mayúsculas, números y símbolos. El límite es 72 bytes UTF-8 por compatibilidad
con BCrypt. La regla se valida tanto en la interfaz como en el servidor; se aplica
al crear o cambiar usuarios y al restablecimiento administrativo.

## Ejecutar y probar

```powershell
mvn test
mvn spring-boot:run
```

La aplicación, implementada íntegramente en Java/Spring Boot, queda disponible en `http://localhost:8080`. Las vistas y formularios son atendidos por controladores Java en rutas como `/app?action=login` y `/app?action=dashboard`.

Las pruebas unitarias y de vistas no requieren MySQL. Para validar operaciones reales, configure una instancia accesible y ejecute las pruebas funcionales contra la base de datos existente.

## Arquitectura, acceso y seguridad

- Los controladores web gestionan las rutas y delegan las reglas de negocio en servicios transaccionales.
- Las operaciones de escritura usan entidades y repositorios Spring Data JPA. Las consultas existentes para informes y vistas permanecen encapsuladas en el repositorio de lectura JDBC.
- Hibernate usa `spring.jpa.hibernate.ddl-auto=none`: la aplicación no crea ni modifica el esquema de producción. No ejecute scripts que eliminen la base para iniciar o probar la aplicación.
- Spring Security autoriza cada ruta y método HTTP en el servidor. `administrador` puede acceder a todos los módulos. `almacen` puede consultar el dashboard y consultar, crear o editar materiales, variantes/modelos y terceros; no puede eliminarlos ni acceder a órdenes, despachos o asignaciones. `satelite` puede consultar el dashboard y las remisiones, pero no modificarlos. Los cambios de estado, las cancelaciones, las asignaciones, los despachos y la administración de usuarios requieren administrador.
- La protección CSRF está activa para formularios y acciones POST. El cierre de sesión también se envía por POST.
- En producción detrás de HTTPS, establezca `$env:SESSION_COOKIE_SECURE = "true"` antes de iniciar la aplicación. La cookie de sesión es HTTP-only y usa `SameSite=Lax`.
- El endpoint de salud está disponible en `/actuator/health` y no expone detalles internos.
- Las páginas incorporan foco visible y enlace para saltar al contenido. Use teclado y lector de pantalla para validar los flujos requeridos; la apariencia adaptable depende también del navegador y del tamaño de pantalla.

La suite se ejecuta con `mvn test`; incluye pruebas de servicios, seguridad web y mapeo de persistencia sobre H2. Esto no sustituye pruebas de carga ni una verificación funcional contra una copia segura de la base MySQL real.

## API REST

La API JSON está versionada bajo `/api/v1`. Usa las mismas tablas existentes y los servicios de negocio de la aplicación; no requiere migraciones ni ejecuta scripts SQL.

### Autenticación de API

La API utiliza una sesión HTTP (`JSESSIONID`) y protección CSRF:

1. En Postman, solicita `GET http://localhost:8080/api/v1/auth/csrf` y conserva la cookie de sesión. La respuesta incluye `token`, `headerName` y `parameterName`.
2. Envía `POST /api/v1/auth/login` con `Content-Type: application/json`, el encabezado CSRF recibido y un cuerpo como `{"email":"admin@fabrica.com","password":"..."}`.
3. El inicio de sesión rota el token CSRF. Solicita otra vez `/api/v1/auth/csrf`, conserva la sesión y utiliza el nuevo token en cada POST, PUT y DELETE.
4. Comprueba la sesión con `GET /api/v1/auth/session` y ciérrala con `POST /api/v1/auth/logout`.

No se devuelve la contraseña en las respuestas. En la API, las solicitudes sin sesión reciben `401` y las solicitudes sin rol o token CSRF válido reciben `403`. En la aplicación web, una sesión sin permiso se redirige al dashboard con un aviso; los fallos CSRF reciben `403`.

### Recursos disponibles

| Recurso | Operaciones |
|---|---|
| `/users` | GET lista/detalle, POST, PUT, DELETE |
| `/materials` | GET lista/detalle, POST, PUT, DELETE |
| `/clients`, `/providers`, `/satellites` | GET lista/detalle, POST, PUT, DELETE |
| `/products`, `/variants` | GET lista/detalle, POST, PUT, DELETE |
| `/orders` | GET lista/detalle, POST; PUT de estado en `/orders/{id}/state` y asignación en `/orders/{id}/assignment`; cálculo en `/orders/planning` |
| `/dispatches` | GET lista/detalle, POST, PUT, DELETE (al eliminar, restaura existencias) |
| `/reports/dashboard`, `/reports/inventory-movements` | Informes JSON |
| `/reports/orders.csv`, `/reports/inventory-movements.csv` | Exportaciones CSV |

### Permisos por recurso y método

- `administrador` puede usar todos los recursos y métodos disponibles.
- `almacen` puede usar `GET`, `POST` y `PUT` en materiales, clientes, proveedores, satélites, productos y variantes. `DELETE` y los recursos de usuarios, órdenes, despachos e informes son exclusivos de `administrador`.
- `satelite` no tiene acceso a los recursos de datos de la API; solo puede usar los endpoints de autenticación y CSRF.

Los movimientos de inventario se consultan como historial y no se editan ni eliminan mediante la API. La API no permite eliminar órdenes y responde `409 Conflict`. En la aplicación web, solo un administrador puede cancelar una OP en estado `Pendiente`; la operación devuelve los materiales al inventario y elimina la OP, conservando los movimientos de devolución. El esquema actual no tiene un estado `Cancelada`, por lo que la OP cancelada no permanece como registro independiente.

Los cuerpos JSON usan nombres camelCase; por ejemplo, un material acepta `code`, `name`, `unit`, `stock`, `minimumStock` y `providerId`. Una variante recibe `productId`, `sku`, `gender`, `color`, `size` y `recipe` (lista de `{ "materialId": 1, "quantity": 2.5 }`). Un despacho recibe `clientId`, `items` (lista de `{ "variantId": 1, "quantity": 2 }`) y `notes`; para actualizarlo también debe enviar `code`.
