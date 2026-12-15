package cn.prologuez.simpleaccounting.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cn.prologuez.simpleaccounting.data.repository.CategoryCatalog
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
 * 设置面板状态：主题三态持久化，CSV 内容从数据库现读现生成。
 */
class SettingsViewModel(
    private val themeModeStore: ThemeModeStore,
    private val entryRepository: EntryRepository,
    private val categoryCatalog: CategoryCatalog,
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
    suspend fun buildCsv(plans: List<cn.prologuez.simpleaccounting.domain.Plan> = emptyList()): String {
        val entries = entryRepository.getAll().toRecords()
        val categoryNames = categoryCatalog.namesIncludingArchived()
        return EntryCsv.build(entries = entries, categoryNames = categoryNames, plans = plans)
    }

    companion object {
        fun factory(
            themeModeStore: ThemeModeStore,
            entryRepository: EntryRepository,
            categoryCatalog: CategoryCatalog,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    themeModeStore = themeModeStore,
                    entryRepository = entryRepository,
                    categoryCatalog = categoryCatalog,
                )
            }
        }
    }
}
