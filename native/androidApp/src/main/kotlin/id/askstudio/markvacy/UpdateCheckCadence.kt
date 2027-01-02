package id.askstudio.markvacy

/** A foreground check is lightweight, but camera/picker/installer returns must not spam the CDN. */
internal class UpdateCheckCadence(private val minIntervalMs:Long=15*60_000L) {
    private var lastCheck:Long?=null
    fun claim(now:Long,manual:Boolean=false):Boolean {
        val last=lastCheck
        if(!manual&&last!=null&&now-last in 0L until minIntervalMs)return false
        lastCheck=now
        return true
    }
}
