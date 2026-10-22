# Diagnóstico del Estado Actual y Plan de Implementación Estratégico
## Aplicación Móvil: Inventary (Gestión de Inventario y Ventas Local-First)

---

## 1. Resumen Ejecutivo

**Inventary** es una aplicación móvil nativa para Android diseñada para operar de forma 100% autónoma y local en el dispositivo. Su objetivo es dotar a pequeños y medianos comercios o almacenes de un control estricto sobre sus existencias mediante la gestión por **lotes**, trazabilidad de costos, registro ágil de productos, ventas tipo terminal punto de venta (POS) con carrito, analíticas mensuales del negocio y escaneo directo de códigos de barras mediante la cámara del móvil.

El análisis exhaustivo del código actual revela una **base arquitectónica sólida y moderna** (Kotlin, Jetpack Compose, Material 3, Room Database y MVVM), pero que se encuentra en una **fase inicial de prototipo funcional**: los módulos de productos y lotes tienen CRUDs básicos, la pantalla de inicio está vacía, no existe el motor de ventas/carrito ni estadísticas, y el soporte de cámara no ha sido integrado.

A continuación, se detalla el diagnóstico técnico profundo y un plan maestro dividido en etapas progresivas con enfoque prioritario en la **Experiencia de Usuario (UX) y Diseño Visual Profesional**.

---

## 2. Diagnóstico Técnico del Estado Actual del Proyecto

### 2.1. Ficha Técnica del Stack Tecnológico
* **Lenguaje:** Kotlin 2.2.10.
* **Kit de Interfaz de Usuario:** Jetpack Compose (Compose BOM 2026.02.01) con **Material 3**.
* **Arquitectura:** MVVM (Model-View-ViewModel) con flujos reactivos (`StateFlow`, `collectAsStateWithLifecycle`).
* **Capa de Persistencia:** Room DB 2.6.1 con procesador de anotaciones KSP (`com.google.devtools.ksp:2.2.10-2.0.2`).
* **Gestión de Sesión:** Jetpack DataStore Preferences (1.1.1).
* **Navegación:** Jetpack Navigation Compose (2.7.7).
* **Compatibilidad:** `minSdk = 24` (Android 7.0 Nougat) y `targetSdk / compileSdk = 37`.

---

### 2.2. Módulos Implementados y Nivel de Madurez

| Módulo | Estado Actual | Componentes Existentes | Diagnóstico y Brechas Detectadas |
| :--- | :---: | :--- | :--- |
| **Autenticación y Sesión** | **Funcional (80%)** | `Usuario`, `UsuarioDao`, `AuthViewModel`, `LoginScreen`, `RegisterScreen`, `SessionManager`. | • Hash SHA-256 local y guardado de sesión en DataStore.<br>• Falta opción de "recordarme", recuperación de acceso o soporte biométrico.<br>• UI estándar sin micro-animaciones ni validación en tiempo real en los inputs. |
| **Catálogo de Productos** | **Funcional Básico (60%)** | `Producto`, `ProductoConStock`, `ProductoDao`, `InventoryScreen`, `AddProductScreen`, `ProductDetailScreen`, `EditProductScreen`. | • Permite registrar nombre, categoría y código de barras numérico.<br>• El stock total se calcula dinámicamente sumando los lotes asociados.<br>• **Brechas:** No permite tomar o seleccionar fotos (el campo `ruta_imagen` existe pero no se usa en UI). No hay botón para escanear código con la cámara. No hay eliminación lógica ni confirmación de borrado. |
| **Gestión de Lotes (Stock)** | **Funcional Básico (55%)** | `Lote`, `LoteConProducto`, `LoteDao`, `LotesScreen`, `AddLoteScreen`, `LoteDetailScreen`, `EditLoteScreen`. | • Permite asociar lotes a productos con cantidad inicial, actual y costo unitario.<br>• **Brechas Críticas:** El formulario `AddLoteScreen` **omite la fecha de vencimiento** (la entidad la contempla pero la UI la envía como `null`). No hay selector visual de fecha (`DatePicker`). No hay alertas visuales de lotes por caducar. |
| **Salida / Carrito de Ventas** | **Inexistente (10%)** | Entidad `Movimiento` y `MovimientoDao` declarados en Room. | • Existe la tabla `movimientos`, pero **no hay ninguna pantalla, ViewModel ni flujo de carrito**.<br>• No existe modelo para agrupar múltiples productos en una venta con cálculo de totales/cambio.<br>• No hay lógica de descuento automático de lotes (métodos FIFO/FEFO). |
| **Estadísticas Mensuales** | **Inexistente (0%)** | Ninguno. | • No hay consultas SQL de agregación mensual ni reportes de ganancias/costos.<br>• No hay librería gráfica ni visualizaciones de datos.<br>• `HomeScreen` actualmente solo muestra un saludo con el nombre de usuario. |
| **Escáner de Código de Barras** | **Inexistente (0%)** | Ninguno. | • No están agregadas las dependencias de **CameraX** ni **Google ML Kit Barcode Scanning**.<br>• No está declarado el permiso `android.permission.CAMERA` en `AndroidManifest.xml`. |
| **Diseño y UX/UI Global** | **Básico / Default (35%)** | `InventaryTheme`, `Color.kt` (colores por defecto púrpura de plantilla Compose), Menú Lateral Drawer. | • Colores estándar de plantilla Android sin identidad visual propia.<br>• El menú tipo cajón (Drawer) resulta incómodo en pantallas grandes o para tareas rápidas de cobro/venta; se recomienda una navegación inferior (**NavigationBar**) combinada.<br>• Ausencia de estados vacíos ilustrados, loaders en botones y feedback háptico/sonoro. |

---

### 2.3. Auditoría del Modelo de Datos Actual

El modelo actual en `InventaryDatabase` (versión 2) cuenta con las tablas:
1. `usuarios`: `id_usuario`, `nombre_usuario`, `correo`, `password_hash`.
2. `productos`: `id_producto`, `id_usuario`, `codigo_barras`, `nombre`, `categoria`, `ruta_imagen`.
3. `lotes`: `id_lote`, `id_producto`, `cantidad_inicial`, `cantidad_actual`, `costo_unitario`, `fecha_adquisicion`, `fecha_vencimiento`, `motivo_ingreso`.
4. `movimientos`: `id_movimiento`, `id_lote`, `id_usuario`, `tipo_movimiento`, `cantidad`, `precio_venta_total`, `motivo`, `fecha_movimiento`.

**Problema Estructural Detectado para el "Carrito de Ventas":**
* La tabla `movimientos` actual asocia un movimiento directamente a **un solo lote**.
* Si un usuario vende 3 productos diferentes en una misma transacción (un carrito de compras con varias líneas), el modelo actual requeriría registrar múltiples movimientos dispersos sin un identificador de ticket o venta común.
* Además, si un cliente compra 5 unidades de un producto y el lote más antiguo solo tiene 2 unidades disponibles, el sistema debe tomar 2 unidades del Lote A y 3 unidades del Lote B (regla FIFO/FEFO).
* **Solución requerida en la Base de Datos:** Crear la entidad `Venta` (cabecera: id, usuario, fecha, total, ganancia, método de pago) y `DetalleVenta` o relacionar `Movimiento` con `id_venta`.

---

## 3. Principios de Experiencia de Usuario (UI/UX) y Diseño

Para que la aplicación sea **intuitiva, moderna y con apariencia profesional**, se establecerán las siguientes directrices:

1. **Jerarquía Visual y Tipografía:**
   - Adopción de una paleta cromática profesional orientada a negocios y control financiero:
     * Color Primario: Azul Marino Índigo profundo o Esmeralda oscuro (`#1E3A8A` / `#0F766E`).
     * Superficies: Fondos limpios en modo claro con contrastes suaves (`#F8FAFC`), y modo oscuro con tonalidades Slate (`#0F172A`).
     * Acentos de Estado: Verde éxito (`#16A34A`), Ámbar advertencia (`#D97706`) para productos bajos en stock o próximos a vencer, y Rojo error (`#DC2626`).
2. **Navegación Eficiente (Bottom Navigation):**
   - Una barra inferior de 4 destinos clave accesibles con una sola mano:
     * **Inicio / Dashboard** (Resumen de ventas del día/mes, accesos rápidos).
     * **Vender / POS** (Carrito de compras con escaneo rápido).
     * **Inventario** (Pestañas para Productos y Lotes).
     * **Estadísticas** (Reportes mensuales y rendimiento).
3. **Ergonomía en el Punto de Venta (Carrito):**
   - El vendedor debe poder:
     - Escanear código de barras de manera continua con sonido de confirmación (bip/vibración).
     - Modificar cantidades con botones `+` y `-` rápidos sin necesidad de abrir modales lentos.
     - Ver en todo momento el subtotal, total y un botón fijo para "Finalizar Venta".
4. **Retroalimentación Inmediata:**
   - Diálogos de confirmación antes de eliminar.
   - Snackbars con opción de deshacer cuando aplique.
   - Estados de carga tipo esqueleto (*shimmer*) o indicadores limpios.

---

## 4. Plan de Implementación por Etapas

El desarrollo se organiza en **6 etapas consecutivas y verificables**, diseñadas para garantizar estabilidad y evitar roturas en la base de datos o en la navegación.

```
+---------------------------------------------------------------------------------+
|                                 HOJA DE RUTA                                    |
+---------------------------------------------------------------------------------+
|                                                                                 |
|  [Etapa 1] Sistema de Diseño M3, Arquitectura UI y Dashboard Home               |
|       |                                                                         |
|  [Etapa 2] Rediseño de Productos y Lotes (DatePicker, Estados de Stock)         |
|       |                                                                         |
|  [Etapa 3] Integración de Cámara y Escáner de Códigos de Barras (ML Kit)        |
|       |                                                                         |
|  [Etapa 4] Módulo de Ventas / Carrito POS y Algoritmo FIFO/FEFO                 |
|       |                                                                         |
|  [Etapa 5] Módulo de Estadísticas y Analíticas Mensuales (KPIs y Gráficos)      |
|       |                                                                         |
|  [Etapa 6] Auditoría, Exportación de Datos (PDF/Excel) y Pulido Final           |
|                                                                                 |
+---------------------------------------------------------------------------------+
```

---

### ETAPA 1: Sistema de Diseño Visual M3, Navegación Moderna y Dashboard Home
* **Objetivo:** Transformar la apariencia visual genérica en una interfaz profesional y estructurar la navegación principal.
* **Tareas a ejecutar:**
  1. **Tokens de Diseño y Paleta de Colores:**
     - Actualizar `ui/theme/Color.kt` y `Theme.kt` con una paleta corporativa moderna (Primary, Secondary, Tertiary, Surface, Error y variantes tonales).
     - Tipografía definida con escalado Material 3 para títulos numéricos y etiquetas.
  2. **Estructura de Navegación Principal:**
     - Implementar `NavigationBar` (Bottom Bar) en la pantalla principal para alternar entre: *Dashboard*, *Punto de Venta (Ventas)*, *Inventario/Lotes* y *Estadísticas*.
     - Mantener el drawer o perfil superior para opciones de cuenta y cierre de sesión.
  3. **Dashboard Principal (`HomeScreen`):**
     - Sustituir la pantalla vacía actual por un panel de control con:
       * Tarjetas resumen: *Ventas de hoy*, *Total de productos*, *Lotes críticos / por caducar*, *Valor total del inventario*.
       * Botones de acción rápida: "Nueva Venta", "Añadir Producto", "Escanear Código", "Nuevo Lote".
       * Lista de alertas rápidas (Stock bajo menor a X unidades).

---

### ETAPA 2: Optimización de Productos, Lotes y Reglas de Inventario
* **Objetivo:** Corregir las limitaciones del módulo de inventario actual y preparar los datos para la trazabilidad y las ventas.
* **Tareas a ejecutar:**
  1. **Completar Formulario de Lotes (`AddLoteScreen` y `EditLoteScreen`):**
     - Integrar selector de fecha (`DatePickerDialog` de Material 3) para registrar obligatoriamente o de forma opcional la **fecha de vencimiento**.
     - Añadir cálculo automático del valor de inversión del lote (`cantidad * costoUnitario`).
  2. **Indicadores de Estado en Tarjetas:**
     - En `InventoryScreen`: Badges de color según stock (Verde: > 10 unidades, Ámbar: 1-9 unidades, Rojo: Agotado).
     - En `LotesScreen`: Indicador de proximidad de caducidad (Ej: "Vence en 5 días" en rojo).
  3. **Búsqueda y Filtros Mejorados:**
     - Filtrado por categoría, por código de barras o por estado de disponibilidad.
  4. **Eliminación y Gestión Segura:**
     - Agregar opción de eliminar producto o lote con diálogo de confirmación y validación de integridad referencial.

---

### ETAPA 3: Integración de Cámara y Escaneo de Códigos de Barras (ML Kit + CameraX)
* **Objetivo:** Permitir el escaneo de códigos (EAN-13, UPC, Code 128, QR) directamente desde la cámara del smartphone sin periféricos externos.
* **Tareas a ejecutar:**
  1. **Dependencias y Permisos:**
     - Agregar dependencias en `libs.versions.toml` y `build.gradle.kts`:
       * `androidx.camera:camera-camera2`
       * `androidx.camera:camera-lifecycle`
       * `androidx.camera:camera-view`
       * `com.google.mlkit:barcode-scanning`
     - Declarar `<uses-permission android:name="android.permission.CAMERA" />` en `AndroidManifest.xml`.
  2. **Componente Reutilizable de Cámara (`BarcodeScannerView`):**
     - Crear un composable que maneje el ciclo de vida de `CameraX`, configure el análisis de imagen continuo y use `MlKit` para procesar frames.
     - Implementar visor de escaneo con marco guía (*overlay*) y animación de barrido láser.
     - Incorporar feedback táctil (vibrador del sistema con `Vibrator` / `HapticFeedback`) y sonido de confirmación al detectar un código.
  3. **Puntos de Integración del Escáner:**
     - **En Registro de Producto:** Botón de escáner en el campo `codigo_barras` para auto-rellenar.
     - **En Búsqueda de Inventario:** Botón en la barra de búsqueda para ubicar el producto al instante.
     - **En Punto de Venta / Carrito:** Modo continuo para añadir productos al carrito de forma inmediata.

---

### ETAPA 4: Módulo de Salidas de Productos y Carrito de Ventas (Punto de Venta / POS)
* **Objetivo:** Permitir el registro de salidas de mercancía bajo un flujo similar a un carrito de compras, garantizando la consistencia del stock y el descuento por lotes.
* **Tareas a ejecutar:**
  1. **Evolución del Modelo de Datos (Migración Room v3):**
     - Crear entidad `Venta`:
       * `id_venta: Long` (PK auto-generada).
       * `id_usuario: Long` (FK).
       * `fecha_venta: Long` (timestamp).
       * `total_venta: Double`.
       * `costo_total: Double` (para calcular ganancia neta).
       * `metodo_pago: String` (Efectivo, Tarjeta, Transferencia).
     - Crear entidad `DetalleVenta`:
       * `id_detalle: Long` (PK).
       * `id_venta: Long` (FK a Venta con CASCADE).
       * `id_producto: Long` (FK a Producto).
       * `id_lote: Long` (FK a Lote).
       * `cantidad: Int`.
       * `precio_unitario: Double`.
       * `subtotal: Double`.
     - Actualizar `InventaryDatabase` (migración a versión 3).
  2. **Motor de Descuento de Stock Inteligente (Algoritmo FEFO / FIFO):**
     - Cuando se venden N unidades de un producto:
       1. Consultar lotes activos del producto con `cantidad_actual > 0`.
       2. Ordenar por `fecha_vencimiento ASC` (los que vencen antes salen primero: **FEFO**). Si no tienen vencimiento, por `fecha_adquisicion ASC` (**FIFO**).
       3. Descontar iterativamente de los lotes hasta completar la cantidad vendida.
       4. Registrar en una transacción atómica `@Transaction` de Room: la venta, los detalles y la actualización de cada lote.
  3. **Interfaz de Usuario del Carrito (`SalesScreen` / `CartScreen`):**
     - Lista visual de productos seleccionados con thumbnail/icono, nombre, precio unitario, selector de cantidad (+ / -) y subtotal.
     - Panel lateral o inferior persistente: Total general, botón de vaciar carrito y botón "Cobrar / Registrar Salida".
     - Diálogo de cobro: Cálculo de cambio en efectivo o confirmación de venta.
     - Pantalla de éxito con resumen del ticket de venta.

---

### ETAPA 5: Módulo de Estadísticas y Reportes Mensuales
* **Objetivo:** Brindar visibilidad financiera y operativa del negocio mediante métricas y gráficos organizados por mes.
* **Tareas a ejecutar:**
  1. **Consultas Agregadas en DAOs:**
     - Total de ventas e ingresos por mes (`SUM(total_venta)` agrupado por `strftime('%Y-%m', fecha_venta)`).
     - Costos totales y margen de utilidad neta (`Total Ventas - Costo Total`).
     - Top 5 productos más vendidos del mes.
     - Registro de mermas o salidas por motivo (Venta, Caducado, Dañado).
  2. **Pantalla de Estadísticas (`StatisticsScreen`):**
     - Selector de mes y año (ej. Octubre 2026, Noviembre 2026).
     - **Tarjetas KPI:**
       * Ingresos Totales ($).
       * Ganancia Neta ($).
       * Número de Transacciones realizadas.
       * Ticket promedio.
     - **Visualizaciones Gráficas:**
       * Gráfico de barras de ventas diarias a lo largo del mes.
       * Distribución de ventas por categoría de producto.
       * Lista de productos con mayor rotación.
  3. **Tecnología para Gráficos:**
     - Implementación mediante componentes basados en Compose Canvas personalizados o librería especializada (ej. **Vico Compose** o **MPAndroidChart**).

---

### ETAPA 6: Respaldo Local, Exportación de Reportes y Pulido Final
* **Objetivo:** Asegurar la integridad de la información local, ofrecer portabilidad de datos y afinar la experiencia de usuario.
* **Tareas a ejecutar:**
  1. **Exportación de Reportes Locales:**
     - Generación de reportes mensuales en formato **PDF o CSV** guardados en el almacenamiento del dispositivo o compartibles vía intent (WhatsApp, correo, etc.).
  2. **Copia de Seguridad y Restauración de Base de Datos:**
     - Función para exportar el archivo SQLite de Room a la carpeta de descargas del dispositivo y restaurarlo en caso de cambio de móvil.
  3. **Refinamiento UX y Pruebas:**
     - Gestión offline completa sin excepciones no controladas.
     - Transiciones de pantalla suaves (`AnimatedContent`, `AnimatedVisibility`).
     - Pruebas unitarias de la lógica de descuento FIFO/FEFO y ViewModel de ventas.

---

## 5. Especificación de Nuevas Dependencias a Incorporar

Para cumplir con las etapas previstas, se deberán incluir las siguientes librerías en `gradle/libs.versions.toml`:

```toml
[versions]
camerax = "1.3.4"
mlkitBarcode = "17.3.0"
vico = "2.0.0-alpha.28" # Opcional para gráficas avanzadas en Compose

[libraries]
# CameraX
androidx-camera-core = { group = "androidx.camera", name = "camera-core", version.ref = "camerax" }
androidx-camera-camera2 = { group = "androidx.camera", name = "camera-camera2", version.ref = "camerax" }
androidx-camera-lifecycle = { group = "androidx.camera", name = "camera-lifecycle", version.ref = "camerax" }
androidx-camera-view = { group = "androidx.camera", name = "camera-view", version.ref = "camerax" }

# Google ML Kit Barcode
google-mlkit-barcode = { group = "com.google.mlkit", name = "barcode-scanning", version.ref = "mlkitBarcode" }
```

Y en `AndroidManifest.xml`:
```xml
<uses-feature android:name="android.hardware.camera" android:required="false" />
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.VIBRATE" />
```

---

## 6. Resumen de Recomendaciones Inmediatas

1. **Prioridad 1 (Diseño y Estructura):** Reemplazar la navegación de cajón único por una barra inferior moderna (`NavigationBar`), enriquecer el `HomeScreen` con métricas vivas y unificar la paleta de colores corporativa.
2. **Prioridad 2 (Cámara y Escáner):** Configurar CameraX + ML Kit para dotar a la app de su herramienta de entrada más rápida: la lectura con cámara.
3. **Prioridad 3 (Modelo de Ventas):** Crear las tablas `Venta` y `DetalleVenta` en Room para soportar el carrito con salida por método FEFO/FIFO.
4. **Prioridad 4 (Estadísticas):** Implementar la pantalla mensual de analíticas con KPIs clave y gráficos claros.
