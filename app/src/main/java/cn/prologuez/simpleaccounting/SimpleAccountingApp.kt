package cn.prologuez.simpleaccounting

import android.app.Application
import cn.prologuez.simpleaccounting.di.AppContainer

class SimpleAccountingApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }
}
