# Novu-eComm — Backend API

API REST para plataforma de comercio electrónico multi-rol desarrollada con **Java 21** y **Spring Boot 3.5**.

- **Aplicación Web:** https://giovani-novu-ecomm.pages.dev
- **Documentación API (Swagger UI):** https://novu-ecomm.onrender.com/swagger-ui.html

---

## Capacidades del Backend

- **Autenticación y Control de Acceso (RBAC):** autenticación *stateless* con **JWT (HS256)**, contraseñas cifradas con **BCrypt** y permisos diferenciados para `USER`, `SELLER` y `ADMIN` (con aislamiento de carritos, direcciones, pedidos y productos por usuario/vendedor).
- **Catálogo y Multimedia:** gestión de categorías y productos con paginación, ordenamiento y filtros por palabra clave o categoría; carga directa de imágenes hacia **Cloudinary CDN**.
- **Carrito, Pedidos y Pagos:** carrito persistente por usuario, gestión de direcciones, flujo de órdenes con seguimiento de estado y creación de `PaymentIntent` mediante **Stripe**.
- **Analytics:** endpoints de métricas de ingresos, órdenes y catálogo para administradores y vendedores.

---

## Stack y Decisiones Técnicas

- **Core:** Java 21 · Spring Boot 3.5.13 · Spring Web · Bean Validation · SpringDoc OpenAPI
- **Arquitectura:** diseño en capas (`Controller → Service → Repository`), separación Entidad/DTO y manejo centralizado de excepciones (`GlobalExceptionHandler`)
- **Seguridad:** Spring Security · JWT (`jjwt`) · CORS configurable por origen
- **Persistencia:** Spring Data JPA / Hibernate (`ddl-auto=validate`) · MySQL 8.x
- **Integraciones:** Stripe Java SDK · Cloudinary SDK

---

## Endpoints Principales (`/ecomApi`)

| Módulo | Rutas base | Operaciones |
| :--- | :--- | :--- |
| **Auth** | `/auth` | `POST /signin`, `/signup`, `/signout`; `GET /user`, `/username`, `/sellers` (Admin); `PUT /password`, `/email` |
| **Productos** | `/public/products`, `/admin/products`, `/seller/products` | Listado paginado y filtros (`keyword`, `category`), CRUD e upload de imagen a Cloudinary |
| **Categorías** | `/public/categories`, `/admin/categories` | Listado público paginado y CRUD (Admin) |
| **Carrito** | `/cart`, `/carts` | Obtener carrito del usuario, agregar productos, actualizar cantidad y eliminar items |
| **Pedidos y Stripe** | `/order`, `/admin/orders`, `/seller/orders` | Crear `PaymentIntent` (`/order/stripe-client-secret`), registrar orden, historial propio y cambio de estado |
| **Direcciones** | `/addresses`, `/users/addresses` | CRUD de direcciones de envío por usuario |
| **Analytics** | `/admin/app/analytics`, `/seller/app/analytics` | Métricas de ingresos, pedidos y productos (Admin/Seller) |

---

## Autor

**Giovani Saavedra** — giovani.saavedra@pucp.edu.pe
