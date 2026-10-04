package com.kensato.stokobat.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Pengguna::class, Obat::class, Batch::class, Pbf::class, Ruangan::class,
        Dokumen::class, DokumenItem::class, MutasiStok::class, AuditLog::class, Permintaan::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pengguna(): PenggunaDao
    abstract fun master(): MasterDao
    abstract fun stok(): StokDao
    abstract fun dokumen(): DokumenDao
    abstract fun audit(): AuditDao
    abstract fun permintaan(): PermintaanDao

    companion object {
        fun buat(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "stok_obat_kensato.db")
                .addCallback(kunciBukuBesar)
                .fallbackToDestructiveMigration()
                .build()

        private val kunciBukuBesar = object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) = pasangPengaman(db)

            private fun pasangPengaman(db: SupportSQLiteDatabase) {
                for (tabel in listOf("mutasi_stok", "audit_log")) {
                    db.execSQL(
                        "CREATE TRIGGER IF NOT EXISTS ${tabel}_tanpa_ubah BEFORE UPDATE ON $tabel " +
                            "BEGIN SELECT RAISE(ABORT, 'Data $tabel tidak boleh diubah'); END"
                    )
                    db.execSQL(
                        "CREATE TRIGGER IF NOT EXISTS ${tabel}_tanpa_hapus BEFORE DELETE ON $tabel " +
                            "BEGIN SELECT RAISE(ABORT, 'Data $tabel tidak boleh dihapus'); END"
                    )
                }
            }
        }
    }
}
