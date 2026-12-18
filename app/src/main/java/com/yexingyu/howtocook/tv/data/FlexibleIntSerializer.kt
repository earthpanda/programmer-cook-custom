package com.yexingyu.howtocook.tv.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer

/**
 * 容错 Int 反序列化：接受「数字被写成字符串」的写法，例如 `"3"` / `" 12 "` → `3` / `12`。
 *
 * 背景（0.2.5 主盒验证）：工具链产出的 `menu-pack.json` / `pack-manifest.json` 里 `packVersion`
 * 可能被写成字符串（如 `"0.0.0-test+1"` 或 `"3"`）。这里把「纯十进制整数文本」宽容成 Int；
 * 非整数写法（`"3.5"` / `"abc"` / `true` / 对象 / 数组）一律抛 [SerializationException]，不合法仍拒绝。
 * 输出仍为 JSON 数字。
 */
object FlexibleIntSerializer : JsonTransformingSerializer<Int>(Int.serializer()) {

    override fun transformDeserialize(element: JsonElement): JsonElement {
        if (element !is JsonPrimitive) {
            throw SerializationException("期望整数（或数字字符串），实际为 $element")
        }
        val text = element.content.trim()
        if (element.isString) {
            val value = text.toIntOrNull()
                ?: throw SerializationException("期望整数（或数字字符串），实际为 \"${element.content}\"")
            return JsonPrimitive(value)
        }
        // JSON 数字：仅接受整数写法（true / false / null / 3.5 / 科学计数法等一律拒绝）
        val value = text.toIntOrNull()
            ?: throw SerializationException("期望整数，实际为 $text")
        return JsonPrimitive(value)
    }
}
