package io.github.emilshain.ettle

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SpliitApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    /** Outlives every screen: the one-time preparation runs here, not in a composition. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        scope.launch {
            container.prepare()
            // The once-a-day look at GitHub, after the local stores are ready and on this
            // background scope so it never holds up the first screen.
            container.autoCheckForUpdates()
        }
    }

    /**
     * The image loader every receipt goes through.
     *
     * Coil's own caches are sized for a gallery of wallpapers, not for photographs that are
     * evidence on a shared expense. Both are bounded here: a photo a person scrolled past two
     * minutes ago need not stay decoded in memory all evening, and an expense can hold a
     * hundred of them. The disk budget is what keeps the app's cache from growing to the size
     * of every receipt ever opened; past it, the oldest photo is dropped and fetched again.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.12)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("receipts").apply { mkdirs() })
                .maxSizeBytes(32L * 1024 * 1024)
                .build()
        }
        .build()
}
