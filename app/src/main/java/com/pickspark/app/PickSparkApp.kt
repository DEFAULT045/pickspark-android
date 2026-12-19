package com.pickspark.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

class PickSparkApp : Application(), ImageLoaderFactory {
    lateinit var state: AppState

    /** 连续启动崩溃后的安全模式：本次启动禁用液态玻璃并回退苹果风格 */
    var safeMode: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        safeMode = CrashLog.bumpBootCount(this) >= 2
        state = AppState(this)
    }

    /** 图片加载：内存缓存 18% 可用内存，磁盘 96MB，小图请求统一 180ms 淡入 */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.18).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("img_cache"))
                .maxSizeBytes(96L * 1024 * 1024)
                .build()
        }
        .crossfade(180)
        .respectCacheHeaders(false)
        .build()
}
