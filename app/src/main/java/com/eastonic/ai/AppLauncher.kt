package com.eastonic.ai
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.*

/** Uses only standard intents/APIs. Returns a reply string, or null if the text isn't a device command. */
class AppLauncher(private val ctx: Context) {
    private fun start(i: Intent): Boolean = try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(i); true } catch (e: Exception) { false }
    private fun openPkg(pkg: String, fallbackUrl: String? = null, name: String): String {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (i != null && start(i)) return "Opening $name"
        if (fallbackUrl != null && start(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))) return "$name isn't installed; opened in browser"
        return "$name is not installed"
    }
    fun battery(): String {
        val b = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return "Battery is ${b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%"
    }
    fun now(): String = SimpleDateFormat("EEEE, d MMMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
    fun dial(number: String) = start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))      // opens dialer only
    fun sms(number: String, body: String) = start(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).putExtra("sms_body", body))

    fun handle(raw: String): String? {
        val t = raw.lowercase()
        fun has(vararg k: String) = k.any { t.contains(it) }
        return when {
            has("youtube", "ইউটিউব") -> openPkg("com.google.android.youtube", "https://youtube.com", "YouTube")
            has("whatsapp", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ") -> openPkg("com.whatsapp", "https://web.whatsapp.com", "WhatsApp")
            has("instagram", "ইনস্টাগ্রাম") -> openPkg("com.instagram.android", "https://instagram.com", "Instagram")
            has("chrome", "ক্রোম") -> openPkg("com.android.chrome", "https://google.com", "Chrome")
            has("open camera", "ক্যামেরা") -> if (start(Intent(MediaStore.ACTION_IMAGE_CAPTURE))) "Opening camera" else "No camera app found"
            has("battery", "ব্যাটারি") -> battery()
            has("what time", "date", "সময়", "তারিখ") -> now()
            has("open settings", "সেটিংস খোল") -> if (start(Intent(android.provider.Settings.ACTION_SETTINGS))) "Opening system settings" else "Could not open settings"
            else -> null
        }
    }
}
