package cn.prologuez.simpleaccounting.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * 给 JVM 单测装上 Main dispatcher。
 *
 * `viewModelScope` 用的是 `Dispatchers.Main.immediate`，在 JVM 上直接抛
 * 「Module with the Main dispatcher had failed to initialize」。这里用 [Dispatchers.Unconfined]
 * 顶上：ViewModel 里的协程立即在调用线程跑完，测试里的 `delay` 仍是真实时间（沿用轮询等待）。
 */
class MainDispatcherRule : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
