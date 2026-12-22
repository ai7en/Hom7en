package com.ai7en.hom7en

import android.app.Application
import com.ai7en.hom7en.data.AppRepository

class Hom7enApp : Application() {
    /** Один репозиторий на процесс: подписка на установку и удаление приложений регистрируется один раз. */
    val apps: AppRepository by lazy { AppRepository(this) }
}
