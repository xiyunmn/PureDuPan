package com.xiyunmn.puredupan.hook.symbols.baidu.shared

import android.content.Context
import com.xiyunmn.puredupan.hook.core.XposedCompat
import java.lang.reflect.Method
import java.lang.reflect.Modifier

internal object BaiduVideoSoundEffectHookPoints {
    private const val VIEW_MODEL = "com.baidu.netdisk.video.logic.sound.SoundEffectViewModel"
    private const val EFFECT_TYPE = "com.baidu.netdisk.video.framework.player.model.source.VideoSoundEffectType"
    private const val SOURCE = "com.baidu.netdisk.video.logic.player.source.GetOnlineResolutionTypeKt"
    private const val EFFECT_CONFIG = "com.baidu.netdisk.video.logic.sound.SoundEffectConfigKt"
    private const val GET_SWITCH = "getSoundEffectSwitch"
    private const val GET_LAST_EFFECT = "getLastSoundEffectType"
    private const val TO_EFFECT_TYPE = "toVideoSoundEffectType"
    private const val SAVED_EFFECT = "key_sound_effect_save"
    private const val EFFECT_SOURCE = "com.baidu.netdisk.video.business.VideoSoundEffectSource"

    /** 国际版会重命名试听判断，按音效模型的字段和唯一实例方法确认。 */
    fun trialCheck(cl: ClassLoader): Method? {
        val model = XposedCompat.findClassOrNull(VIEW_MODEL, cl) ?: return null
        if (model.superclass?.name != "androidx.lifecycle.ViewModel") return null
        val fields = model.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }
        if (fields.none { it.type.name == EFFECT_TYPE } || fields.none { it.type.name == EFFECT_SOURCE }) return null
        val parameters = arrayOf(Context::class.java, Long::class.javaObjectType)
        return model.declaredMethods.singleOrNull { method ->
            !method.isSynthetic && Modifier.isPublic(method.modifiers) && !Modifier.isStatic(method.modifiers) &&
                method.returnType == Boolean::class.javaPrimitiveType && method.parameterTypes.contentEquals(parameters)
        }
    }

    class SavedEffect(
        val last: Method,
        private val enabled: Method,
        private val instance: Method,
        private val read: Method,
        private val convert: Method,
    ) {
        fun readCurrent(): Any? {
            if (enabled.invoke(null) != true) return null
            val saved = read.invoke(instance.invoke(null), SAVED_EFFECT, -1)
            return convert.invoke(null, saved)
        }
    }

    fun savedEffect(cl: ClassLoader): SavedEffect? {
        val source = XposedCompat.findClassOrNull(SOURCE, cl) ?: return null
        val last = XposedCompat.findMethodOrNull(source, GET_LAST_EFFECT) ?: return null
        val convert = XposedCompat.findMethodOrNull(source, TO_EFFECT_TYPE, Integer.TYPE) ?: return null
        val enabled = XposedCompat.findMethodOrNull(EFFECT_CONFIG, cl, GET_SWITCH) ?: return null
        val config = XposedCompat.findClassOrNull(BaiduDeviceFingerprintSymbols.PERSONAL_CONFIG, cl) ?: return null
        val instance = XposedCompat.findMethodOrNull(config, "getInstance") ?: return null
        val read = XposedCompat.findMethodOrNull(config, "getInt", String::class.java, Integer.TYPE) ?: return null
        if (last.returnType.name != EFFECT_TYPE || convert.returnType != last.returnType ||
            enabled.returnType != Boolean::class.javaPrimitiveType || instance.returnType != config ||
            read.returnType != Integer.TYPE || Modifier.isStatic(read.modifiers) ||
            listOf(last, convert, enabled, instance).any { !Modifier.isStatic(it.modifiers) }
        ) return null

        return SavedEffect(last, enabled, instance, read, convert)
    }
}
