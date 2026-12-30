package dev.hy320.launcher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.widget.Toast

/**
 * Timer de desligar. No fim do prazo abre a tela de desligamento do próprio
 * firmware (contagem de 15 s, Voltar cancela), que é quem tem permissão para
 * desligar o projetor de verdade. Usa alarmes do sistema: funciona com outro
 * app na frente e mesmo que o processo do launcher seja encerrado.
 */
object SleepTimer {

    val OPTIONS = listOf(30, 60, 90, 120)

    private const val TAG = "SleepTimer"
    private const val PREFS = "launcher"
    private const val KEY_AT = "timer_at"
    private const val KEY_BOOT = "timer_boot"
    private const val WARN_BEFORE_MS = 60_000L
    const val ACTION_WARN = "dev.hy320.launcher.TIMER_WARN"
    const val ACTION_FIRE = "dev.hy320.launcher.TIMER_FIRE"

    private const val SHUTDOWN_PKG = "com.htc.closedialog"
    private fun shutdownIntent() = Intent(Intent.ACTION_MAIN)
        .setComponent(ComponentName(SHUTDOWN_PKG, "$SHUTDOWN_PKG.MainActivity"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Só existe timer onde existe a tela de desligamento do fabricante. */
    fun available(context: Context): Boolean =
        context.packageManager.resolveActivity(shutdownIntent(), 0)?.activityInfo?.exported == true

    /** Sem esta permissão, o Android pode impedir o desligamento com outro app na frente, sem avisar. */
    fun canShutdown(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Tempo que falta, ou null sem timer ligado. */
    fun remainingMs(context: Context): Long? {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val at = sp.getLong(KEY_AT, 0L)
        if (at == 0L) return null
        val left = at - SystemClock.elapsedRealtime()
        // Prazo de outra sessão (o aparelho foi desligado antes) ou já vencido
        if (sp.getInt(KEY_BOOT, -1) != bootCount(context) || left <= 0) {
            sp.edit().remove(KEY_AT).remove(KEY_BOOT).apply()
            return null
        }
        return left
    }

    fun set(context: Context, minutes: Int) {
        val app = context.applicationContext
        val at = SystemClock.elapsedRealtime() + minutes * 60_000L
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_AT, at).putInt(KEY_BOOT, bootCount(app)).apply()
        val alarms = app.getSystemService(AlarmManager::class.java)
        alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at - WARN_BEFORE_MS, pending(app, ACTION_WARN))
        alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pending(app, ACTION_FIRE))
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_AT).remove(KEY_BOOT).apply()
        val alarms = app.getSystemService(AlarmManager::class.java)
        alarms.cancel(pending(app, ACTION_WARN))
        alarms.cancel(pending(app, ACTION_FIRE))
    }

    /** Chamado pelo alarme (cancelar remove o alarme, então aqui o timer está valendo). */
    fun fire(context: Context) {
        cancel(context)
        try {
            context.startActivity(shutdownIntent())
        } catch (e: Exception) {
            Log.w(TAG, "Não foi possível abrir a tela de desligamento", e)
        }
    }

    private fun bootCount(context: Context) =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    private fun pending(context: Context, action: String) = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, SleepTimerReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

class SleepTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SleepTimer.ACTION_WARN ->
                if (SleepTimer.remainingMs(context) != null) {
                    Toast.makeText(context, R.string.timer_warning, Toast.LENGTH_LONG).show()
                }
            SleepTimer.ACTION_FIRE -> SleepTimer.fire(context)
        }
    }
}
