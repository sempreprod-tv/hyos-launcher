package dev.hy320.launcher

import android.content.Context
import android.os.RemoteException
import android.util.Log
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.InvocationTargetException

/**
 * Ajustes de imagem do projetor (brilho, contraste, cor, modo), pelo serviço de
 * vídeo do fabricante (ITvServer). A interface vem do próprio aparelho, de um
 * arquivo do sistema; sem ele (outro modelo ou firmware), o recurso some do dock.
 *
 * A lâmpada (tipo 6) aceita o número mas não muda a luz no HY320: por isso o
 * "brilho" aqui é o da imagem (tipo 1), aplicado no chip de vídeo.
 *
 * As chamadas falam com outro processo: usar fora da thread de tela.
 */
object Picture {

    const val BRIGHTNESS = 1
    const val CONTRAST = 2
    const val SATURATION = 3
    const val SHARPNESS = 5

    /** Ajustes que o launcher guarda e reaplica ao ligar. */
    val SAVED_TYPES = intArrayOf(BRIGHTNESS, CONTRAST, SATURATION, SHARPNESS)

    private const val TAG = "HY320Imagem"
    private const val JAR = "/system/framework/softwinner.audio.jar"
    private const val INTERFACE = "vendor.aw.homlet.tvsystem.tvserver.V1_0.ITvServer"

    val available get() = File(JAR).exists()

    private var server: Any? = null
    /** O aparelho não tem este serviço (diferente de "ainda não ligou"). */
    private var missing = false

    @Synchronized
    private fun server(): Any? {
        if (server != null || missing) return server
        try {
            val loader = PathClassLoader(JAR, ClassLoader.getSystemClassLoader())
            val type = loader.loadClass(INTERFACE)
            server = type.getMethod("getService", Boolean::class.javaPrimitiveType).invoke(null, false)
        } catch (e: InvocationTargetException) {
            // Ao ligar, o serviço pode demorar: a próxima chamada tenta de novo
            Log.w(TAG, "Serviço de imagem ainda não respondeu", e.cause)
        } catch (e: Throwable) {
            missing = true
            Log.w(TAG, "Serviço de imagem indisponível", e)
        }
        return server
    }

    /** Se o serviço reiniciar, a conexão antiga não serve mais. */
    @Synchronized
    private fun forget() {
        server = null
    }

    private fun call(name: String, types: Array<Class<*>>, vararg args: Any): Any? {
        val s = server() ?: return null
        return try {
            Class.forName(INTERFACE, false, s.javaClass.classLoader).getMethod(name, *types).invoke(s, *args)
        } catch (e: Throwable) {
            Log.w(TAG, "Falha em $name", e)
            if ((e as? InvocationTargetException)?.cause is RemoteException) forget()
            null
        }
    }

    private val INT = arrayOf<Class<*>>(Int::class.javaPrimitiveType!!)
    private val INT_INT = arrayOf<Class<*>>(Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!)

    /** Valor atual (0..100), ou null se o serviço não respondeu. */
    fun get(type: Int): Int? = call("getPQValue", INT, type) as? Int

    fun set(type: Int, value: Int) {
        call("setPQValue", INT_INT, type, value.coerceIn(0, 100))
    }

    fun modes(): List<String> = (call("getPictureModeList", emptyArray()) as? List<*>)?.map { it.toString() }.orEmpty()

    fun mode(): String? = call("getPictureModeName", emptyArray()) as? String

    fun setMode(name: String) {
        call("setPictureModeByName", arrayOf<Class<*>>(String::class.java), name)
    }

    /** Ao ligar: reaplica o que o usuário escolheu no menu Imagem (se escolheu algo). */
    fun restore(context: Context) {
        if (!available) return
        val prefs = Prefs(context)
        val saved = SAVED_TYPES.toList().mapNotNull { type -> prefs.picture(type)?.let { type to it } }
        val mode = prefs.pictureMode
        if (saved.isEmpty() && mode == null) return
        Thread {
            // O launcher abre antes de o serviço de vídeo estar pronto: espera até 1 min
            var tries = 0
            while (server() == null && !missing && tries++ < 20) Thread.sleep(3000)
            if (server() == null) return@Thread
            // O modo vem antes: trocar de modo carrega os valores próprios dele
            mode?.let { if (it != mode()) setMode(it) }
            for ((type, value) in saved) if (get(type) != value) set(type, value)
            Log.i(TAG, "Ajustes de imagem reaplicados: modo=$mode $saved")
        }.start()
    }
}
