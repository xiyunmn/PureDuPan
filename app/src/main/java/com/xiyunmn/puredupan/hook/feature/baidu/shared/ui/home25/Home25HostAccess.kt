package com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.home25

import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeHostViewAccess
import com.xiyunmn.puredupan.hook.feature.baidu.shared.ui.HomeSaveCardBindingResolver
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier

internal fun isSaveCardStateRenderMethod(method: Method): Boolean {
    return method.returnType == Void.TYPE &&
        method.parameterTypes.size == 1 &&
        HomeSaveCardBindingResolver.isUiState(method.parameterTypes[0])
}

internal fun readSaveCardStateListOrNull(state: Any, itemClassSuffix: String): List<*>? {
    val fields = state.javaClass.declaredFields.filter { field ->
        !Modifier.isStatic(field.modifiers) &&
            List::class.java.isAssignableFrom(field.type)
    }
    val field = fields.firstOrNull { it.genericType.toString().contains(itemClassSuffix) }
        ?: fields.firstOrNull { candidate ->
            candidate.isAccessible = true
            val values = candidate.get(state) as? List<*>
            values?.firstOrNull()?.javaClass?.name?.endsWith(itemClassSuffix) == true
        }
        ?: return null
    field.isAccessible = true
    return field.get(state) as? List<*> ?: emptyList<Any>()
}

internal fun readSaveCardStateList(state: Any, itemClassSuffix: String): List<*> =
    readSaveCardStateListOrNull(state, itemClassSuffix) ?: emptyList<Any>()

internal fun readSaveCardHasMore(state: Any): Boolean? {
    runCatching { HomeHostViewAccess.invokeNoArg(state, "getHasMore") as? Boolean }.getOrNull()?.let { return it }
    val boolFields = state.javaClass.declaredFields.filter {
        !Modifier.isStatic(it.modifiers) && it.type == Boolean::class.javaPrimitiveType
    }
    val field: Field = boolFields.firstOrNull { it.name.contains("hasMore", ignoreCase = true) }
        ?: boolFields.singleOrNull()
        ?: return null
    field.isAccessible = true
    return runCatching { field.getBoolean(state) }.getOrNull()
}
