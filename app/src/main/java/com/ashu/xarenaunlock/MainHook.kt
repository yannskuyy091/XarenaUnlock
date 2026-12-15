package com.ashu.xarenaunlock

import android.content.Context
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.concurrent.ConcurrentHashMap

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "XArenaUnlock"
        private const val TARGET_PKG = "com.transsion.gamespace.app"

        private val LOGGED_PROPS = ConcurrentHashMap.newKeySet<String>()

        private val TARGET_BOOL_PROPS = mapOf(
            "ro.tr_smartbutton.shoulderbutton20.feature.support" to true,
            "ro.tr_game.shoulder_key.support" to true,
            "ro.tr_game.ray_tracing.support" to true,
            "ro.tr_game.report_rate.support" to true,
            "ro.tr_game.eye_care.support" to true,
            "ro.tr_game.hide_icon.support" to true,
            "ro.tr_game.user_center.support" to true,
            "ro.tr_game.magic_voice.support" to true,
            "ro.tr_game.magic_voice_v2.support" to true,
            "ro.tr_dynamicbar.support" to true,
            "ro.tr_mistouch.feature.support" to true,
            "persist.tr_thermal.pump.support" to true,
            "ro.vendor.tran_vib_gamespace" to true,
            "ro.vendor.tran_vib3_support" to true,
            "ro.vendor.tran_vib3_z_support" to true,
            "ro.vendor.tran_mistouch_support" to true,
            "ro.vendor.tran.ir.led.back" to true,
            "ro.vendor.tran_0012ir" to true
        )
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG) return

        val cl = lpparam.classLoader
        hookCoreFeatures(cl)
        hookSystemPropertiesSafe(cl)
    }

    private fun hookCoreFeatures(cl: ClassLoader) {
        // 1. ShoulderKeyHelper.h(Context) -> true
        runCatching {
            val clazz = XposedHelpers.findClass(
                "com.transsion.gamespace.manager.ShoulderKeyHelper",
                cl
            )
            XposedHelpers.findAndHookMethod(
                clazz,
                "h",
                Context::class.java,
                XC_MethodReplacement.returnConstant(true)
            )
            XposedBridge.log("$TAG: ShoulderKeyHelper.h(Context) -> true")
        }.onFailure {
            XposedBridge.log("$TAG: Skip ShoulderKeyHelper.h: ${it.message}")
        }

        // 2. GameSpaceViewModel (dipisah per method agar kegagalan 'w' tidak membatalkan 'g0')
        runCatching {
            val vmClass = XposedHelpers.findClass(
                "com.transsion.gamespace.viewmodel.GameSpaceViewModel",
                cl
            )

            // Cetak signature method GameSpaceViewModel sekali untuk melacak nama R8 versi 3.7.11.051
            dumpBooleanAndContextMethods(vmClass)

            runCatching {
                XposedHelpers.findAndHookMethod(
                    vmClass,
                    "w",
                    Context::class.java,
                    XC_MethodReplacement.returnConstant(true)
                )
                XposedBridge.log("$TAG: GameSpaceViewModel.w(Context) -> true")
            }.onFailure {
                XposedBridge.log("$TAG: GameSpaceViewModel.w tidak ditemukan di versi ini")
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
                XposedBridge.log("$TAG: GameSpaceViewModel.g0(Z, Z) hooked")
            }.onFailure {
                XposedBridge.log("$TAG: GameSpaceViewModel.g0 tidak ditemukan di versi ini")
            }
        }

        // 3. MagicVoiceRepository.A(List) -> emptyList
        runCatching {
            val repoClass = XposedHelpers.findClass(
                "com.transsion.magicvoice.data.MagicVoiceRepository",
                cl
            )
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
            XposedBridge.log("$TAG: Skip MagicVoiceRepository.A: ${it.message}")
        }
    }

    /**
     * Override properti dengan menjaga tipe format string ("true" tetap "true", "0"/"" menjadi "1").
     */
    private fun hookSystemPropertiesSafe(cl: ClassLoader) {
        val propClasses = listOf(
            "android.os.SystemProperties",
            "com.transsion.hubsdk.api.os.TranSystemProperties",
            "com.transsion.hubsdk.core.os.TranThubSystemProperties",
            "com.transsion.hubsdk.aosp.os.TranAospSystemProperties"
        )

        for (className in propClasses) {
            runCatching {
                val clazz = XposedHelpers.findClass(className, cl)
                for (method in clazz.declaredMethods) {
                    if (method.parameterTypes.isEmpty() || method.parameterTypes[0] != String::class.java) continue

                    when (method.name) {
                        "get", "getString" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                if (key == "ro.tr_game.touch_master.model") {
                                    param.result = "1"
                                    return
                                }
                                val enabled = TARGET_BOOL_PROPS[key] ?: return
                                val orig = param.result as? String
                                val newVal = when {
                                    orig.equals("true", true) || orig.equals("false", true) ->
                                        if (enabled) "true" else "false"
                                    else -> if (enabled) "1" else "0"
                                }
                                if (LOGGED_PROPS.add(key)) {
                                    XposedBridge.log("$TAG: [Prop] $key ($orig -> $newVal)")
                                }
                                param.result = newVal
                            }
                        })
                        "getBoolean" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getInt" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                TARGET_BOOL_PROPS[key]?.let { param.result = if (it) 1 else 0 }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun dumpBooleanAndContextMethods(clazz: Class<*>) {
        val sb = StringBuilder("$TAG: [VM Methods] ")
        for (m in clazz.declaredMethods) {
            val params = m.parameterTypes.joinToString(",") { it.simpleName }
            if (m.returnType == Boolean::class.javaPrimitiveType ||
                m.parameterTypes.contains(Context::class.java) ||
                m.parameterTypes.contains(Boolean::class.javaPrimitiveType)
            ) {
                sb.append("${m.name}($params):${m.returnType.simpleName} | ")
            }
        }
        XposedBridge.log(sb.toString())
    }
}
