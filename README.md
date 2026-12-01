# Track

Aplicación web para gestionar tareas activas. Está desarrollada con Spring Boot, ofrece una interfaz HTML y una API REST, y limita el acceso a las tareas según el usuario autenticado.

## Tecnologías

- Java 21
- Spring Boot 4.1
- Spring MVC y Thymeleaf
- Spring Data JPA
- Spring Security
- Spring Mail (SMTP)
- Flyway
- H2 (base de datos en memoria)
- Gradle

## Requisitos

- JDK 21

No es necesario instalar Gradle: el proyecto incluye el *wrapper* (`gradlew`).

## Ejecutar la aplicación

Para cifrar los correos de las cuentas, define dos claves distintas de 32 bytes codificadas en Base64:

```bash
export APP_EMAIL_ENCRYPTION_KEY="$(openssl rand -base64 32)"
export APP_EMAIL_HMAC_KEY="$(openssl rand -base64 32)"
./gradlew bootRun
```

Guarda esas claves de forma segura: son necesarias para descifrar los correos ya registrados y localizar cuentas por correo.

Después, abre [http://localhost:8080/app/tasks](http://localhost:8080/app/tasks).

La base de datos H2 se crea en memoria, por lo que su contenido se reinicia al detener la aplicación. La consola está disponible en [http://localhost:8080/h2-console](http://localhost:8080/h2-console).

El esquema se crea y actualiza mediante las migraciones de Flyway en `src/main/resources/db/migration`. Hibernate solo valida el esquema resultante.

En el perfil local predeterminado (`dev`), los enlaces de verificación se imprimen en los logs. Para enviar correos reales mediante SMTP, activa el perfil `smtp` y proporciona configuración externa:

```bash
export SPRING_PROFILES_ACTIVE=smtp
export SPRING_MAIL_HOST=smtp.ejemplo.com
export SPRING_MAIL_PORT=587
export SPRING_MAIL_USERNAME=no-reply@ejemplo.com
export SPRING_MAIL_PASSWORD='tu-contraseña-smtp'
export APP_MAIL_FROM=no-reply@ejemplo.com
export SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true
export SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true
```

| Campo | Valor |
| --- | --- |
| JDBC URL | `jdbc:h2:mem:trackdb` |
| Usuario | `sa` |
| Contraseña | *(vacía)* |

## Usuarios iniciales

| Usuario | Contraseña | Rol |
| --- | --- | --- |
| `admin` | `admin123` | `ADMIN` |
| `javi` | `password` | `USER` |
| `alex` | `password` | `USER` |

## Roles y permisos

### USER

- Crear tareas propias.
- Consultar, editar y finalizar exclusivamente sus tareas activas.
- Ver únicamente sus tareas activas.

### ADMIN

- Consultar y editar las tareas activas de cualquier usuario.
- Buscar usuarios y tareas por identificador desde el panel.
- No puede crear ni finalizar tareas.

Finalizar una tarea no la elimina de la base de datos: se registra su fecha de finalización y deja de aparecer entre las tareas activas.

## Interfaz web

| Ruta | Descripción |
| --- | --- |
| `/app/tasks` | Lista de tareas activas. |
| `/app/tasks/new` | Formulario de creación (solo `USER`). |
| `/app/tasks/{id}` | Detalle de una tarea. |
| `/app/tasks/{id}/edit` | Edición de una tarea. |
| `/app/settings` | Perfil, correo y cambio de contraseña de la cuenta autenticada. |

La autenticación web usa una pantalla propia en `/login`, con enlaces para crear una cuenta o reenviar la verificación.

## Registro y verificación de correo

Las cuentas nuevas siempre se crean con el rol `USER` y permanecen desactivadas hasta confirmar el correo.

- Registro web: `/register`
- Confirmación del enlace: `/verify-email?token={token}`
- Reenvío de enlace: `/resend-verification`

Los enlaces vencen tras 24 horas, solo se pueden usar una vez y se guardan como hashes. Los correos de las cuentas se cifran con AES-GCM; un HMAC-SHA-256 independiente permite buscar y asegurar su unicidad sin guardarlos en claro.

## Configuración y recuperación de contraseña

Desde `/app/settings`, una persona autenticada puede cambiar su usuario, correo y contraseña. Los cambios de usuario o contraseña cierran la sesión actual. Un cambio de correo desactiva la cuenta hasta que se verifique el nuevo correo.

Para recuperar acceso sin iniciar sesión:

- Solicita un enlace en `/forgot-password`.
- El enlace de `/reset-password?token={token}` vence tras 30 minutos y se puede usar una única vez.
- Solicitar otro enlace invalida el anterior.

Las contraseñas nuevas deben tener al menos 12 caracteres e incluir mayúscula, minúscula, número y símbolo.

## API REST

Los endpoints requieren autenticación. Se puede utilizar HTTP Basic.

| Método | Ruta | Descripción |
| --- | --- | --- |
| `GET` | `/tasks` | Lista las tareas activas permitidas al usuario. |
| `GET` | `/tasks/{id}` | Obtiene una tarea. |
| `POST` | `/tasks` | Crea una tarea (`USER`). |
| `PUT` | `/tasks/{id}` | Actualiza una tarea autorizada. |
| `DELETE` | `/tasks/{id}` | Finaliza una tarea propia (`USER`). |
| `GET` | `/users?query={texto}` | Busca usuarios (`ADMIN`). |
| `POST` | `/api/public/registration` | Registra una cuenta pendiente de verificar. |
| `POST` | `/api/public/registration/verify-email` | Verifica una cuenta con un token. |
| `POST` | `/api/public/registration/resend-verification` | Reenvía un enlace si la cuenta está pendiente. |

Ejemplo de creación de tarea:

```bash
curl -u javi:password \
  -H 'Content-Type: application/json' \
  -X POST http://localhost:8080/tasks \
  -d '{"name":"Preparar documentación","description":"Crear el README del proyecto"}'
```

## Ejecutar pruebas

```bash
./gradlew test
```

Las pruebas cubren validación de formularios, controlador REST, páginas web, repositorio, servicio y reglas de seguridad.
