package com.yexingyu.howtocook.tv.data

/**
 * 多源预留：数据来源标识与全局键规则。
 * 现有 HowToCook 数据默认 `howtocook`；将来接入其他来源时用不同 sourceId，互不覆盖。
 */
object SourceIds {
    const val DEFAULT = "howtocook"

    const val DEFAULT_NAME = "HowToCook"
    const val DEFAULT_URL = "https://github.com/Anduin2017/HowToCook"
    const val DEFAULT_AUTHOR = "Anduin2017/HowToCook contributors"
    const val DEFAULT_LICENSE = "Unlicense"
    const val DEFAULT_LICENSE_NAME = "The Unlicense"
    const val DEFAULT_LICENSE_URL = "https://github.com/Anduin2017/HowToCook/blob/master/LICENSE"

    /** 多源全局键：`sourceId + ':' + id`；sourceId 为空时回退 `howtocook`。 */
    fun uidOf(sourceId: String?, id: String): String =
        "${sourceId?.takeIf { it.isNotBlank() } ?: DEFAULT}:$id"

    /** uid → (sourceId, id)；不含冒号时视作默认源的 id。 */
    fun parseUid(uid: String): Pair<String, String> {
        val index = uid.indexOf(':')
        if (index <= 0) return DEFAULT to uid
        return uid.substring(0, index) to uid.substring(index + 1)
    }

    fun sourceIdOf(uid: String): String = parseUid(uid).first
}
