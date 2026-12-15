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

        // 1. Override SystemProperties khusus di dalam proses GameSpace
        runCatching {
            val sysProp = XposedHelpers.findClass("android.os.SystemProperties", cl)
            XposedBridge.hookAllMethods(sysProp, "get", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val key = param.args.getOrNull(0) as? String ?: return
                    if (key == "ro.tr_game.magic_button.support" ||
                        key == "ro.tr_game.voice_touch.support"
                    ) {
                        param.result = "1"
                    } else if (key == "ro.tr_smartbutton.shoulderbutton20.feature.support") {
                        param.result = "true"
                    }
                }
            })
            XposedBridge.hookAllMethods(sysProp, "getInt", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val key = param.args.getOrNull(0) as? String ?: return
                    if (key == "ro.tr_game.magic_button.support" ||
                        key == "ro.tr_game.voice_touch.support"
                    ) {
                        param.result = 1
                    }
                }
            })
            XposedBridge.hookAllMethods(sysProp, "getBoolean", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val key = param.args.getOrNull(0) as? String ?: return
                    if (key == "ro.tr_smartbutton.shoulderbutton20.feature.support") {
                        param.result = true
                    }
                }
            })
            XposedBridge.log("XArenaUnlock: SystemProperties hooked")
        }.onFailure { XposedBridge.log("XArenaUnlock [SystemProperties] err: ${it.message}") }

        // 2. Paksa ShoulderKeyHelper.h(Context) -> true
        runCatching {
            val clazz = XposedHelpers.findClass("com.transsion.gamespace.manager.ShoulderKeyHelper", cl)
            XposedHelpers.findAndHookMethod(
                clazz, "h", android.content.Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )
            XposedBridge.log("XArenaUnlock: ShoulderKeyHelper.h -> true")
        }.onFailure { XposedBridge.log("XArenaUnlock [ShoulderKeyHelper] err: ${it.message}") }

        // 3. Hook semua overload GameSpaceViewModel.w & g0 secara aman
        runCatching {
            val vmClass = XposedHelpers.findClass("com.transsion.gamespace.viewmodel.GameSpaceViewModel", cl)
            XposedBridge.hookAllMethods(vmClass, "w", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (param.result is Boolean) param.result = true
                }
            })
            XposedBridge.hookAllMethods(vmClass, "g0", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (param.args.isNotEmpty() && param.args[0] is Boolean) {
                        param.args[0] = true
                    }
                }
            })
            XposedBridge.log("XArenaUnlock: GameSpaceViewModel.w & g0 hooked")
        }.onFailure { XposedBridge.log("XArenaUnlock [GameSpaceViewModel] err: ${it.message}") }

        // 4. Kosongkan daftar hitam aplikasi pada semua overload MagicVoiceRepository.A
        runCatching {
            val repoClass = XposedHelpers.findClass("com.transsion.magicvoice.data.MagicVoiceRepository", cl)
            XposedBridge.hookAllMethods(repoClass, "A", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    for (i in param.args.indices) {
                        if (param.args[i] is List<*>) {
                            param.args[i] = emptyList<Any>()
                        }
                    }
                }
            })
            XposedBridge.log("XArenaUnlock: MagicVoiceRepository.A hooked")
        }.onFailure { XposedBridge.log("XArenaUnlock [MagicVoiceRepository] err: ${it.message}") }
    }
}
