package fr.jnda.android.flashalert.db

import androidx.room.*
import fr.jnda.android.flashalert.poko.AppItem

@Dao
interface AppSelectorDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertApp(item: AppItem)

    @Update
    fun updateApp(item: AppItem)

    @Delete
    fun deleteApp(item: AppItem)

    @Query("SELECT * FROM AppItem")
    fun getAppItem(): List<AppItem>
}