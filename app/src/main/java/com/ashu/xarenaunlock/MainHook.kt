package com.ashu.xarenaunlock

import android.app.Application
import android.content.Context
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "XArenaUnlock"
        private const val TARGET_PKG = "com.transsion.gamespace.app"
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG) return

        XposedBridge.log("$TAG: Loaded in pkg=${lpparam.packageName}, process=${lpparam.processName}")

        // Pasang hook segera pada classloader awal
        applyHooks(lpparam.classLoader)

        // Pasang ulang setelah Application.attach untuk menangkap class dari secondary dex
        safeHook("Application.attach") {
            XposedHelpers.findAndHookMethod(
                Application::class.java,
                "attach",
                Context::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val ctx = param.args[0] as? Context ?: return
                        applyHooks(ctx.classLoader)
                    }
                }
            )
        }
    }

    private fun applyHooks(cl: ClassLoader) {
        // 1. Paksa ShoulderKeyHelper.h(Context) -> true
        safeHook("ShoulderKeyHelper.h") {
            val clazz = XposedHelpers.findClassIfExists(
                "com.transsion.gamespace.manager.ShoulderKeyHelper",
                cl
            ) ?: return@safeHook

            XposedHelpers.findAndHookMethod(
                clazz,
                "h",
                Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )
            XposedBridge.log("$TAG: [OK] ShoulderKeyHelper.h(Context) -> true")
        }

        // 2. Buka dukungan fitur pada GameSpaceViewModel
        safeHook("GameSpaceViewModel.w") {
            val vmClass = XposedHelpers.findClassIfExists(
                "com.transsion.gamespace.viewmodel.GameSpaceViewModel",
                cl
            ) ?: return@safeHook

            XposedHelpers.findAndHookMethod(
                vmClass,
                "w",
                Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )
            XposedBridge.log("$TAG: [OK] GameSpaceViewModel.w(Context) -> true")
        }

        safeHook("GameSpaceViewModel.g0") {
            val vmClass = XposedHelpers.findClassIfExists(
                "com.transsion.gamespace.viewmodel.GameSpaceViewModel",
                cl
            ) ?: return@safeHook

            XposedHelpers.findAndHookMethod(
                vmClass,
                "g0",
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = true
                    }
                }
            )
            XposedBridge.log("$TAG: [OK] GameSpaceViewModel.g0(boolean, boolean) -> arg0=true")
        }

        // 3. Kosongkan daftar hitam aplikasi pada MagicVoiceRepository (gunakan ArrayList mutable)
        safeHook("MagicVoiceRepository.A") {
            val repoClass = XposedHelpers.findClassIfExists(
                "com.transsion.magicvoice.data.MagicVoiceRepository",
                cl
            ) ?: return@safeHook

            XposedHelpers.findAndHookMethod(
                repoClass,
                "A",
                java.util.List::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = java.util.ArrayList<Any>()
                    }
                }
            )
            XposedBridge.log("$TAG: [OK] MagicVoiceRepository.A(List) -> mutable empty ArrayList")
        }
    }

    private inline fun safeHook(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            XposedBridge.log("$TAG: [ERR] $name -> ${t.javaClass.simpleName}: ${t.message}")
        }
    }
}
