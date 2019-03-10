package fr.jnda.android.flashalert.db

import android.net.MacAddress
import fr.jnda.android.flashalert.poko.AppItem
import kotlinx.coroutines.*

class AppEntryRepository(private val mDao: AppSelectorDao) {


    suspend fun getAllApps(): List<AppItem>{
        return withContext(Dispatchers.Default) {
            mDao.getAppItem()
        }
    }

    fun inserAppItem(appItem: AppItem): Job{
        return GlobalScope.launch {
            mDao.insertApp(appItem)
        }
    }

    fun deleteAppItem(appItem: AppItem): Job{
        return GlobalScope.launch {
            mDao.deleteApp(appItem)
        }
    }

    fun updateItemFromName(name:String, selected: Boolean): Job{
        return GlobalScope.launch {
            mDao.updateFromName(name,selected)
        }
    }

    fun updateItemFromPackage(packageId: String,selected: Boolean): Job{
        return GlobalScope.launch {
            mDao.updateFromPackage(packageId, selected)
        }
    }

    fun updateAppItem(appItem: AppItem): Job{
        return GlobalScope.launch {
            mDao.updateApp(appItem)
        }
    }

    suspend fun clearAll() {
        GlobalScope.async {
            AppDatabase.INSTANCE?.clearAllTables()
            true
        }.await()

    }
}



