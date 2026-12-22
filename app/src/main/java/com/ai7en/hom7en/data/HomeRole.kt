package com.ai7en.hom7en.data

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build

/** Является ли Hom7en сейчас рабочим столом по умолчанию. */
fun Context.isDefaultHome(): Boolean = if (Build.VERSION.SDK_INT >= 29) {
    getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
} else {
    packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
        ?.activityInfo?.packageName == packageName
}
