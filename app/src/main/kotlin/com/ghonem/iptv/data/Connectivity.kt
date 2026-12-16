package com.ghonem.iptv.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** What the phone itself reports about being online, used to word failures and the profile. */
object Connectivity {

    /**
     * Set only by tests, to stand in for an airplane-mode phone. Null means read the real
     * state of the device.
     */
    internal var override: Boolean? = null

    /** True when there is a network with internet capability. Unknown counts as online. */
    fun hasNetwork(context: Context): Boolean {
        override?.let { return it }
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** واي فاي / بيانات / VPN / مفيش نت, for the profile screen only. */
    fun type(context: Context): String {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "مش معروف"
        val network = manager.activeNetwork ?: return "مفيش نت"
        val capabilities = manager.getNetworkCapabilities(network) ?: return "مفيش نت"
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return "VPN"
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "واي فاي"
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "بيانات"
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "شبكة سلكية"
        return "مش معروف"
    }
}
