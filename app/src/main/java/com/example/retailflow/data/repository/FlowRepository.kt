package com.example.retailflow.data.repository

import androidx.room.withTransaction
import com.example.retailflow.data.local.AccessTotals
import com.example.retailflow.data.local.AppDatabase
import com.example.retailflow.data.local.FlowEntryEntity
import com.example.retailflow.data.local.HistoryEntity
import com.example.retailflow.data.local.ShiftAccessEntity
import com.example.retailflow.data.remote.TurnoResponse
import com.example.retailflow.data.remote.toRequest
import com.example.retailflow.domain.AccessStatsCalculator
import kotlinx.coroutines.flow.Flow

/**
 * Única puerta de acceso a los datos de flujo/historial.
 * El ViewModel ya no conoce el DAO: si mañana los datos vinieran de una API,
 * solo cambia este archivo.
 * Room es la fuente principal (funciona sin internet); la nube es una copia que se sincroniza.
 */
class FlowRepository(
    private val db: AppDatabase,
    private val remote: RemoteTurnoRepository
) {
    private val dao = db.historyDao()

    val history: Flow<List<HistoryEntity>> = dao.getAllHistory()
    val entries: Flow<List<FlowEntryEntity>> = dao.getAllEntries()

    /** Personas y compradores por acceso, sumando TODOS los turnos cerrados. */
    val accessTotals: Flow<List<AccessTotals>> = dao.getAccessTotals()

    suspend fun repairDateLabels() = dao.repairDateLabels()

    suspend fun addEntry(entry: FlowEntryEntity) = dao.insertEntry(entry)

    suspend fun updateEntry(entry: FlowEntryEntity) = dao.updateEntry(entry)

    suspend fun deleteEntry(entry: FlowEntryEntity) = dao.deleteEntry(entry)

    /**
     * Genera las estadísticas por acceso de los turnos que todavía no las tienen
     * (turnos guardados antes de que existiera la tabla).
     * Para esos turnos los compradores por acceso son una ESTIMACIÓN proporcional;
     * los turnos que se cierren desde ahora guardan el valor exacto.
     */
    suspend fun backfillAccessStats() {
        db.withTransaction {
            val stats = dao.getShiftsWithoutStats().flatMap { shift ->
                AccessStatsCalculator.estimateFromSummary(shift).map { it.copy(shiftId = shift.id) }
            }
            if (stats.isNotEmpty()) dao.insertAccessStats(stats)
        }
    }

    /**
     * Guarda el turno, sus estadísticas por acceso y limpia los registros en vivo
     * en UNA transacción (o se hace todo o nada). Devuelve el id local del turno.
     */
    suspend fun closeShift(record: HistoryEntity, accessStats: List<ShiftAccessEntity>): Int =
        db.withTransaction {
            val shiftId = dao.insertRecord(record).toInt()
            dao.insertAccessStats(accessStats.map { it.copy(shiftId = shiftId) })
            dao.clearAllEntries()
            shiftId
        }

    // ---------- EDITAR UN TURNO CERRADO ----------

    suspend fun getShift(shiftId: Int): HistoryEntity? = dao.getHistoryById(shiftId)

    suspend fun getShiftStats(shiftId: Int): List<ShiftAccessEntity> = dao.getAccessStatsForShift(shiftId)

    /**
     * UPDATE del historial: guarda el turno editado y reemplaza sus estadísticas por acceso
     * en una transacción. Si el turno estaba en la nube, también se actualiza allá (PUT).
     * Devuelve el error de la nube, si lo hubo: el cambio local ya quedó guardado igual.
     */
    suspend fun updateShift(shift: HistoryEntity, stats: List<ShiftAccessEntity>): Result<Unit> {
        db.withTransaction {
            dao.updateRecord(shift)
            dao.deleteAccessStatsForShift(shift.id)
            dao.insertAccessStats(stats)
        }
        val remoteId = shift.remoteId ?: return Result.success(Unit)
        // PUT reemplaza todo el turno: se lee antes la observación para no borrarla
        val notes = remote.getById(remoteId).getOrElse { return Result.failure(it) }.notes
        return remote.update(remoteId, shift.toRequest(notes)).map { }
    }

    // ---------- NUBE (Retrofit) ----------

    /** POST: sube un turno y guarda en Room el id que asignó el servidor. */
    suspend fun uploadShift(shiftId: Int): Result<TurnoResponse> {
        val shift = dao.getHistoryById(shiftId)
            ?: return Result.failure(ApiException("El turno ya no existe en el teléfono"))
        return remote.create(shift.toRequest()).onSuccess { dao.setRemoteId(shift.id, it.id) }
    }

    /**
     * DELETE: borra la copia en la nube; el turno sigue en el teléfono.
     * Si el servidor ya no lo tenía (404) el resultado es el mismo, así que también se desvincula.
     */
    suspend fun deleteFromCloud(shift: HistoryEntity): Result<Unit> {
        val remoteId = shift.remoteId ?: return Result.success(Unit)
        val result = remote.delete(remoteId)
        val alreadyGone = (result.exceptionOrNull() as? ApiException)?.code == 404
        if (result.isSuccess || alreadyGone) {
            dao.setRemoteId(shift.id, null)
            return Result.success(Unit)
        }
        return result
    }

    /** Si al consultar la nube el turno ya no existe (lo borraron desde otro lado), se desvincula. */
    suspend fun unlinkFromCloud(shiftId: Int) = dao.setRemoteId(shiftId, null)
}
