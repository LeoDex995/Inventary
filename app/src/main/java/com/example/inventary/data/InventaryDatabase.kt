package com.example.inventary.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.inventary.data.dao.LoteDao
import com.example.inventary.data.dao.MovimientoDao
import com.example.inventary.data.dao.ProductoDao
import com.example.inventary.data.dao.UsuarioDao
import com.example.inventary.data.dao.VentaDao
import com.example.inventary.data.entity.DetalleVenta
import com.example.inventary.data.entity.Lote
import com.example.inventary.data.entity.Movimiento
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

@Database(
    entities = [Usuario::class, Producto::class, Lote::class, Movimiento::class, Venta::class, DetalleVenta::class],
    version = 6,
    exportSchema = false
)
abstract class InventaryDatabase : RoomDatabase() {
    abstract fun usuarioDao(): UsuarioDao
    abstract fun productoDao(): ProductoDao
    abstract fun loteDao(): LoteDao
    abstract fun movimientoDao(): MovimientoDao
    abstract fun ventaDao(): VentaDao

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
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)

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

