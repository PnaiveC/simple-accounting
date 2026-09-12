package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.repository.CategoryRepository
import cn.prologuez.simpleaccounting.data.repository.EntryRepository
import cn.prologuez.simpleaccounting.data.repository.ThemeModeStore
import cn.prologuez.simpleaccounting.data.toRecords
import cn.prologuez.simpleaccounting.domain.EntryCsv
import cn.prologuez.simpleaccounting.domain.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 设置面板状态（T7/T8）：主题三态持久化，CSV 内容从数据库现读现生成。
 */
class SettingsViewModel(
    private val themeModeStore: ThemeModeStore,
    private val entryRepository: EntryRepository,
    private val categoryRepository: CategoryRepository,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = themeModeStore.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ThemeMode.SYSTEM,
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themeModeStore.setThemeMode(mode) }
    }

    /** 导出全部账目；分类名含已归档分类，避免历史账目显示成「未分类」。 */
    suspend fun buildCsv(): String {
        categoryRepository.ensureSeeded()
        val entries = entryRepository.getAll().toRecords()
        val categoryNames = categoryRepository.getAll().associate { it.id to it.name }
        return EntryCsv.build(entries = entries, categoryNames = categoryNames)
    }

    companion object {
        fun factory(
            themeModeStore: ThemeModeStore,
            entryRepository: EntryRepository,
            categoryRepository: CategoryRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    themeModeStore = themeModeStore,
                    entryRepository = entryRepository,
                    categoryRepository = categoryRepository,
                )
            }
        }
    }
}
