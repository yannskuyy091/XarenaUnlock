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

        // HANYA properti fitur tersembunyi yang terkonfirmasi ada di DEX GameSpace 3.7.11.051.
        // Flag tata letak (hot_space, pova_space, def_off) sengaja dikecualikan agar UI tidak tertimpa.
        private val HIDDEN_FEATURE_BOOLS = mapOf(
            "ro.tr_game.ray_tracing.support" to true,
            "ro.tr_game.report_rate.support" to true,
            "ro.tr_game.shoulder_key.support" to true,
            "ro.tr_game.eye_care.support" to true,
            "ro.tr_game.hide_icon.support" to true,
            "ro.tr_game.user_center.support" to true,
            "ro.tr_game.magic_voice.support" to true,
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

        private val HIDDEN_FEATURE_STRINGS = HIDDEN_FEATURE_BOOLS.mapValues { (_, v) ->
            if (v) "1" else "0"
        } + mapOf(
            "ro.tr_game.touch_master.model" to "1"
        )

        private val HIDDEN_FEATURE_INTS = HIDDEN_FEATURE_BOOLS.mapValues { (_, v) ->
            if (v) 1 else 0
        }
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG) return

        val cl = lpparam.classLoader
        hookCoreFeatures(cl)
        hookHiddenFeatureProperties(cl)
    }

    /**
     * 1. Pertahankan 100% hook spesifik milikmu yang sudah terbukti memunculkan menu.
     */
    private fun hookCoreFeatures(cl: ClassLoader) {
        // ShoulderKeyHelper.h(Context) -> true (hanya method 'h', jangan wildcard)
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
            XposedBridge.log("$TAG: Gagal hook ShoulderKeyHelper.h: ${it.message}")
        }

        // GameSpaceViewModel.w(Context) & g0(boolean, boolean)
        runCatching {
            val vmClass = XposedHelpers.findClass(
                "com.transsion.gamespace.viewmodel.GameSpaceViewModel",
                cl
            )
            XposedHelpers.findAndHookMethod(
                vmClass,
                "w",
                Context::class.java,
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
            XposedBridge.log("$TAG: GameSpaceViewModel.w() & g0() hooked")
        }.onFailure {
            XposedBridge.log("$TAG: Gagal hook GameSpaceViewModel: ${it.message}")
        }

        // MagicVoiceRepository.A(List) -> emptyList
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
            XposedBridge.log("$TAG: Gagal hook MagicVoiceRepository.A: ${it.message}")
        }
    }

    /**
     * 2. Buka fitur tersembunyi lain (Ray Tracing, Touch Report Rate, 4D Vibration,
     * Thermal Pump, Back LED, Eye Care) tanpa mengubah properti tata letak UI.
     */
    private fun hookHiddenFeatureProperties(cl: ClassLoader) {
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
                                HIDDEN_FEATURE_STRINGS[key]?.let { overrideVal ->
                                    logUnlockOnce(key, param.result, overrideVal)
                                    param.result = overrideVal
                                }
                            }
                        })
                        "getBoolean" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                HIDDEN_FEATURE_BOOLS[key]?.let { overrideVal ->
                                    logUnlockOnce(key, param.result, overrideVal)
                                    param.result = overrideVal
                                }
                            }
                        })
                        "getInt" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                HIDDEN_FEATURE_INTS[key]?.let { overrideVal ->
                                    logUnlockOnce(key, param.result, overrideVal)
                                    param.result = overrideVal
                                }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun logUnlockOnce(key: String, oldVal: Any?, newVal: Any) {
        if (LOGGED_PROPS.add(key)) {
            XposedBridge.log("$TAG: [Unlocked] $key ($oldVal -> $newVal)")
        }
    }
}
