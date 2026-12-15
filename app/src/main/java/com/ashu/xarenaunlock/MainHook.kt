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

        private val LOGGED_KEYS = ConcurrentHashMap.newKeySet<String>()

        private val BOOL_PROPS = mapOf(
            "ro.tr_game.bypass_charging.support" to true,
            "ro.tr_battery.full_scene_bypass_charging.feature.support" to true,
            "ro.tr_game.ray_tracing.support" to true,
            "ro.tr_game.shoulder_key.support" to true,
            "ro.tr_game.report_rate.support" to true,
            "ro.tr_game.eye_care.support" to true,
            "ro.tr_game.hot_space.support" to true,
            "ro.tr_game.hide_icon.support" to true,
            "ro.tr_game.user_center.support" to true,
            "ro.tr_game.magic_voice.support" to true,
            "ro.tr_game.magic_voice_v2.support" to true,
            "ro.tr_game.magic_button.support" to true,
            "ro.tr_game.voice_touch.support" to true,
            "ro.tr_dynamicbar.support" to true,
            "persist.tr_thermal.pump.support" to true,
            "ro.vendor.tran_vib_gamespace" to true,
            "ro.vendor.tran_vib3_support" to true,
            "ro.vendor.tran_vib3_z_support" to true,
            "ro.vendor.tran.ir.led.back" to true,
            "ro.tr_game.pova_space.support" to false
        )

        private val STRING_PROPS = BOOL_PROPS.mapValues { (_, v) ->
            if (v) "1" else "0"
        } + mapOf("ro.tr_game.touch_master.model" to "1")

        private val INT_PROPS = BOOL_PROPS.mapValues { (_, v) ->
            if (v) 1 else 0
        }

        private val SETTINGS_INT_OVERRIDES = mapOf(
            "comm_game_engine_report_rtt_support" to 1,
            "os_game_e_sports_mode" to 1,
            "os_game_esports_control_two" to 1,
            "os_island_game_countdown_switch" to 1,
            "tran_pump_switch_setting" to 1
        )
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG) return

        val cl = lpparam.classLoader
        XposedBridge.log("$TAG: Loaded in $TARGET_PKG (pid=${android.os.Process.myPid()})")

        hookShoulderKeyBySignature(cl)
        hookLegacyObfuscatedMethods(cl)
        hookSystemProperties(cl)
        hookSettingsProvider(cl)
    }

    /**
     * Hook semua method (Context) -> Boolean pada ShoulderKeyHelper agar tahan perubahan nama R8.
     */
    private fun hookShoulderKeyBySignature(cl: ClassLoader) {
        runCatching {
            val clazz = XposedHelpers.findClass("com.transsion.gamespace.manager.ShoulderKeyHelper", cl)
            var count = 0
            for (method in clazz.declaredMethods) {
                if (method.parameterTypes.size == 1 &&
                    method.parameterTypes[0] == Context::class.java &&
                    method.returnType == Boolean::class.javaPrimitiveType
                ) {
                    XposedBridge.hookMethod(method, XC_MethodReplacement.returnConstant(true))
                    count++
                }
            }
            XposedBridge.log("$TAG: ShoulderKeyHelper hooked ($count methods)")
        }.onFailure {
            XposedBridge.log("$TAG: ShoulderKeyHelper not found (${it.javaClass.simpleName})")
        }
    }

    /**
     * Tetap mencoba hook method lama jika nama R8 belum berubah.
     */
    private fun hookLegacyObfuscatedMethods(cl: ClassLoader) {
        runCatching {
            val vmClass = XposedHelpers.findClass("com.transsion.gamespace.viewmodel.GameSpaceViewModel", cl)
            XposedHelpers.findAndHookMethod(vmClass, "w", Context::class.java, XC_MethodReplacement.returnConstant(true))
            XposedHelpers.findAndHookMethod(
                vmClass, "g0", Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = true
                    }
                }
            )
            XposedBridge.log("$TAG: GameSpaceViewModel legacy methods hooked")
        }

        runCatching {
            val repoClass = XposedHelpers.findClass("com.transsion.magicvoice.data.MagicVoiceRepository", cl)
            XposedHelpers.findAndHookMethod(
                repoClass, "A", java.util.List::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.args[0] = emptyList<Any>()
                    }
                }
            )
            XposedBridge.log("$TAG: MagicVoiceRepository.A hooked")
        }
    }

    private fun hookSystemProperties(cl: ClassLoader) {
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
                                logKeyOnce(key, param.result)
                                STRING_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getBoolean" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                logKeyOnce(key, param.result)
                                BOOL_PROPS[key]?.let { param.result = it }
                            }
                        })
                        "getInt" -> XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[0] as? String ?: return
                                logKeyOnce(key, param.result)
                                INT_PROPS[key]?.let { param.result = it }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun hookSettingsProvider(cl: ClassLoader) {
        val settingsClasses = listOf(
            "android.provider.Settings\$System",
            "android.provider.Settings\$Global"
        )
        for (className in settingsClasses) {
            runCatching {
                val clazz = XposedHelpers.findClass(className, cl)
                for (method in clazz.declaredMethods) {
                    if (method.parameterTypes.size < 2 || method.parameterTypes[1] != String::class.java) continue

                    if (method.name == "getInt") {
                        XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val key = param.args[1] as? String ?: return
                                SETTINGS_INT_OVERRIDES[key]?.let { param.result = it }
                            }
                        })
                    }
                }
            }
        }
    }

    private fun logKeyOnce(key: String, originalVal: Any?) {
        if ((key.startsWith("ro.tr_") || key.startsWith("persist.tr_") || key.startsWith("ro.vendor.tran")) &&
            LOGGED_KEYS.add(key)
        ) {
            XposedBridge.log("$TAG: [PropRead] $key = $originalVal")
        }
    }
}
