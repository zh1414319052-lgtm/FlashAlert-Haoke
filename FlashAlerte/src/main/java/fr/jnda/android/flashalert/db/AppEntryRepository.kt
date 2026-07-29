package fr.jnda.android.flashalert.db

import fr.jnda.android.flashalert.poko.AppItem
import kotlinx.coroutines.*

class AppEntryRepository(
    private val mDao: AppSelectorDao,
    private val repositoryScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    suspend fun getAllApps(): List<AppItem>{
        return withContext(Dispatchers.IO) {
            mDao.getAppItem()
        }
    }

    suspend fun getItemByPackage(packageId: String): AppItem? {
        return withContext(Dispatchers.IO){
            mDao.getAppItemByPackageId(packageId)
        }
    }
    fun insertAppItem(appItem: AppItem): Job{
        return repositoryScope.launch {
            mDao.insertApp(appItem)
        }
    }

    fun deleteAppItem(appItem: AppItem): Job{
        return repositoryScope.launch {
            mDao.deleteApp(appItem)
        }
    }

    fun updateItemFromPackage(packageId: String,selected: Boolean): Job{
        return repositoryScope.launch {
            mDao.updateFromPackage(packageId, selected)
        }
    }

    fun updateProfileFromPackage(packageId: String, profileId: String?): Job {
        return repositoryScope.launch {
            mDao.updateProfileFromPackage(packageId, profileId)
        }
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            AppDatabase.INSTANCE?.clearAllTables()
            true
        }

    }
}



