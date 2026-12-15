package com.ashu.xarenaunlock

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

        // Properti tambahan yang tidak dikontrol langsung oleh GameSpaceViewModel
        private val EXTRA_BOOL_PROPS = mapOf(
            "ro.tr_game.bypass_charging.support" to true,
            "ro.tr_battery.full_scene_bypass_charging.feature.support" to true,
            "ro.tr_game.ray_tracing.support" to true,
            "ro.tr_game.report_rate.support" to true,
            "ro.tr_game.eye_care.support" to true,
            "ro.tr_game.hot_space.support" to true,
            "ro.tr_game.hide_icon.support" to true,
            "ro.tr_game.user_center.support" to true,
            "ro.tr_game.magic_voice.support" to true,
            "ro.tr_game.magic_voice_v2.support" to true,
            "ro.tr_game.magic_button.support" to true,
            "ro.tr_game.voice_touch.support" to true,
            "persist.tr_thermal.pump.support" to true,
            "ro.vendor.tran_vib_gamespace" to true,
            "ro.vendor.tran_vib3_support" to true,
            "ro.vendor.tran_vib3_z_support" to true,
            "ro.vendor.tran.ir.led.back" to true,
            "ro.tr_game.pova_space.support" to false
        )

        private val EXTRA_STRING_PROPS = EXTRA_BOOL_PROPS.mapValues { (_, v) ->
            if (v) "1" else "0"
        } + mapOf("ro.tr_game.touch_master.model" to "1")

        private val EXTRA_INT_PROPS = EXTRA_BOOL_PROPS.mapValues { (_, v) ->
            if (v) 1 else 0
        }
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG) return

        val cl = lpparam.classLoader
        hookAppLogic(cl)
        hookSystemProperties(cl)
    }

    /**
     * Inti logic hook milikmu (ViewModel, ShoulderKey, & Bypass Blacklist MagicVoice)
     * dibungkus runCatching agar aman saat versi APK berubah.
     */
    private fun hookAppLogic(cl: ClassLoader) {
        // 1. ShoulderKeyHelper.h(Context) -> true
        runCatching {
            val clazz = XposedHelpers.findClass("com.transsion.gamespace.manager.ShoulderKeyHelper", cl)
            XposedHelpers.findAndHookMethod(
                clazz,
                "h",
                Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )
            XposedBridge.log("$TAG: ShoulderKeyHelper.h(Context) -> true")
        }.onFailure {
            XposedBridge.log("$TAG: Skip ShoulderKeyHelper.h (${it.javaClass.simpleName})")
        }

        // 2. GameSpaceViewModel.w(Context) & g0(boolean, boolean)
        runCatching {
            val vmClass = XposedHelpers.findClass("com.transsion.gamespace.viewmodel.GameSpaceViewModel", cl)

            runCatching {
                XposedHelpers.findAndHookMethod(
                    vmClass,
                    "w",
                    Context::class.java,
                    XC_MethodReplacement.returnConstant(true)
                )
            }

            runCatching {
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
            }
            XposedBridge.log("$TAG: GameSpaceViewModel hooked")
        }.onFailure {
            XposedBridge.log("$TAG: Skip GameSpaceViewModel (${it.javaClass.simpleName})")
        }

        // 3. Kosongkan daftar hitam aplikasi pada MagicVoiceRepository.A(List)
        runCatching {
            val repoClass = XposedHelpers.findClass("com.transsion.magicvoice.data.MagicVoiceRepository", cl)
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
            XposedBridge.log("$TAG: MagicVoiceRepository.A(List) -> emptyList")
        }.onFailure {
            XposedBridge.log("$TAG: Skip MagicVoiceRepository.A (${it.javaClass.simpleName})")
        }
    }

    /**
     * Fallback properti untuk fitur sistem tambahan & kompatibilitas lintas versi APK
     */
    private fun hookSystemProperties(cl: ClassLoader) {
        val propClasses = listOf(
            "android.os.SystemProperties",
            "com.transsion.hubsdk.api.os.TranSystemProperties",
            "com.transsion.hubsdk.core.os.TranThubSystemProperties"
        )

        for (className in propClasses) {
            runCatching {
                val clazz = XposedHelpers.findClass(className, cl)
                for (method in clazz.declaredMethods) {
                    if (method.parameterTypes.isEmpty() || method.parameterTypes[0] != String::class.java) continue

                    when (method.name) {
                        "get" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                EXTRA_STRING_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getBoolean" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                EXTRA_BOOL_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getInt" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                EXTRA_INT_PROPS[key]?.let { param.result = it }
                            }
                        })
                    }
                }
            }
        }
    }
}
