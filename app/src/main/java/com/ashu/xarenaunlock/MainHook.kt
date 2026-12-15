package com.ashu.xarenaunlock

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TARGET_PKG = "com.transsion.gamespace.app"
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG) return

        val cl = lpparam.classLoader

        // 1. Paksa ShoulderKeyHelper.h(Context) -> true
        XposedHelpers.findClassIfExists(
            "com.transsion.gamespace.manager.ShoulderKeyHelper",
            cl
        )?.let { clazz ->
            XposedHelpers.findAndHookMethod(
                clazz,
                "h",
                android.content.Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )
            XposedBridge.log("XArenaUnlock: ShoulderKeyHelper.h(Context) -> true")
        }

        // 2. Buka dukungan fitur pada GameSpaceViewModel
        XposedHelpers.findClassIfExists(
            "com.transsion.gamespace.viewmodel.GameSpaceViewModel",
            cl
        )?.let { vmClass ->
            XposedHelpers.findAndHookMethod(
                vmClass,
                "w",
                android.content.Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )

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
            XposedBridge.log("XArenaUnlock: GameSpaceViewModel.w() & g0() hooked")
        }

        // 3. Kosongkan daftar hitam aplikasi pada MagicVoiceRepository
        XposedHelpers.findClassIfExists(
            "com.transsion.magicvoice.data.MagicVoiceRepository",
            cl
        )?.let { repoClass ->
            XposedHelpers.findAndHookMethod(
                repoClass,
                "A",
                java.util.List::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = emptyList<Any>()
                    }
                }
            )
            XposedBridge.log("XArenaUnlock: MagicVoiceRepository.A(List) -> emptyList")
        }
    }
}
