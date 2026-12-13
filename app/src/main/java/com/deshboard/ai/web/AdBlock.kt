package com.deshboard.ai.web

/** A small list of well known ad and popup servers for the in-app browser. It does not stop every ad. */
object AdBlock {
    private val HOSTS = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "googletagservices.com", "adservice.google.com",
        "adservice.google.co.in", "amazon-adsystem.com", "adnxs.com", "taboola.com", "outbrain.com", "criteo.com",
        "criteo.net", "rubiconproject.com", "pubmatic.com", "openx.net", "adsrvr.org", "moatads.com", "popads.net",
        "popcash.net", "propellerads.com", "adsterra.com", "exoclick.com", "trafficjunky.net", "mgid.com", "revcontent.com",
        "inmobi.com", "applovin.com", "smartadserver.com", "media.net", "yieldmo.com", "adform.net", "zedo.com",
        "adcolony.com", "onclickads.net", "onclckds.com", "hilltopads.net", "juicyads.com", "serving-sys.com",
        "casalemedia.com", "sharethrough.com", "teads.tv", "33across.com", "bidswitch.net", "ads-twitter.com",
        "unityads.unity3d.com", "vungle.com", "adskeeper.com", "clickadu.com", "galaksion.com", "monetag.com"
    )

    fun isAd(host: String?): Boolean {
        var h = host?.lowercase() ?: return false
        while (h.contains('.')) {
            if (h in HOSTS) return true
            h = h.substringAfter('.')
        }
        return false
    }
}
