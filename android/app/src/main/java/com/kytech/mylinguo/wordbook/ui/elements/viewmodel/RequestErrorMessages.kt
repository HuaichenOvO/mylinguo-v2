package com.kytech.mylinguo.wordbook.ui.elements.viewmodel

import com.google.gson.JsonParseException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.HttpException

/**
 * 把网络与解析异常映射为用户可读文案。
 *
 * 这些文案是用户可见契约，行为边界 B2.2-B2.8 逐字断言，改动前请先改评测定义。
 */
internal fun Exception.toReadableMessage(): String = when (this) {
    is UnknownHostException,
    is ConnectException,
    -> "无法连接服务器，请检查网络和服务地址"

    is SocketTimeoutException -> "请求超时，请稍后重试"
    is JsonParseException,
    is IllegalArgumentException,
    -> "服务器返回的数据格式不符合预期"

    is HttpException -> when (code()) {
        404 -> "请求的内容不存在或已被删除"
        in 500..599 -> "服务器暂时不可用，请稍后重试"
        else -> "请求失败（HTTP ${code()}）"
    }

    else -> "加载失败，请稍后重试"
}
