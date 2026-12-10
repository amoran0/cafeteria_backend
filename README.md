# CoffeeStation, API de la cafetería

> **Desplegada:** la web está publicada con Tailscale en <https://tailscale.tail53049e.ts.net>.

API REST para la cafetería CoffeeStation de SafaReyes (Caso 1). Gestiona la carta (productos, categorías y alérgenos), los pedidos en barra, los cupones de descuento y los informes de ventas.

Tecnologías: Java 25, Spring Boot 4, Spring Data JPA, Spring Security con JWT, MapStruct, Lombok y PostgreSQL.

## Requisitos

- JDK 25
- PostgreSQL 16 en marcha (por defecto en `localhost:5432`)
- No hace falta instalar Maven: el proyecto trae el wrapper `./mvnw`

## Puesta en marcha

### 1. Variables de entorno

Copia la plantilla y rellena tus valores:

```bash
cp .env.example .env
```

| Variable | Descripción |
|---|---|
| `DB_URL` | URL JDBC de PostgreSQL, p. ej. `jdbc:postgresql://localhost:5432/postgres` |
| `DB_USER` / `DB_PASSWORD` | Credenciales de la base de datos |
| `DB_SCHEMA` | Esquema donde están las tablas (`cafeteria`) |
| `JWT_SECRETO` | Secreto para firmar los tokens; al menos 32 caracteres |
| `SAFAREYES_COFFEESTATION_API_KEY` | Clave de la cabecera `X-API-KEY` para la integración con otras API (aún sin usar) |

El `.env` no se sube a git; la aplicación lo lee al arrancar.

### 2. Base de datos

El script `db/cafeteria.sql` crea los tipos, las tablas y los datos de ejemplo. Borra y recrea todo, así que solo sirve para empezar de cero:

```bash
psql -h localhost -U postgres -d postgres -c "CREATE SCHEMA IF NOT EXISTS cafeteria;"
PGOPTIONS="-c search_path=cafeteria" psql -h localhost -U postgres -d postgres \
     -v ON_ERROR_STOP=1 -1 -f db/cafeteria.sql
```

Hibernate usa `ddl-auto=validate`: no crea tablas, solo comprueba que coinciden con las entidades.

### 3. Arrancar

```bash
./mvnw spring-boot:run
```

La API queda en `http://localhost:8081/api/v1`.

### 4. Tests

```bash
./mvnw test
```

Los tests (`@DataJpaTest`) usan la base de datos real con los datos del script, así que hay que cargarlo antes. Cada test se deshace al terminar.

## Usuarios de prueba

| Rol | Email | Contraseña |
|---|---|---|
| ADMIN | `gerencia@cafeteria.com` | `admin123!` |
| BARISTA | `marcos.barista@cafeteria.com` | `barista123!` |
| BARISTA | `sofia.barista@cafeteria.com` | `barista123!` |
| BARISTA | `lucia.barista@cafeteria.com` | `barista123!` |

Login:

```bash
curl -X POST http://localhost:8081/api/v1/auth/login \
     -H "Content-Type: application/json" \
     -d '{"email":"gerencia@cafeteria.com","password":"admin123!"}'
```

El `token` de la respuesta se envía en la cabecera `Authorization: Bearer <token>`. Los clientes nuevos se registran con `POST /api/v1/auth/registro`, que también devuelve un token.

## Imágenes de los productos (Cloudinary)

El front pide que los productos tengan foto, y todas están alojadas en Cloudinary (cuenta `trf5yom8`):

- Los 49 productos del script tienen foto: el apartado 13 de `db/cafeteria.sql` rellena `imagen_url` con su URL de Cloudinary (`https://res.cloudinary.com/trf5yom8/image/upload/<nombre>.jpg`).
- La API solo guarda la URL: `imagenUrl` va en `POST /productos` y `PUT /productos/{id}` (validada con `@URL`) y vuelve en la carta y en el detalle.
- Al crear o editar un producto, el admin elige la foto en el front, que la sube directamente a Cloudinary con un preset unsigned (`coffee_room_productos`) y manda a la API la `secure_url` que devuelve. El API Secret nunca sale de Cloudinary.
- Antes de subirla, el front comprueba que sea JPG, PNG o WebP y que no pase de 2 MB.

## Endpoints

| # | Método | Ruta | Descripción | Roles |
|---|---|---|---|---|
| 1 | GET | `/productos` | Carta paginada con filtros (`categoriaId`, `nombre`, `precioMaximo`, `disponible`, `sinAlergenoId`; `categoriaId` y `sinAlergenoId` se pueden repetir; `nombre` no distingue mayúsculas ni tildes) | Público |
| 2 | GET | `/productos/{id}` | Detalle con alérgenos | Público |
| 3 | POST | `/productos` | Crear producto | ADMIN |
| 4 | PUT | `/productos/{id}` | Modificar (solo los campos enviados) | ADMIN |
| 5 | PATCH | `/productos/{id}/disponibilidad` | Agotar o reponer | ADMIN, BARISTA |
| 6 | DELETE | `/productos/{id}` | Baja lógica | ADMIN |
| 7 | GET | `/categorias` | Con número de productos activos | Público |
| 8 | PATCH | `/categorias/{id}/disponibilidad` | Agotar o reponer la categoría | ADMIN, BARISTA |
| 9 | POST | `/pedidos` | Con `codigoCupon` o `dniSocio` opcionales | BARISTA, CLIENTE |
| 10 | GET | `/pedidos/{id}` | Detalle con líneas | ADMIN, BARISTA, CLIENTE (propio) |
| 11 | GET | `/pedidos` | Paginado por `estado`, `desde` y `hasta` | ADMIN, BARISTA, CLIENTE (solo los suyos) |
| 12 | PATCH | `/pedidos/{id}/estado` | Avanzar o cancelar | ADMIN, BARISTA |
| 13 | POST | `/cupones` | Crear cupón | ADMIN |
| 14 | POST | `/cupones/validar` | Comprobar un cupón | Autenticado |
| 15 | GET | `/informes/ventas-dia?fecha=` | Ventas del día | ADMIN |
| 16 | GET | `/informes/productos-top?desde=&hasta=&limite=` | Más vendidos | ADMIN |

Además de los 16, el front usa estos:

| Método | Ruta | Descripción | Roles |
|---|---|---|---|
| GET | `/productos/retirados` | Productos dados de baja, para reactivarlos | ADMIN |
| POST · PUT | `/categorias` · `/categorias/{id}` | Crear y renombrar categorías | ADMIN |
| GET | `/alergenos` | Lista para el filtro de la carta | Público |
| POST · PUT | `/alergenos` · `/alergenos/{id}` | Crear y renombrar alérgenos | ADMIN |
| GET | `/cupones` | Todos los cupones con sus usos | ADMIN |
| GET | `/cupones/mios` | Cupones personales del cliente y los públicos que ha usado | CLIENTE |

Todas las rutas van precedidas de `/api/v1`. Los listados paginados admiten `page`, `size` y `sort` (p. ej. `?page=0&size=10&sort=precioVenta,asc`).

Los errores se devuelven como `ProblemDetail`:

| Código | Cuándo |
|---|---|
| 400 | Datos o parámetros no válidos |
| 401 | Falta el token o no es válido, o el email o la contraseña del login no son correctos |
| 403 | El rol no tiene permiso |
| 404 | El recurso no existe |
| 409 | Duplicado |
| 422 | Regla de negocio incumplida |

## Consultas (Q1 a Q8)

Todas se usan desde algún servicio.

| Formato | Consulta | Repositorio | Endpoint que la usa |
|---|---|---|---|
| Q1 Derivada | `findByCodigoIgnoreCase` | `ICuponRepositorio` | 9 crear pedido (cupón), 14 validar cupón |
| Q1 Derivada | `existsByCodigoIgnoreCase` | `ICuponRepositorio` | 13 crear cupón (código repetido, 409) |
| Q1 Derivada | `findByUsuario_IdUsuario` | `IClienteRepositorio` | 9, 10, 11 (pedidos propios del CLIENTE) |
| Q1 Derivada | `findByMailIgnoreCase` | `IUsuarioRepositorio` | login y filtro JWT |
| Q1 Derivada | `existsByMailIgnoreCase` | `IUsuarioRepositorio` | registro (email repetido, 409) |
| Q1 Derivada | `countByFechaGreaterThanEqual` | `IPedidoRepositorio` | 9 crear pedido (número de turno, RN-09) |
| Q1 Derivada | `countByCupon_IdCuponAndEstadoNot` | `IPedidoRepositorio` | 9 y 14 (usos del cupón sin contar cancelados, RN-06) |
| Q1 Derivada | `findByIdProductoAndActivaTrue` | `IProductoRepositorio` | 2 detalle, 5 disponibilidad, 6 baja (RN-01) |
| Q2 JPQL | `buscarCategoriasProductosActivos` (LEFT JOIN + COUNT + GROUP BY) | `ICategoriaRepositorio` | 7 categorías |
| Q2 JPQL | `buscarPedidos` | `IPedidoRepositorio` | 11 listado de pedidos |
| Q2 JPQL | `buscarPedidosCliente` | `IPedidoRepositorio` | 11 listado de pedidos de un cliente |
| Q3 Nativa | `obtenerProductosTop` (DATE_TRUNC + LIMIT) | `IProductoRepositorio` | 16 productos más vendidos |
| Q3 Nativa | `obtenerVentasDia` (DATE_TRUNC + COALESCE) | `IPedidoRepositorio` | 15 ventas del día |
| Q4 Modificación | `cambiarDisponibilidadCategoria` (`@Modifying` UPDATE masivo) | `IProductoRepositorio` | 8 agotar/reponer categoría |
| Q5 Proyección | interfaz `ProductoCartaVista` (con `findBy(...).as(...)`) | `IProductoRepositorio` | 1 carta |
| Q5 Proyección | record `CategoriasActivos` con `SELECT new` | `ICategoriaRepositorio` | 7 categorías |
| Q6 Paginación | `Pageable` y `Page` en `buscarPedidos`, `buscarPedidosCliente` y la carta | `IPedidoRepositorio`, `IProductoRepositorio` | 1 carta, 11 pedidos |
| Q7 Specification | `findBy(ProductoSpecifications.carta(...))` | `IProductoRepositorio` | 1 carta con filtros combinables |
| Q8 N+1 | `findById` con `@EntityGraph` (líneas, productos y cupón) | `IPedidoRepositorio` | 10 detalle del pedido |
| Q8 N+1 | `findById` con `@EntityGraph` (categoría y alérgenos) | `IProductoRepositorio` | 4 modificar producto |

## Postman

`postman/cafeteria.postman_collection.json` tiene peticiones para todos los endpoints con tests automáticos. Usa los datos de `db/cafeteria.sql`.

## Estructura

```
src/main/java/es/safareyes/cafeteria/
├── controladores/   endpoints REST y manejador global de errores
├── servicios/       reglas de negocio
├── repositorios/    consultas JPA y Specifications de la carta
├── modelos/         entidades y enums
├── dtos/
│   ├── request/     DTOs de entrada (con sus validaciones)
│   └── response/    DTOs de salida y proyecciones
├── validaciones/    validador propio @DniValido
├── conversores/     mappers MapStruct
├── excepciones/     excepciones propias
├── security/        Spring Security y JWT
└── integracion/     cliente de FitZone
db/cafeteria.sql     esquema y datos de ejemplo
```
