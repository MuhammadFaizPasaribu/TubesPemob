package com.kensato.stokobat.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PenggunaDao {
    @Query("SELECT * FROM pengguna ORDER BY ketua DESC, aktif DESC, id")
    fun semua(): Flow<List<Pengguna>>

    @Query("SELECT * FROM pengguna WHERE id = :id")
    suspend fun byId(id: Long): Pengguna?

    @Query("SELECT * FROM pengguna WHERE username = :username LIMIT 1")
    suspend fun byUsername(username: String): Pengguna?

    @Query("SELECT COUNT(*) FROM pengguna WHERE username = :username AND id != :kecuali")
    suspend fun hitungUsername(username: String, kecuali: Long): Int

    @Query("SELECT COUNT(*) FROM pengguna WHERE ketua = 1 AND aktif = 1")
    suspend fun hitungKetua(): Int

    @Query("SELECT COUNT(*) FROM pengguna")
    suspend fun jumlah(): Int

    @Insert
    suspend fun tambah(p: Pengguna): Long

    @Update
    suspend fun ubah(p: Pengguna)
}

@Dao
interface MasterDao {
    @Query("SELECT * FROM obat WHERE aktif = 1 ORDER BY nama COLLATE NOCASE, kekuatan")
    fun obatAktif(): Flow<List<Obat>>

    @Query("SELECT * FROM obat ORDER BY aktif DESC, nama COLLATE NOCASE, kekuatan")
    fun semuaObat(): Flow<List<Obat>>

    @Query("SELECT * FROM obat WHERE id = :id")
    fun obat(id: Long): Flow<Obat?>

    @Query("SELECT * FROM obat WHERE id = :id")
    suspend fun obatSekali(id: Long): Obat?

    @Query("SELECT * FROM obat WHERE gtin = :gtin LIMIT 1")
    suspend fun obatGtin(gtin: String): Obat?

    @Query("SELECT COUNT(*) FROM obat WHERE kode = :kode AND id != :kecuali")
    suspend fun hitungKode(kode: String, kecuali: Long): Int

    @Query("SELECT COUNT(*) FROM obat WHERE gtin = :gtin AND id != :kecuali")
    suspend fun hitungGtin(gtin: String, kecuali: Long): Int

    @Insert
    suspend fun tambahObat(o: Obat): Long

    @Update
    suspend fun ubahObat(o: Obat)

    @Query("SELECT * FROM pbf ORDER BY aktif DESC, nama")
    fun semuaPbf(): Flow<List<Pbf>>

    @Query("SELECT * FROM pbf WHERE id = :id")
    suspend fun pbf(id: Long): Pbf?

    @Insert
    suspend fun tambahPbf(p: Pbf): Long

    @Update
    suspend fun ubahPbf(p: Pbf)

    @Query("SELECT * FROM ruangan ORDER BY aktif DESC, nama")
    fun semuaRuangan(): Flow<List<Ruangan>>

    @Query("SELECT * FROM ruangan WHERE id = :id")
    suspend fun ruangan(id: Long): Ruangan?

    @Insert
    suspend fun tambahRuangan(r: Ruangan): Long

    @Update
    suspend fun ubahRuangan(r: Ruangan)
}

private const val SQL_SALDO_BATCH = """
    COALESCE((SELECT SUM(m.qty) FROM mutasi_stok m WHERE m.batchId = b.id), 0) AS saldo,
    COALESCE((SELECT SUM(i.jumlah) FROM dokumen_item i JOIN dokumen d ON d.id = i.dokumenId
              WHERE i.batchId = b.id AND d.status IN ('MENUNGGU', 'DITERUSKAN')
              AND d.jenis IN ('DISTRIBUSI', 'RETUR', 'PEMUSNAHAN')), 0) AS dipesan
"""

@Dao
interface StokDao {
    @Query(
        """
        SELECT o.*,
          COALESCE((SELECT SUM(m.qty) FROM mutasi_stok m WHERE m.obatId = o.id), 0) AS saldo,
          COALESCE((SELECT SUM(m.qty) FROM mutasi_stok m JOIN batch b ON b.id = m.batchId
                    WHERE m.obatId = o.id AND b.ed <= :hariIni), 0) AS saldoKedaluwarsa,
          COALESCE((SELECT SUM(i.jumlah) FROM dokumen_item i JOIN dokumen d ON d.id = i.dokumenId
                    WHERE i.obatId = o.id AND d.status IN ('MENUNGGU', 'DITERUSKAN')
                    AND d.jenis IN ('DISTRIBUSI', 'RETUR', 'PEMUSNAHAN')), 0) AS dipesan,
          (SELECT MIN(b.ed) FROM batch b WHERE b.obatId = o.id AND b.ed > :hariIni
             AND (SELECT COALESCE(SUM(m.qty), 0) FROM mutasi_stok m WHERE m.batchId = b.id) > 0) AS edTerdekat,
          (SELECT MIN(m.waktu) FROM mutasi_stok m WHERE m.obatId = o.id AND m.jenis = 'TERIMA') AS pertamaMasuk,
          (SELECT MAX(m.waktu) FROM mutasi_stok m WHERE m.obatId = o.id AND m.jenis = 'DISTRIBUSI') AS terakhirKeluar
        FROM obat o WHERE o.aktif = 1 ORDER BY o.nama COLLATE NOCASE, o.kekuatan
        """
    )
    fun ringkasan(hariIni: Long): Flow<List<StokObat>>

    @Query("SELECT b.*, $SQL_SALDO_BATCH FROM batch b WHERE b.obatId = :obatId ORDER BY b.ed, b.id")
    fun batchObat(obatId: Long): Flow<List<BatchSaldo>>

    @Query("SELECT b.*, $SQL_SALDO_BATCH FROM batch b WHERE b.obatId = :obatId ORDER BY b.ed, b.id")
    suspend fun batchObatSekali(obatId: Long): List<BatchSaldo>

    @Query("SELECT b.*, $SQL_SALDO_BATCH FROM batch b WHERE b.ed <= :hariIni ORDER BY b.ed, b.id")
    fun batchKedaluwarsa(hariIni: Long): Flow<List<BatchSaldo>>

    @Query("SELECT COALESCE(SUM(qty), 0) FROM mutasi_stok WHERE batchId = :batchId")
    suspend fun saldoBatch(batchId: Long): Int

    @Query("SELECT COUNT(*) FROM mutasi_stok WHERE obatId = :obatId")
    suspend fun jumlahMutasiObat(obatId: Long): Int

    @Query("SELECT * FROM batch WHERE obatId = :obatId AND noBatch = :noBatch LIMIT 1")
    suspend fun cariBatch(obatId: Long, noBatch: String): Batch?

    @Insert
    suspend fun tambahBatch(b: Batch): Long

    @Insert
    suspend fun catatMutasi(m: List<MutasiStok>)

    @Query(
        """
        SELECT m.*, b.noBatch AS noBatch, b.ed AS ed FROM mutasi_stok m
        JOIN batch b ON b.id = m.batchId
        WHERE m.obatId = :obatId ORDER BY m.waktu, m.id
        """
    )
    fun kartuStok(obatId: Long): Flow<List<BarisMutasi>>

    @Query(
        """
        SELECT o.id AS obatId, o.kode AS kode, o.nama AS nama, o.kekuatan AS kekuatan, o.satuanKecil AS satuanKecil,
          COALESCE((SELECT SUM(m.qty) FROM mutasi_stok m WHERE m.obatId = o.id AND m.tanggal < :dari), 0) AS awal,
          COALESCE((SELECT SUM(m.qty) FROM mutasi_stok m WHERE m.obatId = o.id
                    AND m.tanggal BETWEEN :dari AND :sampai AND m.jenis = 'TERIMA'), 0) AS masuk,
          COALESCE((SELECT -SUM(m.qty) FROM mutasi_stok m WHERE m.obatId = o.id
                    AND m.tanggal BETWEEN :dari AND :sampai
                    AND m.jenis IN ('DISTRIBUSI', 'RETUR', 'PEMUSNAHAN')), 0) AS keluar,
          COALESCE((SELECT SUM(m.qty) FROM mutasi_stok m WHERE m.obatId = o.id
                    AND m.tanggal BETWEEN :dari AND :sampai AND m.jenis = 'OPNAME'), 0) AS penyesuaian
        FROM obat o ORDER BY o.nama COLLATE NOCASE, o.kekuatan
        """
    )
    suspend fun laporan(dari: Long, sampai: Long): List<BarisLaporan>
}

private const val SQL_DOKUMEN = """
    SELECT d.*, p.nama AS namaPembuat, pr.nama AS namaPemeriksa, v.nama AS namaVerifikator, pb.nama AS namaPbf, r.nama AS namaRuangan,
      (SELECT COUNT(*) FROM dokumen_item i WHERE i.dokumenId = d.id) AS jumlahItem
    FROM dokumen d
    JOIN pengguna p ON p.id = d.dibuatOleh
    LEFT JOIN pengguna pr ON pr.id = d.diperiksaOleh
    LEFT JOIN pengguna v ON v.id = d.diverifikasiOleh
    LEFT JOIN pbf pb ON pb.id = d.pbfId
    LEFT JOIN ruangan r ON r.id = d.ruanganId
"""

@Dao
interface DokumenDao {
    @Insert
    suspend fun tambah(d: Dokumen): Long

    @Insert
    suspend fun tambahItem(items: List<DokumenItem>)

    @Update
    suspend fun ubah(d: Dokumen)

    @Update
    suspend fun ubahItem(items: List<DokumenItem>)

    @Query("SELECT * FROM dokumen WHERE id = :id")
    suspend fun byId(id: Long): Dokumen?

    @Query("SELECT * FROM dokumen_item WHERE dokumenId = :dokumenId ORDER BY id")
    suspend fun itemSekali(dokumenId: Long): List<DokumenItem>

    @Query("SELECT COUNT(*) FROM dokumen WHERE noDokumen LIKE :awalan || '%'")
    suspend fun hitungNomor(awalan: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM dokumen WHERE jenis = 'TERIMA' AND pbfId = :pbfId
        AND noFaktur = :noFaktur AND status IN ('MENUNGGU', 'DITERUSKAN', 'FINAL')
        """
    )
    suspend fun hitungFaktur(pbfId: Long, noFaktur: String): Int

    @Query(
        """
        SELECT noFaktur FROM dokumen WHERE jenis = 'TERIMA' AND pbfId = :pbfId AND noFaktur IS NOT NULL
        AND status IN ('MENUNGGU', 'DITERUSKAN', 'FINAL') ORDER BY waktuDibuat DESC
        """
    )
    suspend fun fakturPbf(pbfId: Long): List<String>

    @Query("$SQL_DOKUMEN ORDER BY d.waktuDibuat DESC")
    fun semua(): Flow<List<DokumenRingkas>>

    @Query("$SQL_DOKUMEN WHERE d.status IN ('MENUNGGU', 'DITERUSKAN') ORDER BY d.waktuDibuat")
    fun menunggu(): Flow<List<DokumenRingkas>>

    @Query("$SQL_DOKUMEN WHERE d.id = :id")
    fun ringkas(id: Long): Flow<DokumenRingkas?>

    @Query(
        """
        SELECT i.*, o.nama AS namaObat, o.namaTallMan AS namaTallMan, o.kekuatan AS kekuatan,
          o.satuanKecil AS satuanKecil, o.satuanTengah AS satuanTengah, o.isiTengah AS isiTengah,
          o.satuanBesar AS satuanBesar, o.isiBesar AS isiBesar,
          o.highAlert AS highAlert, o.lasa AS lasa, o.golongan AS golongan
        FROM dokumen_item i JOIN obat o ON o.id = i.obatId
        WHERE i.dokumenId = :dokumenId ORDER BY i.id
        """
    )
    fun itemDetail(dokumenId: Long): Flow<List<ItemDetail>>
}

@Dao
interface AuditDao {
    @Insert
    suspend fun catat(a: AuditLog)

    @Query("SELECT * FROM audit_log ORDER BY waktu DESC, id DESC LIMIT 300")
    fun terbaru(): Flow<List<AuditLog>>
}

@Dao
interface PermintaanDao {
    @Insert
    suspend fun tambah(p: Permintaan): Long

    @Update
    suspend fun ubah(p: Permintaan)

    @Query("SELECT * FROM permintaan WHERE id = :id")
    suspend fun byId(id: Long): Permintaan?

    @Query("SELECT * FROM permintaan WHERE dokumenId = :dokumenId LIMIT 1")
    suspend fun untukDokumen(dokumenId: Long): Permintaan?

    @Query(
        """
        SELECT * FROM permintaan
        ORDER BY CASE status WHEN 'TERBUKA' THEN 0 WHEN 'DIPROSES' THEN 1 ELSE 2 END, waktuDibuat DESC
        """
    )
    fun semua(): Flow<List<Permintaan>>
}
