package fr.pathfinder.companion.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "characters")
data class CharacterEntity(@PrimaryKey val id: String, val name: String, val payloadJson: String, val updatedAt: Long)

@Entity(tableName = "rules", indices = [Index("packKey"), Index("category"), Index("name")])
data class RuleEntity(@PrimaryKey val storageId: String, val ruleId: String, val packKey: String, val packId: String, val packVersion: Int, val packSha256: String, val category: String, val name: String, val description: String, val payloadJson: String, val sourceUrl: String)

@Entity(tableName = "settings")
data class SettingEntity(@PrimaryKey val key: String, val value: String)

@Dao
interface CharacterDao {
    @Query("SELECT * FROM characters ORDER BY updatedAt DESC") fun observeAll(): Flow<List<CharacterEntity>>
    @Query("SELECT * FROM characters WHERE id = :id") suspend fun get(id: String): CharacterEntity?
    @Query("SELECT * FROM characters") suspend fun getAllOnce(): List<CharacterEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: CharacterEntity)
    @Delete suspend fun delete(entity: CharacterEntity)
    @Query("DELETE FROM characters") suspend fun clear()
}

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules WHERE packKey = :packKey ORDER BY category, name") fun observePack(packKey: String): Flow<List<RuleEntity>>
    @Query("SELECT * FROM rules WHERE packKey = :packKey ORDER BY category, name") suspend fun getPackOnce(packKey: String): List<RuleEntity>
    @Query("SELECT COUNT(*) FROM rules WHERE packKey = :packKey") suspend fun count(packKey: String): Int
    @Query("SELECT DISTINCT packKey FROM rules") suspend fun getPackKeys(): List<String>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(entities: List<RuleEntity>)
    @Query("DELETE FROM rules WHERE packKey = :packKey") suspend fun clearPack(packKey: String)
}

@Dao
interface SettingDao {
    @Query("SELECT value FROM settings WHERE `key` = :key") fun observeValue(key: String): Flow<String?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(entity: SettingEntity)
    @Query("DELETE FROM settings WHERE `key` = :key") suspend fun delete(key: String)
}

@Database(entities = [CharacterEntity::class, RuleEntity::class, SettingEntity::class], version = 1, exportSchema = true)
abstract class PathfinderDatabase : RoomDatabase() {
    abstract fun characterDao(): CharacterDao
    abstract fun ruleDao(): RuleDao
    abstract fun settingDao(): SettingDao
}
