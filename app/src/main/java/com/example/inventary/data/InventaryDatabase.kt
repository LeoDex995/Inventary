package com.example.inventary.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.inventary.data.dao.GastoDao
import com.example.inventary.data.dao.LoteDao
import com.example.inventary.data.dao.MonedaDao
import com.example.inventary.data.dao.MovimientoDao
import com.example.inventary.data.dao.NegocioDao
import com.example.inventary.data.dao.ProductoDao
import com.example.inventary.data.dao.UsuarioDao
import com.example.inventary.data.dao.VentaDao
import com.example.inventary.data.entity.DetalleVenta
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.entity.Lote
import com.example.inventary.data.entity.MiembroNegocio
import com.example.inventary.data.entity.Moneda
import com.example.inventary.data.entity.Movimiento
import com.example.inventary.data.entity.Negocio
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.Usuario
import com.example.inventary.data.entity.Venta

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE productos ADD COLUMN precio_venta REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE productos ADD COLUMN activo INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_productos_id_usuario_codigo_barras ON productos(id_usuario, codigo_barras)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_usuarios_correo ON usuarios(correo)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS ventas (
                id_venta INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                id_usuario INTEGER NOT NULL,
                fecha_venta INTEGER NOT NULL,
                total_venta REAL NOT NULL,
                costo_total REAL NOT NULL,
                metodo_pago TEXT NOT NULL,
                monto_recibido REAL,
                cambio REAL,
                notas TEXT,
                FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ventas_id_usuario ON ventas(id_usuario)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ventas_fecha_venta ON ventas(fecha_venta)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS detalles_venta (
                id_detalle INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                id_venta INTEGER NOT NULL,
                id_producto INTEGER NOT NULL,
                id_lote INTEGER,
                cantidad INTEGER NOT NULL,
                precio_unitario REAL NOT NULL,
                costo_unitario REAL NOT NULL,
                subtotal REAL NOT NULL,
                FOREIGN KEY (id_venta) REFERENCES ventas(id_venta) ON DELETE CASCADE,
                FOREIGN KEY (id_producto) REFERENCES productos(id_producto) ON DELETE CASCADE,
                FOREIGN KEY (id_lote) REFERENCES lotes(id_lote) ON DELETE SET_NULL
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_detalles_venta_id_venta ON detalles_venta(id_venta)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_detalles_venta_id_producto ON detalles_venta(id_producto)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_detalles_venta_id_lote ON detalles_venta(id_lote)")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE usuarios ADD COLUMN supabase_uid TEXT")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_usuarios_supabase_uid ON usuarios(supabase_uid)")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Recrear tabla movimientos para cambiar ON DELETE CASCADE a ON DELETE SET_NULL en id_lote
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS movimientos_new (
                id_movimiento INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                id_lote INTEGER,
                id_usuario INTEGER NOT NULL,
                tipo_movimiento TEXT NOT NULL,
                cantidad INTEGER NOT NULL,
                precio_venta_total REAL,
                motivo TEXT NOT NULL,
                fecha_movimiento INTEGER NOT NULL,
                FOREIGN KEY (id_lote) REFERENCES lotes(id_lote) ON DELETE SET_NULL,
                FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario) ON DELETE RESTRICT
            )
        """.trimIndent())

        db.execSQL("""
            INSERT INTO movimientos_new (
                id_movimiento, id_lote, id_usuario, tipo_movimiento, cantidad, precio_venta_total, motivo, fecha_movimiento
            )
            SELECT id_movimiento, id_lote, id_usuario, tipo_movimiento, cantidad, precio_venta_total, motivo, fecha_movimiento
            FROM movimientos
        """.trimIndent())

        db.execSQL("DROP TABLE movimientos")
        db.execSQL("ALTER TABLE movimientos_new RENAME TO movimientos")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_movimientos_id_lote ON movimientos(id_lote)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_movimientos_id_usuario ON movimientos(id_usuario)")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()

        // 1. Crear tabla negocios
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS negocios (
                id_negocio INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                nombre TEXT NOT NULL,
                codigo_invitacion TEXT NOT NULL,
                propietario_supabase_id TEXT NOT NULL,
                logo_url TEXT,
                activo INTEGER NOT NULL DEFAULT 1,
                updated_at INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_negocios_supabase_id ON negocios(supabase_id)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_negocios_codigo_invitacion ON negocios(codigo_invitacion)")

        // 2. Crear tabla miembros_negocio
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS miembros_negocio (
                id_miembro INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                id_negocio INTEGER NOT NULL,
                id_usuario INTEGER NOT NULL,
                rol TEXT NOT NULL,
                activo INTEGER NOT NULL DEFAULT 1,
                joined_at INTEGER NOT NULL,
                FOREIGN KEY (id_negocio) REFERENCES negocios(id_negocio) ON DELETE CASCADE,
                FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_miembros_negocio_id_negocio ON miembros_negocio(id_negocio)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_miembros_negocio_id_usuario ON miembros_negocio(id_usuario)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_miembros_negocio_id_negocio_id_usuario ON miembros_negocio(id_negocio, id_usuario)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_miembros_negocio_supabase_id ON miembros_negocio(supabase_id)")

        // 3. Modificar tabla usuarios (avatar_url, updated_at)
        db.execSQL("ALTER TABLE usuarios ADD COLUMN avatar_url TEXT")
        db.execSQL("ALTER TABLE usuarios ADD COLUMN updated_at INTEGER NOT NULL DEFAULT $now")

        // 4. Migrar negocios por defecto para usuarios existentes
        db.execSQL("""
            INSERT OR IGNORE INTO negocios (id_negocio, supabase_id, nombre, codigo_invitacion, propietario_supabase_id, activo, updated_at)
            SELECT id_usuario, COALESCE(supabase_uid, 'local-' || id_usuario), 'Mi Negocio', 'INV-' || id_usuario, COALESCE(supabase_uid, ''), 1, $now
            FROM usuarios
        """.trimIndent())

        db.execSQL("""
            INSERT OR IGNORE INTO miembros_negocio (id_negocio, id_usuario, supabase_id, rol, activo, joined_at)
            SELECT id_usuario, id_usuario, 'm-' || id_usuario, 'PROPIETARIO', 1, $now
            FROM usuarios
        """.trimIndent())

        // 5. Recrear productos con id_negocio
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS productos_new (
                id_producto INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                id_negocio INTEGER NOT NULL,
                codigo_barras TEXT NOT NULL,
                nombre TEXT NOT NULL,
                categoria TEXT NOT NULL,
                precio_venta REAL NOT NULL DEFAULT 0.0,
                ruta_imagen TEXT,
                imagen_url TEXT,
                activo INTEGER NOT NULL DEFAULT 1,
                updated_at INTEGER NOT NULL,
                sync_status TEXT NOT NULL DEFAULT 'SYNCED',
                FOREIGN KEY (id_negocio) REFERENCES negocios(id_negocio) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO productos_new (
                id_producto, supabase_id, id_negocio, codigo_barras, nombre, categoria,
                precio_venta, ruta_imagen, imagen_url, activo, updated_at, sync_status
            )
            SELECT id_producto, 'mig-prod-' || id_producto, id_usuario, codigo_barras, nombre, categoria,
                   precio_venta, ruta_imagen, NULL, activo, $now, 'PENDING_SYNC'
            FROM productos
        """.trimIndent())
        db.execSQL("DROP TABLE productos")
        db.execSQL("ALTER TABLE productos_new RENAME TO productos")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_productos_id_negocio ON productos(id_negocio)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_productos_id_negocio_codigo_barras ON productos(id_negocio, codigo_barras)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_productos_supabase_id ON productos(supabase_id)")

        // 6. Recrear lotes con id_negocio
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS lotes_new (
                id_lote INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                id_negocio INTEGER NOT NULL,
                id_producto INTEGER NOT NULL,
                cantidad_inicial INTEGER NOT NULL,
                cantidad_actual INTEGER NOT NULL,
                costo_unitario REAL NOT NULL,
                fecha_adquisicion INTEGER NOT NULL,
                fecha_vencimiento INTEGER,
                motivo_ingreso TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                sync_status TEXT NOT NULL DEFAULT 'SYNCED',
                FOREIGN KEY (id_producto) REFERENCES productos(id_producto) ON DELETE CASCADE,
                FOREIGN KEY (id_negocio) REFERENCES negocios(id_negocio) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO lotes_new (
                id_lote, supabase_id, id_negocio, id_producto, cantidad_inicial, cantidad_actual,
                costo_unitario, fecha_adquisicion, fecha_vencimiento, motivo_ingreso, updated_at, sync_status
            )
            SELECT l.id_lote, 'mig-lote-' || l.id_lote, p.id_negocio, l.id_producto, l.cantidad_inicial, l.cantidad_actual,
                   l.costo_unitario, l.fecha_adquisicion, l.fecha_vencimiento, l.motivo_ingreso, $now, 'PENDING_SYNC'
            FROM lotes l
            INNER JOIN productos p ON l.id_producto = p.id_producto
        """.trimIndent())
        db.execSQL("DROP TABLE lotes")
        db.execSQL("ALTER TABLE lotes_new RENAME TO lotes")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_lotes_id_producto ON lotes(id_producto)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_lotes_id_negocio ON lotes(id_negocio)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_lotes_supabase_id ON lotes(supabase_id)")

        // 7. Recrear ventas con id_negocio
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS ventas_new (
                id_venta INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                id_negocio INTEGER NOT NULL,
                id_usuario INTEGER NOT NULL,
                fecha_venta INTEGER NOT NULL,
                total_venta REAL NOT NULL,
                costo_total REAL NOT NULL,
                metodo_pago TEXT NOT NULL,
                monto_recibido REAL,
                cambio REAL,
                notas TEXT,
                updated_at INTEGER NOT NULL,
                sync_status TEXT NOT NULL DEFAULT 'SYNCED',
                FOREIGN KEY (id_negocio) REFERENCES negocios(id_negocio) ON DELETE CASCADE,
                FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario) ON DELETE RESTRICT
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO ventas_new (
                id_venta, supabase_id, id_negocio, id_usuario, fecha_venta, total_venta,
                costo_total, metodo_pago, monto_recibido, cambio, notas, updated_at, sync_status
            )
            SELECT id_venta, 'mig-venta-' || id_venta, id_usuario, id_usuario, fecha_venta, total_venta,
                   costo_total, metodo_pago, monto_recibido, cambio, notas, $now, 'PENDING_SYNC'
            FROM ventas
        """.trimIndent())
        db.execSQL("DROP TABLE ventas")
        db.execSQL("ALTER TABLE ventas_new RENAME TO ventas")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ventas_id_negocio ON ventas(id_negocio)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ventas_id_usuario ON ventas(id_usuario)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ventas_fecha_venta ON ventas(fecha_venta)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_ventas_supabase_id ON ventas(supabase_id)")

        // 8. Recrear detalles_venta con supabase_id
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS detalles_venta_new (
                id_detalle INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                id_venta INTEGER NOT NULL,
                id_producto INTEGER NOT NULL,
                id_lote INTEGER,
                cantidad INTEGER NOT NULL,
                precio_unitario REAL NOT NULL,
                costo_unitario REAL NOT NULL,
                subtotal REAL NOT NULL,
                FOREIGN KEY (id_venta) REFERENCES ventas(id_venta) ON DELETE CASCADE,
                FOREIGN KEY (id_producto) REFERENCES productos(id_producto) ON DELETE RESTRICT,
                FOREIGN KEY (id_lote) REFERENCES lotes(id_lote) ON DELETE SET_NULL
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO detalles_venta_new (
                id_detalle, supabase_id, id_venta, id_producto, id_lote,
                cantidad, precio_unitario, costo_unitario, subtotal
            )
            SELECT id_detalle, 'mig-det-' || id_detalle, id_venta, id_producto, id_lote,
                   cantidad, precio_unitario, costo_unitario, subtotal
            FROM detalles_venta
        """.trimIndent())
        db.execSQL("DROP TABLE detalles_venta")
        db.execSQL("ALTER TABLE detalles_venta_new RENAME TO detalles_venta")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_detalles_venta_id_venta ON detalles_venta(id_venta)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_detalles_venta_id_producto ON detalles_venta(id_producto)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_detalles_venta_id_lote ON detalles_venta(id_lote)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_detalles_venta_supabase_id ON detalles_venta(supabase_id)")

        // 9. Recrear movimientos con id_negocio
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS movimientos_new (
                id_movimiento INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                id_negocio INTEGER NOT NULL,
                id_lote INTEGER,
                id_usuario INTEGER NOT NULL,
                tipo_movimiento TEXT NOT NULL,
                cantidad INTEGER NOT NULL,
                precio_venta_total REAL,
                motivo TEXT NOT NULL,
                fecha_movimiento INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                sync_status TEXT NOT NULL DEFAULT 'SYNCED',
                FOREIGN KEY (id_negocio) REFERENCES negocios(id_negocio) ON DELETE CASCADE,
                FOREIGN KEY (id_lote) REFERENCES lotes(id_lote) ON DELETE SET_NULL,
                FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario) ON DELETE RESTRICT
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO movimientos_new (
                id_movimiento, supabase_id, id_negocio, id_lote, id_usuario, tipo_movimiento,
                cantidad, precio_venta_total, motivo, fecha_movimiento, updated_at, sync_status
            )
            SELECT id_movimiento, 'mig-mov-' || id_movimiento, id_usuario, id_lote, id_usuario, tipo_movimiento,
                   cantidad, precio_venta_total, motivo, fecha_movimiento, $now, 'PENDING_SYNC'
            FROM movimientos
        """.trimIndent())
        db.execSQL("DROP TABLE movimientos")
        db.execSQL("ALTER TABLE movimientos_new RENAME TO movimientos")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_movimientos_id_negocio ON movimientos(id_negocio)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_movimientos_id_lote ON movimientos(id_lote)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_movimientos_id_usuario ON movimientos(id_usuario)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_movimientos_supabase_id ON movimientos(supabase_id)")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Agregar columna moneda_codigo a negocios
        db.execSQL("ALTER TABLE negocios ADD COLUMN moneda_codigo TEXT NOT NULL DEFAULT 'PEN'")

        // 2. Crear tabla monedas
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS monedas (
                codigo_iso TEXT PRIMARY KEY NOT NULL,
                nombre TEXT NOT NULL,
                simbolo TEXT NOT NULL,
                pais_principal TEXT NOT NULL,
                paises_busqueda TEXT NOT NULL,
                decimales INTEGER NOT NULL DEFAULT 2,
                activo INTEGER NOT NULL DEFAULT 1
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_monedas_codigo_iso ON monedas(codigo_iso)")

        // Semillas iniciales para funcionamiento offline inmediato
        db.execSQL("""
            INSERT OR IGNORE INTO monedas (codigo_iso, nombre, simbolo, pais_principal, paises_busqueda, decimales, activo) VALUES
            ('PEN', 'Sol peruano', 'S/', 'Perú', 'Peru PE sol soles', 2, 1),
            ('USD', 'Dólar estadounidense', '$', 'Estados Unidos', 'EEUU USA US dollar dolar Panama Ecuador El Salvador', 2, 1),
            ('EUR', 'Euro', '€', 'Unión Europea', 'Europa Espana Spain Alemania Francia Italia Portugal', 2, 1),
            ('MXN', 'Peso mexicano', '$', 'México', 'Mexico MX peso pesos', 2, 1),
            ('COP', 'Peso colombiano', '$', 'Colombia', 'CO peso pesos', 0, 1),
            ('ARS', 'Peso argentino', '$', 'Argentina', 'AR peso pesos', 2, 1),
            ('CLP', 'Peso chileno', '$', 'Chile', 'CL peso pesos', 0, 1),
            ('BOB', 'Boliviano', 'Bs', 'Bolivia', 'BO bolivianos', 2, 1)
        """.trimIndent())

        // 3. Recrear ventas para incorporar numero_venta con correlativo incremental único por negocio
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS ventas_v8 (
                id_venta INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                id_negocio INTEGER NOT NULL,
                id_usuario INTEGER NOT NULL,
                numero_venta INTEGER NOT NULL DEFAULT 1,
                fecha_venta INTEGER NOT NULL,
                total_venta REAL NOT NULL,
                costo_total REAL NOT NULL,
                metodo_pago TEXT NOT NULL,
                monto_recibido REAL,
                cambio REAL,
                notas TEXT,
                updated_at INTEGER NOT NULL,
                sync_status TEXT NOT NULL DEFAULT 'SYNCED',
                FOREIGN KEY (id_negocio) REFERENCES negocios(id_negocio) ON DELETE CASCADE,
                FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario) ON DELETE RESTRICT
            )
        """.trimIndent())

        // Asignar numero_venta correlativo ordenado por fecha de venta para mantener la integridad
        db.execSQL("""
            INSERT INTO ventas_v8 (
                id_venta, supabase_id, id_negocio, id_usuario, numero_venta, fecha_venta,
                total_venta, costo_total, metodo_pago, monto_recibido, cambio, notas, updated_at, sync_status
            )
            SELECT id_venta, supabase_id, id_negocio, id_usuario,
                   ROW_NUMBER() OVER (PARTITION BY id_negocio ORDER BY fecha_venta ASC, id_venta ASC) AS numero_venta,
                   fecha_venta, total_venta, costo_total, metodo_pago, monto_recibido, cambio, notas, updated_at, sync_status
            FROM ventas
        """.trimIndent())

        db.execSQL("DROP TABLE ventas")
        db.execSQL("ALTER TABLE ventas_v8 RENAME TO ventas")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ventas_id_negocio ON ventas(id_negocio)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ventas_id_usuario ON ventas(id_usuario)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_ventas_fecha_venta ON ventas(fecha_venta)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_ventas_supabase_id ON ventas(supabase_id)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_ventas_id_negocio_numero_venta ON ventas(id_negocio, numero_venta)")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE negocios ADD COLUMN eliminado INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE negocios ADD COLUMN eliminado_en INTEGER")
        db.execSQL("ALTER TABLE usuarios ADD COLUMN portada_url TEXT")
        db.execSQL("ALTER TABLE usuarios ADD COLUMN descripcion TEXT")
        db.execSQL("ALTER TABLE usuarios ADD COLUMN activo INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE usuarios ADD COLUMN eliminacion_solicitada_en INTEGER")
        db.execSQL("ALTER TABLE usuarios ADD COLUMN eliminacion_programada_para INTEGER")
        db.execSQL("ALTER TABLE ventas ADD COLUMN descuento REAL NOT NULL DEFAULT 0.0")
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS gastos (
                id TEXT NOT NULL PRIMARY KEY,
                negocio_id TEXT NOT NULL,
                usuario_id TEXT NOT NULL,
                titulo TEXT NOT NULL,
                monto REAL NOT NULL,
                descripcion TEXT,
                fecha_gasto INTEGER NOT NULL,
                sincronizado INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS index_gastos_negocio_id_fecha_gasto ON gastos (negocio_id, fecha_gasto)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_gastos_usuario_id ON gastos (usuario_id)")

        db.execSQL("ALTER TABLE ventas ADD COLUMN anio_venta INTEGER NOT NULL DEFAULT 2026")
        db.execSQL("DROP INDEX IF EXISTS index_ventas_id_negocio_numero_venta")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_ventas_id_negocio_anio_venta_numero_venta ON ventas(id_negocio, anio_venta, numero_venta)")

        db.execSQL("ALTER TABLE movimientos ADD COLUMN costo_unitario REAL NOT NULL DEFAULT 0.0")
    }
}

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE negocios SET activo = 0 WHERE eliminado = 1")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS negocios_v11 (
                id_negocio INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                supabase_id TEXT NOT NULL,
                nombre TEXT NOT NULL,
                codigo_invitacion TEXT NOT NULL,
                propietario_supabase_id TEXT NOT NULL,
                logo_url TEXT,
                moneda_codigo TEXT NOT NULL DEFAULT 'PEN',
                activo INTEGER NOT NULL DEFAULT 1,
                eliminado_en INTEGER,
                updated_at INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO negocios_v11 (
                id_negocio, supabase_id, nombre, codigo_invitacion, propietario_supabase_id,
                logo_url, moneda_codigo, activo, eliminado_en, updated_at
            )
            SELECT id_negocio, supabase_id, nombre, codigo_invitacion, propietario_supabase_id,
                   logo_url, moneda_codigo, activo, eliminado_en, updated_at
            FROM negocios
        """.trimIndent())
        db.execSQL("DROP TABLE negocios")
        db.execSQL("ALTER TABLE negocios_v11 RENAME TO negocios")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_negocios_supabase_id ON negocios(supabase_id)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_negocios_codigo_invitacion ON negocios(codigo_invitacion)")
    }
}

val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE productos ADD COLUMN tipo_item TEXT NOT NULL DEFAULT 'PRODUCTO'")
        db.execSQL("ALTER TABLE productos ADD COLUMN controlar_stock INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE lotes ADD COLUMN costo_total_lote REAL NOT NULL DEFAULT 0.0")
        db.execSQL("UPDATE lotes SET costo_total_lote = ROUND(costo_unitario * cantidad_inicial, 2) WHERE costo_total_lote = 0.0 AND costo_unitario > 0.0")
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE ventas ADD COLUMN nombre_vendedor TEXT NOT NULL DEFAULT 'Usuario'")
        db.execSQL("""
            UPDATE ventas
            SET nombre_vendedor = COALESCE(
                (SELECT u.nombre_usuario FROM usuarios u WHERE u.id_usuario = ventas.id_usuario),
                'Usuario'
            )
        """.trimIndent())
    }
}

@Database(
    entities = [
        Usuario::class,
        Negocio::class,
        MiembroNegocio::class,
        Producto::class,
        Lote::class,
        Movimiento::class,
        Venta::class,
        DetalleVenta::class,
        Moneda::class,
        Gasto::class
    ],
    version = 13,
    exportSchema = false
)
abstract class InventaryDatabase : RoomDatabase() {
    abstract fun usuarioDao(): UsuarioDao
    abstract fun negocioDao(): NegocioDao
    abstract fun productoDao(): ProductoDao
    abstract fun loteDao(): LoteDao
    abstract fun movimientoDao(): MovimientoDao
    abstract fun ventaDao(): VentaDao
    abstract fun monedaDao(): MonedaDao
    abstract fun gastoDao(): GastoDao

    companion object {
        @Volatile
        private var INSTANCE: InventaryDatabase? = null

        fun getDatabase(context: Context): InventaryDatabase {
            return INSTANCE ?: synchronized(this) {
                val builder = Room.databaseBuilder(
                    context.applicationContext,
                    InventaryDatabase::class.java,
                    "inventary_database"
                )
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13)

                if (com.example.inventary.BuildConfig.DEBUG) {
                    builder.fallbackToDestructiveMigration()
                }

                val instance = builder.build()
                INSTANCE = instance
                instance
            }
        }
    }
}
