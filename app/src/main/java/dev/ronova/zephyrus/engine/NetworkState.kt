package dev.ronova.zephyrus.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Состояние сети для режима «Только по Wi-Fi». */
object NetworkState {
    /** true — активная сеть безлимитная (обычный Wi-Fi). Точка доступа и мобильный интернет считаются платными. */
    fun isUnmetered(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        } catch (e: Exception) {
            false
        }
    }
}
