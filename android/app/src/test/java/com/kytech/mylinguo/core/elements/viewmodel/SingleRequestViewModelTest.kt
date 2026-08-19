/**
 * 验证行为边界 B1.1、B1.2、B1.5-B1.7 与 B2.1：单次请求 ViewModel 的请求生命周期。
 *
 * 核心约束（docs/memory/android-wordbook.md）：首次创建只发一次请求，只有「重试」才再发；
 * 请求在途时重复重试被忽略；CancellationException 不得落为 Error 态。
 * B1.3（View 重建）、B1.4（旋转）、B1.8（进程死亡）需真机，属批 2。
 */
package com.kytech.mylinguo.core.elements.viewmodel

import com.kytech.mylinguo.wordbook.ui.elements.state.RequestState
import com.kytech.mylinguo.wordbook.ui.elements.viewmodel.SingleRequestViewModel
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SingleRequestViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class TestViewModel(
        request: suspend () -> List<String>,
        isEmpty: (List<String>) -> Boolean = { it.isEmpty() },
        emptyMessage: String = "还没有可用的单词书",
    ) : SingleRequestViewModel<List<String>>(request, isEmpty, emptyMessage)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `B1_1 首次创建恰好发起一次请求`() = runTest(dispatcher) {
        val calls = AtomicInteger(0)
        val viewModel = TestViewModel({ calls.incrementAndGet(); listOf("a") })

        advanceUntilIdle()

        assertEquals(1, calls.get())
        assertEquals(RequestState.Content(listOf("a")), viewModel.state.value)
    }

    @Test
    fun `B1_1 创建后立即处于 Loading 态`() = runTest(dispatcher) {
        val viewModel = TestViewModel({ listOf("a") })

        assertEquals(RequestState.Loading, viewModel.state.value)
    }

    @Test
    fun `B1_2 反复读取状态不触发新请求`() = runTest(dispatcher) {
        val calls = AtomicInteger(0)
        val viewModel = TestViewModel({ calls.incrementAndGet(); listOf("a") })
        advanceUntilIdle()

        repeat(5) { viewModel.state.value }
        advanceUntilIdle()

        assertEquals(1, calls.get())
    }

    @Test
    fun `B1_5 重试后再发起一次请求`() = runTest(dispatcher) {
        val calls = AtomicInteger(0)
        val viewModel = TestViewModel({ calls.incrementAndGet(); listOf("a") })
        advanceUntilIdle()

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(2, calls.get())
    }

    @Test
    fun `B1_5 重试会先回到 Loading 态`() = runTest(dispatcher) {
        val viewModel = TestViewModel({ listOf("a") })
        advanceUntilIdle()

        viewModel.retry()

        assertEquals(RequestState.Loading, viewModel.state.value)
    }

    @Test
    fun `B1_6 请求在途时重复重试被忽略`() = runTest(dispatcher) {
        val calls = AtomicInteger(0)
        val viewModel = TestViewModel({ calls.incrementAndGet(); listOf("a") })

        // 尚未 advance，init 发起的请求仍在途
        repeat(3) { viewModel.retry() }
        advanceUntilIdle()

        assertEquals(1, calls.get())
    }

    @Test
    fun `B1_7 CancellationException 不落为 Error 态`() = runTest(dispatcher) {
        val viewModel = TestViewModel({ throw CancellationException("cancelled") })

        advanceUntilIdle()

        assertEquals(RequestState.Loading, viewModel.state.value)
        assertTrue(viewModel.state.value !is RequestState.Error)
    }

    @Test
    fun `B1_7 普通异常落为 Error 态`() = runTest(dispatcher) {
        val viewModel = TestViewModel({ throw IllegalStateException("boom") })

        advanceUntilIdle()

        assertEquals(RequestState.Error("加载失败，请稍后重试"), viewModel.state.value)
    }

    @Test
    fun `B2_1 空结果落为 Empty 态并带指定文案`() = runTest(dispatcher) {
        val viewModel = TestViewModel({ emptyList() })

        advanceUntilIdle()

        assertEquals(RequestState.Empty("还没有可用的单词书"), viewModel.state.value)
    }

    @Test
    fun `B2_1 isEmpty 恒假时空结果仍落为 Content`() = runTest(dispatcher) {
        val viewModel = TestViewModel({ emptyList() }, isEmpty = { false })

        advanceUntilIdle()

        assertEquals(RequestState.Content(emptyList<String>()), viewModel.state.value)
    }

    @Test
    fun `B1_5 失败后重试成功可切换到 Content`() = runTest(dispatcher) {
        val calls = AtomicInteger(0)
        val viewModel = TestViewModel({
            if (calls.incrementAndGet() == 1) throw IllegalStateException("boom") else listOf("a")
        })
        advanceUntilIdle()
        assertTrue(viewModel.state.value is RequestState.Error)

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(RequestState.Content(listOf("a")), viewModel.state.value)
    }
}
