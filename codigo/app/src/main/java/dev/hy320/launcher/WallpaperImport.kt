package dev.hy320.launcher

import android.content.ContentUris
import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.util.Log
import dev.hy320.launcher.glass.Wallpapers
import java.io.File

/**
 * Copia imagens de pendrives para Pictures/Wallpapers, para continuarem
 * disponíveis depois que o pendrive for removido. Só olha a pasta "Wallpapers"
 * na raiz do pendrive (qualquer caixa: "wallpapers" também vale), para não
 * varrer fotos pessoais, e nunca sobrescreve arquivos. Pula imagens enormes e
 * para antes de encher o armazenamento do projetor.
 *
 * Usa o índice de mídia do Android: no Android 11, listar a pasta do pendrive
 * pelo caminho volta vazio para apps, mesmo com permissão de leitura.
 */
object WallpaperImport {

    private const val TAG = "HY320Imagens"
    private const val MAX_FILE = 30L * 1024 * 1024
    private const val KEEP_FREE = 300L * 1024 * 1024

    /** Cria a pasta interna (se ainda não existe) e copia as imagens novas. Rodar fora da thread de tela. */
    fun run(context: Context): Int {
        val target = Wallpapers.publicFolder()
        if (!target.isDirectory && !target.mkdirs()) {
            // No boot, o armazenamento ainda pode estar montando; tenta de novo quando montar
            Log.w(TAG, "Pasta ${target.path} indisponível")
            return 0
        }
        // Cópia interrompida (projetor desligado no meio): apaga e copia de novo
        target.listFiles()?.filter { it.name.startsWith(Wallpapers.PARTIAL) }?.forEach { it.delete() }
        val volumes = context.getSystemService(StorageManager::class.java).storageVolumes
            .filter { it.isRemovable && it.state == Environment.MEDIA_MOUNTED }
            .mapNotNull { it.mediaStoreVolumeName }
        var copied = 0
        for (volume in volumes) {
            try {
                copied += copyFrom(context, volume, target)
            } catch (e: Exception) {
                // Pendrive tirado, ou ainda não lido pelo Android: fica para a próxima
                Log.w(TAG, "Pendrive $volume indisponível", e)
            }
        }
        if (copied > 0) Log.i(TAG, "$copied imagem(ns) copiada(s) do pendrive")
        return copied
    }

    private fun copyFrom(context: Context, volume: String, target: File): Int {
        var copied = 0
        val images = MediaStore.Images.Media.getContentUri(volume)
        val columns = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.SIZE)
        // LIKE ignora maiúsculas/minúsculas; só a pasta da raiz, sem subpastas
        val query = context.contentResolver.query(
            images, columns, "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?",
            arrayOf("${Wallpapers.FOLDER}/"), null,
        ) ?: return 0
        query.use { cursor ->
            Log.i(TAG, "Pendrive $volume: ${cursor.count} imagem(ns) na pasta ${Wallpapers.FOLDER}")
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                val dest = File(target, name)
                if (dest.exists()) continue
                val size = cursor.getLong(2)
                if (size > MAX_FILE) continue
                if (target.usableSpace - size < KEEP_FREE) {
                    Log.w(TAG, "Pouco espaço no projetor: parei de copiar")
                    return copied
                }
                // Só ganha o nome final depois de copiada inteira
                val partial = File(target, Wallpapers.PARTIAL + name)
                try {
                    context.contentResolver.openInputStream(ContentUris.withAppendedId(images, cursor.getLong(0)))!!.use { input ->
                        partial.outputStream().use { input.copyTo(it) }
                    }
                    if (partial.renameTo(dest)) copied++ else partial.delete()
                } catch (e: Exception) {
                    // IOException, SecurityException ou pendrive removido no meio da cópia
                    Log.w(TAG, "Falha ao copiar $name", e)
                    partial.delete()
                }
            }
        }
        return copied
    }
}
