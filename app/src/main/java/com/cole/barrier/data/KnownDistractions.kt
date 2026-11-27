package com.cole.barrier.data

/**
 * Well-known social / endless-feed apps, by package name (the app's unique ID,
 * visible in the app picker under each app's name). Installed ones are shown
 * first in the picker as "Common distractions" and get a small search boost.
 *
 * Order matters: it's the order they appear in the suggestions section.
 * Add more any time; unknown/uninstalled entries are simply ignored.
 */
object KnownDistractions {

    private val packages: List<String> = listOf(
        "com.instagram.android",        // Instagram
        "com.zhiliaoapp.musically",     // TikTok
        "com.ss.android.ugc.trill",     // TikTok (some regions)
        "com.twitter.android",          // X (Twitter)
        "com.reddit.frontpage",         // Reddit
        "com.google.android.youtube",   // YouTube
        "com.facebook.katana",          // Facebook
        "com.facebook.lite",            // Facebook Lite
        "com.instagram.barcelona",      // Threads
        "com.snapchat.android",         // Snapchat
        "com.pinterest",                // Pinterest
        "xyz.blueskyweb.app",           // Bluesky
        "org.joinmastodon.android",     // Mastodon
        "com.tumblr",                   // Tumblr
        "com.linkedin.android",         // LinkedIn
        "tv.twitch.android.app",        // Twitch
        "com.discord",                  // Discord
        "com.bereal.ft",                // BeReal
    )

    private val rankByPackage: Map<String, Int> = packages.withIndex().associate { (i, pkg) -> pkg to i }

    /** Position in the suggestions list, or null if it's not a known distraction. */
    fun rank(packageName: String): Int? = rankByPackage[packageName]
}
