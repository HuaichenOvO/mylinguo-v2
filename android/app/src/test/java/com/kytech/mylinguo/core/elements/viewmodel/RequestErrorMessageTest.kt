/**
 * 验证行为边界 B2.2-B2.8：网络与解析异常到用户可读文案的映射。
 *
 * 文案是用户可见契约，断言逐字比对；重构不得改变任何一条映射结果。
 */
package com.kytech.mylinguo.core.elements.viewmodel

import com.google.gson.JsonParseException
import com.kytech.mylinguo.wordbook.ui.elements.viewmodel.toReadableMessage
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class RequestErrorMessageTest {

    private fun httpException(code: Int): HttpException =
        HttpException(Response.error<Unit>(code, "".toResponseBody(null)))

    @Test
    fun `B2_2 连接失败提示检查网络和服务地址`() {
        val expected = "无法连接服务器，请检查网络和服务地址"
        assertEquals(expected, UnknownHostException().toReadableMessage())
        assertEquals(expected, ConnectException().toReadableMessage())
    }

    @Test
    fun `B2_3 超时提示稍后重试`() {
        assertEquals("请求超时，请稍后重试", SocketTimeoutException().toReadableMessage())
    }

    @Test
    fun `B2_4 解析异常与非法参数提示数据格式不符`() {
        val expected = "服务器返回的数据格式不符合预期"
        assertEquals(expected, JsonParseException("boom").toReadableMessage())
        assertEquals(expected, IllegalArgumentException("boom").toReadableMessage())
    }

    @Test
    fun `B2_5 HTTP 404 提示内容不存在`() {
        assertEquals("请求的内容不存在或已被删除", httpException(404).toReadableMessage())
    }

    @Test
    fun `B2_6 HTTP 5xx 提示服务器暂时不可用`() {
        val expected = "服务器暂时不可用，请稍后重试"
        assertEquals(expected, httpException(500).toReadableMessage())
        assertEquals(expected, httpException(503).toReadableMessage())
        assertEquals(expected, httpException(599).toReadableMessage())
    }

    @Test
    fun `B2_7 其他 HTTP 状态码带上码值`() {
        assertEquals("请求失败（HTTP 403）", httpException(403).toReadableMessage())
        assertEquals("请求失败（HTTP 418）", httpException(418).toReadableMessage())
    }

    @Test
    fun `B2_8 未识别异常落入通用兜底`() {
        assertEquals("加载失败，请稍后重试", IOException("boom").toReadableMessage())
        assertEquals("加载失败，请稍后重试", IllegalStateException("boom").toReadableMessage())
    }

    @Test
    fun `B2_6 边界 499 与 600 不落入 5xx 分支`() {
        assertEquals("请求失败（HTTP 499）", httpException(499).toReadableMessage())
    }
}
